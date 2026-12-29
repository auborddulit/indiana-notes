package io.github.auborddulit.indiananotes.markdown

/** Ce que l'accueil, la recherche et le partage tirent d'une note : son titre, un extrait, son texte sans symboles. */
object Texte {

    /** Une case à cocher montrée sur une tuile. */
    data class Case(val texte: String, val coche: Boolean)

    /**
     * L'aperçu d'une note sous son titre.
     * @property extrait le début du texte, sur une ligne
     * @property cases les premières cases, si la note est faite de cases à cocher (sinon vide)
     * @property nombreCases le nombre total de cases de la note ; [cochees] : combien sont cochées
     */
    data class Apercu(val extrait: String, val cases: List<Case>, val nombreCases: Int, val cochees: Int) {
        val liste: Boolean get() = cases.isNotEmpty()
    }

    private const val LONGUEUR_TITRE = 200

    /** Les lignes de la note, sans symboles, avec leur genre. Les lignes ``` ne sont pas rendues. */
    private inline fun lignes(contenu: String, action: (genre: Genre, coche: Boolean, texte: () -> String) -> Boolean) {
        var code = false
        var debut = 0
        while (debut <= contenu.length) {
            var fin = contenu.indexOf('\n', debut)
            if (fin < 0) fin = contenu.length
            val ligne = contenu.substring(debut, fin).removeSuffix("\r")
            debut = fin + 1
            if (estCloture(ligne)) { code = !code; continue }
            val suite = if (code) {
                action(Genre.CODE, false) { ligne }
            } else {
                val c = classerLigne(ligne)
                val genre = when (c.genre) {
                    GenreLigne.H1 -> Genre.H1
                    GenreLigne.H2 -> Genre.H2
                    GenreLigne.H3 -> Genre.H3
                    GenreLigne.PUCE -> Genre.PUCE
                    GenreLigne.NUM -> Genre.NUM
                    GenreLigne.CASE -> Genre.CASE
                    GenreLigne.CITATION -> Genre.CITATION
                    else -> Genre.P
                }
                action(genre, c.coche) { Document.lireTexte(ligne.substring(c.marqueur)).first }
            }
            if (!suite) return
        }
    }

    /** Le titre d'une note : sa première ligne qui n'est pas vide, sans symboles. Vide si la note est vide. */
    fun titre(contenu: String): String {
        var titre = ""
        lignes(contenu) { _, _, texte ->
            val t = texte().trim()
            if (t.isEmpty()) true else { titre = t.take(LONGUEUR_TITRE); false }
        }
        return titre
    }

    /**
     * L'aperçu d'une note. La première ligne n'est pas répétée si c'est le [titre].
     * Une note « faite de cases à cocher » est une note dont la première ligne après le titre est une case.
     */
    fun apercu(contenu: String, titre: String, longueur: Int = 240, casesMontrees: Int = 4): Apercu {
        val extrait = StringBuilder()
        val cases = ArrayList<Case>()
        var nombreCases = 0
        var cochees = 0
        var titreVu = false
        var liste: Boolean? = null
        lignes(contenu) { genre, coche, texte ->
            if (genre == Genre.CASE) { nombreCases++; if (coche) cochees++ }
            val utile = when (liste) {
                null -> true
                true -> genre == Genre.CASE && (cases.size < casesMontrees || extrait.length < longueur)
                false -> extrait.length < longueur
            }
            if (utile) {
                val t = texte().trim()
                when {
                    t.isEmpty() && genre != Genre.CASE -> Unit
                    !titreVu && genre != Genre.CASE && t == titre.trim() -> titreVu = true
                    else -> {
                        titreVu = true
                        if (liste == null) liste = genre == Genre.CASE
                        if (liste == true) {
                            if (cases.size < casesMontrees) cases.add(Case(t, coche))
                            if (t.isNotEmpty() && extrait.length < longueur) {
                                if (extrait.isNotEmpty()) extrait.append(", ")
                                extrait.append(t)
                            }
                        } else if (t.isNotEmpty()) {
                            if (extrait.isNotEmpty()) extrait.append(' ')
                            extrait.append(t)
                        }
                    }
                }
            }
            true
        }
        return Apercu(extrait.toString().take(longueur), if (liste == true) cases else emptyList(), nombreCases, cochees)
    }

    /** Tout le texte de la note sans symboles, une ligne par paragraphe : sert à la recherche. */
    fun recherche(contenu: String): String {
        val sortie = StringBuilder(contenu.length)
        lignes(contenu) { _, _, texte ->
            if (sortie.isNotEmpty()) sortie.append('\n')
            sortie.append(texte())
            true
        }
        return sortie.toString()
    }

    /**
     * Le texte de la note pour « Partager le texte » : sans symboles Markdown, avec des puces,
     * des cases (☐ ☑) et l'adresse des liens entre parenthèses.
     */
    fun simple(contenu: String): String {
        val doc = Document.lire(contenu)
        return doc.blocs.joinToString("\n") { b ->
            val texte = avecAdresses(b)
            when (b.genre) {
                Genre.PUCE -> b.retrait + "• " + texte
                Genre.NUM -> b.retrait + b.numero + ". " + texte
                Genre.CASE -> b.retrait + (if (b.coche) "☑ " else "☐ ") + texte
                Genre.CITATION -> "> $texte"
                else -> texte
            }
        }.trimEnd()
    }

    private fun avecAdresses(b: Bloc): String {
        val liens = b.marques.filter { it.style == Style.LIEN && !it.url.isNullOrEmpty() }.sortedByDescending { it.fin }
        if (liens.isEmpty()) return b.texte
        val sortie = StringBuilder(b.texte)
        for (l in liens) {
            val libelle = b.texte.substring(l.debut.coerceIn(0, b.texte.length), l.fin.coerceIn(0, b.texte.length))
            if (libelle != l.url) sortie.insert(l.fin.coerceIn(0, sortie.length), " (" + l.url + ")")
        }
        return sortie.toString()
    }
}
