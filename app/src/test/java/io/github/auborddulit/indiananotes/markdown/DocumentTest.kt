package io.github.auborddulit.indiananotes.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** La note d'exemple du prototype de l'éditeur. */
val POTAGER = listOf(
    "Idées pour le potager",
    "Objectif : un potager **facile à entretenir**, arrosé *une fois* par semaine.",
    "## À planter en mars",
    "- [x] Tomates sous abri",
    "- [x] Radis",
    "- [ ] Petits pois",
    "- [ ] Commander le paillage",
    "## Conseils",
    "> Pailler dès avril pour garder l'humidité.",
    "- Semer en lignes espacées de `30 cm`",
    "- Suivre le [calendrier des semis](https://example.org/semis)",
    "```",
    "arrosage : 20 min",
    "fréquence : 2 fois par semaine",
    "```",
    "",
).joinToString("\n")

class DocumentTest {

    private fun identique(markdown: String) {
        assertEquals(markdown, Document.lire(markdown).versMarkdown())
    }

    /** Tous les paragraphes marqués comme touchés : ils sont réécrits à partir de ce qui est affiché. */
    private fun touche(doc: Document) = Document(doc.blocs.map { it.touche() })

    private fun visible(doc: Document) = doc.blocs.map { Triple(it.genre, it.texte, it.coche) }

    // ----- Ouvrir puis refermer une note sans rien changer ne modifie pas un seul caractère

    @Test fun `la note du prototype ressort identique`() = identique(POTAGER)

    @Test fun `une note vide ou faite de lignes vides ressort identique`() {
        identique("")
        identique("\n")
        identique("\n\n\n")
        identique("  \n\t\n")
    }

    @Test fun `les tableaux et les images ne sont pas abimes`() {
        val note = "| Légume | Mois |\n|---|:-:|\n| Radis | mars |\n\n![photo du potager](https://example.org/p.png)\nTexte ![a](b.png) suite"
        identique(note)
        val doc = Document.lire(note)
        assertEquals("| Légume | Mois |", doc.blocs[0].texte)
        assertEquals("![photo du potager](https://example.org/p.png)", doc.blocs[4].texte)
        // Même une fois la ligne touchée, l'image et le tableau se réécrivent pareil.
        assertEquals(note, touche(doc).versMarkdown())
    }

    @Test fun `les ecritures inhabituelles ressortent identiques`() {
        for (note in listOf(
            "* puce étoile\n  * imbriquée\n- [X] case en majuscule\n* [ ] case étoile",
            "1. un\n2. deux\n10. dix\n   3. imbriqué",
            "__gras souligné__ et _italique souligné_ et ~~barré~~",
            "Un \\*astérisque\\* protégé, un \\# aussi, et un \\\\ antislash",
            "2 * 3 = 6 et a_b_c et snake_case et 5 ~ 6",
            "#pas un titre\n####### trop de dièses\n#### quatre\n# \n## ",
            ">citation collée\n> citation\n>\n> ",
            "Titre\n=====\n\n---\n***\n___",
            "```kotlin\nval x = 1\n```\n\n```\n```\n```\nnon fermé",
            "```\ncode\n```",
            "```",
            "```\n",
            "ligne\r\n# titre\r\n- puce\r\n```\r\ncode\r\n```\r\nfin",
            "<b>html</b> &amp; <https://example.org> [lien vide]() [réf][1]",
            "- [ ]\n- [x]\n- [ ]sans espace\n-\n- ",
            "   texte en retrait\n\tavec tabulation\ntexte avec espaces à la fin   ",
            "`code` au début, ``double`` et un ` seul",
            "**gras *et italique* mêlés** puis ***les deux***",
            "[lien **gras**](https://example.org) et [`code`](https://example.org/x_y)",
            "1) parenthèse\n+ plus\n- - double tiret",
            "émoji 😀 et caractères 日本語 ‮ spéciaux",
        )) {
            identique(note)
        }
    }

    @Test fun `n importe quel texte ressort identique`() {
        val briques = listOf(
            "*", "**", "_", "__", "`", "```", "[", "]", "(", ")", "#", "## ", "- ", "* ", "> ", "1. ", "- [ ] ", "- [x] ",
            "\\", "~~", "!", "|", " ", "  ", "\t", "\n", "\n", "\n", "\r\n", "a", "mot", "é", "😀", "https://example.org/a_b", "0",
        )
        val hasard = Random(20261229)
        repeat(4000) {
            val note = StringBuilder()
            repeat(hasard.nextInt(30)) { note.append(briques[hasard.nextInt(briques.size)]) }
            identique(note.toString())
        }
    }

    // ----- Lecture

    @Test fun `la lecture reconnait les genres de paragraphes`() {
        val doc = Document.lire(POTAGER)
        assertEquals(
            listOf(
                Genre.P, Genre.P, Genre.H2, Genre.CASE, Genre.CASE, Genre.CASE, Genre.CASE, Genre.H2,
                Genre.CITATION, Genre.PUCE, Genre.PUCE, Genre.CODE, Genre.CODE, Genre.P,
            ),
            doc.blocs.map { it.genre },
        )
        assertEquals(listOf(true, true, false, false), doc.blocs.filter { it.genre == Genre.CASE }.map { it.coche })
        assertEquals("Tomates sous abri", doc.blocs[3].texte)
        assertEquals("Pailler dès avril pour garder l'humidité.", doc.blocs[8].texte)
        assertEquals("arrosage : 20 min", doc.blocs[11].texte)
    }

    @Test fun `la lecture retire les symboles et garde la mise en forme`() {
        val b = Document.lire(POTAGER).blocs[1]
        assertEquals("Objectif : un potager facile à entretenir, arrosé une fois par semaine.", b.texte)
        assertEquals(
            listOf(Marque(22, 41, Style.GRAS), Marque(50, 58, Style.ITALIQUE)),
            b.marquesVisibles,
        )
        val lien = Document.lire(POTAGER).blocs[10]
        assertEquals("Suivre le calendrier des semis", lien.texte)
        assertEquals(listOf(Marque(10, 30, Style.LIEN, "https://example.org/semis")), lien.marquesVisibles)
        val code = Document.lire(POTAGER).blocs[9]
        assertEquals("Semer en lignes espacées de 30 cm", code.texte)
        assertEquals(listOf(Marque(28, 33, Style.CODE)), code.marquesVisibles)
    }

    @Test fun `un caractere protege s affiche sans son antislash`() {
        val b = Document.lire("\\## pas un titre et \\*pas d'italique\\*").blocs[0]
        assertEquals(Genre.P, b.genre)
        assertEquals("## pas un titre et *pas d'italique*", b.texte)
        assertTrue(b.marquesVisibles.isEmpty())
    }

    @Test fun `le texte du document est celui des paragraphes`() {
        val doc = Document.lire("# Titre\n- un\n- deux")
        assertEquals("Titre\nun\ndeux", doc.texte)
        assertEquals(listOf(0, 6, 9), doc.debuts.toList())
        assertEquals(0, doc.blocA(5))
        assertEquals(1, doc.blocA(6))
        assertEquals(2, doc.blocA(13))
    }

    // ----- Écriture de ce qui a été touché

    @Test fun `un paragraphe touche se reecrit comme il etait`() {
        // Écritures ordinaires : la réécriture à partir de l'affichage redonne la même ligne.
        assertEquals(POTAGER, touche(Document.lire(POTAGER)).versMarkdown())
        for (ligne in listOf(
            "**gras** normal *italique*", "__gras__ et _italique_", "Un \\*astérisque\\* protégé", "2 * 3 = 6", "* puce étoile",
            "- [X] case", "  - imbriquée", "3. trois", "> citation", ">collée", "### petit titre", "#### quatre dièses",
            "[lien **gras**](https://example.org)", "~~barré~~", "`code *brut*`", "+ plus", "1) un",
            "**gras *et italique* mêlés**", "a_b et snake_case",
        )) {
            assertEquals(ligne, touche(Document.lire(ligne)).versMarkdown())
        }
    }

    @Test fun `ce qui est tape reste du texte`() {
        fun tape(texte: String, genre: Genre = Genre.P) = Document(listOf(Bloc(genre, texte))).versMarkdown()
        assertEquals("\\## pas un titre", tape("## pas un titre"))
        assertEquals("\\*mot\\*", tape("*mot*"))
        assertEquals("\\- pas une liste", tape("- pas une liste"))
        assertEquals("  \\- pas une liste", tape("  - pas une liste"))
        assertEquals("1\\. pas une liste", tape("1. pas une liste"))
        assertEquals("\\> pas une citation", tape("> pas une citation"))
        assertEquals("\\`pas du code\\`", tape("`pas du code`"))
        assertEquals("\\[pas un lien](https://example.org)", tape("[pas un lien](https://example.org)"))
        assertEquals("\\~~pas barré\\~~", tape("~~pas barré~~"))
        assertEquals("\\_pas italique\\_", tape("_pas italique_"))
        assertEquals("nom_de_fichier et 3 > 2", tape("nom_de_fichier et 3 > 2"))
        assertEquals("# \\# dans un titre", tape("# dans un titre", Genre.H1))
        // Et tout se relit comme il a été tapé.
        for (texte in listOf(
            "## pas un titre", "*mot*", "**mot**", "- x", "1. x", "> x", "`x`", "[a](b)", "~~x~~", "_x_", "__x__", "\\*", "\\", "a\\b",
            "```", "``` x", "- [ ] x", "* x", "+ x", "1) x", "![a](b)", "***", "a * b * c", "a ** b ** c", "\\\\", "# ", "#", "-", "- ",
        )) {
            for (genre in listOf(Genre.P, Genre.H1, Genre.H2, Genre.PUCE, Genre.CASE, Genre.CITATION)) {
                val relu = Document.lire(tape(texte, genre))
                assertEquals("« $texte » en $genre", listOf(Triple(genre, texte, false)), visible(relu))
                assertTrue("« $texte » en $genre", relu.blocs[0].marquesVisibles.isEmpty())
            }
        }
    }

    @Test fun `la mise en forme posee s ecrit en Markdown`() {
        fun ecrit(texte: String, vararg marques: Marque) = Document(listOf(Bloc(Genre.P, texte, marques.toList()))).versMarkdown()
        assertEquals("un **mot** gras", ecrit("un mot gras", Marque(3, 6, Style.GRAS)))
        assertEquals("un *mot* penché", ecrit("un mot penché", Marque(3, 6, Style.ITALIQUE)))
        assertEquals("un `mot` code", ecrit("un mot code", Marque(3, 6, Style.CODE)))
        assertEquals("un [mot](https://example.org) lié", ecrit("un mot lié", Marque(3, 6, Style.LIEN, "https://example.org")))
        // Les symboles collent au texte : l'espace sélectionnée avec le mot reste dehors.
        assertEquals("un **mot** gras", ecrit("un mot gras", Marque(3, 7, Style.GRAS)))
        // Du code tapé avec des symboles : ils restent tels quels dans le code.
        assertEquals("`a*b`", ecrit("a*b", Marque(0, 3, Style.CODE)))
    }

    @Test fun `une mise en forme impossible a ecrire ne change jamais le texte`() {
        val hasard = Random(7)
        val styles = listOf(Style.GRAS, Style.ITALIQUE, Style.CODE, Style.LIEN, Style.BARRE)
        val lettres = "ab *_`[]\\~#-!"
        repeat(3000) {
            val texte = buildString { repeat(1 + hasard.nextInt(12)) { append(lettres[hasard.nextInt(lettres.length)]) } }
            val marques = List(hasard.nextInt(4)) {
                val d = hasard.nextInt(texte.length)
                val f = d + 1 + hasard.nextInt(texte.length - d)
                val style = styles[hasard.nextInt(styles.size)]
                Marque(d, f, style, if (style == Style.LIEN) "https://example.org" else null)
            }
            val genre = listOf(Genre.P, Genre.H1, Genre.PUCE, Genre.CASE, Genre.CITATION)[hasard.nextInt(5)]
            val ecrit = Document(listOf(Bloc(genre, texte, marques))).versMarkdown()
            val relu = Document.lire(ecrit)
            assertEquals("« $texte » $marques → « $ecrit »", listOf(Triple(genre, texte, false)), visible(relu))
        }
    }

    @Test fun `tout texte lu puis touche garde ce qui est affiche`() {
        val briques = listOf(
            "*", "**", "_", "__", "`", "[", "]", "(", ")", "#", "## ", "- ", "* ", "> ", "1. ", "- [ ] ", "- [x] ",
            "\\", "~~", "!", "|", " ", "  ", "\n", "\n", "a", "mot", "é", "https://example.org/a_b", "0",
        )
        val hasard = Random(42)
        repeat(4000) {
            val note = buildString { repeat(hasard.nextInt(25)) { append(briques[hasard.nextInt(briques.size)]) } }
            val doc = Document.lire(note)
            val relu = Document.lire(touche(doc).versMarkdown())
            assertEquals("« $note »", visible(doc), visible(relu))
        }
    }

    @Test fun `un bloc de code garde ses lignes et sa cloture`() {
        val doc = Document.lire("avant\n```kotlin\nval x = 1\n\n  retrait\n```\naprès")
        assertEquals(listOf(Genre.P, Genre.CODE, Genre.CODE, Genre.CODE, Genre.P), doc.blocs.map { it.genre })
        assertEquals("avant\n```kotlin\nval x = 1\n\n  retrait\n```\naprès", touche(doc).versMarkdown())
    }

    @Test fun `un bloc de code non ferme est ferme des qu une ligne le suit`() {
        val doc = Document.lire("```\ncode")
        val avecSuite = Document(doc.blocs + Bloc(Genre.P, "suite"))
        assertEquals("```\ncode\n```\nsuite", avecSuite.versMarkdown())
    }
}
