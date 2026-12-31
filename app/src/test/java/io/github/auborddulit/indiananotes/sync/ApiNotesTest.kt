package io.github.auborddulit.indiananotes.sync

import io.github.auborddulit.kit.nextcloud.HttpJava
import io.github.auborddulit.kit.nextcloud.Reponse
import io.github.auborddulit.kit.nextcloud.Requete
import io.github.auborddulit.kit.nextcloud.authBasic
import java.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Les requêtes vers l'app serveur Notes et la lecture de ses réponses. Données inventées. */
class ApiNotesTest {

    private val serveur = FauxServeur()
    private val api = ApiNotes(serveur, serveur.base, serveur.utilisateur, serveur.motDePasse)

    /** Une API branchée sur une réponse écrite à la main. */
    private fun apiQuiRepond(code: Int, corps: String, entetes: Map<String, String> = emptyMap()) =
        ApiNotes({ Reponse(code, entetes, corps) }, "https://nuage.example", "camille", "x")

    private fun codeDe(action: () -> Unit): Int = try {
        action()
        fail("une ErreurServeur était attendue")
        0
    } catch (e: ErreurServeur) {
        e.code
    }

    @Test
    fun `chaque requete va a la bonne adresse, avec les identifiants`() {
        api.lister(0, null)

        val requete = serveur.requetes.single()
        assertEquals("GET", requete.methode)
        assertEquals("https://nuage.example/index.php/apps/notes/api/v1/notes?pruneBefore=0", requete.url)
        assertEquals(authBasic("camille", "mot-de-passe-d-essai"), requete.entetes["Authorization"])
        assertEquals("application/json", requete.entetes["Accept"])
        assertNull(requete.entetes["If-None-Match"])
        assertNull(requete.corps)
    }

    @Test
    fun `la liste rend les notes, leurs numeros, l'empreinte et l'heure du serveur`() {
        val a = serveur.ajouter("Courses\nPain", categorie = "Maison", favori = true)
        val b = serveur.ajouter("Partagée", lectureSeule = true)

        val liste = api.lister(0, null) as ListeNotes.Recue

        assertEquals(setOf(a, b), liste.tousLesIds)
        assertEquals(
            NoteServeur(a, serveur.empreinte(a), false, "Courses", "Maison", "Courses\nPain", true, serveur.maintenant),
            liste.completes.first { it.id == a },
        )
        assertTrue(liste.completes.first { it.id == b }.lectureSeule)
        assertEquals(serveur.maintenant, liste.dernierModifie)
        assertTrue(liste.etag!!.startsWith("\""))
    }

    @Test
    fun `une note inchangee n'est rendue que par son numero`() {
        val ancienne = serveur.ajouter("Ancienne")
        serveur.avancer(100)
        val recente = serveur.ajouter("Récente")

        val liste = api.lister(serveur.maintenant - 10, null) as ListeNotes.Recue

        assertEquals(setOf(ancienne, recente), liste.tousLesIds)
        assertEquals(listOf(recente), liste.completes.map { it.id })
    }

    @Test
    fun `avec la meme empreinte, le serveur repond que rien n'a change`() {
        serveur.ajouter("Courses")
        val premiere = api.lister(0, null) as ListeNotes.Recue

        assertTrue(api.lister(0, premiere.etag) is ListeNotes.Inchangee)
        assertEquals(premiere.etag, serveur.derniere("GET").entetes["If-None-Match"])

        serveur.ajouter("Une de plus")
        assertTrue(api.lister(0, premiere.etag) is ListeNotes.Recue)
    }

    @Test
    fun `une liste est lue meme avec des champs inconnus, absents ou une note illisible`() {
        val corps = """[
            {"id": 1, "modified": 1800000000, "title": "Complète", "category": "", "content": "Complète", "favorite": false,
             "etag": "abc", "readonly": false, "shared": true, "futurChamp": {"a": [1, 2]}},
            {"id": 2},
            {"id": 3, "modified": 1800000001, "title": "Abîmée", "content": "message d'erreur", "error": true, "errorType": "Exception"},
            {"id": 4, "modified": 1800000002},
            {"titre": "sans numéro"},
            "n'importe quoi"
        ]"""
        val api = apiQuiRepond(200, corps, mapOf("etag" to "\"e1\"", "last-modified" to "Thu, 15 Jan 2026 08:30:00 GMT"))

        val liste = api.lister(0, null) as ListeNotes.Recue

        assertEquals(setOf(1L, 2L, 3L, 4L), liste.tousLesIds)
        assertEquals(listOf(1L, 4L), liste.completes.map { it.id })
        assertEquals(NoteServeur(1, "abc", false, "Complète", "", "Complète", false, 1800000000), liste.completes[0])
        assertEquals(NoteServeur(4, null, false, "", "", "", false, 1800000002), liste.completes[1])
        assertEquals("\"e1\"", liste.etag)
        assertEquals(1768465800L, liste.dernierModifie)
    }

    @Test
    fun `sans heure du serveur lisible, l'heure rendue est zero`() {
        assertEquals(0L, (apiQuiRepond(200, "[]").lister(0, null) as ListeNotes.Recue).dernierModifie)
        assertEquals(0L, (apiQuiRepond(200, "[]", mapOf("last-modified" to "hier")).lister(0, null) as ListeNotes.Recue).dernierModifie)
        assertNull((apiQuiRepond(200, "[]").lister(0, null) as ListeNotes.Recue).etag)
    }

    @Test
    fun `lire rend la note, ou rien si elle n'existe plus`() {
        val id = serveur.ajouter("Courses")

        assertEquals("Courses", api.lire(id)!!.contenu)
        assertEquals(serveur.empreinte(id), api.lire(id)!!.etag)
        assertNull(api.lire(9999))
    }

    @Test
    fun `creer envoie tous les champs et rend la note du serveur`() {
        val creee = api.creer("Voyage", "# Voyage\nBillets", "Vacances", true, 1_799_999_000)

        val envoye = Json.parseToJsonElement(serveur.derniere("POST").corps!!) as JsonObject
        assertEquals(setOf("title", "content", "category", "favorite", "modified"), envoye.keys)
        assertEquals("application/json; charset=utf-8", serveur.derniere("POST").typeCorps)
        val surServeur = serveur.notes.getValue(creee.id)
        assertEquals("# Voyage\nBillets", surServeur.contenu)
        assertEquals("Voyage", surServeur.titre)
        assertEquals("Vacances", surServeur.categorie)
        assertTrue(surServeur.favori)
        assertEquals(1_799_999_000, surServeur.modifie)
        assertEquals(serveur.empreinte(creee.id), creee.etag)
    }

    @Test
    fun `modifier n'envoie que les champs donnes, avec l'empreinte entre guillemets`() {
        val id = serveur.ajouter("Courses", categorie = "Maison")
        val empreinte = serveur.empreinte(id)

        val resultat = api.modifier(id, empreinte, Champs(favori = true))

        assertTrue((resultat as ResultatEnvoi.Ok).note.favori)
        val requete = serveur.derniere("PUT")
        assertEquals("\"$empreinte\"", requete.entetes["If-Match"])
        assertEquals("""{"favorite":true}""", requete.corps)
        assertEquals("Courses", serveur.notes.getValue(id).contenu)
        assertEquals("Maison", serveur.notes.getValue(id).categorie)
    }

    @Test
    fun `modifier sans empreinte n'envoie pas de condition`() {
        val id = serveur.ajouter("Courses")

        api.modifier(id, null, Champs(contenu = "Courses\nPain"))

        assertFalse(serveur.derniere("PUT").entetes.containsKey("If-Match"))
        assertEquals("Courses\nPain", serveur.notes.getValue(id).contenu)
    }

    @Test
    fun `modifier une note changee ailleurs est refuse et rend la version du serveur`() {
        val id = serveur.ajouter("Courses")
        val empreinte = serveur.empreinte(id)
        serveur.changerAilleurs(id, contenu = "Courses\nFromage")

        val resultat = api.modifier(id, empreinte, Champs(contenu = "Courses\nLait"))

        val conflit = resultat as ResultatEnvoi.Conflit
        assertEquals("Courses\nFromage", conflit.serveur.contenu)
        assertEquals(serveur.empreinte(id), conflit.serveur.etag)
        assertEquals("rien n'a été écrit", "Courses\nFromage", serveur.notes.getValue(id).contenu)
    }

    @Test
    fun `modifier dit quand la note est absente, en lecture seule ou occupee`() {
        val lectureSeule = serveur.ajouter("Partagée", lectureSeule = true)
        val occupee = serveur.ajouter("Occupée")
        serveur.notes.getValue(occupee).verrouillee = true

        assertTrue(api.modifier(9999, null, Champs(contenu = "x")) is ResultatEnvoi.Absente)
        assertTrue(api.modifier(lectureSeule, null, Champs(contenu = "x")) is ResultatEnvoi.LectureSeule)
        assertTrue(api.modifier(occupee, null, Champs(contenu = "x")) is ResultatEnvoi.Verrouillee)
        assertTrue("un favori se change même en lecture seule", api.modifier(lectureSeule, null, Champs(favori = true)) is ResultatEnvoi.Ok)
    }

    @Test
    fun `supprimer dit si la note n'est plus sur le serveur`() {
        val id = serveur.ajouter("À jeter")
        val lectureSeule = serveur.ajouter("Partagée", lectureSeule = true)
        val occupee = serveur.ajouter("Occupée")
        serveur.notes.getValue(occupee).verrouillee = true

        assertTrue(api.supprimer(id))
        assertTrue("déjà supprimée : c'est fait", api.supprimer(id))
        assertFalse(api.supprimer(lectureSeule))
        assertFalse(api.supprimer(occupee))
        assertEquals(setOf(lectureSeule, occupee), serveur.notes.keys)
    }

    @Test
    fun `un code inattendu leve une erreur qui le porte`() {
        val id = serveur.ajouter("Courses")
        serveur.codeForce = 507
        assertEquals(507, codeDe { api.creer("t", "c", "", false, 0) })
        assertEquals(507, codeDe { api.modifier(id, null, Champs(contenu = "x")) })
        serveur.codeForce = 503
        assertEquals(503, codeDe { api.lister(0, null) })
        assertEquals(503, codeDe { api.lire(id) })
        assertEquals(503, codeDe { api.supprimer(id) })
        serveur.codeForce = 401
        assertEquals(401, codeDe { api.lister(0, null) })
        serveur.codeForce = 404
        assertEquals("404 sur la liste : l'app Notes n'est pas là", 404, codeDe { api.lister(0, null) })
        serveur.codeForce = 403
        assertEquals(403, codeDe { api.lire(id) })
    }

    @Test
    fun `une reponse illisible est une erreur du serveur, une panne reste une panne`() {
        assertEquals(200, codeDe { apiQuiRepond(200, "<html>Connexion au Wi-Fi</html>").lister(0, null) })
        assertEquals(200, codeDe { apiQuiRepond(200, """{"message":"pas une liste"}""").lister(0, null) })
        assertEquals(200, codeDe { apiQuiRepond(200, "").lire(1) })
        assertEquals(200, codeDe { apiQuiRepond(200, "[]").creer("t", "c", "", false, 0) })

        serveur.panne = true
        try {
            api.lister(0, null)
            fail("une IOException était attendue")
        } catch (e: ErreurServeur) {
            fail("une panne de réseau n'est pas une réponse du serveur")
        } catch (e: IOException) {
            // attendu
        }
    }

    @Test
    fun `le texte passe sans changer d'un caractere, dans les deux sens`() {
        val texte = "Ligne « un »\r\n\tdeux \\ \"trois\" \u00e9 \u0065\u0301 🙂 \u2028 </script> \u0000 fin  "

        val creee = api.creer("Titre", texte, "Catégorie/Sous-catégorie", false, 1)

        assertEquals(texte, serveur.notes.getValue(creee.id).contenu)
        assertEquals(texte, creee.contenu)
        assertEquals(texte, api.lire(creee.id)!!.contenu)
        assertEquals("Catégorie/Sous-catégorie", api.lire(creee.id)!!.categorie)
    }

    @Test
    fun `l'en-tete d'identification est celui que le serveur attend`() {
        // « Aladdin:open sesame », l'exemple de la norme (RFC 7617).
        assertEquals("Basic QWxhZGRpbjpvcGVuIHNlc2FtZQ==", authBasic("Aladdin", "open sesame"))
        assertEquals("Basic w6lsw6hhOnDDonNzZQ==", authBasic("élèa", "pâsse"))
    }

    @Test
    fun `une adresse qui n'est pas en https est refusee avant tout envoi`() {
        val http = HttpJava("Indiana Notes (essai)")
        for (adresse in listOf("http://nuage.example/index.php", "ftp://nuage.example", "nuage.example", "file:///etc/hosts", "")) {
            try {
                http.executer(Requete("GET", adresse, mapOf("Authorization" to "Basic secret")))
                fail("« $adresse » aurait dû être refusée")
            } catch (e: IOException) {
                // attendu : aucune connexion n'est ouverte
            }
        }
    }

    @Test
    fun `les en-tetes d'une reponse se lisent sans souci de majuscules`() {
        val reponse = Reponse(200, mapOf("etag" to "\"abc\""), "")

        assertEquals("\"abc\"", reponse.entete("ETag"))
        assertEquals("\"abc\"", reponse.entete("etag"))
        assertNull(reponse.entete("Last-Modified"))
    }
}
