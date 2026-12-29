package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.notes.Journal
import io.github.auborddulit.indiananotes.notes.VersionDuJournal
import io.github.auborddulit.kit.Carte
import io.github.auborddulit.kit.EnTeteSecondaire
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.LigneReglage
import io.github.auborddulit.kit.base.R as KitR
import io.github.auborddulit.kit.Separateur
import io.github.auborddulit.kit.TitreSection

const val ADRESSE_SOURCE = "https://github.com/auborddulit/indiana-notes"
const val HOTE_SOURCE = "github.com/auborddulit/indiana-notes"
const val AUTEUR = "auborddulit"

/** Une bibliothèque utilisée par l'app, avec sa licence et l'adresse de son code. */
class Bibliotheque(val nom: String, val licence: String, val adresse: String)

val BIBLIOTHEQUES = listOf(
    Bibliotheque("Kotlin", "Apache-2.0", "https://github.com/JetBrains/kotlin"),
    Bibliotheque("kotlinx.coroutines", "Apache-2.0", "https://github.com/Kotlin/kotlinx.coroutines"),
    Bibliotheque("kotlinx.serialization", "Apache-2.0", "https://github.com/Kotlin/kotlinx.serialization"),
    Bibliotheque("AndroidX Core, Activity, Lifecycle", "Apache-2.0", "https://github.com/androidx/androidx"),
    Bibliotheque("Jetpack Compose", "Apache-2.0", "https://github.com/androidx/androidx"),
    Bibliotheque("Compose Material 3", "Apache-2.0", "https://github.com/androidx/androidx"),
    Bibliotheque("AndroidX WorkManager", "Apache-2.0", "https://github.com/androidx/androidx"),
    Bibliotheque("Kit graphisme auborddulit", "MIT", "https://github.com/auborddulit/kit-graphisme-app"),
    Bibliotheque("Outfit (police)", "OFL-1.1", "https://github.com/Outfitio/Outfit-Fonts"),
)

/** À propos (maquette 13), dans l'ordre du guide de style. */
@Composable
fun EcranAPropos(
    version: String,
    hote: String?,
    onNouveautes: () -> Unit,
    onBibliotheques: () -> Unit,
    onLien: (String) -> Unit,
    onRetour: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Kit.couleurs
    Column(modifier.fillMaxSize()) {
        EnTeteSecondaire(stringResource(KitR.string.kit_a_propos), onRetour)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Blason(Modifier.padding(top = 8.dp, bottom = 8.dp))

            TitreSection(stringResource(KitR.string.kit_version))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.apropos_version, version), style = MaterialTheme.typography.bodyLarge, color = c.texte, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(KitR.string.kit_quoi_de_neuf), color = c.accent, style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable(role = Role.Button, onClick = onNouveautes).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 14.dp),
                    )
                }
            }

            TitreSection(stringResource(KitR.string.kit_envoi_internet))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(
                    stringResource(R.string.apropos_envoi_notes),
                    sousTitre = if (hote.isNullOrEmpty()) stringResource(R.string.apropos_envoi_notes_detail) else stringResource(R.string.apropos_envoi_notes_detail_hote, hote),
                )
                Separateur()
                LigneReglage(stringResource(R.string.apropos_envoi_rien), sousTitre = stringResource(R.string.apropos_envoi_rien_detail))
            }

            TitreSection(stringResource(R.string.apropos_licence_source_auteur))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(stringResource(KitR.string.kit_licence), valeur = LICENCE, onClick = { onLien("$ADRESSE_SOURCE/blob/main/LICENSE") })
                Separateur()
                LigneReglage(stringResource(KitR.string.kit_code_source), sousTitre = HOTE_SOURCE, onClick = { onLien(ADRESSE_SOURCE) })
                Separateur()
                LigneReglage(stringResource(KitR.string.kit_auteur), valeur = AUTEUR)
            }

            TitreSection(stringResource(R.string.apropos_bibliotheques_titre))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(stringResource(R.string.apropos_bibliotheques_voir), onClick = onBibliotheques)
            }

            TitreSection(stringResource(R.string.apropos_credits))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(stringResource(R.string.apropos_credit_notes), onClick = { onLien("https://github.com/nextcloud/notes-android") })
                Separateur()
                LigneReglage(stringResource(R.string.apropos_credit_style))
            }
            Espace(24)
        }
    }
}

/** Les bibliothèques utilisées et leurs licences. */
@Composable
fun EcranBibliotheques(onLien: (String) -> Unit, onRetour: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        EnTeteSecondaire(stringResource(KitR.string.kit_bibliotheques), onRetour)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                BIBLIOTHEQUES.forEachIndexed { i, b ->
                    if (i > 0) Separateur()
                    LigneReglage(b.nom, sousTitre = b.licence, onClick = { onLien(b.adresse) })
                }
            }
            Espace(24)
        }
    }
}

/** « Quoi de neuf » : le journal des versions, lu dans le fichier CHANGELOG.md livré avec l'app. */
@Composable
fun EcranNouveautes(onRetour: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    val contexte = LocalContext.current
    val francais = LocalConfiguration.current.locales[0].language == "fr"
    val versions: List<VersionDuJournal> = remember(francais) {
        runCatching { Journal.lire(contexte.assets.open(Journal.FICHIER).bufferedReader().use { it.readText() }, francais) }.getOrDefault(emptyList())
    }
    Column(modifier.fillMaxSize()) {
        EnTeteSecondaire(stringResource(KitR.string.kit_quoi_de_neuf), onRetour)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            versions.forEach { v ->
                TitreSection(v.titre)
                Carte {
                    v.changements.forEach { ligne ->
                        Row {
                            Text("•", color = c.texteSecondaire, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 10.dp))
                            Text(ligne, color = c.texte, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (versions.isEmpty()) {
                Text(stringResource(R.string.nouveautes_vide), color = c.texteSecondaire, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp).semantics { heading() })
            }
            Espace(24)
        }
    }
}
