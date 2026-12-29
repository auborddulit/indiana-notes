package io.github.auborddulit.indiananotes.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitTheme
import io.github.auborddulit.kit.ModeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Deux choix du propriétaire essayés comme sur un téléphone : la fenêtre « Cette note a changé à
 * deux endroits », et l'appui long sur une pastille de filtre. Données inventées.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fr-w390dp-h844dp-xhdpi")
class ChoixALEcranTest {

    @get:Rule(order = 0)
    val activite = object : TestWatcher() {
        override fun starting(description: Description?) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val regle = createComposeRule()

    private fun montrer(contenu: @Composable () -> Unit) {
        regle.setContent {
            KitTheme(mode = ModeTheme.CLAIR, accent = Accent.SARCELLE) {
                Box(Modifier.fillMaxSize().background(Kit.couleurs.fond)) { contenu() }
            }
        }
        regle.waitForIdle()
    }

    private val maintenant = System.currentTimeMillis() / 1000
    private val ici = Note(id = 1, titre = "Potager", contenu = "Potager\n- arrosé **deux fois** par semaine\n- pailler", modifie = maintenant)
    private val ailleurs = Note(id = 2, titre = "Potager (autre version)", contenu = "Potager\n- arrosé une fois, le dimanche\n- pailler", modifie = maintenant)

    @Test fun `la fenetre montre ce qui distingue chaque version, sans symboles`() {
        montrer { ContenuConflit(ici, ailleurs, onDeux = {}, onIci = {}, onServeur = {}) }
        regle.onNodeWithText("Cette note a changé à deux endroits").assertIsDisplayed()
        regle.onNodeWithText("« Potager » a été modifiée sur ce téléphone et ailleurs.").assertIsDisplayed()
        regle.onNodeWithText("…• arrosé deux fois par semaine", useUnmergedTree = true).assertIsDisplayed()
        regle.onNodeWithText("…• arrosé une fois, le dimanche", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun `chaque bouton de la fenetre donne sa reponse`() {
        val reponses = ArrayList<String>()
        montrer { ContenuConflit(ici, ailleurs, onDeux = { reponses += "deux" }, onIci = { reponses += "ici" }, onServeur = { reponses += "serveur" }) }
        regle.onNodeWithText("Garder celle du serveur").performClick()
        regle.onNodeWithText("Garder celle du téléphone").performClick()
        regle.onNodeWithText("Garder les deux").performClick()
        assertEquals(listOf("serveur", "ici", "deux"), reponses)
    }

    @Test fun `une version qui n'a plus rien a cet endroit le dit`() {
        montrer { ContenuConflit(ici.copy(contenu = "Potager\n- pailler\n- semer"), ici.copy(id = 2, contenu = "Potager\n- pailler"), {}, {}, {}) }
        regle.onNodeWithText("…• semer", useUnmergedTree = true).assertIsDisplayed()
        regle.onNodeWithText("Rien à cet endroit", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun `un appui long sur la pastille d'une categorie demande sa fiche, un appui court filtre toujours`() {
        val fiches = ArrayList<String>()
        val filtres = ArrayList<Filtre>()
        montrer { Filtres(Filtre.Toutes, listOf("Perso", "Travail"), emptyMap(), { filtres += it }, onAppuiLong = { fiches += it }) }

        regle.onNodeWithText("Travail").performTouchInput { longClick() }
        regle.waitForIdle()
        assertEquals(listOf("Travail"), fiches)
        assertEquals(emptyList<Filtre>(), filtres)

        regle.onNodeWithText("Perso").performClick()
        assertEquals(listOf<Filtre>(Filtre.Categorie("Perso")), filtres)

        // « Toutes » et « Favoris » ne sont pas des catégories : pas de fiche.
        regle.onNodeWithText("Favoris").performTouchInput { longClick() }
        regle.waitForIdle()
        assertEquals(listOf("Travail"), fiches)
    }

    @Test fun `sans fiche a ouvrir, la pastille filtre comme avant`() {
        val filtres = ArrayList<Filtre>()
        montrer { Filtres(Filtre.Toutes, listOf("Perso"), emptyMap(), { filtres += it }) }
        regle.onNodeWithText("Perso").performClick()
        assertEquals(listOf<Filtre>(Filtre.Categorie("Perso")), filtres)
    }
}
