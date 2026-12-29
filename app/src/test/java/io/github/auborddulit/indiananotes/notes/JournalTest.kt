package io.github.auborddulit.indiananotes.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JournalTest {
    private val journal = """
        # Quoi de neuf · What's new

        Une phrase d'introduction.

        ## 0.2 — janvier 2027

        ### Français

        - Une **nouveauté** avec un [lien](https://example.org).
        - Une phrase
          sur deux lignes.

        ### English

        - Something `new`.

        ## 0.1 — décembre 2026

        ### Français

        - Première version.

        ## Versions précédentes

        Rien.
    """.trimIndent()

    @Test fun `le journal se lit en francais`() {
        val versions = Journal.lire(journal, francais = true)
        assertEquals(listOf("0.2 — janvier 2027", "0.1 — décembre 2026"), versions.map { it.titre })
        assertEquals(listOf("Une nouveauté avec un lien.", "Une phrase sur deux lignes."), versions[0].changements)
    }

    @Test fun `le journal se lit en anglais avec le mois traduit`() {
        val versions = Journal.lire(journal, francais = false)
        assertEquals(listOf("0.2 — January 2027", "0.1 — December 2026"), versions.map { it.titre })
        assertEquals(listOf("Something new."), versions[0].changements)
        // Une version écrite dans une seule langue est donnée dans celle-là.
        assertEquals(listOf("Première version."), versions[1].changements)
    }

    @Test fun `un fichier mal forme donne une liste vide`() {
        assertTrue(Journal.lire("", true).isEmpty())
        assertTrue(Journal.lire("- sans titre\n### Français\n- rien", true).isEmpty())
    }

    @Test fun `le vrai journal du depot a une version dans les deux langues`() {
        // Les essais tournent depuis `app/` (Gradle Android) ou depuis `outils/tests-jvm/`.
        val fichier = listOf("../CHANGELOG.md", "../../CHANGELOG.md", "CHANGELOG.md").map { File(it) }.firstOrNull { it.exists() } ?: return
        val texte = fichier.readText()
        val fr = Journal.lire(texte, francais = true)
        val en = Journal.lire(texte, francais = false)
        assertTrue(fr.isNotEmpty())
        assertEquals(fr.size, en.size)
        assertTrue(fr.zip(en).all { (a, b) -> a.changements.size == b.changements.size })
    }
}
