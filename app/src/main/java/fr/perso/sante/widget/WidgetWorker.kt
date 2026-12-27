package fr.perso.sante.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import fr.perso.sante.data.HealthRepository
import fr.perso.sante.ui.Reglages
import java.util.concurrent.TimeUnit

/**
 * Relit Health Connect toutes les 30 minutes pour le widget, même appli fermée.
 * Sans la permission « lecture en arrière-plan », il ne fait rien : le widget garde
 * les dernières valeurs lues quand l'appli était ouverte.
 */
class WidgetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        Reglages.charger(ctx)
        fr.perso.sante.data.PeseesManuelles.charger(ctx)
        fr.perso.sante.data.PeseesImportees.charger(ctx)
        fr.perso.sante.data.HistoriqueImporte.charger(ctx)
        if (!HealthRepository.isAvailable(ctx)) return Result.success()
        runCatching {
            val repo = HealthRepository(ctx)
            if (repo.arrierePlanAutorise()) {
                runCatching { publierWidget(ctx, repo.resumeWidget()) }
                runCatching { Alertes.verifier(ctx, repo) }
            }
        }
        return Result.success()
    }

    companion object {
        private const val NOM = "widget_sante"

        fun planifier(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NOM,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WidgetWorker>(30, TimeUnit.MINUTES).build(),
            )
        }

        fun maintenant(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "${NOM}_maintenant",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<WidgetWorker>().build(),
            )
        }
    }
}
