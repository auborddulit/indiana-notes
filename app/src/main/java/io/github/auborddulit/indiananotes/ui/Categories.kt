package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.BoutonPrincipal
import io.github.auborddulit.kit.BoutonSecondaire
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitIcones
import io.github.auborddulit.kit.base.R as KitR
import io.github.auborddulit.kit.teintesFixes

/** Les couleurs proposées pour une catégorie : aucune, puis les six accents du kit (« Système » n'est pas proposé). */
val COULEURS_DE_CATEGORIE: List<Accent?> = listOf(null) + Accent.entries.filter { it != Accent.SYSTEME }

/**
 * Le panneau « Changer de catégorie » : « Aucune », les catégories existantes, et « Nouvelle catégorie ».
 *
 * @param actuelle la catégorie des notes concernées, ou null si elles n'ont pas toutes la même
 * @param onModifier ouvre la fiche d'une catégorie (son nom et sa couleur) ; une chaîne vide en crée une
 */
@Composable
fun PanneauCategories(
    categories: List<String>,
    actuelle: String?,
    couleurs: Map<String, Accent>,
    onChoisir: (String) -> Unit,
    onModifier: (String) -> Unit,
    onFermer: () -> Unit,
) {
    val c = Kit.couleurs
    Panneau(onFermer) {
        TitrePanneau(stringResource(R.string.note_changer_categorie))
        @Composable
        fun marque(choisie: Boolean) {
            if (choisie) Icon(KitIcones.Fait, contentDescription = stringResource(R.string.categorie_actuelle), tint = c.accent, modifier = Modifier.padding(end = 12.dp).size(22.dp))
        }
        LignePanneau(null, stringResource(R.string.categorie_aucune), { onChoisir("") }) { marque(actuelle == "") }
        categories.forEach { nom ->
            LignePanneau(null, nom, { onChoisir(nom) }, couleur = teintesDe(nom, couleurs)?.texteDoux ?: c.texte) {
                marque(actuelle == nom)
                IconButton(onClick = { onModifier(nom) }) {
                    Icon(KitIcones.Crayon, contentDescription = stringResource(R.string.categorie_modifier, nom), tint = c.texteSecondaire)
                }
            }
        }
        LignePanneau(KitIcones.Ajouter, stringResource(R.string.categorie_nouvelle), { onModifier("") }, couleur = c.accent)
    }
}

/**
 * La fiche d'une catégorie (maquette 8) : son nom, sa couleur, un aperçu de tuile.
 *
 * @param nom le nom actuel, vide pour une nouvelle catégorie
 * @param exemple une note de cette catégorie pour l'aperçu, s'il y en a une
 */
@Composable
fun FicheCategorie(
    nom: String,
    couleurs: Map<String, Accent>,
    exemple: Note?,
    onEnregistrer: (nom: String, couleur: Accent?) -> Unit,
    onFermer: () -> Unit,
) {
    val c = Kit.couleurs
    var saisie by rememberSaveable(nom) { mutableStateOf(nom) }
    var cle by rememberSaveable(nom) { mutableStateOf(couleurs[nom]?.takeIf { it != Accent.SYSTEME }?.cle.orEmpty()) }
    val couleur = COULEURS_DE_CATEGORIE.firstOrNull { it?.cle == cle }
    val propre = saisie.trim().trim('/')
    Panneau(onFermer) {
        TitrePanneau(stringResource(R.string.categorie_titre))
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val etiquetteNom = stringResource(R.string.categorie_nom)
            Text(etiquetteNom, style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire)
            ChampTexte(saisie, { saisie = it }, stringResource(R.string.categorie_nom_exemple), Modifier.semantics { contentDescription = etiquetteNom })
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(stringResource(R.string.categorie_couleur), style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire, modifier = Modifier.weight(1f))
                Text(nomDeCouleur(couleur), style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire)
            }
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
                COULEURS_DE_CATEGORIE.forEach { a ->
                    val choisie = a == couleur
                    val description = nomDeCouleur(a)
                    val teintes = a?.let { teintesFixes(it, c.sombre) }
                    Box(
                        Modifier.weight(1f).size(48.dp)
                            .selectable(selected = choisie, role = Role.RadioButton) { cle = a?.cle.orEmpty() }
                            .semantics { contentDescription = description },
                        contentAlignment = Alignment.Center,
                    ) {
                        // La couleur choisie se reconnaît à son anneau et à sa coche, pas seulement à sa teinte.
                        Box(
                            Modifier.size(44.dp).then(if (choisie) Modifier.border(2.dp, c.texte, CircleShape) else Modifier).padding(4.dp)
                                .clip(CircleShape).background(teintes?.accent ?: c.fond)
                                .then(if (a == null) Modifier.border(2.dp, c.texteSecondaire, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (choisie) Icon(KitIcones.Fait, contentDescription = null, tint = teintes?.surAccent ?: c.texte, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            Text(stringResource(KitR.string.kit_apercu), style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire, modifier = Modifier.padding(top = 8.dp))
            val nomMontre = propre.ifEmpty { stringResource(R.string.categorie_nom_exemple) }
            val note = (exemple ?: Note(id = 0, titre = stringResource(R.string.categorie_exemple_titre), contenu = stringResource(R.string.categorie_exemple_texte), modifie = System.currentTimeMillis() / 1000))
                .copy(categorie = nomMontre)
            TuileNote(note, if (couleur == null) emptyMap() else mapOf(nomMontre to couleur))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BoutonSecondaire(stringResource(R.string.annuler), onFermer, Modifier.weight(1f))
                BoutonPrincipal(stringResource(R.string.enregistrer), { onEnregistrer(propre, couleur) }, Modifier.weight(1f), actif = propre.isNotEmpty())
            }
        }
    }
}

@Composable
private fun nomDeCouleur(accent: Accent?): String = if (accent == null) stringResource(R.string.couleur_aucune) else stringResource(accent.nom)
