package io.github.auborddulit.indiananotes.donnees

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.auborddulit.indiananotes.sync.DemandeConnexion
import io.github.auborddulit.indiananotes.sync.Identifiants
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

/** Ce qui chiffre et déchiffre. Séparé du [Coffre] pour pouvoir l'essayer sans téléphone. */
internal interface Chiffre {
    /** Rend le texte chiffré, ou null si le téléphone ne peut pas chiffrer. */
    fun chiffrer(clair: String): String?

    /** Rend le texte d'origine, ou null s'il est illisible (clé perdue, texte abîmé). */
    fun dechiffrer(chiffre: String): String?
}

/**
 * Chiffrement AES-GCM avec une clé gardée par Android (« Android Keystore ») : la clé ne sort
 * jamais du téléphone et l'app elle-même ne peut pas la lire, seulement s'en servir.
 */
internal class ChiffreAndroid : Chiffre {

    private fun cle(): SecretKey {
        val magasin = KeyStore.getInstance(MAGASIN).apply { load(null) }
        (magasin.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generateur = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, MAGASIN)
        generateur.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generateur.generateKey()
    }

    @Synchronized
    override fun chiffrer(clair: String): String? = try {
        val chiffreur = Cipher.getInstance(TRANSFORMATION)
        chiffreur.init(Cipher.ENCRYPT_MODE, cle())
        val vecteur = chiffreur.iv
        val donnees = chiffreur.doFinal(clair.toByteArray(Charsets.UTF_8))
        // Le vecteur d'initialisation (pas secret) est rangé devant le texte chiffré.
        Base64.encodeToString(byteArrayOf(vecteur.size.toByte()) + vecteur + donnees, Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }

    @Synchronized
    override fun dechiffrer(chiffre: String): String? = try {
        val tout = Base64.decode(chiffre, Base64.NO_WRAP)
        val taille = tout[0].toInt()
        val chiffreur = Cipher.getInstance(TRANSFORMATION)
        chiffreur.init(Cipher.DECRYPT_MODE, cle(), GCMParameterSpec(128, tout, 1, taille))
        String(chiffreur.doFinal(tout, 1 + taille, tout.size - 1 - taille), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val MAGASIN = "AndroidKeyStore"
        const val ALIAS = "indiana_coffre"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

/**
 * Ce qui doit rester secret : le compte (adresse du serveur, nom d'utilisateur, mot de passe
 * d'application) et la demande de connexion en cours. Tout est chiffré avant d'être écrit dans le
 * fichier de préférences « coffre » ; rien n'est écrit en clair, rien n'est mis dans un journal.
 *
 * Si le téléphone ne sait pas chiffrer (cas très rare), rien n'est écrit : le compte reste en
 * mémoire jusqu'à la fermeture de l'app, et il faudra se reconnecter à l'ouverture suivante.
 */
class Coffre internal constructor(
    private val prefs: SharedPreferences,
    private val chiffre: Chiffre,
    private val horloge: () -> Long = { System.currentTimeMillis() },
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(FICHIER, Context.MODE_PRIVATE),
        ChiffreAndroid(),
    )

    private var compteEnMemoire: Identifiants? = null
    private var demandeEnMemoire: Pair<DemandeConnexion, Long>? = null

    /** Le compte connecté, ou null s'il n'y en a pas ou s'il est illisible (il faudra se reconnecter). */
    @Synchronized
    fun compte(): Identifiants? {
        compteEnMemoire?.let { return it }
        val json = lire(COMPTE) ?: return null
        val serveur = json.optString("serveur")
        val utilisateur = json.optString("utilisateur")
        val motDePasse = json.optString("motDePasse")
        if (serveur.isEmpty() || utilisateur.isEmpty() || motDePasse.isEmpty()) return null
        return Identifiants(serveur, utilisateur, motDePasse).also { compteEnMemoire = it }
    }

    @Synchronized
    fun garderCompte(ident: Identifiants) {
        compteEnMemoire = ident
        ecrire(COMPTE, JSONObject().put("serveur", ident.serveur).put("utilisateur", ident.utilisateur).put("motDePasse", ident.motDePasse))
    }

    /** La demande de connexion en attente et son heure limite (en millisecondes) ; null s'il n'y en a pas ou si elle a expiré. */
    @Synchronized
    fun demande(): Pair<DemandeConnexion, Long>? {
        val gardee = demandeEnMemoire ?: lire(DEMANDE)?.let { json ->
            val page = json.optString("urlPage")
            val jeton = json.optString("jeton")
            val sondage = json.optString("urlSondage")
            val expireA = json.optLong("expireA")
            if (page.isEmpty() || jeton.isEmpty() || sondage.isEmpty()) null else DemandeConnexion(page, jeton, sondage) to expireA
        }
        if (gardee == null) return null
        if (gardee.second <= horloge()) {
            oublierDemande()
            return null
        }
        demandeEnMemoire = gardee
        return gardee
    }

    @Synchronized
    fun garderDemande(demande: DemandeConnexion, expireA: Long) {
        demandeEnMemoire = demande to expireA
        ecrire(
            DEMANDE,
            JSONObject().put("urlPage", demande.urlPage).put("jeton", demande.jeton).put("urlSondage", demande.urlSondage).put("expireA", expireA),
        )
    }

    @Synchronized
    fun oublierDemande() {
        demandeEnMemoire = null
        prefs.edit().remove(DEMANDE).apply()
    }

    /** Déconnexion : le compte et la demande en cours sont oubliés. */
    @Synchronized
    fun toutOublier() {
        compteEnMemoire = null
        demandeEnMemoire = null
        prefs.edit().clear().apply()
    }

    private fun ecrire(cle: String, json: JSONObject) {
        val chiffree = chiffre.chiffrer(json.toString())
        // Jamais en clair : si le chiffrement échoue, on n'écrit rien du tout.
        if (chiffree == null) prefs.edit().remove(cle).apply() else prefs.edit().putString(cle, chiffree).apply()
    }

    private fun lire(cle: String): JSONObject? = try {
        prefs.getString(cle, null)?.let { chiffre.dechiffrer(it) }?.let { JSONObject(it) }
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val FICHIER = "coffre"
        const val COMPTE = "compte"
        const val DEMANDE = "demande"
    }
}
