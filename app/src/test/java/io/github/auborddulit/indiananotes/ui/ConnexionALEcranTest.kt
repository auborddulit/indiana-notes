package io.github.auborddulit.indiananotes.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.EcranConnexion
import io.github.auborddulit.kit.ErreurConnexion
import io.github.auborddulit.kit.EtatConnexion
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

/** L'écran de connexion du kit, avec les mots d'Indiana Notes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fr-w390dp-h844dp-xhdpi")
class ConnexionALEcranTest {

    @get:Rule(order = 0)
    val activite = object : TestWatcher() {
        override fun starting(description: Description?) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val regle = createComposeRule()

    private var mode by mutableStateOf(ModeTheme.CLAIR)

    private fun montrer(etat: EtatConnexion, onFermer: (() -> Unit)? = null) = regle.setContent {
        KitTheme(mode = mode, accent = Accent.TORRENT) {
            Box(Modifier.fillMaxSize().background(Kit.couleurs.fond)) {
                EcranConnexion(
                    painterResource(R.drawable.ic_trait), stringResource(R.string.nom_debut), stringResource(R.string.nom_fin),
                    stringResource(R.string.connexion_phrase), stringResource(R.string.connexion_app_serveur), etat, "https://cloud.exemple.org",
                    onAdresse = {}, onConnecter = {}, onRouvrir = {}, onAnnuler = {}, onFermer = onFermer,
                )
            }
        }
    }

    // Un cercle tourne sans fin sur cet écran : l'horloge est arrêtée, sinon l'image attendrait qu'il s'arrête.
    @Test fun `l attente du navigateur`() {
        regle.mainClock.autoAdvance = false
        montrer(EtatConnexion.Attente("cloud.exemple.org"))
        for ((suffixe, choisi) in listOf("clair" to ModeTheme.CLAIR, "sombre" to ModeTheme.SOMBRE)) {
            mode = choisi
            regle.mainClock.advanceTimeBy(500)
            regle.onRoot().captureRoboImage("build/outputs/roborazzi/14-connexion-attente-$suffixe.png")
        }
        regle.onNodeWithText("cloud.exemple.org").assertIsDisplayed()
    }

    @Test fun `une reconnexion refusee laisse revenir aux notes`() {
        var retours = 0
        montrer(EtatConnexion.Saisie(ErreurConnexion.INTROUVABLE), onFermer = { retours++ })
        regle.onNodeWithText("Annuler").performScrollTo().performClick()
        assertEquals(1, retours)
    }

    @Test fun `a la premiere connexion il n y a rien a annuler`() {
        montrer(EtatConnexion.Saisie())
        regle.onNodeWithText("Annuler").assertDoesNotExist()
    }
}
