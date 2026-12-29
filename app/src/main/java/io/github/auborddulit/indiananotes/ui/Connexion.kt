package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.sync.GenreErreurConnexion
import io.github.auborddulit.indiananotes.systeme.EtatConnexion
import io.github.auborddulit.kit.BoutonPrincipal
import io.github.auborddulit.kit.BoutonSecondaire
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.Outfit

/** L'icône, le nom en Outfit et la signature : le haut de la première ouverture et de l'À propos. */
@Composable
fun Blason(modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    val debut = stringResource(R.string.nom_debut)
    val fin = stringResource(R.string.nom_fin)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_trait), contentDescription = null, tint = c.texte, modifier = Modifier.size(96.dp))
        Espace(8)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = Outfit, fontWeight = FontWeight.Light, color = c.texteSecondaire)) { append(debut) }
                withStyle(SpanStyle(fontFamily = Outfit, fontWeight = FontWeight.Bold, color = c.accent)) { append(fin) }
            },
            fontSize = 32.sp, letterSpacing = (-0.2).sp, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { contentDescription = debut + fin; heading() },
        )
        Espace(4)
        Text(stringResource(R.string.signature), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire, textAlign = TextAlign.Center)
    }
}

/**
 * La première ouverture : l'adresse du serveur, puis la connexion dans le navigateur.
 *
 * @param adresseConnue l'adresse du compte quand il s'agit de se reconnecter
 */
@Composable
fun EcranConnexion(
    etat: EtatConnexion,
    onConnecter: (saisie: String) -> Unit,
    onRouvrir: (url: String) -> Unit,
    onAnnuler: () -> Unit,
    modifier: Modifier = Modifier,
    adresseConnue: String = "",
) {
    val c = Kit.couleurs
    var adresse by rememberSaveable { mutableStateOf(adresseConnue) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Espace(72)
        Blason()
        Espace(40)
        when (etat) {
            is EtatConnexion.Attente, EtatConnexion.Verification -> {
                Text(
                    stringResource(if (etat is EtatConnexion.Attente) R.string.connexion_attente else R.string.connexion_verification),
                    style = MaterialTheme.typography.bodyLarge, color = c.texte, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Espace(24)
                if (etat is EtatConnexion.Attente) {
                    BoutonPrincipal(stringResource(R.string.connexion_rouvrir), { onRouvrir(etat.urlPage) })
                    Espace(12)
                }
                BoutonSecondaire(stringResource(R.string.annuler), onAnnuler, Modifier.fillMaxWidth())
            }
            else -> {
                Text(stringResource(R.string.connexion_phrase), style = MaterialTheme.typography.bodyLarge, color = c.texte, textAlign = TextAlign.Center)
                Espace(24)
                Text(
                    stringResource(R.string.connexion_adresse), style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                val etiquette = stringResource(R.string.connexion_adresse)
                ChampTexte(
                    adresse, { adresse = it }, stringResource(R.string.connexion_exemple), adresse = true,
                    onValider = { if (adresse.isNotBlank()) onConnecter(adresse) },
                    modifier = Modifier.semantics { contentDescription = etiquette },
                )
                if (etat is EtatConnexion.Echec) {
                    Text(
                        stringResource(
                            when (etat.genre) {
                                GenreErreurConnexion.INTROUVABLE -> R.string.connexion_erreur_introuvable
                                GenreErreurConnexion.PAS_NEXTCLOUD -> R.string.connexion_erreur_pas_nextcloud
                                GenreErreurConnexion.SANS_NOTES -> R.string.connexion_erreur_sans_notes
                                GenreErreurConnexion.REFUSE -> R.string.connexion_erreur_refuse
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium, color = c.erreur,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Espace(16)
                val demarre = etat == EtatConnexion.Demarrage
                BoutonPrincipal(
                    stringResource(if (demarre) R.string.connexion_en_cours else R.string.connexion_bouton), { onConnecter(adresse) },
                    actif = adresse.isNotBlank() && !demarre,
                )
                Espace(12)
                Text(stringResource(R.string.connexion_aide), style = MaterialTheme.typography.bodySmall, color = c.texteSecondaire, textAlign = TextAlign.Center)
                if (adresseConnue.isNotEmpty()) {
                    Espace(16)
                    BoutonSecondaire(stringResource(R.string.annuler), onAnnuler, Modifier.fillMaxWidth())
                }
            }
        }
        Espace(24)
    }
}

/** L'écran de l'app verrouillée : rien des notes n'est montré avant le code ou l'empreinte. */
@Composable
fun EcranVerrou(onDeverrouiller: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    Column(modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Espace(96)
        Blason()
        Espace(48)
        Icon(Icones.Verrou, contentDescription = null, tint = c.texteSecondaire, modifier = Modifier.size(32.dp))
        Espace(12)
        Text(stringResource(R.string.verrou_phrase), style = MaterialTheme.typography.bodyLarge, color = c.texte, textAlign = TextAlign.Center)
        Espace(24)
        BoutonPrincipal(stringResource(R.string.verrou_bouton), onDeverrouiller)
    }
}
