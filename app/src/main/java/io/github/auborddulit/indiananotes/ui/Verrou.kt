package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.kit.BoutonPrincipal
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
