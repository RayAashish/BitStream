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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.veyra.player.ui.library.LibraryScreen
import app.veyra.player.ui.library.LibraryViewModel
import app.veyra.player.ui.player.PlayerActivity
import app.veyra.player.ui.settings.SettingsScreen
import app.veyra.player.ui.theme.VeyraTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

private enum class MainRoute { LIBRARY, SETTINGS }

class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModel()
    private var hasStoragePermission by mutableStateOf(false)
    private var currentRoute by mutableStateOf(MainRoute.LIBRARY)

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
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val title = runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: "Video"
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
        if (hasStoragePermission) {
            libraryViewModel.refreshLibrary()
        }

        setContent {
            val prefs by libraryViewModel.prefs.collectAsState()
            VeyraTheme(pureBlack = prefs.pureBlackOled) {
                when (currentRoute) {
                    MainRoute.LIBRARY -> LibraryScreen(
                        viewModel = libraryViewModel,
                        hasStoragePermission = hasStoragePermission,
                        onRequestPermission = ::requestMediaPermissions,
                        onOpenFilePicker = { openFileLauncher.launch(arrayOf("video/*", "audio/*", "application/octet-stream")) },
                        onOpenSettings = { currentRoute = MainRoute.SETTINGS },
                        onPlayVideo = { uri, title, folderPath, fromStart, playlist ->
                            startActivity(
                                PlayerActivity.createIntent(
                                    context = this,
                                    uri = uri,
                                    title = title,
                                    folderPath = folderPath,
                                    forceFromStart = fromStart,
                                    playlist = playlist,
                                )
                            )
                        },
                        onPlayStream = { url, title, user, pass ->
                            startActivity(
                                PlayerActivity.createIntent(
                                    context = this,
                                    uri = url,
                                    title = title,
                                    smbUser = user,
                                    smbPass = pass,
                                )
                            )
                        },
                    )
                    MainRoute.SETTINGS -> SettingsScreen(
                        prefsRepo = libraryViewModel.prefsRepo,
                        onClearHistory = libraryViewModel::clearAllHistory,
                        onBack = { currentRoute = MainRoute.LIBRARY },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = checkStoragePermission()
        if (granted && !hasStoragePermission) {
            hasStoragePermission = true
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
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }
}
