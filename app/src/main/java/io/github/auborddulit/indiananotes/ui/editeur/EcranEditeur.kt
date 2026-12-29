package io.github.auborddulit.indiananotes.ui.editeur

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.donnees.Preferences
import io.github.auborddulit.indiananotes.donnees.TailleTexte
import io.github.auborddulit.indiananotes.editeur.Mode
import io.github.auborddulit.indiananotes.editeur.Plage
import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.indiananotes.markdown.Style
import io.github.auborddulit.indiananotes.markdown.Texte
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.ui.ChampTexte
import io.github.auborddulit.indiananotes.ui.Espace
import io.github.auborddulit.indiananotes.ui.FormeDate
import io.github.auborddulit.indiananotes.ui.Icones
import io.github.auborddulit.indiananotes.ui.Panneau
import io.github.auborddulit.indiananotes.ui.PastilleCategorie
import io.github.auborddulit.indiananotes.ui.TitrePanneau
import io.github.auborddulit.indiananotes.ui.dateDe
import io.github.auborddulit.kit.BoutonPrincipal
import io.github.auborddulit.kit.BoutonSecondaire
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitIcones
import io.github.auborddulit.kit.base.R as KitR
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Une note ouverte dans l'éditeur. Elle survit à une rotation de l'écran (avec son historique
 * d'annulation), mais pas à la fermeture de l'app : la note, elle, est enregistrée au fil de l'eau.
 *
 * @property id le numéro de la note dans le téléphone, ou null tant qu'une nouvelle note n'a pas été enregistrée
 * @property enregistre le texte tel qu'il est rangé dans le téléphone
 */
class NoteOuverte(var id: Long?, val categorieInitiale: String, val champ: EtatChamp, var enregistre: String) {
    /** Vrai une fois la note supprimée depuis l'éditeur : plus rien n'est enregistré. */
    var fermee = false
}

/** Ce que l'éditeur demande à l'app de faire. */
class ActionsEditeur(
    val onEnregistrer: (contenu: String) -> Unit = {},
    val onFavori: (Boolean) -> Unit = {},
    val onCategorie: () -> Unit = {},
    val onPartager: (texte: String) -> Unit = {},
    val onSupprimer: () -> Unit = {},
    val onOuvrirLien: (adresse: String) -> Unit = {},
    val onVersionArrivee: (Note) -> Unit = {},
    val onRetour: () -> Unit = {},
)

/** La barre d'outils du système (couper, copier, coller) : l'éditeur la dessine lui-même, dans sa bulle. */
private class Presse : TextToolbar {
    var copier by mutableStateOf<(() -> Unit)?>(null)
    var coller by mutableStateOf<(() -> Unit)?>(null)
    var couper by mutableStateOf<(() -> Unit)?>(null)
    var tout by mutableStateOf<(() -> Unit)?>(null)
    var montree by mutableStateOf(false)

    override val status: TextToolbarStatus get() = if (montree) TextToolbarStatus.Shown else TextToolbarStatus.Hidden

    override fun showMenu(rect: Rect, onCopyRequested: (() -> Unit)?, onPasteRequested: (() -> Unit)?, onCutRequested: (() -> Unit)?, onSelectAllRequested: (() -> Unit)?) {
        copier = onCopyRequested; coller = onPasteRequested; couper = onCutRequested; tout = onSelectAllRequested
        montree = true
    }

    override fun hide() { montree = false }
}

fun facteurDe(taille: TailleTexte): Float = when (taille) {
    TailleTexte.PETIT -> 0.88f
    TailleTexte.NORMAL -> 1f
    TailleTexte.GRAND -> 1.2f
}

/**
 * L'éditeur d'une note : texte riche sans symboles, ou mode Markdown.
 *
 * @param note la note telle qu'elle est rangée dans le téléphone (null pour une nouvelle note pas encore enregistrée)
 * @param horsLigne vrai quand le téléphone n'a pas de réseau
 */
@Composable
fun EcranEditeur(
    ouverte: NoteOuverte,
    note: Note?,
    prefs: Preferences,
    horsLigne: Boolean,
    actions: ActionsEditeur,
    modifier: Modifier = Modifier,
) {
    val c = Kit.couleurs
    val champ = ouverte.champ
    val editeur = champ.editeur
    val lectureSeule = note?.lectureSeule == true
    val valeur = champ.valeur // lu ici pour que la barre et la bulle suivent le curseur
    val version = champ.version
    val markdown = editeur.mode == Mode.MARKDOWN
    val couleurs = CouleursEditeur(c.texte, c.texteSecondaire, c.texteAttenue, c.accent, c.surAccent, c.carte, c.accentDoux)
    val clavier = LocalSoftwareKeyboardController.current
    val presse = remember { Presse() }
    var menu by remember { mutableStateOf(false) }
    var menuAa by remember { mutableStateOf(false) }
    var panneauLien by rememberSaveable { mutableStateOf(false) }
    var sale by remember { mutableStateOf(false) }
    val enregistrer by rememberUpdatedState(actions.onEnregistrer)

    fun enregistrerMaintenant() {
        if (ouverte.fermee || lectureSeule) return
        val texte = editeur.markdown()
        if (texte != ouverte.enregistre) enregistrer(texte)
        sale = false
    }
    fun agir(change: Boolean) { if (change) champ.rafraichir() }

    // Enregistrement automatique, une demi-seconde après la dernière frappe.
    LaunchedEffect(version) {
        if (!ouverte.fermee && !lectureSeule && editeur.markdown() != ouverte.enregistre) {
            sale = true
            delay(500)
            enregistrerMaintenant()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { enregistrerMaintenant() }
    DisposableEffect(ouverte) { onDispose { enregistrerMaintenant() } }

    // La note a changé ailleurs (une synchronisation) pendant qu'elle est ouverte ici.
    LaunchedEffect(note?.rev) {
        if (note != null && !ouverte.fermee && note.contenu != ouverte.enregistre) {
            val ici = editeur.markdown()
            if (ici == ouverte.enregistre) {
                editeur.remplacerTout(note.contenu)
                champ.rafraichir()
            } else if (ici != note.contenu) {
                // Écrite ici et ailleurs en même temps : la version arrivée est mise de côté, rien n'est perdu.
                actions.onVersionArrivee(note)
            }
            ouverte.enregistre = note.contenu
        }
    }

    CompositionLocalProvider(LocalTextToolbar provides presse) {
        Box(modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                // ----- En-tête : retour, état de l'enregistrement, favori, menu
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { enregistrerMaintenant(); actions.onRetour() }) {
                        Icon(KitIcones.Retour, contentDescription = stringResource(KitR.string.kit_retour), tint = c.texte)
                    }
                    if (markdown) {
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.clip(RoundedCornerShape(50)).background(c.accentDoux).padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.editeur_mode_markdown), color = c.texteAccentDoux, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.editeur_terminer), color = c.texte, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp).clip(RoundedCornerShape(50)).background(c.fond)
                                    .clickable(role = Role.Button) { editeur.changerMode(Mode.RICHE); champ.rafraichir() }
                                    .heightIn(min = 40.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    } else {
                        val etat = when {
                            lectureSeule -> R.string.editeur_lecture_seule
                            sale -> R.string.editeur_enregistrement
                            horsLigne -> R.string.editeur_hors_ligne
                            else -> R.string.editeur_enregistre
                        }
                        Row(Modifier.weight(1f).padding(start = 4.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
                            val icone = when (etat) {
                                R.string.editeur_enregistre -> KitIcones.Fait
                                R.string.editeur_hors_ligne -> Icones.HorsLigne
                                R.string.editeur_lecture_seule -> Icones.Verrou
                                else -> null
                            }
                            if (icone != null) Icon(icone, contentDescription = null, tint = c.texteSecondaire, modifier = Modifier.padding(end = 6.dp).size(16.dp))
                            Text(stringResource(etat), color = c.texteSecondaire, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        val favori = note?.favori == true
                        IconButton(onClick = { enregistrerMaintenant(); actions.onFavori(!favori) }) {
                            Icon(
                                if (favori) Icones.EtoilePleine else Icones.Etoile, tint = if (favori) c.accent else c.texte,
                                contentDescription = stringResource(if (favori) R.string.note_retirer_favori else R.string.note_mettre_favori),
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(KitIcones.PlusDOptions, contentDescription = stringResource(KitR.string.kit_plus_d_options), tint = c.texte) }
                        // Le menu ne prend pas la main sur le clavier : il reste ouvert dessous.
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = c.fond, properties = PopupProperties(focusable = false)) {
                            @Composable
                            fun ligne(texte: Int, couleur: Color = c.texte, action: () -> Unit) =
                                DropdownMenuItem(text = { Text(stringResource(texte), color = couleur, style = MaterialTheme.typography.bodyLarge) }, onClick = { menu = false; action() })
                            if (!lectureSeule) {
                                if (markdown) {
                                    ligne(R.string.editeur_revenir_riche) { editeur.changerMode(Mode.RICHE); champ.rafraichir() }
                                } else {
                                    ligne(R.string.editeur_modifier_markdown) { editeur.changerMode(Mode.MARKDOWN); champ.rafraichir() }
                                }
                                ligne(R.string.note_changer_categorie) { enregistrerMaintenant(); actions.onCategorie() }
                            }
                            ligne(R.string.note_partager) { actions.onPartager(Texte.simple(editeur.markdown())) }
                            ligne(R.string.note_supprimer, c.erreur) { ouverte.fermee = true; actions.onSupprimer() }
                        }
                    }
                }

                // ----- La note
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val hauteur = maxHeight
                    val defilement = rememberScrollState()
                    val titreEnTete = !markdown && premiereEnTitre(editeur.riche.doc)
                    val categorie = note?.categorie ?: ouverte.categorieInitiale
                    val sousLeTitre: @Composable () -> Unit = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.requiredHeightIn(min = 48.dp)
                                    .clickable(enabled = !lectureSeule, role = Role.Button, onClickLabel = stringResource(R.string.note_changer_categorie), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        enregistrerMaintenant(); actions.onCategorie()
                                    },
                                contentAlignment = Alignment.Center,
                            ) { PastilleCategorie(categorie.ifEmpty { stringResource(R.string.categorie_sans) }, prefs.couleurs) }
                            if (note != null) {
                                Text(
                                    dateDe(note.modifie, FormeDate.EDITEUR), color = c.texteSecondaire, style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp),
                                )
                            }
                        }
                    }
                    Column(Modifier.fillMaxSize().verticalScroll(defilement)) {
                        // Si la note ne commence pas par une ligne de texte (une liste, du code…), la catégorie et la date passent au-dessus.
                        if (!markdown && !titreEnTete) Box(Modifier.padding(horizontal = 24.dp).height(40.dp), contentAlignment = Alignment.CenterStart) { sousLeTitre() }
                        Box {
                            val cochee = stringResource(R.string.editeur_case_cochee)
                            val pasCochee = stringResource(R.string.editeur_case_pas_cochee)
                            ChampRiche(
                                champ, couleurs, facteurDe(prefs.taille), marge = 24.dp, lectureSeule = lectureSeule,
                                descriptionCase = { coche, texte -> "$texte, ${if (coche) cochee else pasCochee}" },
                                onChange = {}, hauteurMin = hauteur - (if (!markdown && !titreEnTete) 40.dp else 0.dp),
                                sousLeTitre = sousLeTitre,
                            )
                            Bulle(champ, presse, lectureSeule, hautVisible = defilement.value, onLien = {
                                if (markdown) agir(editeur.lienMarkdown()) else panneauLien = true
                            })
                        }
                    }
                }

                // ----- Sous la note : le lien sous le curseur, puis la barre d'outils
                val lien = if (valeur.selection.collapsed) editeur.lien else null
                if (lien != null) {
                    Row(
                        Modifier.fillMaxWidth().background(c.carte).padding(start = 16.dp, end = 4.dp).heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icones.Lien, contentDescription = null, tint = c.texteSecondaire, modifier = Modifier.size(20.dp))
                        Text(
                            lien.url, color = c.texteSecondaire, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        )
                        if (!lectureSeule) {
                            TextButton(onClick = { panneauLien = true }) { Text(stringResource(R.string.lien_modifier), color = c.texte, style = MaterialTheme.typography.labelLarge) }
                        }
                        TextButton(onClick = { actions.onOuvrirLien(lien.url) }) {
                            Text(stringResource(R.string.lien_ouvrir), color = c.accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (!lectureSeule) {
                    BarreDOutils(champ, onAa = { menuAa = !menuAa }, aaOuvert = menuAa)
                }
            }

            // ----- Le menu « Aa » : Titre, Sous-titre, Petit titre, Texte
            if (menuAa) {
                Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { menuAa = false })
                Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 60.dp).shadow(8.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp)).background(c.fond).width(220.dp).padding(vertical = 6.dp),
                ) {
                    val genre = editeur.genreCourant
                    @Composable
                    fun choix(texte: Int, g: Genre, taille: Int, gras: Boolean) {
                        val choisi = genre == g || (g == Genre.P && genre != Genre.H1 && genre != Genre.H2 && genre != Genre.H3)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.RadioButton) { menuAa = false; agir(editeur.choisirGenre(g)) }
                                .semantics { selected = choisi }.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(texte), color = c.texte, fontSize = taille.sp, fontWeight = if (gras) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                            if (choisi) Icon(KitIcones.Fait, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    choix(R.string.editeur_titre, Genre.H1, 22, true)
                    choix(R.string.editeur_sous_titre, Genre.H2, 19, true)
                    choix(R.string.editeur_petit_titre, Genre.H3, 17, true)
                    choix(R.string.editeur_texte, Genre.P, 16, false)
                }
            }
        }
    }

    if (panneauLien) {
        val actuel = editeur.lien
        var adresse by rememberSaveable { mutableStateOf(actuel?.url.orEmpty()) }
        Panneau(onFermer = { panneauLien = false }) {
            TitrePanneau(stringResource(R.string.lien_titre))
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val etiquette = stringResource(R.string.lien_adresse)
                Text(etiquette, style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire)
                ChampTexte(adresse, { adresse = it }, stringResource(R.string.lien_exemple), Modifier.semantics { contentDescription = etiquette }, adresse = true)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (actuel != null) {
                        BoutonSecondaire(stringResource(R.string.lien_retirer), { panneauLien = false; agir(editeur.retirerLien()) }, Modifier.weight(1f))
                    } else {
                        BoutonSecondaire(stringResource(R.string.annuler), { panneauLien = false }, Modifier.weight(1f))
                    }
                    BoutonPrincipal(
                        stringResource(R.string.enregistrer), { panneauLien = false; agir(editeur.mettreLien(adresse)); clavier?.show() },
                        Modifier.weight(1f), actif = adresse.isNotBlank(),
                    )
                }
            }
        }
    }
}

/**
 * La bulle de sélection : gras, italique, lien, code, puis couper, copier, coller. Elle se place
 * au-dessus du texte sélectionné, ou dessous s'il n'y a pas la place.
 *
 * @param hautVisible de combien la note a défilé, pour savoir si la place manque au-dessus
 */
@Composable
private fun Bulle(champ: EtatChamp, presse: Presse, lectureSeule: Boolean, hautVisible: Int, onLien: () -> Unit) {
    val c = Kit.couleurs
    val editeur = champ.editeur
    val valeur = champ.valeur
    val styles = !valeur.selection.collapsed && !lectureSeule
    if (!styles && !presse.montree) return
    val rect = champ.rectangleDeSelection() ?: return
    Column(
        Modifier
            .layout { mesurable, contraintes ->
                // La bulle se place d'après sa propre taille : centrée sur la sélection, au-dessus si la place y est.
                val bulle = mesurable.measure(contraintes.copy(minWidth = 0, minHeight = 0))
                val marge = 24.dp.toPx()
                val ecart = 8.dp.toPx()
                val auDessus = rect.top - bulle.height - ecart
                val y = if (auDessus >= hautVisible) auDessus else rect.bottom + 32.dp.toPx()
                val x = (marge + (rect.left + rect.right) / 2 - bulle.width / 2f).coerceIn(ecart, maxOf(ecart, contraintes.maxWidth - bulle.width - ecart))
                layout(0, 0) { bulle.place(x.roundToInt(), y.roundToInt()) }
            }
            .shadow(8.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(c.fond).padding(4.dp).widthIn(max = 320.dp),
    ) {
        if (styles) {
            Row {
                @Composable
                fun style(style: Style, description: Int, contenu: @Composable (Color) -> Unit) {
                    val actif = editeur.styleActif(style)
                    val interdit = editeur.styleInterdit(style)
                    val oui = stringResource(R.string.editeur_actif)
                    val nom = stringResource(description)
                    Box(
                        Modifier.size(48.dp).padding(2.dp).clip(RoundedCornerShape(12.dp)).background(if (actif) c.accentDoux else Color.Transparent)
                            .clickable(enabled = !interdit, role = Role.Button) {
                                if (style == Style.LIEN) onLien() else if (editeur.basculerStyle(style)) champ.rafraichir()
                            }
                            .semantics { contentDescription = nom; if (actif) stateDescription = oui },
                        contentAlignment = Alignment.Center,
                    ) { contenu(if (interdit) c.texteAttenue else if (actif) c.texteAccentDoux else c.texte) }
                }
                val gras = stringResource(R.string.editeur_lettre_gras)
                val italique = stringResource(R.string.editeur_lettre_italique)
                style(Style.GRAS, R.string.editeur_gras) { Text(gras, color = it, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
                style(Style.ITALIQUE, R.string.editeur_italique) { Text(italique, color = it, fontStyle = FontStyle.Italic, fontSize = 17.sp) }
                style(Style.LIEN, R.string.editeur_lien) { Icon(Icones.Lien, contentDescription = null, tint = it) }
                style(Style.CODE, R.string.editeur_code) { Icon(Icones.Code, contentDescription = null, tint = it) }
            }
        }
        if (presse.montree) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                @Composable
                fun action(texte: Int, action: (() -> Unit)?) {
                    if (action != null) {
                        TextButton(onClick = action, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(texte), color = c.texte, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                action(R.string.editeur_couper, presse.couper.takeIf { !lectureSeule })
                action(R.string.editeur_copier, presse.copier)
                action(R.string.editeur_coller, presse.coller.takeIf { !lectureSeule })
                action(R.string.editeur_tout, presse.tout)
            }
        }
    }
}

/** La barre d'outils au-dessus du clavier : Aa, puces, case, citation, code, puis annuler et rétablir. */
@Composable
private fun BarreDOutils(champ: EtatChamp, onAa: () -> Unit, aaOuvert: Boolean) {
    val c = Kit.couleurs
    val editeur = champ.editeur
    champ.valeur // la barre suit le curseur
    champ.version
    val genre = editeur.genreCourant
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.separateur))
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable
            fun outil(description: Int, actif: Boolean, possible: Boolean = true, onClick: () -> Unit, contenu: @Composable (Color) -> Unit) {
                val oui = stringResource(R.string.editeur_actif)
                val nom = stringResource(description)
                Box(
                    Modifier.weight(1f).height(48.dp).padding(horizontal = 2.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (actif) c.accentDoux else Color.Transparent)
                        .clickable(enabled = possible, role = Role.Button, onClick = onClick)
                        .semantics { contentDescription = nom; if (actif) stateDescription = oui },
                    contentAlignment = Alignment.Center,
                ) { contenu(if (!possible) c.texteAttenue else if (actif) c.texteAccentDoux else c.texte) }
            }
            @Composable
            fun icone(image: ImageVector): @Composable (Color) -> Unit = { Icon(image, contentDescription = null, tint = it) }
            fun basculer(g: Genre) { if (editeur.basculerGenre(g)) champ.rafraichir() }

            val aa = stringResource(R.string.editeur_lettres_aa)
            outil(R.string.editeur_style_paragraphe, aaOuvert || genre == Genre.H1 || genre == Genre.H2 || genre == Genre.H3, onClick = onAa) {
                Text(aa, color = it, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            }
            outil(R.string.editeur_puces, genre == Genre.PUCE, onClick = { basculer(Genre.PUCE) }, contenu = icone(Icones.Puces))
            outil(R.string.editeur_case, genre == Genre.CASE, onClick = { basculer(Genre.CASE) }, contenu = icone(Icones.Case))
            outil(R.string.editeur_citation, genre == Genre.CITATION, onClick = { basculer(Genre.CITATION) }, contenu = icone(Icones.Citation))
            outil(R.string.editeur_bloc_de_code, genre == Genre.CODE, onClick = { basculer(Genre.CODE) }, contenu = icone(Icones.Code))
            Box(Modifier.padding(horizontal = 4.dp).size(1.dp, 24.dp).background(c.separateur))
            outil(R.string.editeur_annuler, false, editeur.peutAnnuler, onClick = { if (editeur.annuler()) champ.rafraichir() }, contenu = icone(Icones.Annuler))
            outil(R.string.editeur_retablir, false, editeur.peutRetablir, onClick = { if (editeur.retablir()) champ.rafraichir() }, contenu = icone(Icones.Retablir))
        }
    }
}

/** Place le curseur à la fin de la note et ouvre le clavier (nouvelle note). */
fun EtatChamp.auBout() {
    editeur.saisir(editeur.texte, Plage.curseur(editeur.texte.length))
    rafraichir()
}
