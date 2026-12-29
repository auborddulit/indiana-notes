package io.github.auborddulit.indiananotes.ui

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.donnees.Preferences
import io.github.auborddulit.indiananotes.donnees.TailleTexte
import io.github.auborddulit.indiananotes.systeme.Compte
import io.github.auborddulit.kit.Aide
import io.github.auborddulit.kit.Carte
import io.github.auborddulit.kit.EnTeteSecondaire
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.LigneInterrupteur
import io.github.auborddulit.kit.LigneReglage
import io.github.auborddulit.kit.PiedDeVersion
import io.github.auborddulit.kit.base.R as KitR
import io.github.auborddulit.kit.SectionApparence
import io.github.auborddulit.kit.Selecteur
import io.github.auborddulit.kit.Separateur
import io.github.auborddulit.kit.TitreSection

const val LICENCE = "GPL-3.0"

/**
 * Les réglages (maquette 12) : compte, notes, apparence, langue, l'appli.
 *
 * @param enAttente le nombre de changements pas encore envoyés au serveur
 * @param verrouPossible faux si le téléphone n'a ni code ni empreinte
 */
@Composable
fun EcranReglages(
    prefs: Preferences,
    compte: Compte?,
    version: String,
    enAttente: Int,
    verrouPossible: Boolean,
    onChanger: ((Preferences) -> Preferences) -> Unit,
    onDeconnecter: () -> Unit,
    onAPropos: () -> Unit,
    onRetour: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Kit.couleurs
    var confirmer by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        EnTeteSecondaire(stringResource(KitR.string.kit_reglages), onRetour)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            TitreSection(stringResource(R.string.reglages_compte))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(
                    stringResource(R.string.reglages_serveur),
                    sousTitre = compte?.let { stringResource(R.string.reglages_connecte, it.hote, it.utilisateur) },
                )
                Separateur()
                LigneReglage(stringResource(R.string.reglages_deconnecter), onClick = { confirmer = true })
            }

            TitreSection(stringResource(R.string.reglages_notes))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneInterrupteur(
                    stringResource(R.string.reglages_wifi), prefs.wifiSeulement, { oui -> onChanger { it.copy(wifiSeulement = oui) } },
                    sousTitre = stringResource(R.string.reglages_wifi_aide),
                )
                Separateur()
                LigneInterrupteur(
                    stringResource(R.string.reglages_verrou), prefs.verrouiller && verrouPossible,
                    { oui -> if (verrouPossible) onChanger { it.copy(verrouiller = oui) } },
                    sousTitre = stringResource(if (verrouPossible) R.string.reglages_verrou_aide else R.string.reglages_verrou_impossible),
                )
                Separateur()
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.reglages_taille), style = MaterialTheme.typography.bodyLarge, color = c.texte)
                    Espace(10)
                    Selecteur(
                        options = listOf(
                            TailleTexte.PETIT to stringResource(R.string.reglages_taille_petit),
                            TailleTexte.NORMAL to stringResource(R.string.reglages_taille_normal),
                            TailleTexte.GRAND to stringResource(R.string.reglages_taille_grand),
                        ),
                        choisi = prefs.taille, onChoix = { t -> onChanger { it.copy(taille = t) } },
                    )
                }
            }

            SectionApparence(
                mode = prefs.theme, onMode = { m -> onChanger { it.copy(theme = m) } },
                accent = prefs.accent, onAccent = { a -> onChanger { it.copy(accent = a) } },
            )

            // Le choix de la langue par app n'existe que depuis Android 13 ; avant, l'app suit la langue du téléphone.
            if (Build.VERSION.SDK_INT >= 33) SectionLangue()

            TitreSection(stringResource(KitR.string.kit_section_l_appli))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(stringResource(KitR.string.kit_a_propos), onClick = onAPropos)
            }
            PiedDeVersion(stringResource(R.string.reglages_pied, stringResource(R.string.app_name), version, LICENCE))
        }
    }

    if (confirmer) {
        AlertDialog(
            onDismissRequest = { confirmer = false },
            containerColor = c.fond, titleContentColor = c.texte, textContentColor = c.texte,
            title = { Text(stringResource(R.string.deconnexion_titre)) },
            text = {
                Column {
                    Text(stringResource(R.string.deconnexion_texte))
                    if (enAttente > 0) {
                        Espace(12)
                        Text(pluralStringResource(R.plurals.deconnexion_en_attente, enAttente, enAttente), color = c.erreur, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmer = false; onDeconnecter() }) { Text(stringResource(R.string.reglages_deconnecter), color = c.erreur) }
            },
            dismissButton = { TextButton(onClick = { confirmer = false }) { Text(stringResource(R.string.annuler), color = c.texte) } },
        )
    }
}

/** Le choix de la langue, gardé par Android (langue par app) : c'est le même que dans les réglages du téléphone. */
@RequiresApi(33)
@Composable
private fun SectionLangue() {
    val contexte = LocalContext.current
    val gestion = remember(contexte) { contexte.getSystemService(LocaleManager::class.java) }
    fun actuelle(): String = gestion?.applicationLocales?.get(0)?.language.orEmpty().let { if (it == "fr" || it == "en") it else "" }
    var choisie by remember { mutableStateOf(actuelle()) }
    // Le choix a pu changer dans les réglages d'Android pendant que l'app était en arrière-plan.
    LifecycleResumeEffect(gestion) {
        choisie = actuelle()
        onPauseOrDispose { }
    }
    TitreSection(stringResource(KitR.string.kit_section_langue))
    Carte {
        Selecteur(
            options = listOf(
                "" to stringResource(KitR.string.kit_langue_systeme),
                "fr" to stringResource(R.string.langue_francais),
                "en" to stringResource(R.string.langue_anglais),
            ),
            choisi = choisie,
            onChoix = { l ->
                choisie = l
                gestion?.applicationLocales = if (l.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(l)
            },
        )
        Aide(stringResource(R.string.langue_aide))
    }
}
