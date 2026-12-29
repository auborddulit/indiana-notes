package io.github.auborddulit.indiananotes.systeme

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ReseauTest {
    private val contexte: Context = ApplicationProvider.getApplicationContext()
    private val gestionnaire = contexte.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private fun reseauAvec(vararg capacites: Int): EtatReseau {
        val c = ShadowNetworkCapabilities.newInstance()
        capacites.forEach { shadowOf(c).addCapability(it) }
        shadowOf(gestionnaire).setNetworkCapabilities(gestionnaire.activeNetwork, c)
        return Reseau(contexte).etat.value
    }

    @Test fun `sans reseau`() {
        shadowOf(gestionnaire).setActiveNetworkInfo(null)
        assertEquals(EtatReseau(connecte = false, wifi = false), Reseau(contexte).etat.value)
    }

    @Test fun `un reseau compte n est pas du Wi-Fi`() {
        assertEquals(EtatReseau(connecte = true, wifi = false), reseauAvec(NetworkCapabilities.NET_CAPABILITY_INTERNET))
    }

    @Test fun `un reseau non compte vaut du Wi-Fi`() {
        assertEquals(
            EtatReseau(connecte = true, wifi = true),
            reseauAvec(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
        )
    }

    @Test fun `un reseau sans internet ne compte pas`() {
        assertEquals(EtatReseau(connecte = false, wifi = false), reseauAvec(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
    }
}
