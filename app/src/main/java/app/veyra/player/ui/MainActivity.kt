package app.veyra.player.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.veyra.player.ui.library.LibraryScreen
import app.veyra.player.ui.library.LibraryViewModel
import app.veyra.player.ui.player.PlayerActivity
import app.veyra.player.ui.settings.SettingsActivity
import app.veyra.player.ui.theme.AppThemeMode
import app.veyra.player.ui.theme.VeyraTheme
import app.veyra.player.ui.trash.RecycleBinActivity
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModel()
    private var hasStoragePermission by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasStoragePermission = checkStoragePermission()
        if (hasStoragePermission || results.values.any { it }) {
            libraryViewModel.refreshLibrary()
        }
    }

    private val openFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val title = runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: "Media"
            startActivity(PlayerActivity.createIntent(this, uri.toString(), title))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        hasStoragePermission = checkStoragePermission()
        if (hasStoragePermission) libraryViewModel.refreshLibrary()

        setContent {
            val prefs by libraryViewModel.prefs.collectAsState()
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
            VeyraTheme(pureBlack = prefs.pureBlackOled, themeMode = prefs.themeMode) {
                LibraryScreen(
                    viewModel = libraryViewModel,
                    hasStoragePermission = hasStoragePermission,
                    onRequestPermission = ::requestMediaPermissions,
                    onOpenFilePicker = { openFileLauncher.launch(arrayOf("video/*", "audio/*", "application/octet-stream")) },
                    onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                    onOpenRecycleBin = { startActivity(Intent(this, RecycleBinActivity::class.java)) },
                    onLaunchPlayer = { uri, title, subtitle, artworkUrl, folderPath, mediaType, isAudioOnly, isLive, forceFromStart, smbUser, smbPass, plUris, plTitles ->
                        startActivity(
                            PlayerActivity.createIntent(
                                context = this,
                                uri = uri,
                                title = title,
                                subtitle = subtitle,
                                artworkUrl = artworkUrl,
                                folderPath = folderPath,
                                mediaType = mediaType,
                                isAudioOnly = isAudioOnly,
                                isLive = isLive,
                                forceFromStart = forceFromStart,
                                smbUser = smbUser,
                                smbPass = smbPass,
                                playlistUris = plUris,
                                playlistTitles = plTitles,
                            )
                        )
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = checkStoragePermission()
        if (granted) {
            if (!hasStoragePermission) hasStoragePermission = true
            libraryViewModel.refreshLibrary()
        }
    }

    private fun checkStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestMediaPermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }
}
