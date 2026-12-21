package app.veyra.player.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.veyra.player.BuildConfig
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.engine.DecoderMode
import app.veyra.player.ui.theme.VeyraColors
import kotlinx.coroutines.launch

/**
 * Exact match to the BitStream setting.png mockup:
 * pure #000000 background, #12151A rounded section cards, solid white active segments/switches
 * with dark thumb circles, white sliders, and red-outlined clear history button.
 */
@Composable
fun SettingsScreen(
    prefsRepo: UserPreferencesRepository,
    onClearHistory: () -> Unit,
    onLibrarySettingsChanged: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val prefs by prefsRepo.preferences.collectAsState(initial = UserPreferences())
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }
    var showAllFilesPrompt by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = if (prefs.pureBlackOled) VeyraColors.Black else VeyraColors.DeepSlate,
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
                Spacer(Modifier.width(4.dp))
                Text("Settings", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                SettingsCard("DECODER") {
                    Text("Default decoder", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DecoderMode.entries.forEach { mode ->
                            val selected = prefs.defaultDecoder == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VeyraColors.Accent else VeyraColors.Surface2,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(10.dp))
                                    .clickable { scope.launch { prefsRepo.setDefaultDecoder(mode) } },
                            ) {
                                Text(
                                    text = mode.badge,
                                    color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("${prefs.defaultDecoder.badge}: ${prefs.defaultDecoder.description}", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow(
                        title = "Auto HW → SW fallback",
                        subtitle = "Gracefully recover if MediaCodec rejects a stream",
                        checked = prefs.autoDecoderFallback,
                        onCheckedChange = { scope.launch { prefsRepo.setAutoDecoderFallback(it) } },
                    )
                }
            }

            item {
                SettingsCard("PLAYBACK & GESTURES") {
                    BitStreamToggleRow(
                        title = "200% software volume boost",
                        subtitle = "Allow right-edge volume swipe above 100%",
                        checked = prefs.allowVolumeBoost,
                        onCheckedChange = { scope.launch { prefsRepo.setAllowVolumeBoost(it) } },
                    )
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow(
                        title = "Double-tap seek",
                        subtitle = "Double-tap left/right edge to jump",
                        checked = prefs.doubleTapSeekEnabled,
                        onCheckedChange = { scope.launch { prefsRepo.setDoubleTapSeekEnabled(it) } },
                    )
                    Spacer(Modifier.height(18.dp))
                    Text("Seek step", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            val selected = prefs.seekStepSeconds == sec
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VeyraColors.Accent else VeyraColors.Surface2,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(10.dp))
                                    .clickable { scope.launch { prefsRepo.setSeekStepSeconds(sec) } },
                            ) {
                                Text(
                                    text = "${sec}s",
                                    color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 11.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow(
                        title = "Auto-resume playback",
                        subtitle = "Restore millisecond position per video",
                        checked = prefs.autoResumeEnabled,
                        onCheckedChange = { scope.launch { prefsRepo.setAutoResumeEnabled(it) } },
                    )
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow(
                        title = "Background audio mode",
                        subtitle = "Keep audio running via foreground notification",
                        checked = prefs.backgroundAudioEnabled,
                        onCheckedChange = { scope.launch { prefsRepo.setBackgroundAudioEnabled(it) } },
                    )
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow(
                        title = "Remember brightness",
                        subtitle = "Restore last player brightness gesture level",
                        checked = prefs.rememberBrightness,
                        onCheckedChange = { scope.launch { prefsRepo.setRememberBrightness(it) } },
                    )
                }
            }

            item {
                SettingsCard("LIBRARY & TABS") {
                    BitStreamToggleRow(
                        title = "Show Music / Audio tab",
                        subtitle = "Disable to hide the Audio tab and skip audio indexing",
                        checked = prefs.showAudioTab,
                        onCheckedChange = {
                            scope.launch {
                                prefsRepo.setShowAudioTab(it)
                                onLibrarySettingsChanged()
                            }
                        },
                    )
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow(
                        title = "Show Live TV / Channels tab",
                        subtitle = "Disable to hide Channels and skip IPTV fetching",
                        checked = prefs.showChannelsTab,
                        onCheckedChange = { scope.launch { prefsRepo.setShowChannelsTab(it) } },
                    )
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow(
                        title = "Scan hidden folders & .nomedia",
                        subtitle = "Include dot-folders (.hidden) and folders with .nomedia files",
                        checked = prefs.scanHiddenFolders,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                prefsRepo.setScanHiddenFolders(enabled)
                                onLibrarySettingsChanged()
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                                    showAllFilesPrompt = true
                                }
                            }
                        },
                    )
                }
            }

            item {
                SettingsCard("SUBTITLES (LIBASS)") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Default scale", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                        Text("${"%.0f".format(prefs.defaultSubtitleScale * 100)}%", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                    }
                    Slider(
                        value = prefs.defaultSubtitleScale,
                        onValueChange = { scope.launch { prefsRepo.setDefaultSubtitleScale(it) } },
                        valueRange = 0.5f..2.2f,
                        colors = SliderDefaults.colors(
                            thumbColor = VeyraColors.Accent,
                            activeTrackColor = VeyraColors.Accent,
                            inactiveTrackColor = Color(0x38FFFFFF),
                        ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Vertical position", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                        Text("${prefs.defaultSubtitlePosY}%", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                    }
                    Slider(
                        value = prefs.defaultSubtitlePosY.toFloat(),
                        onValueChange = { scope.launch { prefsRepo.setDefaultSubtitlePosY(it.toInt()) } },
                        valueRange = 20f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = VeyraColors.Accent,
                            activeTrackColor = VeyraColors.Accent,
                            inactiveTrackColor = Color(0x38FFFFFF),
                        ),
                    )
                }
            }

            item {
                SettingsCard("APPEARANCE & DATA") {
                    BitStreamToggleRow(
                        title = "Pure black OLED",
                        subtitle = "True #000000 canvas for maximum contrast and battery savings",
                        checked = prefs.pureBlackOled,
                        onCheckedChange = { scope.launch { prefsRepo.setPureBlackOled(it) } },
                    )
                    Spacer(Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x14E06C6C))
                            .border(1.dp, VeyraColors.Rose.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable { showClearDialog = true }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Clear watch history & resume data",
                            color = VeyraColors.Rose,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            item {
                SettingsCard("ABOUT BITSTREAM") {
                    Text("BitStream v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Engine: mpv 0.41.0 · FFmpeg 8.1 · libplacebo 7.360.1 · libass 0.17.4 · dav1d 1.5.3 · mbedTLS 3.6.6",
                        style = MaterialTheme.typography.bodySmall,
                        color = VeyraColors.TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Licensed under GNU GPL-3.0-or-later due to bundled libmpv and FFmpeg native binaries. SMBv2/v3 streaming powered by jcifs-ng loopback proxy. YouTube extraction via NewPipeExtractor; Free Live TV via iptv-org public playlists.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VeyraColors.TextSecondary,
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = VeyraColors.Surface1,
            title = { Text("Clear Watch History?") },
            text = { Text("All saved resume positions, decoder overrides, and subtitle offsets will be removed.", color = VeyraColors.TextSecondary) },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Cancel", color = VeyraColors.TextSecondary) } },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Rose, contentColor = Color.White),
                ) { Text("Clear") }
            },
        )
    }

    if (showAllFilesPrompt) {
        AlertDialog(
            onDismissRequest = { showAllFilesPrompt = false },
            containerColor = VeyraColors.Surface1,
            title = { Text("All Files Access (Optional)") },
            text = {
                Text(
                    "To scan .hidden and .nomedia folders outside MediaStore on Android 11+, grant All Files Access. Otherwise BitStream will still scan accessible folders.",
                    color = VeyraColors.TextSecondary,
                )
            },
            dismissButton = { TextButton(onClick = { showAllFilesPrompt = false }) { Text("Skip", color = VeyraColors.TextSecondary) } },
            confirmButton = {
                Button(
                    onClick = {
                        showAllFilesPrompt = false
                        runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent),
                ) { Text("Grant") }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
            color = VeyraColors.TextSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(VeyraColors.Surface1)
                .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(20.dp))
                .padding(18.dp),
        ) {
            content()
        }
    }
}

/**
 * Custom crisp pill switch matching setting.png:
 * ON = pure white pill track with dark circle thumb on the right;
 * OFF = dark pill track with muted grey thumb on the left.
 */
@Composable
private fun BitStreamToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp), color = VeyraColors.TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
        }
        Spacer(Modifier.width(14.dp))
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (checked) VeyraColors.Accent else VeyraColors.Surface3)
                .border(1.dp, if (checked) VeyraColors.Accent else VeyraColors.HairlineStrong, RoundedCornerShape(999.dp))
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (checked) VeyraColors.OnAccent else VeyraColors.TextSecondary),
            )
        }
    }
}
