package io.github.auborddulit.indiananotes.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TexteTest {

    @Test fun `le titre est la premiere ligne sans symboles`() {
        assertEquals("Idées pour le potager", Texte.titre(POTAGER))
        assertEquals("Liste de courses", Texte.titre("\n\n# Liste de **courses**\n- pain"))
        assertEquals("pain", Texte.titre("- [ ] pain\n- [ ] lait"))
        assertEquals("", Texte.titre(""))
        assertEquals("", Texte.titre("\n  \n"))
        assertEquals("val x = 1", Texte.titre("```\nval x = 1\n```"))
    }

    @Test fun `l apercu ne repete pas le titre`() {
        val a = Texte.apercu(POTAGER, "Idées pour le potager")
        assertTrue(a.extrait.startsWith("Objectif : un potager facile à entretenir"))
        assertFalse(a.liste)
        assertEquals(4, a.nombreCases)
        assertEquals(2, a.cochees)
    }

    @Test fun `une note faite de cases montre ses premieres cases`() {
        val note = "Courses\n- [x] pain\n- [ ] lait\n- [ ] œufs\n- [ ] beurre\n- [ ] sel\n- [x] café"
        val a = Texte.apercu(note, "Courses")
        assertTrue(a.liste)
        assertEquals(
            listOf(Texte.Case("pain", true), Texte.Case("lait", false), Texte.Case("œufs", false), Texte.Case("beurre", false)),
            a.cases,
        )
        assertEquals(6, a.nombreCases)
        assertEquals(2, a.cochees)
    }

    @Test fun `une note qui commence par une case est une liste`() {
        val a = Texte.apercu("- [ ] pain\n- [x] lait", "pain")
        assertTrue(a.liste)
        assertEquals(2, a.cases.size)
    }

    @Test fun `une note vide a un apercu vide`() {
        val a = Texte.apercu("", "")
        assertEquals("", a.extrait)
        assertFalse(a.liste)
    }

    @Test fun `le texte de recherche n a pas de symboles`() {
        assertEquals("Titre\nun mot gras\ncase\ncode", Texte.recherche("# Titre\nun **mot** gras\n- [x] case\n```\ncode\n```"))
    }

    @Test fun `le texte partage n a pas de symboles`() {
        assertEquals(
            "Courses\n☑ pain\n☐ lait\n• un mot gras\nvoir le site (https://example.org)\n> citation\ncode",
            Texte.simple("# Courses\n- [x] pain\n- [ ] lait\n- un **mot** gras\nvoir [le site](https://example.org)\n> citation\n```\ncode\n```\n"),
        )
    }
}
