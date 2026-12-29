package io.github.auborddulit.indiananotes.editeur

import io.github.auborddulit.indiananotes.markdown.Bloc
import io.github.auborddulit.indiananotes.markdown.Cloture
import io.github.auborddulit.indiananotes.markdown.Document
import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.indiananotes.markdown.Marque
import io.github.auborddulit.indiananotes.markdown.Style
import io.github.auborddulit.indiananotes.markdown.coherentes
import io.github.auborddulit.indiananotes.markdown.normaliser
import io.github.auborddulit.indiananotes.markdown.prefixeDeCase

/** Une sélection dans le texte affiché : de [debut] (compris) à [fin] (non comprise). Vide = un curseur. */
data class Plage(val debut: Int, val fin: Int) {
    val vide: Boolean get() = debut == fin

    fun bornee(longueur: Int): Plage = Plage(debut.coerceIn(0, longueur), fin.coerceIn(0, longueur))

    companion object {
        fun curseur(position: Int) = Plage(position, position)
        fun de(a: Int, b: Int) = Plage(minOf(a, b), maxOf(a, b))
    }
}

/** L'éditeur en texte riche à un instant donné : la note et la sélection. */
data class EtatRiche(val doc: Document, val sel: Plage = Plage(0, 0))

/** Ce qui a changé entre deux textes : [ajout] a remplacé ce qui allait de [debut] à [fin] dans l'ancien. */
class Difference(val debut: Int, val fin: Int, val ajout: String)

/**
 * Trouve ce que le clavier a changé. [curseur] est la position du curseur après le changement :
 * elle lève le doute quand on tape une lettre à côté de la même lettre.
 */
fun difference(avant: String, apres: String, curseur: Int): Difference {
    var suffixe = (apres.length - curseur).coerceIn(0, minOf(avant.length, apres.length))
    if (!avant.regionMatches(avant.length - suffixe, apres, apres.length - suffixe, suffixe)) {
        suffixe = 0
        val max = minOf(avant.length, apres.length)
        while (suffixe < max && avant[avant.length - 1 - suffixe] == apres[apres.length - 1 - suffixe]) suffixe++
    }
    val max = minOf(avant.length, apres.length) - suffixe
    var prefixe = 0
    while (prefixe < max && avant[prefixe] == apres[prefixe]) prefixe++
    return Difference(prefixe, avant.length - suffixe, apres.substring(prefixe, apres.length - suffixe))
}

/**
 * Les règles de l'éditeur en texte riche. Tout est calculé sans Android, pour être testé :
 * chaque fonction prend un état et rend le nouvel état. Le prototype web fait foi.
 */
object Riche {

    // ----- Frappe

    /** Le champ de texte annonce un nouveau texte et une nouvelle sélection. */
    fun saisir(etat: EtatRiche, texte: String, sel: Plage): EtatRiche {
        val avant = etat.doc.texte
        if (texte == avant) return etat.copy(sel = sel.bornee(avant.length))
        val d = difference(avant, texte, sel.fin)
        // Retour arrière au début d'un élément de liste, d'un titre ou d'une citation : il redevient du texte.
        if (d.ajout.isEmpty() && d.fin - d.debut == 1 && avant[d.debut] == '\n' && etat.sel.vide && etat.sel.debut == d.fin) {
            retourAuDebut(etat)?.let { return it }
        }
        val ajout = d.ajout.replace("\r\n", "\n").replace('\r', '\n')
        if (ajout == "\n") return entree(EtatRiche(etat.doc, Plage(d.debut, d.fin)))
        val (doc, fin) = remplacer(etat.doc, d.debut, d.fin, ajout)
        return EtatRiche(doc, if (doc.texte == texte) sel.bornee(texte.length) else Plage.curseur(fin))
    }

    /** Colle ou tape [ajout] à la place de la sélection. */
    fun inserer(etat: EtatRiche, ajout: String): EtatRiche {
        val propre = ajout.replace("\r\n", "\n").replace('\r', '\n')
        val (doc, fin) = remplacer(etat.doc, etat.sel.debut, etat.sel.fin, propre)
        return EtatRiche(doc, Plage.curseur(fin))
    }

    /** Remplace ce qui va de [debut] à [fin] par [ajout]. Rend la note et la position après l'ajout. */
    internal fun remplacer(doc: Document, debut: Int, fin: Int, ajout: String): Pair<Document, Int> {
        val morceaux = ajout.split('\n')
        if (morceaux.size == 1) {
            val i = doc.blocA(debut)
            if (i == doc.blocA(fin)) {
                val b = doc.blocs[i]
                val a = debut - doc.debuts[i]
                val z = fin - doc.debuts[i]
                val nouveau = b.copy(
                    texte = b.texte.substring(0, a) + ajout + b.texte.substring(z),
                    marques = if (b.genre == Genre.CODE) emptyList() else ajuster(b.marques, a, z, ajout.length),
                ).touche()
                return doc.avec(i, nouveau) to debut + ajout.length
            }
            return insererDansBloc(supprimer(doc, debut, fin), debut, ajout) to debut + ajout.length
        }
        // Plusieurs lignes : chaque retour à la ligne commence un nouveau paragraphe, comme la touche Entrée.
        var d = insererDansBloc(supprimer(doc, debut, fin), debut, morceaux[0])
        var position = debut + morceaux[0].length
        for (k in 1 until morceaux.size) {
            d = insererDansBloc(couper(d, position), position + 1, morceaux[k])
            position += 1 + morceaux[k].length
        }
        return d to position
    }

    private fun insererDansBloc(doc: Document, position: Int, ajout: String): Document {
        if (ajout.isEmpty()) return doc
        val i = doc.blocA(position)
        val b = doc.blocs[i]
        val a = position - doc.debuts[i]
        return doc.avec(
            i,
            b.copy(
                texte = b.texte.substring(0, a) + ajout + b.texte.substring(a),
                marques = if (b.genre == Genre.CODE) emptyList() else ajuster(b.marques, a, a, ajout.length),
            ).touche(),
        )
    }

    /** Efface ce qui va de [debut] à [fin] ; les paragraphes coupés en deux sont réunis. */
    internal fun supprimer(doc: Document, debut: Int, fin: Int): Document {
        if (debut >= fin) return doc
        val i = doc.blocA(debut)
        val j = doc.blocA(fin)
        val a = debut - doc.debuts[i]
        val z = fin - doc.debuts[j]
        val gauche = doc.blocs[i]
        if (i == j) {
            return doc.avec(i, gauche.copy(texte = gauche.texte.removeRange(a, z), marques = ajuster(gauche.marques, a, z, 0)).touche())
        }
        val droite = doc.blocs[j]
        // Une ligne vide ne décide pas du genre : c'est le paragraphe qui la suit qui le garde.
        val base = if (gauche.texte.isEmpty() && (gauche.genre == Genre.P || droite.genre == Genre.CODE)) droite else gauche
        val reuni = when {
            base === droite && z == 0 -> droite
            base === gauche && a == gauche.texte.length && z == droite.texte.length -> gauche
            else -> base.copy(
                texte = gauche.texte.substring(0, a) + droite.texte.substring(z),
                marques = if (base.genre == Genre.CODE) emptyList()
                else normaliser(decouper(gauche.marques, 0, a, 0) + decouper(droite.marques, z, droite.texte.length, a)),
            ).touche()
        }
        return doc.remplacerBlocs(i, j, listOf(reuni))
    }

    /** Coupe en deux le paragraphe qui contient [position] (le nouveau commence en `position + 1`). */
    private fun couper(doc: Document, position: Int): Document {
        val i = doc.blocA(position)
        val b = doc.blocs[i]
        val o = position - doc.debuts[i]
        if (b.genre == Genre.CODE) {
            val gauche = if (o == b.texte.length) b else b.copy(texte = b.texte.substring(0, o)).touche()
            val droite = Bloc(Genre.CODE, b.texte.substring(o), cloture = b.cloture, rc = b.rc)
            return doc.remplacerBlocs(i, i, listOf(gauche, droite))
        }
        // Un titre placé tout entier après le curseur reste un titre : c'est la ligne vide qui passe devant.
        if (b.genre.titre && o == 0 && b.texte.isNotEmpty()) {
            return doc.remplacerBlocs(i, i, listOf(Bloc(Genre.P, rc = b.rc), b))
        }
        val genre = if (b.genre.titre) Genre.P else b.genre
        val gauche = if (o == b.texte.length) b else b.copy(texte = b.texte.substring(0, o), marques = decouper(b.marques, 0, o, 0)).touche()
        val droite = Bloc(
            genre = genre,
            texte = b.texte.substring(o),
            marques = decouper(b.marques, o, b.texte.length, 0),
            retrait = if (genre.liste) b.retrait else "",
            numero = if (genre == Genre.NUM) b.numero + 1 else 1,
            prefixe = when (genre) {
                Genre.PUCE, Genre.CITATION -> b.prefixe
                Genre.CASE -> prefixeDeCase(b.prefixe, false)
                else -> null
            },
            rc = b.rc,
        )
        return doc.remplacerBlocs(i, i, listOf(gauche, droite))
    }

    // ----- Entrée et retour arrière

    /** La touche Entrée. */
    fun entree(etat: EtatRiche): EtatRiche {
        var doc = etat.doc
        val position = etat.sel.debut
        if (!etat.sel.vide) {
            doc = supprimer(doc, etat.sel.debut, etat.sel.fin)
        } else {
            // Entrée sur un élément de liste vide sort de la liste.
            val i = doc.blocA(position)
            val b = doc.blocs[i]
            if ((b.genre.liste || b.genre == Genre.CITATION) && b.texte.isEmpty()) {
                return EtatRiche(doc.avec(i, Bloc(Genre.P, rc = b.rc)), Plage.curseur(position))
            }
        }
        return EtatRiche(couper(doc, position), Plage.curseur(position + 1))
    }

    /**
     * Retour arrière quand le curseur est au début d'un paragraphe : un élément de liste, un titre
     * ou une citation redevient du texte normal. Rend null s'il n'y a rien de tel à faire.
     */
    fun retourAuDebut(etat: EtatRiche): EtatRiche? {
        if (!etat.sel.vide) return null
        val i = etat.doc.blocA(etat.sel.debut)
        val b = etat.doc.blocs[i]
        if (etat.sel.debut != etat.doc.debuts[i] || b.genre == Genre.P || b.genre == Genre.CODE) return null
        return EtatRiche(etat.doc.avec(i, convertir(b, Genre.P, null)), etat.sel)
    }

    /** Ajoute une ligne de texte normal à la fin de la note (pour pouvoir écrire sous un bloc de code). */
    fun ajouterLigneFinale(etat: EtatRiche): EtatRiche {
        val dernier = etat.doc.blocs.last()
        val doc = Document(etat.doc.blocs + Bloc(Genre.P, rc = dernier.rc))
        return EtatRiche(doc, Plage.curseur(doc.texte.length))
    }

    // ----- Genre des paragraphes (barre d'outils)

    /** Le genre du premier paragraphe de la sélection. */
    fun genreCourant(etat: EtatRiche): Genre = etat.doc.blocs[etat.doc.blocA(etat.sel.debut)].genre

    /**
     * Change le genre des paragraphes de la sélection. Avec [bascule], redemander le genre déjà
     * en place revient au texte normal (boutons liste, case, citation, code).
     */
    fun changerGenre(etat: EtatRiche, genre: Genre, bascule: Boolean): EtatRiche {
        val doc = etat.doc
        var premier = doc.blocA(etat.sel.debut)
        var dernier = doc.blocA(etat.sel.fin)
        val cible = if (bascule && doc.blocs[premier].genre == genre) Genre.P else genre
        if (cible != Genre.CODE) {
            // Un bloc de code change en entier, même si une seule de ses lignes est sélectionnée.
            while (premier > 0 && memeCode(doc.blocs[premier], doc.blocs[premier - 1])) premier--
            while (dernier < doc.blocs.size - 1 && memeCode(doc.blocs[dernier], doc.blocs[dernier + 1])) dernier++
        }
        val plusieurs = dernier > premier
        val cloture = Cloture()
        val nouveaux = doc.blocs.subList(premier, dernier + 1).map { b ->
            if (b.genre == cible && !(cible == Genre.CODE && plusieurs)) b else convertir(b, cible, cloture)
        }
        return EtatRiche(doc.remplacerBlocs(premier, dernier, nouveaux), etat.sel)
    }

    private fun memeCode(a: Bloc, b: Bloc): Boolean = a.genre == Genre.CODE && b.genre == Genre.CODE && a.cloture === b.cloture

    private fun convertir(b: Bloc, cible: Genre, cloture: Cloture?): Bloc = when (cible) {
        Genre.CODE -> Bloc(Genre.CODE, b.texte, cloture = cloture ?: Cloture(), rc = b.rc)
        else -> Bloc(
            genre = cible,
            texte = b.texte,
            marques = if (b.genre == Genre.CODE) emptyList() else b.marques,
            retrait = if (cible.liste && b.genre.liste) b.retrait else "",
            rc = b.rc,
        )
    }

    /** Coche ou décoche la case du paragraphe numéro [bloc]. */
    fun cocher(etat: EtatRiche, bloc: Int): EtatRiche {
        val b = etat.doc.blocs.getOrNull(bloc) ?: return etat
        if (b.genre != Genre.CASE) return etat
        val coche = !b.coche
        return etat.copy(doc = etat.doc.avec(bloc, b.copy(coche = coche, prefixe = prefixeDeCase(b.prefixe, coche)).touche()))
    }

    // ----- Gras, italique, code, lien (bulle de sélection)

    private class Morceau(val bloc: Int, val debut: Int, val fin: Int)

    /** Les bouts de la sélection, paragraphe par paragraphe, hors blocs de code. */
    private fun morceaux(etat: EtatRiche): List<Morceau> {
        if (etat.sel.vide) return emptyList()
        val doc = etat.doc
        val sortie = ArrayList<Morceau>()
        for (i in doc.blocA(etat.sel.debut)..doc.blocA(etat.sel.fin)) {
            val b = doc.blocs[i]
            if (b.genre == Genre.CODE) continue
            val a = (etat.sel.debut - doc.debuts[i]).coerceIn(0, b.texte.length)
            val z = (etat.sel.fin - doc.debuts[i]).coerceIn(0, b.texte.length)
            if (z > a) sortie.add(Morceau(i, a, z))
        }
        return sortie
    }

    private fun couvert(marques: List<Marque>, style: Style, debut: Int, fin: Int): Boolean {
        var position = debut
        for (m in marques.filter { it.style == style }.sortedBy { it.debut }) {
            if (m.debut > position) break
            if (m.fin > position) position = m.fin
            if (position >= fin) return true
        }
        return position >= fin
    }

    /** Vrai si toute la sélection a déjà ce style (le bouton de la bulle est alors marqué). */
    fun styleActif(etat: EtatRiche, style: Style): Boolean {
        val m = morceaux(etat)
        return m.isNotEmpty() && m.all { couvert(etat.doc.blocs[it.bloc].marques, style, it.debut, it.fin) }
    }

    /** Vrai si ce style ne se propose pas ici : gras dans un titre, italique dans une citation, rien dans du code. */
    fun styleInterdit(etat: EtatRiche, style: Style): Boolean {
        val m = morceaux(etat)
        if (m.isEmpty()) return true
        if ((style == Style.CODE || style == Style.LIEN) && m.size > 1) return true
        val genre = genreCourant(etat)
        return when (style) {
            Style.GRAS -> genre.titre
            Style.ITALIQUE -> genre == Genre.CITATION
            Style.CODE -> !styleActif(etat, style) && m.any { '`' in etat.doc.blocs[it.bloc].texte.substring(it.debut, it.fin) }
            else -> false
        }
    }

    /** Met le style sur la sélection, ou le retire si toute la sélection l'a déjà. */
    fun basculerStyle(etat: EtatRiche, style: Style): EtatRiche {
        if (style == Style.LIEN || styleInterdit(etat, style)) return etat
        val actif = styleActif(etat, style)
        var doc = etat.doc
        for (m in morceaux(etat)) {
            val b = doc.blocs[m.bloc]
            val sans = retirer(b.marques, style, m.debut, m.fin)
            val marques = if (actif) sans else sans + Marque(m.debut, m.fin, style)
            doc = doc.avec(m.bloc, b.copy(marques = coherentes(b.texte, marques)).touche())
        }
        return etat.copy(doc = doc)
    }

    /** Un lien de la note, avec sa place dans le texte affiché. */
    class Lien(val bloc: Int, val debut: Int, val fin: Int, val url: String)

    /** Le lien sous le curseur ou dans la sélection, s'il y en a un. */
    fun lienSous(etat: EtatRiche): Lien? {
        val doc = etat.doc
        val i = doc.blocA(etat.sel.debut)
        if (i != doc.blocA(etat.sel.fin)) return null
        val a = etat.sel.debut - doc.debuts[i]
        val z = etat.sel.fin - doc.debuts[i]
        val m = doc.blocs[i].marques.firstOrNull {
            it.style == Style.LIEN && if (a == z) it.debut <= a && a <= it.fin else it.debut < z && it.fin > a
        } ?: return null
        return Lien(i, doc.debuts[i] + m.debut, doc.debuts[i] + m.fin, m.url ?: "")
    }

    /** Fait un lien du texte sélectionné. [adresse] est ce que l'utilisateur a tapé. */
    fun mettreLien(etat: EtatRiche, adresse: String): EtatRiche {
        val url = adressePropre(adresse)
        val m = morceaux(etat).singleOrNull() ?: return etat
        if (url.isEmpty()) return etat
        val b = etat.doc.blocs[m.bloc]
        val marques = retirer(b.marques, Style.LIEN, m.debut, m.fin) + Marque(m.debut, m.fin, Style.LIEN, url)
        return etat.copy(doc = etat.doc.avec(m.bloc, b.copy(marques = coherentes(b.texte, marques)).touche()))
    }

    /** Retire le lien sous le curseur ou dans la sélection : le texte reste. */
    fun retirerLien(etat: EtatRiche): EtatRiche {
        val lien = lienSous(etat) ?: return etat
        val b = etat.doc.blocs[lien.bloc]
        val d = etat.doc.debuts[lien.bloc]
        val marques = b.marques.filterNot { it.style == Style.LIEN && it.debut == lien.debut - d && it.fin == lien.fin - d }
        return etat.copy(doc = etat.doc.avec(lien.bloc, b.copy(marques = marques).touche()))
    }

    private val SCHEMA = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

    /** Une adresse tapée, rendue utilisable : sans espaces, avec `https://` si rien n'est précisé. */
    fun adressePropre(adresse: String): String {
        val nette = adresse.trim().filterNot { it.isWhitespace() || it == ')' }
        if (nette.isEmpty()) return ""
        return if (SCHEMA.containsMatchIn(nette)) nette else "https://$nette"
    }

    // ----- Les marques suivent le texte

    /** Retire [style] entre [debut] et [fin] : une marque plus large est coupée en deux. */
    private fun retirer(marques: List<Marque>, style: Style, debut: Int, fin: Int): List<Marque> = marques.flatMap { m ->
        if (m.style != style || m.fin <= debut || m.debut >= fin) listOf(m)
        else listOf(m.copy(fin = minOf(m.fin, debut)), m.copy(debut = maxOf(m.debut, fin))).filter { it.fin > it.debut }
    }

    /** Les marques de la partie [de]..[a] d'un texte, décalées pour commencer en [vers]. */
    private fun decouper(marques: List<Marque>, de: Int, a: Int, vers: Int): List<Marque> = marques.mapNotNull { m ->
        val d = maxOf(m.debut, de)
        val f = minOf(m.fin, a)
        if (f > d) m.copy(debut = d - de + vers, fin = f - de + vers) else null
    }

    /**
     * Déplace les marques quand [n] caractères remplacent ce qui allait de [a] à [z].
     * - Ce qu'on tape juste après un mot en gras n'est pas en gras ; au milieu du mot, si.
     * - Un texte qui en remplace un autre prend le style du premier caractère remplacé.
     * - Ce qui vient du fichier tel quel (BRUT, ECHAPPE) ne s'étend jamais à ce qui est tapé.
     */
    internal fun ajuster(marques: List<Marque>, a: Int, z: Int, n: Int): List<Marque> {
        if (marques.isEmpty() || (a == z && n == 0)) return marques
        val ecart = n - (z - a)
        val sortie = ArrayList<Marque>(marques.size + 1)
        for (m in marques) {
            val fige = m.style == Style.BRUT || m.style == Style.ECHAPPE
            when {
                m.fin <= a -> sortie.add(m)
                m.debut >= z -> sortie.add(m.copy(debut = m.debut + ecart, fin = m.fin + ecart))
                fige -> {
                    if (m.debut < a) sortie.add(m.copy(fin = a))
                    if (m.fin > z) sortie.add(m.copy(debut = a + n, fin = m.fin + ecart))
                }
                m.debut <= a -> sortie.add(m.copy(fin = if (m.fin >= z) m.fin + ecart else a + n))
                else -> if (m.fin > z) sortie.add(m.copy(debut = a + n, fin = m.fin + ecart))
            }
        }
        return normaliser(sortie)
    }
}

internal fun Document.avec(i: Int, bloc: Bloc): Document {
    val liste = blocs.toMutableList()
    liste[i] = bloc
    return Document(liste)
}

/** Remplace les paragraphes numéro [de] à [a] (compris) par [nouveaux]. */
internal fun Document.remplacerBlocs(de: Int, a: Int, nouveaux: List<Bloc>): Document {
    val liste = ArrayList<Bloc>(blocs.size - (a - de + 1) + nouveaux.size)
    liste.addAll(blocs.subList(0, de))
    liste.addAll(nouveaux)
    liste.addAll(blocs.subList(a + 1, blocs.size))
    return Document(liste)
}
