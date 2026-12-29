package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.donnees.Preferences
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Recherche
import io.github.auborddulit.indiananotes.notes.Tri
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitIcones
import io.github.auborddulit.kit.base.R as KitR

/** La recherche dans les notes du téléphone, sans réseau. */
@Composable
fun EcranRecherche(
    notes: List<Note>,
    prefs: Preferences,
    onRetour: () -> Unit,
    onOuvrir: (Note) -> Unit,
    onCreer: (titre: String, categorie: String) -> Unit,
    onTri: (Tri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Kit.couleurs
    var requete by rememberSaveable { mutableStateOf("") }
    var cleFiltre by rememberSaveable { mutableStateOf("") }
    val recherche = remember { Recherche() }
    val visibles = remember(notes) { notes.filter { it.visible } }
    val categories = remember(visibles) { categoriesDe(visibles) }
    val filtre = Filtre.depuisCle(cleFiltre)
    val resultats = remember(visibles, requete, prefs.tri, filtre) { recherche.chercher(visibles.filter { filtre.garde(it) }, requete, prefs.tri) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp).fillMaxWidth().heightIn(min = 52.dp)
                .clip(RoundedCornerShape(50)).border(2.dp, c.accent, RoundedCornerShape(50)).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onRetour) { Icon(KitIcones.Retour, contentDescription = stringResource(KitR.string.kit_retour), tint = c.texte) }
            Box(Modifier.weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
                if (requete.isEmpty()) Text(stringResource(R.string.accueil_chercher), color = c.texteSecondaire, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                BasicTextField(
                    value = requete, onValueChange = { requete = it.replace("\n", " ") }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.merge(TextStyle(color = c.texte)),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (requete.isNotEmpty()) {
                IconButton(onClick = { requete = "" }) { Icon(Icones.Fermer, contentDescription = stringResource(R.string.recherche_effacer), tint = c.texteSecondaire) }
            }
        }
        Filtres(filtre, categories, prefs.couleurs, { cleFiltre = it.cle() })
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                pluralStringResource(R.plurals.nombre_notes, resultats.size, resultats.size), style = MaterialTheme.typography.labelLarge,
                color = c.texteSecondaire, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            ChoixDuTri(prefs.tri, onTri)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp)) {
            itemsIndexed(resultats, key = { _, r -> r.note.id }) { i, r ->
                LigneNote(
                    r.note, prefs.couleurs, placeDe(i, resultats.size), extrait = r.extrait, dansTitre = r.dansTitre, dansExtrait = r.dansExtrait,
                    sansCategorie = true, onClick = { onOuvrir(r.note) },
                )
            }
            if (requete.isNotBlank()) {
                item(key = "creer") {
                    val titre = requete.trim()
                    Row(
                        Modifier.padding(top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, c.separateur, RoundedCornerShape(16.dp))
                            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.recherche_rien), color = c.texteSecondaire, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            stringResource(R.string.recherche_creer, titre), color = c.texteAccentDoux, style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 12.dp).weight(1.6f, fill = false).clip(RoundedCornerShape(50)).background(c.accentDoux)
                                .clickable(role = Role.Button) { onCreer(titre, (filtre as? Filtre.Categorie)?.nom.orEmpty()) }
                                .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun nomDuTri(tri: Tri): String = stringResource(
    when (tri) {
        Tri.RECENTES -> R.string.tri_recentes
        Tri.ANCIENNES -> R.string.tri_anciennes
        Tri.ALPHABETIQUE -> R.string.tri_alphabetique
    },
)

@Composable
private fun ChoixDuTri(tri: Tri, onTri: (Tri) -> Unit) {
    val c = Kit.couleurs
    var ouvert by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.DropdownList, onClickLabel = stringResource(R.string.tri_changer)) { ouvert = true }
                .heightIn(min = 48.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(nomDuTri(tri), color = c.accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Icon(Icones.ChevronBas, contentDescription = null, tint = c.accent, modifier = Modifier.padding(start = 6.dp).size(18.dp))
        }
        DropdownMenu(expanded = ouvert, onDismissRequest = { ouvert = false }, containerColor = c.fond) {
            Tri.entries.forEach { t ->
                DropdownMenuItem(
                    text = { Text(nomDuTri(t), color = c.texte, fontWeight = if (t == tri) FontWeight.Bold else FontWeight.Normal) },
                    onClick = { ouvert = false; onTri(t) },
                )
            }
        }
    }
}
