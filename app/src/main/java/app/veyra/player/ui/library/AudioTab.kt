package app.veyra.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.veyra.player.data.model.AudioItem
import app.veyra.player.data.model.AudioSortOrder
import app.veyra.player.engine.PlayerState
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.util.formatMs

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
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onCycleSort: () -> Unit,
    onPlayTrack: (Int) -> Unit,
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
                        onClick = { onPlayTrack(index) },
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
    onClick: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, if (isActive) VeyraColors.Accent.copy(alpha = 0.55f) else VeyraColors.Hairline, RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuOpen = true },
            )
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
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
            Text(audio.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("${formatMs(audio.durationMs)} · ${audio.folderName}", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = VeyraColors.TextSecondary)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = VeyraColors.Surface2) {
                DropdownMenuItem(text = { Text("Play") }, onClick = { menuOpen = false; onClick() })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                DropdownMenuItem(text = { Text("Share") }, onClick = { menuOpen = false; onShare() })
                DropdownMenuItem(text = { Text("Move to Recycle Bin", color = VeyraColors.Rose) }, onClick = { menuOpen = false; onDelete() })
            }
        }
    }
}

/**
 * Persistent minimized floating player bar displayed across ALL Home tabs whenever background
 * playback is active. Includes Play/Pause, Next (if queued), and explicit Close (X) dismiss button.
 */
@Composable
fun FloatingMiniPlayerBar(
    state: PlayerState,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(VeyraColors.Surface2)
            .border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (state.mediaType == "RADIO") VeyraColors.AudioPlum else VeyraColors.AudioBlue),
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
            Text(state.mediaTitle.ifBlank { "Now Playing" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (state.isLiveStream) "LIVE · ${state.mediaSubtitle.ifBlank { state.mediaType }}" else "${formatMs(state.positionMs)} / ${formatMs(state.durationMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (state.isLiveStream) VeyraColors.LiveRed else VeyraColors.TextSecondary,
            )
        }
        Surface(
            shape = CircleShape,
            color = VeyraColors.Accent,
            modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onTogglePlayPause),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = VeyraColors.OnAccent,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (state.queueSize > 1) {
            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = VeyraColors.TextPrimary, modifier = Modifier.size(22.dp))
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Stop & close", tint = VeyraColors.TextSecondary, modifier = Modifier.size(20.dp))
        }
    }
}
