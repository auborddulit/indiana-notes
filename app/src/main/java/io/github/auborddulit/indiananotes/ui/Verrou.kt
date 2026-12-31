package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.kit.Blason
import io.github.auborddulit.kit.BoutonPrincipal
import io.github.auborddulit.kit.Kit

/** L'écran de l'app verrouillée : rien des notes n'est montré avant le code ou l'empreinte. */
@Composable
fun EcranVerrou(onDeverrouiller: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    Column(modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Espace(96)
        Blason(
            painterResource(R.drawable.ic_trait), stringResource(R.string.nom_debut), stringResource(R.string.nom_fin),
            signature = stringResource(R.string.signature),
        )
        Espace(48)
        Icon(Icones.Verrou, contentDescription = null, tint = c.texteSecondaire, modifier = Modifier.size(32.dp))
        Espace(12)
        Text(stringResource(R.string.verrou_phrase), style = MaterialTheme.typography.bodyLarge, color = c.texte, textAlign = TextAlign.Center)
        Espace(24)
        BoutonPrincipal(stringResource(R.string.verrou_bouton), onDeverrouiller)
    }
}
