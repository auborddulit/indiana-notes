package io.github.auborddulit.indiananotes.editeur

import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.indiananotes.markdown.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MdTest {

    private fun etat(texte: String, repere: String? = null): EtatMd {
        if (repere == null) return EtatMd(texte, Plage.curseur(texte.length))
        val i = texte.indexOf(repere)
        return EtatMd(texte, Plage(i, i + repere.length))
    }

    private fun EtatMd.entree(): EtatMd =
        Md.saisir(this, texte.substring(0, sel.debut) + "\n" + texte.substring(sel.fin), Plage.curseur(sel.debut + 1))

    @Test fun `entree continue une liste`() {
        assertEquals("- un\n- ", etat("- un").entree().texte)
        assertEquals("* un\n* ", etat("* un").entree().texte)
        assertEquals("- [x] un\n- [ ] ", etat("- [x] un").entree().texte)
        assertEquals("  3. un\n  4. ", etat("  3. un").entree().texte)
        assertEquals("> un\n> ", etat("> un").entree().texte)
        assertEquals(Plage.curseur(7), etat("- un").entree().sel)
    }

    @Test fun `entree sur un element vide retire le symbole`() {
        assertEquals("- un\n", etat("- un\n- ").entree().texte)
        assertEquals("", etat("- [ ] ").entree().texte)
    }

    @Test fun `entree ailleurs ajoute une simple ligne`() {
        assertEquals("# Titre\n", etat("# Titre").entree().texte)
        assertEquals("```\ncode\n", etat("```\ncode").entree().texte)
        assertEquals("texte\n", etat("texte").entree().texte)
    }

    @Test fun `gras italique et code entourent la selection puis se retirent`() {
        val gras = Md.entourer(etat("un mot ici", "mot"), Style.GRAS)
        assertEquals("un **mot** ici", gras.texte)
        assertEquals(Plage(5, 8), gras.sel)
        assertEquals("un mot ici", Md.entourer(gras, Style.GRAS).texte)
        val italique = Md.entourer(etat("un mot ici", "mot"), Style.ITALIQUE)
        assertEquals("un *mot* ici", italique.texte)
        assertEquals("un mot ici", Md.entourer(italique, Style.ITALIQUE).texte)
        assertEquals("un `mot` ici", Md.entourer(etat("un mot ici", "mot"), Style.CODE).texte)
        // Mettre en italique un mot déjà en gras ajoute l'italique au lieu de retirer une étoile.
        assertEquals("un ***mot*** ici", Md.entourer(gras, Style.ITALIQUE).texte)
    }

    @Test fun `la barre d outils ajoute ou retire le symbole de debut de ligne`() {
        val e = etat("un\ndeux", "deux")
        assertEquals("un\n# deux", Md.prefixer(e, Genre.H1, false).texte)
        assertEquals("un\n- deux", Md.prefixer(e, Genre.PUCE, true).texte)
        assertEquals("un\n- [ ] deux", Md.prefixer(e, Genre.CASE, true).texte)
        assertEquals("un\n> deux", Md.prefixer(e, Genre.CITATION, true).texte)
        val puce = Md.prefixer(e, Genre.PUCE, true)
        assertEquals("un\ndeux", Md.prefixer(puce, Genre.PUCE, true).texte)
        assertEquals("un\n## deux", Md.prefixer(puce, Genre.H2, false).texte)
        assertEquals("un\ndeux", Md.prefixer(Md.prefixer(e, Genre.H1, false), Genre.P, false).texte)
        // La sélection suit le texte.
        assertEquals(Plage(5, 9), puce.sel)
        assertEquals(Genre.PUCE, Md.genreCourant(puce))
    }

    @Test fun `le symbole se pose sur toutes les lignes selectionnees`() {
        val e = Md.prefixer(EtatMd("un\ndeux\ntrois", Plage(1, 5)), Genre.CASE, true)
        assertEquals("- [ ] un\n- [ ] deux\ntrois", e.texte)
    }

    @Test fun `le bouton code entoure les lignes`() {
        val e = Md.blocDeCode(etat("un\ndeux\ntrois", "deux"))
        assertEquals("un\n```\ndeux\n```\ntrois", e.texte)
        assertEquals(Plage(7, 11), e.sel)
        // Dans un bloc de code, le bouton ne fait rien.
        assertEquals(e, Md.blocDeCode(e))
        assertEquals(e, Md.prefixer(e, Genre.PUCE, true))
    }

    @Test fun `le bouton lien ecrit le lien et selectionne l adresse`() {
        val e = Md.lien(etat("voir le site", "le site"))
        assertEquals("voir [le site](https://)", e.texte)
        assertEquals("https://", e.texte.substring(e.sel.debut, e.sel.fin))
    }

    @Test fun `les symboles sont reperes pour etre grises`() {
        val texte = "# Titre\nun **mot** et \\*\n- [x] fait\n```\ncode\n```"
        val decor = Md.decor(texte)
        fun morceaux(sorte: Sorte) = decor.filter { it.sorte == sorte }.map { texte.substring(it.debut, it.fin) }
        assertEquals(listOf("# ", "**", "**", "\\", "- [x] ", "```", "```"), morceaux(Sorte.SYMBOLE))
        assertEquals(listOf("Titre"), morceaux(Sorte.H1))
        assertEquals(listOf("mot"), morceaux(Sorte.GRAS))
        assertEquals(listOf("fait"), morceaux(Sorte.COCHEE))
        assertEquals(listOf("```", "code", "```"), morceaux(Sorte.CODE_BLOC))
        assertTrue(decor.all { it.debut < it.fin && it.fin <= texte.length })
    }
}
