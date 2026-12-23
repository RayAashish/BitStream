package app.veyra.player.ui.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.veyra.player.data.model.AudioItem
import app.veyra.player.data.model.AudioSortOrder
import app.veyra.player.engine.PlayerState
import app.veyra.player.ui.components.BitStream3DDropdownMenu
import app.veyra.player.ui.components.BitStream3DMenuDivider
import app.veyra.player.ui.components.BitStream3DMenuItem
import app.veyra.player.ui.theme.LocalBitStreamPalette
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.util.formatMs
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val audioCardTints = listOf(
    VeyraColors.AudioBlue,
    VeyraColors.AudioPlum,
    VeyraColors.AudioSage,
)

@Composable
fun AudioTabContent(
    audios: List<AudioItem>,
    sortOrder: AudioSortOrder,
    playerState: PlayerState,
    selectionMode: Boolean = false,
    selectedUris: Set<String> = emptySet(),
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onCycleSort: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleSelect: (AudioItem) -> Unit = {},
    onEnterSelectMode: (AudioItem) -> Unit = {},
    onRenameAudio: (AudioItem) -> Unit,
    onShareAudio: (AudioItem) -> Unit,
    onDeleteAudio: (AudioItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onPlayAll,
                enabled = audios.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VeyraColors.Accent,
                    contentColor = VeyraColors.OnAccent,
                    disabledContainerColor = VeyraColors.Surface2,
                    disabledContentColor = VeyraColors.TextTertiary,
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Play all", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = onShuffle,
                enabled = audios.isNotEmpty(),
                shape = RoundedCornerShape(999.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VeyraColors.HairlineStrong),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = VeyraColors.Surface1,
                    contentColor = VeyraColors.TextPrimary,
                ),
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Shuffle", fontWeight = FontWeight.Medium)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("TRACKS · ${audios.size}", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
            Text(
                text = "Sort: ${sortOrder.label}",
                style = MaterialTheme.typography.labelMedium,
                color = VeyraColors.TextPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCycleSort)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        if (audios.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = VeyraColors.TextTertiary, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("No audio tracks found", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Supports MP3, M4A, FLAC, WAV, OGG, Opus, and AAC.", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(audios, key = { _, item -> item.uri }) { index, audio ->
                    AudioTrackRow(
                        audio = audio,
                        tint = audioCardTints[index % audioCardTints.size],
                        isActive = playerState.isAudioMode && playerState.mediaUri == audio.uri,
                        selectionMode = selectionMode,
                        isSelected = audio.uri in selectedUris,
                        onClick = { if (selectionMode) onToggleSelect(audio) else onPlayTrack(index) },
                        onLongClick = { onEnterSelectMode(audio) },
                        onSelect = { onEnterSelectMode(audio) },
                        onRename = { onRenameAudio(audio) },
                        onShare = { onShareAudio(audio) },
                        onDelete = { onDeleteAudio(audio) },
                    )
                }
            }
        }
    }
}

@Composable
fun AudioTrackRow(
    audio: AudioItem,
    tint: Color,
    isActive: Boolean,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onSelect: (() -> Unit)? = null,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) palette.progressOrange.copy(alpha = if (palette.isDark) 0.14f else 0.10f) else palette.surface1)
            .border(
                width = if (isSelected || isActive) 1.25.dp else 1.dp,
                color = when {
                    isSelected -> palette.progressOrange
                    isActive -> palette.accent.copy(alpha = 0.55f)
                    else -> palette.hairline
                },
                shape = RoundedCornerShape(18.dp),
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (onLongClick != null) onLongClick() else menuOpen = true
                },
            )
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(audio.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("${formatMs(audio.durationMs)} · ${audio.folderName}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) palette.progressOrange else Color.Transparent)
                    .border(2.dp, if (isSelected) palette.progressOrange else palette.textTertiary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(15.dp))
            }
        } else {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = palette.textSecondary)
                }
                BitStream3DDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    BitStream3DMenuItem("Play", leadingIcon = Icons.Rounded.PlayArrow, onClick = { menuOpen = false; onClick() })
                    if (onSelect != null) {
                        BitStream3DMenuItem("Select", leadingIcon = Icons.Rounded.CheckBox, onClick = { menuOpen = false; onSelect() })
                    }
                    BitStream3DMenuDivider()
                    BitStream3DMenuItem("Rename", leadingIcon = Icons.Rounded.Edit, onClick = { menuOpen = false; onRename() })
                    BitStream3DMenuItem("Share", leadingIcon = Icons.Rounded.Share, onClick = { menuOpen = false; onShare() })
                    BitStream3DMenuDivider()
                    BitStream3DMenuItem("Move to Recycle Bin", leadingIcon = Icons.Rounded.DeleteOutline, destructive = true, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
    }
}

/**
 * Persistent minimized floating player bar with MX/Spotify-class gestures (#12):
 * - Slide DOWN -> stops playback & removes/dismisses mini-player
 * - Slide UP -> opens full PlayerActivity
 * - Swipe LEFT / RIGHT -> skips next / previous track when queued
 * - Slim #FF9933 bottom progress indicator (#10)
 */
@Composable
fun FloatingMiniPlayerBar(
    state: PlayerState,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit = {},
    onClose: () -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val offsetY = remember { Animatable(0f) }
    val offsetX = remember { Animatable(0f) }
    val downDismissPx = with(density) { 46.dp.toPx() }
    val upOpenPx = with(density) { 42.dp.toPx() }
    val horizontalSkipPx = with(density) { 68.dp.toPx() }
    val progress = if (!state.isLiveStream && state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val alphaFactor = if (offsetY.value > 0f) {
        (1f - (offsetY.value / (downDismissPx * 2.2f))).coerceIn(0.3f, 1f)
    } else 1f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
            .alpha(alphaFactor)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.surface2)
            .border(1.dp, palette.hairlineStrong, RoundedCornerShape(22.dp))
            .pointerInput(state.queueSize) {
                var dragX = 0f
                var dragY = 0f
                detectDragGestures(
                    onDragStart = {
                        dragX = 0f
                        dragY = 0f
                    },
                    onDragEnd = {
                        when {
                            dragY > downDismissPx -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch {
                                    offsetY.animateTo(downDismissPx * 3.2f, spring(stiffness = Spring.StiffnessMedium))
                                    onClose()
                                    offsetY.snapTo(0f)
                                }
                            }
                            dragY < -upOpenPx -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch { offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                onClick()
                            }
                            state.queueSize > 1 && dragX < -horizontalSkipPx -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                                scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                            }
                            state.queueSize > 1 && dragX > horizontalSkipPx -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                                scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                            }
                            else -> {
                                scope.launch {
                                    offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                    offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                            offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                        scope.launch {
                            if (abs(dragY) >= abs(dragX)) {
                                offsetY.snapTo(dragY.coerceIn(-upOpenPx * 1.4f, downDismissPx * 2.5f))
                                offsetX.snapTo(0f)
                            } else if (state.queueSize > 1) {
                                offsetX.snapTo((dragX * 0.65f).coerceIn(-horizontalSkipPx * 1.3f, horizontalSkipPx * 1.3f))
                            }
                        }
                    },
                )
            }
            .clickable(onClick = onClick),
    ) {
        // Subtle gesture grip handle
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .width(34.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(palette.hairlineStrong)
                .align(Alignment.CenterHorizontally),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (state.mediaType == "RADIO") palette.audioPlum else palette.audioBlue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.mediaType == "RADIO") Icons.Rounded.Radio else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(state.mediaTitle.ifBlank { "Now Playing" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (state.isLiveStream) "LIVE · ${state.mediaSubtitle.ifBlank { state.mediaType }}" else "${formatMs(state.positionMs)} / ${formatMs(state.durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.isLiveStream) palette.liveRed else palette.textSecondary,
                )
            }
            Surface(
                shape = CircleShape,
                color = palette.accent,
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onTogglePlayPause),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = palette.onAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (state.queueSize > 1) {
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Stop & close", tint = palette.textSecondary, modifier = Modifier.size(20.dp))
            }
        }
        // Slim uniform #FF9933 progress bar along bottom edge
        if (progress > 0.001f || state.isLiveStream) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(palette.progressTrack),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (state.isLiveStream) 1f else progress)
                        .height(3.dp)
                        .background(if (state.isLiveStream) palette.liveRed else palette.progressOrange),
                )
            }
        }
    }
}
