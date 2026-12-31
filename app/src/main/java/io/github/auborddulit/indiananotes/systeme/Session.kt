package io.github.auborddulit.indiananotes.systeme

import android.content.Context
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.donnees.Base
import io.github.auborddulit.indiananotes.donnees.Reglages
import io.github.auborddulit.indiananotes.markdown.Texte
import io.github.auborddulit.indiananotes.notes.Depot
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Suivi
import io.github.auborddulit.indiananotes.sync.ApiNotes
import io.github.auborddulit.indiananotes.sync.Avis
import io.github.auborddulit.indiananotes.sync.ErreurSync
import io.github.auborddulit.indiananotes.sync.Rapport
import io.github.auborddulit.indiananotes.sync.Synchronisation
import io.github.auborddulit.indiananotes.sync.plusHauteVersion1
import io.github.auborddulit.kit.ErreurConnexion
import io.github.auborddulit.kit.nextcloud.Adresse
import io.github.auborddulit.kit.nextcloud.Coffre
import io.github.auborddulit.kit.nextcloud.EchecConnexion
import io.github.auborddulit.kit.nextcloud.Http
import io.github.auborddulit.kit.nextcloud.HttpJava
import io.github.auborddulit.kit.nextcloud.Identifiants
import io.github.auborddulit.kit.nextcloud.PiloteConnexion
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Le compte connecté, sans son mot de passe (lui ne sort pas de la [Session]). */
data class Compte(val serveur: String, val utilisateur: String) {
    /** L'adresse du serveur sans « https:// » : « cloud.exemple.org ». */
    val hote: String get() = Adresse.nomAffiche(serveur)
}

/**
 * Où en est la synchronisation.
 * @property erreur l'erreur de la dernière tentative (null si elle a réussi, ou s'il n'y en a pas encore eu)
 * @property derniereReussie heure de la dernière synchronisation réussie, en millisecondes ; 0 = jamais
 * @property attenteWifi « Synchroniser seulement en Wi-Fi » est coché et il n'y a pas de Wi-Fi
 */
data class EtatSynchro(
    val enCours: Boolean = false,
    val erreur: ErreurSync? = null,
    val derniereReussie: Long = 0,
    val attenteWifi: Boolean = false,
)

/**
 * Ce qui vit aussi longtemps que l'app : le compte, les notes du téléphone et leur synchronisation.
 * Les écrans lisent les états ([compte], [synchro]…) et demandent des actions ; tout le
 * travail (réseau, écritures) se fait ici, hors du fil de l'écran. La connexion au serveur est celle du
 * kit ([pilote]) : la session ajoute seulement ce qui est propre aux notes.
 *
 * Rien n'est jamais effacé tout seul : seules [deconnecter] et la connexion à un autre compte vident le téléphone.
 */
class Session internal constructor(
    contexte: Context,
    val reglages: Reglages,
    coffre: Coffre,
    private val base: Base,
    private val http: Http,
    val reseau: StateFlow<EtatReseau>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val principal: CoroutineDispatcher = Dispatchers.Main,
    private val horloge: () -> Long = { System.currentTimeMillis() },
    pauseSondage: Long = PiloteConnexion.PAUSE_SONDAGE,
    private val pauseChangement: Long = PAUSE_CHANGEMENT,
) {
    constructor(context: Context, reglages: Reglages) : this(
        context.applicationContext, reglages,
        // Les noms d'avant le kit : le compte déjà enregistré est relu, personne n'a à se reconnecter.
        Coffre(context, fichier = FICHIER_COFFRE, alias = CLE_COFFRE),
        Base(context), HttpJava(AGENT),
        Reseau(context).etat,
    )

    private val contexte = contexte.applicationContext

    // Une erreur imprévue dans un travail de fond ne doit jamais fermer l'app.
    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    /** Le compte avec son mot de passe d'application : ni dans un état lu par les écrans, ni dans un journal. */
    @Volatile private var identifiants: Identifiants? = coffre.compte()

    /** Les notes du téléphone. Le dépôt existe toujours ; il est vide tant qu'on n'est pas connecté. */
    val depot: Depot

    private val _compte = MutableStateFlow(identifiants?.let { Compte(it.serveur, it.utilisateur) })
    private val _synchro: MutableStateFlow<EtatSynchro>
    private val _avis = MutableStateFlow<List<Avis>>(emptyList())

    /** Le compte connecté ; null = pas connecté (l'écran de première ouverture se montre). */
    val compte: StateFlow<Compte?> = _compte.asStateFlow()

    /**
     * La connexion au serveur, donnée telle quelle à l'écran du kit. Sert aussi à se reconnecter au même
     * compte (mot de passe d'application retiré sur le serveur) : les notes restent.
     */
    val pilote: PiloteConnexion

    val synchro: StateFlow<EtatSynchro>

    /** Ce que les synchronisations ont à dire à l'utilisateur et qui n'a pas encore été montré. */
    val avis: StateFlow<List<Avis>> = _avis.asStateFlow()

    private val verrou = Mutex()
    private val enFile = AtomicBoolean(false)

    private val wifiSeulement: Boolean get() = reglages.valeurs.value.wifiSeulement

    init {
        // Sans compte lisible, les notes restées dans le téléphone ne sont pas montrées (voir [terminer]).
        val (notes, suivi) = if (identifiants != null) base.charger() else emptyList<Note>() to Suivi()
        depot = Depot(
            initiales = notes,
            suiviInitial = suivi,
            persistance = base,
            titreDe = { contenu -> Texte.titre(contenu).ifEmpty { this.contexte.getString(R.string.titre_nouvelle_note) } },
            horloge = horloge,
        )
        // L'app a été fermée pendant qu'un bandeau « Annuler » était affiché : la suppression est confirmée.
        depot.confirmerSuppressionsEnAttente()

        _synchro = MutableStateFlow(EtatSynchro(derniereReussie = suivi.derniereSynchro, attenteWifi = attenteWifi(reseau.value)))
        synchro = _synchro.asStateFlow()

        // Un changement dans les notes : on l'envoie un peu après le dernier, pour ne pas envoyer à chaque lettre.
        portee.launch {
            depot.notes.collectLatest {
                if (identifiants != null && depot.enAttente() > 0) {
                    delay(pauseChangement)
                    synchroniser()
                }
            }
        }
        // Le réseau revient, ou le réglage « seulement en Wi-Fi » change : on synchronise dès que c'est possible.
        portee.launch {
            var utilisable = reseauUtilisable(reseau.value)
            combine(reseau, reglages.valeurs.map { it.wifiSeulement }.distinctUntilChanged(), _compte) { r, _, _ -> r }.collect { r ->
                val attente = attenteWifi(r)
                _synchro.update { if (it.attenteWifi == attente) it else it.copy(attenteWifi = attente) }
                val maintenant = reseauUtilisable(r)
                if (maintenant && !utilisable) synchroniser()
                utilisable = maintenant
            }
        }
        // Créé en dernier : une connexion commencée avant que l'app soit fermée reprend aussitôt.
        pilote = PiloteConnexion(
            coffre, http, portee,
            unSeulCompte = true,
            verifier = { flux, ident -> verifierNotes(flux.capacites(ident)) },
            avantDeGarder = ::adopter,
            io = io, horloge = horloge, pauseSondage = pauseSondage,
        )
        if (identifiants != null) synchroniser()
    }

    private fun reseauUtilisable(r: EtatReseau): Boolean = identifiants != null && r.connecte && (!wifiSeulement || r.wifi)

    private fun attenteWifi(r: EtatReseau): Boolean = identifiants != null && wifiSeulement && r.connecte && !r.wifi

    // ----- Synchronisation

    /** Demande une synchronisation tout de suite (ouverture de l'app, tirer vers le bas, « Réessayer »). */
    fun synchroniser() {
        if (identifiants == null) return
        // Une synchronisation en cours et une en attente suffisent : les demandes en plus n'ajouteraient rien.
        if (enFile.compareAndSet(false, true)) portee.launch { executer() }
    }

    private suspend fun executer(): Boolean = verrou.withLock {
        enFile.set(false)
        val ident = identifiants ?: return@withLock true
        val r = reseau.value
        if (!r.connecte) {
            _synchro.update { it.copy(enCours = false, erreur = ErreurSync.HORS_LIGNE, attenteWifi = false) }
            return@withLock false
        }
        if (wifiSeulement && !r.wifi) {
            _synchro.update { it.copy(enCours = false, attenteWifi = true) }
            return@withLock false
        }
        _synchro.update { it.copy(enCours = true, attenteWifi = false) }
        val rapport = try {
            withContext(io) {
                Synchronisation(depot, ApiNotes(http, ident.serveur, ident.utilisateur, ident.motDePasse), contexte.getString(R.string.suffixe_autre_version), horloge).synchroniser()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Rapport(erreur = ErreurSync.SERVEUR)
        }
        if (identifiants == null) {
            // Déconnexion demandée pendant la synchronisation : elle efface tout juste après.
            _synchro.value = EtatSynchro()
            return@withLock true
        }
        if (rapport.avis.isNotEmpty()) _avis.update { it + rapport.avis }
        _synchro.update { it.copy(enCours = false, erreur = rapport.erreur, derniereReussie = depot.suivi.value.derniereSynchro) }
        rapport.reussi
    }

    /** Les [lus] ont été montrés à l'utilisateur. */
    fun avisLus(lus: List<Avis>) {
        val ensemble = lus.toSet()
        _avis.update { liste -> liste.filterNot { it in ensemble } }
    }

    // ----- Connexion

    /** Le serveur a-t-il l'app Notes, assez récente ? Sinon, la connexion est refusée avec le message du kit. */
    private fun verifierNotes(capacites: JSONObject) {
        val annoncees = capacites.optJSONObject("notes")?.optJSONArray("api_version")
        val versions = (0 until (annoncees?.length() ?: 0)).mapNotNull { annoncees?.opt(it) as? String }
        if (plusHauteVersion1(versions) == null) throw EchecConnexion(ErreurConnexion.APP_ABSENTE)
    }

    /** Le serveur a accepté [ident] : la session passe à ce compte. Le pilote le range dans le coffre juste après. */
    private suspend fun adopter(ident: Identifiants, dejaConnu: Boolean) {
        verrou.withLock {
            if (!dejaConnu) {
                // Un autre compte (ou des restes d'un compte devenu illisible) : ses notes ne doivent pas se mélanger aux nouvelles.
                depot.toutEffacer()
                _avis.value = emptyList()
            }
            identifiants = ident
            _synchro.value = EtatSynchro(derniereReussie = depot.suivi.value.derniereSynchro, attenteWifi = attenteWifi(reseau.value))
            _compte.value = Compte(ident.serveur, ident.utilisateur)
        }
        synchroniser()
    }

    /**
     * Se déconnecter : le mot de passe d'application est retiré du serveur (si le réseau le permet),
     * les notes et le compte sont effacés du téléphone. Les réglages et les couleurs des catégories restent.
     * [fini] est appelé sur le fil de l'écran quand tout est effacé (après la synchronisation en cours, s'il y en a une).
     */
    fun deconnecter(fini: () -> Unit) {
        pilote.annuler()
        val ident = identifiants
        identifiants = null
        portee.launch {
            // Le kit oublie le compte tout de suite, puis retire le mot de passe du serveur sans qu'on l'attende.
            if (ident != null) pilote.deconnecter(ident)
            verrou.withLock {
                depot.toutEffacer()
                _avis.value = emptyList()
                _synchro.value = EtatSynchro()
                _compte.value = null
            }
            withContext(principal) { fini() }
        }
    }

    /**
     * Arrête tout travail de fond de cette session et attend qu'il soit vraiment fini (sert aux
     * essais, qui en créent plusieurs sur la même base : une synchronisation encore en route
     * écrirait dans la base pendant que la session suivante la relit).
     */
    internal fun arreter() {
        runBlocking { withTimeoutOrNull(10_000) { portee.coroutineContext.job.cancelAndJoin() } }
    }

    internal companion object {
        const val AGENT = "Indiana Notes (Android)"

        /** Le coffre et sa clé gardent les noms qu'ils avaient avant le kit. */
        const val FICHIER_COFFRE = "coffre"
        const val CLE_COFFRE = "indiana_coffre"

        /** Attente après le dernier changement avant de synchroniser, en millisecondes. */
        const val PAUSE_CHANGEMENT = 4_000L
    }
}
