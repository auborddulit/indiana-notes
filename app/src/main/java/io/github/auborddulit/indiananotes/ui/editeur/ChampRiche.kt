package io.github.auborddulit.indiananotes.ui.editeur

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.editeur.Editeur
import io.github.auborddulit.indiananotes.editeur.Mode
import io.github.auborddulit.indiananotes.editeur.Plage
import io.github.auborddulit.indiananotes.markdown.Document
import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.kit.KitIcones
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ce que l'écran garde d'un éditeur ouvert : l'éditeur, ce que montre le champ, et sa mise en page. */
@Stable
class EtatChamp(val editeur: Editeur) {
    /** Avance à chaque changement de la note ou du mode : c'est ce qui fait redessiner. */
    var version by mutableIntStateOf(0)
        private set

    var valeur by mutableStateOf(TextFieldValue(editeur.texte, TextRange(editeur.selection.debut, editeur.selection.fin)))
        private set

    /** La mise en page du texte affiché, pour dessiner les puces, les cases et la bulle au bon endroit. */
    var miseEnPage by mutableStateOf<TextLayoutResult?>(null)

    internal var toucher: Offset? = null
    internal var heureToucher = 0L

    val focus = FocusRequester()

    /** À appeler après une action faite directement sur [editeur] (barre d'outils, bulle, annuler…). */
    fun rafraichir() {
        version++
        valeur = TextFieldValue(editeur.texte, TextRange(editeur.selection.debut, editeur.selection.fin))
    }

    /** Le champ annonce une frappe ou un déplacement du curseur. Rend vrai si la note a changé. */
    internal fun recevoir(nouvelle: TextFieldValue): Boolean {
        var sel = Plage.de(nouvelle.selection.start, nouvelle.selection.end)
        val corrigee = corrigerFinDeLigne(nouvelle.text, sel)
        if (corrigee != null) sel = corrigee
        val change = editeur.saisir(nouvelle.text, sel)
        val pareil = corrigee == null && editeur.texte == nouvelle.text && editeur.selection == sel
        valeur = if (pareil) nouvelle else TextFieldValue(editeur.texte, TextRange(editeur.selection.debut, editeur.selection.fin))
        if (change) version++
        return change
    }

    /**
     * En texte riche, le retour à la ligne est montré comme une espace en fin de paragraphe (voir
     * `habillerRiche`). Un appui tout à droite d'une ligne tombe après cette espace, donc au début
     * du paragraphe suivant : on remet le curseur à la fin de la ligne touchée.
     */
    private fun corrigerFinDeLigne(texte: String, sel: Plage): Plage? {
        val point = toucher ?: return null
        toucher = null
        if (editeur.mode != Mode.RICHE || texte != editeur.texte || !sel.vide || sel == editeur.selection) return null
        val page = miseEnPage ?: return null
        val p = sel.debut
        if (System.currentTimeMillis() - heureToucher > 1000 || p <= 0 || p > page.layoutInput.text.length || texte[p - 1] != '\n') return null
        val ligne = page.getLineForVerticalPosition(point.y)
        return if (page.getLineStart(ligne) < p && page.getLineForOffset(p) != ligne) Plage.curseur(p - 1) else null
    }
}

/**
 * Le champ où s'écrit la note, en texte riche ou en mode Markdown. Il n'y a qu'un seul champ de
 * texte pour toute la note (on peut sélectionner sur plusieurs paragraphes) ; les puces, les cases
 * à cocher, la barre des citations et le fond des blocs de code sont dessinés autour du texte.
 *
 * @param marge la marge à gauche et à droite du texte
 * @param sousLeTitre ce qui se place sous la première ligne quand elle sert de titre (catégorie et date)
 * @param onChange appelé quand la note change
 * @param hauteurMin la hauteur que le champ occupe au moins : un appui sous le texte y place le curseur à la fin
 */
@Composable
fun ChampRiche(
    etat: EtatChamp,
    couleurs: CouleursEditeur,
    facteur: Float,
    marge: Dp,
    lectureSeule: Boolean,
    descriptionCase: (coche: Boolean, texte: String) -> String,
    onChange: () -> Unit,
    modifier: Modifier = Modifier,
    hauteurMin: Dp = 0.dp,
    sousLeTitre: @Composable () -> Unit = {},
) {
    val densite = LocalDensity.current
    val mesures = remember(facteur, densite) {
        with(densite) { Mesures(facteur, 30.dp.toSp(), 8.dp.toSp(), 17.dp.toSp(), 14.dp.toSp(), 16.dp.toSp()) }
    }
    val editeur = etat.editeur
    val version = etat.version
    val riche = editeur.mode == Mode.RICHE
    val doc: Document? = if (riche) editeur.riche.doc else null
    val transformation = remember(version, riche, couleurs, mesures) {
        VisualTransformation { texte ->
            when {
                doc == null -> habillerMarkdown(texte.text, couleurs, mesures)
                // Le champ peut demander l'habillage d'un texte que l'éditeur n'a pas encore reçu : on le montre nu.
                doc.texte != texte.text -> VisualTransformation.None.filter(texte)
                else -> habillerRiche(doc, couleurs, mesures)
            }
        }
    }
    val mesureur = rememberTextMeasurer()
    val portee = rememberCoroutineScope()
    val styleNumero = TextStyle(color = couleurs.secondaire, fontSize = mesures.texte)
    val page = etat.miseEnPage?.takeIf { doc != null && it.layoutInput.text.length >= doc.texte.length }

    CompositionLocalProvider(
        LocalTextSelectionColors provides TextSelectionColors(couleurs.accent, couleurs.selection),
    ) {
        Box(modifier.fillMaxWidth()) {
            BasicTextField(
                value = etat.valeur,
                onValueChange = { if (etat.recevoir(it)) onChange() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = hauteurMin)
                    .padding(horizontal = marge)
                    .focusRequester(etat.focus)
                    .onPreviewKeyEvent {
                        // Retour arrière d'un clavier physique tout au début de la note : le premier paragraphe redevient du texte.
                        if (it.key == Key.Backspace && it.type == KeyEventType.KeyDown && editeur.selection == Plage(0, 0) && editeur.retourAuDebut()) {
                            etat.rafraichir(); onChange(); true
                        } else false
                    }
                    .pointerInput(etat) {
                        awaitEachGesture {
                            val appui = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            etat.toucher = appui.position
                            etat.heureToucher = System.currentTimeMillis()
                            val leve = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
                            // Un appui sous un bloc de code qui termine la note : on ajoute une ligne de texte pour pouvoir continuer.
                            // (Après un court instant : le champ a d'abord placé son curseur à la fin.)
                            val page = etat.miseEnPage ?: return@awaitEachGesture
                            if (!lectureSeule && leve.position.y > page.getLineBottom(page.lineCount - 1)) {
                                portee.launch {
                                    delay(80)
                                    if (editeur.selection == Plage.curseur(editeur.texte.length) && editeur.ecrireSousLeCode()) { etat.rafraichir(); onChange() }
                                }
                            }
                        }
                    }
                    .drawBehind { if (doc != null && page != null) dessinerAutour(doc, page, couleurs, mesureur, styleNumero) },
                readOnly = lectureSeule,
                textStyle = TextStyle(color = couleurs.texte, fontSize = mesures.texte, lineHeight = mesures.ligne),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                visualTransformation = transformation,
                onTextLayout = { etat.miseEnPage = it },
                cursorBrush = SolidColor(couleurs.accent),
            )
            if (doc != null && page != null) {
                // Les cases à cocher : de vrais boutons posés sur le texte, pour l'appui et pour TalkBack.
                val pas = with(densite) { 8.dp.toPx() }
                val gauche = with(densite) { marge.toPx() }
                val cote = with(densite) { 48.dp.toPx() }
                val boite = with(densite) { 24.dp.toPx() }
                for ((i, b) in doc.blocs.withIndex()) {
                    if (b.genre != Genre.CASE) continue
                    val ligne = page.getLineForOffset(doc.debuts[i])
                    val haut = page.getLineTop(ligne)
                    val bas = page.getLineBottom(ligne)
                    // Zone d'appui : 48 dp de large, et la hauteur de la ligne (deux cases qui se suivent ne se chevauchent pas).
                    val hauteur = minOf(cote, bas - haut)
                    val x = gauche + pas * niveau(b) + boite / 2 - cote / 2
                    val y = (haut + bas) / 2 - hauteur / 2
                    Box(
                        Modifier
                            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                            .size(48.dp, with(densite) { hauteur.toDp() })
                            .toggleable(value = b.coche, enabled = !lectureSeule, role = Role.Checkbox) {
                                if (editeur.cocher(i)) { etat.rafraichir(); onChange() }
                            }
                            .semantics { contentDescription = descriptionCase(b.coche, b.texte) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (b.coche) {
                            Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(couleurs.accent), contentAlignment = Alignment.Center) {
                                Icon(KitIcones.Fait, contentDescription = null, tint = couleurs.surAccent, modifier = Modifier.size(15.dp))
                            }
                        } else {
                            Box(Modifier.size(20.dp).border(2.dp, couleurs.secondaire, RoundedCornerShape(6.dp)))
                        }
                    }
                }
                if (premiereEnTitre(doc)) {
                    // La ligne laissée vide sous le titre : la place de la catégorie et de la date.
                    val ligne = page.getLineForOffset(doc.blocs[0].texte.length) + 1
                    if (ligne < page.lineCount) {
                        val haut = page.getLineTop(ligne)
                        val hauteur = with(densite) { (page.getLineBottom(ligne) - haut).toDp() }
                        Box(
                            Modifier.offset { IntOffset(0, haut.roundToInt()) }.fillMaxWidth().padding(horizontal = marge).height(hauteur),
                            contentAlignment = Alignment.CenterStart,
                        ) { sousLeTitre() }
                    }
                }
            }
        }
    }
}

/**
 * Le rectangle de la sélection dans le champ (haut de sa première ligne, bas de sa dernière), ou
 * null s'il n'y a pas de mise en page. Sert à placer la bulle de mise en forme.
 */
fun EtatChamp.rectangleDeSelection(): androidx.compose.ui.geometry.Rect? {
    val page = miseEnPage ?: return null
    val n = page.layoutInput.text.length
    if (n == 0) return null
    val debut = valeur.selection.min.coerceIn(0, n - 1)
    val fin = (valeur.selection.max - 1).coerceIn(debut, n - 1)
    val a = page.getBoundingBox(debut)
    val b = page.getBoundingBox(fin)
    val uneLigne = page.getLineForOffset(debut) == page.getLineForOffset(fin)
    return androidx.compose.ui.geometry.Rect(
        left = if (uneLigne) minOf(a.left, b.left) else 0f, top = a.top,
        right = if (uneLigne) maxOf(a.right, b.right) else page.size.width.toFloat(), bottom = b.bottom,
    )
}

/** Dessine ce qui entoure le texte : puces, numéros, barre des citations, fond des blocs de code. */
private fun DrawScope.dessinerAutour(doc: Document, page: TextLayoutResult, c: CouleursEditeur, mesureur: TextMeasurer, styleNumero: TextStyle) {
    val pas = 8.dp.toPx()
    val longueur = page.layoutInput.text.length
    var i = 0
    while (i < doc.blocs.size) {
        val b = doc.blocs[i]
        val debut = doc.debuts[i].coerceAtMost(longueur)
        val premiere = page.getLineForOffset(debut)
        val haut = page.getLineTop(premiere)
        when (b.genre) {
            Genre.PUCE -> {
                val milieu = (haut + page.getLineBottom(premiere)) / 2
                drawCircle(c.secondaire, radius = 2.6.dp.toPx(), center = Offset(pas * niveau(b) + 14.dp.toPx(), milieu))
            }
            Genre.NUM -> {
                val numero = mesureur.measure("${b.numero}.", styleNumero)
                val milieu = (haut + page.getLineBottom(premiere)) / 2
                drawText(numero, topLeft = Offset(pas * niveau(b) + (24.dp.toPx() - numero.size.width).coerceAtLeast(0f), milieu - numero.size.height / 2f))
            }
            Genre.CITATION -> {
                val bas = page.getLineBottom(page.getLineForOffset(doc.finDe(i).coerceAtMost(longueur)))
                drawRoundRect(c.secondaire, topLeft = Offset(0f, haut + 2.dp.toPx()), size = Size(3.dp.toPx(), bas - haut - 4.dp.toPx()), cornerRadius = CornerRadius(1.5.dp.toPx()))
            }
            Genre.CODE -> {
                // Les lignes de code qui se suivent et partagent la même clôture font un seul fond.
                var dernier = i
                while (dernier + 1 < doc.blocs.size && doc.blocs[dernier + 1].genre == Genre.CODE && doc.blocs[dernier + 1].cloture === b.cloture) dernier++
                val bas = page.getLineBottom(page.getLineForOffset(doc.finDe(dernier).coerceAtMost(longueur)))
                // La première et la dernière ligne ont 16 dp de plus (voir `habillerRiche`) : 8 de marge, 8 de bord.
                val marge = 8.dp.toPx()
                drawRoundRect(c.carte, topLeft = Offset(0f, haut + marge), size = Size(size.width, bas - haut - 2 * marge), cornerRadius = CornerRadius(12.dp.toPx()))
                i = dernier
            }
            else -> Unit
        }
        i++
    }
}
