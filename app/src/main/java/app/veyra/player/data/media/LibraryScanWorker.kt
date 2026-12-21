package app.veyra.player.data.media

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.veyra.player.data.prefs.UserPreferencesRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

class LibraryScanWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams), KoinComponent {

    private val libraryRepo: MediaLibraryRepository by inject()
    private val prefsRepo: UserPreferencesRepository by inject()

    override suspend fun doWork(): Result {
        return try {
            libraryRepo.scanDeviceVideos()
            prefsRepo.setLastLibraryScanMs(System.currentTimeMillis())
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "veyra_periodic_library_scan"
        private const val IMMEDIATE_WORK_NAME = "veyra_immediate_library_scan"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<LibraryScanWorker>(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun enqueueNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<LibraryScanWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
