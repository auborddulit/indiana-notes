package io.github.auborddulit.indiananotes.donnees

import android.content.Context
import android.content.SharedPreferences
import io.github.auborddulit.indiananotes.notes.Tri
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.ModeTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** Le réglage « Taille du texte ». [cle] est la valeur enregistrée : elle ne change jamais. */
enum class TailleTexte(val cle: String) {
    PETIT("petit"), NORMAL("normal"), GRAND("grand");

    companion object {
        /** Valeur enregistrée → choix. Une valeur inconnue ou absente donne Normal. */
        fun depuisCle(cle: String?): TailleTexte = entries.firstOrNull { it.cle == cle } ?: NORMAL
    }
}

/**
 * Tous les réglages de l'app, à un instant donné.
 *
 * @property vueListe vrai si l'accueil est en liste (faux : en tuiles, la vue par défaut)
 * @property tri le tri choisi dans la recherche
 * @property couleurs la couleur de chaque catégorie (nom → accent, jamais « Système »). Elles ne sont
 *   gardées que dans le téléphone, et restent après une déconnexion.
 */
data class Preferences(
    val theme: ModeTheme = ModeTheme.SYSTEME,
    val accent: Accent = Accent.SYSTEME,
    val vueListe: Boolean = false,
    val wifiSeulement: Boolean = false,
    val verrouiller: Boolean = false,
    val taille: TailleTexte = TailleTexte.NORMAL,
    val tri: Tri = Tri.RECENTES,
    val couleurs: Map<String, Accent> = emptyMap(),
)

/**
 * Les réglages, gardés dans le téléphone (fichier de préférences « reglages »).
 * Un changement est enregistré tout de suite, sans bouton « Enregistrer ».
 * Une valeur illisible ou inconnue redonne la valeur par défaut, sans plantage.
 */
class Reglages(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)
    private val _valeurs = MutableStateFlow(lire())

    val valeurs: StateFlow<Preferences> = _valeurs.asStateFlow()

    /** Change les réglages d'après ce qu'ils sont à cet instant, et les enregistre. */
    @Synchronized
    fun changer(transformation: (Preferences) -> Preferences) {
        val avant = _valeurs.value
        val brut = transformation(avant)
        // « Système » n'est pas une couleur de catégorie, et une catégorie sans nom n'existe pas.
        val apres = brut.copy(couleurs = brut.couleurs.filter { (nom, accent) -> nom.isNotEmpty() && accent != Accent.SYSTEME })
        if (apres == avant) return
        prefs.edit()
            .putString(THEME, apres.theme.cle)
            .putString(ACCENT, apres.accent.cle)
            .putBoolean(VUE_LISTE, apres.vueListe)
            .putBoolean(WIFI_SEULEMENT, apres.wifiSeulement)
            .putBoolean(VERROUILLER, apres.verrouiller)
            .putString(TAILLE, apres.taille.cle)
            .putString(TRI, apres.tri.name)
            .putString(COULEURS, ecrireCouleurs(apres.couleurs))
            .apply()
        _valeurs.value = apres
    }

    private fun lire(): Preferences = Preferences(
        theme = ModeTheme.depuisCle(texte(THEME)),
        accent = Accent.depuisCle(texte(ACCENT)),
        vueListe = booleen(VUE_LISTE),
        wifiSeulement = booleen(WIFI_SEULEMENT),
        verrouiller = booleen(VERROUILLER),
        taille = TailleTexte.depuisCle(texte(TAILLE)),
        tri = texte(TRI).let { nom -> Tri.entries.firstOrNull { it.name == nom } } ?: Tri.RECENTES,
        couleurs = lireCouleurs(texte(COULEURS)),
    )

    // Une valeur d'un autre type que prévu (fichier abîmé) ne doit pas faire planter l'app.
    private fun texte(cle: String): String? = try { prefs.getString(cle, null) } catch (e: ClassCastException) { null }

    private fun booleen(cle: String): Boolean = try { prefs.getBoolean(cle, false) } catch (e: ClassCastException) { false }

    private fun ecrireCouleurs(couleurs: Map<String, Accent>): String {
        val json = JSONObject()
        for ((nom, accent) in couleurs) json.put(nom, accent.cle)
        return json.toString()
    }

    private fun lireCouleurs(texte: String?): Map<String, Accent> {
        if (texte.isNullOrEmpty()) return emptyMap()
        return try {
            val json = JSONObject(texte)
            val sortie = LinkedHashMap<String, Accent>()
            for (nom in json.keys()) {
                val accent = Accent.depuisCle(json.optString(nom))
                if (nom.isNotEmpty() && accent != Accent.SYSTEME) sortie[nom] = accent
            }
            sortie
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private companion object {
        const val FICHIER = "reglages"
        const val THEME = "theme"
        const val ACCENT = "accent"
        const val VUE_LISTE = "vue_liste"
        const val WIFI_SEULEMENT = "wifi_seulement"
        const val VERROUILLER = "verrouiller"
        const val TAILLE = "taille"
        const val TRI = "tri"
        const val COULEURS = "couleurs"
    }
}
