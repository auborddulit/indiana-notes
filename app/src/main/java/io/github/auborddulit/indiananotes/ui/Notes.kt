package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.markdown.Texte
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Passage
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitIcones
import io.github.auborddulit.kit.Separateur

/** Le titre montré pour une note : sa première ligne, ou « Nouvelle note » si elle est vide. */
@Composable
fun titreDe(note: Note): String = note.titre.ifBlank { stringResource(R.string.titre_nouvelle_note) }

/**
 * La tuile d'une note sur l'accueil, teintée par la couleur de sa catégorie.
 *
 * Le kit n'a pas encore de carte teintée (ticket auborddulit/kit-graphisme-app#10) : c'est le seul
 * composant de l'app qui s'en charge, avec les teintes du kit (`teintesFixes`). Quand le kit aura
 * sa carte teintée, ce composant la reprendra.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TuileNote(
    note: Note,
    couleurs: Map<String, Accent>,
    modifier: Modifier = Modifier,
    selectionnee: Boolean = false,
    onClick: () -> Unit = {},
    onAppuiLong: (() -> Unit)? = null,
) {
    val c = Kit.couleurs
    val t = teintesDe(note.categorie, couleurs)
    val apercu = remember(note.contenu, note.titre) { Texte.apercu(note.contenu, note.titre) }
    val forme = RoundedCornerShape(16.dp)
    Box(
        modifier.fillMaxWidth().clip(forme).background(t?.doux ?: c.carte)
            .then(if (selectionnee) Modifier.border(2.dp, c.accent, forme) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onAppuiLong, onLongClickLabel = stringResource(R.string.note_plus_d_actions))
            .semantics { selected = selectionnee }
            .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                titreDe(note), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.texte,
                maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = if (selectionnee) 28.dp else 0.dp),
            )
            if (apercu.liste) {
                apercu.cases.forEach { case ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PetiteCase(case.coche)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            case.texte, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (case.coche) c.texteSecondaire else c.texte,
                            textDecoration = if (case.coche) TextDecoration.LineThrough else null,
                        )
                    }
                }
                val reste = apercu.nombreCases - apercu.cases.size
                if (reste > 0) {
                    Text(pluralStringResource(R.plurals.cases_autres, reste, reste), style = MaterialTheme.typography.bodySmall, color = c.texteSecondaire)
                }
            } else if (apercu.extrait.isNotEmpty()) {
                Text(apercu.extrait, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            PiedDeNote(note, t?.texteDoux ?: c.texteSecondaire, FormeDate.TUILE)
        }
        if (selectionnee) Coche(Modifier.align(Alignment.TopEnd))
    }
}

/** La coche ronde d'une note choisie. */
@Composable
private fun Coche(modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    Box(modifier.size(22.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
        Icon(KitIcones.Fait, contentDescription = null, tint = c.surAccent, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun PetiteCase(coche: Boolean) {
    val c = Kit.couleurs
    val forme = RoundedCornerShape(4.dp)
    if (coche) {
        Box(Modifier.size(15.dp).clip(forme).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(KitIcones.Fait, contentDescription = null, tint = c.surAccent, modifier = Modifier.size(12.dp))
        }
    } else {
        Box(Modifier.size(15.dp).border(1.5.dp, c.texteSecondaire, forme))
    }
}

/** La dernière ligne d'une tuile : « Perso · 14:32 ». Le nom de la catégorie est toujours écrit. */
@Composable
private fun PiedDeNote(note: Note, couleurCategorie: Color, forme: FormeDate) {
    val c = Kit.couleurs
    val date = dateDe(note.modifie, forme)
    Text(
        buildAnnotatedString {
            if (note.categorie.isNotEmpty()) {
                pushStyle(SpanStyle(color = couleurCategorie, fontWeight = FontWeight.Medium))
                append(note.categorie)
                pop()
                append(" · ")
            }
            append(date)
        },
        style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

/** La place d'une ligne dans sa carte : c'est ce qui arrondit le haut de la première et le bas de la dernière. */
enum class Place { SEULE, PREMIERE, MILIEU, DERNIERE }

fun placeDe(index: Int, nombre: Int): Place = when {
    nombre == 1 -> Place.SEULE
    index == 0 -> Place.PREMIERE
    index == nombre - 1 -> Place.DERNIERE
    else -> Place.MILIEU
}

private fun formeDe(place: Place): Shape {
    val r = 16.dp
    return when (place) {
        Place.SEULE -> RoundedCornerShape(r)
        Place.PREMIERE -> RoundedCornerShape(topStart = r, topEnd = r)
        Place.DERNIERE -> RoundedCornerShape(bottomStart = r, bottomEnd = r)
        Place.MILIEU -> RoundedCornerShape(0.dp)
    }
}

/**
 * Une note en ligne (vue en liste et recherche), dans une carte grise : la catégorie est écrite
 * dans sa couleur, sans fond teinté.
 *
 * @param extrait l'extrait à montrer à la place de celui de la note (recherche), avec ses passages à surligner
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LigneNote(
    note: Note,
    couleurs: Map<String, Accent>,
    place: Place,
    modifier: Modifier = Modifier,
    selectionnee: Boolean = false,
    extrait: String? = null,
    dansTitre: List<Passage> = emptyList(),
    dansExtrait: List<Passage> = emptyList(),
    sansCategorie: Boolean = false,
    onClick: () -> Unit = {},
    onAppuiLong: (() -> Unit)? = null,
) {
    val c = Kit.couleurs
    val t = teintesDe(note.categorie, couleurs)
    val forme = formeDe(place)
    // Le surlignage reprend une teinte douce du kit (Genêt, un jaune), faute d'une couleur de surlignage dans le kit.
    val surligne = SpanStyle(background = io.github.auborddulit.kit.teintesFixes(Accent.GENET, c.sombre).doux)
    val resume = extrait ?: remember(note.contenu, note.titre) { Texte.apercu(note.contenu, note.titre) }.let { a ->
        if (a.liste) stringResource(R.string.cases_cochees, a.cochees, a.nombreCases) + " · " + a.cases.joinToString(", ") { it.texte } else a.extrait
    }
    Column(
        modifier.fillMaxWidth().clip(forme).background(c.carte)
            .then(if (selectionnee) Modifier.border(2.dp, c.accent, forme) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onAppuiLong, onLongClickLabel = stringResource(R.string.note_plus_d_actions))
            .semantics { selected = selectionnee },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    surligner(titreDe(note), dansTitre, surligne), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = c.texte, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (resume.isNotEmpty()) {
                    Text(
                        surligner(resume, dansExtrait, surligne), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire,
                        maxLines = if (extrait != null) 2 else 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (sansCategorie && note.categorie.isEmpty()) {
                    Text(
                        stringResource(R.string.categorie_sans) + " · " + dateDe(note.modifie, FormeDate.LISTE),
                        style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    PiedDeNote(note, t?.texteDoux ?: c.texteSecondaire, FormeDate.LISTE)
                }
            }
            if (selectionnee) Coche(Modifier.padding(start = 12.dp))
        }
        if (place == Place.PREMIERE || place == Place.MILIEU) Separateur()
    }
}

private fun surligner(texte: String, passages: List<Passage>, style: SpanStyle): AnnotatedString = buildAnnotatedString {
    append(texte)
    passages.forEach { p -> if (p.debut < p.fin && p.fin <= texte.length) addStyle(style, p.debut, p.fin) }
}
