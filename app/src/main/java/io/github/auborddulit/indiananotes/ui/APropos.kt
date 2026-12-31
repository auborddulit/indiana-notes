package io.github.auborddulit.indiananotes.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.kit.Bibliotheque
import io.github.auborddulit.kit.Credit
import io.github.auborddulit.kit.EnvoiInternet
import io.github.auborddulit.kit.FicheAPropos

const val LICENCE = "GPL-3.0"
const val ADRESSE_SOURCE = "https://github.com/auborddulit/indiana-notes"

/** Les bibliothèques propres à l'app. Le kit ajoute celles qu'il apporte (Compose, Kotlin, Outfit…). */
private val BIBLIOTHEQUES = listOf(
    Bibliotheque("kotlinx.serialization", "Apache 2.0", "https://github.com/Kotlin/kotlinx.serialization"),
)

/** À propos : l'écran du kit, avec les textes d'Indiana Notes. [hote] : le nom du serveur, si on est connecté. */
@Composable
fun EcranAPropos(version: String, hote: String?, onNouveautes: () -> Unit, onRetour: () -> Unit, modifier: Modifier = Modifier) =
    io.github.auborddulit.kit.EcranAPropos(
        painterResource(R.drawable.ic_trait), stringResource(R.string.nom_debut), stringResource(R.string.nom_fin), stringResource(R.string.signature),
        FicheAPropos(
            version = version, licence = LICENCE, codeSource = ADRESSE_SOURCE,
            envois = listOf(
                EnvoiInternet(
                    stringResource(R.string.apropos_envoi_notes),
                    if (hote.isNullOrEmpty()) stringResource(R.string.apropos_envoi_notes_detail) else stringResource(R.string.apropos_envoi_notes_detail_hote, hote),
                ),
            ),
            bibliotheques = BIBLIOTHEQUES,
            credits = listOf(
                Credit("Nextcloud Notes", stringResource(R.string.apropos_credit_notes), "https://github.com/nextcloud/notes-android"),
                Credit("Arcticons", stringResource(R.string.apropos_credit_icone), "https://github.com/Arcticons-Team/Arcticons"),
            ),
        ),
        onRetour, modifier, onQuoiDeNeuf = onNouveautes,
    )
