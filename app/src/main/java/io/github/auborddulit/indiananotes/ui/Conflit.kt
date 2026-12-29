package io.github.auborddulit.indiananotes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.markdown.Texte
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Versions
import io.github.auborddulit.kit.BoutonPrincipal
import io.github.auborddulit.kit.BoutonSecondaire
import io.github.auborddulit.kit.Kit

/**
 * « Cette note a changé à deux endroits » : la note a été modifiée sur le téléphone et ailleurs.
 * Les deux versions sont déjà à l'abri ([ici] garde celle du téléphone, [serveur] est la copie qui
 * porte l'autre) ; la fenêtre demande laquelle garder. La fermer sans répondre garde les deux.
 */
@Composable
fun FenetreConflit(ici: Note, serveur: Note, onDeux: () -> Unit, onIci: () -> Unit, onServeur: () -> Unit) {
    Dialog(onDismissRequest = onDeux) { ContenuConflit(ici, serveur, onDeux, onIci, onServeur) }
}

/** Ce que montre [FenetreConflit], sans la fenêtre autour (pour pouvoir l'essayer et la dessiner seule). */
@Composable
internal fun ContenuConflit(ici: Note, serveur: Note, onDeux: () -> Unit, onIci: () -> Unit, onServeur: () -> Unit) {
    val c = Kit.couleurs
    val (extraitIci, extraitServeur) = remember(ici.contenu, serveur.contenu) {
        val (a, b) = Versions.premiereDifference(ici.contenu, serveur.contenu)
        Versions.resserrer(Texte.simple(a).trim(), Texte.simple(b).trim())
    }
    val pareil = extraitIci.isEmpty() && extraitServeur.isEmpty()
    run {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.fond).verticalScroll(rememberScrollState()).padding(24.dp),
        ) {
            Text(
                stringResource(R.string.conflit_titre), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = c.texte,
                modifier = Modifier.semantics { heading() },
            )
            Espace(10)
            Text(stringResource(R.string.conflit_texte, ici.titre), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
            Espace(16)
            Version(stringResource(R.string.conflit_ici), ici.modifie, extraitIci, pareil)
            Espace(10)
            Version(stringResource(R.string.conflit_serveur), serveur.modifie, extraitServeur, pareil)
            Espace(16)
            BoutonPrincipal(stringResource(R.string.conflit_garder_deux), onDeux)
            Espace(8)
            BoutonSecondaire(stringResource(R.string.conflit_garder_ici), onIci)
            Espace(8)
            BoutonSecondaire(stringResource(R.string.conflit_garder_serveur), onServeur)
        }
    }
}

/** Une des deux versions : d'où elle vient, de quand elle date, et la première ligne qui la distingue de l'autre. */
@Composable
private fun Version(origine: String, modifie: Long, extrait: String, pareil: Boolean) {
    val c = Kit.couleurs
    Column(
        Modifier.fillMaxWidth().border(1.dp, c.separateur, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) { },
    ) {
        Text(origine, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = c.texte)
        Text(dateDe(modifie, FormeDate.LISTE), style = MaterialTheme.typography.labelMedium, color = c.texteSecondaire)
        Espace(4)
        Text(
            when {
                pareil -> stringResource(R.string.conflit_pareil)
                extrait.isEmpty() -> stringResource(R.string.conflit_rien)
                else -> "…$extrait"
            },
            style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
