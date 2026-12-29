package io.github.auborddulit.indiananotes.systeme

import android.content.Context
import io.github.auborddulit.indiananotes.R
import io.github.auborddulit.indiananotes.donnees.Base
import io.github.auborddulit.indiananotes.donnees.Coffre
import io.github.auborddulit.indiananotes.donnees.Reglages
import io.github.auborddulit.indiananotes.markdown.Texte
import io.github.auborddulit.indiananotes.notes.Depot
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Suivi
import io.github.auborddulit.indiananotes.sync.Adresse
import io.github.auborddulit.indiananotes.sync.ApiNotes
import io.github.auborddulit.indiananotes.sync.Avis
import io.github.auborddulit.indiananotes.sync.DemandeConnexion
import io.github.auborddulit.indiananotes.sync.ErreurConnexion
import io.github.auborddulit.indiananotes.sync.ErreurSync
import io.github.auborddulit.indiananotes.sync.FluxConnexion
import io.github.auborddulit.indiananotes.sync.GenreErreurConnexion
import io.github.auborddulit.indiananotes.sync.Http
import io.github.auborddulit.indiananotes.sync.HttpJava
import io.github.auborddulit.indiananotes.sync.Identifiants
import io.github.auborddulit.indiananotes.sync.Rapport
import io.github.auborddulit.indiananotes.sync.Synchronisation
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Le compte connecté, sans son mot de passe (lui ne sort pas de la [Session]). */
data class Compte(val serveur: String, val utilisateur: String) {
    /** L'adresse du serveur sans « https:// » : « cloud.exemple.org ». */
    val hote: String get() = serveur.substringAfter("://")
}

/** Où en est la connexion au serveur (écran de première ouverture). */
sealed interface EtatConnexion {
    /** Rien en cours. */
    data object Repos : EtatConnexion

    /** L'app contacte le serveur pour demander la page de connexion. */
    data object Demarrage : EtatConnexion

    /**
     * La page de connexion [urlPage] attend l'utilisateur dans le navigateur.
     * [ouverte] : l'écran a déjà lancé le navigateur (il ne faut pas le relancer à chaque retour dans l'app).
     */
    data class Attente(val urlPage: String, val ouverte: Boolean) : EtatConnexion

    /** Connexion accordée : l'app vérifie que le serveur a bien l'app Notes. */
    data object Verification : EtatConnexion

    data class Echec(val genre: GenreErreurConnexion) : EtatConnexion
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
 * Les écrans lisent les états ([compte], [connexion], [synchro]…) et demandent des actions ; tout le
 * travail (réseau, écritures) se fait ici, hors du fil de l'écran.
 *
 * Rien n'est jamais effacé tout seul : seules [deconnecter] et la connexion à un autre compte vident le téléphone.
 */
class Session internal constructor(
    contexte: Context,
    val reglages: Reglages,
    private val coffre: Coffre,
    private val base: Base,
    private val http: Http,
    val reseau: StateFlow<EtatReseau>,
    private val planification: Planification,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val principal: CoroutineDispatcher = Dispatchers.Main,
    private val horloge: () -> Long = { System.currentTimeMillis() },
    private val pauseSondage: Long = PAUSE_SONDAGE,
    private val pauseChangement: Long = PAUSE_CHANGEMENT,
) {
    constructor(context: Context, reglages: Reglages) : this(
        context.applicationContext, reglages, Coffre(context), Base(context), HttpJava(AGENT),
        Reseau(context).etat, PlanificationAndroid(context),
    )

    private val contexte = contexte.applicationContext

    // Une erreur imprévue dans un travail de fond ne doit jamais fermer l'app.
    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })
    private val flux = FluxConnexion(http)

    /** Le compte avec son mot de passe d'application : ne sort jamais d'ici, ni dans un état, ni dans un journal. */
    @Volatile private var identifiants: Identifiants? = coffre.compte()

    /** Les notes du téléphone. Le dépôt existe toujours ; il est vide tant qu'on n'est pas connecté. */
    val depot: Depot

    private val _compte = MutableStateFlow(identifiants?.let { Compte(it.serveur, it.utilisateur) })
    private val _connexion = MutableStateFlow<EtatConnexion>(EtatConnexion.Repos)
    private val _synchro: MutableStateFlow<EtatSynchro>
    private val _avis = MutableStateFlow<List<Avis>>(emptyList())

    /** Le compte connecté ; null = pas connecté (l'écran de première ouverture se montre). */
    val compte: StateFlow<Compte?> = _compte.asStateFlow()
    val connexion: StateFlow<EtatConnexion> = _connexion.asStateFlow()
    val synchro: StateFlow<EtatSynchro>

    /** Ce que les synchronisations ont à dire à l'utilisateur et qui n'a pas encore été montré. */
    val avis: StateFlow<List<Avis>> = _avis.asStateFlow()

    private val verrou = Mutex()
    private val enFile = AtomicBoolean(false)
    private var travailConnexion: Job? = null
    @Volatile private var prevuA = 0L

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
                    prevoir()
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
        // Les réveils en arrière-plan suivent le réglage « seulement en Wi-Fi ».
        portee.launch {
            reglages.valeurs.map { it.wifiSeulement }.distinctUntilChanged().collect { wifi ->
                if (identifiants != null) {
                    planification.periodique(wifi)
                    if (depot.enAttente() > 0) {
                        planification.bientot(wifi)
                        prevuA = horloge() + DELAI_FILET
                    }
                }
            }
        }
        // Une connexion commencée avant que l'app soit fermée : on continue d'attendre la réponse du serveur.
        coffre.demande()?.let { (demande, expireA) ->
            _connexion.value = EtatConnexion.Attente(demande.urlPage, ouverte = true)
            travailConnexion = portee.launch { sonder(demande, expireA) }
        }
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

    /** Pour le réveil en arrière-plan : synchronise et attend la fin. Vrai = réussi, ou rien à faire. */
    suspend fun synchroniserEnArrierePlan(): Boolean {
        if (identifiants == null) return true
        // Lancé ici et pas dans le travail d'Android : s'il est interrompu, la synchronisation finit proprement.
        return portee.async { executer() }.await()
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
                Synchronisation(depot, ApiNotes(http, ident), contexte.getString(R.string.suffixe_autre_version), horloge).synchroniser()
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

    /** Filet de sécurité : si l'app est fermée avant d'avoir synchronisé, Android le fera dès qu'il y a du réseau. */
    private fun prevoir() {
        val maintenant = horloge()
        // Un réveil déjà prévu et pas encore parti verra aussi ce changement.
        if (maintenant < prevuA - MARGE_FILET) return
        prevuA = maintenant + DELAI_FILET
        planification.bientot(wifiSeulement)
    }

    /** Les [lus] ont été montrés à l'utilisateur. */
    fun avisLus(lus: List<Avis>) {
        val ensemble = lus.toSet()
        _avis.update { liste -> liste.filterNot { it in ensemble } }
    }

    // ----- Connexion

    /**
     * Commence la connexion au serveur dont l'utilisateur a tapé l'adresse. Sert aussi à se
     * reconnecter au même compte (mot de passe d'application retiré sur le serveur) : les notes restent.
     */
    fun demarrerConnexion(saisie: String) {
        travailConnexion?.cancel()
        coffre.oublierDemande()
        val serveur = Adresse.normaliser(saisie)
        if (serveur == null) {
            _connexion.value = EtatConnexion.Echec(GenreErreurConnexion.INTROUVABLE)
            return
        }
        _connexion.value = EtatConnexion.Demarrage
        travailConnexion = portee.launch {
            val demande = try {
                withContext(io) { flux.demarrer(serveur) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _connexion.value = EtatConnexion.Echec(genreDe(e))
                return@launch
            }
            val expireA = horloge() + DUREE_DEMANDE
            coffre.garderDemande(demande, expireA)
            _connexion.value = EtatConnexion.Attente(demande.urlPage, ouverte = false)
            sonder(demande, expireA)
        }
    }

    /** L'écran a lancé le navigateur sur la page de connexion. */
    fun pageOuverte() {
        _connexion.update { if (it is EtatConnexion.Attente) it.copy(ouverte = true) else it }
    }

    /** Abandonne la connexion en cours (ou efface le message d'erreur). */
    fun annulerConnexion() {
        travailConnexion?.cancel()
        coffre.oublierDemande()
        _connexion.value = EtatConnexion.Repos
    }

    private fun genreDe(e: Exception): GenreErreurConnexion = (e as? ErreurConnexion)?.genre ?: GenreErreurConnexion.INTROUVABLE

    /** Demande régulièrement au serveur si l'utilisateur a accepté la connexion dans le navigateur. */
    private suspend fun sonder(demande: DemandeConnexion, expireA: Long) {
        while (horloge() < expireA) {
            delay(pauseSondage)
            val ident = try {
                withContext(io) { flux.sonder(demande) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val genre = genreDe(e)
                if (genre != GenreErreurConnexion.INTROUVABLE) {
                    coffre.oublierDemande()
                    _connexion.value = EtatConnexion.Echec(genre)
                    return
                }
                null // Réseau coupé un instant (le navigateur est au premier plan) : on redemandera.
            }
            if (ident != null) {
                terminer(ident)
                return
            }
        }
        // Le serveur n'attend plus au bout de 20 minutes.
        coffre.oublierDemande()
        _connexion.value = EtatConnexion.Repos
    }

    private suspend fun terminer(ident: Identifiants) {
        _connexion.value = EtatConnexion.Verification
        coffre.oublierDemande()
        var erreur: GenreErreurConnexion? = null
        for (essai in 1..ESSAIS_VERIFICATION) {
            erreur = try {
                withContext(io) { flux.verifierNotes(ident) }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                genreDe(e)
            }
            if (erreur != GenreErreurConnexion.INTROUVABLE) break
            if (essai < ESSAIS_VERIFICATION) delay(pauseSondage)
        }
        if (erreur != null) {
            // Le mot de passe d'application ne servira pas : on le retire du serveur.
            withContext(io) { flux.revoquer(ident) }
            _connexion.value = EtatConnexion.Echec(erreur)
            return
        }
        verrou.withLock {
            val ancien = identifiants
            val memeCompte = ancien != null && ancien.serveur == ident.serveur && ancien.utilisateur.equals(ident.utilisateur, ignoreCase = true)
            if (!memeCompte) {
                // Un autre compte (ou des restes d'un compte devenu illisible) : ses notes ne doivent pas se mélanger aux nouvelles.
                depot.toutEffacer()
                _avis.value = emptyList()
            }
            coffre.garderCompte(ident)
            identifiants = ident
            _synchro.value = EtatSynchro(derniereReussie = depot.suivi.value.derniereSynchro, attenteWifi = attenteWifi(reseau.value))
            _compte.value = Compte(ident.serveur, ident.utilisateur)
        }
        _connexion.value = EtatConnexion.Repos
        planification.periodique(wifiSeulement)
        synchroniser()
    }

    /**
     * Se déconnecter : le mot de passe d'application est retiré du serveur (si le réseau le permet),
     * les notes et le compte sont effacés du téléphone. Les réglages et les couleurs des catégories restent.
     * [fini] est appelé sur le fil de l'écran quand tout est effacé (après la synchronisation en cours, s'il y en a une).
     */
    fun deconnecter(fini: () -> Unit) {
        travailConnexion?.cancel()
        val ident = identifiants
        identifiants = null
        portee.launch {
            if (ident != null) launch(io) { flux.revoquer(ident) }
            verrou.withLock {
                depot.toutEffacer()
                coffre.toutOublier()
                _avis.value = emptyList()
                _synchro.value = EtatSynchro()
                _connexion.value = EtatConnexion.Repos
                _compte.value = null
            }
            planification.arreter()
            withContext(principal) { fini() }
        }
    }

    /** Arrête tout travail de fond de cette session (sert aux essais, qui en créent plusieurs). */
    internal fun arreter() {
        portee.cancel()
    }

    internal companion object {
        const val AGENT = "Indiana Notes (Android)"

        /** Pause entre deux questions au serveur pendant la connexion, en millisecondes. */
        const val PAUSE_SONDAGE = 2_000L

        /** Attente après le dernier changement avant de synchroniser, en millisecondes. */
        const val PAUSE_CHANGEMENT = 4_000L

        /** Le serveur garde une demande de connexion 20 minutes. */
        const val DUREE_DEMANDE = 20 * 60 * 1000L
        const val ESSAIS_VERIFICATION = 3

        const val DELAI_FILET = TravailSynchro.DELAI_BIENTOT * 1000
        const val MARGE_FILET = 2_000L
    }
}
