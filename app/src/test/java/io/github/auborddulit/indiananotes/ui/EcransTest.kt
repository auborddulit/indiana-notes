package io.github.auborddulit.indiananotes.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.donnees.Preferences
import io.github.auborddulit.indiananotes.editeur.Editeur
import io.github.auborddulit.indiananotes.editeur.Mode
import io.github.auborddulit.indiananotes.editeur.Plage
import io.github.auborddulit.indiananotes.markdown.POTAGER
import io.github.auborddulit.indiananotes.markdown.Texte
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.sync.ErreurSync
import io.github.auborddulit.indiananotes.systeme.Compte
import io.github.auborddulit.indiananotes.systeme.EtatReseau
import io.github.auborddulit.indiananotes.systeme.EtatSynchro
import io.github.auborddulit.indiananotes.ui.editeur.ActionsEditeur
import io.github.auborddulit.indiananotes.ui.editeur.EcranEditeur
import io.github.auborddulit.indiananotes.ui.editeur.EtatChamp
import io.github.auborddulit.indiananotes.ui.editeur.NoteOuverte
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.BoiteDeconnexion
import io.github.auborddulit.kit.EcranConnexion
import io.github.auborddulit.kit.ErreurConnexion
import io.github.auborddulit.kit.EtatConnexion
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitTheme
import io.github.auborddulit.kit.ModeTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Des notes inventées, les mêmes que sur les maquettes. */
object Exemples {
    private val maintenant = System.currentTimeMillis() / 1000
    private const val JOUR = 86_400L

    private fun note(id: Long, contenu: String, categorie: String, ilYA: Long, favori: Boolean = false) =
        Note(id = id, titre = Texte.titre(contenu), categorie = categorie, contenu = contenu, favori = favori, modifie = maintenant - ilYA)

    val COURSES = "Liste de courses\n- [x] Farine\n- [x] Œufs\n- [ ] Beurre\n- [ ] Citrons\n- [ ] Pain de mie\n- [ ] Café en grains\n- [ ] Lessive\n- [ ] Riz\n- [ ] Pommes\n"

    val notes = listOf(
        note(1, POTAGER, "Perso", 3600, favori = true),
        note(2, "Codes et numéros utiles\nInterphone, local vélos, assurance habitation.", "Perso", 17 * JOUR, favori = true),
        note(3, "Réunion d'équipe du lundi\nPoints ouverts : planning de janvier, relecture du rapport.", "Travail", JOUR),
        note(4, COURSES, "", 3 * JOUR),
        note(5, "Pain au levain\n500 g de farine T65, 350 g d'eau, 100 g de levain.\nFaçonner le pain après 4 h de pointage.", "Recettes", 2 * JOUR),
        note(6, "Livres à lire\nRecommandés par Camille, à emprunter.", "Perso", 26 * JOUR),
        note(7, "Brunch du dimanche\nÀ prévoir : du pain perdu pour six, et des fruits de saison.", "Recettes", 45 * JOUR),
    )

    val prefs = Preferences(couleurs = mapOf("Perso" to Accent.SAPIN, "Travail" to Accent.GENTIANE, "Recettes" to Accent.ABRICOT))
    val compte = Compte("https://cloud.exemple.org", "camille")
    val enLigne = EtatReseau(connecte = true, wifi = true)
    val synchro = EtatSynchro(derniereReussie = System.currentTimeMillis() - 5 * 60_000)
}

/**
 * Chaque écran est dessiné en clair et en sombre, avec des notes inventées. Les images vont dans
 * `app/build/outputs/roborazzi/` : elles servent à comparer avec les maquettes (en français, comme
 * elles). L'essai échoue si un écran plante en se dessinant.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fr-w390dp-h844dp-xhdpi")
class EcransTest {

    private fun dessiner(nom: String, contenu: @Composable () -> Unit) {
        for ((suffixe, mode) in listOf("clair" to ModeTheme.CLAIR, "sombre" to ModeTheme.SOMBRE)) {
            captureRoboImage("build/outputs/roborazzi/$nom-$suffixe.png") {
                KitTheme(mode = mode, accent = Accent.TORRENT) {
                    Box(Modifier.fillMaxSize().background(Kit.couleurs.fond)) { contenu() }
                }
            }
        }
    }

    @Test fun `accueil en tuiles`() = dessiner("01-accueil-tuiles") {
        EcranAccueil(Exemples.notes, Exemples.prefs, Exemples.synchro, Exemples.enLigne, ActionsAccueil())
    }

    @Test fun `accueil en liste`() = dessiner("02-accueil-liste") {
        EcranAccueil(Exemples.notes, Exemples.prefs.copy(vueListe = true), Exemples.synchro, Exemples.enLigne, ActionsAccueil())
    }

    @Test fun `aucune note`() = dessiner("15-aucune-note") {
        EcranAccueil(emptyList(), Exemples.prefs, Exemples.synchro, Exemples.enLigne, ActionsAccueil())
    }

    @Test fun `hors ligne`() = dessiner("16-hors-ligne") {
        EcranAccueil(Exemples.notes, Exemples.prefs, Exemples.synchro, EtatReseau(connecte = false, wifi = false), ActionsAccueil())
    }

    @Test fun `erreur de synchronisation`() = dessiner("16-erreur") {
        EcranAccueil(Exemples.notes, Exemples.prefs, Exemples.synchro.copy(erreur = ErreurSync.REFUSE), Exemples.enLigne, ActionsAccueil())
    }

    @Test fun recherche() = dessiner("03-recherche") {
        EcranRecherche(Exemples.notes, Exemples.prefs, onRetour = {}, onOuvrir = {}, onCreer = { _, _ -> }, onTri = {})
    }

    @Test fun editeur() = dessiner("05-editeur") {
        val note = Exemples.notes[0]
        EcranEditeur(NoteOuverte(note.id, note.categorie, EtatChamp(Editeur(note.contenu)), note.contenu), note, Exemples.prefs, horsLigne = false, ActionsEditeur())
    }

    @Test fun `editeur avec une selection`() = dessiner("04-editeur-selection") {
        val note = Exemples.notes[0]
        val editeur = Editeur(note.contenu)
        val debut = editeur.texte.indexOf("facile")
        editeur.saisir(editeur.texte, Plage(debut, debut + "facile à entretenir".length))
        EcranEditeur(NoteOuverte(note.id, note.categorie, EtatChamp(editeur), note.contenu), note, Exemples.prefs, horsLigne = false, ActionsEditeur())
    }

    @Test fun `editeur avec le curseur dans un lien`() = dessiner("05-editeur-lien") {
        val note = Exemples.notes[0]
        val editeur = Editeur(note.contenu)
        editeur.saisir(editeur.texte, Plage.curseur(editeur.texte.indexOf("calendrier") + 3))
        EcranEditeur(NoteOuverte(note.id, note.categorie, EtatChamp(editeur), note.contenu), note, Exemples.prefs, horsLigne = false, ActionsEditeur())
    }

    @Test fun `fenetre deux versions`() = dessiner("17-deux-versions") {
        val ici = Exemples.notes[0]
        val ailleurs = ici.copy(id = 99, contenu = ici.contenu.replace("une fois* par semaine", "deux fois* par semaine"), modifie = ici.modifie - 1300)
        EcranAccueil(Exemples.notes, Exemples.prefs, Exemples.synchro, Exemples.enLigne, ActionsAccueil())
        // Le voile que la vraie fenêtre pose sur l'écran.
        Box(Modifier.fillMaxSize().background(Kit.couleurs.texte.copy(alpha = 0.45f)).padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
            ContenuConflit(ici, ailleurs, onDeux = {}, onIci = {}, onServeur = {})
        }
    }

    @Test fun `editeur en mode markdown`() = dessiner("07-mode-markdown") {
        val note = Exemples.notes[0]
        val editeur = Editeur(note.contenu).apply { changerMode(Mode.MARKDOWN) }
        EcranEditeur(NoteOuverte(note.id, note.categorie, EtatChamp(editeur), note.contenu), note, Exemples.prefs, horsLigne = false, ActionsEditeur())
    }

    @Test fun `editeur d'une liste de cases`() = dessiner("05-editeur-liste") {
        val note = Exemples.notes[3]
        EcranEditeur(NoteOuverte(note.id, note.categorie, EtatChamp(Editeur("- [ ] Beurre\n- [x] Farine\n")), note.contenu), note, Exemples.prefs, horsLigne = true, ActionsEditeur())
    }

    @Test fun reglages() = dessiner("12-reglages") {
        EcranReglages(Exemples.prefs.copy(verrouiller = true), Exemples.compte, "0.1.0", enAttente = 0, verrouPossible = true, onChanger = {}, onDeconnecter = {}, onAPropos = {}, onRetour = {})
    }

    @Test fun `a propos`() = dessiner("13-a-propos") {
        EcranAPropos("0.1.0", Exemples.compte.hote, onNouveautes = {}, onBibliotheques = {}, onLien = {}, onRetour = {})
    }

    @Test fun bibliotheques() = dessiner("13-bibliotheques") { EcranBibliotheques(onLien = {}, onRetour = {}) }

    @Test fun `quoi de neuf`() = dessiner("13-quoi-de-neuf") { EcranNouveautes(onRetour = {}) }

    /** L'écran du kit, avec les mots d'Indiana Notes, comme le montre [Appli]. */
    @Composable private fun Connexion(etat: EtatConnexion, adresse: String = "", onFermer: (() -> Unit)? = null) = EcranConnexion(
        painterResource(R.drawable.ic_trait), stringResource(R.string.nom_debut), stringResource(R.string.nom_fin),
        stringResource(R.string.connexion_phrase), stringResource(R.string.connexion_app_serveur), etat, adresse,
        onAdresse = {}, onConnecter = {}, onRouvrir = {}, onAnnuler = {}, signature = stringResource(R.string.signature), onFermer = onFermer,
    )

    @Test fun connexion() = dessiner("14-premiere-ouverture") { Connexion(EtatConnexion.Saisie()) }

    @Test fun `connexion en attente et en erreur`() {
        dessiner("14-connexion-attente") { Connexion(EtatConnexion.Attente("cloud.exemple.org")) }
        dessiner("14-connexion-erreur") { Connexion(EtatConnexion.Saisie(ErreurConnexion.APP_ABSENTE), "cloud.exemple.org") }
        dessiner("14-reconnexion-erreur") { Connexion(EtatConnexion.Saisie(ErreurConnexion.INTROUVABLE), "https://cloud.exemple.org", onFermer = {}) }
    }

    @Test fun deconnexion() = dessiner("12-deconnexion") {
        BoiteDeconnexion(stringResource(R.string.deconnexion_texte), onDeconnecter = {}, onAnnuler = {}, enAttente = 2)
    }

    @Test fun verrou() = dessiner("verrou") { EcranVerrou(onDeverrouiller = {}) }
}
