package io.github.auborddulit.indiananotes.sync

import io.github.auborddulit.kit.nextcloud.Http
import io.github.auborddulit.kit.nextcloud.Reponse
import io.github.auborddulit.kit.nextcloud.Requete
import io.github.auborddulit.kit.nextcloud.authBasic
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** Le serveur a répondu par un code inattendu ([code]), ou par une réponse illisible. */
class ErreurServeur(val code: Int) : IOException("Réponse $code du serveur")

/** Une note telle que le serveur la décrit. */
data class NoteServeur(
    val id: Long,
    val etag: String?,
    val lectureSeule: Boolean,
    val titre: String,
    val categorie: String,
    val contenu: String,
    val favori: Boolean,
    val modifie: Long,
)

/** Réponse à la demande de la liste des notes. */
sealed interface ListeNotes {
    /** Rien n'a changé depuis la dernière fois (réponse 304). */
    object Inchangee : ListeNotes

    /**
     * @property completes les notes créées ou changées depuis la dernière fois, en entier
     * @property tousLesIds les numéros de toutes les notes du serveur : une note absente d'ici y a été supprimée
     * @property etag empreinte de la liste, à renvoyer telle quelle la prochaine fois
     * @property dernierModifie l'heure du serveur (secondes), à renvoyer la prochaine fois ; 0 si inconnue
     */
    class Recue(
        val completes: List<NoteServeur>,
        val tousLesIds: Set<Long>,
        val etag: String?,
        val dernierModifie: Long,
    ) : ListeNotes
}

/** Les champs d'une note à changer sur le serveur : seuls ceux qui ne sont pas null sont envoyés. */
data class Champs(
    val titre: String? = null,
    val contenu: String? = null,
    val categorie: String? = null,
    val favori: Boolean? = null,
    val modifie: Long? = null,
)

/** Réponse à l'envoi d'un changement. */
sealed interface ResultatEnvoi {
    class Ok(val note: NoteServeur) : ResultatEnvoi

    /** La note n'existe plus sur le serveur (404). */
    object Absente : ResultatEnvoi

    /** La note a changé sur le serveur entre-temps (412) : [serveur] est sa version actuelle. Rien n'a été écrit. */
    class Conflit(val serveur: NoteServeur) : ResultatEnvoi

    /** La note est en lecture seule sur le serveur (403). */
    object LectureSeule : ResultatEnvoi

    /** Le fichier de la note est occupé (423) : à retenter plus tard. */
    object Verrouillee : ResultatEnvoi
}

/**
 * L'API de l'app serveur Notes, version 1, comme l'utilise Nextcloud Notes pour Android
 * (`NotesAPI_1_0` du code d'origine), avec en plus l'en-tête « If-Match » de l'API 1.2, qui empêche
 * d'écraser sans le savoir une note changée ailleurs.
 *
 * Une panne de réseau lève une [IOException] ; un code de réponse imprévu, une [ErreurServeur].
 */
class ApiNotes(private val http: Http, serveur: String, utilisateur: String, motDePasse: String) {

    private val base = "$serveur/index.php/apps/notes/api/v1"
    private val auth = authBasic(utilisateur, motDePasse)

    /**
     * La liste des notes. [elagueAvant] : l'heure du serveur reçue la dernière fois (les notes
     * inchangées depuis sont réduites à leur numéro) ; [etag] : l'empreinte reçue la dernière fois.
     */
    fun lister(elagueAvant: Long, etag: String?): ListeNotes {
        val entetes = if (etag != null) mapOf("If-None-Match" to etag) else emptyMap()
        val reponse = http.executer(requete("GET", "/notes?pruneBefore=$elagueAvant", entetes = entetes))
        if (reponse.code == 304) return ListeNotes.Inchangee
        if (reponse.code != 200) throw ErreurServeur(reponse.code)
        val tableau = try {
            Json.parseToJsonElement(reponse.corps) as? JsonArray
        } catch (e: Exception) {
            null
        } ?: throw ErreurServeur(reponse.code)
        val completes = ArrayList<NoteServeur>()
        val ids = HashSet<Long>()
        for (element in tableau) {
            val objet = element as? JsonObject ?: continue
            val id = objet.nombre("id") ?: continue
            ids += id
            // Sans date, la note est réduite à son numéro : elle n'a pas changé.
            if (objet.nombre("modified") == null) continue
            // Note illisible sur le serveur : son « contenu » est un message d'erreur, à ne pas garder.
            if (objet.booleen("error") == true) continue
            completes += note(objet) ?: continue
        }
        return ListeNotes.Recue(completes, ids, reponse.entete("etag"), secondes(reponse.entete("last-modified")))
    }

    /** Une note, ou null si elle n'existe plus sur le serveur. */
    fun lire(id: Long): NoteServeur? {
        val reponse = http.executer(requete("GET", "/notes/$id"))
        if (reponse.code == 404) return null
        if (reponse.code != 200) throw ErreurServeur(reponse.code)
        return noteDe(reponse)
    }

    fun creer(titre: String, contenu: String, categorie: String, favori: Boolean, modifie: Long): NoteServeur {
        val corps = buildJsonObject {
            put("title", titre)
            put("content", contenu)
            put("category", categorie)
            put("favorite", favori)
            put("modified", modifie)
        }
        val reponse = http.executer(requete("POST", "/notes", corps = corps.toString()))
        if (reponse.code != 200) throw ErreurServeur(reponse.code)
        return noteDe(reponse)
    }

    /**
     * Change une note. [etag] : l'empreinte connue de la note ; si la note a changé sur le serveur
     * depuis, rien n'est écrit et la réponse est [ResultatEnvoi.Conflit]. Sans empreinte (serveur
     * d'avant l'API 1.2), le changement est écrit sans vérification.
     */
    fun modifier(id: Long, etag: String?, champs: Champs): ResultatEnvoi {
        val corps = buildJsonObject {
            champs.titre?.let { put("title", it) }
            champs.contenu?.let { put("content", it) }
            champs.categorie?.let { put("category", it) }
            champs.favori?.let { put("favorite", it) }
            champs.modifie?.let { put("modified", it) }
        }
        // Le serveur compare avec l'empreinte entre guillemets, comme un ETag HTTP.
        val entetes = if (etag != null) mapOf("If-Match" to "\"$etag\"") else emptyMap()
        val reponse = http.executer(requete("PUT", "/notes/$id", entetes = entetes, corps = corps.toString()))
        return when (reponse.code) {
            200 -> ResultatEnvoi.Ok(noteDe(reponse))
            404 -> ResultatEnvoi.Absente
            412 -> ResultatEnvoi.Conflit(noteDe(reponse))
            403 -> ResultatEnvoi.LectureSeule
            423 -> ResultatEnvoi.Verrouillee
            else -> throw ErreurServeur(reponse.code)
        }
    }

    /** Vrai si la note n'est plus sur le serveur (supprimée, ou déjà partie) ; faux si le serveur refuse pour l'instant. */
    fun supprimer(id: Long): Boolean {
        val reponse = http.executer(requete("DELETE", "/notes/$id"))
        return when (reponse.code) {
            200, 404 -> true
            403, 423 -> false
            else -> throw ErreurServeur(reponse.code)
        }
    }

    private fun requete(methode: String, chemin: String, entetes: Map<String, String> = emptyMap(), corps: String? = null) = Requete(
        methode, base + chemin,
        mapOf("Accept" to "application/json", "Authorization" to auth) + entetes,
        corps, if (corps != null) "application/json; charset=utf-8" else null,
    )

    private fun noteDe(reponse: Reponse): NoteServeur {
        val objet = try {
            Json.parseToJsonElement(reponse.corps) as? JsonObject
        } catch (e: Exception) {
            null
        }
        return objet?.let { note(it) } ?: throw ErreurServeur(reponse.code)
    }

    /** Lit une note. Les champs inconnus sont ignorés, les champs absents prennent leur valeur par défaut. */
    private fun note(o: JsonObject): NoteServeur? {
        val id = o.nombre("id") ?: return null
        return NoteServeur(
            id = id,
            etag = o.texte("etag")?.takeIf { it.isNotEmpty() },
            lectureSeule = o.booleen("readonly") ?: false,
            titre = o.texte("title") ?: "",
            categorie = o.texte("category") ?: "",
            contenu = o.texte("content") ?: "",
            favori = o.booleen("favorite") ?: false,
            modifie = o.nombre("modified") ?: 0,
        )
    }

    private fun JsonObject.texte(cle: String): String? = (this[cle] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.nombre(cle: String): Long? = (this[cle] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
    private fun JsonObject.booleen(cle: String): Boolean? = (this[cle] as? JsonPrimitive)?.booleanOrNull

    /** « Tue, 29 Dec 2026 13:00:00 GMT » → secondes depuis 1970 ; 0 si absent ou illisible. */
    private fun secondes(date: String?): Long = try {
        if (date == null) 0 else ZonedDateTime.parse(date.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond()
    } catch (e: Exception) {
        0
    }
}
