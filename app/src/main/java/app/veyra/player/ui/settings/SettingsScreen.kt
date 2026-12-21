package app.veyra.player.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.veyra.player.BuildConfig
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.engine.DecoderMode
import app.veyra.player.ui.theme.VeyraColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    prefsRepo: UserPreferencesRepository,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
) {
    val prefs by prefsRepo.preferences.collectAsState(initial = app.veyra.player.data.prefs.UserPreferences())
    val scope = rememberCoroutineScope()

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
                Text("Settings", style = MaterialTheme.typography.headlineSmall)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SettingsSection("Decoder Pipeline") {
                    Text("Default Decoder", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DecoderMode.entries.forEach { mode ->
                            val selected = prefs.defaultDecoder == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VeyraColors.CyanMuted else VeyraColors.Surface2,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        1.dp,
                                        if (selected) VeyraColors.Cyan else VeyraColors.Hairline,
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable { scope.launch { prefsRepo.setDefaultDecoder(mode) } },
                            ) {
                                Text(
                                    text = mode.badge,
                                    color = if (selected) VeyraColors.Cyan else VeyraColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(vertical = 10.dp).padding(horizontal = 12.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(prefs.defaultDecoder.description, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary)
                    Spacer(Modifier.height(14.dp))
                    ToggleRow(
                        title = "Auto HW → SW Fallback",
                        subtitle = "Gracefully recover if MediaCodec rejects a stream",
                        checked = prefs.autoDecoderFallback,
                        onCheckedChange = { scope.launch { prefsRepo.setAutoDecoderFallback(it) } },
                    )
                }
            }

            item {
                SettingsSection("Playback & Gestures") {
                    ToggleRow(
                        title = "200% Software Volume Boost",
                        subtitle = "Allow right-edge volume swipe above 100%",
                        checked = prefs.allowVolumeBoost,
                        onCheckedChange = { scope.launch { prefsRepo.setAllowVolumeBoost(it) } },
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = "Double-Tap Seek",
                        subtitle = "Double-tap left/right edge to jump",
                        checked = prefs.doubleTapSeekEnabled,
                        onCheckedChange = { scope.launch { prefsRepo.setDoubleTapSeekEnabled(it) } },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Seek Step (${prefs.seekStepSeconds}s)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            val selected = prefs.seekStepSeconds == sec
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VeyraColors.CyanMuted else VeyraColors.Surface2,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (selected) VeyraColors.Cyan else VeyraColors.Hairline, RoundedCornerShape(10.dp))
                                    .clickable { scope.launch { prefsRepo.setSeekStepSeconds(sec) } },
                            ) {
                                Text(
                                    "${sec}s",
                                    color = if (selected) VeyraColors.Cyan else VeyraColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        title = "Auto-Resume Playback",
                        subtitle = "Restore millisecond position per video",
                        checked = prefs.autoResumeEnabled,
                        onCheckedChange = { scope.launch { prefsRepo.setAutoResumeEnabled(it) } },
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = "Background Audio Mode",
                        subtitle = "Keep audio running via foreground notification",
                        checked = prefs.backgroundAudioEnabled,
                        onCheckedChange = { scope.launch { prefsRepo.setBackgroundAudioEnabled(it) } },
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = "Remember Brightness",
                        subtitle = "Restore last player brightness gesture level",
                        checked = prefs.rememberBrightness,
                        onCheckedChange = { scope.launch { prefsRepo.setRememberBrightness(it) } },
                    )
                }
            }

            item {
                SettingsSection("Subtitles (libass)") {
                    Text("Default Scale (${"%.0f".format(prefs.defaultSubtitleScale * 100)}%)", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = prefs.defaultSubtitleScale,
                        onValueChange = { scope.launch { prefsRepo.setDefaultSubtitleScale(it) } },
                        valueRange = 0.5f..2.2f,
                        colors = SliderDefaults.colors(thumbColor = VeyraColors.Cyan, activeTrackColor = VeyraColors.Cyan),
                    )
                    Text("Default Vertical Position (${prefs.defaultSubtitlePosY}%)", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = prefs.defaultSubtitlePosY.toFloat(),
                        onValueChange = { scope.launch { prefsRepo.setDefaultSubtitlePosY(it.toInt()) } },
                        valueRange = 20f..100f,
                        colors = SliderDefaults.colors(thumbColor = VeyraColors.Cyan, activeTrackColor = VeyraColors.Cyan),
                    )
                }
            }

            item {
                SettingsSection("Appearance & Data") {
                    ToggleRow(
                        title = "Pure Black OLED",
                        subtitle = "True #000000 canvas for maximum contrast & battery savings",
                        checked = prefs.pureBlackOled,
                        onCheckedChange = { scope.launch { prefsRepo.setPureBlackOled(it) } },
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = VeyraColors.Surface2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, VeyraColors.Rose.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onClearHistory),
                    ) {
                        Text(
                            text = "Clear Watch History & Resume Data",
                            color = VeyraColors.Rose,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            item {
                SettingsSection("About Veyra") {
                    Text("Veyra v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Engine: mpv 0.41.0 · FFmpeg 8.1 · libplacebo 7.360.1 · libass 0.17.4 · dav1d 1.5.3 · mbedTLS 3.6.6",
                        style = MaterialTheme.typography.bodySmall,
                        color = VeyraColors.TextSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Licensed under GNU GPL-3.0-or-later due to bundled libmpv and FFmpeg native binaries. SMBv2/v3 streaming powered by jcifs-ng loopback proxy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VeyraColors.TextTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = VeyraColors.Cyan,
        )
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun ToggleRow(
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
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VeyraColors.Black,
                checkedTrackColor = VeyraColors.Cyan,
                uncheckedThumbColor = VeyraColors.TextSecondary,
                uncheckedTrackColor = VeyraColors.Surface3,
            ),
        )
    }
}
