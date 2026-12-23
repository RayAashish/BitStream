package app.veyra.player.ui.trash

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.veyra.player.data.db.RecycleBinDao
import app.veyra.player.data.db.RecycleBinEntity
import app.veyra.player.data.media.FileManagerHelper
import app.veyra.player.data.media.MediaLibraryRepository
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.ui.theme.AppThemeMode
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.ui.theme.VeyraTheme
import app.veyra.player.util.formatFileSize
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecycleBinActivity : ComponentActivity() {
    private val recycleBinDao: RecycleBinDao by inject()
    private val fileManager: FileManagerHelper by inject()
    private val libraryRepo: MediaLibraryRepository by inject()
    private val prefsRepo: UserPreferencesRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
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
                val style = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            BackHandler { finish() }
            VeyraTheme(pureBlack = prefs.pureBlackOled, themeMode = prefs.themeMode) {
                RecycleBinScreen(
                    recycleBinDao = recycleBinDao,
                    fileManager = fileManager,
                    onRescan = { libraryRepo.scanDeviceVideos() },
                    onBack = { finish() },
                )
            }
        }
    }
}

@Composable
private fun RecycleBinScreen(
    recycleBinDao: RecycleBinDao,
    fileManager: FileManagerHelper,
    onRescan: suspend () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val items by recycleBinDao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var confirmEmpty by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = VeyraColors.TextPrimary)
                }
                Text(
                    text = "Recycle Bin",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                if (items.isNotEmpty()) {
                    TextButton(onClick = { confirmEmpty = true }) {
                        Text("Empty", color = VeyraColors.Rose, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
    ) { innerPadding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = VeyraColors.TextTertiary, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Recycle Bin is empty", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Deleted videos & audio are stored safely here.", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items, key = { it.id }) { entry ->
                    RecycleBinCard(
                        entry = entry,
                        onRestore = {
                            scope.launch {
                                val res = fileManager.restoreFromRecycleBin(entry)
                                res.onSuccess {
                                    onRescan()
                                    Toast.makeText(context, "Restored ${entry.displayName}", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Restore failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onDeleteForever = {
                            scope.launch {
                                fileManager.deletePermanently(entry)
                                Toast.makeText(context, "Deleted permanently", Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            containerColor = VeyraColors.Surface1,
            title = { Text("Empty Recycle Bin?") },
            text = { Text("All ${items.size} items in Recycle Bin will be permanently deleted.", color = VeyraColors.TextSecondary) },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel", color = VeyraColors.TextSecondary) } },
            confirmButton = {
                Button(
                    onClick = {
                        confirmEmpty = false
                        scope.launch { fileManager.emptyRecycleBin() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Rose, contentColor = Color.White),
                ) { Text("Empty") }
            },
        )
    }
}

@Composable
private fun RecycleBinCard(
    entry: RecycleBinEntity,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    val dateStr = remember(entry.deletedAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entry.deletedAt))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("${formatFileSize(entry.sizeBytes)} · Deleted $dateStr", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
            Text(entry.originalPath.substringBeforeLast('/'), style = MaterialTheme.typography.labelSmall, color = VeyraColors.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onRestore) {
            Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = VeyraColors.Accent)
        }
        IconButton(onClick = onDeleteForever) {
            Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete permanently", tint = VeyraColors.Rose)
        }
    }
}
