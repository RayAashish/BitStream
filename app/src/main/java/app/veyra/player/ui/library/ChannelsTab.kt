package app.veyra.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.veyra.player.data.db.ChannelEntity
import app.veyra.player.data.db.CustomPlaylistEntity
import app.veyra.player.data.model.ChannelCategory
import app.veyra.player.ui.theme.VeyraColors
import coil.compose.AsyncImage

@Composable
fun ChannelsTabContent(
    channels: List<ChannelEntity>,
    customPlaylists: List<CustomPlaylistEntity>,
    selectedCategory: ChannelCategory,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectCategory: (ChannelCategory) -> Unit,
    onRefresh: () -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onAddPlaylist: (name: String, url: String) -> Unit,
    onDeletePlaylist: (CustomPlaylistEntity) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Category Filter Pills + Add M3U button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelCategory.entries.forEach { cat ->
                val selected = selectedCategory == cat
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) VeyraColors.Accent else VeyraColors.Surface1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(
                            1.dp,
                            if (selected) VeyraColors.Accent else VeyraColors.Hairline,
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { onSelectCategory(cat) },
                ) {
                    Text(
                        text = cat.label,
                        color = if (selected) VeyraColors.OnAccent else VeyraColors.TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = VeyraColors.Surface2,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(999.dp))
                    .clickable { showAddDialog = true },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = VeyraColors.TextPrimary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("M3U", color = VeyraColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Custom playlist chips when viewing Custom category
        if (selectedCategory == ChannelCategory.CUSTOM && customPlaylists.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                customPlaylists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VeyraColors.Surface2)
                            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${pl.channelCount} channels · ${pl.url}", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onDeletePlaylist(pl) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove playlist", tint = VeyraColors.TextTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VeyraColors.Rose.copy(alpha = 0.14f))
                    .border(1.dp, VeyraColors.Rose.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(errorMessage, color = VeyraColors.Rose, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onRefresh) { Text("Retry", color = VeyraColors.Accent) }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "CHANNELS · ${channels.size}",
                style = MaterialTheme.typography.labelMedium,
                color = VeyraColors.TextSecondary,
            )
            Text(
                text = "iptv-org public",
                style = MaterialTheme.typography.labelSmall,
                color = VeyraColors.TextTertiary,
            )
        }

        when {
            isLoading && channels.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = VeyraColors.Accent, strokeWidth = 2.5.dp, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Loading free Live TV playlists…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            channels.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = VeyraColors.TextTertiary, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("No channels loaded", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (selectedCategory == ChannelCategory.CUSTOM) "Add your own M3U/M3U8 playlist URL." else "Pull down or tap refresh to load public IPTV channels.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VeyraColors.TextTertiary,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh")
                            }
                            OutlinedButton(onClick = { showAddDialog = true }, shape = RoundedCornerShape(999.dp)) {
                                Text("Add M3U", color = VeyraColors.TextPrimary)
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(channels, key = { it.url }) { channel ->
                        ChannelCard(channel = channel, onClick = { onPlayChannel(channel) })
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPlaylistDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, url ->
                onAddPlaylist(name, url)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun ChannelCard(
    channel: ChannelEntity,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(VeyraColors.Surface2)
                .border(0.75.dp, VeyraColors.Hairline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.LiveTv,
                contentDescription = null,
                tint = VeyraColors.TextTertiary,
                modifier = Modifier.size(22.dp),
            )
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                )
            }
        }

        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = VeyraColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(VeyraColors.Surface3)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = channel.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = VeyraColors.TextSecondary,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(VeyraColors.LiveRed),
                    )
                    Text("LIVE", style = MaterialTheme.typography.labelSmall, color = VeyraColors.TextSecondary)
                }
            }
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(VeyraColors.Surface3),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Watch", tint = VeyraColors.TextPrimary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VeyraColors.Surface1,
        title = { Text("Add M3U Playlist", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Playlist URL (.m3u / .m3u8)") },
                    placeholder = { Text("https://example.com/playlist.m3u", color = VeyraColors.TextTertiary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = VeyraColors.TextSecondary) }
        },
        confirmButton = {
            Button(
                enabled = url.isNotBlank(),
                onClick = { onAdd(name, url) },
                colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent),
            ) {
                Text("Load", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
