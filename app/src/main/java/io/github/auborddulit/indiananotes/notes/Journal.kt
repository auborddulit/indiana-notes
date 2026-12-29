package io.github.auborddulit.indiananotes.notes

/** Une version du journal : son titre (« 0.1 — décembre 2026 ») et ses changements, dans une seule langue. */
data class VersionDuJournal(val titre: String, val changements: List<String>)

/**
 * Lecture de `CHANGELOG.md`, le journal des versions à la racine du dépôt, copié dans l'APK à la
 * fabrication : l'écran « Quoi de neuf » affiche ce que rend [lire]. Forme du fichier (guide du kit, § 13) :
 *
 *     ## 0.1 — décembre 2026
 *     ### Français
 *     - Une phrase courte.
 *     ### English
 *     - A short sentence.
 *
 * Tout le reste est ignoré. Un fichier mal formé donne une liste plus courte ou vide, jamais une erreur.
 * Même lecture que dans The French Tchou.
 */
object Journal {
    /** Nom de la copie dans les fichiers embarqués de l'APK. */
    const val FICHIER = "CHANGELOG.md"

    private val MOIS_FRANCAIS = listOf(
        "janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre",
    )
    private val MOIS_ANGLAIS = listOf(
        "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December",
    )
    private val TITRE_DATE = Regex("""^(.*\s)(\p{L}+)(\s+\d{4})$""")
    private val LIEN = Regex("""\[([^\]]*)]\([^)]*\)""")

    /**
     * Les versions de [markdown], la plus récente d'abord (l'ordre du fichier), avec la liste
     * « Français » si [francais], « English » sinon. Une version écrite dans une seule langue est
     * donnée dans celle-là.
     */
    fun lire(markdown: String, francais: Boolean): List<VersionDuJournal> {
        class Partie(val titre: String) {
            val fr = ArrayList<String>()
            val en = ArrayList<String>()
        }
        val parties = ArrayList<Partie>()
        var liste: ArrayList<String>? = null
        var ouverte = false
        for (brute in markdown.lines()) {
            val ligne = brute.trim()
            when {
                ligne.startsWith("### ") -> {
                    val partie = parties.lastOrNull()
                    liste = when (ligne.removePrefix("### ").trim().lowercase()) {
                        "français", "francais" -> partie?.fr
                        "english" -> partie?.en
                        else -> null
                    }
                    ouverte = false
                }
                ligne.startsWith("## ") -> {
                    parties += Partie(ligne.removePrefix("## ").trim())
                    liste = null
                    ouverte = false
                }
                ligne.startsWith("#") -> { liste = null; ouverte = false }
                ligne.startsWith("- ") || ligne.startsWith("* ") -> {
                    val texte = nettoyer(ligne.drop(2))
                    ouverte = liste != null && texte.isNotEmpty()
                    if (ouverte) liste!!.add(texte)
                }
                ligne.isEmpty() -> ouverte = false
                // Suite d'une ligne de liste, écrite en retrait à la ligne suivante.
                ouverte && brute.startsWith(" ") && liste != null && liste.isNotEmpty() ->
                    liste[liste.lastIndex] = liste.last() + " " + nettoyer(ligne)
                else -> ouverte = false
            }
        }
        return parties.mapNotNull { p ->
            val changements = if (francais) p.fr.ifEmpty { p.en } else p.en.ifEmpty { p.fr }
            if (changements.isEmpty()) null else VersionDuJournal(titre(p.titre, francais), changements.toList())
        }
    }

    /** Le titre d'une version dans la langue affichée : le fichier écrit le mois en français, l'anglais le traduit. */
    fun titre(brut: String, francais: Boolean): String {
        if (francais) return brut
        val m = TITRE_DATE.matchEntire(brut) ?: return brut
        val mois = MOIS_FRANCAIS.indexOf(m.groupValues[2].lowercase())
        return if (mois < 0) brut else m.groupValues[1] + MOIS_ANGLAIS[mois] + m.groupValues[3]
    }

    private fun nettoyer(texte: String): String = LIEN.replace(texte, "$1").replace("**", "").replace("`", "").trim()
}
