package io.github.auborddulit.indiananotes

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.indiananotes.ui.Appli
import io.github.auborddulit.indiananotes.ui.Garde
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitTheme
import io.github.auborddulit.kit.LangueAppli

/** L'état du verrou, gardé tant que l'app est en mémoire : au lancement, elle est verrouillée. */
private object Verrou {
    var ouvert = false
    var quitteeA = 0L
}

/** Au-delà de ce temps passé hors de l'app, le code ou l'empreinte est redemandé. */
private const val DELAI_VERROU_MS = 60_000L

class MainActivity : ComponentActivity() {
    private var verrouille by mutableStateOf(false)
    private var texteRecu by mutableStateOf<String?>(null)
    private var demandeEnCours = false

    private val codeDuTelephone = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultat ->
        demandeEnCours = false
        if (resultat.resultCode == Activity.RESULT_OK) deverrouiller()
    }

    private val clavier: KeyguardManager? get() = getSystemService(KeyguardManager::class.java)
    private val verrouPossible: Boolean get() = clavier?.isDeviceSecure == true

    /** Avant Android 13, le kit applique lui-même la langue choisie dans les réglages. */
    override fun attachBaseContext(base: Context) = super.attachBaseContext(LangueAppli.habiller(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = indiana
        val garde = ViewModelProvider(this)[Garde::class.java]
        verrouille = doitVerrouiller()
        if (savedInstanceState == null) lire(intent)
        setContent {
            val prefs by app.reglages.valeurs.collectAsStateWithLifecycle()
            // Avec le verrou, le contenu des notes ne paraît ni dans les captures d'écran ni dans la liste des apps récentes.
            LaunchedEffect(prefs.verrouiller) {
                if (prefs.verrouiller) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                if (prefs.verrouiller) Verrou.ouvert = !verrouille
            }
            KitTheme(mode = prefs.theme, accent = prefs.accent) {
                val sombre = Kit.couleurs.sombre
                // Les icônes de la barre d'état suivent le thème choisi dans l'app, pas seulement celui du téléphone.
                LaunchedEffect(sombre) {
                    val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { sombre }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                Appli(
                    app, garde, verrouille = verrouille, verrouPossible = verrouPossible, onDeverrouiller = ::demander,
                    texteRecu = texteRecu, onTexteLu = { texteRecu = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lire(intent)
    }

    /** Un texte partagé depuis une autre app (« Partager » puis Indiana Notes). */
    private fun lire(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val texte = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            val sujet = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
            val tout = if (sujet.isNotEmpty() && !texte.startsWith(sujet)) "$sujet\n$texte" else texte
            if (tout.isNotBlank()) texteRecu = tout
        }
    }

    override fun onStart() {
        super.onStart()
        if (doitVerrouiller()) {
            verrouille = true
            demander()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) Verrou.quitteeA = SystemClock.elapsedRealtime()
    }

    private fun doitVerrouiller(): Boolean {
        if (!indiana.reglages.valeurs.value.verrouiller || !verrouPossible) return false
        if (verrouille || !Verrou.ouvert) return true
        val absence = SystemClock.elapsedRealtime() - Verrou.quitteeA
        return Verrou.quitteeA != 0L && absence > DELAI_VERROU_MS
    }

    private fun deverrouiller() {
        Verrou.ouvert = true
        Verrou.quitteeA = 0L
        verrouille = false
    }

    /** Demande le code, le schéma ou l'empreinte du téléphone. Rien n'est gardé par l'app : c'est Android qui vérifie. */
    private fun demander() {
        if (demandeEnCours) return
        val clavier = clavier
        if (clavier == null || !clavier.isDeviceSecure) {
            deverrouiller()
            return
        }
        demandeEnCours = true
        if (Build.VERSION.SDK_INT >= 29) {
            demanderEmpreinteOuCode()
        } else {
            @Suppress("DEPRECATION")
            val demande = clavier.createConfirmDeviceCredentialIntent(getString(R.string.verrou_titre), null)
            if (demande == null) { demandeEnCours = false; deverrouiller() } else codeDuTelephone.launch(demande)
        }
    }

    @RequiresApi(29)
    private fun demanderEmpreinteOuCode() {
        val invite = BiometricPrompt.Builder(this).setTitle(getString(R.string.verrou_titre))
        if (Build.VERSION.SDK_INT >= 30) {
            invite.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            invite.setDeviceCredentialAllowed(true)
        }
        try {
            invite.build().authenticate(
                CancellationSignal(), mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        demandeEnCours = false
                        deverrouiller()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        // Annulé ou impossible : l'app reste verrouillée, le bouton « Déverrouiller » redemande.
                        demandeEnCours = false
                    }
                },
            )
        } catch (_: RuntimeException) {
            demandeEnCours = false
        }
    }
}
