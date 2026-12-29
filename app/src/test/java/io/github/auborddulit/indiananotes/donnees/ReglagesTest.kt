package io.github.auborddulit.indiananotes.donnees

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.auborddulit.indiananotes.notes.Tri
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.ModeTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ReglagesTest {
    private val contexte: Context = ApplicationProvider.getApplicationContext()
    private fun prefs() = contexte.getSharedPreferences("reglages", Context.MODE_PRIVATE)

    @Test fun `les valeurs par defaut`() {
        val p = Reglages(contexte).valeurs.value
        assertEquals(Preferences(), p)
        assertEquals(ModeTheme.SYSTEME, p.theme)
        assertEquals(Accent.SYSTEME, p.accent)
        assertEquals(false, p.vueListe)
        assertEquals(false, p.wifiSeulement)
        assertEquals(false, p.verrouiller)
        assertEquals(TailleTexte.NORMAL, p.taille)
        assertEquals(Tri.RECENTES, p.tri)
        assertEquals(emptyMap<String, Accent>(), p.couleurs)
    }

    @Test fun `chaque reglage se retrouve au lancement suivant`() {
        val voulu = Preferences(
            theme = ModeTheme.SOMBRE, accent = Accent.PRUNE, vueListe = true, wifiSeulement = true, verrouiller = true,
            taille = TailleTexte.GRAND, tri = Tri.ALPHABETIQUE, couleurs = mapOf("Perso" to Accent.CUIVRE, "Travail" to Accent.BLEU),
        )
        val reglages = Reglages(contexte)
        reglages.changer { voulu }
        assertEquals(voulu, reglages.valeurs.value)
        assertEquals(voulu, Reglages(contexte).valeurs.value)
    }

    @Test fun `un changement part de la valeur du moment`() {
        val reglages = Reglages(contexte)
        reglages.changer { it.copy(vueListe = true) }
        reglages.changer { it.copy(taille = TailleTexte.PETIT) }
        assertEquals(Preferences(vueListe = true, taille = TailleTexte.PETIT), Reglages(contexte).valeurs.value)
    }

    @Test fun `les couleurs des categories acceptent tous les noms`() {
        val couleurs = mapOf(
            "Été 🌞" to Accent.OCRE,
            "Travail/Réunions" to Accent.BLEU,
            "avec \"guillemets\" et \\ antislash" to Accent.VERT,
            "{\"faux\":\"json\"}" to Accent.PRUNE,
            " espaces " to Accent.SARCELLE,
            "ligne\ncoupée" to Accent.CUIVRE,
        )
        Reglages(contexte).changer { it.copy(couleurs = couleurs) }
        assertEquals(couleurs, Reglages(contexte).valeurs.value.couleurs)
    }

    @Test fun `retirer la couleur d une categorie`() {
        val reglages = Reglages(contexte)
        reglages.changer { it.copy(couleurs = mapOf("Perso" to Accent.CUIVRE, "Travail" to Accent.BLEU)) }
        reglages.changer { it.copy(couleurs = it.couleurs - "Perso") }
        assertEquals(mapOf("Travail" to Accent.BLEU), Reglages(contexte).valeurs.value.couleurs)
    }

    @Test fun `systeme n est pas une couleur de categorie`() {
        val reglages = Reglages(contexte)
        reglages.changer { it.copy(couleurs = mapOf("Perso" to Accent.SYSTEME, "" to Accent.BLEU, "Travail" to Accent.VERT)) }
        assertEquals(mapOf("Travail" to Accent.VERT), reglages.valeurs.value.couleurs)
        assertEquals(mapOf("Travail" to Accent.VERT), Reglages(contexte).valeurs.value.couleurs)
    }

    @Test fun `une valeur inconnue redonne la valeur par defaut`() {
        prefs().edit()
            .putString("theme", "violet").putString("accent", "fuchsia").putString("taille", "immense").putString("tri", "AU_HASARD")
            .putString("couleurs", "{\"Perso\":\"fuchsia\",\"Travail\":\"bleu\"}")
            .commit()
        assertEquals(Preferences(couleurs = mapOf("Travail" to Accent.BLEU)), Reglages(contexte).valeurs.value)
    }

    @Test fun `un fichier abime ne fait pas planter`() {
        prefs().edit()
            .putInt("theme", 3).putString("vue_liste", "oui").putBoolean("taille", true).putString("couleurs", "pas du json")
            .commit()
        assertEquals(Preferences(), Reglages(contexte).valeurs.value)
        // Et on peut de nouveau enregistrer.
        val reglages = Reglages(contexte)
        reglages.changer { it.copy(vueListe = true) }
        assertEquals(Preferences(vueListe = true), Reglages(contexte).valeurs.value)
    }

    @Test fun `les valeurs enregistrees ne changent pas de nom`() {
        // Ces noms sont dans les téléphones : les changer ferait perdre les réglages.
        Reglages(contexte).changer { Preferences(theme = ModeTheme.CLAIR, accent = Accent.OCRE, taille = TailleTexte.PETIT, tri = Tri.ANCIENNES) }
        assertEquals("clair", prefs().getString("theme", null))
        assertEquals("ocre", prefs().getString("accent", null))
        assertEquals("petit", prefs().getString("taille", null))
        assertEquals("ANCIENNES", prefs().getString("tri", null))
    }
}
