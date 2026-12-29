package io.github.auborddulit.indiananotes.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.notes.Dates
import io.github.auborddulit.indiananotes.notes.Proximite
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.Teintes
import io.github.auborddulit.kit.teintesFixes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as StyleDeJour
import java.time.temporal.ChronoUnit

// ----- Catégories et couleurs

/** La couleur choisie pour une catégorie. Une sous-catégorie sans couleur à elle prend celle de sa catégorie mère. */
fun accentDe(categorie: String, couleurs: Map<String, Accent>): Accent? {
    var nom = categorie
    while (nom.isNotEmpty()) {
        couleurs[nom]?.let { return it.takeIf { a -> a != Accent.SYSTEME } }
        nom = nom.substringBeforeLast('/', "")
    }
    return null
}

/** Les teintes du kit pour une catégorie, ou null si elle n'a pas de couleur. */
@Composable
fun teintesDe(categorie: String, couleurs: Map<String, Accent>): Teintes? =
    accentDe(categorie, couleurs)?.let { teintesFixes(it, Kit.couleurs.sombre) }

/** Les catégories des notes, dans l'ordre alphabétique. */
fun categoriesDe(notes: List<io.github.auborddulit.indiananotes.notes.Note>): List<String> =
    notes.asSequence().filter { it.visible }.map { it.categorie }.filter { it.isNotEmpty() }.distinct()
        .sortedWith(String.CASE_INSENSITIVE_ORDER).toList()

/** Le filtre choisi dans les pastilles de l'accueil et de la recherche. */
sealed interface Filtre {
    data object Toutes : Filtre
    data object Favoris : Filtre
    data class Categorie(val nom: String) : Filtre

    fun garde(note: io.github.auborddulit.indiananotes.notes.Note): Boolean = when (this) {
        Toutes -> true
        Favoris -> note.favori
        is Categorie -> note.categorie == nom
    }

    /** Pour retrouver le filtre après une rotation de l'écran. */
    fun cle(): String = when (this) {
        Toutes -> ""
        Favoris -> "*"
        is Categorie -> "c$nom"
    }

    companion object {
        fun depuisCle(cle: String): Filtre = when {
            cle.isEmpty() -> Toutes
            cle == "*" -> Favoris
            else -> Categorie(cle.drop(1))
        }
    }
}

/**
 * Les filtres en pastilles, qui défilent de côté : « Toutes », « Favoris », puis une pastille par catégorie.
 *
 * @param onAppuiLong un appui long sur la pastille d'une catégorie (pour ouvrir sa fiche) ; null = pas d'appui long
 */
@Composable
fun Filtres(
    filtre: Filtre, categories: List<String>, couleurs: Map<String, Accent>, onFiltre: (Filtre) -> Unit, modifier: Modifier = Modifier,
    onAppuiLong: ((categorie: String) -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PastilleFiltre(stringResource(R.string.filtre_toutes), filtre == Filtre.Toutes, null) { onFiltre(Filtre.Toutes) }
        PastilleFiltre(stringResource(R.string.filtre_favoris), filtre == Filtre.Favoris, null) { onFiltre(Filtre.Favoris) }
        categories.forEach { nom ->
            val f = Filtre.Categorie(nom)
            PastilleFiltre(
                nom, filtre == f, teintesDe(nom, couleurs)?.accent,
                onAppuiLong = onAppuiLong?.let { { it(nom) } }, libelleAppuiLong = stringResource(R.string.categorie_modifier, nom),
            ) { onFiltre(if (filtre == f) Filtre.Toutes else f) }
        }
    }
}

@Composable
private fun PastilleFiltre(
    texte: String, choisie: Boolean, point: Color?, onAppuiLong: (() -> Unit)? = null, libelleAppuiLong: String? = null, onClick: () -> Unit,
) {
    val c = Kit.couleurs
    val source = remember { MutableInteractionSource() }
    // 48 dp de zone d'appui autour d'une pastille de 40 dp.
    Box(
        Modifier.heightIn(min = 48.dp).then(
            if (onAppuiLong == null) Modifier.selectable(selected = choisie, role = Role.Tab, interactionSource = source, indication = null, onClick = onClick)
            else Modifier.semantics { selected = choisie }.combinedClickable(
                interactionSource = source, indication = null, role = Role.Tab, onLongClickLabel = libelleAppuiLong, onLongClick = onAppuiLong, onClick = onClick,
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(if (choisie) c.accent else c.carte).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (point != null && !choisie) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(point))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                texte, color = if (choisie) c.surAccent else c.texte, style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium, maxLines = 1,
            )
        }
    }
}

/** La pastille d'une catégorie : son nom sur le fond doux de sa couleur (gris si elle n'en a pas). */
@Composable
fun PastilleCategorie(nom: String, couleurs: Map<String, Accent>, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    val t = teintesDe(nom, couleurs)
    Text(
        nom.ifEmpty { stringResource(R.string.categorie_aucune) },
        style = MaterialTheme.typography.labelMedium, color = t?.texteDoux ?: c.texteSecondaire, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(RoundedCornerShape(50)).background(t?.doux ?: c.carte).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

// ----- Dates

enum class FormeDate { TUILE, LISTE, EDITEUR }

/** La date d'une note, dite simplement : « 14:32 », « hier », « samedi », « 12 déc. ». */
@Composable
fun dateDe(modifie: Long, forme: FormeDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val maintenant = System.currentTimeMillis() / 1000
    val quand = Instant.ofEpochSecond(modifie).atZone(zone)
    val heure = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(quand)
    val proximite = Dates.proximite(modifie, maintenant, zone)
    val jours = ChronoUnit.DAYS.between(quand.toLocalDate(), LocalDate.now(zone))
    val long = forme != FormeDate.TUILE
    fun date(): String {
        val champs = (if (long) "dMMMM" else "dMMM") + (if (proximite == Proximite.AUTRE) "yyyy" else "")
        return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, champs), locale).format(quand)
    }
    return when (forme) {
        FormeDate.EDITEUR -> when (proximite) {
            Proximite.AUJOURDHUI -> stringResource(R.string.date_modifiee_aujourdhui, heure)
            Proximite.HIER -> stringResource(R.string.date_modifiee_hier, heure)
            else -> stringResource(R.string.date_modifiee_le, date())
        }
        else -> when {
            proximite == Proximite.AUJOURDHUI -> if (long) stringResource(R.string.date_aujourdhui_a, heure) else heure
            proximite == Proximite.HIER -> stringResource(R.string.date_hier)
            jours in 2..6 -> quand.dayOfWeek.getDisplayName(StyleDeJour.FULL, locale)
            else -> date()
        }
    }
}

/** « à l'instant », « il y a 5 min », « il y a 2 h », puis la date. */
@Composable
fun ilYA(millis: Long): String {
    val minutes = (System.currentTimeMillis() - millis) / 60_000
    return when {
        millis <= 0 -> stringResource(R.string.synchro_jamais)
        minutes < 1 -> stringResource(R.string.synchro_a_l_instant)
        minutes < 60 -> stringResource(R.string.synchro_il_y_a_min, minutes.toInt())
        minutes < 24 * 60 -> stringResource(R.string.synchro_il_y_a_h, (minutes / 60).toInt())
        else -> stringResource(R.string.synchro_le, dateDe(millis / 1000, FormeDate.LISTE))
    }
}

// ----- Bandeau

/** Un message court en bas de l'écran, avec une action possible (« Note supprimée · Annuler »). */
class Bandeau(val message: String, val action: String? = null, val onAction: () -> Unit = {}, val onFin: () -> Unit = {})

/**
 * Le bandeau sombre du bas de l'écran. Le kit n'a pas encore ce composant (voir `docs/CHOIX.md`) :
 * ses couleurs sont celles du kit, inversées (le texte sert de fond).
 */
@Composable
fun BandeauEnBas(bandeau: Bandeau, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.texte).heightIn(min = 52.dp)
            .padding(start = 18.dp, end = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(bandeau.message, color = c.fond, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
        if (bandeau.action != null) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(bandeau.action, color = c.accentDoux, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ----- Panneau du bas

/** Un panneau qui monte du bas de l'écran (appui long sur une note, choix de catégorie…). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Panneau(onFermer: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = Kit.couleurs
    ModalBottomSheet(
        onDismissRequest = onFermer,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.fond, contentColor = c.texte,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 8.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(c.separateur))
        },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp), content = content)
    }
}

/** Le titre d'un panneau, avec ce qu'on veut à sa droite (la pastille de catégorie). */
@Composable
fun TitrePanneau(titre: String, modifier: Modifier = Modifier, aDroite: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            titre, style = MaterialTheme.typography.titleLarge, color = Kit.couleurs.texte, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        aDroite()
    }
}

/** Une ligne à toucher dans un panneau : une icône et un verbe. */
@Composable
fun LignePanneau(icone: ImageVector?, texte: String, onClick: () -> Unit, couleur: Color = Kit.couleurs.texte, aDroite: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icone != null) {
            Icon(icone, contentDescription = null, tint = couleur, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
        }
        Text(texte, color = couleur, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
        aDroite()
    }
}

// ----- Champ de saisie

/** Un champ de saisie d'une ligne, sur fond de carte. */
@Composable
fun ChampTexte(
    valeur: String,
    onChange: (String) -> Unit,
    indication: String,
    modifier: Modifier = Modifier,
    adresse: Boolean = false,
    onValider: () -> Unit = {},
) {
    val c = Kit.couleurs
    BasicTextField(
        value = valeur, onValueChange = { onChange(it.replace("\n", "")) }, singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.merge(TextStyle(color = c.texte)),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (adresse) KeyboardType.Uri else KeyboardType.Text,
            autoCorrectEnabled = !adresse, imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onValider() }),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { champ ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(c.carte)
                    .border(1.dp, c.separateur, RoundedCornerShape(16.dp)).padding(PaddingValues(horizontal = 16.dp)),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (valeur.isEmpty()) Text(indication, color = c.texteSecondaire, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                champ()
            }
        },
    )
}

/** Un espace vertical. */
@Composable
fun Espace(hauteur: Int) = Spacer(Modifier.height(hauteur.dp))
