package io.github.auborddulit.indiananotes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.donnees.Preferences
import io.github.auborddulit.indiananotes.notes.Dates
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Periode
import io.github.auborddulit.indiananotes.sync.ErreurSync
import io.github.auborddulit.indiananotes.systeme.EtatReseau
import io.github.auborddulit.indiananotes.systeme.EtatSynchro
import io.github.auborddulit.kit.BoutonFlottant
import io.github.auborddulit.kit.BoutonRond
import io.github.auborddulit.kit.EnTeteAccueil
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitIcones
import io.github.auborddulit.kit.TitreSection
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.temporal.WeekFields
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Ce que l'accueil demande à l'app de faire. */
class ActionsAccueil(
    val onFicheCategorie: (categorie: String) -> Unit = {},
    val onVue: (liste: Boolean) -> Unit = {},
    val onReglages: () -> Unit = {},
    val onRecherche: () -> Unit = {},
    val onOuvrir: (Note) -> Unit = {},
    val onEcrire: (categorie: String) -> Unit = {},
    val onSynchroniser: () -> Unit = {},
    val onReconnecter: () -> Unit = {},
    val onFavori: (ids: Set<Long>, favori: Boolean) -> Unit = { _, _ -> },
    val onCategorie: (ids: Set<Long>) -> Unit = {},
    val onPartager: (Note) -> Unit = {},
    val onSupprimer: (ids: Set<Long>) -> Unit = {},
)

private sealed interface Element {
    data class Titre(val texte: Int) : Element
    data class Carte(val note: Note, val place: Place) : Element
}

/** L'accueil : les notes en tuiles ou en liste, les filtres, la recherche, le bouton « Écrire ». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcranAccueil(
    notes: List<Note>,
    prefs: Preferences,
    synchro: EtatSynchro,
    reseau: EtatReseau,
    actions: ActionsAccueil,
    modifier: Modifier = Modifier,
) {
    val c = Kit.couleurs
    var cleFiltre by rememberSaveable { mutableStateOf("") }
    var choisies by rememberSaveable { mutableStateOf(longArrayOf()) }
    var selection by rememberSaveable { mutableStateOf(false) }
    var panneau by rememberSaveable { mutableStateOf<Long?>(null) }

    val visibles = remember(notes) { notes.filter { it.visible }.sortedByDescending { it.modifie } }
    val categories = remember(visibles) { categoriesDe(visibles) }
    val filtre = Filtre.depuisCle(cleFiltre).let { if (it is Filtre.Categorie && it.nom !in categories) Filtre.Toutes else it }
    val montrees = remember(visibles, filtre) { visibles.filter { filtre.garde(it) } }
    val elements = remember(montrees, prefs.vueListe, filtre) { ranger(montrees, prefs.vueListe, filtre) }
    val ids = choisies.toSet().intersect(montrees.map { it.id }.toSet())
    if (selection && ids.isEmpty() && choisies.isNotEmpty()) { selection = false; choisies = longArrayOf() }

    fun finSelection() { selection = false; choisies = longArrayOf() }
    BackHandler(enabled = selection) { finSelection() }

    // L'indicateur ne tourne que si c'est l'utilisateur qui a tiré la liste.
    var tire by remember { mutableStateOf(false) }
    val enCours by rememberUpdatedState(synchro.enCours)
    LaunchedEffect(tire) {
        if (tire) {
            delay(700)
            snapshotFlow { enCours }.first { !it }
            tire = false
        }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (selection) {
                EnTeteSelection(
                    nombre = ids.size,
                    tousFavoris = ids.isNotEmpty() && montrees.filter { it.id in ids }.all { it.favori },
                    onFermer = ::finSelection,
                    onFavori = { tous -> actions.onFavori(ids, !tous); finSelection() },
                    onCategorie = { actions.onCategorie(ids); finSelection() },
                    onSupprimer = { actions.onSupprimer(ids); finSelection() },
                )
            } else {
                EnTeteAccueil(
                    icone = painterResource(R.drawable.ic_trait),
                    debutNom = stringResource(R.string.nom_debut), finNom = stringResource(R.string.nom_fin),
                    onReglages = actions.onReglages,
                ) {
                    if (prefs.vueListe) {
                        BoutonRond(Icones.Tuiles, stringResource(R.string.accueil_voir_tuiles), { actions.onVue(false) })
                    } else {
                        BoutonRond(Icones.Liste, stringResource(R.string.accueil_voir_liste), { actions.onVue(true) })
                    }
                }
            }
            BarreChercher(actions.onRecherche)
            Espace(8)
            Filtres(filtre, categories, prefs.couleurs, { cleFiltre = it.cle() }, onAppuiLong = actions.onFicheCategorie)
            PullToRefreshBox(isRefreshing = tire, onRefresh = { tire = true; actions.onSynchroniser() }, modifier = Modifier.weight(1f)) {
                if (montrees.isEmpty()) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        CarteEtat(synchro, reseau, actions, Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                        AucuneNote(aucuneDuTout = visibles.isEmpty(), onEcrire = { actions.onEcrire((filtre as? Filtre.Categorie)?.nom.orEmpty()) })
                    }
                } else {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(if (prefs.vueListe) 1 else 2),
                        state = rememberLazyStaggeredGridState(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = if (prefs.vueListe) 0.dp else 10.dp,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "etat", span = StaggeredGridItemSpan.FullLine) { CarteEtat(synchro, reseau, actions) }
                        elements.forEach { e ->
                            when (e) {
                                is Element.Titre -> item(key = "t${e.texte}", span = StaggeredGridItemSpan.FullLine) {
                                    TitreSection(stringResource(e.texte), Modifier.padding(start = 8.dp, top = if (prefs.vueListe) 12.dp else 4.dp, bottom = if (prefs.vueListe) 8.dp else 0.dp))
                                }
                                is Element.Carte -> item(key = e.note.id) {
                                    val note = e.note
                                    val onClick = { if (selection) choisies = basculer(choisies, note.id) else actions.onOuvrir(note) }
                                    val onLong = { if (selection) choisies = basculer(choisies, note.id) else panneau = note.id }
                                    if (prefs.vueListe) {
                                        LigneNote(note, prefs.couleurs, e.place, selectionnee = note.id in ids, onClick = onClick, onAppuiLong = onLong)
                                    } else {
                                        TuileNote(note, prefs.couleurs, selectionnee = note.id in ids, onClick = onClick, onAppuiLong = onLong)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!selection && visibles.isNotEmpty()) {
            BoutonFlottant(
                stringResource(R.string.accueil_ecrire), { actions.onEcrire((filtre as? Filtre.Categorie)?.nom.orEmpty()) },
                Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    val notePanneau = panneau?.let { id -> visibles.firstOrNull { it.id == id } }
    if (notePanneau != null) {
        Panneau(onFermer = { panneau = null }) {
            TitrePanneau(titreDe(notePanneau)) { if (notePanneau.categorie.isNotEmpty()) PastilleCategorie(notePanneau.categorie, prefs.couleurs) }
            val un = setOf(notePanneau.id)
            LignePanneau(
                if (notePanneau.favori) Icones.EtoilePleine else Icones.Etoile,
                stringResource(if (notePanneau.favori) R.string.note_retirer_favori else R.string.note_mettre_favori),
                { panneau = null; actions.onFavori(un, !notePanneau.favori) },
            )
            LignePanneau(Icones.Etiquette, stringResource(R.string.note_changer_categorie), { panneau = null; actions.onCategorie(un) })
            LignePanneau(Icones.Partager, stringResource(R.string.note_partager), { panneau = null; actions.onPartager(notePanneau) })
            LignePanneau(Icones.Selection, stringResource(R.string.note_selectionner), { panneau = null; selection = true; choisies = longArrayOf(notePanneau.id) })
            LignePanneau(Icones.Corbeille, stringResource(R.string.note_supprimer), { panneau = null; actions.onSupprimer(un) }, couleur = c.erreur)
        }
    }
}

private fun basculer(ids: LongArray, id: Long): LongArray = if (id in ids) ids.filter { it != id }.toLongArray() else ids + id

/** Range les notes en groupes : « Favoris » d'abord, puis les autres (par date en liste). */
private fun ranger(notes: List<Note>, liste: Boolean, filtre: Filtre): List<Element> {
    val elements = ArrayList<Element>()
    fun groupe(titre: Int?, groupe: List<Note>) {
        if (groupe.isEmpty()) return
        if (titre != null) elements.add(Element.Titre(titre))
        groupe.forEachIndexed { i, n -> elements.add(Element.Carte(n, placeDe(i, groupe.size))) }
    }
    val favoris = if (filtre == Filtre.Favoris) emptyList() else notes.filter { it.favori }
    val autres = if (filtre == Filtre.Favoris) notes else notes.filter { !it.favori }
    groupe(R.string.groupe_favoris, favoris)
    if (!liste) {
        groupe(if (favoris.isEmpty()) null else R.string.groupe_autres, autres)
    } else {
        val maintenant = System.currentTimeMillis() / 1000
        val zone = ZoneId.systemDefault()
        val premierJour: DayOfWeek = WeekFields.of(java.util.Locale.getDefault()).firstDayOfWeek
        val parPeriode = autres.groupBy { Dates.periode(it.modifie, maintenant, zone, premierJour) }
        groupe(R.string.periode_aujourdhui, parPeriode[Periode.AUJOURDHUI].orEmpty())
        groupe(R.string.periode_semaine, parPeriode[Periode.CETTE_SEMAINE].orEmpty())
        groupe(R.string.periode_mois, parPeriode[Periode.CE_MOIS].orEmpty())
        groupe(R.string.periode_anciennes, parPeriode[Periode.PLUS_ANCIENNES].orEmpty())
    }
    return elements
}

/** La barre « Chercher une note » : un appui ouvre la recherche. */
@Composable
private fun BarreChercher(onClick: () -> Unit) {
    val c = Kit.couleurs
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(50)).background(c.carte)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(KitIcones.Chercher, contentDescription = null, tint = c.texteSecondaire, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.accueil_chercher), color = c.texteSecondaire, style = MaterialTheme.typography.bodyLarge)
    }
}

/** L'en-tête pendant la sélection de plusieurs notes : « 2 notes », favori, catégorie, supprimer. */
@Composable
private fun EnTeteSelection(nombre: Int, tousFavoris: Boolean, onFermer: () -> Unit, onFavori: (tousFavoris: Boolean) -> Unit, onCategorie: () -> Unit, onSupprimer: () -> Unit) {
    val c = Kit.couleurs
    Row(Modifier.fillMaxWidth().heightIn(min = 78.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onFermer) { Icon(Icones.Fermer, contentDescription = stringResource(R.string.selection_fermer), tint = c.texte) }
        Text(
            pluralStringResource(R.plurals.nombre_notes, nombre, nombre), style = MaterialTheme.typography.titleLarge, color = c.texte,
            modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
        )
        IconButton(onClick = { onFavori(tousFavoris) }, enabled = nombre > 0) {
            Icon(
                if (tousFavoris) Icones.EtoilePleine else Icones.Etoile, tint = c.texte,
                contentDescription = stringResource(if (tousFavoris) R.string.note_retirer_favori else R.string.note_mettre_favori),
            )
        }
        IconButton(onClick = onCategorie, enabled = nombre > 0) { Icon(Icones.Etiquette, contentDescription = stringResource(R.string.note_changer_categorie), tint = c.texte) }
        IconButton(onClick = onSupprimer, enabled = nombre > 0) { Icon(Icones.Corbeille, contentDescription = stringResource(R.string.note_supprimer), tint = c.erreur) }
    }
}

/** La carte du haut de l'accueil quand la synchronisation ne passe pas : hors ligne, ou une erreur dite simplement. */
@Composable
private fun CarteEtat(synchro: EtatSynchro, reseau: EtatReseau, actions: ActionsAccueil, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    val titre = when {
        !reseau.connecte -> R.string.etat_pas_de_reseau
        synchro.attenteWifi -> R.string.etat_attente_wifi
        else -> when (synchro.erreur) {
            null -> return
            ErreurSync.HORS_LIGNE -> R.string.etat_injoignable
            ErreurSync.REFUSE -> R.string.etat_refuse
            ErreurSync.NOTES_ABSENTES -> R.string.etat_sans_notes
            ErreurSync.MAINTENANCE -> R.string.etat_maintenance
            ErreurSync.STOCKAGE_PLEIN -> R.string.etat_plein
            ErreurSync.SERVEUR -> R.string.etat_serveur
        }
    }
    val refuse = reseau.connecte && !synchro.attenteWifi && synchro.erreur == ErreurSync.REFUSE
    Row(
        modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(c.carte).padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(titre), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.texte)
            Text(
                stringResource(R.string.etat_modifiables) + " · " + stringResource(R.string.etat_synchronise, ilYA(synchro.derniereReussie)),
                style = MaterialTheme.typography.bodySmall, color = c.texteSecondaire,
            )
        }
        TextButton(onClick = if (refuse) actions.onReconnecter else actions.onSynchroniser, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(
                stringResource(if (refuse) R.string.etat_se_reconnecter else R.string.etat_reessayer),
                color = c.accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** L'écran « Aucune note ». */
@Composable
private fun AucuneNote(aucuneDuTout: Boolean, onEcrire: () -> Unit) {
    val c = Kit.couleurs
    Column(Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 120.dp, bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_trait), contentDescription = null, tint = c.texteSecondaire, modifier = Modifier.size(72.dp))
        Espace(12)
        Text(
            stringResource(R.string.vide_titre), style = MaterialTheme.typography.titleLarge, color = c.texte, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Espace(8)
        Text(
            stringResource(if (aucuneDuTout) R.string.vide_phrase else R.string.vide_phrase_filtre),
            style = MaterialTheme.typography.bodyLarge, color = c.texteSecondaire, textAlign = TextAlign.Center,
        )
        if (aucuneDuTout) {
            Espace(20)
            io.github.auborddulit.kit.BoutonPrincipal(stringResource(R.string.vide_ecrire), onEcrire, Modifier.width(200.dp))
        }
    }
}
