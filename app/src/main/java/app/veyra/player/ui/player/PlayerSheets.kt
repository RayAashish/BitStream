package app.veyra.player.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.veyra.player.engine.AspectMode
import app.veyra.player.engine.DecoderMode
import app.veyra.player.engine.PlayerState
import app.veyra.player.engine.TrackInfo
import app.veyra.player.engine.VideoOutputMode
import app.veyra.player.ui.theme.LocalBitStreamPalette
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.util.formatBitrate
import kotlin.math.roundToInt

@Composable
fun AudioTrackSheet(
    state: PlayerState,
    onSelectAudio: (Int) -> Unit,
    onToggleMute: () -> Unit = {},
    onAudioDelayChange: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VeyraColors.Surface1,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Audio Tracks", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = onToggleMute, shape = RoundedCornerShape(999.dp)) {
                    Text(if (state.isMuted) "Unmute" else "Mute", color = if (state.isMuted) VeyraColors.Rose else VeyraColors.TextPrimary)
                }
            }
            TrackOptionRow(
                label = "Disable Audio",
                selected = state.activeAudioTrackId < 0,
                onClick = { onSelectAudio(-1) },
            )
            state.audioTracks.forEach { track ->
                TrackOptionRow(
                    label = track.displayLabel,
                    selected = state.activeAudioTrackId == track.id,
                    onClick = { onSelectAudio(track.id) },
                )
            }
            Spacer(Modifier.height(6.dp))
            DelayControlRow(
                title = "Audio Delay",
                delayMs = state.audioDelayMs,
                onChange = onAudioDelayChange,
            )
        }
    }
}

@Composable
fun SubtitleSheet(
    state: PlayerState,
    onSelectPrimary: (Int) -> Unit,
    onSelectSecondary: (Int) -> Unit,
    onPickExternal: () -> Unit,
    onDelayChange: (Long) -> Unit,
    onScaleChange: (Float) -> Unit,
    onPosYChange: (Int) -> Unit,
    onJumpLine: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VeyraColors.Surface1,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Subtitles (libass)", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = onPickExternal, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = VeyraColors.Cyan)
                    Spacer(Modifier.width(4.dp))
                    Text("Load File", color = VeyraColors.Cyan)
                }
            }

            if (state.activeSubtitleTrackId >= 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onJumpLine(false) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = VeyraColors.TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text("Prev Line", color = VeyraColors.TextPrimary)
                    }
                    OutlinedButton(onClick = { onJumpLine(true) }, modifier = Modifier.weight(1f)) {
                        Text("Next Line", color = VeyraColors.TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = VeyraColors.TextPrimary)
                    }
                }
            }

            Text("PRIMARY TRACK", style = MaterialTheme.typography.labelSmall, color = VeyraColors.Cyan)
            TrackOptionRow(
                label = "Off",
                selected = state.activeSubtitleTrackId < 0,
                onClick = { onSelectPrimary(-1) },
            )
            state.subtitleTracks.forEach { track ->
                TrackOptionRow(
                    label = track.displayLabel,
                    selected = state.activeSubtitleTrackId == track.id,
                    onClick = { onSelectPrimary(track.id) },
                )
            }

            if (state.subtitleTracks.size >= 2) {
                Spacer(Modifier.height(4.dp))
                Text("DUAL SUBTITLE (SECONDARY)", style = MaterialTheme.typography.labelSmall, color = VeyraColors.Amber)
                TrackOptionRow(
                    label = "Off",
                    selected = state.activeSecondarySubtitleTrackId < 0,
                    onClick = { onSelectSecondary(-1) },
                )
                state.subtitleTracks.filter { it.id != state.activeSubtitleTrackId }.forEach { track ->
                    TrackOptionRow(
                        label = track.displayLabel,
                        selected = state.activeSecondarySubtitleTrackId == track.id,
                        onClick = { onSelectSecondary(track.id) },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            DelayControlRow(
                title = "Subtitle Sync Delay",
                delayMs = state.subtitleDelayMs,
                onChange = onDelayChange,
            )

            Text("Scale (${(state.subtitleScale * 100).roundToInt()}%)", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = state.subtitleScale,
                onValueChange = onScaleChange,
                valueRange = 0.4f..3.0f,
                colors = SliderDefaults.colors(thumbColor = VeyraColors.ProgressOrange, activeTrackColor = VeyraColors.ProgressOrange, inactiveTrackColor = LocalBitStreamPalette.current.progressTrack),
            )

            Text("Vertical Position (${state.subtitlePosY}%)", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = state.subtitlePosY.toFloat(),
                onValueChange = { onPosYChange(it.roundToInt()) },
                valueRange = 10f..100f,
                colors = SliderDefaults.colors(thumbColor = VeyraColors.ProgressOrange, activeTrackColor = VeyraColors.ProgressOrange, inactiveTrackColor = LocalBitStreamPalette.current.progressTrack),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedSheet(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 4.0f)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VeyraColors.Surface1,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Playback Speed", style = MaterialTheme.typography.titleMedium)
                Text("${"%.2f".format(speed)}× · Pitch Locked", style = MaterialTheme.typography.labelMedium, color = VeyraColors.Cyan)
            }
            Slider(
                value = speed,
                onValueChange = { onSpeedChange((it * 20).roundToInt() / 20f) },
                valueRange = 0.25f..4.0f,
                colors = SliderDefaults.colors(thumbColor = VeyraColors.ProgressOrange, activeTrackColor = VeyraColors.ProgressOrange, inactiveTrackColor = LocalBitStreamPalette.current.progressTrack),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { preset ->
                    val selected = kotlin.math.abs(speed - preset) < 0.02f
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) VeyraColors.CyanMuted else VeyraColors.Surface2,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, if (selected) VeyraColors.Cyan else VeyraColors.Hairline, RoundedCornerShape(10.dp))
                            .clickable { onSpeedChange(preset) },
                    ) {
                        Text(
                            text = "${preset}×",
                            color = if (selected) VeyraColors.Cyan else VeyraColors.TextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DecoderAndInfoSheet(
    state: PlayerState,
    onSelectDecoder: (DecoderMode) -> Unit,
    onSelectVideoOutput: (VideoOutputMode) -> Unit,
    onSelectAspect: (AspectMode) -> Unit,
    onResetZoom: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VeyraColors.Surface1,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Decoder & Stream Stats", style = MaterialTheme.typography.titleMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DecoderMode.entries.forEach { mode ->
                    val selected = state.decoderMode == mode
                    val accent = when (mode) {
                        DecoderMode.HW -> VeyraColors.Accent
                        DecoderMode.HW_PLUS -> VeyraColors.Emerald
                        DecoderMode.SW -> VeyraColors.Amber
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent.copy(alpha = if (mode == DecoderMode.HW) 1f else 0.16f) else VeyraColors.Surface2,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, if (selected) accent else VeyraColors.Hairline, RoundedCornerShape(12.dp))
                            .clickable { onSelectDecoder(mode) },
                    ) {
                        Column(modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                mode.badge,
                                color = if (selected && mode == DecoderMode.HW) VeyraColors.OnAccent else if (selected) accent else VeyraColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                mode.mpvHwdec,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected && mode == DecoderMode.HW) VeyraColors.OnAccent.copy(alpha = 0.7f) else VeyraColors.TextTertiary,
                            )
                        }
                    }
                }
            }

            Text("VIDEO RENDERER", style = MaterialTheme.typography.labelSmall, color = VeyraColors.Cyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                VideoOutputMode.entries.forEach { mode ->
                    val selected = state.videoOutputMode == mode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) VeyraColors.Accent else VeyraColors.Surface2,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(12.dp))
                            .clickable { onSelectVideoOutput(mode) },
                    ) {
                        Column(modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                mode.label,
                                color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                mode.voName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) VeyraColors.OnAccent.copy(alpha = 0.7f) else VeyraColors.TextTertiary,
                            )
                        }
                    }
                }
            }

            Text("ASPECT RATIO", style = MaterialTheme.typography.labelSmall, color = VeyraColors.Cyan)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectMode.entries.forEach { mode ->
                    val selected = state.aspectMode == mode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) VeyraColors.Accent else VeyraColors.Surface2,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(10.dp))
                            .clickable { onSelectAspect(mode) },
                    ) {
                        Text(
                            mode.label,
                            color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VeyraColors.Surface2)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatLine("Resolution", if (state.videoWidth > 0) "${state.videoWidth} × ${state.videoHeight}" else "—")
                StatLine("Frame Rate", if (state.fps > 0.0) "${"%.3f".format(state.fps)} fps" else "—")
                StatLine("Video Codec", state.videoCodec.ifBlank { "—" })
                StatLine("Audio Codec", state.audioCodec.ifBlank { "—" })
                StatLine("Active hwdec", state.hwdecCurrent.ifBlank { state.decoderMode.mpvHwdec })
                StatLine("Video Output", state.videoOutputMode.voName)
                StatLine("Video Bitrate", formatBitrate(state.bitrateKbps))
                StatLine("Volume", "${state.volume}%")
                StatLine("Zoom / Aspect", "${(state.zoomScale * 100).roundToInt()}% · ${state.aspectMode.label}")
            }

            if (kotlin.math.abs(state.zoomScale - 1.0f) > 0.03f) {
                Button(
                    onClick = onResetZoom,
                    colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset Zoom & Pan", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TrackOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) VeyraColors.CyanMuted else VeyraColors.Surface2)
            .border(1.dp, if (selected) VeyraColors.Cyan.copy(alpha = 0.6f) else VeyraColors.Hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (selected) VeyraColors.Cyan else VeyraColors.TextPrimary,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = VeyraColors.Cyan)
        }
    }
}

@Composable
private fun DelayControlRow(
    title: String,
    delayMs: Long,
    onChange: (Long) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VeyraColors.Surface2)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text("${delayMs} ms", style = MaterialTheme.typography.labelMedium, color = VeyraColors.Cyan)
        }
        OutlinedButton(onClick = { onChange(delayMs - 100L) }) { Text("-0.1s", color = VeyraColors.TextPrimary) }
        Spacer(Modifier.width(6.dp))
        OutlinedButton(onClick = { onChange(0L) }) { Text("0", color = VeyraColors.TextSecondary) }
        Spacer(Modifier.width(6.dp))
        OutlinedButton(onClick = { onChange(delayMs + 100L) }) { Text("+0.1s", color = VeyraColors.TextPrimary) }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextPrimary)
    }
}
