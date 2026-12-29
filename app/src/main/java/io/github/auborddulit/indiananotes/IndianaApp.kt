package io.github.auborddulit.indiananotes

import android.app.Application
import android.content.Context
import io.github.auborddulit.indiananotes.donnees.Reglages
import io.github.auborddulit.indiananotes.systeme.Session

/**
 * L'app, telle qu'Android la démarre : elle tient ce qui doit vivre plus longtemps qu'un écran,
 * les réglages et la session (compte, notes, synchronisation).
 */
class IndianaApp : Application() {
    lateinit var reglages: Reglages
    lateinit var session: Session

    override fun onCreate() {
        super.onCreate()
        reglages = Reglages(this)
        session = Session(this, reglages)
    }
}

/** L'app, depuis n'importe quel écran ou service. */
val Context.indiana: IndianaApp get() = applicationContext as IndianaApp
