package io.github.auborddulit.indiananotes.sync

import java.io.IOException
import java.net.IDN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** L'adresse du serveur et la connexion par la page du serveur (« Login Flow v2 »). Données inventées. */
class ConnexionTest {

    private val serveur = FauxServeur()
    private val flux = FluxConnexion(serveur)
    private val ident = Identifiants(serveur.base, serveur.utilisateur, serveur.motDePasse)

    private fun fluxQuiRepond(code: Int, corps: String) = FluxConnexion { Reponse(code, emptyMap(), corps) }

    private fun genreDe(action: () -> Unit): GenreErreurConnexion? = try {
        action()
        fail("une ErreurConnexion était attendue")
        null
    } catch (e: ErreurConnexion) {
        e.genre
    }

    // ─────────────────────────────── L'adresse ───────────────────────────────

    @Test
    fun `une adresse sans https le recoit`() {
        assertEquals("https://nuage.example", Adresse.normaliser("nuage.example"))
        assertEquals("https://nuage.example:8443/nc", Adresse.normaliser("nuage.example:8443/nc"))
        assertEquals("https://localhost", Adresse.normaliser("localhost"))
    }

    @Test
    fun `les espaces, les majuscules du nom et les barres de fin sont enleves`() {
        assertEquals("https://nuage.example", Adresse.normaliser("  https://Nuage.Example/  "))
        assertEquals("https://nuage.example", Adresse.normaliser("HTTPS://NUAGE.EXAMPLE///"))
        assertEquals("https://nuage.example", Adresse.normaliser("nuage. example\n"))
        assertEquals("https://nuage.example", Adresse.normaliser("https://nuage.example:443"))
    }

    @Test
    fun `un sous-dossier est garde, avec ses majuscules`() {
        assertEquals("https://exemple.example/nextcloud", Adresse.normaliser("https://exemple.example/nextcloud/"))
        assertEquals("https://exemple.example/Mon/Nuage", Adresse.normaliser("exemple.example/Mon/Nuage"))
        assertEquals("https://exemple.example/apps/nuage", Adresse.normaliser("exemple.example/apps/nuage"))
    }

    @Test
    fun `une adresse copiee du navigateur perd ce qui suit index-php`() {
        assertEquals("https://nuage.example", Adresse.normaliser("https://nuage.example/index.php/apps/notes/"))
        assertEquals("https://nuage.example", Adresse.normaliser("https://nuage.example/index.php"))
        assertEquals("https://nuage.example/nextcloud", Adresse.normaliser("https://nuage.example/nextcloud/index.php/login?direct=1#haut"))
        assertEquals("https://nuage.example", Adresse.normaliser("nuage.example/?lang=fr"))
        assertEquals("https://nuage.example", Adresse.normaliser("nuage.example/remote.php/dav"))
    }

    @Test
    fun `une adresse qui n'est pas en https est refusee`() {
        assertNull(Adresse.normaliser("http://nuage.example"))
        assertNull(Adresse.normaliser("HTTP://nuage.example"))
        assertNull(Adresse.normaliser("ftp://nuage.example"))
        assertNull(Adresse.normaliser("file:///etc/hosts"))
    }

    @Test
    fun `une adresse sans nom de serveur ou illisible est refusee`() {
        for (saisie in listOf("", "   ", "https://", "https:///dossier", "/dossier", "https://nuage^.example", "https://camille:secret@nuage.example", "...")) {
            assertNull("« $saisie »", Adresse.normaliser(saisie))
        }
    }

    @Test
    fun `un nom de serveur avec des accents prend sa forme du reseau`() {
        assertEquals("https://" + IDN.toASCII("nuage.bibliothèque.example"), Adresse.normaliser("Nuage.Bibliothèque.example/"))
        assertEquals("https://" + IDN.toASCII("café.example") + ":8443/nc", Adresse.normaliser("café.example:8443/nc/index.php"))
    }

    @Test
    fun `une adresse deja mise en forme ne change plus`() {
        for (saisie in listOf("nuage.example", "https://Exemple.example/Nextcloud/index.php/apps/files", "café.example:8443/nc")) {
            val propre = Adresse.normaliser(saisie)!!
            assertEquals(propre, Adresse.normaliser(propre))
            assertFalse(propre.endsWith("/"))
        }
    }

    // ─────────────────────────────── La connexion ───────────────────────────────

    @Test
    fun `demarrer demande au serveur la page a ouvrir`() {
        val demande = flux.demarrer(serveur.base)

        assertEquals("https://nuage.example/login/v2/flow/page-d-essai", demande.urlPage)
        assertEquals(serveur.jeton, demande.jeton)
        assertEquals("https://nuage.example/login/v2/poll", demande.urlSondage)
        val requete = serveur.requetes.single()
        assertEquals("POST", requete.methode)
        assertEquals("https://nuage.example/index.php/login/v2", requete.url)
        assertFalse("la demande est anonyme", requete.entetes.containsKey("Authorization"))
    }

    @Test
    fun `sonder ne rend rien tant que la connexion n'est pas acceptee, puis les identifiants une seule fois`() {
        val demande = flux.demarrer(serveur.base)

        assertNull(flux.sonder(demande))
        assertNull(flux.sonder(demande))
        val requete = serveur.derniere("POST")
        assertEquals("https://nuage.example/login/v2/poll", requete.url)
        assertEquals("token=${serveur.jeton}", requete.corps)
        assertEquals("application/x-www-form-urlencoded", requete.typeCorps)

        serveur.connexionAccordee = true
        assertEquals(Identifiants("https://nuage.example", "camille", "mot-de-passe-d-essai"), flux.sonder(demande))
        assertNull(flux.sonder(demande))
    }

    @Test
    fun `le jeton est protege dans la requete de sondage`() {
        val recues = ArrayList<Requete>()
        val http = Http { requete ->
            recues += requete
            Reponse(404, emptyMap(), "")
        }

        FluxConnexion(http).sonder(DemandeConnexion("https://nuage.example/page", "a b&c=d/é+", "https://nuage.example/login/v2/poll"))

        assertEquals("token=a+b%26c%3Dd%2F%C3%A9%2B", recues.single().corps)
    }

    @Test
    fun `l'adresse rendue par le serveur est mise en forme`() {
        val reponse = """{"server":"https://Nuage.Example/nextcloud/","loginName":"camille","appPassword":"abc","futurChamp":1}"""

        val ident = fluxQuiRepond(200, reponse).sonder(DemandeConnexion("https://nuage.example/p", "j", "https://nuage.example/login/v2/poll"))

        assertEquals(Identifiants("https://nuage.example/nextcloud", "camille", "abc"), ident)
    }

    @Test
    fun `un serveur qui renvoie vers une adresse sans https n'est pas accepte`() {
        val pageEnClair = """{"poll":{"token":"j","endpoint":"https://nuage.example/login/v2/poll"},"login":"http://nuage.example/login/v2/flow/x"}"""
        val sondageEnClair = """{"poll":{"token":"j","endpoint":"http://nuage.example/login/v2/poll"},"login":"https://nuage.example/login/v2/flow/x"}"""
        val serveurEnClair = """{"server":"http://nuage.example","loginName":"camille","appPassword":"abc"}"""
        val demande = DemandeConnexion("https://nuage.example/p", "j", "https://nuage.example/login/v2/poll")

        assertEquals(GenreErreurConnexion.PAS_NEXTCLOUD, genreDe { fluxQuiRepond(200, pageEnClair).demarrer("https://nuage.example") })
        assertEquals(GenreErreurConnexion.PAS_NEXTCLOUD, genreDe { fluxQuiRepond(200, sondageEnClair).demarrer("https://nuage.example") })
        assertEquals(GenreErreurConnexion.PAS_NEXTCLOUD, genreDe { fluxQuiRepond(200, serveurEnClair).sonder(demande) })
        // Une adresse de sondage sans https n'est jamais appelée : le jeton ne part pas en clair.
        val appels = ArrayList<Requete>()
        val http = Http { requete ->
            appels += requete
            Reponse(404, emptyMap(), "")
        }
        assertEquals(
            GenreErreurConnexion.PAS_NEXTCLOUD,
            genreDe { FluxConnexion(http).sonder(DemandeConnexion("https://nuage.example/p", "j", "http://nuage.example/login/v2/poll")) },
        )
        assertTrue(appels.isEmpty())
    }

    @Test
    fun `un serveur qui ne repond pas comme Nextcloud est reconnu`() {
        val demande = DemandeConnexion("https://nuage.example/p", "j", "https://nuage.example/login/v2/poll")
        for ((code, corps) in listOf(
            200 to "<html>Bienvenue sur mon site</html>",
            200 to "",
            200 to "[]",
            200 to """{"poll":{"token":"j"},"login":"https://nuage.example/x"}""",
            200 to """{"poll":{"token":"","endpoint":"https://nuage.example/poll"},"login":"https://nuage.example/x"}""",
            404 to "",
            405 to "",
            500 to "",
        )) {
            assertEquals("$code $corps", GenreErreurConnexion.PAS_NEXTCLOUD, genreDe { fluxQuiRepond(code, corps).demarrer("https://nuage.example") })
        }
        for ((code, corps) in listOf(
            200 to "<html></html>",
            200 to """{"server":"https://nuage.example","loginName":"camille"}""",
            200 to """{"server":"https://nuage.example","loginName":"","appPassword":"abc"}""",
            200 to """{"loginName":"camille","appPassword":"abc"}""",
            500 to "",
        )) {
            assertEquals("$code $corps", GenreErreurConnexion.PAS_NEXTCLOUD, genreDe { fluxQuiRepond(code, corps).sonder(demande) })
        }
    }

    @Test
    fun `sans reseau, le serveur est dit introuvable`() {
        val demande = flux.demarrer(serveur.base)
        serveur.panne = true

        val erreur = try {
            flux.demarrer(serveur.base)
            null
        } catch (e: ErreurConnexion) {
            e
        }
        assertEquals(GenreErreurConnexion.INTROUVABLE, erreur!!.genre)
        assertTrue(erreur.cause is IOException)
        assertEquals(GenreErreurConnexion.INTROUVABLE, genreDe { flux.sonder(demande) })
        assertEquals(GenreErreurConnexion.INTROUVABLE, genreDe { flux.verifierNotes(ident) })
    }

    @Test
    fun `verifierNotes rend la plus haute version 1-x de l'API`() {
        assertEquals("1.3", flux.verifierNotes(ident))
        val requete = serveur.requetes.single()
        assertEquals("https://nuage.example/ocs/v2.php/cloud/capabilities?format=json", requete.url)
        assertEquals("true", requete.entetes["OCS-APIRequest"])
        assertEquals(authBasic("camille", "mot-de-passe-d-essai"), requete.entetes["Authorization"])

        serveur.versionsApi = listOf("0.2", "1.0", "1.10", "1.2", "2.0")
        assertEquals("1.10", flux.verifierNotes(ident))
        serveur.versionsApi = listOf("1")
        assertEquals("1.0", flux.verifierNotes(ident))
    }

    @Test
    fun `un Nextcloud sans l'app Notes, ou avec une app trop ancienne, est reconnu`() {
        serveur.appNotes = false
        assertEquals(GenreErreurConnexion.SANS_NOTES, genreDe { flux.verifierNotes(ident) })
        serveur.appNotes = true
        serveur.versionsApi = listOf("0.2")
        assertEquals(GenreErreurConnexion.SANS_NOTES, genreDe { flux.verifierNotes(ident) })
        serveur.versionsApi = emptyList()
        assertEquals(GenreErreurConnexion.SANS_NOTES, genreDe { flux.verifierNotes(ident) })
    }

    @Test
    fun `des identifiants refuses sont reconnus`() {
        val mauvais = Identifiants(serveur.base, "camille", "autre-mot-de-passe")

        assertEquals(GenreErreurConnexion.REFUSE, genreDe { flux.verifierNotes(mauvais) })
        assertEquals(GenreErreurConnexion.REFUSE, genreDe { fluxQuiRepond(403, "").verifierNotes(ident) })
    }

    @Test
    fun `des capacites illisibles ne sont pas celles d'un Nextcloud`() {
        for ((code, corps) in listOf(200 to "<html></html>", 200 to "{}", 200 to """{"ocs":{"data":[]}}""", 500 to "", 404 to "")) {
            assertEquals("$code $corps", GenreErreurConnexion.PAS_NEXTCLOUD, genreDe { fluxQuiRepond(code, corps).verifierNotes(ident) })
        }
    }

    @Test
    fun `revoquer retire le mot de passe d'application du serveur`() {
        flux.revoquer(ident)

        assertTrue(serveur.motDePasseRetire)
        val requete = serveur.requetes.single()
        assertEquals("DELETE", requete.methode)
        assertEquals("https://nuage.example/ocs/v2.php/core/apppassword", requete.url)
        assertEquals("true", requete.entetes["OCS-APIRequest"])
        assertEquals(GenreErreurConnexion.REFUSE, genreDe { flux.verifierNotes(ident) })
    }

    @Test
    fun `revoquer n'echoue jamais, meme sans reseau`() {
        serveur.panne = true
        flux.revoquer(ident)
        serveur.panne = false
        serveur.codeForce = 500
        flux.revoquer(ident)
        FluxConnexion { throw IllegalStateException("imprévu") }.revoquer(ident)
    }

    // ─────────────────────────────── Les secrets ───────────────────────────────

    @Test
    fun `le mot de passe et le jeton ne s'ecrivent jamais en clair`() {
        val ident = Identifiants("https://nuage.example", "camille", "secret-tres-secret")
        val demande = DemandeConnexion("https://nuage.example/login/v2/flow/secret-de-page", "jeton-secret", "https://nuage.example/login/v2/poll")

        assertFalse(ident.toString().contains("secret"))
        assertTrue(ident.toString().contains("camille"))
        assertFalse("$ident".contains("secret"))
        assertFalse(demande.toString().contains("secret"))
        assertFalse(ErreurConnexion(GenreErreurConnexion.REFUSE).toString().contains("secret"))
    }
}
