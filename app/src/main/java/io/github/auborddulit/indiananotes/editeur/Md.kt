package io.github.auborddulit.indiananotes.editeur

import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.indiananotes.markdown.GenreLigne
import io.github.auborddulit.indiananotes.markdown.Jeton
import io.github.auborddulit.indiananotes.markdown.LigneClassee
import io.github.auborddulit.indiananotes.markdown.Style
import io.github.auborddulit.indiananotes.markdown.classer
import io.github.auborddulit.indiananotes.markdown.jetons

/** L'éditeur en mode Markdown à un instant donné : le texte du fichier et la sélection. */
data class EtatMd(val texte: String, val sel: Plage = Plage(0, 0))

/** Ce qui habille un morceau du texte en mode Markdown. */
enum class Sorte { SYMBOLE, H1, H2, H3, CITATION, CODE_BLOC, COCHEE, GRAS, ITALIQUE, BARRE, CODE, LIEN }

/** Un morceau du texte en mode Markdown, de [debut] à [fin], à montrer selon sa [sorte]. */
data class Decor(val debut: Int, val fin: Int, val sorte: Sorte)

/**
 * Les règles du mode Markdown : le texte est celui du fichier, la barre d'outils ajoute ou
 * retire les symboles. Reprises du prototype web (fonctions `mdEnter`, `mdWrap`, `mdPrefix`…).
 */
object Md {

    private class Ligne(val debut: Int, val fin: Int, val numero: Int)

    private fun ligneA(texte: String, position: Int): Ligne {
        val debut = if (position == 0) 0 else texte.lastIndexOf('\n', position - 1) + 1
        var fin = texte.indexOf('\n', position)
        if (fin < 0) fin = texte.length
        var numero = 0
        for (k in 0 until debut) if (texte[k] == '\n') numero++
        return Ligne(debut, fin, numero)
    }

    private fun remplacer(etat: EtatMd, debut: Int, fin: Int, ajout: String, sel: Plage? = null): EtatMd =
        EtatMd(etat.texte.substring(0, debut) + ajout + etat.texte.substring(fin), sel ?: Plage.curseur(debut + ajout.length))

    /** Le champ de texte annonce un nouveau texte et une nouvelle sélection. */
    fun saisir(etat: EtatMd, texte: String, sel: Plage): EtatMd {
        if (texte == etat.texte) return etat.copy(sel = sel.bornee(texte.length))
        val d = difference(etat.texte, texte, sel.fin)
        val ajout = d.ajout.replace("\r\n", "\n").replace('\r', '\n')
        if (ajout == "\n") return entree(EtatMd(etat.texte, Plage(d.debut, d.fin)))
        if (ajout != d.ajout) return remplacer(etat, d.debut, d.fin, ajout)
        return EtatMd(texte, sel.bornee(texte.length))
    }

    /** La touche Entrée : continue la liste, ou la quitte si l'élément est vide. */
    fun entree(etat: EtatMd): EtatMd {
        val texte = etat.texte
        val l = ligneA(texte, etat.sel.debut)
        val ligne = texte.substring(l.debut, l.fin)
        val c = classer(texte.split('\n'))[l.numero]
        var ajout = "\n"
        val liste = c.genre == GenreLigne.CASE || c.genre == GenreLigne.PUCE || c.genre == GenreLigne.NUM || c.genre == GenreLigne.CITATION
        if (liste && etat.sel.debut >= l.debut + c.marqueur) {
            if (ligne.length == c.marqueur && etat.sel.vide) return remplacer(etat, l.debut, l.fin, "")
            val retrait = " ".repeat(c.retrait)
            ajout += when (c.genre) {
                GenreLigne.CASE -> "$retrait- [ ] "
                GenreLigne.PUCE -> ligne.substring(0, c.marqueur)
                GenreLigne.NUM -> retrait + (c.numero + 1) + ". "
                else -> "> "
            }
        }
        return remplacer(etat, etat.sel.debut, etat.sel.fin, ajout)
    }

    /** Entoure la sélection de symboles (`**`, `*`, `` ` ``), ou les retire s'ils y sont déjà. */
    fun entourer(etat: EtatMd, style: Style): EtatMd {
        val symbole = when (style) {
            Style.GRAS -> "**"
            Style.ITALIQUE -> "*"
            Style.CODE -> "`"
            else -> return etat
        }
        val texte = etat.texte
        val s = etat.sel.debut
        val e = etat.sel.fin
        if (s == e) return etat
        val dedans = texte.substring(s, e)
        if ('\n' in dedans) return etat
        val n = symbole.length
        val avant = if (s >= n) texte.substring(s - n, s) else ""
        val apres = if (e + n <= texte.length) texte.substring(e, e + n) else ""
        val double = style == Style.ITALIQUE && (texte.getOrNull(s - 2) == '*' || texte.getOrNull(e + 1) == '*')
        if (avant == symbole && apres == symbole && !double) {
            return EtatMd(texte.substring(0, s - n) + dedans + texte.substring(e + n), Plage(s - n, e - n))
        }
        return remplacer(etat, s, e, symbole + dedans + symbole, Plage(s + n, e + n))
    }

    private fun codeOuCloture(c: LigneClassee) = c.genre == GenreLigne.CODE || c.genre == GenreLigne.CLOTURE

    private fun genreDe(c: LigneClassee): Genre = when (c.genre) {
        GenreLigne.H1 -> Genre.H1
        GenreLigne.H2 -> Genre.H2
        GenreLigne.H3 -> Genre.H3
        GenreLigne.PUCE -> Genre.PUCE
        GenreLigne.NUM -> Genre.NUM
        GenreLigne.CASE -> Genre.CASE
        GenreLigne.CITATION -> Genre.CITATION
        GenreLigne.CODE, GenreLigne.CLOTURE -> Genre.CODE
        GenreLigne.P -> Genre.P
    }

    /** Le genre de la ligne où se trouve le curseur. */
    fun genreCourant(etat: EtatMd): Genre {
        val l = ligneA(etat.texte, etat.sel.debut)
        return genreDe(classer(etat.texte.split('\n'))[l.numero])
    }

    /**
     * Change le début des lignes sélectionnées (`# `, `- `, `- [ ] `, `> `). Avec [bascule],
     * redemander le genre déjà en place retire le symbole.
     */
    fun prefixer(etat: EtatMd, genre: Genre, bascule: Boolean): EtatMd {
        val lignes = etat.texte.split('\n').toMutableList()
        val classees = classer(lignes)
        val premiere = ligneA(etat.texte, etat.sel.debut).numero
        val derniere = ligneA(etat.texte, etat.sel.fin).numero
        if (codeOuCloture(classees[premiere])) return etat
        val voulu = when (genre) {
            Genre.H1 -> "# "
            Genre.H2 -> "## "
            Genre.H3 -> "### "
            Genre.PUCE -> "- "
            Genre.CASE -> "- [ ] "
            Genre.CITATION -> "> "
            else -> ""
        }
        val prefixe = if (bascule && genreDe(classees[premiere]) == genre) "" else voulu
        var position = 0
        var ecartPremiere = 0
        var ecartTotal = 0
        var debutPremiere = 0
        var debutDerniere = 0
        for (i in lignes.indices) {
            val debut = position
            position += lignes[i].length + 1
            if (i < premiere || i > derniere || codeOuCloture(classees[i])) continue
            val nouvelle = prefixe + lignes[i].substring(classees[i].marqueur)
            val ecart = nouvelle.length - lignes[i].length
            if (i == premiere) { ecartPremiere = ecart; debutPremiere = debut + prefixe.length }
            if (i == derniere) debutDerniere = debut + ecartTotal + prefixe.length
            ecartTotal += ecart
            lignes[i] = nouvelle
        }
        val texte = lignes.joinToString("\n")
        val s = maxOf(debutPremiere, etat.sel.debut + ecartPremiere)
        val e = maxOf(debutDerniere, etat.sel.fin + ecartTotal)
        return EtatMd(texte, Plage(s, maxOf(s, e)).bornee(texte.length))
    }

    /** Entoure les lignes sélectionnées de ```` ``` ````. */
    fun blocDeCode(etat: EtatMd): EtatMd {
        val a = ligneA(etat.texte, etat.sel.debut)
        val b = ligneA(etat.texte, etat.sel.fin)
        if (genreCourant(etat) == Genre.CODE) return etat
        val dedans = etat.texte.substring(a.debut, b.fin)
        return remplacer(etat, a.debut, b.fin, "```\n$dedans\n```", Plage(etat.sel.debut + 4, etat.sel.fin + 4))
    }

    /** Fait un lien de la sélection : `[texte](https://)`, l'adresse sélectionnée pour la remplacer. */
    fun lien(etat: EtatMd): EtatMd {
        val s = etat.sel.debut
        val e = etat.sel.fin
        if (s == e) return etat
        val libelle = etat.texte.substring(s, e)
        if ('\n' in libelle) return etat
        return remplacer(etat, s, e, "[$libelle](https://)", Plage(s + libelle.length + 3, s + libelle.length + 11))
    }

    /** Ce qu'il faut griser, grossir ou mettre en gras pour montrer [texte] en mode Markdown. */
    fun decor(texte: String): List<Decor> {
        val lignes = texte.split('\n')
        val classees = classer(lignes)
        val sortie = ArrayList<Decor>()
        var debut = 0
        for (i in lignes.indices) {
            val ligne = lignes[i]
            val fin = debut + ligne.length
            val c = classees[i]
            when (c.genre) {
                GenreLigne.CLOTURE -> {
                    if (fin > debut) { sortie.add(Decor(debut, fin, Sorte.CODE_BLOC)); sortie.add(Decor(debut, fin, Sorte.SYMBOLE)) }
                }
                GenreLigne.CODE -> if (fin > debut) sortie.add(Decor(debut, fin, Sorte.CODE_BLOC))
                else -> {
                    val corps = debut + c.marqueur
                    if (c.marqueur > 0) sortie.add(Decor(debut, corps, Sorte.SYMBOLE))
                    if (fin > corps) {
                        when (c.genre) {
                            GenreLigne.H1 -> sortie.add(Decor(corps, fin, Sorte.H1))
                            GenreLigne.H2 -> sortie.add(Decor(corps, fin, Sorte.H2))
                            GenreLigne.H3 -> sortie.add(Decor(corps, fin, Sorte.H3))
                            GenreLigne.CITATION -> sortie.add(Decor(corps, fin, Sorte.CITATION))
                            GenreLigne.CASE -> if (c.coche) sortie.add(Decor(corps, fin, Sorte.COCHEE))
                            else -> Unit
                        }
                        decorer(jetons(ligne.substring(c.marqueur)), corps, sortie)
                    }
                }
            }
            debut = fin + 1
        }
        return sortie
    }

    private fun decorer(jetons: List<Jeton>, base: Int, sortie: MutableList<Decor>) {
        for (j in jetons) {
            when (j) {
                is Jeton.Echappe -> sortie.add(Decor(base + j.debut, base + j.debut + 1, Sorte.SYMBOLE))
                is Jeton.Brut -> Unit
                is Jeton.Stylise -> {
                    sortie.add(Decor(base + j.debut, base + j.debutContenu, Sorte.SYMBOLE))
                    sortie.add(Decor(base + j.finContenu, base + j.fin, Sorte.SYMBOLE))
                    val sorte = when (j.style) {
                        Style.GRAS -> Sorte.GRAS
                        Style.ITALIQUE -> Sorte.ITALIQUE
                        Style.BARRE -> Sorte.BARRE
                        Style.CODE -> Sorte.CODE
                        else -> Sorte.LIEN
                    }
                    if (j.finContenu > j.debutContenu) sortie.add(Decor(base + j.debutContenu, base + j.finContenu, sorte))
                    decorer(j.enfants, base, sortie)
                }
            }
        }
    }
}
