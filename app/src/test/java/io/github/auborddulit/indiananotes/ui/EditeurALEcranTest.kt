package io.github.auborddulit.indiananotes.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.test.core.app.ApplicationProvider
import io.github.auborddulit.indiananotes.editeur.Editeur
import io.github.auborddulit.indiananotes.editeur.Mode
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.ui.editeur.ActionsEditeur
import io.github.auborddulit.indiananotes.ui.editeur.EcranEditeur
import io.github.auborddulit.indiananotes.ui.editeur.EtatChamp
import io.github.auborddulit.indiananotes.ui.editeur.NoteOuverte
import io.github.auborddulit.indiananotes.ui.editeur.auBout
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitTheme
import io.github.auborddulit.kit.ModeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
 * L'éditeur essayé comme sur un téléphone : on tape dans le vrai champ de texte, on appuie sur les
 * vrais boutons, et on regarde le Markdown qui en sort. Les règles elles-mêmes sont essayées plus
 * finement dans `editeur/RicheTest` ; ici on vérifie que l'écran les branche bien.
 */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w390dp-h844dp-xhdpi")
class EditeurALEcranTest {

    @get:Rule(order = 0)
    val activite = object : TestWatcher() {
        override fun starting(description: Description?) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val regle = createComposeRule()

    private val enregistrements = ArrayList<String>()

    private fun ouvrir(markdown: String, curseurALaFin: Boolean = true): Editeur {
        val editeur = Editeur(markdown)
        val champ = EtatChamp(editeur)
        if (curseurALaFin) champ.auBout()
        val ouverte = NoteOuverte(1, "", champ, markdown)
        val note = Note(id = 1, contenu = markdown, modifie = System.currentTimeMillis() / 1000)
        regle.setContent {
            KitTheme(mode = ModeTheme.CLAIR, accent = Accent.SARCELLE) {
                Box(Modifier.fillMaxSize().background(Kit.couleurs.fond)) {
                    EcranEditeur(ouverte, note, Exemples.prefs, horsLigne = false, ActionsEditeur(onEnregistrer = { enregistrements.add(it); ouverte.enregistre = it }))
                }
            }
        }
        regle.waitForIdle()
        return editeur
    }

    private val champ get() = regle.onNode(hasSetTextAction())

    @Test fun `ce qu'on tape arrive dans la note et s'enregistre tout seul`() {
        val editeur = ouvrir("Courses\n")
        champ.performTextInput("pain")
        regle.waitForIdle()
        assertEquals("Courses\npain", editeur.markdown())
        regle.mainClock.advanceTimeBy(700)
        regle.waitForIdle()
        assertEquals(listOf("Courses\npain"), enregistrements)
        regle.onNodeWithText("Saved").assertIsDisplayed()
    }

    @Test fun `une note ouverte sans y toucher n'est pas enregistree`() {
        ouvrir("Titre\n\n* une *liste* à l'ancienne\n\n| a | b |\n|---|---|\n")
        regle.mainClock.advanceTimeBy(2000)
        regle.waitForIdle()
        assertTrue(enregistrements.isEmpty())
    }

    @Test fun `des symboles tapes restent du texte`() {
        val editeur = ouvrir("")
        champ.performTextInput("## pas un titre et *pas* de l'italique")
        regle.waitForIdle()
        assertEquals("\\## pas un titre et \\*pas\\* de l'italique", editeur.markdown())
    }

    @Test fun `le bouton de liste a puces change le paragraphe, un second appui le remet en texte`() {
        val editeur = ouvrir("Courses\npain")
        regle.onNodeWithContentDescription("Bulleted list").performClick()
        regle.waitForIdle()
        assertEquals("Courses\n- pain", editeur.markdown())
        regle.onNodeWithContentDescription("Bulleted list").performClick()
        regle.waitForIdle()
        assertEquals("Courses\npain", editeur.markdown())
    }

    @Test fun `entree dans une liste de cases cree la case suivante`() {
        val editeur = ouvrir("Courses\n- [ ] pain")
        champ.performTextInput("\n")
        champ.performTextInput("lait")
        regle.waitForIdle()
        assertEquals("Courses\n- [ ] pain\n- [ ] lait", editeur.markdown())
    }

    @Test fun `un appui sur une case la coche`() {
        val editeur = ouvrir("Courses\n- [ ] pain\n- [x] lait")
        regle.onNodeWithContentDescription("pain, not checked").performClick()
        regle.waitForIdle()
        assertEquals("Courses\n- [x] pain\n- [x] lait", editeur.markdown())
        regle.onNodeWithContentDescription("lait, checked").performClick()
        regle.waitForIdle()
        assertEquals("Courses\n- [x] pain\n- [ ] lait", editeur.markdown())
    }

    @Test fun `la bulle met la selection en gras, un second appui le retire, annuler y revient`() {
        val editeur = ouvrir("Un potager facile", curseurALaFin = false)
        champ.performTextInputSelection(TextRange(11, 17))
        regle.waitForIdle()
        regle.onNodeWithContentDescription("Bold").performClick()
        regle.waitForIdle()
        assertEquals("Un potager **facile**", editeur.markdown())
        regle.onNodeWithContentDescription("Bold").performClick()
        regle.waitForIdle()
        assertEquals("Un potager facile", editeur.markdown())
        regle.onNodeWithContentDescription("Undo").performClick()
        regle.waitForIdle()
        assertEquals("Un potager **facile**", editeur.markdown())
        regle.onNodeWithContentDescription("Redo").performClick()
        regle.waitForIdle()
        assertEquals("Un potager facile", editeur.markdown())
    }

    @Test fun `le menu Aa fait un titre`() {
        val editeur = ouvrir("Courses\nLégumes")
        regle.onNodeWithContentDescription("Paragraph style").performClick()
        regle.onNodeWithText("Subheading").performClick()
        regle.waitForIdle()
        assertEquals("Courses\n## Légumes", editeur.markdown())
    }

    @Test fun `le menu Aa fait un petit titre, puis le remet en texte`() {
        val editeur = ouvrir("Courses\nLégumes")
        regle.onNodeWithContentDescription("Paragraph style").performClick()
        regle.onNodeWithText("Small heading").performClick()
        regle.waitForIdle()
        assertEquals("Courses\n### Légumes", editeur.markdown())
        regle.onNodeWithContentDescription("Paragraph style").performClick()
        regle.onNodeWithText("Text").performClick()
        regle.waitForIdle()
        assertEquals("Courses\nLégumes", editeur.markdown())
    }

    @Test fun `le mode Markdown montre les symboles, Terminer revient au texte riche sans rien changer`() {
        val markdown = "Courses\n- [ ] **pain** complet"
        val editeur = ouvrir(markdown)
        regle.onNodeWithContentDescription("More options").performClick()
        regle.onNodeWithText("Edit as Markdown").performClick()
        regle.waitForIdle()
        assertEquals(Mode.MARKDOWN, editeur.mode)
        assertEquals(markdown, editeur.texte)
        regle.onNodeWithText("Done").performClick()
        regle.waitForIdle()
        assertEquals(Mode.RICHE, editeur.mode)
        assertEquals(markdown, editeur.markdown())
        regle.mainClock.advanceTimeBy(2000)
        assertTrue(enregistrements.isEmpty())
    }

    @Test fun `un appui a droite d'une ligne place le curseur a la fin de cette ligne`() {
        val editeur = ouvrir("Courses\npain\nlait", curseurALaFin = false)
        // Tout à droite de la deuxième ligne de texte (« pain ») : le curseur doit être après « pain », pas au début de « lait ».
        champ.performTouchInput { click(Offset(width - 30f, 0f).copy(y = hauteurDeLigne(1))) }
        regle.waitForIdle()
        assertEquals("Courses\npain".length, editeur.selection.debut)
        champ.performTextInput("s")
        regle.waitForIdle()
        assertEquals("Courses\npains\nlait", editeur.markdown())
    }

    /** Le milieu, en pixels, de la ligne de texte numéro [ligne] du paragraphe correspondant (la ligne sous le titre est celle de la catégorie). */
    private fun hauteurDeLigne(ligne: Int): Float {
        // Ligne 0 : le titre (36 sp) ; puis la ligne de la catégorie ; puis les lignes de texte de 27 sp.
        val densite = 2f
        return (36 + 27 + 27 * (ligne - 1) + 13) * densite
    }
}
