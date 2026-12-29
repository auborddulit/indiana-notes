package io.github.auborddulit.indiananotes.systeme

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.auborddulit.indiananotes.IndianaApp
import java.util.concurrent.TimeUnit

/** Ce qui réveille la synchronisation quand l'app n'est pas à l'écran. */
interface Planification {
    /** Une synchronisation de temps en temps, tant qu'un compte est connecté. */
    fun periodique(wifiSeulement: Boolean)

    /** Des changements attendent : une synchronisation dès qu'il y a du réseau, même si l'app est fermée entre-temps. */
    fun bientot(wifiSeulement: Boolean)

    /** Déconnexion : plus rien n'est prévu. */
    fun arreter()
}

/**
 * La synchronisation en arrière-plan, lancée par Android (WorkManager) : elle ne tourne que
 * lorsqu'il y a du réseau, et seulement en Wi-Fi si le réglage le demande.
 */
class TravailSynchro(context: Context, parametres: WorkerParameters) : CoroutineWorker(context, parametres) {

    override suspend fun doWork(): Result {
        val session = (applicationContext as? IndianaApp)?.session ?: return Result.success()
        val reussi = session.synchroniserEnArrierePlan()
        // Le passage régulier reviendra de lui-même ; le passage unique réessaie quelques fois, de plus en plus tard.
        return if (reussi || PERIODIQUE in tags || runAttemptCount >= ESSAIS) Result.success() else Result.retry()
    }

    companion object {
        const val PERIODIQUE = "synchro-periodique"
        const val BIENTOT = "synchro-bientot"

        /** Délai avant le passage unique, en secondes : l'app, si elle est encore ouverte, aura synchronisé avant. */
        const val DELAI_BIENTOT = 20L
        private const val ESSAIS = 5
    }
}

/** [Planification] avec WorkManager (bibliothèque libre d'Android, sans service Google). */
class PlanificationAndroid(context: Context) : Planification {
    private val contexte = context.applicationContext

    private fun contraintes(wifiSeulement: Boolean) = Constraints.Builder()
        .setRequiredNetworkType(if (wifiSeulement) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()

    override fun periodique(wifiSeulement: Boolean) = sansPlanter {
        val travail = PeriodicWorkRequestBuilder<TravailSynchro>(1, TimeUnit.HOURS)
            .setConstraints(contraintes(wifiSeulement))
            .addTag(TravailSynchro.PERIODIQUE)
            .build()
        WorkManager.getInstance(contexte).enqueueUniquePeriodicWork(TravailSynchro.PERIODIQUE, ExistingPeriodicWorkPolicy.UPDATE, travail)
    }

    override fun bientot(wifiSeulement: Boolean) = sansPlanter {
        val travail = OneTimeWorkRequestBuilder<TravailSynchro>()
            .setConstraints(contraintes(wifiSeulement))
            .setInitialDelay(TravailSynchro.DELAI_BIENTOT, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .addTag(TravailSynchro.BIENTOT)
            .build()
        WorkManager.getInstance(contexte).enqueueUniqueWork(TravailSynchro.BIENTOT, ExistingWorkPolicy.REPLACE, travail)
    }

    override fun arreter() = sansPlanter {
        WorkManager.getInstance(contexte).cancelUniqueWork(TravailSynchro.PERIODIQUE)
        WorkManager.getInstance(contexte).cancelUniqueWork(TravailSynchro.BIENTOT)
    }

    // WorkManager indisponible (cas des essais sans téléphone) : l'app marche sans arrière-plan.
    private inline fun sansPlanter(action: () -> Unit) {
        try {
            action()
        } catch (e: Exception) {
        }
    }
}
