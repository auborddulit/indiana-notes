package io.github.auborddulit.indiananotes.notes

/**
 * Ce qui distingue deux versions d'une même note, pour aider à choisir laquelle garder.
 */
object Versions {
    /**
     * La première ligne qui n'est pas la même dans [a] et dans [b] : ce qu'elle dit dans chacune.
     * Les lignes vides ne comptent pas. Une version qui n'a plus rien à cet endroit donne « ».
     * Deux textes identiques (aux lignes vides près) donnent deux « ».
     */
    fun premiereDifference(a: String, b: String): Pair<String, String> {
        val la = lignes(a)
        val lb = lignes(b)
        var i = 0
        while (i < la.size && i < lb.size && la[i] == lb[i]) i++
        return la.getOrElse(i) { "" } to lb.getOrElse(i) { "" }
    }

    /**
     * Deux lignes qui commencent pareil : leur début commun est coupé (à un mot entier) pour que ce
     * qui les distingue se voie tout de suite. Il reste au plus [marge] caractères communs devant.
     */
    fun resserrer(a: String, b: String, marge: Int = 16): Pair<String, String> {
        var commun = 0
        while (commun < a.length && commun < b.length && a[commun] == b[commun]) commun++
        if (commun <= marge) return a to b
        val debut = a.lastIndexOf(' ', commun - marge) + 1
        return a.substring(debut) to b.substring(debut)
    }

    private fun lignes(texte: String): List<String> = texte.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
}
