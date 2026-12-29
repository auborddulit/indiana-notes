package io.github.auborddulit.indiananotes.editeur

import io.github.auborddulit.indiananotes.markdown.Document
import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.indiananotes.markdown.Marque
import io.github.auborddulit.indiananotes.markdown.POTAGER
import io.github.auborddulit.indiananotes.markdown.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

// ----- Un faux clavier : il fait à l'éditeur ce que fait le clavier du téléphone.

fun ouvrir(markdown: String, curseur: Int = 0, fin: Int = curseur) = EtatRiche(Document.lire(markdown), Plage(curseur, fin))

/** Place le curseur juste après [repere] dans le texte affiché. */
fun EtatRiche.apres(repere: String): EtatRiche {
    val i = doc.texte.indexOf(repere)
    require(i >= 0) { "« $repere » introuvable" }
    return copy(sel = Plage.curseur(i + repere.length))
}

fun EtatRiche.avant(repere: String): EtatRiche {
    val i = doc.texte.indexOf(repere)
    require(i >= 0) { "« $repere » introuvable" }
    return copy(sel = Plage.curseur(i))
}

fun EtatRiche.selectionner(repere: String): EtatRiche {
    val i = doc.texte.indexOf(repere)
    require(i >= 0) { "« $repere » introuvable" }
    return copy(sel = Plage(i, i + repere.length))
}

/** Tape [texte] caractère par caractère (« \n » est la touche Entrée). */
fun EtatRiche.taper(texte: String): EtatRiche {
    var etat = this
    for (c in texte) {
        val t = etat.doc.texte
        val nouveau = t.substring(0, etat.sel.debut) + c + t.substring(etat.sel.fin)
        etat = Riche.saisir(etat, nouveau, Plage.curseur(etat.sel.debut + 1))
    }
    return etat
}

/** La touche retour arrière du clavier du téléphone. */
fun EtatRiche.retour(fois: Int = 1): EtatRiche {
    var etat = this
    repeat(fois) {
        val t = etat.doc.texte
        etat = when {
            !etat.sel.vide -> Riche.saisir(etat, t.removeRange(etat.sel.debut, etat.sel.fin), Plage.curseur(etat.sel.debut))
            etat.sel.debut == 0 -> etat
            else -> Riche.saisir(etat, t.removeRange(etat.sel.debut - 1, etat.sel.debut), Plage.curseur(etat.sel.debut - 1))
        }
    }
    return etat
}

val EtatRiche.md: String get() = doc.versMarkdown()

class RicheTest {

    // ----- § 6.6 : Entrée dans une liste

    @Test fun `entree dans une liste cree l element suivant`() {
        val e = ouvrir("- un\n- deux").apres("un").taper("\ntrois")
        assertEquals("- un\n- trois\n- deux", e.md)
        assertEquals(Plage.curseur(8), e.sel)
    }

    @Test fun `entree dans une liste de cases cree une case non cochee`() {
        val e = ouvrir("- [x] pain").apres("pain").taper("\nlait")
        assertEquals("- [x] pain\n- [ ] lait", e.md)
    }

    @Test fun `entree au milieu d un element le coupe en deux`() {
        val e = ouvrir("- pain et **lait frais**").apres("lait").taper("\n")
        assertEquals("- pain et **lait**\n-  **frais**", e.md)
        assertEquals(" frais", e.doc.blocs[1].texte)
    }

    @Test fun `entree sur un element vide sort de la liste`() {
        val e = ouvrir("- un\n- ").apres("un\n").taper("\n")
        assertEquals("- un\n", e.md)
        assertEquals(Genre.P, e.doc.blocs[1].genre)
        // Puis on écrit du texte normal.
        assertEquals("- un\nsuite", e.taper("suite").md)
    }

    @Test fun `deux fois entree a la fin d une liste en sort`() {
        val e = ouvrir("- [ ] pain").apres("pain").taper("\n\nTexte")
        assertEquals("- [ ] pain\nTexte", e.md)
    }

    @Test fun `entree dans une liste numerotee compte un de plus`() {
        assertEquals("1. un\n2. deux", ouvrir("1. un").apres("un").taper("\ndeux").md)
    }

    @Test fun `entree dans une liste imbriquee garde le retrait et la puce`() {
        assertEquals("* un\n  * deux\n  * trois", ouvrir("* un\n  * deux").apres("deux").taper("\ntrois").md)
    }

    @Test fun `entree dans une citation continue la citation et une citation vide en sort`() {
        assertEquals("> un\n> deux", ouvrir("> un").apres("un").taper("\ndeux").md)
        assertEquals("> un\n", ouvrir("> un").apres("un").taper("\n\n").md)
    }

    @Test fun `entree apres un titre donne du texte normal`() {
        val e = ouvrir("# Titre").apres("Titre").taper("\nsuite")
        assertEquals("# Titre\nsuite", e.md)
    }

    @Test fun `entree au debut d un titre pousse le titre vers le bas`() {
        val e = ouvrir("# Titre").taper("\n")
        assertEquals("\n# Titre", e.md)
        assertEquals(Plage.curseur(1), e.sel)
    }

    // ----- § 6.6 : retour arrière au début d'un élément

    @Test fun `retour arriere au debut d un element de liste le change en texte normal`() {
        val e = ouvrir("- un\n- deux").avant("deux").retour()
        assertEquals("- un\ndeux", e.md)
        assertEquals(Plage.curseur(3), e.sel)
        // Un second retour arrière réunit les deux lignes.
        assertEquals("- undeux", e.retour().md)
    }

    @Test fun `retour arriere au debut d une case d un titre ou d une citation`() {
        assertEquals("a\npain", ouvrir("a\n- [x] pain").avant("pain").retour().md)
        assertEquals("a\nTitre", ouvrir("a\n## Titre").avant("Titre").retour().md)
        assertEquals("a\ncite", ouvrir("a\n> cite").avant("cite").retour().md)
    }

    @Test fun `retour arriere au debut du premier paragraphe avec un clavier physique`() {
        val e = Riche.retourAuDebut(ouvrir("- un"))!!
        assertEquals("un", e.md)
        assertNull(Riche.retourAuDebut(ouvrir("un")))
        assertNull(Riche.retourAuDebut(ouvrir("- un", 1)))
    }

    @Test fun `retour arriere au debut d un texte normal le reunit au precedent`() {
        assertEquals("- undeux", ouvrir("- un\ndeux").avant("deux").retour().md)
        assertEquals("# Titresuite", ouvrir("# Titre\nsuite").avant("suite").retour().md)
    }

    @Test fun `effacer une ligne vide ne change pas le genre de la suivante`() {
        assertEquals("a\n```\ncode\n```", ouvrir("a\n\n```\ncode\n```").avant("code").retour().md)
        assertEquals("un\n- deux", ouvrir("un\n\n- deux").apres("un\n").retour().md)
    }

    // ----- § 6.6 : cases à cocher

    @Test fun `un appui sur une case la coche ou la decoche`() {
        val e = ouvrir(POTAGER)
        val coche = Riche.cocher(e, 5)
        assertEquals(POTAGER.replace("- [ ] Petits pois", "- [x] Petits pois"), coche.md)
        assertEquals(POTAGER, Riche.cocher(coche, 5).md)
        assertEquals(POTAGER.replace("- [x] Radis", "- [ ] Radis"), Riche.cocher(e, 4).md)
        // Un appui ailleurs que sur une case ne fait rien.
        assertEquals(e, Riche.cocher(e, 0))
    }

    @Test fun `cocher garde l ecriture de la case`() {
        assertEquals("* [x] pain", Riche.cocher(ouvrir("* [ ] pain"), 0).md)
        assertEquals("  - [ ] pain", Riche.cocher(ouvrir("  - [X] pain"), 0).md)
    }

    // ----- § 6.6 : ce qu'on tape juste après un mot en gras n'est pas en gras

    @Test fun `ce qu on tape juste apres un mot en gras n est pas en gras`() {
        assertEquals("un **mot**s gras", ouvrir("un **mot** gras").apres("mot").taper("s").md)
        assertEquals("**mot** suite", ouvrir("**mot**").apres("mot").taper(" suite").md)
    }

    @Test fun `ce qu on tape au milieu d un mot en gras est en gras`() {
        assertEquals("un **moot** gras", ouvrir("un **mot** gras").apres("mo").taper("o").md)
    }

    @Test fun `ce qu on tape juste avant un mot en gras n est pas en gras`() {
        assertEquals("un le **mot**", ouvrir("un **mot**").avant("mot").taper("le ").md)
    }

    @Test fun `ce qu on tape apres un lien ou du code n en fait pas partie`() {
        assertEquals("[site](https://example.org)s", ouvrir("[site](https://example.org)").apres("site").taper("s").md)
        assertEquals("`code`s", ouvrir("`code`").apres("code").taper("s").md)
    }

    @Test fun `effacer un mot en gras efface sa mise en forme`() {
        assertEquals("un  gras", ouvrir("un **mot** gras").apres("mot").retour(3).md)
        assertEquals("un x gras", ouvrir("un **mot** gras").apres("mot").retour(3).taper("x").md)
    }

    @Test fun `remplacer une selection en gras garde le gras`() {
        assertEquals("un **x** gras", ouvrir("un **mot** gras").selectionner("mot").taper("x").md)
    }

    // ----- § 6.6 : bloc de code

    @Test fun `entree dans un bloc de code ajoute une ligne dans le bloc`() {
        val e = ouvrir("```\nun\n```").apres("un").taper("\ndeux\n\ntrois")
        assertEquals("```\nun\ndeux\n\ntrois\n```", e.md)
        assertTrue(e.doc.blocs.all { it.genre == Genre.CODE })
    }

    @Test fun `ce qu on tape dans du code reste tel quel`() {
        assertEquals("```\nval x = a * b // **pas gras**\n```", ouvrir("```\nval x\n```").apres("val x").taper(" = a * b // **pas gras**").md)
    }

    @Test fun `le bouton code fait un bloc de la ligne et un second appui la rend au texte`() {
        val e = Riche.changerGenre(ouvrir("avant\nval x = 1\naprès", 8), Genre.CODE, bascule = true)
        assertEquals("avant\n```\nval x = 1\n```\naprès", e.md)
        assertEquals("avant\nval x = 1\naprès", Riche.changerGenre(e, Genre.CODE, bascule = true).md)
    }

    @Test fun `plusieurs lignes selectionnees font un seul bloc de code`() {
        val e = Riche.changerGenre(ouvrir("un\ndeux\ntrois", 1, 9), Genre.CODE, bascule = true)
        assertEquals("```\nun\ndeux\ntrois\n```", e.md)
    }

    @Test fun `un bloc de code redevient du texte en entier`() {
        val e = Riche.changerGenre(ouvrir("```\nun\ndeux\n```").apres("un"), Genre.CODE, bascule = true)
        assertEquals("un\ndeux", e.md)
        val liste = Riche.changerGenre(ouvrir("```\nun\ndeux\n```").apres("un"), Genre.PUCE, bascule = true)
        assertEquals("- un\n- deux", liste.md)
    }

    @Test fun `deux blocs de code voisins restent deux blocs`() {
        val e = Riche.changerGenre(ouvrir("```\nun\n```\ndeux").apres("deux"), Genre.CODE, bascule = true)
        assertEquals("```\nun\n```\n```\ndeux\n```", e.md)
    }

    @Test fun `on peut ecrire sous un bloc de code qui finit la note`() {
        val e = Riche.ajouterLigneFinale(ouvrir("```\nun\n```")).taper("suite")
        assertEquals("```\nun\n```\nsuite", e.md)
    }

    @Test fun `une ligne de code qui commence par trois accents graves ne ferme pas le bloc`() {
        val e = ouvrir("```\nun\n```\nfin").apres("un").taper("\n```")
        val relu = Document.lire(e.md)
        assertEquals(listOf(Genre.CODE, Genre.CODE, Genre.P), relu.blocs.map { it.genre })
        assertEquals("fin", relu.blocs[2].texte)
    }

    // ----- § 6.6 : coller du texte le colle comme texte simple

    @Test fun `coller du texte le colle comme texte simple`() {
        val e = Riche.inserer(ouvrir("avant ").apres("avant "), "**pas gras** et # pas titre")
        assertEquals("avant \\*\\*pas gras\\*\\* et # pas titre", e.md)
        assertEquals("avant **pas gras** et # pas titre", e.doc.texte)
    }

    @Test fun `coller plusieurs lignes fait plusieurs paragraphes`() {
        val e = Riche.inserer(ouvrir("ab").apres("a"), "1\r\n## 2\n3")
        assertEquals("a1\n\\## 2\n3b", e.md)
        assertEquals(Plage.curseur(9), e.sel)
        val liste = Riche.inserer(ouvrir("- ab").apres("a"), "1\n2")
        assertEquals("- a1\n- 2b", liste.md)
    }

    @Test fun `coller sur une selection la remplace`() {
        assertEquals("un **chat** gras", Riche.inserer(ouvrir("un **mot** gras").selectionner("mot"), "chat").md)
    }

    // ----- § 6.1 : ce qu'on tape reste du texte

    @Test fun `taper des symboles ne met rien en forme`() {
        assertEquals("\\## pas un titre", ouvrir("").taper("## pas un titre").md)
        assertEquals("\\*mot\\*", ouvrir("").taper("*mot*").md)
        assertEquals("\\- pas une liste", ouvrir("").taper("- pas une liste").md)
        assertEquals("1\\. pas une liste", ouvrir("").taper("1. pas une liste").md)
        val e = ouvrir("").taper("## pas un titre")
        assertEquals(Genre.P, e.doc.blocs[0].genre)
        assertEquals("## pas un titre", Document.lire(e.md).texte)
    }

    @Test fun `modifier une ligne n abime pas les autres`() {
        val note = "| a | b |\n|---|---|\n![img](x.png)\n* puce étoile\n__gras__\nfin"
        val e = ouvrir(note).apres("fin").taper("!")
        assertEquals(note + "!", e.md)
    }

    @Test fun `modifier une ligne n abime pas ce qu elle contient deja`() {
        assertEquals("![img](x.png) légende", ouvrir("![img](x.png)").apres(")").taper(" légende").md)
        assertEquals("2 * 3 = 6 !", ouvrir("2 * 3 = 6").apres("6").taper(" !").md)
        assertEquals("Un \\*astérisque\\* gardé.", ouvrir("Un \\*astérisque\\* gardé").apres("gardé").taper(".").md)
        assertEquals("__gras__ et _italique_ !", ouvrir("__gras__ et _italique_").apres("italique").taper(" !").md)
        assertEquals("* [X] case ok", ouvrir("* [X] case").apres("case").taper(" ok").md)
    }

    // ----- Barre d'outils : genres

    @Test fun `le menu Aa change le genre du paragraphe`() {
        val e = ouvrir("un\ndeux", 4)
        assertEquals("un\n# deux", Riche.changerGenre(e, Genre.H1, false).md)
        assertEquals("un\n## deux", Riche.changerGenre(e, Genre.H2, false).md)
        assertEquals("un\ndeux", Riche.changerGenre(Riche.changerGenre(e, Genre.H1, false), Genre.P, false).md)
        // Redemander le même titre ne change rien.
        val titre = Riche.changerGenre(e, Genre.H1, false)
        assertEquals(titre, Riche.changerGenre(titre, Genre.H1, false))
    }

    @Test fun `les boutons liste case et citation basculent`() {
        val e = ouvrir("un\ndeux", 4)
        val puce = Riche.changerGenre(e, Genre.PUCE, true)
        assertEquals("un\n- deux", puce.md)
        assertEquals("un\ndeux", Riche.changerGenre(puce, Genre.PUCE, true).md)
        assertEquals("un\n- [ ] deux", Riche.changerGenre(puce, Genre.CASE, true).md)
        assertEquals("un\n> deux", Riche.changerGenre(e, Genre.CITATION, true).md)
        assertEquals(Genre.PUCE, Riche.genreCourant(puce))
    }

    @Test fun `un bouton de la barre agit sur tous les paragraphes selectionnes`() {
        val e = Riche.changerGenre(ouvrir("un\ndeux\ntrois", 1, 5), Genre.CASE, true)
        assertEquals("- [ ] un\n- [ ] deux\ntrois", e.md)
        assertEquals(Plage(1, 5), e.sel)
    }

    @Test fun `changer de genre garde la mise en forme et le retrait des listes`() {
        assertEquals("## un **mot** gras", Riche.changerGenre(ouvrir("un **mot** gras"), Genre.H2, false).md)
        assertEquals("  - [ ] un", Riche.changerGenre(ouvrir("  - un", 1), Genre.CASE, true).md)
        assertEquals("un", Riche.changerGenre(ouvrir("  - un", 1), Genre.PUCE, true).md)
    }

    // ----- Bulle de sélection

    @Test fun `le bouton gras met en gras puis retire le gras`() {
        val e = ouvrir("un mot gras").selectionner("mot")
        assertFalse(Riche.styleActif(e, Style.GRAS))
        val gras = Riche.basculerStyle(e, Style.GRAS)
        assertEquals("un **mot** gras", gras.md)
        assertTrue(Riche.styleActif(gras, Style.GRAS))
        assertEquals("un mot gras", Riche.basculerStyle(gras, Style.GRAS).md)
    }

    @Test fun `italique et code`() {
        val e = ouvrir("un mot ici").selectionner("mot")
        assertEquals("un *mot* ici", Riche.basculerStyle(e, Style.ITALIQUE).md)
        assertEquals("un `mot` ici", Riche.basculerStyle(e, Style.CODE).md)
        val deux = Riche.basculerStyle(Riche.basculerStyle(e, Style.GRAS), Style.ITALIQUE)
        assertEquals("un mot ici", Document.lire(deux.md).texte)
        assertEquals(setOf(Style.GRAS, Style.ITALIQUE), Document.lire(deux.md).blocs[0].marquesVisibles.map { it.style }.toSet())
    }

    @Test fun `retirer le gras d une partie d un passage en gras`() {
        val e = ouvrir("**un mot gras**").selectionner("mot")
        assertTrue(Riche.styleActif(e, Style.GRAS))
        assertEquals("**un** mot **gras**", Riche.basculerStyle(e, Style.GRAS).md)
    }

    @Test fun `une selection a moitie en gras devient toute en gras`() {
        val e = ouvrir("un **mot** gras").selectionner("mot gras")
        assertFalse(Riche.styleActif(e, Style.GRAS))
        assertEquals("un **mot gras**", Riche.basculerStyle(e, Style.GRAS).md)
    }

    @Test fun `le gras sur plusieurs paragraphes`() {
        val e = Riche.basculerStyle(ouvrir("- un\n- deux", 0, 7), Style.GRAS)
        assertEquals("- **un**\n- **deux**", e.md)
    }

    @Test fun `ce qui ne se propose pas`() {
        assertTrue(Riche.styleInterdit(ouvrir("# Titre", 0, 5), Style.GRAS))
        assertFalse(Riche.styleInterdit(ouvrir("# Titre", 0, 5), Style.ITALIQUE))
        assertTrue(Riche.styleInterdit(ouvrir("> cite", 0, 4), Style.ITALIQUE))
        assertTrue(Riche.styleInterdit(ouvrir("```\ncode\n```", 0, 4), Style.GRAS))
        assertTrue(Riche.styleInterdit(ouvrir("texte", 2), Style.GRAS))
        // Rien ne change quand le style ne se propose pas.
        val titre = ouvrir("# Titre", 0, 5)
        assertEquals(titre, Riche.basculerStyle(titre, Style.GRAS))
    }

    @Test fun `mettre un lien puis le retirer`() {
        val e = Riche.mettreLien(ouvrir("voir le site ici").selectionner("le site"), " example.org/page ")
        assertEquals("voir [le site](https://example.org/page) ici", e.md)
        assertEquals("https://example.org/page", Riche.lienSous(e)!!.url)
        assertEquals("https://example.org/page", Riche.lienSous(e.apres("le"))!!.url)
        assertNull(Riche.lienSous(e.apres("ici")))
        assertEquals("voir le site ici", Riche.retirerLien(e.apres("le")).md)
    }

    @Test fun `une adresse tapee est rendue utilisable`() {
        assertEquals("https://example.org", Riche.adressePropre("example.org"))
        assertEquals("http://example.org/a", Riche.adressePropre(" http://example.org/a "))
        assertEquals("mailto:camille@example.org", Riche.adressePropre("mailto:camille@example.org"))
        assertEquals("https://example.org/ab", Riche.adressePropre("example.org/a b)"))
        assertEquals("", Riche.adressePropre("   "))
    }

    @Test fun `mettre en code retire le gras qui etait dedans`() {
        val e = Riche.basculerStyle(ouvrir("un **mot** ici").selectionner("mot"), Style.CODE)
        assertEquals("un `mot` ici", e.md)
        assertEquals("un mot ici", Document.lire(e.md).texte)
    }

    // ----- Sélections et suppressions

    @Test fun `effacer une selection sur plusieurs paragraphes les reunit`() {
        val e = ouvrir("# Titre\n- un\n- deux", 3, 9).retour()
        assertEquals("# Titdeux", e.md)
        assertEquals(Plage.curseur(3), e.sel)
    }

    @Test fun `entree sur une selection la remplace par une coupure`() {
        val e = ouvrir("- un deux trois").selectionner(" deux ").taper("\n")
        assertEquals("- un\n- trois", e.md)
    }

    @Test fun `la selection suit quand seul le curseur bouge`() {
        val e = ouvrir("un\ndeux")
        val bouge = Riche.saisir(e, "un\ndeux", Plage(1, 4))
        assertEquals(Plage(1, 4), bouge.sel)
        assertTrue(bouge.doc === e.doc)
    }

    @Test fun `le clavier qui corrige un mot remplace le texte`() {
        val e = ouvrir("bonjuor", 7)
        val corrige = Riche.saisir(e, "bonjour ", Plage.curseur(8))
        assertEquals("bonjour ", corrige.md)
    }

    // ----- La règle d'or, à l'épreuve du hasard

    @Test fun `apres n importe quelles actions la note relue est celle qu on voit`() {
        val hasard = Random(2026)
        val depart = listOf(POTAGER, "", "# Titre\n\n- [ ] un\n- [x] deux\n\n> cite\n\n```\ncode\n```\n**gras** et *italique* et `code`", "a\nb\nc")
        val styles = listOf(Style.GRAS, Style.ITALIQUE, Style.CODE)
        val genres = listOf(Genre.P, Genre.H1, Genre.H2, Genre.PUCE, Genre.CASE, Genre.CITATION, Genre.CODE)
        val touches = "ab é*_#->[]`\\1. ~"
        repeat(400) { tour ->
            var e = ouvrir(depart[tour % depart.size])
            val journal = StringBuilder()
            repeat(40) {
                val n = e.doc.texte.length
                val a = hasard.nextInt(n + 1)
                val z = if (hasard.nextInt(3) == 0) a + hasard.nextInt(n - a + 1) else a
                e = e.copy(sel = Plage(a, z))
                when (hasard.nextInt(9)) {
                    0, 1, 2 -> { val c = touches[hasard.nextInt(touches.length)].toString(); journal.append("tape[$c]@$a-$z "); e = e.taper(c) }
                    3 -> { journal.append("entree@$a-$z "); e = e.taper("\n") }
                    4 -> { journal.append("retour@$a-$z "); e = e.retour() }
                    5 -> { val s = styles[hasard.nextInt(3)]; journal.append("$s@$a-$z "); e = Riche.basculerStyle(e, s) }
                    6 -> { val g = genres[hasard.nextInt(genres.size)]; journal.append("$g@$a-$z "); e = Riche.changerGenre(e, g, hasard.nextBoolean()) }
                    7 -> { journal.append("coche@$a "); e = Riche.cocher(e, e.doc.blocA(a)) }
                    else -> { journal.append("lien@$a-$z "); e = Riche.mettreLien(e, "example.org/x_y") }
                }
                assertTrue("sélection hors du texte : $journal", e.sel.debut >= 0 && e.sel.fin <= e.doc.texte.length && e.sel.debut <= e.sel.fin)
                // Une ligne de code qui commence par ``` ne peut pas s'écrire telle quelle : cas à part, testé plus haut.
                if (e.doc.blocs.any { it.genre == Genre.CODE && it.texte.startsWith("```") }) return@repeat
                val relu = Document.lire(e.md)
                assertEquals("tour $tour : $journal\n${e.md}", e.doc.texte, relu.texte)
                assertEquals("tour $tour : $journal\n${e.md}", e.doc.blocs.map { it.genre to it.coche }, relu.blocs.map { it.genre to it.coche })
                // Et relire puis réécrire ne change plus rien.
                assertEquals(e.md, relu.versMarkdown())
            }
        }
    }

    @Test fun `la mise en forme survit a un aller retour`() {
        val e = Riche.basculerStyle(ouvrir("un mot gras et un autre").selectionner("mot gras"), Style.GRAS)
        val relu = Document.lire(e.md)
        assertEquals(listOf(Marque(3, 11, Style.GRAS)), relu.blocs[0].marquesVisibles)
    }
}
