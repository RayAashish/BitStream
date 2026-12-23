package app.veyra.player

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import app.veyra.player.data.media.LibraryScanWorker
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.data.youtube.YouTubeStreamExtractor
import app.veyra.player.di.appModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class VeyraApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        startKoin {
            androidContext(this@VeyraApp)
            modules(appModule)
        }
        // One-time v1.3.0 default migration + pre-warm YouTube JS engine off main thread
        appScope.launch {
            runCatching { get<UserPreferencesRepository>().ensureDefaultsMigrated() }
            runCatching { get<YouTubeStreamExtractor>().warmup() }
        }
        LibraryScanWorker.schedulePeriodic(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                PLAYBACK_CHANNEL_ID,
                getString(R.string.playback_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.playback_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val PLAYBACK_CHANNEL_ID = "veyra_playback"
    }
}
