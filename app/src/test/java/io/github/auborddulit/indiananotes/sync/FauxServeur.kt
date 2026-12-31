package io.github.auborddulit.indiananotes.sync

import io.github.auborddulit.kit.nextcloud.Http
import io.github.auborddulit.kit.nextcloud.Reponse
import io.github.auborddulit.kit.nextcloud.Requete
import io.github.auborddulit.kit.nextcloud.authBasic
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Un faux serveur Nextcloud, en mémoire, pour les tests. Il répond comme l'app serveur Notes
 * (`NotesApiController` et `Helper`) et comme la connexion « Login Flow v2 » :
 * empreinte par note, refus 412 quand « If-Match » ne correspond pas, liste élaguée par
 * « pruneBefore », 304 quand rien n'a changé, lecture seule, fichier occupé.
 *
 * Toutes les données sont inventées.
 */
class FauxServeur(
    val base: String = "https://nuage.example",
    val utilisateur: String = "camille",
    val motDePasse: String = "mot-de-passe-d-essai",
) : Http {

    class NoteF(
        val id: Long,
        var titre: String,
        var categorie: String,
        var contenu: String,
        var favori: Boolean,
        var modifie: Long,
        var lectureSeule: Boolean = false,
        var verrouillee: Boolean = false,
        var illisible: Boolean = false,
        /** Quand le serveur a vu la note changer pour la dernière fois (secondes). */
        var majLe: Long = 0,
    )

    val notes = LinkedHashMap<Long, NoteF>()

    /** L'heure du serveur, en secondes. Les tests la font avancer. */
    var maintenant = 1_800_000_000L
    private var prochainId = 100L

    /** Vrai : plus de réseau, chaque requête lève une IOException. */
    var panne = false

    /** Un code que le serveur répond à la place du reste, pour les requêtes que [codeForceSi] choisit. */
    var codeForce: Int? = null
    var codeForceSi: (Requete) -> Boolean = { true }

    /** Appelé quand la réponse est prête, juste avant qu'elle parte : pour jouer ce qui arrive « pendant » une requête. */
    var pendant: ((Requete) -> Unit)? = null

    /** Faux : l'app Notes n'est pas installée. */
    var appNotes = true
    var versionsApi = listOf("0.2", "1.3")

    /** Faux : serveur d'avant l'API 1.2, qui ne donne pas d'empreinte par note et ne regarde pas « If-Match ». */
    var avecEmpreintes = true

    /** Connexion par le navigateur. */
    val jeton = "jeton-d-essai-0123456789"
    var connexionAccordee = false
    var motDePasseRetire = false

    /** Toutes les requêtes reçues, dans l'ordre. */
    val requetes = ArrayList<Requete>()

    // ───────────────────────────── Ce que font « les autres » ─────────────────────────────

    fun ajouter(contenu: String, titre: String = contenu.lineSequence().first(), categorie: String = "", favori: Boolean = false, lectureSeule: Boolean = false): Long {
        val note = NoteF(prochainId++, titre, categorie, contenu, favori, maintenant, lectureSeule, majLe = maintenant)
        notes[note.id] = note
        return note.id
    }

    fun changerAilleurs(id: Long, contenu: String? = null, favori: Boolean? = null, categorie: String? = null, lectureSeule: Boolean? = null) {
        val note = notes.getValue(id)
        if (contenu != null) {
            note.contenu = contenu
            note.titre = contenu.lineSequence().first()
            note.modifie = maintenant
        }
        if (favori != null) note.favori = favori
        if (categorie != null) note.categorie = categorie
        if (lectureSeule != null) note.lectureSeule = lectureSeule
        note.majLe = maintenant
    }

    fun supprimerAilleurs(id: Long) {
        notes.remove(id)
    }

    fun avancer(secondes: Long = 60) {
        maintenant += secondes
    }

    fun empreinte(id: Long): String = empreinte(notes.getValue(id))

    fun compter(methode: String, fin: String = ""): Int = requetes.count { it.methode == methode && it.url.substringBefore('?').endsWith(fin) }

    fun derniere(methode: String): Requete = requetes.last { it.methode == methode }

    // ─────────────────────────────────── Le serveur ───────────────────────────────────

    override fun executer(requete: Requete): Reponse {
        requetes += requete
        if (panne) throw IOException("panne de réseau simulée")
        val reponse = repondre(requete)
        pendant?.invoke(requete)
        return reponse
    }

    private fun repondre(requete: Requete): Reponse {
        codeForce?.let { if (codeForceSi(requete)) return Reponse(it, emptyMap(), "") }
        if (!requete.url.startsWith("$base/")) return vide(404)
        val chemin = requete.url.removePrefix(base).substringBefore('?')
        val question = requete.url.substringAfter('?', "")

        if (requete.methode == "POST" && chemin == "/index.php/login/v2") {
            return json(200, buildJsonObject {
                putJsonObject("poll") {
                    put("token", jeton)
                    put("endpoint", "$base/login/v2/poll")
                }
                put("login", "$base/login/v2/flow/page-d-essai")
            }.toString())
        }
        if (requete.methode == "POST" && chemin == "/login/v2/poll") {
            if (requete.corps != "token=$jeton" || !connexionAccordee) return vide(404)
            // Le serveur ne donne les identifiants qu'une seule fois.
            connexionAccordee = false
            return json(200, buildJsonObject {
                put("server", base)
                put("loginName", utilisateur)
                put("appPassword", motDePasse)
            }.toString())
        }

        val auth = requete.entetes.entries.firstOrNull { it.key.equals("Authorization", ignoreCase = true) }?.value
        if (motDePasseRetire || auth != authBasic(utilisateur, motDePasse)) return vide(401)

        if (requete.methode == "GET" && chemin == "/ocs/v2.php/cloud/capabilities") {
            return json(200, buildJsonObject {
                putJsonObject("ocs") {
                    putJsonObject("meta") { put("status", "ok") }
                    putJsonObject("data") {
                        putJsonObject("capabilities") {
                            putJsonObject("core") { put("pollinterval", 60) }
                            if (appNotes) putJsonObject("notes") {
                                putJsonArray("api_version") { versionsApi.forEach { add(JsonPrimitive(it)) } }
                                put("version", "4.11.0")
                            }
                        }
                    }
                }
            }.toString())
        }
        if (requete.methode == "DELETE" && chemin == "/ocs/v2.php/core/apppassword") {
            motDePasseRetire = true
            return vide(200)
        }

        val api = "/index.php/apps/notes/api/v1/notes"
        if (!appNotes || !chemin.startsWith(api)) return vide(404)
        val reste = chemin.removePrefix(api)
        if (reste.isEmpty()) {
            return when (requete.methode) {
                "GET" -> liste(requete, question)
                "POST" -> creer(requete)
                else -> vide(405)
            }
        }
        val id = reste.removePrefix("/").toLongOrNull() ?: return vide(404)
        val note = notes[id] ?: return json(404, """{"errorType":"Exception"}""")
        return when (requete.methode) {
            "GET" -> json(200, enJson(note).toString(), mapOf("etag" to "\"${empreinte(note)}\""))
            "PUT" -> modifier(requete, note)
            "DELETE" -> when {
                note.lectureSeule -> vide(403)
                note.verrouillee -> vide(423)
                else -> {
                    notes.remove(id)
                    json(200, "[]")
                }
            }
            else -> vide(405)
        }
    }

    private fun liste(requete: Requete, question: String): Reponse {
        val elagueAvant = question.split('&').firstOrNull { it.startsWith("pruneBefore=") }?.substringAfter('=')?.toLongOrNull() ?: 0
        val corps = buildJsonArray {
            for (note in notes.values) {
                val elaguee = elagueAvant != 0L && note.majLe < elagueAvant
                when {
                    elaguee -> add(buildJsonObject { put("id", note.id) })
                    note.illisible -> add(buildJsonObject {
                        put("id", note.id)
                        put("modified", note.modifie)
                        put("title", note.titre)
                        put("category", note.categorie)
                        put("content", "Erreur : ce fichier ne peut pas être lu.")
                        put("favorite", false)
                        put("error", true)
                        put("errorType", "Exception")
                    })
                    else -> add(enJson(note))
                }
            }
        }.toString()
        val empreinte = "\"${md5(corps)}\""
        val entetes = mapOf(
            "etag" to empreinte,
            "last-modified" to DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.ofEpochSecond(maintenant).atOffset(ZoneOffset.UTC)),
            "x-notes-api-versions" to versionsApi.joinToString(", "),
        )
        val connue = requete.entetes.entries.firstOrNull { it.key.equals("If-None-Match", ignoreCase = true) }?.value
        if (connue != null && connue == empreinte) return Reponse(304, entetes, "")
        return json(200, corps, entetes)
    }

    private fun creer(requete: Requete): Reponse {
        val recu = Json.parseToJsonElement(requete.corps ?: "{}") as JsonObject
        val note = NoteF(
            id = prochainId++,
            titre = recu.texte("title") ?: "",
            categorie = recu.texte("category") ?: "",
            contenu = recu.texte("content") ?: "",
            favori = recu.booleen("favorite") ?: false,
            modifie = recu.nombre("modified")?.takeIf { it != 0L } ?: maintenant,
            majLe = maintenant,
        )
        notes[note.id] = note
        return json(200, enJson(note).toString())
    }

    private fun modifier(requete: Requete, note: NoteF): Reponse {
        val attendue = requete.entetes.entries.firstOrNull { it.key.equals("If-Match", ignoreCase = true) }?.value
        // Comme le vrai serveur : l'empreinte se compare avec ses guillemets.
        if (avecEmpreintes && attendue != null && "\"${empreinte(note)}\"" !in attendue.split(Regex(",\\s*"))) {
            return json(412, enJson(note).toString())
        }
        if (note.verrouillee) return vide(423)
        val recu = Json.parseToJsonElement(requete.corps ?: "{}") as JsonObject
        val contenu = recu.texte("content")
        val titre = recu.texte("title")
        val categorie = recu.texte("category")
        val ecrit = (contenu != null && contenu != note.contenu) || (titre != null && titre != note.titre) || (categorie != null && categorie != note.categorie)
        if (note.lectureSeule && ecrit) return json(403, """{"errorType":"Exception"}""")
        val avant = empreinte(note)
        contenu?.let { note.contenu = it }
        recu.nombre("modified")?.let { note.modifie = it }
        titre?.let { note.titre = it }
        categorie?.let { note.categorie = it }
        recu.booleen("favorite")?.let { note.favori = it }
        if (empreinte(note) != avant) note.majLe = maintenant
        return json(200, enJson(note).toString())
    }

    private fun enJson(note: NoteF) = buildJsonObject {
        put("id", note.id)
        if (avecEmpreintes) {
            put("etag", empreinte(note))
            put("readonly", note.lectureSeule)
        }
        put("content", note.contenu)
        put("title", note.titre)
        put("category", note.categorie)
        put("favorite", note.favori)
        put("modified", note.modifie)
        // Un champ que l'app ne connaît pas : il doit être ignoré sans erreur.
        put("internalPath", "/Notes/essai.md")
    }

    private fun empreinte(note: NoteF): String =
        md5(listOf(note.id, note.titre, note.categorie, note.contenu, note.favori, note.modifie).joinToString("\u0000"))

    private fun md5(texte: String): String =
        MessageDigest.getInstance("MD5").digest(texte.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun json(code: Int, corps: String, entetes: Map<String, String> = emptyMap()) =
        Reponse(code, entetes + ("content-type" to "application/json; charset=utf-8"), corps)

    private fun vide(code: Int) = Reponse(code, emptyMap(), "")

    private fun JsonObject.texte(cle: String): String? = (this[cle] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.nombre(cle: String): Long? = (this[cle] as? JsonPrimitive)?.longOrNull
    private fun JsonObject.booleen(cle: String): Boolean? = (this[cle] as? JsonPrimitive)?.booleanOrNull
}
