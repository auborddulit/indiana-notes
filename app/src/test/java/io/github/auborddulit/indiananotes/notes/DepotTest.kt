package io.github.auborddulit.indiananotes.notes

import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les notes du téléphone et ce que l'app peut leur faire. Données inventées. */
class DepotTest {

    /** Retient tout ce qui est demandé au rangement, dans l'ordre. */
    private class Journal : Persistance {
        val lignes = ArrayList<String>()
        override fun ecrire(note: Note) { lignes += "ecrire ${note.id} rev${note.rev} ${note.etat}" }
        override fun effacer(id: Long) { lignes += "effacer $id" }
        override fun ecrireSuivi(suivi: Suivi) { lignes += "suivi ${suivi.etag} ${suivi.dernierModifie} ${suivi.derniereSynchro}" }
        override fun toutEffacer() { lignes += "tout effacer" }
    }

    private var maintenant = 1_800_000_000_000L
    private val journal = Journal()
    private val titre = { contenu: String -> contenu.lineSequence().first().removePrefix("# ").trim() }

    private fun depot(vararg initiales: Note, suivi: Suivi = Suivi()) =
        Depot(initiales.toList(), suivi, journal, titre) { maintenant }

    /** Une note à jour, connue du serveur. */
    private fun propre(id: Long, contenu: String = "Note $id", categorie: String = "", favori: Boolean = false, lectureSeule: Boolean = false) =
        Note(id, idServeur = 100 + id, titre = titre(contenu), categorie = categorie, contenu = contenu, favori = favori, modifie = 1_700_000_000, etag = "e$id", lectureSeule = lectureSeule)

    // ─────────────────────────────── Créer ───────────────────────────────

    @Test
    fun `une note creee est a envoyer en entier`() {
        val depot = depot()

        val note = depot.creer("# Voyage\nBillets", categorie = "Vacances", favori = true)

        assertEquals(
            Note(id = 1, titre = "Voyage", categorie = "Vacances", contenu = "# Voyage\nBillets", favori = true, modifie = 1_800_000_000, etat = Etat.MODIFIEE, aEnvoyer = 7),
            note,
        )
        assertNull(note.idServeur)
        assertNull(note.contenuDeBase)
        assertEquals(listOf(note), depot.notes.value)
        assertSame(note, depot.note(1))
        assertEquals(listOf("ecrire 1 rev0 MODIFIEE"), journal.lignes)
    }

    @Test
    fun `un numero ne sert jamais deux fois`() {
        val depot = depot(propre(3), propre(7))

        assertEquals(8, depot.creer("a").id)
        assertEquals(9, depot.creer("b").id)
        depot.retirer(9)
        assertEquals(10, depot.creer("c").id)
        assertEquals(11, depot.inserer(propre(2)).id)
        depot.toutEffacer()
        assertEquals(12, depot.creer("d").id)
    }

    @Test
    fun `mille notes creees en meme temps ont mille numeros`() {
        val depot = depot()
        val depart = CountDownLatch(1)
        val fils = (1..4).map {
            thread {
                depart.await()
                repeat(250) { depot.creer("note") }
            }
        }
        depart.countDown()
        fils.forEach { it.join() }

        assertEquals(1000, depot.notes.value.map { it.id }.toSet().size)
        assertEquals(1000, journal.lignes.toSet().size)
    }

    // ─────────────────────────────── Changer le texte ───────────────────────────────

    @Test
    fun `changer le texte marque la note et refait son titre`() {
        val depot = depot(propre(1, "Courses\nPain", categorie = "Maison", favori = true))
        maintenant += 5_000

        val note = depot.changerContenu(1, "Liste\nPain\nLait")!!

        assertEquals("Liste\nPain\nLait", note.contenu)
        assertEquals("Liste", note.titre)
        assertEquals(1_800_000_005, note.modifie)
        assertEquals(Etat.MODIFIEE, note.etat)
        assertEquals(AEnvoyer.CONTENU, note.aEnvoyer)
        assertEquals(1, note.rev)
        assertEquals("Maison", note.categorie)
        assertTrue(note.favori)
        assertEquals("e1", note.etag)
        assertEquals(note, depot.note(1))
        assertEquals(listOf("ecrire 1 rev1 MODIFIEE"), journal.lignes)
    }

    @Test
    fun `le texte connu du serveur est garde une seule fois, au premier changement`() {
        val depot = depot(propre(1, "Courses\nPain"))

        assertEquals("Courses\nPain", depot.changerContenu(1, "Courses\nPain\nLait")!!.contenuDeBase)
        assertEquals("Courses\nPain", depot.changerContenu(1, "Courses\nPain\nLait\nBeurre")!!.contenuDeBase)
        assertEquals("Courses\nPain", depot.changerContenu(1, "Tout autre chose")!!.contenuDeBase)
    }

    @Test
    fun `le texte connu du serveur est garde meme si le favori avait change avant`() {
        val depot = depot(propre(1, "Courses"))
        depot.changerFavori(listOf(1), true)

        val note = depot.changerContenu(1, "Courses\nPain")!!

        assertEquals("Courses", note.contenuDeBase)
        assertEquals(AEnvoyer.CONTENU or AEnvoyer.FAVORI, note.aEnvoyer)
    }

    @Test
    fun `une note jamais envoyee n'a pas de texte connu du serveur`() {
        val depot = depot()
        val note = depot.creer("Brouillon")

        assertNull(depot.changerContenu(note.id, "Brouillon\nsuite")!!.contenuDeBase)
    }

    @Test
    fun `le meme texte ne change rien`() {
        val origine = propre(1, "Courses")
        val depot = depot(origine)
        val avant = depot.notes.value

        assertSame(origine, depot.changerContenu(1, "Courses"))

        assertSame(avant, depot.notes.value)
        assertTrue(journal.lignes.isEmpty())
    }

    @Test
    fun `changer le texte d'une note inconnue ou supprimee ne fait rien`() {
        val depot = depot(propre(1))
        depot.supprimerEnAttente(listOf(1))
        journal.lignes.clear()

        assertNull(depot.changerContenu(1, "autre"))
        assertNull(depot.changerContenu(99, "autre"))
        assertTrue(journal.lignes.isEmpty())
    }

    // ─────────────────────────────── Favori et catégorie ───────────────────────────────

    @Test
    fun `changer le favori de plusieurs notes ne marque que celles qui changent`() {
        val depot = depot(propre(1), propre(2, favori = true), propre(3))

        depot.changerFavori(listOf(1, 2, 99), true)

        assertTrue(depot.note(1)!!.favori)
        assertEquals(Etat.MODIFIEE, depot.note(1)!!.etat)
        assertEquals(AEnvoyer.FAVORI, depot.note(1)!!.aEnvoyer)
        assertNull("le texte n'a pas changé", depot.note(1)!!.contenuDeBase)
        assertEquals(propre(2, favori = true), depot.note(2))
        assertEquals(propre(3), depot.note(3))
        assertEquals(listOf("ecrire 1 rev1 MODIFIEE"), journal.lignes)
    }

    @Test
    fun `changer la categorie de plusieurs notes`() {
        val depot = depot(propre(1), propre(2, categorie = "Maison"), propre(3, categorie = "Travail"))

        depot.changerCategorie(listOf(1, 2, 3), "Maison")

        assertEquals(listOf("Maison", "Maison", "Maison"), depot.notes.value.map { it.categorie })
        assertEquals(AEnvoyer.CATEGORIE, depot.note(1)!!.aEnvoyer)
        assertEquals(Etat.PROPRE, depot.note(2)!!.etat)
        assertEquals(AEnvoyer.CATEGORIE, depot.note(3)!!.aEnvoyer)

        depot.changerCategorie(listOf(1), "")
        assertEquals("", depot.note(1)!!.categorie)
    }

    @Test
    fun `renommer une categorie emmene ses notes et ses sous-categories`() {
        val depot = depot(
            propre(1, categorie = "Travail"),
            propre(2, categorie = "Travail/Réunions"),
            propre(3, categorie = "Travaux"),
            propre(4, categorie = "Maison"),
            propre(5, categorie = ""),
        )

        depot.renommerCategorie("Travail", "Boulot")

        assertEquals(listOf("Boulot", "Boulot/Réunions", "Travaux", "Maison", ""), depot.notes.value.map { it.categorie })
        assertEquals(listOf(Etat.MODIFIEE, Etat.MODIFIEE, Etat.PROPRE, Etat.PROPRE, Etat.PROPRE), depot.notes.value.map { it.etat })
        assertEquals(AEnvoyer.CATEGORIE, depot.note(2)!!.aEnvoyer)

        depot.renommerCategorie("Boulot", "")
        assertEquals(listOf("", "Réunions", "Travaux", "Maison", ""), depot.notes.value.map { it.categorie })
    }

    @Test
    fun `une note en lecture seule ne change ni de texte ni de categorie, mais peut etre favorite`() {
        val origine = propre(1, "Partagée avec moi", categorie = "Travail", lectureSeule = true)
        val depot = depot(origine)

        assertNull(depot.changerContenu(1, "Autre texte"))
        depot.changerCategorie(listOf(1), "Maison")
        depot.renommerCategorie("Travail", "Boulot")
        assertEquals(origine, depot.note(1))
        assertTrue(journal.lignes.isEmpty())

        depot.changerFavori(listOf(1), true)
        assertTrue(depot.note(1)!!.favori)
        assertEquals(AEnvoyer.FAVORI, depot.note(1)!!.aEnvoyer)
    }

    // ─────────────────────────────── Supprimer et annuler ───────────────────────────────

    @Test
    fun `supprimer cache la note, annuler la rend comme elle etait`() {
        val depot = depot(propre(1), propre(2))
        val brouillon = depot.creer("Brouillon")
        depot.changerContenu(2, "Note 2, changée")
        val avant = depot.notes.value.map { it.copy(rev = 0) }

        depot.supprimerEnAttente(listOf(1, 2, brouillon.id))

        assertTrue(depot.notes.value.none { it.visible })
        assertTrue(depot.notes.value.all { it.etat == Etat.SUPPRESSION_EN_ATTENTE })

        depot.annulerSuppression(listOf(1, 2, brouillon.id))

        assertEquals(avant, depot.notes.value.map { it.copy(rev = 0) })
        assertEquals(listOf(Etat.PROPRE, Etat.MODIFIEE, Etat.MODIFIEE), depot.notes.value.map { it.etat })
    }

    @Test
    fun `une suppression confirmee reste a envoyer et ne s'annule plus`() {
        val depot = depot(propre(1), propre(2))
        depot.supprimerEnAttente(listOf(1))

        depot.confirmerSuppression(listOf(1, 2))

        assertEquals(Etat.SUPPRIMEE, depot.note(1)!!.etat)
        assertFalse(depot.note(1)!!.visible)
        assertEquals("une note pas encore supprimée à l'écran ne se confirme pas", Etat.PROPRE, depot.note(2)!!.etat)
        depot.annulerSuppression(listOf(1))
        assertEquals(Etat.SUPPRIMEE, depot.note(1)!!.etat)
    }

    @Test
    fun `au relancement, les suppressions en attente sont confirmees`() {
        val depot = depot(propre(1).copy(etat = Etat.SUPPRESSION_EN_ATTENTE), propre(2), propre(3).copy(etat = Etat.SUPPRESSION_EN_ATTENTE))

        depot.confirmerSuppressionsEnAttente()

        assertEquals(listOf(Etat.SUPPRIMEE, Etat.PROPRE, Etat.SUPPRIMEE), depot.notes.value.map { it.etat })
    }

    // ───────────────────── Deux versions : laquelle garder ─────────────────────

    /** Une note qui garde le texte du téléphone, et la copie qui porte celui du serveur, déjà envoyée. */
    private fun deuxVersions(): Triple<Depot, Note, Note> {
        val d = depot(propre(1, "Potager\narrosé deux fois"), propre(2, "Potager\narrosé une fois").copy(titre = "Potager (autre version)"))
        return Triple(d, d.note(1)!!, d.note(2)!!)
    }

    @Test
    fun `garder celle du telephone supprime la copie et ne touche pas a la note`() {
        val (d, note, copie) = deuxVersions()

        assertTrue(d.garderVersionDuTelephone(copie.id))

        assertEquals(note, d.note(note.id))
        assertEquals(Etat.SUPPRIMEE, d.note(copie.id)!!.etat)
        assertFalse(d.note(copie.id)!!.visible)
        assertEquals("la suppression reste à porter au serveur", 1, d.enAttente())
    }

    @Test
    fun `garder celle du serveur donne son texte a la note puis supprime la copie`() {
        val (d, note, copie) = deuxVersions()
        maintenant += 60_000

        assertTrue(d.garderVersionDuServeur(note.id, copie.id))

        val gardee = d.note(note.id)!!
        assertEquals("Potager\narrosé une fois", gardee.contenu)
        assertEquals(Etat.MODIFIEE, gardee.etat)
        assertEquals(AEnvoyer.CONTENU, gardee.aEnvoyer)
        assertEquals("le texte que le serveur connaissait", "Potager\narrosé deux fois", gardee.contenuDeBase)
        assertEquals(Etat.SUPPRIMEE, d.note(copie.id)!!.etat)
    }

    @Test
    fun `une copie pas encore envoyee n'est pas retiree sur-le-champ`() {
        // Son envoi est peut-être en route : elle reste, marquée supprimée, pour l'être aussi sur le serveur.
        val d = depot(propre(1, "Potager"))
        val copie = d.inserer(Note(id = 0, titre = "Potager (autre version)", contenu = "Potager\nautre", etat = Etat.MODIFIEE, aEnvoyer = Depot.TOUT))

        assertTrue(d.garderVersionDuTelephone(copie.id))

        assertEquals(Etat.SUPPRIMEE, d.note(copie.id)!!.etat)
        assertEquals("rien à porter au serveur tant qu'elle n'y est pas", 0, d.enAttente())
    }

    @Test
    fun `si la note est en lecture seule ou a disparu, les deux versions restent`() {
        val d = depot(propre(1, "Potager", lectureSeule = true), propre(2, "Potager\nautre"))
        assertFalse(d.garderVersionDuServeur(1, 2))
        assertEquals("Potager", d.note(1)!!.contenu)
        assertTrue(d.note(2)!!.visible)

        assertFalse(d.garderVersionDuServeur(99, 2))
        assertTrue(d.note(2)!!.visible)
    }

    @Test
    fun `si la copie a deja ete supprimee, rien ne change`() {
        val (d, note, copie) = deuxVersions()
        d.supprimerEnAttente(listOf(copie.id))

        assertFalse(d.garderVersionDuTelephone(copie.id))
        assertFalse(d.garderVersionDuServeur(note.id, copie.id))

        assertEquals(note, d.note(note.id))
        assertEquals(Etat.SUPPRESSION_EN_ATTENTE, d.note(copie.id)!!.etat)
    }

    @Test
    fun `le compte des changements pas encore envoyes`() {
        val depot = depot(propre(1), propre(2), propre(3), propre(4))
        assertEquals(0, depot.enAttente())

        depot.changerFavori(listOf(1), true)
        val brouillon = depot.creer("Brouillon")
        depot.supprimerEnAttente(listOf(2, 3))
        depot.confirmerSuppression(listOf(3))
        assertEquals(4, depot.enAttente())

        // Une note jamais envoyée puis supprimée : le serveur n'a rien à en savoir.
        depot.supprimerEnAttente(listOf(brouillon.id))
        assertEquals(3, depot.enAttente())
    }

    // ─────────────────────────────── Pour la synchronisation ───────────────────────────────

    @Test
    fun `remplacerSi ne remplace que si la note n'a pas change entre-temps`() {
        val depot = depot(propre(1, "Courses"))
        val vue = depot.note(1)!!
        val duServeur = vue.copy(contenu = "Courses\nFromage", etag = "e1bis")

        depot.changerContenu(1, "Courses\nLait")
        assertFalse(depot.remplacerSi(vue, duServeur))
        assertEquals("Courses\nLait", depot.note(1)!!.contenu)

        val vue2 = depot.note(1)!!
        assertTrue(depot.remplacerSi(vue2, vue2.copy(etat = Etat.PROPRE, aEnvoyer = 0, contenuDeBase = null, etag = "e2")))
        assertEquals(Etat.PROPRE, depot.note(1)!!.etat)
        assertEquals("e2", depot.note(1)!!.etag)
        assertEquals("chaque changement avance le compteur", vue2.rev + 1, depot.note(1)!!.rev)
        assertFalse("la note vue n'est plus la bonne", depot.remplacerSi(vue2, duServeur))
    }

    @Test
    fun `remplacerSi refuse si la note a ete supprimee a l'ecran ou retiree`() {
        val depot = depot(propre(1), propre(2))
        val vue1 = depot.note(1)!!
        val vue2 = depot.note(2)!!

        depot.supprimerEnAttente(listOf(1))
        depot.retirer(2)

        assertFalse(depot.remplacerSi(vue1, vue1.copy(contenu = "du serveur")))
        assertFalse(depot.remplacerSi(vue2, vue2.copy(contenu = "du serveur")))
        assertNull(depot.note(2))
    }

    @Test
    fun `mettreAJour change la note telle qu'elle est a cet instant`() {
        val depot = depot(propre(1, "Courses"))
        depot.changerContenu(1, "Courses\nLait")
        journal.lignes.clear()

        val rendue = depot.mettreAJour(1) { it.copy(etag = "nouvelle", id = 42, rev = 0) }!!

        assertEquals("Courses\nLait", rendue.contenu)
        assertEquals("nouvelle", rendue.etag)
        assertEquals("le numéro ne change jamais", 1L, rendue.id)
        assertEquals(2, rendue.rev)
        assertEquals(rendue, depot.note(1))
        assertEquals(listOf("ecrire 1 rev2 MODIFIEE"), journal.lignes)

        assertNull(depot.mettreAJour(1) { null })
        assertNull(depot.mettreAJour(99) { it })
        assertEquals(1, journal.lignes.size)
    }

    @Test
    fun `inserer donne son numero a la note, retirer l'oublie`() {
        val depot = depot(propre(1))

        val inseree = depot.inserer(propre(1, "Venue du serveur").copy(rev = 12))

        assertEquals(2L, inseree.id)
        assertEquals(0, inseree.rev)
        assertEquals("Venue du serveur", depot.note(2)!!.contenu)
        assertEquals(2, depot.notes.value.size)

        depot.retirer(2)
        depot.retirer(99)
        assertNull(depot.note(2))
        assertEquals(listOf("ecrire 2 rev0 PROPRE", "effacer 2"), journal.lignes)
    }

    @Test
    fun `retirerSi ne retire que si la note n'a pas change entre-temps`() {
        val depot = depot(propre(1), propre(2))
        val vue1 = depot.note(1)!!
        depot.changerFavori(listOf(1), true)

        assertFalse(depot.retirerSi(vue1))
        assertTrue(depot.retirerSi(depot.note(2)!!))

        assertNotNull(depot.note(1))
        assertNull(depot.note(2))
    }

    @Test
    fun `le suivi est range a chaque changement, et seulement s'il change`() {
        val depot = depot(suivi = Suivi("\"e0\"", 10, 20))
        assertEquals(Suivi("\"e0\"", 10, 20), depot.suivi.value)

        depot.majSuivi { it.copy(etag = "\"e1\"", dernierModifie = 30) }
        depot.majSuivi { it }

        assertEquals(Suivi("\"e1\"", 30, 20), depot.suivi.value)
        assertEquals(listOf("suivi \"e1\" 30 20"), journal.lignes)
    }

    @Test
    fun `tout effacer oublie les notes et le suivi`() {
        val depot = depot(propre(1), propre(2), suivi = Suivi("\"e0\"", 10, 20))

        depot.toutEffacer()

        assertTrue(depot.notes.value.isEmpty())
        assertEquals(Suivi(), depot.suivi.value)
        assertEquals(0, depot.enAttente())
        assertEquals(listOf("tout effacer"), journal.lignes)
    }

    @Test
    fun `le rangement est appele dans l'ordre des changements`() {
        val depot = depot(propre(1))

        val creee = depot.creer("Nouvelle")
        depot.changerContenu(creee.id, "Nouvelle\nsuite")
        depot.changerFavori(listOf(1), true)
        depot.supprimerEnAttente(listOf(1))
        depot.confirmerSuppression(listOf(1))
        depot.retirer(1)
        depot.majSuivi { it.copy(derniereSynchro = 5) }

        assertEquals(
            listOf(
                "ecrire 2 rev0 MODIFIEE",
                "ecrire 2 rev1 MODIFIEE",
                "ecrire 1 rev1 MODIFIEE",
                "ecrire 1 rev2 SUPPRESSION_EN_ATTENTE",
                "ecrire 1 rev3 SUPPRIMEE",
                "effacer 1",
                "suivi null 0 5",
            ),
            journal.lignes,
        )
    }

    @Test
    fun `sans rangement, tout marche en memoire`() {
        val depot = Depot(titreDe = titre)

        val note = depot.creer("En mémoire")
        depot.changerContenu(note.id, "En mémoire, changée")
        depot.majSuivi { it.copy(derniereSynchro = 1) }
        depot.retirer(note.id)
        depot.toutEffacer()

        assertTrue(depot.notes.value.isEmpty())
    }

    @Test
    fun `chaque changement donne une nouvelle liste a ceux qui regardent`() {
        val depot = depot(propre(1))
        val avant = depot.notes.value

        depot.changerFavori(listOf(1), true)

        assertNotSame(avant, depot.notes.value)
        assertFalse("la liste d'avant n'a pas bougé", avant.single().favori)
    }
}
