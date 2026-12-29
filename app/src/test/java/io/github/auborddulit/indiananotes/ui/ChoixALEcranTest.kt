package io.github.auborddulit.indiananotes.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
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
 * Un choix du propriétaire essayé comme sur un téléphone : l'appui long sur une pastille de filtre.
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
