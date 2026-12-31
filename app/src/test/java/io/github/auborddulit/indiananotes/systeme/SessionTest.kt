package io.github.auborddulit.indiananotes.systeme

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.auborddulit.indiananotes.donnees.Base
import io.github.auborddulit.indiananotes.donnees.Reglages
import io.github.auborddulit.indiananotes.notes.Etat
import io.github.auborddulit.indiananotes.sync.Avis
import io.github.auborddulit.indiananotes.sync.ErreurSync
import io.github.auborddulit.indiananotes.sync.FauxServeur
import io.github.auborddulit.kit.ErreurConnexion
import io.github.auborddulit.kit.EtatConnexion
import io.github.auborddulit.kit.nextcloud.Coffre
import io.github.auborddulit.kit.nextcloud.Http
import io.github.auborddulit.kit.nextcloud.Identifiants
import io.github.auborddulit.kit.nextcloud.RangementPrefs
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** La session contre le faux serveur Nextcloud des essais de synchronisation. Toutes les données sont inventées. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SessionTest {

    private val contexte: Context = ApplicationProvider.getApplicationContext()
    private val serveur = FauxServeur()

    // Le faux serveur n'est pas fait pour plusieurs fils : une requête à la fois.
    private val http = Http { requete -> synchronized(serveur) { serveur.executer(requete) } }
    private fun <T> surServeur(action: FauxServeur.() -> T): T = synchronized(serveur) { serveur.action() }

    private val chiffre = ChiffreDEssai()
    private val prefsCoffre = contexte.getSharedPreferences("coffre", Context.MODE_PRIVATE)
    private fun coffre() = Coffre(RangementPrefs(prefsCoffre), chiffre)
    private val reseau = MutableStateFlow(EtatReseau(connecte = true, wifi = true))
    private lateinit var reglages: Reglages
    private val sessions = ArrayList<Pair<Session, Base>>()

    @Before fun preparer() {
        contexte.deleteDatabase("notes.db")
        reglages = Reglages(contexte)
    }

    @After fun arreter() {
        sessions.forEach { (session, base) -> session.arreter(); base.attendre(); base.close() }
    }

    private fun session(pauseChangement: Long = 60): Session {
        // Comme un nouveau lancement de l'app : la session précédente s'arrête, la base est relue.
        sessions.forEach { (session, base) -> session.arreter(); base.attendre(); base.close() }
        sessions.clear()
        val base = Base(contexte)
        val session = Session(
            contexte, reglages, coffre(), base, http, reseau,
            principal = Dispatchers.Unconfined, pauseSondage = 20, pauseChangement = pauseChangement,
        )
        sessions += session to base
        return session
    }

    private fun <T> StateFlow<T>.attendre(condition: (T) -> Boolean): T = runBlocking { withTimeout(10_000) { first(condition) } }

    private fun attendreQue(condition: () -> Boolean) {
        val limite = System.currentTimeMillis() + 10_000
        while (!condition()) {
            assertTrue("condition jamais remplie", System.currentTimeMillis() < limite)
            Thread.sleep(10)
        }
    }

    /** Une session déjà connectée, première synchronisation faite. */
    private fun connectee(pauseChangement: Long = 60): Session {
        coffre().garderCompte(Identifiants(serveur.base, serveur.utilisateur, serveur.motDePasse))
        val s = session(pauseChangement)
        s.synchro.attendre { it.derniereReussie > 0 && !it.enCours }
        return s
    }

    // ----- Connexion

    @Test fun `sans compte la session attend la connexion`() {
        val s = session()
        assertNull(s.compte.value)
        assertEquals(EtatConnexion.Saisie(), s.pilote.etat.value)
        assertTrue(s.depot.notes.value.isEmpty())
        assertEquals(EtatSynchro(), s.synchro.value)
        s.synchroniser()
        Thread.sleep(100)
        assertTrue(surServeur { requetes.isEmpty() })
    }

    @Test fun `la connexion va jusqu aux notes`() {
        surServeur { ajouter("Courses\n- [ ] pain", categorie = "Perso") }
        val s = session()
        s.pilote.demarrer("nuage.example")
        assertEquals(EtatConnexion.Attente("nuage.example"), s.pilote.etat.attendre { it is EtatConnexion.Attente })
        // La page s'ouvre une seule fois dans le navigateur ; « Rouvrir la page » la retrouve.
        assertEquals("https://nuage.example/login/v2/flow/page-d-essai", s.pilote.pageAOuvrir.attendre { it != null })
        s.pilote.pageOuverte()
        assertNull(s.pilote.pageAOuvrir.value)
        assertEquals("https://nuage.example/login/v2/flow/page-d-essai", s.pilote.page)
        assertNull(s.compte.value)

        surServeur { connexionAccordee = true }
        val compte = s.compte.attendre { it != null }!!
        assertEquals(Compte("https://nuage.example", "camille"), compte)
        assertEquals("nuage.example", compte.hote)
        s.pilote.etat.attendre { it == EtatConnexion.Saisie() }
        // La première synchronisation part toute seule.
        s.depot.notes.attendre { it.size == 1 }
        assertEquals("Courses", s.depot.notes.value.single().titre)
        s.synchro.attendre { it.derniereReussie > 0 && !it.enCours && it.erreur == null }
        // Le compte est gardé pour le lancement suivant.
        assertEquals(Identifiants(serveur.base, serveur.utilisateur, serveur.motDePasse), coffre().compte())
        assertNull(coffre().demande())
    }

    @Test fun `une adresse impossible est refusee sans appeler le reseau`() {
        val s = session()
        s.pilote.demarrer("   ")
        assertEquals(EtatConnexion.Saisie(ErreurConnexion.INTROUVABLE), s.pilote.etat.value)
        assertTrue(surServeur { requetes.isEmpty() })
        s.pilote.annuler()
        assertEquals(EtatConnexion.Saisie(), s.pilote.etat.value)
    }

    @Test fun `un serveur injoignable ou qui n est pas un Nextcloud`() {
        val s = session()
        surServeur { panne = true }
        s.pilote.demarrer("nuage.example")
        assertEquals(EtatConnexion.Saisie(ErreurConnexion.INTROUVABLE), s.pilote.etat.attendre { (it as? EtatConnexion.Saisie)?.erreur != null })
        surServeur { panne = false }
        s.pilote.demarrer("autre.example")
        assertEquals(EtatConnexion.Saisie(ErreurConnexion.PAS_NEXTCLOUD), s.pilote.etat.attendre { it == EtatConnexion.Saisie(ErreurConnexion.PAS_NEXTCLOUD) })
        assertNull(s.compte.value)
    }

    @Test fun `un serveur sans l app Notes est refuse et le mot de passe d application retire`() {
        surServeur { appNotes = false; connexionAccordee = true }
        val s = session()
        s.pilote.demarrer("https://nuage.example")
        assertEquals(EtatConnexion.Saisie(ErreurConnexion.APP_ABSENTE), s.pilote.etat.attendre { (it as? EtatConnexion.Saisie)?.erreur != null })
        assertNull(s.compte.value)
        assertNull(coffre().compte())
        assertTrue(surServeur { motDePasseRetire })
    }

    @Test fun `une app Notes trop ancienne est refusee`() {
        surServeur { versionsApi = listOf("0.2"); connexionAccordee = true }
        val s = session()
        s.pilote.demarrer("https://nuage.example")
        assertEquals(EtatConnexion.Saisie(ErreurConnexion.APP_ABSENTE), s.pilote.etat.attendre { (it as? EtatConnexion.Saisie)?.erreur != null })
        assertNull(s.compte.value)
    }

    @Test fun `un compte enregistre avant le kit reste connecte et garde ses notes`() {
        surServeur { ajouter("Déjà là") }
        connectee()
        // Ce qu'écrivait la version d'avant : un seul compte, sous le nom « compte ».
        val ancien = JSONObject().put("serveur", serveur.base).put("utilisateur", serveur.utilisateur).put("motDePasse", serveur.motDePasse)
        prefsCoffre.edit().clear().putString("compte", chiffre.chiffrer(ancien.toString())).commit()
        reseau.value = EtatReseau(connecte = false, wifi = false)
        val s = session()
        assertEquals(Compte("https://nuage.example", "camille"), s.compte.value)
        assertEquals(listOf("Déjà là"), s.depot.notes.value.map { it.titre })
        assertEquals(EtatConnexion.Saisie(), s.pilote.etat.value)
        // Et la synchronisation marche avec ce compte.
        surServeur { ajouter("Arrivée depuis") }
        reseau.value = EtatReseau(connecte = true, wifi = true)
        s.depot.notes.attendre { it.size == 2 }
    }

    @Test fun `une reconnexion qui echoue garde le compte et les notes`() {
        surServeur { ajouter("Déjà là") }
        val s = connectee()
        surServeur { panne = true }
        s.pilote.demarrer("https://nuage.example")
        assertEquals(EtatConnexion.Saisie(ErreurConnexion.INTROUVABLE), s.pilote.etat.attendre { (it as? EtatConnexion.Saisie)?.erreur != null })
        s.pilote.annuler()
        assertEquals(EtatConnexion.Saisie(), s.pilote.etat.value)
        assertNotNull(s.compte.value)
        assertEquals(1, s.depot.notes.value.size)
        assertNotNull(coffre().compte())
    }

    @Test fun `annuler la connexion arrete les questions au serveur`() {
        val s = session()
        s.pilote.demarrer("nuage.example")
        s.pilote.etat.attendre { it is EtatConnexion.Attente }
        s.pilote.annuler()
        assertEquals(EtatConnexion.Saisie(), s.pilote.etat.value)
        assertNull(coffre().demande())
        Thread.sleep(100)
        val avant = surServeur { requetes.size }
        Thread.sleep(150)
        assertEquals(avant, surServeur { requetes.size })
        surServeur { connexionAccordee = true }
        Thread.sleep(150)
        assertNull(s.compte.value)
    }

    @Test fun `une connexion commencee reprend apres la fermeture de l app`() {
        val premiere = session()
        premiere.pilote.demarrer("nuage.example")
        premiere.pilote.etat.attendre { it is EtatConnexion.Attente }
        // L'app est fermée pendant que l'utilisateur est dans le navigateur, puis rouverte.
        val seconde = session()
        assertEquals(EtatConnexion.Attente("nuage.example"), seconde.pilote.etat.value)
        assertNull("le navigateur ne se rouvre pas tout seul", seconde.pilote.pageAOuvrir.value)
        surServeur { connexionAccordee = true }
        assertNotNull(seconde.compte.attendre { it != null })
    }

    // ----- Synchronisation

    @Test fun `au lancement les notes sont relues puis synchronisees`() {
        surServeur { ajouter("Première note") }
        connectee()
        surServeur { ajouter("Seconde note") }
        reseau.value = EtatReseau(connecte = false, wifi = false)
        val s = session()
        // Tout de suite, même sans réseau : ce qui était dans le téléphone.
        assertEquals(Compte("https://nuage.example", "camille"), s.compte.value)
        assertEquals(listOf("Première note"), s.depot.notes.value.map { it.titre })
        s.synchro.attendre { it.erreur == ErreurSync.HORS_LIGNE }
        assertTrue(s.synchro.value.derniereReussie > 0)
        // Puis, avec le réseau, ce qui a changé sur le serveur.
        reseau.value = EtatReseau(connecte = true, wifi = true)
        s.depot.notes.attendre { it.size == 2 }
    }

    @Test fun `un changement part au serveur un peu apres`() {
        val s = connectee()
        val note = s.depot.creer("Idées\npour le potager")
        attendreQue { surServeur { notes.values.any { it.contenu == "Idées\npour le potager" } } }
        s.depot.notes.attendre { liste -> liste.single { it.id == note.id }.etat == Etat.PROPRE }
        assertEquals(0, s.depot.enAttente())
    }

    @Test fun `plusieurs changements rapproches partent ensemble`() {
        val s = connectee(pauseChangement = 300)
        val avant = surServeur { compter("POST", "/notes") + compter("PUT") }
        val note = s.depot.creer("un")
        repeat(5) { s.depot.changerContenu(note.id, "un$it"); Thread.sleep(20) }
        s.depot.notes.attendre { liste -> liste.single().etat == Etat.PROPRE }
        // Une seule création, avec le dernier texte : rien n'est parti à chaque frappe.
        assertEquals(1, surServeur { compter("POST", "/notes") + compter("PUT") } - avant)
        assertEquals("un4", surServeur { notes.values.single().contenu })
    }

    @Test fun `sans reseau rien ne part puis tout part au retour du reseau`() {
        val s = connectee()
        reseau.value = EtatReseau(connecte = false, wifi = false)
        val avant = surServeur { requetes.size }
        val note = s.depot.creer("écrite hors ligne")
        s.synchroniser()
        s.synchro.attendre { it.erreur == ErreurSync.HORS_LIGNE && !it.enCours }
        Thread.sleep(200)
        assertEquals(avant, surServeur { requetes.size })
        assertEquals(Etat.MODIFIEE, s.depot.note(note.id)!!.etat)

        reseau.value = EtatReseau(connecte = true, wifi = false)
        s.depot.notes.attendre { liste -> liste.single().etat == Etat.PROPRE }
        s.synchro.attendre { it.erreur == null && !it.enCours }
        assertEquals("écrite hors ligne", surServeur { notes.values.single().contenu })
    }

    @Test fun `seulement en Wi-Fi rien ne part sans Wi-Fi`() {
        val s = connectee()
        reseau.value = EtatReseau(connecte = true, wifi = false)
        reglages.changer { it.copy(wifiSeulement = true) }
        s.synchro.attendre { it.attenteWifi }
        val avant = surServeur { requetes.size }
        s.depot.creer("en attente du Wi-Fi")
        s.synchroniser()
        Thread.sleep(250)
        assertEquals(avant, surServeur { requetes.size })
        assertTrue(s.synchro.value.attenteWifi)
        assertNull(s.synchro.value.erreur)

        reseau.value = EtatReseau(connecte = true, wifi = true)
        s.depot.notes.attendre { liste -> liste.single().etat == Etat.PROPRE }
        assertFalse(s.synchro.attendre { !it.enCours && !it.attenteWifi }.attenteWifi)
    }

    @Test fun `decocher seulement en Wi-Fi fait partir ce qui attendait`() {
        reglages.changer { it.copy(wifiSeulement = true) }
        reseau.value = EtatReseau(connecte = true, wifi = false)
        coffre().garderCompte(Identifiants(serveur.base, serveur.utilisateur, serveur.motDePasse))
        val s = session()
        assertTrue(s.synchro.value.attenteWifi)
        s.depot.creer("patiente")
        Thread.sleep(200)
        assertTrue(surServeur { requetes.isEmpty() })
        reglages.changer { it.copy(wifiSeulement = false) }
        s.depot.notes.attendre { liste -> liste.single().etat == Etat.PROPRE }
    }

    @Test fun `une panne du serveur se voit et ne perd rien`() {
        val s = connectee()
        surServeur { codeForce = 503 }
        val note = s.depot.creer("gardée malgré la panne")
        s.synchro.attendre { it.erreur == ErreurSync.MAINTENANCE && !it.enCours }
        assertEquals(Etat.MODIFIEE, s.depot.note(note.id)!!.etat)
        surServeur { codeForce = null }
        s.synchroniser()
        s.synchro.attendre { it.erreur == null && !it.enCours }
        assertEquals(Etat.PROPRE, s.depot.note(note.id)!!.etat)
    }

    @Test fun `un mot de passe d application retire garde le compte et les notes`() {
        surServeur { ajouter("Déjà là") }
        val s = connectee()
        surServeur { motDePasseRetire = true }
        val note = s.depot.creer("pas encore envoyée")
        s.synchro.attendre { it.erreur == ErreurSync.REFUSE && !it.enCours }
        assertNotNull(s.compte.value)
        assertEquals(2, s.depot.notes.value.size)

        // Se reconnecter au même compte garde les notes, y compris celle qui attendait.
        surServeur { motDePasseRetire = false }
        s.pilote.demarrer("https://nuage.example")
        s.pilote.etat.attendre { it is EtatConnexion.Attente }
        surServeur { connexionAccordee = true }
        s.synchro.attendre { it.erreur == null && !it.enCours && s.depot.enAttente() == 0 }
        assertEquals(2, s.depot.notes.value.size)
        assertEquals(Etat.PROPRE, s.depot.note(note.id)!!.etat)
        assertEquals(2, surServeur { notes.size })
    }

    @Test fun `se connecter a un autre compte ne melange pas les notes`() {
        surServeur { ajouter("Note de Camille") }
        connectee()
        // Le compte gardé devient illisible (clé perdue) : au lancement suivant, il faut se reconnecter.
        prefsCoffre.edit().putString("comptes", "illisible").commit()
        val s = session()
        assertNull(s.compte.value)
        assertTrue(s.depot.notes.value.isEmpty())
        surServeur { notes.clear(); ajouter("Note du nouveau compte") }
        s.pilote.demarrer("nuage.example")
        s.pilote.etat.attendre { it is EtatConnexion.Attente }
        surServeur { connexionAccordee = true }
        s.synchro.attendre { it.derniereReussie > 0 && !it.enCours }
        assertEquals(listOf("Note du nouveau compte"), s.depot.notes.value.map { it.titre })
        assertEquals(listOf("Note du nouveau compte"), session().depot.notes.value.map { it.titre })
    }

    @Test fun `une note changee des deux cotes donne un avis`() {
        val id = surServeur { ajouter("Liste\nd'origine") }
        val s = connectee()
        val note = s.depot.notes.value.single()
        surServeur { avancer(); changerAilleurs(id, contenu = "Liste\nchangée ailleurs") }
        s.depot.changerContenu(note.id, "Liste\nchangée ici")
        val avis = s.avis.attendre { it.isNotEmpty() }
        assertTrue(avis.single() is Avis.DeuxVersions)
        s.synchro.attendre { !it.enCours && s.depot.enAttente() == 0 }
        // Rien n'est perdu : les deux textes sont dans le téléphone.
        assertEquals(setOf("Liste\nchangée ici", "Liste\nchangée ailleurs"), s.depot.notes.value.map { it.contenu }.toSet())
        s.avisLus(avis)
        assertTrue(s.avis.value.isEmpty())
    }

    @Test fun `une panne du serveur se dit et la synchronisation suivante repart`() {
        val s = connectee()
        surServeur { panne = true }
        s.synchroniser()
        s.synchro.attendre { it.erreur == ErreurSync.HORS_LIGNE && !it.enCours }
        surServeur { panne = false; ajouter("Arrivée pendant la panne") }
        s.synchroniser()
        s.depot.notes.attendre { it.size == 1 }
        s.synchro.attendre { it.erreur == null && !it.enCours }
    }

    @Test fun `une suppression dont le bandeau n a pas eu le temps de partir est confirmee au lancement suivant`() {
        val id = surServeur { ajouter("À supprimer") }
        val s = connectee()
        reseau.value = EtatReseau(connecte = false, wifi = false)
        s.depot.supprimerEnAttente(listOf(s.depot.notes.value.single().id))
        reseau.value = EtatReseau(connecte = true, wifi = true)
        val relancee = session()
        attendreQue { surServeur { id !in notes } }
        relancee.depot.notes.attendre { it.isEmpty() }
    }

    // ----- Déconnexion

    @Test fun `se deconnecter efface les notes et le compte mais garde les reglages`() {
        surServeur { ajouter("Une note") }
        reglages.changer { it.copy(vueListe = true, couleurs = mapOf("Perso" to io.github.auborddulit.kit.Accent.ABRICOT)) }
        val s = connectee()
        s.depot.creer("jamais envoyée")
        val fini = CountDownLatch(1)
        s.deconnecter { fini.countDown() }
        assertTrue(fini.await(10, TimeUnit.SECONDS))
        assertNull(s.compte.value)
        assertTrue(s.depot.notes.value.isEmpty())
        assertEquals(EtatSynchro(), s.synchro.value)
        assertTrue(s.avis.value.isEmpty())
        assertNull(coffre().compte())
        assertTrue(prefsCoffre.all.isEmpty())
        attendreQue { surServeur { motDePasseRetire } }
        assertTrue(Reglages(contexte).valeurs.value.vueListe)
        assertEquals(1, Reglages(contexte).valeurs.value.couleurs.size)
        // Au lancement suivant : toujours rien.
        val relancee = session()
        assertNull(relancee.compte.value)
        assertTrue(relancee.depot.notes.value.isEmpty())
        // Et un changement fait après coup ne part nulle part.
        val avant = surServeur { requetes.size }
        relancee.depot.creer("après la déconnexion")
        Thread.sleep(200)
        assertEquals(avant, surServeur { requetes.size })
    }

    @Test fun `se deconnecter sans reseau efface quand meme le telephone`() {
        val s = connectee()
        surServeur { panne = true }
        val fini = CountDownLatch(1)
        s.deconnecter { fini.countDown() }
        assertTrue(fini.await(10, TimeUnit.SECONDS))
        assertNull(s.compte.value)
        assertFalse(surServeur { motDePasseRetire })
    }
}
