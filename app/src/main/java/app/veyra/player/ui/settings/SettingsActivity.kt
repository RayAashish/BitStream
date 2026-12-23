package app.veyra.player.ui.settings

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.veyra.player.data.media.MediaLibraryRepository
import app.veyra.player.data.db.PlaybackDao
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.ui.theme.AppThemeMode
import app.veyra.player.ui.theme.VeyraTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Dedicated SettingsActivity so Android's system back gesture / back button ALWAYS
 * pops cleanly back to whichever Activity launched Settings (Home or Player),
 * never exiting the app.
 */
class SettingsActivity : ComponentActivity() {
    private val prefsRepo: UserPreferencesRepository by inject()
    private val playbackDao: PlaybackDao by inject()
    private val libraryRepo: MediaLibraryRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        setContent {
            val prefs by prefsRepo.preferences.collectAsState(initial = UserPreferences())
            val systemDark = isSystemInDarkTheme()
            val isDark = when (prefs.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> systemDark
            }
            LaunchedEffect(isDark) {
                val style = if (isDark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            BackHandler { finish() }
            VeyraTheme(pureBlack = prefs.pureBlackOled, themeMode = prefs.themeMode) {
                SettingsScreen(
                    prefsRepo = prefsRepo,
                    onClearHistory = {
                        CoroutineScope(Dispatchers.IO).launch { playbackDao.clearAll() }
                    },
                    onLibrarySettingsChanged = {
                        CoroutineScope(Dispatchers.IO).launch { libraryRepo.scanDeviceVideos() }
                    },
                    onBack = { finish() },
                )
            }
        }
    }
}
