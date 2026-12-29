package io.github.auborddulit.indiananotes.sync

import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Mise en forme de l'adresse du serveur tapée par l'utilisateur. */
object Adresse {
    /** Morceaux d'adresse qui appartiennent à Nextcloud, pas au dossier où il est installé. */
    private val PAGES_NEXTCLOUD = setOf("index.php", "remote.php", "status.php")
    private val SCHEMA = Regex("^([A-Za-z][A-Za-z0-9+.-]*)://")

    /**
     * Rend l'adresse de base du serveur, sans / final (« https://cloud.exemple.org » ou
     * « https://exemple.org/nextcloud »), ou null si elle n'est pas utilisable.
     *
     * - Sans « https:// », il est ajouté. Toute autre sorte d'adresse (« http:// »…) est refusée :
     *   le mot de passe d'application ne doit pas voyager en clair.
     * - Une adresse copiée depuis le navigateur est acceptée : « /index.php » et ce qui suit sont retirés.
     *   Un sous-dossier (« exemple.org/nextcloud ») est gardé.
     */
    fun normaliser(saisie: String): String? {
        var texte = saisie.filterNot { it.isWhitespace() }
        if (texte.isEmpty()) return null
        val schema = SCHEMA.find(texte)
        if (schema == null) texte = "https://$texte"
        else if (!schema.groupValues[1].equals("https", ignoreCase = true)) return null
        val uri = try {
            URI(enAscii(texte))
        } catch (e: Exception) {
            return null
        }
        val hote = uri.host?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        // Pas d'identifiants dans l'adresse : ils passent par la page de connexion.
        if (uri.rawUserInfo != null) return null
        if (!hote.any { it.isLetterOrDigit() }) return null
        val morceaux = (uri.rawPath ?: "").split('/').filter { it.isNotEmpty() }
        val dossier = morceaux.takeWhile { it !in PAGES_NEXTCLOUD }
        val port = if (uri.port >= 0 && uri.port != 443) ":${uri.port}" else ""
        return "https://$hote$port" + dossier.joinToString("") { "/$it" }
    }

    /** Un nom de serveur avec des accents (« nuage.bibliothèque.example ») prend sa forme sans accents, celle du réseau. */
    private fun enAscii(adresse: String): String {
        val debut = adresse.indexOf("://") + 3
        val fin = adresse.indexOfAny(charArrayOf('/', '?', '#'), debut).let { if (it < 0) adresse.length else it }
        val autorite = adresse.substring(debut, fin)
        if (autorite.all { it.code < 128 }) return adresse
        val deuxPoints = autorite.lastIndexOf(':')
        val aUnPort = deuxPoints > 0 && autorite.substring(deuxPoints + 1).all { it.isDigit() }
        val hote = if (aUnPort) autorite.substring(0, deuxPoints) else autorite
        val port = if (aUnPort) autorite.substring(deuxPoints) else ""
        return adresse.substring(0, debut) + java.net.IDN.toASCII(hote) + port + adresse.substring(fin)
    }
}

/** Ce que le serveur donne au début de la connexion : la page à ouvrir, et de quoi demander le résultat. */
data class DemandeConnexion(val urlPage: String, val jeton: String, val urlSondage: String) {
    /** Le jeton est un secret temporaire : il n'apparaît pas dans un journal. */
    override fun toString(): String = "DemandeConnexion(urlPage=…, jeton=…, urlSondage=…)"
}

/** Le compte, une fois la connexion acceptée : le serveur, le nom d'utilisateur et le mot de passe d'application. */
data class Identifiants(val serveur: String, val utilisateur: String, val motDePasse: String) {
    /** Le mot de passe d'application n'apparaît jamais dans un journal. */
    override fun toString(): String = "Identifiants(serveur=$serveur, utilisateur=$utilisateur, motDePasse=…)"
}

enum class GenreErreurConnexion {
    /** Pas de réseau, nom de serveur inconnu, pas de réponse à temps. */
    INTROUVABLE,

    /** Quelque chose répond à cette adresse, mais pas comme un serveur Nextcloud. */
    PAS_NEXTCLOUD,

    /** Un Nextcloud sans l'app Notes (ou une app Notes trop ancienne, sans l'API version 1). */
    SANS_NOTES,

    /** Le serveur refuse les identifiants. */
    REFUSE,
}

class ErreurConnexion(val genre: GenreErreurConnexion, cause: Throwable? = null) : Exception(genre.name, cause)

/**
 * La connexion par la page du serveur, ouverte dans le navigateur (« Login Flow v2 » de Nextcloud) :
 * 1. [demarrer] demande au serveur une page de connexion ;
 * 2. l'app ouvre cette page dans le navigateur et appelle [sonder] de temps en temps ;
 * 3. quand l'utilisateur a accepté, [sonder] rend les [Identifiants] (une seule fois) ;
 * 4. [verifierNotes] s'assure que l'app Notes est bien sur le serveur.
 * L'app ne voit jamais le vrai mot de passe : elle reçoit un mot de passe d'application.
 */
class FluxConnexion(private val http: Http) {

    /** [serveur] : une adresse rendue par [Adresse.normaliser]. */
    fun demarrer(serveur: String): DemandeConnexion {
        val reponse = envoyer(Requete("POST", "$serveur/index.php/login/v2", mapOf("Accept" to "application/json")))
        if (reponse.code != 200) throw ErreurConnexion(GenreErreurConnexion.PAS_NEXTCLOUD)
        val json = objet(reponse.corps)
        val sondage = json?.get("poll") as? JsonObject
        val page = json?.texte("login")
        val jeton = sondage?.texte("token")
        val urlSondage = sondage?.texte("endpoint")
        if (page == null || jeton.isNullOrEmpty() || urlSondage == null || !enHttps(page) || !enHttps(urlSondage)) {
            throw ErreurConnexion(GenreErreurConnexion.PAS_NEXTCLOUD)
        }
        return DemandeConnexion(page, jeton, urlSondage)
    }

    /** Rend les identifiants si l'utilisateur a accepté la connexion dans le navigateur, sinon null (à redemander plus tard). */
    fun sonder(demande: DemandeConnexion): Identifiants? {
        if (!enHttps(demande.urlSondage)) throw ErreurConnexion(GenreErreurConnexion.PAS_NEXTCLOUD)
        val reponse = envoyer(
            Requete(
                "POST", demande.urlSondage, mapOf("Accept" to "application/json"),
                corps = "token=" + URLEncoder.encode(demande.jeton, "UTF-8"),
                typeCorps = "application/x-www-form-urlencoded",
            ),
        )
        if (reponse.code == 404) return null
        if (reponse.code != 200) throw ErreurConnexion(GenreErreurConnexion.PAS_NEXTCLOUD)
        val json = objet(reponse.corps)
        val serveur = json?.texte("server")?.let { Adresse.normaliser(it) }
        val utilisateur = json?.texte("loginName")
        val motDePasse = json?.texte("appPassword")
        if (serveur == null || utilisateur.isNullOrEmpty() || motDePasse.isNullOrEmpty()) {
            throw ErreurConnexion(GenreErreurConnexion.PAS_NEXTCLOUD)
        }
        return Identifiants(serveur, utilisateur, motDePasse)
    }

    /**
     * Vérifie que le serveur a l'app Notes avec son API version 1, et rend la plus haute version 1.x
     * annoncée (« 1.3 »). La protection contre les changements des deux côtés demande au moins « 1.2 ».
     */
    fun verifierNotes(ident: Identifiants): String {
        val reponse = envoyer(
            Requete(
                "GET", "${ident.serveur}/ocs/v2.php/cloud/capabilities?format=json",
                mapOf(
                    "OCS-APIRequest" to "true",
                    "Accept" to "application/json",
                    "Authorization" to authBasic(ident.utilisateur, ident.motDePasse),
                ),
            ),
        )
        if (reponse.code == 401 || reponse.code == 403) throw ErreurConnexion(GenreErreurConnexion.REFUSE)
        if (reponse.code != 200) throw ErreurConnexion(GenreErreurConnexion.PAS_NEXTCLOUD)
        val capacites = ((objet(reponse.corps)?.get("ocs") as? JsonObject)?.get("data") as? JsonObject)?.get("capabilities") as? JsonObject
            ?: throw ErreurConnexion(GenreErreurConnexion.PAS_NEXTCLOUD)
        val versions = ((capacites["notes"] as? JsonObject)?.get("api_version") as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
        return plusHauteVersion1(versions) ?: throw ErreurConnexion(GenreErreurConnexion.SANS_NOTES)
    }

    /** Efface le mot de passe d'application sur le serveur (déconnexion). Au mieux : n'échoue jamais. */
    fun revoquer(ident: Identifiants) {
        try {
            http.executer(
                Requete(
                    "DELETE", "${ident.serveur}/ocs/v2.php/core/apppassword",
                    mapOf("OCS-APIRequest" to "true", "Authorization" to authBasic(ident.utilisateur, ident.motDePasse)),
                ),
            )
        } catch (e: Exception) {
            // Sans réseau, le mot de passe reste sur le serveur : l'utilisateur peut le retirer dans ses réglages Nextcloud.
        }
    }

    private fun envoyer(requete: Requete): Reponse = try {
        http.executer(requete)
    } catch (e: IOException) {
        throw ErreurConnexion(GenreErreurConnexion.INTROUVABLE, e)
    }

    private fun enHttps(url: String) = url.startsWith("https://", ignoreCase = true)

    private fun objet(texte: String): JsonObject? = try {
        Json.parseToJsonElement(texte) as? JsonObject
    } catch (e: Exception) {
        null
    }

    private fun JsonObject.texte(cle: String): String? = (this[cle] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun List<JsonElement>?.orEmpty(): List<JsonElement> = this ?: emptyList()

    companion object {
        /** La plus haute version « 1.x » d'une liste comme [« 0.2 », « 1.3 »], ou null s'il n'y en a pas. */
        fun plusHauteVersion1(versions: List<String>): String? = versions
            .mapNotNull { v ->
                val morceaux = v.trim().split('.')
                val majeure = morceaux.getOrNull(0)?.toIntOrNull()
                val mineure = morceaux.getOrNull(1)?.toIntOrNull() ?: 0
                if (majeure == 1) mineure else null
            }
            .maxOrNull()?.let { "1.$it" }
    }
}
