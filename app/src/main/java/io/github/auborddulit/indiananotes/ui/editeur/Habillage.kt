package io.github.auborddulit.indiananotes.ui.editeur

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.auborddulit.indiananotes.editeur.Md
import io.github.auborddulit.indiananotes.editeur.Sorte
import io.github.auborddulit.indiananotes.markdown.Bloc
import io.github.auborddulit.indiananotes.markdown.Document
import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.indiananotes.markdown.Style

/** Les couleurs dont l'éditeur a besoin. Elles viennent toutes du kit (voir `couleursEditeur`). */
class CouleursEditeur(
    val texte: Color,
    val secondaire: Color,
    val attenue: Color,
    val accent: Color,
    val surAccent: Color,
    val carte: Color,
    val selection: Color,
)

/**
 * Les tailles de l'éditeur, reprises du prototype (texte de 17, interligne 1,6, première ligne
 * 1,55 fois plus grande…), multipliées par le réglage « Taille du texte ».
 */
class Mesures(
    facteur: Float,
    val retraitListe: TextUnit,
    val pasRetrait: TextUnit,
    val retraitCitation: TextUnit,
    val retraitCode: TextUnit,
    /** L'espace ajouté au-dessus et au-dessous d'un bloc de code (marge + bord du fond). */
    val espaceCode: TextUnit,
) {
    val texte = (17f * facteur).sp
    val ligne = (27f * facteur).sp
    val premiere = (26f * facteur).sp
    val lignePremiere = (36f * facteur).sp
    val h1 = (24.5f * facteur).sp
    val ligneH1 = (44f * facteur).sp
    val h2 = (20.5f * facteur).sp
    val ligneH2 = (40f * facteur).sp
    val h3 = (18f * facteur).sp
    val ligneH3 = (36f * facteur).sp
    val code = (14.5f * facteur).sp
    val ligneCode = (23f * facteur).sp
}

/** Vrai si la première ligne de la note s'affiche comme son titre, avec la catégorie et la date dessous. */
fun premiereEnTitre(doc: Document): Boolean = doc.blocs[0].genre == Genre.P || doc.blocs[0].genre.titre

/** Nombre d'espaces d'un retrait de liste (une tabulation en vaut quatre). */
fun niveau(b: Bloc): Int = b.retrait.count { it != '\t' } + 4 * b.retrait.count { it == '\t' }

private val CENTRE = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
private val BAS = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None)
private val HAUT = LineHeightStyle(LineHeightStyle.Alignment.Top, LineHeightStyle.Trim.None)

private fun memeCode(a: Bloc?, b: Bloc): Boolean = a != null && a.genre == Genre.CODE && b.genre == Genre.CODE && a.cloture === b.cloture

/**
 * Habille la note en texte riche. Chaque paragraphe de la note devient un paragraphe du champ,
 * avec son retrait et son interligne.
 *
 * Le champ de texte de Compose commence une nouvelle ligne à chaque paragraphe : le retour à la
 * ligne du texte est donc remplacé par une espace (sinon chaque paragraphe serait suivi d'une
 * ligne vide). Seul celui de la première ligne est gardé quand elle sert de titre : la ligne vide
 * qu'il laisse est la place de la pastille de catégorie et de la date.
 * Une espace de plus termine le texte, pour qu'un dernier paragraphe vide ait quand même sa ligne.
 */
fun habillerRiche(doc: Document, c: CouleursEditeur, m: Mesures): TransformedText {
    val titre = premiereEnTitre(doc)
    val texte = StringBuilder(doc.texte.length + 2)
    val spans = ArrayList<AnnotatedString.Range<SpanStyle>>()
    val paragraphes = ArrayList<AnnotatedString.Range<ParagraphStyle>>()
    val dernier = doc.blocs.size - 1
    for ((i, b) in doc.blocs.withIndex()) {
        val debut = texte.length
        texte.append(b.texte)
        when {
            i == 0 && titre -> { texte.append('\n'); if (dernier == 0) texte.append(' ') }
            else -> texte.append(' ')
        }
        val premiere = i == 0 && b.genre == Genre.P
        val retrait = when (b.genre) {
            Genre.PUCE, Genre.NUM, Genre.CASE -> (m.retraitListe.value + m.pasRetrait.value * niveau(b)).sp
            Genre.CITATION -> m.retraitCitation
            Genre.CODE -> m.retraitCode
            else -> 0.sp
        }
        val (taille, ligne) = when {
            premiere -> m.premiere to m.lignePremiere
            b.genre == Genre.H1 -> m.h1 to (if (i == 0) m.lignePremiere else m.ligneH1)
            b.genre == Genre.H2 -> m.h2 to (if (i == 0) m.lignePremiere else m.ligneH2)
            b.genre == Genre.H3 -> m.h3 to (if (i == 0) m.lignePremiere else m.ligneH3)
            b.genre == Genre.CODE -> m.code to m.ligneCode
            else -> m.texte to m.ligne
        }
        // La première et la dernière ligne d'un bloc de code sont plus hautes : c'est la marge autour du bloc.
        val debutCode = b.genre == Genre.CODE && !memeCode(doc.blocs.getOrNull(i - 1), b)
        val finCode = b.genre == Genre.CODE && !memeCode(doc.blocs.getOrNull(i + 1), b)
        val hauteur = if (debutCode || finCode) (ligne.value + m.espaceCode.value * ((if (debutCode) 1 else 0) + (if (finCode) 1 else 0))).sp else ligne
        paragraphes.add(
            AnnotatedString.Range(
                ParagraphStyle(
                    lineHeight = hauteur,
                    textIndent = TextIndent(retrait, retrait),
                    lineHeightStyle = when {
                        // L'espace au-dessus d'un titre : sa ligne est plus haute, et le texte posé en bas.
                        b.genre.titre && i > 0 -> BAS
                        debutCode && !finCode -> BAS
                        finCode && !debutCode -> HAUT
                        else -> CENTRE
                    },
                ),
                debut, texte.length,
            ),
        )
        val base = when {
            premiere || b.genre.titre -> SpanStyle(fontSize = taille, fontWeight = FontWeight.Bold, color = c.texte)
            b.genre == Genre.CODE -> SpanStyle(fontSize = taille, fontFamily = FontFamily.Monospace, color = c.texte)
            b.genre == Genre.CITATION -> SpanStyle(fontSize = taille, fontStyle = FontStyle.Italic, color = c.secondaire)
            b.genre == Genre.CASE && b.coche -> SpanStyle(fontSize = taille, color = c.secondaire)
            else -> SpanStyle(fontSize = taille, color = c.texte)
        }
        // La taille couvre aussi le caractère de fin, pour que la ligne d'un paragraphe vide ait sa hauteur.
        spans.add(AnnotatedString.Range(base, debut, texte.length))
        // Le texte d'une case cochée est barré (pas l'espace de fin).
        if (b.genre == Genre.CASE && b.coche && b.texte.isNotEmpty()) {
            spans.add(AnnotatedString.Range(SpanStyle(textDecoration = TextDecoration.LineThrough), debut, debut + b.texte.length))
        }
        if (b.genre != Genre.CODE) {
            val barre = b.genre == Genre.CASE && b.coche
            for (marque in b.marques) {
                val d = debut + marque.debut.coerceIn(0, b.texte.length)
                val f = debut + marque.fin.coerceIn(0, b.texte.length)
                if (f <= d) continue
                val style = when (marque.style) {
                    Style.GRAS -> SpanStyle(fontWeight = FontWeight.Bold)
                    Style.ITALIQUE -> SpanStyle(fontStyle = if (b.genre == Genre.CITATION) FontStyle.Normal else FontStyle.Italic)
                    Style.BARRE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                    Style.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.9.em, background = c.carte)
                    Style.LIEN -> SpanStyle(
                        color = c.accent,
                        textDecoration = if (barre) TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough)) else TextDecoration.Underline,
                    )
                    else -> null
                }
                if (style != null) spans.add(AnnotatedString.Range(style, d, f))
            }
        }
    }
    val longueur = doc.texte.length
    val habille = AnnotatedString(texte.toString(), spans, paragraphes)
    return TransformedText(
        habille,
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = offset.coerceIn(0, longueur)
            override fun transformedToOriginal(offset: Int): Int = offset.coerceIn(0, longueur)
        },
    )
}

/** Habille le texte du mode Markdown : les symboles grisés, le texte autour dans son style. */
private val DEBUT_DE_BLOC = Regex("""^\s*(?:[-+*>]|\d+[.)]\s|#{1,6}\s|```)""")

fun habillerMarkdown(texte: String, c: CouleursEditeur, m: Mesures): TransformedText {
    val spans = ArrayList<AnnotatedString.Range<SpanStyle>>()
    // Comme en texte riche, la première ligne sert de titre à la note quand c'est du simple texte.
    val premiere = texte.substringBefore('\n')
    if (premiere.isNotBlank() && !DEBUT_DE_BLOC.containsMatchIn(premiere)) {
        spans.add(AnnotatedString.Range(SpanStyle(fontSize = m.premiere, fontWeight = FontWeight.Bold), 0, premiere.length))
    }
    for (d in Md.decor(texte)) {
        val style = when (d.sorte) {
            Sorte.SYMBOLE -> SpanStyle(color = c.attenue, fontWeight = FontWeight.Normal, fontStyle = FontStyle.Normal, textDecoration = TextDecoration.None)
            Sorte.H1 -> SpanStyle(fontSize = m.h1, fontWeight = FontWeight.Bold)
            Sorte.H2 -> SpanStyle(fontSize = m.h2, fontWeight = FontWeight.Bold)
            Sorte.H3 -> SpanStyle(fontSize = m.h3, fontWeight = FontWeight.Bold)
            Sorte.CITATION -> SpanStyle(fontStyle = FontStyle.Italic, color = c.secondaire)
            Sorte.CODE_BLOC -> SpanStyle(fontFamily = FontFamily.Monospace, fontSize = m.code, background = c.carte)
            Sorte.COCHEE -> SpanStyle(color = c.secondaire, textDecoration = TextDecoration.LineThrough)
            Sorte.GRAS -> SpanStyle(fontWeight = FontWeight.Bold)
            Sorte.ITALIQUE -> SpanStyle(fontStyle = FontStyle.Italic)
            Sorte.BARRE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            Sorte.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.9.em, background = c.carte)
            Sorte.LIEN -> SpanStyle(color = c.accent, textDecoration = TextDecoration.Underline)
        }
        spans.add(AnnotatedString.Range(style, d.debut, d.fin))
    }
    // Les symboles sont posés en dernier : ils restent gris et droits même dans du gras ou un titre.
    val ordonnes = spans.sortedBy { it.item.color == c.attenue && it.item.fontStyle == FontStyle.Normal }
    return TransformedText(AnnotatedString(texte, ordonnes), OffsetMapping.Identity)
}
