package io.github.auborddulit.indiananotes

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * L'app entière démarre, avec son vrai manifeste et sa vraie session : sans compte, elle montre
 * l'écran de connexion. (Aucun appel au réseau dans ces essais.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LancementTest {

    @get:Rule
    val regle = createEmptyComposeRule()

    @Test fun `sans compte, l'app s'ouvre sur la connexion`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            regle.onNodeWithText("Server address").performScrollTo().assertIsDisplayed()
            regle.onNodeWithText("Log in").performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun `un texte partage sans compte ne fait pas planter l'app`() {
        val envoi = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Une idée à noter")
        ActivityScenario.launch<MainActivity>(envoi).use {
            regle.onNodeWithText("Log in").performScrollTo().assertIsDisplayed()
        }
    }
}
