package io.github.auborddulit.indiananotes.sync

import io.github.auborddulit.indiananotes.notes.AEnvoyer
import io.github.auborddulit.indiananotes.notes.Depot
import io.github.auborddulit.indiananotes.notes.Etat
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Suivi
import java.io.IOException

/** Pourquoi une synchronisation n'a pas pu aller au bout. */
enum class ErreurSync {
    /** Pas de réseau, ou le serveur ne répond pas. */
    HORS_LIGNE,

    /** Le serveur refuse le mot de passe d'application (retiré, ou compte fermé) : il faut se reconnecter. */
    REFUSE,

    /** L'app Notes n'est plus sur le serveur. */
    NOTES_ABSENTES,

    /** Le serveur est en maintenance : à retenter plus tard. */
    MAINTENANCE,

    /** Il n'y a plus de place sur le serveur. */
    STOCKAGE_PLEIN,

    /** Une autre réponse inattendue du serveur. */
    SERVEUR,
}

/** Ce que l'utilisateur doit savoir après une synchronisation, parce que ses notes ont changé sans lui. */
sealed interface Avis {
    /** Le titre de la note concernée. */
    val titre: String

    /**
     * La note [idNote] a changé ici et ailleurs : elle garde le texte d'ici, l'autre texte est à
     * l'abri dans la copie [idCopie]. L'écran demande ensuite laquelle garder (voir
     * [Depot.garderVersionDuTelephone] et [Depot.garderVersionDuServeur]) ; sans réponse, les deux restent.
     */
    data class DeuxVersions(override val titre: String, val idNote: Long, val idCopie: Long) : Avis

    /** La note supprimée ici avait changé ailleurs (ou ne peut pas être supprimée) : elle est revenue. */
    data class SuppressionAnnulee(override val titre: String) : Avis

    /** La note est devenue en lecture seule : ce qui a été écrit ici est dans la copie [idCopie]. */
    data class CopieLectureSeule(override val titre: String, val idCopie: Long) : Avis
}

/** Le résultat d'une synchronisation. Les [avis] comptent même quand il y a une [erreur]. */
data class Rapport(
    val erreur: ErreurSync? = null,
    val avis: List<Avis> = emptyList(),
    val envoyees: Int = 0,
    val recues: Int = 0,
) {
    val reussi: Boolean get() = erreur == null
}

/**
 * Les règles de la synchronisation avec le serveur, dans l'ordre de Nextcloud Notes pour Android
 * (`NotesServerSyncTask` et `RemoteNotesMerger` du code d'origine) : d'abord envoyer ce qui a changé
 * ici, ensuite recevoir ce qui a changé là-bas.
 *
 * Ce qui diffère du code d'origine : une note changée des deux côtés n'écrase rien. Chaque envoi dit
 * au serveur quelle version il croit changer (en-tête « If-Match ») ; si la note a changé là-bas
 * entre-temps, le serveur refuse, et les deux versions sont réunies champ par champ ou, quand le
 * texte a changé des deux côtés, gardées toutes les deux.
 *
 * Rien n'est jamais perdu en cours de route : une copie est d'abord rangée dans le téléphone, et
 * seulement ensuite la note est changée.
 *
 * @param suffixeCopie ce qui s'ajoute au titre d'une copie, par exemple « (autre version) »
 * @param horloge l'heure, en millisecondes
 */
class Synchronisation(
    private val depot: Depot,
    private val api: ApiNotes,
    private val suffixeCopie: String,
    private val horloge: () -> Long = { System.currentTimeMillis() },
) {
    private val avis = ArrayList<Avis>()
    private var envoyees = 0
    private var recues = 0

    /** Fait une synchronisation complète. Une seule à la fois ; ne lève jamais d'erreur de réseau. */
    @Synchronized
    fun synchroniser(): Rapport {
        avis.clear()
        envoyees = 0
        recues = 0
        val erreur = try {
            envoyer()
            recevoir()
            null
        } catch (e: ErreurServeur) {
            when (e.code) {
                401 -> ErreurSync.REFUSE
                404 -> ErreurSync.NOTES_ABSENTES
                503 -> ErreurSync.MAINTENANCE
                507 -> ErreurSync.STOCKAGE_PLEIN
                else -> ErreurSync.SERVEUR
            }
        } catch (e: IOException) {
            ErreurSync.HORS_LIGNE
        }
        return Rapport(erreur, avis.toList(), envoyees, recues)
    }

    // ─────────────────────────────────── Envoi ───────────────────────────────────

    private fun envoyer() {
        // Chaque note une seule fois par synchronisation ; les notes apparues en route (copies,
        // notes créées pendant ce temps) partent dans la foulée.
        val vues = HashSet<Long>()
        while (true) {
            val note = depot.notes.value.firstOrNull { it.etat == Etat.SUPPRIMEE && it.id !in vues } ?: break
            vues += note.id
            envoyerSuppression(note)
        }
        vues.clear()
        while (true) {
            val note = depot.notes.value.firstOrNull { it.etat == Etat.MODIFIEE && it.id !in vues } ?: break
            vues += note.id
            if (note.idServeur == null) envoyerCreation(note) else envoyerChangement(note, note.idServeur, dernierEssai = false)
        }
    }

    private fun envoyerSuppression(note: Note) {
        val idServeur = note.idServeur
        if (idServeur == null) {
            // Jamais arrivée sur le serveur : rien à y supprimer.
            depot.retirer(note.id)
            return
        }
        if (note.etag != null) {
            // Le serveur ne sait pas refuser une suppression d'après l'empreinte : on regarde d'abord.
            val serveur = api.lire(idServeur)
            if (serveur == null) {
                depot.retirer(note.id)
                return
            }
            if (serveur.etag != note.etag) {
                // Changée ailleurs depuis : la supprimer ferait perdre ce changement, que personne n'a vu ici.
                faireRevenir(note, serveur)
                return
            }
        }
        if (api.supprimer(idServeur)) {
            depot.retirer(note.id)
            envoyees++
            return
        }
        // Refus : si la note est en lecture seule, elle ne pourra jamais être supprimée d'ici.
        val serveur = api.lire(idServeur)
        if (serveur == null) depot.retirer(note.id)
        else if (serveur.lectureSeule) faireRevenir(note, serveur)
        // Sinon le fichier est occupé : la suppression reste à faire, à la prochaine synchronisation.
    }

    private fun faireRevenir(note: Note, serveur: NoteServeur) {
        depot.mettreAJour(note.id) { propre(it, serveur) }
        avis += Avis.SuppressionAnnulee(serveur.titre)
    }

    private fun envoyerCreation(note: Note) {
        val serveur = api.creer(note.titre, note.contenu, note.categorie, note.favori, note.modifie)
        envoyees++
        adopter(note, Depot.TOUT, serveur)
    }

    /** [dernierEssai] : cet envoi suit déjà un refus ; un nouveau refus attendra la prochaine synchronisation. */
    private fun envoyerChangement(note: Note, idServeur: Long, dernierEssai: Boolean) {
        val quoi = if (note.aEnvoyer == 0) Depot.TOUT else note.aEnvoyer
        val contenu = quoi has AEnvoyer.CONTENU
        val champs = Champs(
            titre = note.titre.takeIf { contenu },
            contenu = note.contenu.takeIf { contenu },
            modifie = note.modifie.takeIf { contenu },
            favori = note.favori.takeIf { quoi has AEnvoyer.FAVORI },
            categorie = note.categorie.takeIf { quoi has AEnvoyer.CATEGORIE },
        )
        when (val resultat = api.modifier(idServeur, note.etag, champs)) {
            is ResultatEnvoi.Ok -> {
                envoyees++
                adopter(note, quoi, resultat.note)
            }
            // Supprimée ailleurs, mais changée ici : elle est recréée, comme dans le code d'origine.
            ResultatEnvoi.Absente -> envoyerCreation(note)
            is ResultatEnvoi.Conflit -> if (!dernierEssai) reunir(note, resultat.serveur)
            ResultatEnvoi.LectureSeule -> mettreDeCote(note, idServeur)
            // Fichier occupé : la note reste à envoyer, à la prochaine synchronisation.
            ResultatEnvoi.Verrouillee -> Unit
        }
    }

    /**
     * Le serveur a accepté l'envoi de [envoyee] (les champs [quoi]) et rend sa version. Si la note
     * a encore changé ici pendant l'envoi, elle reste à envoyer pour ce qui a changé depuis.
     */
    private fun adopter(envoyee: Note, quoi: Int, serveur: NoteServeur) {
        depot.mettreAJour(envoyee.id) { actuelle ->
            if (actuelle.rev == envoyee.rev && actuelle.etat == envoyee.etat) return@mettreAJour propre(actuelle, serveur)
            var reste = actuelle.aEnvoyer or quoi
            if (quoi has AEnvoyer.CONTENU && actuelle.contenu == envoyee.contenu) reste = reste and AEnvoyer.CONTENU.inv()
            if (quoi has AEnvoyer.FAVORI && actuelle.favori == envoyee.favori) reste = reste and AEnvoyer.FAVORI.inv()
            if (quoi has AEnvoyer.CATEGORIE && actuelle.categorie == envoyee.categorie) reste = reste and AEnvoyer.CATEGORIE.inv()
            if (reste == 0 && actuelle.etat == Etat.MODIFIEE) return@mettreAJour propre(actuelle, serveur)
            actuelle.copy(
                idServeur = serveur.id,
                etag = serveur.etag,
                lectureSeule = serveur.lectureSeule,
                aEnvoyer = reste,
                contenuDeBase = serveur.contenu.takeIf { reste has AEnvoyer.CONTENU },
            )
        }
    }

    /**
     * La note a changé ici et sur le serveur. Chaque champ garde le changement de celui qui l'a
     * changé ; quand le texte a changé des deux côtés, la note garde le texte d'ici et celui du
     * serveur est rangé dans une copie. Puis ce qui reste à envoyer repart, une seule fois.
     */
    private fun reunir(note: Note, serveur: NoteServeur) {
        val vue = depot.note(note.id) ?: return
        // Supprimée ici pendant ce temps : la suppression verra elle-même que la note a changé ailleurs.
        if (vue.etat != Etat.MODIFIEE) return
        val texteDesDeuxCotes = vue.aEnvoyer has AEnvoyer.CONTENU && vue.contenu != serveur.contenu && vue.contenuDeBase != serveur.contenu
        if (texteDesDeuxCotes) {
            // La copie d'abord : la version du serveur est à l'abri avant que la nôtre la remplace.
            val copie = depot.inserer(
                Note(
                    id = 0,
                    titre = titreDeCopie(serveur.titre),
                    categorie = if (vue.aEnvoyer has AEnvoyer.CATEGORIE) vue.categorie else serveur.categorie,
                    contenu = serveur.contenu,
                    modifie = serveur.modifie,
                    etat = Etat.MODIFIEE,
                    aEnvoyer = Depot.TOUT,
                ),
            )
            avis += Avis.DeuxVersions(vue.titre, note.id, copie.id)
        }
        val reunie = depot.mettreAJour(note.id) { a ->
            if (a.etat != Etat.MODIFIEE) return@mettreAJour null
            val notreTexte = a.aEnvoyer has AEnvoyer.CONTENU && a.contenu != serveur.contenu
            val notreFavori = a.aEnvoyer has AEnvoyer.FAVORI && a.favori != serveur.favori
            val notreCategorie = a.aEnvoyer has AEnvoyer.CATEGORIE && a.categorie != serveur.categorie
            val reste = (if (notreTexte) AEnvoyer.CONTENU else 0) or
                (if (notreFavori) AEnvoyer.FAVORI else 0) or
                (if (notreCategorie) AEnvoyer.CATEGORIE else 0)
            a.copy(
                etag = serveur.etag,
                lectureSeule = serveur.lectureSeule,
                titre = if (notreTexte) a.titre else serveur.titre,
                contenu = if (notreTexte) a.contenu else serveur.contenu,
                modifie = if (notreTexte) a.modifie else serveur.modifie,
                favori = if (notreFavori) a.favori else serveur.favori,
                categorie = if (notreCategorie) a.categorie else serveur.categorie,
                contenuDeBase = serveur.contenu.takeIf { notreTexte },
                aEnvoyer = reste,
                etat = if (reste == 0) Etat.PROPRE else Etat.MODIFIEE,
            )
        } ?: return
        if (reunie.etat == Etat.MODIFIEE) envoyerChangement(reunie, serveur.id, dernierEssai = true)
    }

    /**
     * Le serveur refuse le changement : la note y est devenue en lecture seule. Ce qui a été écrit
     * ici part dans une copie, et la note reprend la version du serveur.
     */
    private fun mettreDeCote(note: Note, idServeur: Long) {
        val vue = depot.note(note.id) ?: return
        if (vue.etat != Etat.MODIFIEE) return
        if (vue.aEnvoyer has AEnvoyer.CONTENU) {
            val copie = depot.inserer(
                Note(
                    id = 0,
                    titre = titreDeCopie(vue.titre),
                    categorie = vue.categorie,
                    contenu = vue.contenu,
                    modifie = vue.modifie,
                    etat = Etat.MODIFIEE,
                    aEnvoyer = Depot.TOUT,
                ),
            )
            avis += Avis.CopieLectureSeule(vue.titre, copie.id)
        }
        val serveur = api.lire(idServeur)
        if (serveur == null) depot.retirerSi(vue)
        else depot.remplacerSi(vue, propre(vue, serveur).copy(lectureSeule = true))
    }

    // ───────────────────────────────── Réception ─────────────────────────────────

    private fun recevoir() {
        val suivi = depot.suivi.value
        val liste = api.lister(suivi.dernierModifie, suivi.etag)
        val maintenant = horloge()
        if (liste !is ListeNotes.Recue) {
            depot.majSuivi { it.copy(derniereSynchro = maintenant) }
            return
        }
        for (serveur in liste.completes) {
            val locale = depot.notes.value.firstOrNull { it.idServeur == serveur.id }
            when {
                locale == null -> {
                    depot.inserer(propre(Note(id = 0), serveur))
                    recues++
                }
                // Changée ou supprimée ici : on n'y touche pas, le prochain envoi réunira les deux versions.
                locale.etat != Etat.PROPRE -> Unit
                !pareilles(locale, serveur) -> if (depot.remplacerSi(locale, propre(locale, serveur))) recues++
            }
        }
        // Une note que le serveur ne cite plus y a été supprimée. Si elle a changé ici, elle reste : elle sera recréée.
        for (locale in depot.notes.value) {
            val idServeur = locale.idServeur ?: continue
            if (locale.etat == Etat.PROPRE && idServeur !in liste.tousLesIds && depot.retirerSi(locale)) recues++
        }
        depot.majSuivi {
            Suivi(
                etag = liste.etag,
                dernierModifie = if (liste.dernierModifie > 0) liste.dernierModifie else it.dernierModifie,
                derniereSynchro = maintenant,
            )
        }
    }

    // ───────────────────────────────────────────────────────────────────────────

    /** La note [locale], devenue identique à la version du [serveur]. */
    private fun propre(locale: Note, serveur: NoteServeur): Note = locale.copy(
        idServeur = serveur.id,
        titre = serveur.titre,
        categorie = serveur.categorie,
        contenu = serveur.contenu,
        favori = serveur.favori,
        modifie = serveur.modifie,
        etag = serveur.etag,
        lectureSeule = serveur.lectureSeule,
        etat = Etat.PROPRE,
        aEnvoyer = 0,
        contenuDeBase = null,
    )

    private fun pareilles(locale: Note, serveur: NoteServeur): Boolean =
        locale.etag == serveur.etag && locale.titre == serveur.titre && locale.categorie == serveur.categorie &&
            locale.contenu == serveur.contenu && locale.favori == serveur.favori && locale.modifie == serveur.modifie &&
            locale.lectureSeule == serveur.lectureSeule

    private fun titreDeCopie(titre: String): String = if (suffixeCopie.isEmpty()) titre else "$titre $suffixeCopie"

    private infix fun Int.has(champ: Int): Boolean = this and champ != 0
}
