package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.donnees.Preferences
import io.github.auborddulit.indiananotes.donnees.TailleTexte
import io.github.auborddulit.indiananotes.systeme.Compte
import io.github.auborddulit.kit.BoiteDeconnexion
import io.github.auborddulit.kit.Carte
import io.github.auborddulit.kit.EnTeteSecondaire
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.LigneInterrupteur
import io.github.auborddulit.kit.LigneReglage
import io.github.auborddulit.kit.PiedDeVersion
import io.github.auborddulit.kit.SectionApparence
import io.github.auborddulit.kit.SectionCompte
import io.github.auborddulit.kit.SectionLangue
import io.github.auborddulit.kit.Selecteur
import io.github.auborddulit.kit.Separateur
import io.github.auborddulit.kit.TitreSection
import io.github.auborddulit.kit.base.R as KitR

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
            if (compte != null) SectionCompte(compte.hote, compte.utilisateur, onDeconnecter = { confirmer = true })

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

            SectionLangue()

            TitreSection(stringResource(KitR.string.kit_section_l_appli))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(stringResource(KitR.string.kit_a_propos), onClick = onAPropos)
            }
            PiedDeVersion(stringResource(R.string.reglages_pied, stringResource(R.string.app_name), version, LICENCE))
        }
    }

    if (confirmer) {
        BoiteDeconnexion(
            stringResource(R.string.deconnexion_texte), onDeconnecter = { confirmer = false; onDeconnecter() },
            onAnnuler = { confirmer = false }, enAttente = enAttente,
        )
    }
}
