package io.github.auborddulit.indiananotes.sync

import io.github.auborddulit.kit.nextcloud.Http
import io.github.auborddulit.kit.nextcloud.Reponse
import io.github.auborddulit.kit.nextcloud.Requete
import io.github.auborddulit.indiananotes.notes.AEnvoyer
import io.github.auborddulit.indiananotes.notes.Depot
import io.github.auborddulit.indiananotes.notes.Etat
import io.github.auborddulit.indiananotes.notes.Note
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les règles de la synchronisation, jouées contre un faux serveur en mémoire. Données inventées. */
class SynchronisationTest {

    private val serveur = FauxServeur()
    private val heure = { serveur.maintenant * 1000 }
    private val depot = Depot(titreDe = { it.lineSequence().first().removePrefix("# ").trim() }, horloge = heure)
    private val api = ApiNotes(serveur, serveur.base, serveur.utilisateur, serveur.motDePasse)
    private val sync = Synchronisation(depot, api, "(autre version)", heure)

    /** Une synchronisation, puis une minute passe. */
    private fun synchro(): Rapport = sync.synchroniser().also { serveur.avancer() }

    private fun locale(idServeur: Long): Note = depot.notes.value.single { it.idServeur == idServeur }

    private fun corps(requete: Requete): JsonObject = Json.parseToJsonElement(requete.corps!!) as JsonObject

    /** Une note présente des deux côtés, à jour. Rend la note du téléphone. */
    private fun noteAJour(contenu: String, categorie: String = "", favori: Boolean = false): Note {
        val id = serveur.ajouter(contenu, categorie = categorie, favori = favori)
        assertTrue(synchro().reussi)
        return locale(id)
    }

    // ─────────────────────────────── Recevoir ───────────────────────────────

    @Test
    fun `la premiere synchronisation recoit toutes les notes du serveur`() {
        val a = serveur.ajouter("Courses\nPain", categorie = "Maison", favori = true)
        val b = serveur.ajouter("Idées de cadeaux")

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertEquals(2, rapport.recues)
        assertEquals(0, rapport.envoyees)
        assertEquals(2, depot.notes.value.size)
        val note = locale(a)
        assertEquals("Courses\nPain", note.contenu)
        assertEquals("Courses", note.titre)
        assertEquals("Maison", note.categorie)
        assertTrue(note.favori)
        assertEquals(Etat.PROPRE, note.etat)
        assertEquals(0, note.aEnvoyer)
        assertEquals(serveur.empreinte(a), note.etag)
        assertEquals("Idées de cadeaux", locale(b).contenu)
    }

    @Test
    fun `une note changee ailleurs est mise a jour ici`() {
        val note = noteAJour("Courses\nPain")
        serveur.changerAilleurs(note.idServeur!!, contenu = "Courses\nPain\nBeurre", favori = true, categorie = "Maison")

        val rapport = synchro()

        assertEquals(1, rapport.recues)
        val recue = depot.note(note.id)!!
        assertEquals("Courses\nPain\nBeurre", recue.contenu)
        assertTrue(recue.favori)
        assertEquals("Maison", recue.categorie)
        assertEquals(Etat.PROPRE, recue.etat)
        assertEquals(serveur.empreinte(note.idServeur!!), recue.etag)
        assertEquals(1, depot.notes.value.size)
    }

    @Test
    fun `une note supprimee ailleurs disparait ici`() {
        val reste = noteAJour("Je reste")
        val partie = noteAJour("Je pars")
        serveur.supprimerAilleurs(partie.idServeur!!)

        assertTrue(synchro().reussi)

        assertNull(depot.note(partie.id))
        assertNotNull(depot.note(reste.id))
    }

    @Test
    fun `une note devenue en lecture seule ailleurs le devient ici`() {
        val note = noteAJour("Partagée avec moi")
        serveur.changerAilleurs(note.idServeur!!, lectureSeule = true)

        synchro()

        assertTrue(depot.note(note.id)!!.lectureSeule)
        assertNull("une note en lecture seule ne se change pas ici", depot.changerContenu(note.id, "autre chose"))
    }

    @Test
    fun `une note illisible sur le serveur n'est ni recue ni supprimee`() {
        val connue = noteAJour("Lisible pour l'instant")
        val inconnue = serveur.ajouter("Fichier abîmé")
        serveur.notes.getValue(inconnue).illisible = true
        serveur.notes.getValue(connue.idServeur!!).illisible = true
        serveur.notes.getValue(connue.idServeur!!).majLe = serveur.maintenant

        assertTrue(synchro().reussi)

        assertEquals(1, depot.notes.value.size)
        assertEquals("Lisible pour l'instant", depot.note(connue.id)!!.contenu)
    }

    @Test
    fun `quand rien n'a change, le serveur le dit et rien n'est recu`() {
        noteAJour("Toujours pareil")
        val avant = depot.notes.value

        // La liste est redemandée avec l'empreinte reçue, telle quelle (guillemets compris).
        var rapport = synchro()
        val empreinte = depot.suivi.value.etag!!
        assertTrue(empreinte.startsWith("\"") && empreinte.endsWith("\""))
        rapport = synchro()
        assertEquals(empreinte, serveur.derniere("GET").entetes["If-None-Match"])
        val synchroAvant = depot.suivi.value.derniereSynchro

        rapport = synchro()

        assertTrue(rapport.reussi)
        assertEquals(0, rapport.recues)
        assertEquals(avant, depot.notes.value)
        assertTrue("même sans changement, l'heure de la dernière synchronisation avance", depot.suivi.value.derniereSynchro > synchroAvant)
    }

    @Test
    fun `seules les notes changees depuis la derniere fois sont redemandees en entier`() {
        val a = noteAJour("Note A")
        val c = noteAJour("Note C")
        val heureDuServeur = depot.suivi.value.dernierModifie
        assertEquals("l'heure donnée par le serveur avec la dernière liste", serveur.maintenant - 60, heureDuServeur)
        val b = serveur.ajouter("Note B")

        var rapport = synchro()

        assertTrue(serveur.derniere("GET").url.endsWith("/notes?pruneBefore=$heureDuServeur"))
        assertEquals(1, rapport.recues)
        assertEquals("Note B", locale(b).contenu)
        assertEquals("une note que le serveur ne redonne pas en entier ne bouge pas", a, depot.note(a.id))

        serveur.changerAilleurs(a.idServeur!!, contenu = "Note A, changée")
        rapport = synchro()

        assertTrue(serveur.derniere("GET").url.endsWith("/notes?pruneBefore=${heureDuServeur + 60}"))
        assertEquals(1, rapport.recues)
        assertEquals("Note A, changée", depot.note(a.id)!!.contenu)
        assertEquals(c, depot.note(c.id))
        assertEquals(3, depot.notes.value.size)
    }

    // ─────────────────────────────── Envoyer ───────────────────────────────

    @Test
    fun `une note creee ici arrive sur le serveur, sans doublon`() {
        val creee = depot.creer("# Voyage\nBillets de train", categorie = "Vacances", favori = true)

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertEquals(1, rapport.envoyees)
        assertEquals(0, rapport.recues)
        val note = depot.notes.value.single()
        assertEquals(creee.id, note.id)
        assertEquals(Etat.PROPRE, note.etat)
        assertEquals(0, note.aEnvoyer)
        val surServeur = serveur.notes.values.single()
        assertEquals(surServeur.id, note.idServeur)
        assertEquals(serveur.empreinte(surServeur.id), note.etag)
        assertEquals("# Voyage\nBillets de train", surServeur.contenu)
        assertEquals("Voyage", surServeur.titre)
        assertEquals("Vacances", surServeur.categorie)
        assertTrue(surServeur.favori)

        synchro()
        assertEquals("rien ne repart à la synchronisation suivante", 1, serveur.compter("POST", "/notes"))
        assertEquals(1, serveur.notes.size)
    }

    @Test
    fun `un texte change ici part avec l'empreinte connue, et seulement le texte`() {
        val note = noteAJour("Courses\nPain", categorie = "Maison", favori = true)
        val empreinte = note.etag!!
        depot.changerContenu(note.id, "Liste\nPain\nLait")

        val rapport = synchro()

        assertEquals(1, rapport.envoyees)
        val envoi = serveur.derniere("PUT")
        assertEquals("\"$empreinte\"", envoi.entetes["If-Match"])
        assertEquals(setOf("content", "title", "modified"), corps(envoi).keys)
        val surServeur = serveur.notes.getValue(note.idServeur!!)
        assertEquals("Liste\nPain\nLait", surServeur.contenu)
        assertEquals("Liste", surServeur.titre)
        assertEquals("Maison", surServeur.categorie)
        assertTrue(surServeur.favori)
        val apres = depot.note(note.id)!!
        assertEquals(Etat.PROPRE, apres.etat)
        assertEquals(0, apres.aEnvoyer)
        assertNull(apres.contenuDeBase)
        assertEquals(serveur.empreinte(note.idServeur!!), apres.etag)
        assertNotEquals(empreinte, apres.etag)

        synchro()
        assertEquals("rien ne repart à la synchronisation suivante", 1, serveur.compter("PUT"))
    }

    @Test
    fun `un favori change ici part seul`() {
        val note = noteAJour("Courses")
        depot.changerFavori(listOf(note.id), true)

        synchro()

        assertEquals(setOf("favorite"), corps(serveur.derniere("PUT")).keys)
        assertTrue(serveur.notes.getValue(note.idServeur!!).favori)
        assertEquals(Etat.PROPRE, depot.note(note.id)!!.etat)
    }

    @Test
    fun `une categorie changee ici part seule`() {
        val note = noteAJour("Courses")
        depot.changerCategorie(listOf(note.id), "Maison")

        synchro()

        assertEquals(setOf("category"), corps(serveur.derniere("PUT")).keys)
        assertEquals("Maison", serveur.notes.getValue(note.idServeur!!).categorie)
        assertEquals(Etat.PROPRE, depot.note(note.id)!!.etat)
    }

    @Test
    fun `sur un serveur sans empreinte par note, le changement part sans condition`() {
        serveur.avecEmpreintes = false
        val note = noteAJour("Courses")
        assertNull(note.etag)
        depot.changerContenu(note.id, "Courses\nPain")

        assertTrue(synchro().reussi)

        assertNull(serveur.derniere("PUT").entetes["If-Match"])
        assertEquals("Courses\nPain", serveur.notes.getValue(note.idServeur!!).contenu)
        assertEquals(Etat.PROPRE, depot.note(note.id)!!.etat)
    }

    @Test
    fun `l'envoi se fait avant la reception`() {
        val note = noteAJour("Courses")
        depot.changerContenu(note.id, "Courses\nPain")
        serveur.requetes.clear()

        synchro()

        assertEquals(listOf("PUT", "GET"), serveur.requetes.map { it.methode })
    }

    // ─────────────────────────────── Supprimer ───────────────────────────────

    @Test
    fun `une note supprimee ici est supprimee sur le serveur`() {
        val note = noteAJour("À jeter")
        depot.supprimerEnAttente(listOf(note.id))
        depot.confirmerSuppression(listOf(note.id))

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertEquals(1, rapport.envoyees)
        assertTrue(rapport.avis.isEmpty())
        assertTrue(serveur.notes.isEmpty())
        assertTrue(depot.notes.value.isEmpty())
    }

    @Test
    fun `tant que le bandeau Annuler est la, rien n'est supprime sur le serveur`() {
        val note = noteAJour("Peut-être à garder")
        depot.supprimerEnAttente(listOf(note.id))

        synchro()

        assertEquals(0, serveur.compter("DELETE"))
        assertEquals(1, serveur.notes.size)
        assertEquals(Etat.SUPPRESSION_EN_ATTENTE, depot.note(note.id)!!.etat)

        depot.annulerSuppression(listOf(note.id))
        synchro()
        assertEquals(Etat.PROPRE, depot.note(note.id)!!.etat)
        assertEquals(1, serveur.notes.size)
    }

    @Test
    fun `une note jamais envoyee puis supprimee ne touche pas le serveur`() {
        val note = depot.creer("Brouillon")
        depot.supprimerEnAttente(listOf(note.id))
        depot.confirmerSuppression(listOf(note.id))

        assertTrue(synchro().reussi)

        assertEquals(0, serveur.compter("POST"))
        assertEquals(0, serveur.compter("DELETE"))
        assertTrue(depot.notes.value.isEmpty())
    }

    @Test
    fun `une note supprimee ici et ailleurs disparait sans erreur`() {
        val note = noteAJour("Supprimée partout")
        depot.supprimerEnAttente(listOf(note.id))
        depot.confirmerSuppression(listOf(note.id))
        serveur.supprimerAilleurs(note.idServeur!!)

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertTrue(rapport.avis.isEmpty())
        assertTrue(depot.notes.value.isEmpty())
    }

    @Test
    fun `une note supprimee ici mais changee ailleurs revient, avec un avis`() {
        val note = noteAJour("Projet\nÉtape 1")
        depot.supprimerEnAttente(listOf(note.id))
        depot.confirmerSuppression(listOf(note.id))
        serveur.changerAilleurs(note.idServeur!!, contenu = "Projet\nÉtape 1\nÉtape 2")

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertEquals(listOf<Avis>(Avis.SuppressionAnnulee("Projet")), rapport.avis)
        assertEquals(0, serveur.compter("DELETE"))
        assertEquals("Projet\nÉtape 1\nÉtape 2", serveur.notes.getValue(note.idServeur!!).contenu)
        val revenue = depot.note(note.id)!!
        assertEquals(Etat.PROPRE, revenue.etat)
        assertTrue(revenue.visible)
        assertEquals("Projet\nÉtape 1\nÉtape 2", revenue.contenu)
    }

    @Test
    fun `une note en lecture seule supprimee ici revient, avec un avis`() {
        val id = serveur.ajouter("Partagée avec moi", lectureSeule = true)
        synchro()
        val note = locale(id)
        depot.supprimerEnAttente(listOf(note.id))
        depot.confirmerSuppression(listOf(note.id))

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertEquals(listOf<Avis>(Avis.SuppressionAnnulee("Partagée avec moi")), rapport.avis)
        assertEquals(1, serveur.notes.size)
        assertEquals(Etat.PROPRE, depot.note(note.id)!!.etat)
    }

    @Test
    fun `une note au fichier occupe sera supprimee a la synchronisation suivante`() {
        val note = noteAJour("Occupée")
        serveur.notes.getValue(note.idServeur!!).verrouillee = true
        depot.supprimerEnAttente(listOf(note.id))
        depot.confirmerSuppression(listOf(note.id))

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertTrue(rapport.avis.isEmpty())
        assertEquals(Etat.SUPPRIMEE, depot.note(note.id)!!.etat)
        assertEquals(1, serveur.notes.size)

        serveur.notes.getValue(note.idServeur!!).verrouillee = false
        synchro()
        assertTrue(serveur.notes.isEmpty())
        assertTrue(depot.notes.value.isEmpty())
    }

    @Test
    fun `une note changee ici et supprimee ailleurs est recreee sur le serveur`() {
        val note = noteAJour("Journal\nLundi", categorie = "Perso", favori = true)
        depot.changerContenu(note.id, "Journal\nLundi\nMardi")
        serveur.supprimerAilleurs(note.idServeur!!)

        val rapport = synchro()

        assertTrue(rapport.reussi)
        val surServeur = serveur.notes.values.single()
        assertNotEquals(note.idServeur, surServeur.id)
        assertEquals("Journal\nLundi\nMardi", surServeur.contenu)
        assertEquals("Perso", surServeur.categorie)
        assertTrue(surServeur.favori)
        val apres = depot.notes.value.single()
        assertEquals(note.id, apres.id)
        assertEquals(surServeur.id, apres.idServeur)
        assertEquals(Etat.PROPRE, apres.etat)
    }

    @Test
    fun `une note en attente de suppression ici et supprimee ailleurs ne revient pas`() {
        val note = noteAJour("Presque partie")
        depot.supprimerEnAttente(listOf(note.id))
        serveur.supprimerAilleurs(note.idServeur!!)

        synchro()
        assertEquals("on n'y touche pas tant que l'utilisateur peut annuler", Etat.SUPPRESSION_EN_ATTENTE, depot.note(note.id)!!.etat)

        depot.confirmerSuppression(listOf(note.id))
        assertTrue(synchro().reussi)
        assertTrue(depot.notes.value.isEmpty())
        assertTrue(serveur.notes.isEmpty())
    }

    // ───────────────────── Changée ici et ailleurs ─────────────────────

    @Test
    fun `texte change des deux cotes - la note garde le texte d'ici, l'autre va dans une copie`() {
        val note = noteAJour("Courses\nPain", categorie = "Maison", favori = true)
        depot.changerContenu(note.id, "Courses\nPain\nLait")
        serveur.changerAilleurs(note.idServeur!!, contenu = "Courses\nPain\nFromage")

        val rapport = synchro()

        assertTrue(rapport.reussi)
        val avis = rapport.avis.single() as Avis.DeuxVersions
        assertEquals("Courses", avis.titre)
        assertEquals(note.id, avis.idNote)

        val gardee = depot.note(note.id)!!
        assertEquals("Courses\nPain\nLait", gardee.contenu)
        assertEquals(Etat.PROPRE, gardee.etat)
        assertEquals("Courses\nPain\nLait", serveur.notes.getValue(note.idServeur!!).contenu)

        val copie = depot.note(avis.idCopie)!!
        assertEquals("Courses\nPain\nFromage", copie.contenu)
        assertEquals("Courses (autre version)", copie.titre)
        assertEquals("Maison", copie.categorie)
        assertFalse(copie.favori)
        // La copie part dans la même synchronisation : elle se retrouve sur les autres appareils.
        assertEquals(Etat.PROPRE, copie.etat)
        val copieSurServeur = serveur.notes.getValue(copie.idServeur!!)
        assertEquals("Courses\nPain\nFromage", copieSurServeur.contenu)
        assertEquals("Courses (autre version)", copieSurServeur.titre)
        assertEquals(2, serveur.notes.size)
        assertEquals(2, depot.notes.value.size)
    }

    /** Une note changée des deux côtés, synchronisée : la note garde « Lait », la copie porte « Fromage ». */
    private fun deuxVersions(): Avis.DeuxVersions {
        val note = noteAJour("Courses\nPain")
        depot.changerContenu(note.id, "Courses\nPain\nLait")
        serveur.changerAilleurs(note.idServeur!!, contenu = "Courses\nPain\nFromage")
        return synchro().avis.single() as Avis.DeuxVersions
    }

    @Test
    fun `garder celle du telephone - la copie disparait du telephone et du serveur`() {
        val avis = deuxVersions()

        assertTrue(depot.garderVersionDuTelephone(avis.idCopie))
        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertTrue(rapport.avis.isEmpty())
        assertEquals("Courses\nPain\nLait", serveur.notes.values.single().contenu)
        assertEquals("Courses\nPain\nLait", depot.notes.value.single().contenu)
        assertEquals(avis.idNote, depot.notes.value.single().id)
    }

    @Test
    fun `garder celle du serveur - la note reprend ce texte partout et la copie disparait`() {
        val avis = deuxVersions()

        assertTrue(depot.garderVersionDuServeur(avis.idNote, avis.idCopie))
        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertTrue(rapport.avis.isEmpty())
        val seule = depot.notes.value.single()
        assertEquals(avis.idNote, seule.id)
        assertEquals("Courses\nPain\nFromage", seule.contenu)
        assertEquals(Etat.PROPRE, seule.etat)
        assertEquals("Courses\nPain\nFromage", serveur.notes.values.single().contenu)
        assertEquals("Courses", serveur.notes.values.single().titre)
    }

    @Test
    fun `sans reponse, les deux versions restent des deux cotes`() {
        deuxVersions()

        assertTrue(synchro().reussi)

        assertEquals(setOf("Courses\nPain\nLait", "Courses\nPain\nFromage"), depot.notes.value.map { it.contenu }.toSet())
        assertEquals(setOf("Courses\nPain\nLait", "Courses\nPain\nFromage"), serveur.notes.values.map { it.contenu }.toSet())
    }

    @Test
    fun `une copie refusee pendant que son envoi est en route est quand meme retiree du serveur`() {
        val note = noteAJour("Courses\nPain")
        depot.changerContenu(note.id, "Courses\nPain\nLait")
        serveur.changerAilleurs(note.idServeur!!, contenu = "Courses\nPain\nFromage")
        // La réponse « garder celle du téléphone » tombe juste quand la copie part au serveur.
        serveur.pendant = { requete ->
            if (requete.methode == "POST") depot.notes.value.firstOrNull { it.titre.endsWith("(autre version)") }?.let { depot.garderVersionDuTelephone(it.id) }
        }

        assertTrue(synchro().reussi)
        serveur.pendant = null
        assertTrue(synchro().reussi)

        assertEquals("Courses\nPain\nLait", serveur.notes.values.single().contenu)
        assertEquals("Courses\nPain\nLait", depot.notes.value.single().contenu)
    }

    @Test
    fun `texte change ici, favori et categorie changes ailleurs - tout est garde, sans copie`() {
        val note = noteAJour("Courses\nPain")
        depot.changerContenu(note.id, "Courses\nPain\nLait")
        serveur.changerAilleurs(note.idServeur!!, favori = true, categorie = "Maison")

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertTrue(rapport.avis.isEmpty())
        val apres = depot.notes.value.single()
        assertEquals("Courses\nPain\nLait", apres.contenu)
        assertTrue(apres.favori)
        assertEquals("Maison", apres.categorie)
        assertEquals(Etat.PROPRE, apres.etat)
        val surServeur = serveur.notes.values.single()
        assertEquals("Courses\nPain\nLait", surServeur.contenu)
        assertTrue(surServeur.favori)
        assertEquals("Maison", surServeur.categorie)
    }

    @Test
    fun `favori change ici, texte change ailleurs - tout est garde, sans copie`() {
        val note = noteAJour("Courses\nPain")
        depot.changerFavori(listOf(note.id), true)
        serveur.changerAilleurs(note.idServeur!!, contenu = "Courses\nPain\nFromage")

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertTrue(rapport.avis.isEmpty())
        val apres = depot.notes.value.single()
        assertEquals("Courses\nPain\nFromage", apres.contenu)
        assertTrue(apres.favori)
        assertEquals(Etat.PROPRE, apres.etat)
        val surServeur = serveur.notes.values.single()
        assertEquals("Courses\nPain\nFromage", surServeur.contenu)
        assertTrue(surServeur.favori)
        // Le second envoi ne porte que le favori : il ne peut pas abîmer le texte du serveur.
        assertEquals(setOf("favorite"), corps(serveur.derniere("PUT")).keys)
    }

    @Test
    fun `le meme texte des deux cotes ne fait ni copie ni envoi`() {
        val note = noteAJour("Courses\nPain")
        depot.changerContenu(note.id, "Courses\nPain\nLait")
        serveur.changerAilleurs(note.idServeur!!, contenu = "Courses\nPain\nLait")

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertTrue(rapport.avis.isEmpty())
        assertEquals(1, serveur.compter("PUT"))
        assertEquals(Etat.PROPRE, depot.notes.value.single().etat)
        assertEquals(1, serveur.notes.size)
    }

    @Test
    fun `categorie changee des deux cotes - celle d'ici gagne, sans copie`() {
        val note = noteAJour("Courses", categorie = "Maison")
        depot.changerCategorie(listOf(note.id), "Semaine")
        serveur.changerAilleurs(note.idServeur!!, categorie = "Divers")

        val rapport = synchro()

        assertTrue(rapport.avis.isEmpty())
        assertEquals("Semaine", depot.notes.value.single().categorie)
        assertEquals("Semaine", serveur.notes.values.single().categorie)
        assertEquals(Etat.PROPRE, depot.notes.value.single().etat)
    }

    @Test
    fun `si le serveur tombe apres la mise a l'abri, les deux versions sont deja dans le telephone`() {
        val note = noteAJour("Courses\nPain")
        depot.changerContenu(note.id, "Courses\nPain\nLait")
        serveur.changerAilleurs(note.idServeur!!, contenu = "Courses\nPain\nFromage")
        // Le premier envoi est refusé (changée ailleurs), le second tombe sur un serveur en maintenance.
        var envois = 0
        serveur.codeForce = 503
        serveur.codeForceSi = { it.methode == "PUT" && ++envois > 1 }

        val rapport = sync.synchroniser()

        assertEquals(ErreurSync.MAINTENANCE, rapport.erreur)
        val avis = rapport.avis.single() as Avis.DeuxVersions
        assertEquals("Courses\nPain\nFromage", depot.note(avis.idCopie)!!.contenu)
        assertEquals("Courses\nPain\nLait", depot.note(note.id)!!.contenu)
        assertEquals(Etat.MODIFIEE, depot.note(note.id)!!.etat)
        assertEquals("le serveur n'a rien perdu non plus", "Courses\nPain\nFromage", serveur.notes.getValue(note.idServeur!!).contenu)

        // Le serveur revient : tout part, sans seconde copie.
        serveur.codeForce = null
        serveur.avancer()
        val suite = synchro()
        assertTrue(suite.reussi)
        assertTrue(suite.avis.isEmpty())
        assertEquals("Courses\nPain\nLait", serveur.notes.getValue(note.idServeur!!).contenu)
        assertEquals(2, serveur.notes.size)
        assertEquals(2, depot.notes.value.size)
        assertTrue(depot.notes.value.all { it.etat == Etat.PROPRE })
    }

    // ───────────────────────── Lecture seule, fichier occupé ─────────────────────────

    @Test
    fun `texte change ici sur une note devenue en lecture seule - il part dans une copie`() {
        val note = noteAJour("Recette\nFarine", categorie = "Cuisine")
        depot.changerContenu(note.id, "Recette\nFarine\nSucre")
        serveur.changerAilleurs(note.idServeur!!, lectureSeule = true)

        val rapport = synchro()

        assertTrue(rapport.reussi)
        val avis = rapport.avis.single() as Avis.CopieLectureSeule
        assertEquals("Recette", avis.titre)
        val origine = depot.note(note.id)!!
        assertEquals("Recette\nFarine", origine.contenu)
        assertTrue(origine.lectureSeule)
        assertEquals(Etat.PROPRE, origine.etat)
        assertEquals("Recette\nFarine", serveur.notes.getValue(note.idServeur!!).contenu)
        val copie = depot.note(avis.idCopie)!!
        assertEquals("Recette\nFarine\nSucre", copie.contenu)
        assertEquals("Recette (autre version)", copie.titre)
        assertEquals("Cuisine", copie.categorie)
        assertFalse(copie.lectureSeule)
        assertEquals(Etat.PROPRE, copie.etat)
        assertEquals("Recette\nFarine\nSucre", serveur.notes.getValue(copie.idServeur!!).contenu)
    }

    @Test
    fun `lecture seule et changee ailleurs en meme temps - le texte d'ici part quand meme dans une copie`() {
        val note = noteAJour("Recette\nFarine")
        depot.changerContenu(note.id, "Recette\nFarine\nSucre")
        serveur.changerAilleurs(note.idServeur!!, favori = true, lectureSeule = true)

        val rapport = synchro()

        assertTrue(rapport.reussi)
        val avis = rapport.avis.single() as Avis.CopieLectureSeule
        assertEquals("Recette\nFarine\nSucre", depot.note(avis.idCopie)!!.contenu)
        val origine = depot.note(note.id)!!
        assertEquals("Recette\nFarine", origine.contenu)
        assertTrue(origine.favori)
        assertTrue(origine.lectureSeule)
        assertEquals(Etat.PROPRE, origine.etat)
    }

    @Test
    fun `un fichier occupe sur le serveur n'est pas une erreur - l'envoi attend`() {
        val note = noteAJour("Courses")
        serveur.notes.getValue(note.idServeur!!).verrouillee = true
        depot.changerContenu(note.id, "Courses\nPain")

        val rapport = synchro()

        assertTrue(rapport.reussi)
        assertEquals(0, rapport.envoyees)
        val enAttente = depot.note(note.id)!!
        assertEquals(Etat.MODIFIEE, enAttente.etat)
        assertEquals("Courses\nPain", enAttente.contenu)
        assertEquals("Courses", serveur.notes.getValue(note.idServeur!!).contenu)

        serveur.notes.getValue(note.idServeur!!).verrouillee = false
        assertEquals(1, synchro().envoyees)
        assertEquals("Courses\nPain", serveur.notes.getValue(note.idServeur!!).contenu)
        assertEquals(Etat.PROPRE, depot.note(note.id)!!.etat)
    }

    // ───────────────────── Pendant la synchronisation ─────────────────────

    @Test
    fun `ce qui est tape pendant l'envoi n'est pas ecrase et part a la synchronisation suivante`() {
        val note = noteAJour("Courses")
        depot.changerContenu(note.id, "Courses\nPain")
        serveur.pendant = { requete ->
            if (requete.methode == "PUT") {
                serveur.pendant = null
                depot.changerContenu(note.id, "Courses\nPain\nLait")
            }
        }

        val rapport = synchro()

        assertTrue(rapport.reussi)
        val apres = depot.note(note.id)!!
        assertEquals("Courses\nPain\nLait", apres.contenu)
        assertEquals(Etat.MODIFIEE, apres.etat)
        assertEquals(AEnvoyer.CONTENU, apres.aEnvoyer)
        assertEquals("le texte que le serveur connaît maintenant", "Courses\nPain", apres.contenuDeBase)
        assertEquals(serveur.empreinte(note.idServeur!!), apres.etag)
        assertEquals("Courses\nPain", serveur.notes.getValue(note.idServeur!!).contenu)

        val suite = synchro()
        assertTrue(suite.avis.isEmpty())
        assertEquals("Courses\nPain\nLait", serveur.notes.getValue(note.idServeur!!).contenu)
        assertEquals(Etat.PROPRE, depot.note(note.id)!!.etat)
        assertEquals(1, depot.notes.value.size)
    }

    @Test
    fun `ce qui est tape pendant la creation ne cree pas de doublon`() {
        val note = depot.creer("Voyage")
        serveur.pendant = { requete ->
            if (requete.methode == "POST") {
                serveur.pendant = null
                depot.changerContenu(note.id, "Voyage\nBillets")
            }
        }

        synchro()

        val apres = depot.note(note.id)!!
        assertNotNull(apres.idServeur)
        assertEquals(Etat.MODIFIEE, apres.etat)
        assertEquals("Voyage\nBillets", apres.contenu)
        assertEquals("Voyage", apres.contenuDeBase)

        synchro()
        assertEquals(1, serveur.compter("POST", "/notes"))
        assertEquals("Voyage\nBillets", serveur.notes.values.single().contenu)
        assertEquals(Etat.PROPRE, depot.notes.value.single().etat)
    }

    @Test
    fun `une note supprimee pendant sa creation ne reste pas sur le serveur`() {
        val note = depot.creer("Éphémère")
        serveur.pendant = { requete ->
            if (requete.methode == "POST") {
                serveur.pendant = null
                depot.supprimerEnAttente(listOf(note.id))
                depot.confirmerSuppression(listOf(note.id))
            }
        }

        synchro()
        assertEquals(Etat.SUPPRIMEE, depot.note(note.id)!!.etat)
        assertNotNull(depot.note(note.id)!!.idServeur)

        assertTrue(synchro().reussi)
        assertTrue(serveur.notes.isEmpty())
        assertTrue(depot.notes.value.isEmpty())
    }

    @Test
    fun `une note changee ici pendant la reception n'est pas ecrasee par la version du serveur`() {
        val note = noteAJour("Courses")
        serveur.changerAilleurs(note.idServeur!!, contenu = "Courses\nFromage")
        serveur.pendant = { requete ->
            if (requete.methode == "GET") {
                serveur.pendant = null
                depot.changerContenu(note.id, "Courses\nLait")
            }
        }

        synchro()

        val apres = depot.note(note.id)!!
        assertEquals("Courses\nLait", apres.contenu)
        assertEquals(Etat.MODIFIEE, apres.etat)

        // À la synchronisation suivante, le serveur refuse l'envoi et les deux textes sont gardés.
        val suite = synchro()
        val avis = suite.avis.single() as Avis.DeuxVersions
        assertEquals("Courses\nLait", depot.note(note.id)!!.contenu)
        assertEquals("Courses\nFromage", depot.note(avis.idCopie)!!.contenu)
    }

    // ─────────────────────────────── Erreurs ───────────────────────────────

    @Test
    fun `sans reseau, rien n'est perdu et la synchronisation le dit`() {
        val note = noteAJour("Courses")
        val synchroAvant = depot.suivi.value.derniereSynchro
        depot.changerContenu(note.id, "Courses\nPain")
        val nouvelle = depot.creer("Nouvelle note")
        serveur.panne = true

        val rapport = synchro()

        assertEquals(ErreurSync.HORS_LIGNE, rapport.erreur)
        assertFalse(rapport.reussi)
        assertEquals(Etat.MODIFIEE, depot.note(note.id)!!.etat)
        assertEquals("Courses\nPain", depot.note(note.id)!!.contenu)
        assertEquals(Etat.MODIFIEE, depot.note(nouvelle.id)!!.etat)
        assertEquals(synchroAvant, depot.suivi.value.derniereSynchro)

        serveur.panne = false
        assertTrue(synchro().reussi)
        assertEquals("Courses\nPain", serveur.notes.getValue(note.idServeur!!).contenu)
        assertEquals(2, serveur.notes.size)
        assertTrue(depot.notes.value.all { it.etat == Etat.PROPRE })
    }

    @Test
    fun `chaque refus du serveur a son erreur`() {
        noteAJour("Courses")
        fun erreurPour(code: Int): ErreurSync? {
            serveur.codeForce = code
            return synchro().erreur.also { serveur.codeForce = null }
        }
        assertEquals(ErreurSync.REFUSE, erreurPour(401))
        assertEquals(ErreurSync.MAINTENANCE, erreurPour(503))
        assertEquals(ErreurSync.STOCKAGE_PLEIN, erreurPour(507))
        assertEquals(ErreurSync.SERVEUR, erreurPour(500))
        assertEquals(ErreurSync.SERVEUR, erreurPour(403))
        assertNull(synchro().erreur)
    }

    @Test
    fun `un mot de passe d'application retire est un refus`() {
        noteAJour("Courses")
        serveur.motDePasseRetire = true

        assertEquals(ErreurSync.REFUSE, synchro().erreur)
    }

    @Test
    fun `l'app Notes retiree du serveur est dite, et les notes restent dans le telephone`() {
        val note = noteAJour("Courses")
        serveur.appNotes = false

        val rapport = synchro()

        assertEquals(ErreurSync.NOTES_ABSENTES, rapport.erreur)
        assertEquals("Courses", depot.note(note.id)!!.contenu)
    }

    @Test
    fun `une reponse qui n'est pas celle de Notes est une erreur du serveur, pas un plantage`() {
        val note = noteAJour("Courses")
        val menteur = Http { Reponse(200, emptyMap(), "<html>Portail du réseau de la gare</html>") }
        val autre = Synchronisation(depot, ApiNotes(menteur, serveur.base, "camille", "x"), "(autre version)", heure)

        val rapport = autre.synchroniser()

        assertEquals(ErreurSync.SERVEUR, rapport.erreur)
        assertEquals("Courses", depot.note(note.id)!!.contenu)
    }

    @Test
    fun `apres une erreur a l'envoi, rien n'est recu et l'envoi reprend la fois suivante`() {
        val note = noteAJour("Courses")
        val autre = serveur.ajouter("Arrivée entre-temps")
        depot.changerContenu(note.id, "Courses\nPain")
        serveur.codeForce = 507
        serveur.codeForceSi = { it.methode == "PUT" }
        serveur.requetes.clear()

        val rapport = synchro()

        assertEquals(ErreurSync.STOCKAGE_PLEIN, rapport.erreur)
        assertEquals(0, serveur.compter("GET"))
        assertEquals(1, depot.notes.value.size)
        assertEquals(Etat.MODIFIEE, depot.note(note.id)!!.etat)

        serveur.codeForce = null
        assertTrue(synchro().reussi)
        assertEquals("Courses\nPain", serveur.notes.getValue(note.idServeur!!).contenu)
        assertEquals("Arrivée entre-temps", locale(autre).contenu)
    }

    // ─────────────────────────────── Au caractère près ───────────────────────────────

    @Test
    fun `le texte fait l'aller-retour sans changer d'un caractere`() {
        val texte = "# Titre\r\n\r\n- [ ] case\tavec tabulation  \n* puce « guillemets » \\ \"droits\" \u00e9 \u0065\u0301 🙂\n\n\n```\ncode <b>&amp;</b>\n```\n   "
        val note = depot.creer(texte)

        synchro()

        val surServeur = serveur.notes.values.single()
        assertEquals(texte, surServeur.contenu)
        assertEquals(texte, depot.note(note.id)!!.contenu)

        val ailleurs = "Autre\u2028ligne\u00a0insécable\u200b\n\tfin sans saut de ligne"
        serveur.changerAilleurs(surServeur.id, contenu = ailleurs)
        synchro()
        assertEquals(ailleurs, depot.note(note.id)!!.contenu)
    }
}
