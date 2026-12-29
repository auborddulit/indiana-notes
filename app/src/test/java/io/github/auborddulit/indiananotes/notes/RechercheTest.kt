package io.github.auborddulit.indiananotes.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RechercheTest {

    private fun note(id: Long, contenu: String, categorie: String = "", modifie: Long = id, etat: Etat = Etat.PROPRE) =
        Note(id = id, titre = contenu.lineSequence().first().removePrefix("# "), contenu = contenu, categorie = categorie, modifie = modifie, etat = etat)

    private val notes = listOf(
        note(1, "# Courses\n- [ ] pain complet\n- [ ] lait", "Perso", modifie = 300),
        note(2, "Recette du pain\nFarine, eau, sel et **levain**. Laisser lever une nuit entière avant de façonner le pâton.", "Cuisine", modifie = 200),
        note(3, "Été à la mer\nPenser à la crème solaire.", "Perso", modifie = 100),
        note(4, "Réunion\nOrdre du jour", "Travail", modifie = 400),
    )

    private fun ids(requete: String, tri: Tri = Tri.RECENTES) = Recherche().chercher(notes, requete, tri).map { it.note.id }

    @Test fun `la recherche trouve dans le titre et dans le texte`() {
        assertEquals(listOf(1L, 2L), ids("pain"))
        assertEquals(listOf(2L), ids("levain"))
    }

    @Test fun `la recherche ignore les majuscules et les accents`() {
        assertEquals(listOf(3L), ids("ete"))
        assertEquals(listOf(3L), ids("ÉTÉ"))
        assertEquals(listOf(4L), ids("reunion"))
        assertEquals(listOf(3L), ids("crême"))
    }

    @Test fun `tous les mots doivent etre dans la note`() {
        assertEquals(listOf(2L), ids("pain farine"))
        assertEquals(emptyList<Long>(), ids("pain mer"))
    }

    @Test fun `la recherche trouve aussi par le nom de la categorie`() {
        assertEquals(listOf(4L), ids("travail"))
    }

    @Test fun `la recherche ne voit pas les symboles`() {
        assertEquals(emptyList<Long>(), ids("**levain**"))
        assertEquals(listOf(2L), ids("et levain"))
    }

    @Test fun `une recherche vide rend toutes les notes`() {
        assertEquals(listOf(4L, 1L, 2L, 3L), ids(""))
        assertEquals(listOf(4L, 1L, 2L, 3L), ids("   "))
    }

    @Test fun `les tris`() {
        assertEquals(listOf(1L, 2L), ids("pain", Tri.RECENTES))
        assertEquals(listOf(2L, 1L), ids("pain", Tri.ANCIENNES))
        assertEquals(listOf(1L, 3L, 2L, 4L), ids("", Tri.ALPHABETIQUE))
    }

    @Test fun `une note supprimee n est pas trouvee`() {
        val avecSupprimee = notes + note(5, "pain perdu", etat = Etat.SUPPRESSION_EN_ATTENTE) + note(6, "pain rassis", etat = Etat.SUPPRIMEE)
        assertEquals(listOf(1L, 2L), Recherche().chercher(avecSupprimee, "pain", Tri.RECENTES).map { it.note.id })
    }

    @Test fun `le mot cherche est surligne dans le titre et dans l extrait`() {
        val r = Recherche().chercher(notes, "pain", Tri.RECENTES)
        val courses = r[0]
        assertEquals(emptyList<Passage>(), courses.dansTitre)
        assertEquals("pain complet lait", courses.extrait)
        assertEquals(listOf(Passage(0, 4)), courses.dansExtrait)
        val recette = r[1]
        assertEquals(listOf(Passage(11, 15)), recette.dansTitre)
        assertTrue(recette.extrait.startsWith("Farine, eau, sel et levain."))
        assertEquals(emptyList<Passage>(), recette.dansExtrait)
    }

    @Test fun `l extrait commence pres du mot trouve`() {
        val r = Recherche().chercher(notes, "pâton", Tri.RECENTES).single()
        assertTrue(r.extrait, r.extrait.startsWith("…"))
        val p = r.dansExtrait.single()
        assertEquals("pâton", r.extrait.substring(p.debut, p.fin))
    }

    @Test fun `le surlignage suit les accents du texte`() {
        val r = Recherche().chercher(notes, "ete creme", Tri.RECENTES).single()
        assertEquals("Été", r.note.titre.substring(r.dansTitre[0].debut, r.dansTitre[0].fin))
        val p = r.dansExtrait.single()
        assertEquals("crème", r.extrait.substring(p.debut, p.fin))
    }

    @Test fun `des passages qui se chevauchent sont reunis`() {
        assertEquals(listOf(Passage(0, 5)), Recherche.passages("abcde", listOf("abc", "cde")))
        assertEquals(listOf(Passage(0, 2), Passage(3, 5)), Recherche.passages("ab ab", listOf("ab")))
    }

    @Test fun `la recherche garde son texte en memoire et suit les changements`() {
        val recherche = Recherche()
        assertEquals(1, recherche.chercher(notes, "levain", Tri.RECENTES).size)
        val changees = notes.map { if (it.id == 2L) it.copy(contenu = "Recette du pain\nSans levure.") else it }
        assertEquals(0, recherche.chercher(changees, "levain", Tri.RECENTES).size)
        assertEquals(1, recherche.chercher(changees, "levure", Tri.RECENTES).size)
    }
}
