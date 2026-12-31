package io.github.auborddulit.indiananotes.systeme

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.auborddulit.indiananotes.IndianaApp
import io.github.auborddulit.indiananotes.donnees.Preferences
import io.github.auborddulit.indiananotes.indiana
import io.github.auborddulit.kit.EtatConnexion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class IndianaAppTest {
    @Test fun `l app demarre sans compte et sans planter`() {
        val contexte: Context = ApplicationProvider.getApplicationContext()
        assertTrue(contexte is IndianaApp)
        val app = contexte.indiana
        assertEquals(Preferences(), app.reglages.valeurs.value)
        assertNull(app.session.compte.value)
        assertEquals(EtatConnexion.Saisie(), app.session.pilote.etat.value)
        assertTrue(app.session.depot.notes.value.isEmpty())
        app.session.arreter()
    }
}
