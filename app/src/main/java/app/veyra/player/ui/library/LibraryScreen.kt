package app.veyra.player.ui.library

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.veyra.player.data.db.NetworkStreamEntity
import app.veyra.player.data.db.PlaybackRecordEntity
import app.veyra.player.data.media.ThumbnailLoader
import app.veyra.player.data.model.SortOrder
import app.veyra.player.data.model.VideoFolder
import app.veyra.player.data.model.VideoItem
import app.veyra.player.ui.components.VeyraLogoMark
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.util.formatFileSize
import app.veyra.player.util.formatMs

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    hasStoragePermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayVideo: (uri: String, title: String, folderPath: String, forceFromStart: Boolean, playlist: List<Pair<String, String>>) -> Unit,
    onPlayStream: (url: String, title: String, username: String, password: String) -> Unit,
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val openedFolderPath by viewModel.openedFolderPath.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val allVideos by viewModel.allVideos.collectAsState()
    val streams by viewModel.streams.collectAsState()
    val recent by viewModel.recentRecords.collectAsState()

    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showAddStreamDialog by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }

    val activeFolder = remember(folders, openedFolderPath) {
        openedFolderPath?.let { path -> folders.firstOrNull { it.path == path } }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeFolder != null) {
                        IconButton(onClick = { viewModel.openFolder(null) }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to folders",
                                tint = VeyraColors.TextPrimary,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeFolder.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${activeFolder.count} videos · ${formatFileSize(activeFolder.totalSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    } else {
                        VeyraLogoMark(modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "VEYRA",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.4.sp,
                            color = VeyraColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) viewModel.setSearchQuery("")
                    }) {
                        Icon(
                            if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = VeyraColors.TextSecondary,
                        )
                    }
                    IconButton(onClick = { showAddStreamDialog = true }) {
                        Icon(
                            Icons.Rounded.AddLink,
                            contentDescription = "Add Network Stream",
                            tint = VeyraColors.TextSecondary,
                        )
                    }
                    IconButton(onClick = onOpenFilePicker) {
                        Icon(
                            Icons.Rounded.FolderOpen,
                            contentDescription = "Open File",
                            tint = VeyraColors.TextSecondary,
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = VeyraColors.TextSecondary,
                        )
                    }
                }

                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        placeholder = { Text("Search videos, folders, or streams…", color = VeyraColors.TextTertiary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VeyraColors.Cyan,
                            unfocusedBorderColor = VeyraColors.Hairline,
                            focusedContainerColor = VeyraColors.Surface1,
                            unfocusedContainerColor = VeyraColors.Surface1,
                            cursorColor = VeyraColors.Cyan,
                            focusedTextColor = VeyraColors.TextPrimary,
                            unfocusedTextColor = VeyraColors.TextPrimary,
                        ),
                    )
                }

                if (activeFolder == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LibraryTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) VeyraColors.CyanMuted else VeyraColors.Surface1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(
                                        1.dp,
                                        if (selected) VeyraColors.Cyan.copy(alpha = 0.55f) else VeyraColors.Hairline,
                                        RoundedCornerShape(999.dp),
                                    )
                                    .clickable { viewModel.selectTab(tab) },
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) VeyraColors.Cyan else VeyraColors.TextSecondary,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (selectedTab == LibraryTab.VIDEOS) {
                            Box {
                                IconButton(
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = "Sort",
                                        tint = VeyraColors.TextSecondary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                    containerColor = VeyraColors.Surface2,
                                ) {
                                    SortOrder.entries.forEach { order ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    order.label,
                                                    color = if (prefs.sortOrder == order) VeyraColors.Cyan else VeyraColors.TextPrimary,
                                                )
                                            },
                                            onClick = {
                                                viewModel.setSortOrder(order)
                                                showSortMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = viewModel::toggleGridView,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    if (prefs.gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                    contentDescription = "Toggle layout",
                                    tint = VeyraColors.TextSecondary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Box {
                            IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", tint = VeyraColors.TextSecondary, modifier = Modifier.size(19.dp))
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = VeyraColors.Surface2,
                            ) {
                                SortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.label, color = if (prefs.sortOrder == order) VeyraColors.Cyan else VeyraColors.TextPrimary) },
                                        onClick = {
                                            viewModel.setSortOrder(order)
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = viewModel::toggleGridView, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (prefs.gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = "Toggle layout",
                                tint = VeyraColors.TextSecondary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(VeyraColors.Hairline)
                )
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isScanning,
            onRefresh = viewModel::refreshLibrary,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            when {
                !hasStoragePermission && (selectedTab == LibraryTab.FOLDERS || selectedTab == LibraryTab.VIDEOS) -> {
                    PermissionOnboarding(
                        onGrantClick = onRequestPermission,
                        onOpenFileClick = onOpenFilePicker,
                        onStreamClick = { showAddStreamDialog = true },
                    )
                }

                activeFolder != null -> {
                    val playlist = remember(activeFolder.videos) {
                        activeFolder.videos.map { it.uri to it.title }
                    }
                    VideoCollectionContent(
                        videos = activeFolder.videos,
                        gridView = prefs.gridView,
                        thumbnailLoader = viewModel.thumbnailLoader,
                        onPlay = { video, fromStart ->
                            onPlayVideo(video.uri, video.title, video.folderPath, fromStart, playlist)
                        },
                        onMarkCompleted = viewModel::markCompleted,
                        onResetProgress = viewModel::resetProgress,
                        onShowInfo = { infoVideo = it },
                    )
                }

                selectedTab == LibraryTab.FOLDERS -> {
                    if (folders.isEmpty()) {
                        EmptyLibraryState(
                            icon = Icons.Rounded.Folder,
                            title = if (isScanning) "Scanning device media…" else "No video folders found",
                            subtitle = "Pull down to rescan, open any video file directly, or add a network stream.",
                            primaryLabel = "Open File",
                            onPrimary = onOpenFilePicker,
                            secondaryLabel = "Add Stream",
                            onSecondary = { showAddStreamDialog = true },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(folders, key = { it.path }) { folder ->
                                FolderCard(folder = folder, onClick = { viewModel.openFolder(folder.path) })
                            }
                        }
                    }
                }

                selectedTab == LibraryTab.VIDEOS -> {
                    if (allVideos.isEmpty()) {
                        EmptyLibraryState(
                            icon = Icons.Rounded.VideoLibrary,
                            title = if (isScanning) "Indexing videos…" else "No videos found",
                            subtitle = "MKV, MP4, AVI, FLV, RMVB, WebM, TS, and M2TS are all supported.",
                            primaryLabel = "Open File",
                            onPrimary = onOpenFilePicker,
                            secondaryLabel = "Rescan",
                            onSecondary = viewModel::refreshLibrary,
                        )
                    } else {
                        val playlist = remember(allVideos) { allVideos.map { it.uri to it.title } }
                        VideoCollectionContent(
                            videos = allVideos,
                            gridView = prefs.gridView,
                            thumbnailLoader = viewModel.thumbnailLoader,
                            onPlay = { video, fromStart ->
                                onPlayVideo(video.uri, video.title, video.folderPath, fromStart, playlist)
                            },
                            onMarkCompleted = viewModel::markCompleted,
                            onResetProgress = viewModel::resetProgress,
                            onShowInfo = { infoVideo = it },
                        )
                    }
                }

                selectedTab == LibraryTab.STREAMS -> {
                    if (streams.isEmpty()) {
                        EmptyLibraryState(
                            icon = Icons.Rounded.Public,
                            title = "No network streams saved",
                            subtitle = "Stream HTTP, HTTPS, HLS (.m3u8), DASH (.mpd), RTSP, WebDAV, or SMBv2/v3 shares.",
                            primaryLabel = "Add Stream URL",
                            onPrimary = { showAddStreamDialog = true },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(streams, key = { it.id }) { stream ->
                                StreamCard(
                                    stream = stream,
                                    onPlay = {
                                        viewModel.touchStream(stream.id)
                                        onPlayStream(stream.url, stream.name, stream.username, stream.password)
                                    },
                                    onDelete = { viewModel.deleteStream(stream.id) },
                                )
                            }
                        }
                    }
                }

                selectedTab == LibraryTab.RECENT -> {
                    if (recent.isEmpty()) {
                        EmptyLibraryState(
                            icon = Icons.Rounded.History,
                            title = "No watch history yet",
                            subtitle = "Resume positions, subtitle offsets, zoom, and decoder modes are saved automatically.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(recent, key = { it.uri }) { rec ->
                                RecentCard(
                                    record = rec,
                                    onPlay = {
                                        onPlayVideo(rec.uri, rec.title, rec.folderPath, false, emptyList())
                                    },
                                    onDelete = { viewModel.deleteHistoryEntry(rec.uri) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddStreamDialog) {
        AddStreamDialog(
            onDismiss = { showAddStreamDialog = false },
            onAdd = { name, url, user, pass ->
                viewModel.addStream(name, url, user, pass)
                showAddStreamDialog = false
            },
            onPlayNow = { name, url, user, pass ->
                viewModel.addStream(name, url, user, pass)
                showAddStreamDialog = false
                onPlayStream(url.trim(), name.trim().ifBlank { "Stream" }, user.trim(), pass)
            },
        )
    }

    infoVideo?.let { video ->
        VideoInfoSheet(video = video, onDismiss = { infoVideo = null })
    }
}

@Composable
private fun VideoCollectionContent(
    videos: List<VideoItem>,
    gridView: Boolean,
    thumbnailLoader: ThumbnailLoader,
    onPlay: (VideoItem, Boolean) -> Unit,
    onMarkCompleted: (String, Boolean) -> Unit,
    onResetProgress: (String) -> Unit,
    onShowInfo: (VideoItem) -> Unit,
) {
    if (gridView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(videos, key = { it.uri }) { video ->
                VideoGridCard(
                    video = video,
                    thumbnailLoader = thumbnailLoader,
                    onPlay = { onPlay(video, false) },
                    onPlayFromStart = { onPlay(video, true) },
                    onMarkCompleted = { onMarkCompleted(video.uri, !video.isCompleted) },
                    onResetProgress = { onResetProgress(video.uri) },
                    onShowInfo = { onShowInfo(video) },
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(videos, key = { it.uri }) { video ->
                VideoListRow(
                    video = video,
                    thumbnailLoader = thumbnailLoader,
                    onPlay = { onPlay(video, false) },
                    onPlayFromStart = { onPlay(video, true) },
                    onMarkCompleted = { onMarkCompleted(video.uri, !video.isCompleted) },
                    onResetProgress = { onResetProgress(video.uri) },
                    onShowInfo = { onShowInfo(video) },
                )
            }
        }
    }
}

@Composable
private fun FolderCard(folder: VideoFolder, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(VeyraColors.CyanMuted),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Folder,
                contentDescription = null,
                tint = VeyraColors.Cyan,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (folder.newCount > 0) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(VeyraColors.CyanMuted)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${folder.newCount} NEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = VeyraColors.Cyan,
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${folder.count} ${if (folder.count == 1) "video" else "videos"} · ${formatFileSize(folder.totalSizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun VideoThumbnail(
    video: VideoItem,
    thumbnailLoader: ThumbnailLoader,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(video.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(video.uri) {
        bitmap = thumbnailLoader.load(video.uri)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(VeyraColors.Surface2),
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF10151E), Color(0xFF0A0D13))
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = VeyraColors.TextTertiary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        // Top-left NEW badge
        if (video.isNew) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(VeyraColors.Cyan)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "NEW",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF00141A),
                )
            }
        }

        // Top-right Resolution badge
        val isUhd = video.resolutionTag == "4K" || video.resolutionTag == "8K"
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (isUhd) Color(0xCC241800) else Color(0xBF000000))
                .border(
                    0.5.dp,
                    if (isUhd) VeyraColors.Amber.copy(alpha = 0.7f) else VeyraColors.Hairline,
                    RoundedCornerShape(5.dp),
                )
                .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            Text(
                text = video.resolutionTag,
                style = MaterialTheme.typography.labelSmall,
                color = if (isUhd) VeyraColors.Amber else VeyraColors.TextPrimary,
            )
        }

        // Bottom-right Duration badge
        if (video.durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xD6000000))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = formatMs(video.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = VeyraColors.TextPrimary,
                )
            }
        }

        // Bottom hairline resume bar
        if (video.progressFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color(0x66000000)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(video.progressFraction)
                        .height(3.dp)
                        .background(if (video.isCompleted) VeyraColors.Emerald else VeyraColors.Cyan),
                )
            }
        }
    }
}

@Composable
private fun VideoListRow(
    video: VideoItem,
    thumbnailLoader: ThumbnailLoader,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onMarkCompleted: () -> Unit,
    onResetProgress: () -> Unit,
    onShowInfo: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumbnail(
            video = video,
            thumbnailLoader = thumbnailLoader,
            modifier = Modifier
                .width(136.dp)
                .aspectRatio(16f / 9f),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            val ext = video.displayName.substringAfterLast('.', "").uppercase()
            Text(
                text = listOfNotNull(
                    ext.takeIf { it.isNotBlank() && it.length <= 5 },
                    formatFileSize(video.sizeBytes),
                    if (video.width > 0 && video.height > 0) "${video.width}×${video.height}" else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = VeyraColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (video.resumePositionMs > 3_000L && !video.isCompleted) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Resume at ${formatMs(video.resumePositionMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VeyraColors.Cyan,
                )
            }
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = VeyraColors.TextTertiary)
            }
            VideoContextMenu(
                expanded = menuExpanded,
                isCompleted = video.isCompleted,
                hasProgress = video.resumePositionMs > 0L,
                onDismiss = { menuExpanded = false },
                onPlayFromStart = { menuExpanded = false; onPlayFromStart() },
                onMarkCompleted = { menuExpanded = false; onMarkCompleted() },
                onResetProgress = { menuExpanded = false; onResetProgress() },
                onShowInfo = { menuExpanded = false; onShowInfo() },
            )
        }
    }
}

@Composable
private fun VideoGridCard(
    video: VideoItem,
    thumbnailLoader: ThumbnailLoader,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onMarkCompleted: () -> Unit,
    onResetProgress: () -> Unit,
    onShowInfo: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay),
    ) {
        VideoThumbnail(
            video = video,
            thumbnailLoader = thumbnailLoader,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatFileSize(video.sizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = VeyraColors.TextTertiary,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = VeyraColors.TextTertiary, modifier = Modifier.size(18.dp))
                }
                VideoContextMenu(
                    expanded = menuExpanded,
                    isCompleted = video.isCompleted,
                    hasProgress = video.resumePositionMs > 0L,
                    onDismiss = { menuExpanded = false },
                    onPlayFromStart = { menuExpanded = false; onPlayFromStart() },
                    onMarkCompleted = { menuExpanded = false; onMarkCompleted() },
                    onResetProgress = { menuExpanded = false; onResetProgress() },
                    onShowInfo = { menuExpanded = false; onShowInfo() },
                )
            }
        }
    }
}

@Composable
private fun VideoContextMenu(
    expanded: Boolean,
    isCompleted: Boolean,
    hasProgress: Boolean,
    onDismiss: () -> Unit,
    onPlayFromStart: () -> Unit,
    onMarkCompleted: () -> Unit,
    onResetProgress: () -> Unit,
    onShowInfo: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = VeyraColors.Surface2,
    ) {
        DropdownMenuItem(text = { Text("Play from start") }, onClick = onPlayFromStart)
        DropdownMenuItem(
            text = { Text(if (isCompleted) "Mark unwatched" else "Mark watched") },
            onClick = onMarkCompleted,
        )
        if (hasProgress) {
            DropdownMenuItem(text = { Text("Clear resume point") }, onClick = onResetProgress)
        }
        DropdownMenuItem(
            text = { Text("Media details") },
            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onShowInfo,
        )
    }
}

@Composable
private fun StreamCard(
    stream: NetworkStreamEntity,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(VeyraColors.Surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Link, contentDescription = null, tint = VeyraColors.Cyan, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stream.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(VeyraColors.CyanMuted)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(stream.protocol, style = MaterialTheme.typography.labelSmall, color = VeyraColors.Cyan)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = stream.url,
                style = MaterialTheme.typography.bodySmall,
                color = VeyraColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete stream", tint = VeyraColors.TextTertiary)
        }
    }
}

@Composable
private fun RecentCard(
    record: PlaybackRecordEntity,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    val fraction = if (record.durationMs > 0L) (record.positionMs.toFloat() / record.durationMs).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(VeyraColors.CyanMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VeyraColors.Cyan)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val posText = if (record.isCompleted) "Completed" else "${formatMs(record.positionMs)} / ${formatMs(record.durationMs)}"
                Text(
                    text = "$posText · ${record.decoderMode.replace("_PLUS", "+")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = VeyraColors.TextTertiary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = VeyraColors.TextTertiary, modifier = Modifier.size(18.dp))
            }
        }
        if (fraction > 0.01f) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(VeyraColors.Surface3),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(3.dp)
                        .background(if (record.isCompleted) VeyraColors.Emerald else VeyraColors.Cyan),
                )
            }
        }
    }
}

@Composable
private fun PermissionOnboarding(
    onGrantClick: () -> Unit,
    onOpenFileClick: () -> Unit,
    onStreamClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VeyraLogoMark(modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(20.dp))
        Text("Index Your Local Videos", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Grant video media access to browse folders with resume bars, resolution badges, and instant playback.",
            style = MaterialTheme.typography.bodyMedium,
            color = VeyraColors.TextSecondary,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onGrantClick,
            colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Cyan, contentColor = Color(0xFF00141A)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Text("Grant Media Access", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onOpenFileClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                Text("Open File", color = VeyraColors.TextPrimary)
            }
            OutlinedButton(
                onClick = onStreamClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                Text("Stream URL", color = VeyraColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(VeyraColors.Surface1)
                .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = VeyraColors.Cyan, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = VeyraColors.TextTertiary)
        if (primaryLabel != null && onPrimary != null) {
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPrimary,
                    colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Cyan, contentColor = Color(0xFF00141A)),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(primaryLabel, fontWeight = FontWeight.SemiBold)
                }
                if (secondaryLabel != null && onSecondary != null) {
                    OutlinedButton(onClick = onSecondary, shape = RoundedCornerShape(12.dp)) {
                        Text(secondaryLabel, color = VeyraColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddStreamDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, user: String, pass: String) -> Unit,
    onPlayNow: (name: String, url: String, user: String, pass: String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val showAuth = url.trim().lowercase().let { it.startsWith("smb://") || it.startsWith("dav://") || it.startsWith("davs://") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VeyraColors.Surface1,
        title = { Text("Add Network Stream", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Stream URL") },
                    placeholder = { Text("https:// · rtsp:// · smb:// · davs://", color = VeyraColors.TextTertiary) },
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = {
                            clipboard.getText()?.text?.trim()?.takeIf { it.isNotBlank() }?.let { url = it }
                        }) {
                            Text("Paste", color = VeyraColors.Cyan, fontSize = 12.sp)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Label (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                AnimatedVisibility(visible = showAuth) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password (optional)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = VeyraColors.TextSecondary) }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    enabled = url.isNotBlank(),
                    onClick = { onAdd(name, url, username, password) },
                ) { Text("Save", color = VeyraColors.TextPrimary) }
                Button(
                    enabled = url.isNotBlank(),
                    onClick = { onPlayNow(name, url, username, password) },
                    colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Cyan, contentColor = Color(0xFF00141A)),
                ) { Text("Play", fontWeight = FontWeight.SemiBold) }
            }
        },
    )
}

@Composable
private fun VideoInfoSheet(video: VideoItem, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = VeyraColors.Surface1,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(video.title, style = MaterialTheme.typography.titleMedium)
            DetailRow("File", video.displayName)
            DetailRow("Folder", video.folderPath)
            DetailRow("Resolution", if (video.width > 0) "${video.width} × ${video.height} (${video.resolutionTag})" else "Unknown")
            DetailRow("Duration", formatMs(video.durationMs))
            DetailRow("Size", formatFileSize(video.sizeBytes))
            DetailRow("MIME", video.mimeType)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary)
        Spacer(Modifier.width(16.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
