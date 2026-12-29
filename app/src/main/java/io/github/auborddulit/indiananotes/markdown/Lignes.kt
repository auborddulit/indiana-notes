package io.github.auborddulit.indiananotes.markdown

/**
 * Lecture du Markdown, ligne par ligne puis à l'intérieur d'une ligne.
 * Mêmes règles que le prototype de l'éditeur (`docs/prototype-editeur/index.html`), qui fait foi.
 * Ce fichier sert aux deux modes de l'éditeur : texte riche et Markdown.
 */

/** Genre d'un paragraphe de la note. */
enum class Genre {
    /** Texte normal. */
    P,

    /** Titre (`# `). */
    H1,

    /** Sous-titre (`## `). */
    H2,

    /** Petit titre (`### `) : lu et gardé, mais pas proposé dans la barre d'outils. */
    H3,

    /** Élément de liste à puces. */
    PUCE,

    /** Élément de liste numérotée : lu et gardé, mais pas proposé dans la barre d'outils. */
    NUM,

    /** Case à cocher. */
    CASE,

    CITATION,

    /** Une ligne d'un bloc de code. */
    CODE;

    val titre: Boolean get() = this == H1 || this == H2 || this == H3
    val liste: Boolean get() = this == PUCE || this == NUM || this == CASE
}

/** Ce qu'est une ligne du fichier Markdown. */
enum class GenreLigne { P, H1, H2, H3, PUCE, NUM, CASE, CITATION, CODE, CLOTURE }

/**
 * Une ligne du fichier, classée.
 * @property marqueur longueur des symboles de début de ligne (`## `, `- [ ] `, `> `…), retrait compris
 * @property retrait nombre d'espaces avant le marqueur d'une liste
 * @property ouvre pour une clôture (```` ``` ````) : vrai si elle ouvre un bloc de code
 */
class LigneClassee(
    val genre: GenreLigne,
    val marqueur: Int = 0,
    val retrait: Int = 0,
    val coche: Boolean = false,
    val numero: Int = 1,
    val ouvre: Boolean = false,
)

private val TITRE = Regex("""^(#{1,3}) """)
private val CASE = Regex("""^(\s*)[-*] \[([ xX])\](?: |$)""")
private val PUCE = Regex("""^(\s*)[-*] """)
private val NUMERO = Regex("""^(\s*)(\d{1,9})\. """)
private val CITATION = Regex("""^> ?""")

/** Vrai si la ligne ouvre ou ferme un bloc de code. */
fun estCloture(ligne: String): Boolean = ligne.startsWith("```")

/** Classe une ligne qui n'est ni dans un bloc de code, ni une clôture. */
fun classerLigne(ligne: String): LigneClassee {
    TITRE.find(ligne)?.let {
        val niveau = it.groupValues[1].length
        return LigneClassee(if (niveau == 1) GenreLigne.H1 else if (niveau == 2) GenreLigne.H2 else GenreLigne.H3, it.value.length)
    }
    CASE.find(ligne)?.let {
        return LigneClassee(GenreLigne.CASE, it.value.length, it.groupValues[1].length, coche = it.groupValues[2] != " ")
    }
    PUCE.find(ligne)?.let { return LigneClassee(GenreLigne.PUCE, it.value.length, it.groupValues[1].length) }
    NUMERO.find(ligne)?.let {
        return LigneClassee(GenreLigne.NUM, it.value.length, it.groupValues[1].length, numero = it.groupValues[2].toInt())
    }
    CITATION.find(ligne)?.let { return LigneClassee(GenreLigne.CITATION, it.value.length) }
    return LigneClassee(GenreLigne.P)
}

/** Classe toutes les lignes d'un fichier (sans les fins de ligne). */
fun classer(lignes: List<String>): List<LigneClassee> {
    val sortie = ArrayList<LigneClassee>(lignes.size)
    var code = false
    for (l in lignes) {
        when {
            estCloture(l) -> { sortie.add(LigneClassee(GenreLigne.CLOTURE, ouvre = !code)); code = !code }
            code -> sortie.add(LigneClassee(GenreLigne.CODE))
            else -> sortie.add(classerLigne(l))
        }
    }
    return sortie
}

// ----- À l'intérieur d'une ligne

/** Mise en forme d'un morceau de texte. */
enum class Style {
    GRAS, ITALIQUE, BARRE,

    /** Code dans une ligne. */
    CODE,
    LIEN,

    /**
     * Texte venu du fichier, à réécrire tel quel, sans le protéger : une image, ou un symbole
     * isolé (`2 * 3`). Sans cela, modifier une ligne abîmerait ce que l'app ne met pas en forme.
     */
    BRUT,

    /** Un caractère qui était protégé par `\` dans le fichier : il le reste. */
    ECHAPPE,
}

/** Un morceau reconnu dans une ligne. Les positions sont celles du texte analysé. */
sealed class Jeton {
    abstract val debut: Int
    abstract val fin: Int

    /** `\*` : le caractère protégé est en `debut + 1`. */
    class Echappe(override val debut: Int, override val fin: Int) : Jeton()

    /** Morceau gardé tel quel (image). */
    class Brut(override val debut: Int, override val fin: Int) : Jeton()

    /**
     * Texte mis en forme : [ouvre] symboles au début, [ferme] à la fin, le contenu entre les deux.
     * [enfants] : les morceaux reconnus dans le contenu (vide pour le code).
     */
    class Stylise(
        override val debut: Int,
        override val fin: Int,
        val style: Style,
        val ouvre: Int,
        val ferme: Int,
        val enfants: List<Jeton>,
        val url: String? = null,
    ) : Jeton() {
        val debutContenu: Int get() = debut + ouvre
        val finContenu: Int get() = fin - ferme
    }
}

// Un caractère protégé (`\x`) compte pour un seul élément : un `\*\*` tapé dans du gras ne le ferme pas.
private const val UN = """(?:\\.|[^\\])"""
private const val FIN = """(?:\\.|[^\s\\])"""
private const val HORS_MOT = """[\p{L}\p{N}_]"""

private val MOTIF = Regex(
    """(\\[!-/:-@\[-`{-~])""" +                                              // 1 : caractère protégé
        """|(`[^`]+`)""" +                                                   // 2 : code
        """|(!\[[^\]]*\]\([^)\s]*\))""" +                                    // 3 : image, gardée telle quelle
        """|(\*\*(?=\S)$UN*?$FIN\*\*(?!\*))""" +                             // 4 : gras **
        """|((?<!$HORS_MOT)__(?=\S)$UN*?${FIN}__(?!$HORS_MOT))""" +          // 5 : gras __
        """|(~~(?=\S)$UN*?$FIN~~)""" +                                       // 6 : barré
        """|(\*(?=[^\s*])(?:\\.|[^*\\])*?(?:\\.|[^\s*\\])\*)""" +            // 7 : italique *
        """|((?<!$HORS_MOT)_(?=[^\s_])(?:\\.|[^_\\])*?(?:\\.|[^\s_\\])_(?!$HORS_MOT))""" + // 8 : italique _
        """|(\[(?:\\.|[^\]\\])+\]\([^)\s]*\))""",                            // 9 : lien
)

/** Reconnaît la mise en forme dans [texte] (une ligne, sans son marqueur de début). */
fun jetons(texte: String): List<Jeton> = jetons(texte, 0, texte.length)

private fun jetons(source: String, de: Int, a: Int): List<Jeton> {
    if (de >= a) return emptyList()
    val morceau = source.substring(de, a)
    val sortie = ArrayList<Jeton>()
    for (m in MOTIF.findAll(morceau)) {
        val d = de + m.range.first
        val f = de + m.range.last + 1
        val g = m.groups
        when {
            g[1] != null -> sortie.add(Jeton.Echappe(d, f))
            g[2] != null -> sortie.add(Jeton.Stylise(d, f, Style.CODE, 1, 1, emptyList()))
            g[3] != null -> sortie.add(Jeton.Brut(d, f))
            g[4] != null || g[5] != null -> sortie.add(Jeton.Stylise(d, f, Style.GRAS, 2, 2, jetons(source, d + 2, f - 2)))
            g[6] != null -> sortie.add(Jeton.Stylise(d, f, Style.BARRE, 2, 2, jetons(source, d + 2, f - 2)))
            g[7] != null || g[8] != null -> sortie.add(Jeton.Stylise(d, f, Style.ITALIQUE, 1, 1, jetons(source, d + 1, f - 1)))
            else -> {
                val coupe = m.value.lastIndexOf("](")
                val url = m.value.substring(coupe + 2, m.value.length - 1)
                sortie.add(Jeton.Stylise(d, f, Style.LIEN, 1, m.value.length - coupe, jetons(source, d + 1, d + coupe), url))
            }
        }
    }
    return sortie
}

// ----- Protection de ce que l'utilisateur tape

private fun ponctuation(c: Char): Boolean = c in '!'..'/' || c in ':'..'@' || c in '['..'`' || c in '{'..'~'

private fun lettreOuChiffre(c: Char?): Boolean = c != null && (c.isLetterOrDigit() || c == '_')

/**
 * Vrai si le caractère en [i] de [texte], tapé par l'utilisateur, doit être protégé par `\` pour
 * rester du texte : `*`, `` ` ``, `[`, un `\` devant une ponctuation, le premier `~` de `~~`,
 * et un `_` au bord d'un mot. [dansLien] : protège aussi `]`, qui fermerait le texte du lien.
 */
fun aProteger(texte: String, i: Int, dansLien: Boolean = false): Boolean {
    val c = texte[i]
    return when (c) {
        '*', '`', '[' -> true
        ']' -> dansLien
        '\\' -> i + 1 < texte.length && ponctuation(texte[i + 1])
        '~' -> i + 1 < texte.length && texte[i + 1] == '~' && (i == 0 || texte[i - 1] != '~' || !aProteger(texte, i - 1))
        '_' -> !(lettreOuChiffre(texte.getOrNull(i - 1)) && lettreOuChiffre(texte.getOrNull(i + 1))) ||
            texte.getOrNull(i - 1) == '_' || texte.getOrNull(i + 1) == '_'
        else -> false
    }
}

private val DEBUT_A_PROTEGER = Regex("""^(?:#{1,6}\s|>|```)""")
private val LISTE_A_PROTEGER = Regex("""^(\s*)([-+]\s)""")
private val NUMERO_A_PROTEGER = Regex("""^(\s*\d+)([.)]\s)""")

/** Vrai si un texte tapé qui commence ainsi serait pris pour un titre, une liste, une citation ou du code. */
fun debutAProteger(texte: String): Boolean =
    DEBUT_A_PROTEGER.containsMatchIn(texte) || LISTE_A_PROTEGER.containsMatchIn(texte) || NUMERO_A_PROTEGER.containsMatchIn(texte)

/** Protège le début d'un paragraphe tapé : `## x` devient `\## x`, `- x` devient `\- x`, `1. x` devient `1\. x`. */
fun protegerDebut(texte: String): String = when {
    DEBUT_A_PROTEGER.containsMatchIn(texte) -> "\\" + texte
    LISTE_A_PROTEGER.containsMatchIn(texte) -> LISTE_A_PROTEGER.replace(texte) { it.groupValues[1] + "\\" + it.groupValues[2] }
    else -> NUMERO_A_PROTEGER.replace(texte) { it.groupValues[1] + "\\" + it.groupValues[2] }
}
