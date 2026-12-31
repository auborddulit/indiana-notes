package io.github.auborddulit.indiananotes.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.indiananotes.BuildConfig
import io.github.auborddulit.indiananotes.IndianaApp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.editeur.Editeur
import io.github.auborddulit.indiananotes.markdown.Texte
import io.github.auborddulit.indiananotes.notes.Depot
import io.github.auborddulit.indiananotes.notes.Etat
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.sync.Avis
import io.github.auborddulit.indiananotes.ui.editeur.ActionsEditeur
import io.github.auborddulit.indiananotes.ui.editeur.EcranEditeur
import io.github.auborddulit.indiananotes.ui.editeur.EtatChamp
import io.github.auborddulit.indiananotes.ui.editeur.NoteOuverte
import io.github.auborddulit.indiananotes.ui.editeur.auBout
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.BandeauHote
import io.github.auborddulit.kit.EcranQuoiDeNeuf
import io.github.auborddulit.kit.EtatConnexion
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.montrer
import io.github.auborddulit.kit.nextcloud.EcranConnexionNextcloud
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Ce qui doit survivre à une rotation de l'écran : la note ouverte, avec son historique
 * d'annulation, et les notes pour lesquelles il reste à demander quelle version garder.
 */
class Garde : ViewModel() {
    var ouverte: NoteOuverte? = null

    /** Les notes changées ici et ailleurs. Rien n'est en jeu si la liste se perd : les deux versions sont déjà gardées. */
    val questions = mutableStateListOf<Avis.DeuxVersions>()
}

/** Les écrans empilés au-dessus de l'accueil. */
enum class Ecran { RECHERCHE, EDITEUR, REGLAGES, A_PROPOS, NOUVEAUTES }

private val gardePile = listSaver<SnapshotStateList<Ecran>, Int>(save = { it.map { e -> e.ordinal } }, restore = { it.mapNotNull { i -> Ecran.entries.getOrNull(i) }.toMutableStateList() })

fun Context.ouvrirLien(adresse: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // Pas de navigateur sur le téléphone : rien à ouvrir.
    } catch (_: SecurityException) {
    }
}

fun Context.partagerTexte(texte: String) {
    val envoi = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texte)
    try {
        startActivity(Intent.createChooser(envoi, null))
    } catch (_: ActivityNotFoundException) {
    }
}

/**
 * Toute l'app : la connexion tant qu'il n'y a pas de compte, puis l'accueil et les écrans qu'on
 * empile dessus. C'est ici que les écrans sont reliés aux notes et à la synchronisation.
 *
 * @param texteRecu un texte partagé depuis une autre app, à ouvrir comme nouvelle note
 */
@Composable
fun Appli(
    app: IndianaApp,
    garde: Garde,
    verrouille: Boolean,
    verrouPossible: Boolean,
    onDeverrouiller: () -> Unit,
    texteRecu: String?,
    onTexteLu: () -> Unit,
) {
    val c = Kit.couleurs
    val contexte = LocalContext.current
    val session = app.session
    val depot = session.depot
    val prefs by app.reglages.valeurs.collectAsStateWithLifecycle()
    val compte by session.compte.collectAsStateWithLifecycle()
    val connexion by session.pilote.etat.collectAsStateWithLifecycle()
    // Première connexion, ou reconnexion en cours (ou refusée) au même compte.
    val seConnecte = compte == null || connexion != EtatConnexion.Saisie()
    val notes by depot.notes.collectAsStateWithLifecycle()
    val synchro by session.synchro.collectAsStateWithLifecycle()
    val reseau by session.reseau.collectAsStateWithLifecycle()
    val avis by session.avis.collectAsStateWithLifecycle()

    val pile = rememberSaveable(saver = gardePile) { mutableListOf<Ecran>().toMutableStateList() }
    val etats = rememberSaveableStateHolder()
    val bandeau = remember { SnackbarHostState() }
    val portee = rememberCoroutineScope()
    // Le message en cours : l'annuler le retire sans confirmer la suppression qu'il annonce.
    var tacheBandeau by remember { mutableStateOf<Job?>(null) }
    var hauteurBandeau by remember { mutableIntStateOf(0) }
    var categoriesPour by remember { mutableStateOf<Set<Long>?>(null) }
    var fiche by remember { mutableStateOf<String?>(null) }
    val suffixeCopie = stringResource(R.string.suffixe_autre_version)

    fun retour() { if (pile.isNotEmpty()) pile.removeAt(pile.lastIndex) }
    fun ouvrir(ouverte: NoteOuverte) {
        garde.ouverte = ouverte
        pile.remove(Ecran.EDITEUR)
        pile.add(Ecran.EDITEUR)
    }
    fun ouvrirNote(note: Note) = ouvrir(NoteOuverte(note.id, note.categorie, EtatChamp(Editeur(note.contenu)), note.contenu))
    fun ecrire(texte: String, categorie: String) {
        val champ = EtatChamp(Editeur(texte))
        champ.auBout()
        ouvrir(NoteOuverte(null, categorie, champ, ""))
    }
    val messageSupprimee = stringResource(R.string.bandeau_note_supprimee)
    val messageSupprimees = stringResource(R.string.bandeau_notes_supprimees)
    val annuler = stringResource(R.string.bandeau_annuler)
    fun supprimer(ids: Set<Long>) {
        if (ids.isEmpty()) return
        depot.supprimerEnAttente(ids)
        tacheBandeau = portee.launch {
            // Le bandeau part tout seul, ou un autre le remplace : la suppression n'est envoyée au serveur qu'à ce moment-là.
            val annulee = bandeau.montrer(if (ids.size == 1) messageSupprimee else messageSupprimees.format(ids.size), action = annuler)
            if (annulee) depot.annulerSuppression(ids) else depot.confirmerSuppression(ids)
        }
    }

    // Une note changée ici et ailleurs : la question « laquelle garder ? » attend son tour (voir en bas).
    LaunchedEffect(avis) {
        val deux = avis.filterIsInstance<Avis.DeuxVersions>()
        if (deux.isNotEmpty()) {
            garde.questions += deux
            session.avisLus(deux)
        }
    }

    // Le reste de ce que la synchronisation a à dire passe en bandeau, un message à la fois.
    val premierAvis = avis.firstOrNull { it !is Avis.DeuxVersions }
    val texteAvis = when (premierAvis) {
        null, is Avis.DeuxVersions -> null
        is Avis.SuppressionAnnulee -> stringResource(R.string.avis_suppression_annulee, premierAvis.titre)
        is Avis.CopieLectureSeule -> stringResource(R.string.avis_lecture_seule, premierAvis.titre)
    }
    val libre = bandeau.currentSnackbarData == null
    LaunchedEffect(premierAvis, libre) {
        if (premierAvis != null && texteAvis != null && libre) {
            // Une phrase entière à lire : le bandeau reste plus longtemps.
            portee.launch { bandeau.montrer(texteAvis, long = true) }
            session.avisLus(listOf(premierAvis))
        }
    }

    // Un texte partagé depuis une autre app devient une nouvelle note.
    LaunchedEffect(texteRecu, compte != null, verrouille) {
        if (texteRecu != null && compte != null && !verrouille) {
            ecrire(texteRecu, "")
            onTexteLu()
        }
    }

    Box(Modifier.fillMaxSize().background(c.fond).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val ecran = pile.lastOrNull()
        when {
            verrouille -> EcranVerrou(onDeverrouiller)
            seConnecte -> {
                val reconnexion = compte != null
                BackHandler(enabled = reconnexion) { session.pilote.annuler() }
                EcranConnexionNextcloud(
                    session.pilote, icone = painterResource(R.drawable.ic_trait),
                    debutNom = stringResource(R.string.nom_debut), finNom = stringResource(R.string.nom_fin),
                    phrase = stringResource(R.string.connexion_phrase), appServeur = stringResource(R.string.connexion_app_serveur),
                    signature = stringResource(R.string.signature), adresseDeDepart = compte?.serveur.orEmpty(),
                    // En se reconnectant, on peut revenir à ses notes : elles restent dans le téléphone.
                    onFermer = if (reconnexion) ({ }) else null,
                )
            }
            else -> {
                BackHandler(enabled = pile.isNotEmpty()) { retour() }
                etats.SaveableStateProvider(ecran?.name ?: "ACCUEIL") {
                    when (ecran) {
                        null -> EcranAccueil(
                            notes, prefs, synchro, reseau,
                            ActionsAccueil(
                                onVue = { liste -> app.reglages.changer { it.copy(vueListe = liste) } },
                                onReglages = { pile.add(Ecran.REGLAGES) },
                                onRecherche = { pile.add(Ecran.RECHERCHE) },
                                onOuvrir = ::ouvrirNote,
                                onEcrire = { categorie -> ecrire("", categorie) },
                                onSynchroniser = session::synchroniser,
                                onReconnecter = { compte?.let { session.pilote.demarrer(it.serveur) } },
                                onFavori = { ids, favori -> depot.changerFavori(ids, favori) },
                                onCategorie = { ids -> categoriesPour = ids },
                                onPartager = { note -> contexte.partagerTexte(Texte.simple(note.contenu)) },
                                onSupprimer = ::supprimer,
                                onFicheCategorie = { nom -> fiche = nom },
                            ),
                            hauteurBandeau = with(LocalDensity.current) { hauteurBandeau.toDp() },
                        )
                        Ecran.RECHERCHE -> EcranRecherche(
                            notes, prefs, onRetour = ::retour, onOuvrir = ::ouvrirNote,
                            onCreer = { titre, categorie -> ecrire(titre, categorie) },
                            onTri = { tri -> app.reglages.changer { it.copy(tri = tri) } },
                        )
                        Ecran.EDITEUR -> {
                            val ouverte = garde.ouverte
                            if (ouverte == null) {
                                // L'app a été fermée par Android entre-temps : la note est enregistrée, on revient à la liste.
                                LaunchedEffect(Unit) { retour() }
                            } else {
                                val note = ouverte.id?.let { id -> notes.firstOrNull { it.id == id && it.visible } }
                                fun enregistrer(contenu: String): Long? {
                                    val id = ouverte.id
                                    // Une nouvelle note vide n'est pas gardée ; une note disparue entre-temps est recréée plutôt que perdue.
                                    val gardee = if (id != null) depot.changerContenu(id, contenu) else null
                                    if (gardee == null) {
                                        if (contenu.isBlank()) return null
                                        ouverte.id = depot.creer(contenu, ouverte.categorieInitiale).id
                                    }
                                    ouverte.enregistre = contenu
                                    return ouverte.id
                                }
                                EcranEditeur(
                                    ouverte, note, prefs, horsLigne = !reseau.connecte,
                                    actions = ActionsEditeur(
                                        onEnregistrer = { enregistrer(it) },
                                        onFavori = { favori ->
                                            val id = ouverte.id ?: depot.creer(ouverte.champ.editeur.markdown(), ouverte.categorieInitiale).also {
                                                ouverte.id = it.id; ouverte.enregistre = it.contenu
                                            }.id
                                            depot.changerFavori(setOf(id), favori)
                                        },
                                        onCategorie = {
                                            val id = ouverte.id ?: depot.creer(ouverte.champ.editeur.markdown(), ouverte.categorieInitiale).also {
                                                ouverte.id = it.id; ouverte.enregistre = it.contenu
                                            }.id
                                            categoriesPour = setOf(id)
                                        },
                                        onPartager = { contexte.partagerTexte(it) },
                                        onSupprimer = { ouverte.id?.let { supprimer(setOf(it)) }; retour() },
                                        onOuvrirLien = { contexte.ouvrirLien(it) },
                                        onVersionArrivee = { arrivee ->
                                            // La version arrivée est mise à l'abri dans une copie ; la question sera posée en quittant la note.
                                            val copie = depot.inserer(
                                                Note(
                                                    id = 0, titre = "${arrivee.titre} $suffixeCopie".trim(), categorie = arrivee.categorie, contenu = arrivee.contenu,
                                                    modifie = arrivee.modifie, etat = Etat.MODIFIEE, aEnvoyer = Depot.TOUT,
                                                ),
                                            )
                                            garde.questions += Avis.DeuxVersions(arrivee.titre, arrivee.id, copie.id)
                                            session.synchroniser()
                                        },
                                        onRetour = ::retour,
                                    ),
                                )
                            }
                        }
                        Ecran.REGLAGES -> EcranReglages(
                            prefs, compte, BuildConfig.VERSION_NAME, enAttente = remember(notes) { depot.enAttente() }, verrouPossible = verrouPossible,
                            onChanger = { app.reglages.changer(it) },
                            onDeconnecter = { pile.clear(); garde.ouverte = null; garde.questions.clear(); tacheBandeau?.cancel(); session.deconnecter { } },
                            onAPropos = { pile.add(Ecran.A_PROPOS) }, onRetour = ::retour,
                        )
                        Ecran.A_PROPOS -> EcranAPropos(
                            BuildConfig.VERSION_NAME, compte?.hote, onNouveautes = { pile.add(Ecran.NOUVEAUTES) },
                            onRetour = ::retour,
                        )
                        Ecran.NOUVEAUTES -> EcranQuoiDeNeuf(onRetour = ::retour)
                    }
                }
                // Sur l'accueil, le bouton « Écrire » remonte au-dessus du bandeau. Dans l'éditeur, il laisse voir la barre d'outils.
                BandeauHote(
                    bandeau,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = if (ecran == Ecran.EDITEUR) 76.dp else 16.dp)
                        .onSizeChanged { hauteurBandeau = it.height }.animateContentSize(),
                    ecartAuDessus = 16.dp,
                )
            }
        }
    }

    // ----- « Cette note a changé à deux endroits » : une question à la fois, jamais en pleine frappe.
    val question = garde.questions.firstOrNull()
    if (question != null && !verrouille && !seConnecte && pile.lastOrNull() != Ecran.EDITEUR) {
        val ici = notes.firstOrNull { it.id == question.idNote && it.visible }
        val copie = notes.firstOrNull { it.id == question.idCopie && it.visible }
        if (ici == null || copie == null) {
            // L'une des deux a été supprimée entre-temps : il n'y a plus rien à choisir.
            LaunchedEffect(question) { garde.questions.remove(question) }
        } else {
            FenetreConflit(
                ici, copie,
                onDeux = { garde.questions.remove(question) },
                onIci = { depot.garderVersionDuTelephone(question.idCopie); garde.questions.remove(question) },
                onServeur = { depot.garderVersionDuServeur(question.idNote, question.idCopie); garde.questions.remove(question) },
            )
        }
    }

    // ----- Changer de catégorie, et la fiche d'une catégorie
    val pour = categoriesPour
    if (pour != null && fiche == null) {
        val concernees = notes.filter { it.id in pour }
        PanneauCategories(
            categories = categoriesDe(notes),
            actuelle = concernees.map { it.categorie }.distinct().singleOrNull(),
            couleurs = prefs.couleurs,
            onChoisir = { nom -> depot.changerCategorie(pour, nom); categoriesPour = null },
            onModifier = { nom -> fiche = nom },
            onFermer = { categoriesPour = null },
        )
    }
    fiche?.let { nom ->
        FicheCategorie(
            nom, prefs.couleurs, exemple = notes.firstOrNull { it.visible && nom.isNotEmpty() && it.categorie == nom },
            onEnregistrer = { nouveau, couleur ->
                if (nom.isNotEmpty() && nouveau != nom) depot.renommerCategorie(nom, nouveau)
                app.reglages.changer { it.copy(couleurs = couleursApres(it.couleurs, nom, nouveau, couleur)) }
                // Une nouvelle catégorie est donnée tout de suite aux notes pour lesquelles on l'a créée.
                if (nom.isEmpty() && pour != null) { depot.changerCategorie(pour, nouveau); categoriesPour = null }
                fiche = null
            },
            onFermer = { fiche = null },
        )
    }
}

/** Les couleurs des catégories après l'enregistrement d'une fiche : la couleur suit le nom, sous-catégories comprises. */
fun couleursApres(couleurs: Map<String, Accent>, ancien: String, nouveau: String, couleur: Accent?): Map<String, Accent> {
    val resultat = LinkedHashMap<String, Accent>()
    for ((nom, accent) in couleurs) {
        when {
            ancien.isEmpty() || nom == ancien -> if (nom != ancien) resultat[nom] = accent
            nom.startsWith("$ancien/") -> resultat[nouveau + nom.removePrefix(ancien)] = accent
            else -> resultat[nom] = accent
        }
    }
    if (couleur != null) resultat[nouveau] = couleur else resultat.remove(nouveau)
    return resultat
}
