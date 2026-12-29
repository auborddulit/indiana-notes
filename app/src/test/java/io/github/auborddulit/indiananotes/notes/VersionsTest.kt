package io.github.auborddulit.indiananotes.notes

import org.junit.Assert.assertEquals
import org.junit.Test

/** Ce que la fenêtre « quelle version garder ? » montre de chaque version. Données inventées. */
class VersionsTest {

    @Test
    fun `la premiere ligne qui differe est donnee pour chaque version`() {
        val ici = "Potager\narrosé deux fois par semaine.\nPailler"
        val ailleurs = "Potager\narrosé une fois, le dimanche.\nPailler"
        assertEquals("arrosé deux fois par semaine." to "arrosé une fois, le dimanche.", Versions.premiereDifference(ici, ailleurs))
    }

    @Test
    fun `une ligne ajoutee a la fin se voit d'un seul cote`() {
        assertEquals("Lait" to "", Versions.premiereDifference("Courses\nPain\nLait", "Courses\nPain"))
        assertEquals("" to "Fromage", Versions.premiereDifference("Courses\nPain", "Courses\nPain\nFromage"))
    }

    @Test
    fun `une ligne inseree decale la comparaison a cet endroit`() {
        assertEquals("Beurre" to "Pain", Versions.premiereDifference("Courses\nBeurre\nPain", "Courses\nPain"))
    }

    @Test
    fun `les lignes vides et les espaces du bord ne comptent pas`() {
        assertEquals("" to "", Versions.premiereDifference("Courses\n\n  Pain  \n", "Courses\nPain"))
        assertEquals("Lait" to "Riz", Versions.premiereDifference("Courses\n\n\nLait", "Courses\nRiz"))
    }

    @Test
    fun `des le titre si le titre differe`() {
        assertEquals("# Courses du samedi" to "# Courses", Versions.premiereDifference("# Courses du samedi\nPain", "# Courses\nPain"))
    }

    @Test
    fun `le debut commun de deux longues lignes est coupe a un mot entier`() {
        val a = "Objectif : un potager facile à entretenir, arrosé une fois par semaine."
        val b = "Objectif : un potager facile à entretenir, arrosé deux fois par semaine."
        assertEquals("entretenir, arrosé une fois par semaine." to "entretenir, arrosé deux fois par semaine.", Versions.resserrer(a, b))
    }

    @Test
    fun `deux lignes qui different vite restent entieres`() {
        assertEquals("Pain complet" to "Pain de mie", Versions.resserrer("Pain complet", "Pain de mie"))
        assertEquals("Lait" to "", Versions.resserrer("Lait", ""))
        assertEquals("" to "", Versions.resserrer("", ""))
    }

    @Test
    fun `une ligne qui continue l'autre garde la fin de leur partie commune`() {
        val (a, b) = Versions.resserrer("Acheter du pain et du lait", "Acheter du pain et du lait demi-écrémé")
        // 26 caractères communs : il en reste au plus 16 devant, coupés à un mot entier.
        assertEquals("pain et du lait", a)
        assertEquals("pain et du lait demi-écrémé", b)
    }

    @Test
    fun `un long mot commun sans espace n'est pas coupe`() {
        val a = "anticonstitutionnellement vrai"
        val b = "anticonstitutionnellement faux"
        assertEquals(a to b, Versions.resserrer(a, b))
    }

    @Test
    fun `deux textes vides`() {
        assertEquals("" to "", Versions.premiereDifference("", ""))
    }
}
