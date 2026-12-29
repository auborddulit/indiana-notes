package io.github.auborddulit.indiananotes.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Les icônes propres à Indiana Notes, dessinées comme celles du kit (24 × 24, trait de 1,8, bouts
 * ronds). Le kit n'a que les icônes communes à toutes les apps ; celles-ci lui manquent
 * (voir `docs/CHOIX.md`, « Icônes »). Elles prennent la couleur qu'on leur donne.
 */
object Icones {
    private const val ETOILE = "M12 3.6l2.6 5.3 5.8.8-4.2 4.1 1 5.8L12 16.9l-5.2 2.7 1-5.8L3.6 9.7l5.8-.8z"

    val Etoile: ImageVector by lazy { icone("Etoile", ETOILE) }
    val EtoilePleine: ImageVector by lazy { icone("EtoilePleine", ETOILE, plein = true) }
    val Tuiles: ImageVector by lazy { icone("Tuiles", "M4.5 4.5h6v6h-6zM13.5 4.5h6v6h-6zM4.5 13.5h6v6h-6zM13.5 13.5h6v6h-6z") }
    val Liste: ImageVector by lazy { icone("Liste", "M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01") }
    val Fermer: ImageVector by lazy { icone("Fermer", "M6 6l12 12M18 6L6 18") }
    val Corbeille: ImageVector by lazy { icone("Corbeille", "M4 7h16M9 7V4.5h6V7M6.5 7l1 12.5h9l1-12.5M10 11v5M14 11v5") }
    val Etiquette: ImageVector by lazy { icone("Etiquette", "M3.5 12V4h8l9 9-8 8z", "M7.4 8h.01") }
    val Partager: ImageVector by lazy { icone("Partager", "M12 15V4M8 7.5L12 4l4 3.5M5 12v7.5h14V12") }
    val Selection: ImageVector by lazy { icone("Selection", cercle(12f, 12f, 8.5f), "M8.3 12.3l2.6 2.6 4.8-5.2") }
    val Puces: ImageVector by lazy { Liste }
    val Case: ImageVector by lazy { icone("Case", "M7 4.5h10a2.5 2.5 0 0 1 2.5 2.5v10a2.5 2.5 0 0 1-2.5 2.5H7A2.5 2.5 0 0 1 4.5 17V7A2.5 2.5 0 0 1 7 4.5z", "M8.3 12.3l2.6 2.6 4.8-5.2") }
    val Citation: ImageVector by lazy { icone("Citation", "M5 6v12M9.5 8H19M9.5 12H19M9.5 16h6") }
    val Code: ImageVector by lazy { icone("Code", "M8.5 7.5L4 12l4.5 4.5M15.5 7.5L20 12l-4.5 4.5") }
    val BlocDeCode: ImageVector by lazy { icone("BlocDeCode", "M8 7.5L3.5 12 8 16.5M16 7.5l4.5 4.5-4.5 4.5M13.5 5l-3 14") }
    val Annuler: ImageVector by lazy { icone("Annuler", "M8 5L4 9l4 4M4 9h10a5 5 0 0 1 0 10h-3", miroir = true) }
    val Retablir: ImageVector by lazy { icone("Retablir", "M16 5l4 4-4 4M20 9H10a5 5 0 0 0 0 10h3", miroir = true) }
    val Lien: ImageVector by lazy {
        icone("Lien", "M10.5 13.5a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1.2 1.2", "M13.5 10.5a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1.2-1.2")
    }
    val HorsLigne: ImageVector by lazy { icone("HorsLigne", "M9.2 6.5A5.5 5.5 0 0 1 17 9.4a4.3 4.3 0 0 1 2.6 7.2M16 18H7a4 4 0 0 1-.9-7.9M4 4l16 16") }
    val Verrou: ImageVector by lazy { icone("Verrou", "M7.5 11V8a4.5 4.5 0 0 1 9 0v3M6 11h12v9H6z") }
    val ChevronBas: ImageVector by lazy { icone("ChevronBas", "M6 9l6 6 6-6") }

    private fun cercle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    private fun icone(nom: String, vararg chemins: String, plein: Boolean = false, miroir: Boolean = false): ImageVector =
        ImageVector.Builder(nom, 24.dp, 24.dp, 24f, 24f, autoMirror = miroir).apply {
            chemins.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = if (plein) SolidColor(Color.Black) else null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
