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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SportsTennis
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import app.veyra.player.data.model.LiveMatchScore
import app.veyra.player.data.model.SportFilter
import app.veyra.player.data.model.SportStreamItem
import app.veyra.player.ui.theme.LocalBitStreamPalette
import coil.compose.AsyncImage

@Composable
fun SportsTabContent(
    scores: List<LiveMatchScore>,
    streams: List<SportStreamItem>,
    selectedFilter: SportFilter,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectFilter: (SportFilter) -> Unit,
    onRefresh: () -> Unit,
    onPlayStream: (SportStreamItem) -> Unit,
    onAddCustomStream: (name: String, url: String, sportTag: String) -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SportFilter.entries.forEach { filter ->
                val selected = selectedFilter == filter
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) palette.accent else palette.surface1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, if (selected) palette.accent else palette.hairline, RoundedCornerShape(999.dp))
                        .clickable { onSelectFilter(filter) },
                ) {
                    Text(
                        text = filter.label,
                        color = if (selected) palette.onAccent else palette.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.surface2,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, palette.hairlineStrong, RoundedCornerShape(999.dp))
                    .clickable { showAddDialog = true },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stream / M3U", color = palette.textPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (errorMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.danger.copy(alpha = 0.14f))
                    .border(1.dp, palette.danger.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(errorMessage, color = palette.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onRefresh) { Text("Retry", color = palette.progressOrange) }
            }
        }

        when {
            isLoading && scores.isEmpty() && streams.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = palette.progressOrange, strokeWidth = 2.5.dp, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Loading live scores & sports feeds…", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
            }
            scores.isEmpty() && streams.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.SportsCricket, contentDescription = null, tint = palette.textTertiary, modifier = Modifier.size(46.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("No sports feeds loaded", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("Pull down to load live Cricket, Football & Basketball scoreboards plus public sports channels, or add your own stream URL.", style = MaterialTheme.typography.bodySmall, color = palette.textTertiary)
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh")
                            }
                            OutlinedButton(onClick = { showAddDialog = true }, shape = RoundedCornerShape(999.dp)) {
                                Text("Add Stream", color = palette.textPrimary)
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (scores.isNotEmpty()) {
                        item(key = "scores_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("LIVE & UPCOMING MATCHES · ${scores.size}", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                Text("ESPN public", style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                            }
                        }
                        item(key = "scores_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(scores, key = { it.id }) { match ->
                                    MatchScoreCard(match = match)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }

                    item(key = "streams_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("SPORTS CHANNELS · ${streams.size}", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            Text("iptv-org public + custom", style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                        }
                    }

                    if (streams.isEmpty()) {
                        item(key = "streams_empty") {
                            Text(
                                "No public channels match ${selectedFilter.label}. Tap + Stream / M3U to add a custom feed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textTertiary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            )
                        }
                    } else {
                        items(streams, key = { it.url }) { stream ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                SportStreamCard(stream = stream, onClick = { onPlayStream(stream) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddSportStreamDialog(
            defaultTag = if (selectedFilter == SportFilter.ALL) "Cricket" else selectedFilter.label,
            onDismiss = { showAddDialog = false },
            onAdd = { name, url, tag ->
                onAddCustomStream(name, url, tag)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun MatchScoreCard(match: LiveMatchScore) {
    val palette = LocalBitStreamPalette.current
    Column(
        modifier = Modifier
            .width(228.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface1)
            .border(1.dp, if (match.isLive) palette.liveRed.copy(alpha = 0.5f) else palette.hairline, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(sportIcon(match.sport), contentDescription = null, tint = palette.progressOrange, modifier = Modifier.size(14.dp))
                Text(match.league, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (match.isLive) palette.liveRed.copy(alpha = 0.18f) else palette.surface2)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (match.isLive) {
                        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(palette.liveRed))
                    }
                    Text(
                        text = if (match.isLive) "LIVE" else match.statusText.take(14),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (match.isLive) palette.liveRed else palette.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(match.homeName.ifBlank { "Home" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(match.homeScore.ifBlank { "-" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = palette.textPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(match.awayName.ifBlank { "Away" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(match.awayScore.ifBlank { "-" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = palette.textPrimary)
            }
        }

        if (match.isLive && match.statusText.isNotBlank()) {
            Text(match.statusText, style = MaterialTheme.typography.labelSmall, color = palette.progressOrange, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SportStreamCard(stream: SportStreamItem, onClick: () -> Unit) {
    val palette = LocalBitStreamPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface1)
            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface2)
                .border(0.75.dp, palette.hairline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(sportIcon(stream.sportTag), contentDescription = null, tint = palette.progressOrange, modifier = Modifier.size(22.dp))
            if (stream.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = stream.logoUrl,
                    contentDescription = stream.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(stream.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(palette.surface3).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text(stream.sportTag, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(palette.liveRed))
                    Text("LIVE", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
            }
        }
        Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(palette.surface3), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Watch", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AddSportStreamDialog(
    defaultTag: String,
    onDismiss: () -> Unit,
    onAdd: (String, String, String) -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf(defaultTag) }
    val tags = listOf("Cricket", "Football", "Basketball", "Tennis", "Motorsport", "Combat")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface1,
        title = { Text("Add Sports Stream", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Stream URL (.m3u8 / HTTP / RTSP)") },
                    placeholder = { Text("https://example.com/sports.m3u8", color = palette.textTertiary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Channel / match name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tags.forEach { tag ->
                        val active = selectedTag == tag
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.accent else palette.surface2,
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { selectedTag = tag },
                        ) {
                            Text(
                                text = tag,
                                color = if (active) palette.onAccent else palette.textSecondary,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) } },
        confirmButton = {
            Button(
                enabled = url.isNotBlank(),
                onClick = { onAdd(name, url, selectedTag) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
            ) {
                Text("Add", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

private fun sportIcon(sport: String) = when (sport.lowercase()) {
    "cricket" -> Icons.Rounded.SportsCricket
    "basketball" -> Icons.Rounded.SportsBasketball
    "tennis" -> Icons.Rounded.SportsTennis
    "motorsport" -> Icons.Rounded.DirectionsCar
    "combat" -> Icons.Rounded.SportsMma
    else -> Icons.Rounded.SportsSoccer
}
