package io.github.auborddulit.indiananotes.notes

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ce qui range les notes dans le téléphone pour les retrouver au prochain lancement.
 * Le [Depot] l'appelle à chaque changement, dans l'ordre des changements, jamais deux fois en même temps.
 */
interface Persistance {
    /** Enregistre une note, nouvelle ou changée. */
    fun ecrire(note: Note)

    /** Oublie la note de ce numéro (numéro dans le téléphone). */
    fun effacer(id: Long)

    fun ecrireSuivi(suivi: Suivi)

    /** Oublie tout : les notes et le suivi (déconnexion). */
    fun toutEffacer()
}

/**
 * Où en est la synchronisation avec le serveur.
 *
 * @property etag empreinte de la liste des notes reçue la dernière fois (renvoyée telle quelle au serveur)
 * @property dernierModifie heure du serveur à la dernière liste reçue, en secondes depuis 1970
 * @property derniereSynchro heure du téléphone à la dernière synchronisation réussie, en millisecondes ; 0 = jamais
 */
data class Suivi(val etag: String? = null, val dernierModifie: Long = 0, val derniereSynchro: Long = 0)

/**
 * Les notes du téléphone, en mémoire, avec tout ce que l'app peut leur faire.
 *
 * L'app marche d'abord sur le téléphone : chaque changement est fait ici tout de suite, marqué
 * « à envoyer », et la synchronisation le porte au serveur quand elle peut.
 *
 * Tout passe par ici : les écrans (première partie) et la synchronisation (seconde partie), qui
 * peuvent travailler en même temps sans se marcher dessus.
 *
 * @param initiales les notes relues au lancement
 * @param titreDe calcule le titre d'une note à partir de son contenu (sa première ligne, sans les signes du Markdown)
 * @param horloge l'heure, en millisecondes
 */
class Depot(
    initiales: List<Note> = emptyList(),
    suiviInitial: Suivi = Suivi(),
    private val persistance: Persistance? = null,
    private val titreDe: (String) -> String,
    private val horloge: () -> Long = { System.currentTimeMillis() },
) {
    private val verrou = Any()
    private val _notes = MutableStateFlow(initiales.toList())
    private val _suivi = MutableStateFlow(suiviInitial)

    /** Le plus grand numéro déjà donné : un numéro ne sert jamais deux fois, même après une suppression. */
    private var dernierId = initiales.maxOfOrNull { it.id } ?: 0L

    /** Toutes les notes, y compris celles qui sont supprimées mais pas encore retirées du serveur (voir [Note.visible]). */
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    val suivi: StateFlow<Suivi> = _suivi.asStateFlow()

    fun note(id: Long): Note? = _notes.value.firstOrNull { it.id == id }

    // ───────────────────────────── Pour les écrans ─────────────────────────────

    /** Crée une note, à envoyer au serveur. */
    fun creer(contenu: String, categorie: String = "", favori: Boolean = false): Note = synchronized(verrou) {
        val note = Note(
            id = ++dernierId,
            titre = titreDe(contenu),
            categorie = categorie,
            contenu = contenu,
            favori = favori,
            modifie = secondes(),
            etat = Etat.MODIFIEE,
            aEnvoyer = TOUT,
        )
        poser(_notes.value + note, note)
        note
    }

    /**
     * Change le texte d'une note. Rend la note changée ; la note telle quelle si le texte est le
     * même ; null si la note n'existe pas, n'est plus à l'écran ou est en lecture seule.
     */
    fun changerContenu(id: Long, contenu: String): Note? = synchronized(verrou) {
        val note = note(id) ?: return null
        if (!note.visible || note.lectureSeule) return null
        if (note.contenu == contenu) return note
        changer(
            note.copy(
                contenu = contenu,
                titre = titreDe(contenu),
                modifie = secondes(),
                etat = Etat.MODIFIEE,
                aEnvoyer = note.aEnvoyer or AEnvoyer.CONTENU,
                // Gardé une seule fois : c'est le texte que le serveur connaît, pas le texte d'avant la dernière frappe.
                contenuDeBase = when {
                    note.aEnvoyer and AEnvoyer.CONTENU != 0 -> note.contenuDeBase
                    note.idServeur != null -> note.contenu
                    else -> null
                },
            ),
        )
    }

    /** Met ou retire des favoris. Permis aussi sur une note en lecture seule. */
    fun changerFavori(ids: Collection<Long>, favori: Boolean): Unit = synchronized(verrou) {
        for (id in ids) {
            val note = note(id) ?: continue
            if (!note.visible || note.favori == favori) continue
            changer(note.copy(favori = favori, etat = Etat.MODIFIEE, aEnvoyer = note.aEnvoyer or AEnvoyer.FAVORI))
        }
    }

    /** Range des notes dans une catégorie (« » = aucune). Une note en lecture seule ne bouge pas. */
    fun changerCategorie(ids: Collection<Long>, categorie: String): Unit = synchronized(verrou) {
        for (id in ids) {
            val note = note(id) ?: continue
            if (!note.visible || note.lectureSeule || note.categorie == categorie) continue
            changer(note.copy(categorie = categorie, etat = Etat.MODIFIEE, aEnvoyer = note.aEnvoyer or AEnvoyer.CATEGORIE))
        }
    }

    /**
     * Renomme une catégorie : toutes ses notes changent de catégorie, et celles de ses
     * sous-catégories (« Travail/Réunions ») suivent. Les notes en lecture seule ne bougent pas.
     */
    fun renommerCategorie(ancienne: String, nouvelle: String): Unit = synchronized(verrou) {
        if (ancienne.isEmpty() || ancienne == nouvelle) return
        for (note in _notes.value) {
            if (!note.visible || note.lectureSeule) continue
            val categorie = when {
                note.categorie == ancienne -> nouvelle
                note.categorie.startsWith("$ancienne/") ->
                    if (nouvelle.isEmpty()) note.categorie.substring(ancienne.length + 1) else nouvelle + note.categorie.substring(ancienne.length)
                else -> continue
            }
            changer(note.copy(categorie = categorie, etat = Etat.MODIFIEE, aEnvoyer = note.aEnvoyer or AEnvoyer.CATEGORIE))
        }
    }

    /** Retire des notes de l'écran, le temps du bandeau « Annuler ». Rien n'est envoyé au serveur. */
    fun supprimerEnAttente(ids: Collection<Long>): Unit = synchronized(verrou) {
        for (id in ids) {
            val note = note(id) ?: continue
            if (note.visible) changer(note.copy(etat = Etat.SUPPRESSION_EN_ATTENTE))
        }
    }

    /** « Annuler » : les notes reviennent comme elles étaient. */
    fun annulerSuppression(ids: Collection<Long>): Unit = synchronized(verrou) {
        for (id in ids) {
            val note = note(id) ?: continue
            if (note.etat != Etat.SUPPRESSION_EN_ATTENTE) continue
            val aEnvoyer = note.idServeur == null || note.aEnvoyer != 0
            changer(note.copy(etat = if (aEnvoyer) Etat.MODIFIEE else Etat.PROPRE))
        }
    }

    /** Le bandeau « Annuler » est parti : la suppression est définitive, il reste à la porter au serveur. */
    fun confirmerSuppression(ids: Collection<Long>): Unit = synchronized(verrou) {
        for (id in ids) {
            val note = note(id) ?: continue
            if (note.etat == Etat.SUPPRESSION_EN_ATTENTE) changer(note.copy(etat = Etat.SUPPRIMEE))
        }
    }

    /** Confirme toutes les suppressions encore en attente (par exemple quand l'app est relancée). */
    fun confirmerSuppressionsEnAttente(): Unit = synchronized(verrou) {
        confirmerSuppression(_notes.value.filter { it.etat == Etat.SUPPRESSION_EN_ATTENTE }.map { it.id })
    }

    // ----- « Cette note a changé à deux endroits » : la note garde la version du téléphone, une copie garde l'autre.

    /**
     * Réponse « garder celle du téléphone » : la copie [idCopie], qui portait l'autre version, est
     * supprimée. Rend faux, sans rien changer, si la copie n'est plus là.
     */
    fun garderVersionDuTelephone(idCopie: Long): Boolean = synchronized(verrou) { jeter(idCopie) }

    /**
     * Réponse « garder celle du serveur » : la note [idNote] prend le texte de la copie [idCopie],
     * puis la copie est supprimée. Rend faux, sans rien changer, si l'une des deux n'est plus là ou
     * si la note ne peut pas être changée (lecture seule) : les deux versions restent alors.
     */
    fun garderVersionDuServeur(idNote: Long, idCopie: Long): Boolean = synchronized(verrou) {
        val copie = note(idCopie)?.takeIf { it.visible } ?: return false
        changerContenu(idNote, copie.contenu) ?: return false
        jeter(idCopie)
    }

    /**
     * Supprime une note sans passer par le bandeau « Annuler ». Elle n'est jamais retirée sur-le-champ :
     * si son envoi au serveur est en route, la synchronisation suivante la supprimera aussi là-bas.
     */
    private fun jeter(id: Long): Boolean {
        val note = note(id)?.takeIf { it.visible } ?: return false
        changer(note.copy(etat = Etat.SUPPRIMEE))
        return true
    }

    /**
     * Combien de notes ont un changement que le serveur ne connaît pas encore : créées, changées,
     * ou supprimées ici alors qu'elles sont encore sur le serveur.
     */
    fun enAttente(): Int = _notes.value.count {
        when (it.etat) {
            Etat.PROPRE -> false
            Etat.MODIFIEE -> true
            Etat.SUPPRESSION_EN_ATTENTE, Etat.SUPPRIMEE -> it.idServeur != null
        }
    }

    /** Déconnexion : tout est oublié, les notes et le suivi. */
    fun toutEffacer(): Unit = synchronized(verrou) {
        _notes.value = emptyList()
        _suivi.value = Suivi()
        persistance?.toutEffacer()
    }

    // ─────────────────────────── Pour la synchronisation ───────────────────────────

    /**
     * Remplace [attendue] par [nouvelle], seulement si la note n'a pas changé entre-temps (même
     * [Note.rev], même [Note.etat]). Rend faux, sans rien changer, dans le cas contraire.
     */
    fun remplacerSi(attendue: Note, nouvelle: Note): Boolean = synchronized(verrou) {
        val actuelle = note(attendue.id) ?: return false
        if (actuelle.rev != attendue.rev || actuelle.etat != attendue.etat) return false
        changer(nouvelle.copy(id = actuelle.id, rev = actuelle.rev))
        true
    }

    /**
     * Change une note d'après ce qu'elle est à cet instant. La [transformation] rend la note
     * changée, ou null pour ne rien changer. Rend la note enregistrée, ou null si rien n'a changé.
     */
    fun mettreAJour(id: Long, transformation: (Note) -> Note?): Note? = synchronized(verrou) {
        val actuelle = note(id) ?: return null
        val nouvelle = transformation(actuelle) ?: return null
        changer(nouvelle.copy(id = actuelle.id, rev = actuelle.rev))
    }

    /** Ajoute une note venue d'ailleurs (du serveur, ou une copie). Son numéro est choisi ici ; celui du [modele] est ignoré. */
    fun inserer(modele: Note): Note = synchronized(verrou) {
        val note = modele.copy(id = ++dernierId, rev = 0)
        poser(_notes.value + note, note)
        note
    }

    /** Retire une note pour de bon. */
    fun retirer(id: Long): Unit = synchronized(verrou) {
        if (note(id) != null) {
            _notes.value = _notes.value.filter { it.id != id }
            persistance?.effacer(id)
        }
    }

    /** Comme [retirer], seulement si la note n'a pas changé entre-temps (même [Note.rev], même [Note.etat]). */
    fun retirerSi(attendue: Note): Boolean = synchronized(verrou) {
        val actuelle = note(attendue.id) ?: return false
        if (actuelle.rev != attendue.rev || actuelle.etat != attendue.etat) return false
        retirer(actuelle.id)
        true
    }

    fun majSuivi(transformation: (Suivi) -> Suivi): Unit = synchronized(verrou) {
        val nouveau = transformation(_suivi.value)
        if (nouveau != _suivi.value) {
            _suivi.value = nouveau
            persistance?.ecrireSuivi(nouveau)
        }
    }

    // ───────────────────────────────────────────────────────────────────────────

    /** Enregistre une note changée : son compteur de changements avance d'un cran. */
    private fun changer(nouvelle: Note): Note {
        val note = nouvelle.copy(rev = nouvelle.rev + 1)
        poser(_notes.value.map { if (it.id == note.id) note else it }, note)
        return note
    }

    private fun poser(liste: List<Note>, note: Note) {
        _notes.value = liste
        persistance?.ecrire(note)
    }

    private fun secondes(): Long = horloge() / 1000

    companion object {
        /** Tous les champs sont à envoyer. */
        const val TOUT = AEnvoyer.CONTENU or AEnvoyer.FAVORI or AEnvoyer.CATEGORIE
    }
}
