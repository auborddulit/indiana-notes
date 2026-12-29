package io.github.auborddulit.indiananotes.markdown

/**
 * Un morceau de texte mis en forme dans un paragraphe : de [debut] (compris) à [fin] (non comprise).
 * @property url l'adresse, pour un lien
 * @property symbole le symbole lu dans le fichier (`__` au lieu de `**`, `_` au lieu de `*`), pour le réécrire pareil
 */
data class Marque(val debut: Int, val fin: Int, val style: Style, val url: String? = null, val symbole: String? = null)

/**
 * Les deux lignes ```` ``` ```` qui entourent un bloc de code, telles qu'elles sont dans le fichier.
 * Les lignes de code qui se suivent et partagent la même clôture forment un seul bloc.
 * [fermeture] est null quand le bloc n'était pas fermé dans le fichier.
 */
class Cloture(val ouverture: String = "```", val fermeture: String? = "```")

/**
 * Un paragraphe de la note, tel que l'utilisateur le voit : sans symboles.
 *
 * @property texte le texte affiché
 * @property retrait les espaces devant un élément de liste imbriqué
 * @property prefixe le marqueur exact lu dans le fichier (`* `, `- [X] `…), réécrit tel quel tant que le genre ne change pas
 * @property fantome ligne vide montrée pour un bloc de code qui n'a aucune ligne dans le fichier
 * @property source la ligne du fichier, tant que le paragraphe n'a pas été touché : elle est réécrite au caractère près
 * @property rc vrai si la ligne finissait par un retour chariot (fichier venu de Windows)
 */
data class Bloc(
    val genre: Genre = Genre.P,
    val texte: String = "",
    val marques: List<Marque> = emptyList(),
    val retrait: String = "",
    val coche: Boolean = false,
    val numero: Int = 1,
    val prefixe: String? = null,
    val cloture: Cloture? = null,
    val fantome: Boolean = false,
    val source: String? = null,
    val rc: Boolean = false,
) {
    /** Le même paragraphe, marqué comme touché : il sera réécrit à partir de ce qui est affiché. */
    fun touche(): Bloc = copy(source = null, fantome = fantome && texte.isEmpty())

    /** Les marques visibles (le gras, le lien…), sans celles qui ne servent qu'à réécrire le fichier. */
    val marquesVisibles: List<Marque> get() = marques.filter { it.style != Style.BRUT && it.style != Style.ECHAPPE }
}

/**
 * La note en texte riche : une liste de paragraphes. Le texte montré dans l'éditeur est celui des
 * paragraphes, séparés par des retours à la ligne ([texte]).
 *
 * Règle d'or : `Document.lire(x).versMarkdown() == x` pour n'importe quel texte `x`. Un paragraphe
 * que l'utilisateur n'a pas touché est réécrit tel qu'il était dans le fichier.
 */
class Document(blocs: List<Bloc>) {
    val blocs: List<Bloc> = if (blocs.isEmpty()) listOf(Bloc()) else blocs

    /** Le texte affiché : les paragraphes séparés par `\n`. */
    val texte: String by lazy { this.blocs.joinToString("\n") { it.texte } }

    /** Position du début de chaque paragraphe dans [texte]. */
    val debuts: IntArray by lazy {
        val t = IntArray(this.blocs.size)
        var p = 0
        for (i in this.blocs.indices) { t[i] = p; p += this.blocs[i].texte.length + 1 }
        t
    }

    /** Numéro du paragraphe qui contient la position [position] de [texte] (la fin d'un paragraphe lui appartient). */
    fun blocA(position: Int): Int {
        var bas = 0
        var haut = blocs.size - 1
        while (bas < haut) {
            val milieu = (bas + haut + 1) / 2
            if (debuts[milieu] <= position) bas = milieu else haut = milieu - 1
        }
        return bas
    }

    fun finDe(i: Int): Int = debuts[i] + blocs[i].texte.length

    override fun equals(other: Any?): Boolean = other is Document && other.blocs == blocs
    override fun hashCode(): Int = blocs.hashCode()

    /** Écrit la note en Markdown. */
    fun versMarkdown(): String {
        val lignes = ArrayList<String>(blocs.size + 4)
        var i = 0
        while (i < blocs.size) {
            val b = blocs[i]
            if (b.genre != Genre.CODE) {
                lignes.add(b.source ?: ecrireBloc(b))
                i++
                continue
            }
            // Un bloc de code : les lignes qui se suivent avec la même clôture.
            val cloture = b.cloture ?: Cloture()
            var fin = i
            while (fin + 1 < blocs.size && blocs[fin + 1].genre == Genre.CODE && blocs[fin + 1].cloture === b.cloture) fin++
            lignes.add(cloture.ouverture)
            for (k in i..fin) {
                val ligne = blocs[k]
                if (ligne.fantome && ligne.texte.isEmpty() && i == fin) continue
                // Une ligne de code tapée qui commence par ``` fermerait le bloc : une espace devant l'en empêche.
                val texte = if (estCloture(ligne.texte)) " " + ligne.texte else ligne.texte
                lignes.add(texte + if (ligne.rc) "\r" else "")
            }
            if (cloture.fermeture != null) lignes.add(cloture.fermeture)
            // Un bloc qui n'était pas fermé dans le fichier doit l'être dès que quelque chose le suit.
            else if (fin + 1 < blocs.size) lignes.add("```" + if (cloture.ouverture.endsWith("\r")) "\r" else "")
            i = fin + 1
        }
        return lignes.joinToString("\n")
    }

    companion object {
        /** Lit un fichier Markdown. */
        fun lire(markdown: String): Document {
            val lignes = markdown.split("\n")
            val blocs = ArrayList<Bloc>(lignes.size)
            var i = 0
            while (i < lignes.size) {
                val brute = lignes[i]
                if (estCloture(brute)) {
                    var fin = i + 1
                    while (fin < lignes.size && !estCloture(lignes[fin])) fin++
                    val cloture = Cloture(brute, if (fin < lignes.size) lignes[fin] else null)
                    if (fin == i + 1) {
                        blocs.add(Bloc(Genre.CODE, cloture = cloture, fantome = true))
                    } else {
                        for (k in i + 1 until fin) {
                            val rc = lignes[k].endsWith("\r")
                            blocs.add(Bloc(Genre.CODE, lignes[k].removeSuffix("\r"), cloture = cloture, rc = rc))
                        }
                    }
                    i = fin + 1
                    continue
                }
                blocs.add(lireLigne(brute))
                i++
            }
            return Document(blocs)
        }

        /** Lit une ligne qui n'est pas du code. */
        fun lireLigne(brute: String): Bloc {
            val rc = brute.endsWith("\r")
            val ligne = brute.removeSuffix("\r")
            val c = classerLigne(ligne)
            val (texte, marques) = lireTexte(ligne.substring(c.marqueur))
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
            return Bloc(
                genre, texte, marques,
                retrait = if (genre.liste) ligne.substring(0, c.retrait) else "",
                coche = c.coche, numero = c.numero,
                prefixe = if (c.marqueur > 0) ligne.substring(0, c.marqueur) else null,
                source = brute, rc = rc,
            )
        }

        /** Lit le texte d'une ligne (sans son marqueur) : rend le texte affiché et ses marques. */
        fun lireTexte(source: String): Pair<String, List<Marque>> {
            val sortie = StringBuilder(source.length)
            val marques = ArrayList<Marque>()
            parcourir(source, 0, source.length, jetons(source), sortie, marques, dansLien = false)
            // Un début qui serait protégé s'il était tapé (« #### x », « + x », « 1) x ») est gardé tel quel.
            if (sortie.isNotEmpty() && debutAProteger(source)) marques.add(Marque(0, 1, Style.BRUT))
            return sortie.toString() to normaliser(marques)
        }

        private fun parcourir(
            source: String, de: Int, a: Int, jetons: List<Jeton>,
            sortie: StringBuilder, marques: MutableList<Marque>, dansLien: Boolean,
        ) {
            var position = de
            fun libre(fin: Int) {
                if (fin <= position) return
                val base = sortie.length
                val morceau = source.substring(position, fin)
                sortie.append(morceau)
                // Les symboles isolés du fichier (« 2 * 3 ») restent tels quels.
                for (k in morceau.indices) if (aProteger(morceau, k, dansLien)) marques.add(Marque(base + k, base + k + 1, Style.BRUT))
                position = fin
            }
            for (j in jetons) {
                libre(j.debut)
                val debut = sortie.length
                when (j) {
                    is Jeton.Echappe -> {
                        sortie.append(source[j.debut + 1])
                        marques.add(Marque(debut, debut + 1, Style.ECHAPPE))
                    }
                    is Jeton.Brut -> {
                        sortie.append(source, j.debut, j.fin)
                        marques.add(Marque(debut, sortie.length, Style.BRUT))
                    }
                    is Jeton.Stylise -> {
                        if (j.style == Style.CODE) {
                            sortie.append(source, j.debutContenu, j.finContenu)
                        } else {
                            parcourir(source, j.debutContenu, j.finContenu, j.enfants, sortie, marques, dansLien || j.style == Style.LIEN)
                        }
                        val symbole = source.substring(j.debut, j.debut + j.ouvre).takeIf { it.startsWith("_") }
                        marques.add(Marque(debut, sortie.length, j.style, j.url, symbole))
                    }
                }
                position = j.fin
            }
            libre(a)
        }
    }
}

// ----- Écriture d'un paragraphe

private val COCHE_DU_PREFIXE = Regex("""\[[ xX]\]""")

/** Le marqueur d'une case, avec sa coche mise à jour (le reste du marqueur du fichier est gardé). */
fun prefixeDeCase(prefixe: String?, coche: Boolean): String? =
    prefixe?.let { COCHE_DU_PREFIXE.replaceFirst(it, if (coche) "[x]" else "[ ]") }

/** Le marqueur de début de ligne d'un paragraphe (`## `, `- [x] `…). */
fun marqueur(b: Bloc): String {
    val lu = b.prefixe
    if (lu != null) {
        // « - [ ]texte » ne serait plus une case, « > texte » perdrait son espace de début.
        val collerait = (b.genre == Genre.CASE && b.texte.isNotEmpty()) || (b.genre == Genre.CITATION && b.texte.startsWith(" "))
        return if (collerait && !lu.endsWith(" ")) "$lu " else lu
    }
    return when (b.genre) {
        Genre.P, Genre.CODE -> ""
        Genre.H1 -> "# "
        Genre.H2 -> "## "
        Genre.H3 -> "### "
        Genre.PUCE -> b.retrait + "- "
        Genre.NUM -> b.retrait + b.numero + ". "
        Genre.CASE -> b.retrait + (if (b.coche) "- [x] " else "- [ ] ")
        Genre.CITATION -> "> "
    }
}

/**
 * Écrit un paragraphe (pas une ligne de code) en Markdown, à partir de ce qui est affiché.
 *
 * Chaque essai est relu : la ligne écrite doit redonner le même texte et la même mise en forme.
 * Si ce n'est pas le cas (des symboles qui se touchent et se lisent de travers), on essaie les
 * autres symboles (`_` et `__`), puis on garde le texte sans sa mise en forme plutôt que de l'abîmer.
 */
fun ecrireBloc(b: Bloc): String {
    val marques = coherentes(b.texte, b.marques)
    val voulu = empreinte(b.texte, marques)
    val soulignes = marques.map { if (it.style == Style.ITALIQUE && it.symbole == null) it.copy(symbole = "_") else it }
    val essais = listOf(
        marques,
        soulignes,
        marques.map { if (it.style == Style.GRAS && it.symbole == null) it.copy(symbole = "__") else it },
        soulignes.map { if (it.style == Style.GRAS && it.symbole == null) it.copy(symbole = "__") else it },
    )
    for ((n, essai) in essais.withIndex()) {
        if (n > 0 && essai == marques) continue
        val ligne = ecrireLigne(b, essai)
        if (fidele(ligne, b, voulu)) return ligne
    }
    val sansStyle = ecrireLigne(b, marques.filter { it.style == Style.BRUT || it.style == Style.ECHAPPE })
    if (fidele(sansStyle, b, null)) return sansStyle
    return ecrireLigne(b, emptyList())
}

private fun ecrireLigne(b: Bloc, marques: List<Marque>): String {
    var corps = ecrire(b.texte, marques)
    val gardeTelQuel = marques.any { it.debut == 0 && it.fin > 0 && it.style == Style.BRUT }
    if (!gardeTelQuel) corps = protegerDebut(corps)
    return marqueur(b) + corps + if (b.rc) "\r" else ""
}

private fun fidele(ligne: String, b: Bloc, voulu: List<Any?>?): Boolean {
    if (estCloture(ligne)) return false
    val relu = Document.lireLigne(ligne)
    if (relu.genre != b.genre || relu.texte != b.texte) return false
    if (b.genre == Genre.CASE && relu.coche != b.coche) return false
    return voulu == null || empreinte(relu.texte, relu.marques) == voulu
}

/** Ce qui se voit d'une mise en forme : pour chaque caractère qui n'est pas un espace, ses styles et son lien. */
private fun empreinte(texte: String, marques: List<Marque>): List<Any?> {
    val masques = IntArray(texte.length)
    val liens = arrayOfNulls<String>(texte.length)
    for (m in marques) {
        if (m.style == Style.BRUT || m.style == Style.ECHAPPE) continue
        for (k in m.debut.coerceIn(0, texte.length) until m.fin.coerceIn(0, texte.length)) {
            masques[k] = masques[k] or (1 shl m.style.ordinal)
            if (m.style == Style.LIEN) liens[k] = m.url ?: ""
        }
    }
    val sortie = ArrayList<Any?>()
    for (k in texte.indices) if (!texte[k].isWhitespace()) { sortie.add(masques[k]); sortie.add(liens[k]) }
    return sortie
}

private val ORDRE = listOf(Style.LIEN, Style.GRAS, Style.ITALIQUE, Style.BARRE, Style.CODE)

private fun ouvrant(m: Marque): String = when (m.style) {
    Style.GRAS -> m.symbole ?: "**"
    Style.ITALIQUE -> m.symbole ?: "*"
    Style.BARRE -> "~~"
    Style.CODE -> "`"
    Style.LIEN -> "["
    else -> ""
}

private fun fermant(m: Marque): String = when (m.style) {
    Style.LIEN -> "](" + (m.url ?: "") + ")"
    else -> ouvrant(m)
}

/**
 * Rend des marques qui peuvent s'écrire en Markdown : dans les limites du texte, le gras et
 * l'italique collés au texte (« ** gras** » n'est pas du gras), et rien d'autre dans du code.
 */
fun coherentes(texte: String, marquesBrutes: List<Marque>): List<Marque> {
    if (marquesBrutes.isEmpty()) return marquesBrutes
    val styles = ArrayList<Marque>()
    val gardees = ArrayList<Marque>()
    for (m in normaliser(marquesBrutes)) {
        val d = m.debut.coerceIn(0, texte.length)
        val f = m.fin.coerceIn(d, texte.length)
        if (f <= d) continue
        when (m.style) {
            Style.BRUT, Style.ECHAPPE -> gardees.add(m.copy(debut = d, fin = f))
            Style.CODE -> if ('`' !in texte.substring(d, f)) styles.add(m.copy(debut = d, fin = f))
            Style.LIEN -> styles.add(m.copy(debut = d, fin = f))
            else -> {
                var dd = d
                var ff = f
                while (dd < ff && texte[dd].isWhitespace()) dd++
                while (ff > dd && texte[ff - 1].isWhitespace()) ff--
                if (ff > dd) styles.add(m.copy(debut = dd, fin = ff))
            }
        }
    }
    // Le code ne contient aucune autre mise en forme : on coupe les autres marques autour de lui.
    val codes = styles.filter { it.style == Style.CODE }
    if (codes.isEmpty()) return normaliser(styles + gardees)
    val sortie = ArrayList<Marque>(codes)
    for (m in styles + gardees) {
        if (m.style == Style.CODE) continue
        val gardee = m.style == Style.BRUT || m.style == Style.ECHAPPE
        var morceaux = listOf(m)
        for (c in codes) {
            morceaux = morceaux.flatMap { x ->
                when {
                    c.fin <= x.debut || c.debut >= x.fin -> listOf(x)
                    c.debut <= x.debut && c.fin >= x.fin -> emptyList() // en plein dans le code
                    gardee -> listOf(x.copy(fin = minOf(x.fin, c.debut)), x.copy(debut = maxOf(x.debut, c.fin)))
                    x.debut <= c.debut && x.fin >= c.fin -> listOf(x) // la marque entoure le code
                    c.debut < x.debut -> listOf(x.copy(debut = c.fin))
                    else -> listOf(x.copy(fin = c.debut))
                }
            }.filter { it.fin > it.debut }
        }
        sortie.addAll(morceaux)
    }
    return normaliser(sortie)
}

/**
 * Écrit en Markdown un texte et ses marques. Ce que l'utilisateur a tapé est protégé (`\*`) ;
 * ce qui vient du fichier (marques BRUT et ECHAPPE) est réécrit comme il était.
 */
fun ecrireTexte(texte: String, marques: List<Marque>): String = ecrire(texte, coherentes(texte, marques))

private fun ecrire(texte: String, marques: List<Marque>): String {
    if (texte.isEmpty()) return ""
    if (marques.isEmpty()) return proteger(texte, 0, texte.length, null, false)

    val brut = BooleanArray(texte.length)
    val echappe = BooleanArray(texte.length)
    val toutes = ArrayList<Marque>()
    for (m in marques) {
        when (m.style) {
            Style.BRUT -> for (k in m.debut until m.fin) brut[k] = true
            Style.ECHAPPE -> for (k in m.debut until m.fin) echappe[k] = true
            else -> toutes.add(m)
        }
    }

    // Découpe le texte aux bords des marques, puis ouvre et ferme les symboles comme des parenthèses.
    val bornes = sortedSetOf(0, texte.length)
    for (m in toutes) { bornes.add(m.debut); bornes.add(m.fin) }
    val points = bornes.toList()
    val sortie = StringBuilder(texte.length + 16)
    val pile = ArrayList<Marque>()
    for (p in 0 until points.size - 1) {
        val d = points[p]
        val f = points[p + 1]
        val actives = toutes.filter { it.debut <= d && it.fin >= f }
        // Ferme, en partant du haut de la pile, jusqu'à la plus basse des marques qui s'arrêtent ici.
        val premiereAFermer = pile.indexOfFirst { m -> actives.none { it === m } }
        val aRouvrir = ArrayList<Marque>()
        if (premiereAFermer >= 0) {
            for (k in pile.size - 1 downTo premiereAFermer) {
                val m = pile.removeAt(k)
                sortie.append(fermant(m))
                if (actives.any { it === m }) aRouvrir.add(m)
            }
        }
        // Ouvre les nouvelles : celle qui finit le plus loin d'abord, pour qu'elles s'emboîtent.
        val aOuvrir = (aRouvrir + actives.filter { m -> pile.none { it === m } && aRouvrir.none { it === m } })
            .sortedWith(compareByDescending<Marque> { it.fin }.thenBy { ORDRE.indexOf(it.style) })
        for (m in aOuvrir) { sortie.append(ouvrant(m)); pile.add(m) }
        val dansCode = pile.any { it.style == Style.CODE }
        val dansLien = pile.any { it.style == Style.LIEN }
        if (dansCode) sortie.append(texte, d, f)
        else sortie.append(proteger(texte, d, f, Pair(brut, echappe), dansLien))
    }
    for (k in pile.size - 1 downTo 0) sortie.append(fermant(pile[k]))
    return sortie.toString()
}

private fun proteger(texte: String, de: Int, a: Int, drapeaux: Pair<BooleanArray, BooleanArray>?, dansLien: Boolean): String {
    val sortie = StringBuilder(a - de + 8)
    for (i in de until a) {
        val c = texte[i]
        when {
            drapeaux != null && drapeaux.second[i] -> sortie.append('\\').append(c)
            drapeaux != null && drapeaux.first[i] -> sortie.append(c)
            aProteger(texte, i, dansLien) -> sortie.append('\\').append(c)
            else -> sortie.append(c)
        }
    }
    return sortie.toString()
}

/** Range les marques et réunit celles de même style qui se touchent ou se chevauchent. */
fun normaliser(marques: List<Marque>): List<Marque> {
    if (marques.size < 2) return marques.filter { it.fin > it.debut }
    val tri = marques.filter { it.fin > it.debut }
        .sortedWith(compareBy<Marque> { it.style.ordinal }.thenBy { it.url ?: "" }.thenBy { it.symbole ?: "" }.thenBy { it.debut })
    val sortie = ArrayList<Marque>(tri.size)
    for (m in tri) {
        val dernier = sortie.lastOrNull()
        if (dernier != null && dernier.style == m.style && dernier.url == m.url && dernier.symbole == m.symbole && m.debut <= dernier.fin) {
            sortie[sortie.size - 1] = dernier.copy(fin = maxOf(dernier.fin, m.fin))
        } else {
            sortie.add(m)
        }
    }
    return sortie.sortedWith(compareBy<Marque> { it.debut }.thenByDescending { it.fin }.thenBy { it.style.ordinal })
}
