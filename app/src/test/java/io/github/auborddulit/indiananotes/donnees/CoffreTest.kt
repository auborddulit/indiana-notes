package io.github.auborddulit.indiananotes.donnees

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.auborddulit.indiananotes.sync.DemandeConnexion
import io.github.auborddulit.indiananotes.sync.Identifiants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Un chiffrement d'essai : le texte à l'envers avec une marque devant. Le vrai (Android Keystore) n'existe que sur un téléphone. */
internal class ChiffreDEssai : Chiffre {
    var enPanne = false
    override fun chiffrer(clair: String): String? = if (enPanne) null else "chiffré:" + clair.reversed()
    override fun dechiffrer(chiffre: String): String? =
        if (enPanne || !chiffre.startsWith("chiffré:")) null else chiffre.removePrefix("chiffré:").reversed()
}

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CoffreTest {
    private val contexte: Context = ApplicationProvider.getApplicationContext()
    private val prefs = contexte.getSharedPreferences("coffre", Context.MODE_PRIVATE)
    private val chiffre = ChiffreDEssai()
    private var heure = 1_000_000L
    private fun coffre() = Coffre(prefs, chiffre) { heure }

    private val ident = Identifiants("https://nuage.example", "camille", "mot-de-passe-d-essai")
    private val demande = DemandeConnexion("https://nuage.example/login/v2/flow/page-d-essai", "jeton-d-essai", "https://nuage.example/login/v2/poll")

    @Test fun `un coffre neuf est vide`() {
        assertNull(coffre().compte())
        assertNull(coffre().demande())
    }

    @Test fun `le compte se retrouve au lancement suivant`() {
        coffre().garderCompte(ident)
        assertEquals(ident, coffre().compte())
    }

    @Test fun `rien n est ecrit en clair`() {
        val coffre = coffre()
        coffre.garderCompte(ident)
        coffre.garderDemande(demande, heure + 1000)
        val ecrit = prefs.all.values.joinToString(" ")
        assertTrue(ecrit.isNotEmpty())
        for (secret in listOf(ident.motDePasse, ident.utilisateur, "nuage.example", demande.jeton)) {
            assertFalse(secret in ecrit)
        }
    }

    @Test fun `un compte illisible vaut pas de compte`() {
        coffre().garderCompte(ident)
        prefs.edit().putString("compte", "n'importe quoi").commit()
        assertNull(coffre().compte())
        prefs.edit().putString("compte", "chiffré:" + "pas du json".reversed()).commit()
        assertNull(coffre().compte())
        prefs.edit().putString("compte", "chiffré:" + "{\"serveur\":\"https://nuage.example\"}".reversed()).commit()
        assertNull(coffre().compte())
    }

    @Test fun `la demande de connexion se retrouve tant qu elle n a pas expire`() {
        coffre().garderDemande(demande, heure + 1000)
        assertEquals(demande to heure + 1000, coffre().demande())
        heure += 1000
        assertNull(coffre().demande())
        // Une demande expirée est oubliée pour de bon.
        heure -= 1000
        assertNull(coffre().demande())
    }

    @Test fun `oublier la demande garde le compte`() {
        val coffre = coffre()
        coffre.garderCompte(ident)
        coffre.garderDemande(demande, heure + 1000)
        coffre.oublierDemande()
        assertNull(coffre().demande())
        assertEquals(ident, coffre().compte())
    }

    @Test fun `tout oublier`() {
        val coffre = coffre()
        coffre.garderCompte(ident)
        coffre.garderDemande(demande, heure + 1000)
        coffre.toutOublier()
        assertNull(coffre.compte())
        assertNull(coffre.demande())
        assertTrue(prefs.all.isEmpty())
    }

    @Test fun `si le telephone ne sait pas chiffrer rien n est ecrit et le compte reste le temps de la session`() {
        chiffre.enPanne = true
        val coffre = coffre()
        coffre.garderCompte(ident)
        assertEquals(ident, coffre.compte())
        assertTrue(prefs.all.isEmpty())
        assertNull(coffre().compte())
    }

    @Test fun `le vrai chiffrement absent ne fait pas planter`() {
        // Sans téléphone, Android Keystore n'existe pas : le coffre doit rester utilisable, sans rien écrire en clair.
        val vrai = Coffre(contexte)
        vrai.garderCompte(ident)
        assertEquals(ident, vrai.compte())
        assertFalse(prefs.all.values.any { ident.motDePasse in it.toString() })
    }
}
