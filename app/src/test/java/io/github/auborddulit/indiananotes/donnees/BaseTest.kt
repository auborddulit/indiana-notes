package io.github.auborddulit.indiananotes.donnees

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.auborddulit.indiananotes.notes.AEnvoyer
import io.github.auborddulit.indiananotes.notes.Depot
import io.github.auborddulit.indiananotes.notes.Etat
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Suivi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BaseTest {
    private val contexte: Context = ApplicationProvider.getApplicationContext()
    private lateinit var base: Base

    @Before fun ouvrir() {
        contexte.deleteDatabase("notes.db")
        base = Base(contexte)
    }

    @After fun fermer() {
        base.attendre()
        base.close()
    }

    /** Ferme la base et la rouvre, comme au lancement suivant de l'app. */
    private fun relancer(): Pair<List<Note>, Suivi> {
        assertTrue(base.attendre())
        base.close()
        base = Base(contexte)
        return base.charger()
    }

    private val complete = Note(
        id = 7,
        idServeur = 4321,
        titre = "Idées pour le potager 🌱",
        categorie = "Perso/Jardin",
        contenu = "# Idées pour le potager 🌱\r\n\r\n- [x] Tomates « cœur de bœuf »\n- [ ] Radis\n\n```\narrosage : 20 min\n```\n\tfin ' \" \\ %",
        favori = true,
        modifie = 1_800_000_123,
        etag = "\"0123456789abcdef\"",
        lectureSeule = true,
        etat = Etat.MODIFIEE,
        aEnvoyer = AEnvoyer.CONTENU or AEnvoyer.CATEGORIE,
        contenuDeBase = "# Idées pour le potager\n\nancien texte",
        rev = 12,
    )

    @Test fun `une base neuve est vide`() {
        assertEquals(emptyList<Note>() to Suivi(), base.charger())
    }

    @Test fun `une note ecrite puis rechargee est identique champ par champ`() {
        base.ecrire(complete)
        val (notes, _) = relancer()
        assertEquals(listOf(complete), notes)
        val relue = notes.single()
        assertEquals(complete.contenu, relue.contenu)
        assertEquals(complete.contenuDeBase, relue.contenuDeBase)
        assertEquals(complete.aEnvoyer, relue.aEnvoyer)
        assertEquals(complete.etat, relue.etat)
        assertEquals(complete.idServeur, relue.idServeur)
        assertEquals(complete.etag, relue.etag)
        assertEquals(complete.rev, relue.rev)
    }

    @Test fun `les valeurs absentes restent absentes et chaque etat se relit`() {
        val notes = Etat.entries.mapIndexed { i, etat -> Note(id = i + 1L, etat = etat) }
        notes.forEach { base.ecrire(it) }
        assertEquals(notes, relancer().first)
        val relue = relancer().first.first()
        assertEquals(null, relue.idServeur)
        assertEquals(null, relue.etag)
        assertEquals(null, relue.contenuDeBase)
        assertEquals("", relue.contenu)
    }

    @Test fun `reecrire une note la remplace`() {
        base.ecrire(complete)
        val changee = complete.copy(contenu = "nouveau texte", contenuDeBase = null, etat = Etat.PROPRE, aEnvoyer = 0, favori = false, rev = 13)
        base.ecrire(changee)
        assertEquals(listOf(changee), relancer().first)
    }

    @Test fun `les notes reviennent dans l ordre de leur numero`() {
        listOf(5L, 2L, 9L).forEach { base.ecrire(Note(id = it, contenu = "note $it")) }
        assertEquals(listOf(2L, 5L, 9L), relancer().first.map { it.id })
    }

    @Test fun `effacer oublie une seule note`() {
        base.ecrire(Note(id = 1, contenu = "un"))
        base.ecrire(Note(id = 2, contenu = "deux"))
        base.effacer(1)
        assertEquals(listOf(2L), relancer().first.map { it.id })
    }

    @Test fun `le suivi se relit et se remplace`() {
        base.ecrireSuivi(Suivi(etag = "\"abc\"", dernierModifie = 1_800_000_000, derniereSynchro = 1_800_000_000_123))
        assertEquals(Suivi("\"abc\"", 1_800_000_000, 1_800_000_000_123), relancer().second)
        base.ecrireSuivi(Suivi(etag = null, dernierModifie = 5, derniereSynchro = 6))
        assertEquals(Suivi(null, 5, 6), relancer().second)
    }

    @Test fun `tout effacer vide les notes et le suivi`() {
        base.ecrire(complete)
        base.ecrireSuivi(Suivi("\"abc\"", 1, 2))
        base.toutEffacer()
        assertEquals(emptyList<Note>() to Suivi(), relancer())
    }

    @Test fun `une tres grosse note se relit en entier`() {
        // Plus de 2 Mo : au-delà de ce qu'Android sait lire d'un seul coup.
        val ligne = "Une ligne de texte avec des accents éèà et un émoji 🌱 pour faire bonne mesure.\n"
        val gros = ligne.repeat(40_000)
        val grosse = Note(id = 1, contenu = gros, contenuDeBase = gros.reversed(), etat = Etat.MODIFIEE, aEnvoyer = AEnvoyer.CONTENU)
        val petite = Note(id = 2, contenu = "petite")
        base.ecrire(grosse)
        base.ecrire(petite)
        val (notes, _) = relancer()
        assertEquals(2, notes.size)
        assertEquals(gros.length, notes[0].contenu.length)
        assertTrue(gros == notes[0].contenu)
        assertTrue(gros.reversed() == notes[0].contenuDeBase)
        assertEquals(petite, notes[1])
    }

    @Test fun `le depot range ses notes dans la base`() {
        val depot = Depot(persistance = base, titreDe = { it.lineSequence().first() }, horloge = { 1_800_000_000_000 })
        val note = depot.creer("Courses\n- [ ] pain", categorie = "Perso")
        depot.changerFavori(listOf(note.id), true)
        depot.majSuivi { it.copy(derniereSynchro = 42) }
        val (notes, suivi) = relancer()
        assertEquals(listOf(depot.note(note.id)), notes)
        assertEquals(42, suivi.derniereSynchro)
        // Et un dépôt reconstruit à partir de la base est le même.
        val relu = Depot(notes, suivi, base, titreDe = { it.lineSequence().first() })
        assertEquals(depot.notes.value, relu.notes.value)
        relu.toutEffacer()
        assertEquals(emptyList<Note>() to Suivi(), relancer())
    }

    @Test fun `une base abimee donne une liste vide sans planter`() {
        base.ecrire(complete)
        assertTrue(base.attendre())
        base.close()
        contexte.getDatabasePath("notes.db").writeText("ceci n'est pas une base de données")
        base = Base(contexte)
        assertEquals(emptyList<Note>() to Suivi(), base.charger())
        // Et l'app continue de marcher : une écriture ne plante pas non plus.
        base.ecrire(complete)
        assertTrue(base.attendre())
    }

    @Test fun `un etat inconnu ne fait pas perdre la note`() {
        base.ecrire(complete)
        assertTrue(base.attendre())
        base.writableDatabase.execSQL("UPDATE notes SET etat = 'ETAT_DU_FUTUR'")
        assertEquals(listOf(complete.copy(etat = Etat.PROPRE)), relancer().first)
    }
}
