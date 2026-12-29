package io.github.auborddulit.indiananotes.systeme

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Le réseau du téléphone à un instant donné.
 * @property connecte vrai s'il y a un réseau
 * @property wifi vrai si ce réseau n'est pas compté (Wi-Fi le plus souvent) : c'est ce que demande
 *   le réglage « Synchroniser seulement en Wi-Fi »
 */
data class EtatReseau(val connecte: Boolean, val wifi: Boolean)

/**
 * Suit le réseau du téléphone. Un réseau sans accès à Internet compte comme un réseau : le
 * serveur Nextcloud peut être à la maison, sur le même Wi-Fi.
 */
class Reseau(context: Context) {
    private val gestionnaire = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _etat = MutableStateFlow(actuel())

    val etat: StateFlow<EtatReseau> = _etat.asStateFlow()

    init {
        try {
            gestionnaire?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capacites: NetworkCapabilities) {
                    _etat.value = lire(capacites)
                }

                override fun onLost(network: Network) {
                    _etat.value = actuel()
                }

                override fun onUnavailable() {
                    _etat.value = EtatReseau(connecte = false, wifi = false)
                }
            })
        } catch (e: Exception) {
            // Sans suivi possible, on garde l'état lu au lancement : les essais de synchronisation diront le reste.
        }
    }

    private fun actuel(): EtatReseau = try {
        val capacites = gestionnaire?.let { it.getNetworkCapabilities(it.activeNetwork) }
        if (capacites == null) EtatReseau(connecte = false, wifi = false) else lire(capacites)
    } catch (e: Exception) {
        EtatReseau(connecte = false, wifi = false)
    }

    private fun lire(capacites: NetworkCapabilities): EtatReseau {
        val connecte = capacites.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        return EtatReseau(connecte, connecte && capacites.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
    }
}
