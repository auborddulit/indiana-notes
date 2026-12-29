package io.github.auborddulit.indiananotes.editeur

import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.indiananotes.markdown.POTAGER
import io.github.auborddulit.indiananotes.markdown.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditeurTest {

    private var heure = 0L
    private fun editeur(markdown: String) = Editeur(markdown) { heure }

    private fun Editeur.taper(texte: String, pause: Long = 100) {
        for (c in texte) {
            heure += pause
            val t = this.texte
            saisir(t.substring(0, selection.debut) + c + t.substring(selection.fin), Plage.curseur(selection.debut + 1))
        }
    }

    private fun Editeur.selectionner(repere: String) {
        val i = texte.indexOf(repere)
        saisir(texte, Plage(i, i + repere.length))
    }

    @Test fun `ouvrir puis refermer sans rien changer ne modifie rien`() {
        val e = editeur(POTAGER)
        assertEquals(POTAGER, e.markdown())
        e.changerMode(Mode.MARKDOWN)
        assertEquals(POTAGER, e.markdown())
        assertEquals(POTAGER, e.texte)
        e.changerMode(Mode.RICHE)
        assertEquals(POTAGER, e.markdown())
        assertFalse(e.peutAnnuler)
    }

    @Test fun `annuler et retablir la frappe`() {
        val e = editeur("un")
        e.saisir("un", Plage.curseur(2))
        e.taper(" mot")
        assertEquals("un mot", e.markdown())
        assertTrue(e.peutAnnuler)
        e.annuler()
        assertEquals("un", e.markdown())
        assertFalse(e.peutAnnuler)
        assertTrue(e.peutRetablir)
        e.retablir()
        assertEquals("un mot", e.markdown())
    }

    @Test fun `une pause dans la frappe fait deux etapes a annuler`() {
        val e = editeur("")
        e.taper("un")
        heure += 2000
        e.taper(" mot")
        e.annuler()
        assertEquals("un", e.markdown())
        e.annuler()
        assertEquals("", e.markdown())
    }

    @Test fun `annuler et retablir marchent pour chaque action mise en forme comprise`() {
        val e = editeur("un mot\ndeux")
        e.selectionner("mot")
        e.basculerStyle(Style.GRAS)
        assertEquals("un **mot**\ndeux", e.markdown())
        e.basculerGenre(Genre.CASE)
        assertEquals("- [ ] un **mot**\ndeux", e.markdown())
        e.cocher(0)
        assertEquals("- [x] un **mot**\ndeux", e.markdown())
        e.choisirGenre(Genre.H1)
        assertEquals("# un **mot**\ndeux", e.markdown())
        e.mettreLien("example.org")
        val tout = e.markdown()
        e.annuler(); assertEquals("# un **mot**\ndeux", e.markdown())
        e.annuler(); assertEquals("- [x] un **mot**\ndeux", e.markdown())
        e.annuler(); assertEquals("- [ ] un **mot**\ndeux", e.markdown())
        e.annuler(); assertEquals("un **mot**\ndeux", e.markdown())
        e.annuler(); assertEquals("un mot\ndeux", e.markdown())
        assertFalse(e.peutAnnuler)
        repeat(5) { e.retablir() }
        assertEquals(tout, e.markdown())
        assertFalse(e.peutRetablir)
    }

    @Test fun `une action apres avoir annule efface ce qui pouvait etre retabli`() {
        val e = editeur("un")
        e.saisir("un", Plage.curseur(2))
        e.taper("x")
        e.annuler()
        e.taper("y")
        assertFalse(e.peutRetablir)
        assertEquals("uny", e.markdown())
    }

    @Test fun `une action sans effet ne s ajoute pas a l historique`() {
        val e = editeur("# Titre")
        e.selectionner("Titre")
        assertFalse(e.basculerStyle(Style.GRAS))
        assertFalse(e.choisirGenre(Genre.H1))
        assertFalse(e.cocher(0))
        assertFalse(e.peutAnnuler)
    }

    @Test fun `la frappe juste apres une action ne s y fond pas`() {
        val e = editeur("mot")
        e.selectionner("mot")
        e.basculerStyle(Style.GRAS)
        e.saisir(e.texte, Plage.curseur(3))
        e.taper("s")
        e.annuler()
        assertEquals("**mot**", e.markdown())
    }

    @Test fun `le mode Markdown montre le fichier et la barre y ajoute les symboles`() {
        val e = editeur("un mot\ndeux")
        e.changerMode(Mode.MARKDOWN)
        assertEquals("un mot\ndeux", e.texte)
        e.selectionner("mot")
        e.basculerStyle(Style.GRAS)
        assertEquals("un **mot**\ndeux", e.texte)
        e.basculerGenre(Genre.PUCE)
        assertEquals("- un **mot**\ndeux", e.texte)
        e.basculerGenre(Genre.CODE)
        assertEquals("```\n- un **mot**\n```\ndeux", e.texte)
        e.annuler()
        assertEquals("- un **mot**\ndeux", e.texte)
        e.changerMode(Mode.RICHE)
        assertEquals("un mot\ndeux", e.texte)
        assertEquals("- un **mot**\ndeux", e.markdown())
        assertEquals(Genre.PUCE, e.genreCourant)
    }

    @Test fun `annuler traverse le changement de mode`() {
        val e = editeur("un")
        e.saisir("un", Plage.curseur(2))
        e.taper("x")
        e.changerMode(Mode.MARKDOWN)
        e.annuler()
        assertEquals("un", e.texte)
        e.retablir()
        assertEquals("unx", e.texte)
    }

    @Test fun `ce qui est tape en mode Markdown met en forme`() {
        val e = editeur("")
        e.changerMode(Mode.MARKDOWN)
        e.taper("## Titre")
        e.changerMode(Mode.RICHE)
        assertEquals("Titre", e.texte)
        assertEquals(Genre.H2, e.genreCourant)
        assertEquals("## Titre", e.markdown())
    }

    @Test fun `coller et couper`() {
        val e = editeur("un mot")
        e.selectionner("mot")
        e.coller("**chat**\nchien")
        assertEquals("un \\*\\*chat\\*\\*\nchien", e.markdown())
        e.annuler()
        assertEquals("un mot", e.markdown())
        e.selectionner(" mot")
        assertTrue(e.effacerSelection())
        assertEquals("un", e.markdown())
    }

    @Test fun `ecrire sous un bloc de code`() {
        val e = editeur("```\ncode\n```")
        assertTrue(e.ecrireSousLeCode())
        e.taper("suite")
        assertEquals("```\ncode\n```\nsuite", e.markdown())
        assertFalse(e.ecrireSousLeCode())
    }

    @Test fun `une version arrivee du serveur remplace la note`() {
        val e = editeur("un")
        e.saisir("un", Plage.curseur(2))
        e.taper("x")
        e.remplacerTout("# Autre")
        assertEquals("# Autre", e.markdown())
        assertFalse(e.peutAnnuler)
    }
}
