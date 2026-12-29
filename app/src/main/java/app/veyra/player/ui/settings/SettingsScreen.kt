package app.veyra.player.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.veyra.player.BuildConfig
import app.veyra.player.R
import app.veyra.player.data.media.AudioLanguageResolver
import app.veyra.player.data.media.FileManagerHelper
import app.veyra.player.data.model.ScreenOrientationMode
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.engine.DecoderMode
import app.veyra.player.engine.VideoOutputMode
import app.veyra.player.ui.components.BitStream3DCard
import app.veyra.player.ui.components.BitStream3DDialog
import app.veyra.player.ui.components.BitStream3DPillButton
import app.veyra.player.ui.theme.AppThemeMode
import app.veyra.player.ui.theme.LocalBitStreamPalette
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.ui.trash.RecycleBinActivity
import kotlinx.coroutines.launch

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
    var showOrientationDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var enlargedQr by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var hasAllFiles by remember { mutableStateOf(FileManagerHelper.hasAllFilesAccess()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAllFiles = FileManagerHelper.hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = LocalBitStreamPalette.current.background,
        topBar = {
            Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = VeyraColors.TextPrimary) }
                Spacer(Modifier.width(4.dp))
                Text("Settings", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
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
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(10.dp)).clickable { scope.launch { prefsRepo.setDefaultDecoder(mode) } },
                            ) {
                                Text(mode.badge, color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("${prefs.defaultDecoder.badge}: ${prefs.defaultDecoder.description}", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
                    Spacer(Modifier.height(18.dp))
                    Text("Video renderer", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        VideoOutputMode.entries.forEach { mode ->
                            val selected = prefs.videoOutputMode == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VeyraColors.Accent else VeyraColors.Surface2,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(10.dp)).clickable { scope.launch { prefsRepo.setVideoOutputMode(mode) } },
                            ) {
                                Text(mode.label, color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("${prefs.videoOutputMode.label}: ${prefs.videoOutputMode.description}", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Auto HW → SW fallback", "Gracefully recover if MediaCodec rejects a stream", prefs.autoDecoderFallback) { scope.launch { prefsRepo.setAutoDecoderFallback(it) } }
                }
            }

            item {
                SettingsCard("SCREEN & ORIENTATION") {
                    SelectorRow(
                        title = "Player orientation",
                        value = prefs.playerOrientationMode.label,
                        subtitle = prefs.playerOrientationMode.subtitle,
                        onClick = { showOrientationDialog = true },
                    )
                    Spacer(Modifier.height(16.dp))
                    val langLabel = AudioLanguageResolver.languageOptions.firstOrNull { it.first == prefs.preferredAudioLanguage }?.second ?: prefs.preferredAudioLanguage
                    SelectorRow(
                        title = "Preferred audio language",
                        value = prefs.preferredAudioLanguage.uppercase(),
                        subtitle = langLabel,
                        onClick = { showLanguageDialog = true },
                    )
                }
            }

            item {
                SettingsCard("PLAYBACK & GESTURES") {
                    BitStreamToggleRow("200% software volume boost", "Allow right-edge volume swipe above 100%", prefs.allowVolumeBoost) { scope.launch { prefsRepo.setAllowVolumeBoost(it) } }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Double-tap seek", "Double-tap left/right edge to jump", prefs.doubleTapSeekEnabled) { scope.launch { prefsRepo.setDoubleTapSeekEnabled(it) } }
                    Spacer(Modifier.height(18.dp))
                    Text("Seek step", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            val selected = prefs.seekStepSeconds == sec
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VeyraColors.Accent else VeyraColors.Surface2,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(10.dp)).clickable { scope.launch { prefsRepo.setSeekStepSeconds(sec) } },
                            ) { Text("${sec}s", color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 11.dp)) }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Auto-resume playback", "Restore millisecond position per video", prefs.autoResumeEnabled) { scope.launch { prefsRepo.setAutoResumeEnabled(it) } }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Background audio mode", "Show persistent mini-player & keep audio running when leaving", prefs.backgroundAudioEnabled) { scope.launch { prefsRepo.setBackgroundAudioEnabled(it) } }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Remember brightness", "Restore last player brightness gesture level", prefs.rememberBrightness) { scope.launch { prefsRepo.setRememberBrightness(it) } }
                }
            }

            item {
                SettingsCard("LIBRARY & TABS") {
                    BitStreamToggleRow("Show Music / Audio tab", "Disable to hide the Audio tab and skip audio indexing", prefs.showAudioTab) {
                        scope.launch { prefsRepo.setShowAudioTab(it); onLibrarySettingsChanged() }
                    }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Show Live TV / Channels tab", "Off by default — enable to load public IPTV playlists", prefs.showChannelsTab) {
                        scope.launch { prefsRepo.setShowChannelsTab(it) }
                    }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Show Radio tab", "Off by default — enable to load live radio stations", prefs.showRadioTab) {
                        scope.launch { prefsRepo.setShowRadioTab(it) }
                    }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Show Live Sports tab", "Off by default — enable for Cricket, Football & NBA scores + feeds", prefs.showSportsTab) {
                        scope.launch { prefsRepo.setShowSportsTab(it) }
                    }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Scan hidden folders & .nomedia", "Include dot-folders (.hidden) and folders with .nomedia files", prefs.scanHiddenFolders) { enabled ->
                        scope.launch {
                            prefsRepo.setScanHiddenFolders(enabled)
                            onLibrarySettingsChanged()
                            if (enabled && !FileManagerHelper.hasAllFilesAccess()) showAllFilesPrompt = true
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    SelectorRow(
                        title = "All Files Access (Rename / Delete)",
                        value = if (hasAllFiles) "Granted" else "Grant",
                        subtitle = if (hasAllFiles) "Ready to rename files/folders and use Recycle Bin" else "Required on Android 11+ to rename or move files to Recycle Bin",
                        onClick = { FileManagerHelper.openAllFilesAccessSettings(context) },
                    )
                }
            }

            item {
                SettingsCard("SUBTITLES (LIBASS)") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Default scale", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                        Text("${"%.0f".format(prefs.defaultSubtitleScale * 100)}%", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                    }
                    Slider(value = prefs.defaultSubtitleScale, onValueChange = { scope.launch { prefsRepo.setDefaultSubtitleScale(it) } }, valueRange = 0.5f..2.2f, colors = SliderDefaults.colors(thumbColor = VeyraColors.ProgressOrange, activeTrackColor = VeyraColors.ProgressOrange, inactiveTrackColor = LocalBitStreamPalette.current.progressTrack))
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Vertical position", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                        Text("${prefs.defaultSubtitlePosY}%", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                    }
                    Slider(value = prefs.defaultSubtitlePosY.toFloat(), onValueChange = { scope.launch { prefsRepo.setDefaultSubtitlePosY(it.toInt()) } }, valueRange = 20f..100f, colors = SliderDefaults.colors(thumbColor = VeyraColors.ProgressOrange, activeTrackColor = VeyraColors.ProgressOrange, inactiveTrackColor = LocalBitStreamPalette.current.progressTrack))
                }
            }

            item {
                SettingsCard("APPEARANCE & DATA") {
                    Text("Theme", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = prefs.themeMode == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VeyraColors.Accent else VeyraColors.Surface2,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(10.dp))
                                    .clickable { scope.launch { prefsRepo.setThemeMode(mode) } },
                            ) {
                                Text(
                                    mode.label,
                                    color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 11.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    BitStreamToggleRow("Pure black OLED", "True #000000 canvas in Dark mode for contrast & battery savings", prefs.pureBlackOled) { scope.launch { prefsRepo.setPureBlackOled(it) } }
                    Spacer(Modifier.height(16.dp))
                    SelectorRow(
                        title = "Recycle Bin",
                        value = "Open",
                        subtitle = "Restore or permanently delete soft-deleted files",
                        onClick = { context.startActivity(Intent(context, RecycleBinActivity::class.java)) },
                    )
                    Spacer(Modifier.height(18.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x14E06C6C)).border(1.dp, VeyraColors.Rose.copy(alpha = 0.45f), RoundedCornerShape(12.dp)).clickable { showClearDialog = true }.padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Clear watch history & resume data", color = VeyraColors.Rose, fontWeight = FontWeight.Medium, fontSize = 14.sp) }
                }
            }

            item {
                SettingsCard("ABOUT BITSTREAM") {
                    Text("BitStream v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
                    Spacer(Modifier.height(6.dp))
                    Text("Engine: mpv 0.41.0 · FFmpeg 8.1 · libplacebo 7.360.1 · libass 0.17.4 · dav1d 1.5.3 · mbedTLS 3.6.6", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text("Licensed under GNU GPL-3.0-or-later. SMBv2/v3 via jcifs-ng loopback proxy. YouTube via NewPipeExtractor + Piped fallback. Free Live TV & Sports via iptv-org + ESPN public scoreboards. Live Radio via Radio Browser API.", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
                }
            }

            item {
                SettingsCard("BUY ME A COFFEE ☕") {
                    Text(
                        "Enjoying BitStream? Support ongoing development & updates by scanning either QR below. Tap any scanner to enlarge.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VeyraColors.TextSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        QrSupportCard(
                            title = "UPI / PhonePe",
                            subtitle = "Aashish Kumar Ray",
                            drawableRes = R.drawable.qr_upi_phonepe,
                            modifier = Modifier.weight(1f),
                            onClick = { enlargedQr = "UPI / PhonePe" to R.drawable.qr_upi_phonepe },
                        )
                        QrSupportCard(
                            title = "PayPal",
                            subtitle = "Aashish Kumar Ray",
                            drawableRes = R.drawable.qr_paypal,
                            modifier = Modifier.weight(1f),
                            onClick = { enlargedQr = "PayPal" to R.drawable.qr_paypal },
                        )
                    }
                }
            }
        }
    }

    enlargedQr?.let { (label, resId) ->
        BitStream3DDialog(
            title = "Support via $label",
            onDismissRequest = { enlargedQr = null },
            buttons = { BitStream3DPillButton("Close", primary = true, onClick = { enlargedQr = null }) },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0x22000000), RoundedCornerShape(18.dp))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(resId),
                        contentDescription = "$label QR Code",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Aashish Kumar Ray", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = VeyraColors.TextPrimary)
                Text("Scan using any compatible app to buy me a coffee ☕", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary, textAlign = TextAlign.Center)
            }
        }
    }

    if (showOrientationDialog) {
        BitStream3DDialog(
            title = "Screen Orientation",
            onDismissRequest = { showOrientationDialog = false },
            buttons = { BitStream3DPillButton("Close", onClick = { showOrientationDialog = false }) },
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ScreenOrientationMode.entries.forEach { mode ->
                    val selected = prefs.playerOrientationMode == mode
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) VeyraColors.Accent else VeyraColors.Surface2)
                            .clickable { scope.launch { prefsRepo.setPlayerOrientationMode(mode) }; showOrientationDialog = false }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = if (selected) VeyraColors.OnAccent.copy(alpha = 0.7f) else VeyraColors.TextSecondary)
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = VeyraColors.OnAccent)
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        BitStream3DDialog(
            title = "Preferred Audio Language",
            onDismissRequest = { showLanguageDialog = false },
            buttons = { BitStream3DPillButton("Close", onClick = { showLanguageDialog = false }) },
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AudioLanguageResolver.languageOptions.forEach { (code, label) ->
                    val selected = prefs.preferredAudioLanguage == code
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) VeyraColors.Accent else VeyraColors.Surface2)
                            .clickable { scope.launch { prefsRepo.setPreferredAudioLanguage(code) }; showLanguageDialog = false }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary, modifier = Modifier.weight(1f))
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = VeyraColors.OnAccent)
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        BitStream3DDialog(
            title = "Clear Watch History?",
            onDismissRequest = { showClearDialog = false },
            buttons = {
                BitStream3DPillButton("Cancel", onClick = { showClearDialog = false })
                Spacer(Modifier.width(10.dp))
                BitStream3DPillButton("Clear", destructive = true, onClick = { onClearHistory(); showClearDialog = false })
            },
        ) {
            Text("All saved resume positions, decoder overrides, and subtitle offsets will be removed.", color = VeyraColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (showAllFilesPrompt) {
        BitStream3DDialog(
            title = "All Files Access (Optional)",
            onDismissRequest = { showAllFilesPrompt = false },
            buttons = {
                BitStream3DPillButton("Skip", onClick = { showAllFilesPrompt = false })
                Spacer(Modifier.width(10.dp))
                BitStream3DPillButton(
                    "Grant",
                    primary = true,
                    onClick = {
                        showAllFilesPrompt = false
                        runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")))
                            }
                        }
                    },
                )
            },
        ) {
            Text("Grant All Files Access on Android 11+ to scan .hidden/.nomedia folders and safely rename or move files to Recycle Bin.", color = VeyraColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun QrSupportCard(
    title: String,
    subtitle: String,
    drawableRes: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VeyraColors.Surface2)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(drawableRes),
                contentDescription = "$title QR Code",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = VeyraColors.TextPrimary, maxLines = 1)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = VeyraColors.TextTertiary, maxLines = 1)
    }
}

@Composable
private fun SettingsCard(label: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp), color = VeyraColors.TextSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        BitStream3DCard { content() }
    }
}

@Composable
private fun SelectorRow(title: String, value: String, subtitle: String, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp), color = VeyraColors.TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextPrimary)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = VeyraColors.TextTertiary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun BitStreamToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp), color = VeyraColors.TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
        }
        Spacer(Modifier.width(14.dp))
        Box(
            modifier = Modifier.width(52.dp).height(30.dp).clip(RoundedCornerShape(999.dp))
                .background(if (checked) VeyraColors.Accent else VeyraColors.Surface3)
                .border(1.dp, if (checked) VeyraColors.Accent else VeyraColors.HairlineStrong, RoundedCornerShape(999.dp))
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(if (checked) VeyraColors.OnAccent else VeyraColors.TextSecondary))
        }
    }
}
