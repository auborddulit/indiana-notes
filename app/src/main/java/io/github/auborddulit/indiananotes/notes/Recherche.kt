package io.github.auborddulit.indiananotes.notes

import io.github.auborddulit.indiananotes.markdown.Texte
import java.text.Normalizer

/** Les tris proposés dans la recherche. */
enum class Tri { RECENTES, ANCIENNES, ALPHABETIQUE }

/** Un passage à surligner : de [debut] (compris) à [fin] (non comprise). */
data class Passage(val debut: Int, val fin: Int)

/**
 * Une note trouvée.
 * @property extrait le morceau de la note montré sous le titre, autour du premier mot trouvé
 * @property dansTitre les passages à surligner dans le titre ; [dansExtrait] : dans l'extrait
 */
data class Resultat(val note: Note, val extrait: String, val dansTitre: List<Passage>, val dansExtrait: List<Passage>)

/**
 * La recherche dans les notes du téléphone, sans réseau. Elle ne tient compte ni des majuscules
 * ni des accents (« ete » trouve « Été »). Tous les mots tapés doivent être dans la note :
 * dans son titre, son texte ou le nom de sa catégorie.
 */
class Recherche {

    private class Fiche(val contenu: String, val texte: String, val texteNormal: String)

    // Le texte sans symboles de chaque note, gardé d'une recherche à l'autre tant que la note ne change pas.
    private val fiches = HashMap<Long, Fiche>()

    private fun fiche(note: Note): Fiche {
        val connue = fiches[note.id]
        if (connue != null && connue.contenu == note.contenu) return connue
        val texte = Texte.recherche(note.contenu)
        return Fiche(note.contenu, texte, normaliser(texte)).also { fiches[note.id] = it }
    }

    fun chercher(notes: List<Note>, requete: String, tri: Tri): List<Resultat> {
        val mots = mots(requete)
        val trouvees = ArrayList<Resultat>()
        for (note in notes) {
            if (!note.visible) continue
            val f = fiche(note)
            val titreNormal = normaliser(note.titre)
            val categorieNormale = normaliser(note.categorie)
            if (!mots.all { it in f.texteNormal || it in titreNormal || it in categorieNormale }) continue
            val extrait = extrait(f, mots, note.titre)
            val dansExtrait = passages(normaliser(extrait), mots)
            trouvees.add(Resultat(note, extrait, passages(titreNormal, mots), dansExtrait))
        }
        fiches.keys.retainAll(notes.mapTo(HashSet()) { it.id })
        return when (tri) {
            Tri.RECENTES -> trouvees.sortedByDescending { it.note.modifie }
            Tri.ANCIENNES -> trouvees.sortedBy { it.note.modifie }
            Tri.ALPHABETIQUE -> trouvees.sortedBy { normaliser(it.note.titre) }
        }
    }

    /** L'extrait montré : autour du premier mot trouvé dans le texte, sinon le début de la note. */
    private fun extrait(f: Fiche, mots: List<String>, titre: String): String {
        val t = titre.trim()
        // Le titre est la première ligne : l'extrait commence après lui.
        val corps = if (t.isNotEmpty() && f.texte.trimStart().startsWith(t)) f.texte.indexOf(t) + t.length else 0
        var premier = -1
        for (m in mots) {
            val i = f.texteNormal.indexOf(m, corps)
            if (i >= 0 && (premier < 0 || i < premier)) premier = i
        }
        if (premier < 0) return f.texte.substring(corps).trim().replace('\n', ' ').take(LONGUEUR)
        val ligne = if (premier == 0) 0 else f.texte.lastIndexOf('\n', premier - 1) + 1
        val plancher = maxOf(ligne, corps)
        var debut = maxOf(plancher, premier - AVANT)
        val coupe = debut > plancher
        if (coupe) {
            // Commence au début d'un mot.
            val espace = f.texte.indexOf(' ', debut)
            if (espace in debut until premier) debut = espace + 1
        }
        val morceau = f.texte.substring(debut, minOf(f.texte.length, debut + LONGUEUR)).replace('\n', ' ').trim()
        return (if (coupe) "…" else "") + morceau
    }

    companion object {
        private const val LONGUEUR = 160
        private const val AVANT = 30

        /** Les mots d'une recherche, sans majuscules ni accents. */
        fun mots(requete: String): List<String> = normaliser(requete).split(Regex("\\s+")).filter { it.isNotEmpty() }.distinct()

        /** Le même texte sans majuscules ni accents, caractère pour caractère (la longueur ne change pas). */
        fun normaliser(texte: String): String {
            val sortie = StringBuilder(texte.length)
            for (c in texte) {
                if (c.code < 128) { sortie.append(c.lowercaseChar()); continue }
                if (Character.isSurrogate(c)) { sortie.append(c); continue }
                val decompose = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
                sortie.append(decompose[0].lowercaseChar())
            }
            return sortie.toString()
        }

        /** Où se trouvent les [mots] dans un texte déjà passé par [normaliser]. Les passages qui se touchent sont réunis. */
        fun passages(texteNormal: String, mots: List<String>): List<Passage> {
            val bruts = ArrayList<Passage>()
            for (m in mots) {
                if (m.isEmpty()) continue
                var i = texteNormal.indexOf(m)
                while (i >= 0) {
                    bruts.add(Passage(i, i + m.length))
                    i = texteNormal.indexOf(m, i + m.length)
                }
            }
            bruts.sortBy { it.debut }
            val sortie = ArrayList<Passage>()
            for (p in bruts) {
                val dernier = sortie.lastOrNull()
                if (dernier != null && p.debut <= dernier.fin) sortie[sortie.size - 1] = Passage(dernier.debut, maxOf(dernier.fin, p.fin))
                else sortie.add(p)
            }
            return sortie
        }
    }
}
