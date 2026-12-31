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
            theme = ModeTheme.SOMBRE, accent = Accent.GRENAT, vueListe = true, wifiSeulement = true, verrouiller = true,
            taille = TailleTexte.GRAND, tri = Tri.ALPHABETIQUE, couleurs = mapOf("Perso" to Accent.ABRICOT, "Travail" to Accent.GENTIANE),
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
            "Été 🌞" to Accent.GENET,
            "Travail/Réunions" to Accent.GENTIANE,
            "avec \"guillemets\" et \\ antislash" to Accent.SAPIN,
            "{\"faux\":\"json\"}" to Accent.GRENAT,
            " espaces " to Accent.TORRENT,
            "ligne\ncoupée" to Accent.ABRICOT,
        )
        Reglages(contexte).changer { it.copy(couleurs = couleurs) }
        assertEquals(couleurs, Reglages(contexte).valeurs.value.couleurs)
    }

    @Test fun `retirer la couleur d une categorie`() {
        val reglages = Reglages(contexte)
        reglages.changer { it.copy(couleurs = mapOf("Perso" to Accent.ABRICOT, "Travail" to Accent.GENTIANE)) }
        reglages.changer { it.copy(couleurs = it.couleurs - "Perso") }
        assertEquals(mapOf("Travail" to Accent.GENTIANE), Reglages(contexte).valeurs.value.couleurs)
    }

    @Test fun `systeme n est pas une couleur de categorie`() {
        val reglages = Reglages(contexte)
        reglages.changer { it.copy(couleurs = mapOf("Perso" to Accent.SYSTEME, "" to Accent.GENTIANE, "Travail" to Accent.SAPIN)) }
        assertEquals(mapOf("Travail" to Accent.SAPIN), reglages.valeurs.value.couleurs)
        assertEquals(mapOf("Travail" to Accent.SAPIN), Reglages(contexte).valeurs.value.couleurs)
    }

    @Test fun `une valeur inconnue redonne la valeur par defaut`() {
        prefs().edit()
            .putString("theme", "violet").putString("accent", "fuchsia").putString("taille", "immense").putString("tri", "AU_HASARD")
            .putString("couleurs", "{\"Perso\":\"fuchsia\",\"Travail\":\"bleu\"}")
            .commit()
        assertEquals(Preferences(couleurs = mapOf("Travail" to Accent.GENTIANE)), Reglages(contexte).valeurs.value)
    }

    @Test fun `les couleurs de l ancienne palette deviennent celles qui les remplacent`() {
        val anciennes = mapOf(
            "sarcelle" to Accent.TORRENT,
            "bleu" to Accent.GENTIANE,
            "prune" to Accent.GRENAT,
            "cuivre" to Accent.ABRICOT,
            "ocre" to Accent.GENET,
            "vert" to Accent.SAPIN,
        )
        for ((cle, attendu) in anciennes) {
            prefs().edit().putString("accent", cle).putString("couleurs", "{\"Perso\":\"$cle\"}").commit()
            assertEquals(Preferences(accent = attendu, couleurs = mapOf("Perso" to attendu)), Reglages(contexte).valeurs.value)
        }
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
        Reglages(contexte).changer { Preferences(theme = ModeTheme.CLAIR, accent = Accent.GENET, taille = TailleTexte.PETIT, tri = Tri.ANCIENNES) }
        assertEquals("clair", prefs().getString("theme", null))
        assertEquals("genet", prefs().getString("accent", null))
        assertEquals("petit", prefs().getString("taille", null))
        assertEquals("ANCIENNES", prefs().getString("tri", null))
    }
}
