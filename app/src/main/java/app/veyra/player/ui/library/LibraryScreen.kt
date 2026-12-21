package app.veyra.player.ui.library

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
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
import app.veyra.player.data.db.ChannelEntity
import app.veyra.player.data.db.NetworkStreamEntity
import app.veyra.player.data.media.ThumbnailLoader
import app.veyra.player.data.model.MediaFolder
import app.veyra.player.data.model.VideoItem
import app.veyra.player.data.youtube.YouTubeStreamExtractor
import app.veyra.player.ui.components.BitStreamLogoMark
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
    onPlayStream: (url: String, title: String, username: String, password: String, isLive: Boolean) -> Unit,
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val visibleTabs by viewModel.visibleTabs.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val openedFolderPath by viewModel.openedFolderPath.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val isLoadingChannels by viewModel.isLoadingChannels.collectAsState()
    val channelsError by viewModel.channelsError.collectAsState()
    val selectedChannelCategory by viewModel.selectedChannelCategory.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val allVideos by viewModel.allVideos.collectAsState()
    val allAudios by viewModel.allAudios.collectAsState()
    val continueWatching by viewModel.continueWatchingVideo.collectAsState()
    val streams by viewModel.streams.collectAsState()
    val channels by viewModel.channels.collectAsState()
    val customPlaylists by viewModel.customPlaylists.collectAsState()
    val playerState by viewModel.playerState.collectAsState()

    var showSearch by remember { mutableStateOf(false) }
    var showAddStreamDialog by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }

    val activeFolder = remember(folders, openedFolderPath) {
        openedFolderPath?.let { path -> folders.firstOrNull { it.path == path } }
    }

    // Proper system back-gesture handling inside nested Library states
    BackHandler(enabled = showSearch) {
        showSearch = false
        viewModel.setSearchQuery("")
    }
    BackHandler(enabled = !showSearch && activeFolder != null) {
        viewModel.openFolder(null)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding(),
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
                                text = buildFolderSubtitle(activeFolder, prefs.showAudioTab),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    } else {
                        BitStreamLogoMark(modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "BitStream",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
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
                            tint = VeyraColors.TextPrimary.copy(alpha = 0.9f),
                        )
                    }
                    IconButton(onClick = { showAddStreamDialog = true }) {
                        Icon(
                            Icons.Rounded.Link,
                            contentDescription = "Add Stream",
                            tint = VeyraColors.TextPrimary.copy(alpha = 0.9f),
                        )
                    }
                    IconButton(onClick = onOpenFilePicker) {
                        Icon(
                            Icons.Rounded.FolderOpen,
                            contentDescription = "Open File",
                            tint = VeyraColors.TextPrimary.copy(alpha = 0.9f),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = VeyraColors.TextPrimary.copy(alpha = 0.9f),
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
                        placeholder = { Text("Search folders, videos, audio, or channels…", color = VeyraColors.TextTertiary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VeyraColors.Accent,
                            unfocusedBorderColor = VeyraColors.Hairline,
                            focusedContainerColor = VeyraColors.Surface1,
                            unfocusedContainerColor = VeyraColors.Surface1,
                            cursorColor = VeyraColors.Accent,
                            focusedTextColor = VeyraColors.TextPrimary,
                            unfocusedTextColor = VeyraColors.TextPrimary,
                        ),
                    )
                }

                if (activeFolder == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = selectedTab == tab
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
                                    .clickable { viewModel.selectTab(tab) },
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                    ),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val isRefreshing = if (selectedTab == LibraryTab.CHANNELS) isLoadingChannels else isScanning
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                if (selectedTab == LibraryTab.CHANNELS) viewModel.refreshChannels()
                else viewModel.refreshLibrary()
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            when {
                !hasStoragePermission && (selectedTab == LibraryTab.FOLDERS || selectedTab == LibraryTab.VIDEOS || selectedTab == LibraryTab.AUDIO) -> {
                    PermissionOnboarding(
                        onGrantClick = onRequestPermission,
                        onOpenFileClick = onOpenFilePicker,
                        onStreamClick = { showAddStreamDialog = true },
                    )
                }

                activeFolder != null -> {
                    FolderDetailContent(
                        folder = activeFolder,
                        showAudio = prefs.showAudioTab,
                        gridView = prefs.gridView,
                        thumbnailLoader = viewModel.thumbnailLoader,
                        playerState = playerState,
                        onToggleGrid = viewModel::toggleGridView,
                        onCycleSort = viewModel::cycleSortOrder,
                        onPlayVideo = { video, fromStart ->
                            val playlist = activeFolder.videos.map { it.uri to it.title }
                            onPlayVideo(video.uri, video.title, video.folderPath, fromStart, playlist)
                        },
                        onPlayAudio = { idx ->
                            viewModel.playAudioList(activeFolder.audios, idx, shuffle = false)
                        },
                        onMarkCompleted = viewModel::markCompleted,
                        onResetProgress = viewModel::resetProgress,
                        onShowInfo = { infoVideo = it },
                    )
                }

                selectedTab == LibraryTab.FOLDERS -> {
                    FoldersTabContent(
                        folders = folders,
                        continueWatching = continueWatching,
                        showAudioBadges = prefs.showAudioTab,
                        sortLabel = prefs.sortOrder.label,
                        isScanning = isScanning,
                        thumbnailLoader = viewModel.thumbnailLoader,
                        onCycleSort = viewModel::cycleSortOrder,
                        onContinuePlay = { vid ->
                            onPlayVideo(vid.uri, vid.title, vid.folderPath, false, emptyList())
                        },
                        onOpenFolder = { viewModel.openFolder(it.path) },
                        onOpenFilePicker = onOpenFilePicker,
                        onAddStream = { showAddStreamDialog = true },
                    )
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
                        Column(Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("VIDEOS · ${allVideos.size}", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Sort: ${prefs.sortOrder.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VeyraColors.TextPrimary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = viewModel::cycleSortOrder)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                    IconButton(onClick = viewModel::toggleGridView, modifier = Modifier.size(32.dp)) {
                                        Icon(
                                            if (prefs.gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                            contentDescription = "Toggle layout",
                                            tint = VeyraColors.TextSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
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
                }

                selectedTab == LibraryTab.AUDIO -> {
                    AudioTabContent(
                        audios = allAudios,
                        sortOrder = prefs.audioSortOrder,
                        playerState = playerState,
                        onPlayAll = { viewModel.playAudioList(allAudios, 0, shuffle = false) },
                        onShuffle = { viewModel.playAudioList(allAudios, 0, shuffle = true) },
                        onCycleSort = viewModel::cycleAudioSortOrder,
                        onPlayTrack = { idx -> viewModel.playAudioList(allAudios, idx, shuffle = false) },
                        onToggleMiniPlayPause = viewModel::toggleAudioPlayPause,
                        onMiniNext = viewModel::skipAudioNext,
                        onOpenMiniPlayer = {
                            if (playerState.mediaUri.isNotBlank()) {
                                onPlayVideo(playerState.mediaUri, playerState.mediaTitle, "", false, emptyList())
                            }
                        },
                    )
                }

                selectedTab == LibraryTab.STREAMS -> {
                    if (streams.isEmpty()) {
                        EmptyLibraryState(
                            icon = Icons.Rounded.Public,
                            title = "No streams saved",
                            subtitle = "Paste YouTube links, HTTP/HTTPS, HLS (.m3u8), DASH (.mpd), RTSP, WebDAV, or SMBv2/v3 URLs.",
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
                                        onPlayStream(stream.url, stream.name, stream.username, stream.password, false)
                                    },
                                    onDelete = { viewModel.deleteStream(stream.id) },
                                )
                            }
                        }
                    }
                }

                selectedTab == LibraryTab.CHANNELS -> {
                    ChannelsTabContent(
                        channels = channels,
                        customPlaylists = customPlaylists,
                        selectedCategory = selectedChannelCategory,
                        isLoading = isLoadingChannels,
                        errorMessage = channelsError,
                        onSelectCategory = viewModel::selectChannelCategory,
                        onRefresh = viewModel::refreshChannels,
                        onPlayChannel = { ch: ChannelEntity ->
                            onPlayStream(ch.url, ch.name, "", "", true)
                        },
                        onAddPlaylist = viewModel::addCustomPlaylist,
                        onDeletePlaylist = viewModel::deleteCustomPlaylist,
                    )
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
                val cleanUrl = url.trim()
                val label = name.trim().ifBlank {
                    if (YouTubeStreamExtractor.isYouTubeUrl(cleanUrl)) "YouTube" else "Stream"
                }
                viewModel.addStream(label, cleanUrl, user, pass)
                showAddStreamDialog = false
                onPlayStream(cleanUrl, label, user.trim(), pass, false)
            },
        )
    }

    infoVideo?.let { video ->
        VideoInfoSheet(video = video, onDismiss = { infoVideo = null })
    }
}

@Composable
private fun FoldersTabContent(
    folders: List<MediaFolder>,
    continueWatching: VideoItem?,
    showAudioBadges: Boolean,
    sortLabel: String,
    isScanning: Boolean,
    thumbnailLoader: ThumbnailLoader,
    onCycleSort: () -> Unit,
    onContinuePlay: (VideoItem) -> Unit,
    onOpenFolder: (MediaFolder) -> Unit,
    onOpenFilePicker: () -> Unit,
    onAddStream: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // CONTINUE WATCHING Card at top (matches Home · Folders mockup!)
        continueWatching?.let { vid ->
            item(key = "continue_watching") {
                ContinueWatchingCard(
                    video = vid,
                    thumbnailLoader = thumbnailLoader,
                    onClick = { onContinuePlay(vid) },
                )
                Spacer(Modifier.height(6.dp))
            }
        }

        item(key = "folders_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "FOLDERS · ${folders.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = VeyraColors.TextSecondary,
                )
                Text(
                    text = "Sort: $sortLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = VeyraColors.TextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCycleSort)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        if (folders.isEmpty()) {
            item(key = "empty") {
                EmptyLibraryState(
                    icon = Icons.Rounded.Folder,
                    title = if (isScanning) "Scanning device media…" else "No media folders found",
                    subtitle = "Pull down to rescan, open a file directly, or paste a YouTube/stream URL.",
                    primaryLabel = "Open File",
                    onPrimary = onOpenFilePicker,
                    secondaryLabel = "Add Stream",
                    onSecondary = onAddStream,
                )
            }
        } else {
            items(folders, key = { it.path }) { folder ->
                FolderCard(
                    folder = folder,
                    showAudio = showAudioBadges,
                    onClick = { onOpenFolder(folder) },
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    video: VideoItem,
    thumbnailLoader: ThumbnailLoader,
    onClick: () -> Unit,
) {
    var bitmap by remember(video.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(video.uri) { bitmap = thumbnailLoader.load(video.uri) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(106.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.radialGradient(listOf(Color(0xFF394656), Color(0xFF161B23)))
                ),
        ) {
            bitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(0x66000000)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(video.progressFraction.coerceIn(0.03f, 1f))
                        .height(4.dp)
                        .background(VeyraColors.Accent),
                )
            }
        }

        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "CONTINUE WATCHING",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                color = VeyraColors.TextSecondary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${formatMs(video.resumePositionMs)} of ${formatMs(video.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = VeyraColors.TextSecondary,
            )
        }

        Spacer(Modifier.width(10.dp))
        Surface(
            shape = CircleShape,
            color = VeyraColors.Accent,
            modifier = Modifier.size(46.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = VeyraColors.OnAccent, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun FolderCard(
    folder: MediaFolder,
    showAudio: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(VeyraColors.Surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Folder,
                contentDescription = null,
                tint = Color(0xFFD5DAE3),
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildFolderSubtitle(folder, showAudio),
                style = MaterialTheme.typography.bodySmall,
                color = VeyraColors.TextSecondary,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (folder.hasVideos) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(VeyraColors.Surface2)
                                .border(0.75.dp, VeyraColors.Hairline, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = VeyraColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (showAudio && folder.hasAudios) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(VeyraColors.Surface2)
                                .border(0.75.dp, VeyraColors.Hairline, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = VeyraColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = VeyraColors.TextTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun FolderDetailContent(
    folder: MediaFolder,
    showAudio: Boolean,
    gridView: Boolean,
    thumbnailLoader: ThumbnailLoader,
    playerState: app.veyra.player.engine.PlayerState,
    onToggleGrid: () -> Unit,
    onCycleSort: () -> Unit,
    onPlayVideo: (VideoItem, Boolean) -> Unit,
    onPlayAudio: (Int) -> Unit,
    onMarkCompleted: (String, Boolean) -> Unit,
    onResetProgress: (String) -> Unit,
    onShowInfo: (VideoItem) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (folder.videos.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("VIDEOS · ${folder.videoCount}", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                    Row {
                        IconButton(onClick = onCycleSort, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Sort", tint = VeyraColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onToggleGrid, modifier = Modifier.size(28.dp)) {
                            Icon(
                                if (gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = "Toggle layout",
                                tint = VeyraColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            items(folder.videos, key = { it.uri }) { video ->
                VideoListRow(
                    video = video,
                    thumbnailLoader = thumbnailLoader,
                    onPlay = { onPlayVideo(video, false) },
                    onPlayFromStart = { onPlayVideo(video, true) },
                    onMarkCompleted = { onMarkCompleted(video.uri, !video.isCompleted) },
                    onResetProgress = { onResetProgress(video.uri) },
                    onShowInfo = { onShowInfo(video) },
                )
            }
        }
        if (showAudio && folder.audios.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("AUDIO · ${folder.audioCount}", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
            }
            itemsIndexed(folder.audios, key = { _, a -> a.uri }) { idx, audio ->
                AudioTrackRow(
                    audio = audio,
                    tint = listOf(VeyraColors.AudioBlue, VeyraColors.AudioPlum, VeyraColors.AudioSage)[idx % 3],
                    isActive = playerState.isAudioMode && playerState.mediaUri == audio.uri,
                    onClick = { onPlayAudio(idx) },
                )
            }
        }
    }
}

private fun buildFolderSubtitle(folder: MediaFolder, showAudio: Boolean): String {
    val parts = mutableListOf<String>()
    if (folder.videoCount > 0) parts += "${folder.videoCount} ${if (folder.videoCount == 1) "video" else "videos"}"
    if (showAudio && folder.audioCount > 0) parts += "${folder.audioCount} ${if (folder.audioCount == 1) "audio" else "audios"}"
    parts += formatFileSize(folder.totalSizeBytes)
    return parts.joinToString(" · ")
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
private fun VideoThumbnail(
    video: VideoItem,
    thumbnailLoader: ThumbnailLoader,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(video.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(video.uri) { bitmap = thumbnailLoader.load(video.uri) }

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
                    .background(Brush.linearGradient(listOf(Color(0xFF1A2029), Color(0xFF101318)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VeyraColors.TextTertiary, modifier = Modifier.size(26.dp))
            }
        }

        if (video.isNew) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(VeyraColors.Accent)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text("NEW", style = MaterialTheme.typography.labelSmall, color = VeyraColors.OnAccent)
            }
        }

        val isUhd = video.resolutionTag == "4K" || video.resolutionTag == "8K"
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (isUhd) Color(0xCC241C08) else Color(0xBF000000))
                .border(0.5.dp, if (isUhd) VeyraColors.Amber.copy(alpha = 0.7f) else VeyraColors.Hairline, RoundedCornerShape(5.dp))
                .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            Text(video.resolutionTag, style = MaterialTheme.typography.labelSmall, color = if (isUhd) VeyraColors.Amber else VeyraColors.TextPrimary)
        }

        if (video.durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xD6000000))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(formatMs(video.durationMs), style = MaterialTheme.typography.labelSmall, color = VeyraColors.TextPrimary)
            }
        }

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
                        .background(if (video.isCompleted) VeyraColors.Emerald else VeyraColors.Accent),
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
            .clip(RoundedCornerShape(16.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumbnail(
            video = video,
            thumbnailLoader = thumbnailLoader,
            modifier = Modifier.width(132.dp).aspectRatio(16f / 9f),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(video.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            val ext = video.displayName.substringAfterLast('.', "").uppercase()
            Text(
                text = listOfNotNull(
                    ext.takeIf { it.isNotBlank() && it.length <= 5 },
                    formatFileSize(video.sizeBytes),
                    if (video.isHidden) "Hidden" else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = VeyraColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (video.resumePositionMs > 3_000L && !video.isCompleted) {
                Spacer(Modifier.height(3.dp))
                Text("Resume at ${formatMs(video.resumePositionMs)}", style = MaterialTheme.typography.labelSmall, color = VeyraColors.TextPrimary)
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
            .clip(RoundedCornerShape(16.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay),
    ) {
        VideoThumbnail(video = video, thumbnailLoader = thumbnailLoader, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(video.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatFileSize(video.sizeBytes), style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary)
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
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = VeyraColors.Surface2) {
        DropdownMenuItem(text = { Text("Play from start") }, onClick = onPlayFromStart)
        DropdownMenuItem(text = { Text(if (isCompleted) "Mark unwatched" else "Mark watched") }, onClick = onMarkCompleted)
        if (hasProgress) DropdownMenuItem(text = { Text("Clear resume point") }, onClick = onResetProgress)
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
    val isYouTube = stream.protocol.equals("YouTube", ignoreCase = true)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(VeyraColors.Surface1)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isYouTube) Color(0x28FF4A4A) else VeyraColors.Surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isYouTube) Icons.Rounded.PlayArrow else Icons.Rounded.Link,
                contentDescription = null,
                tint = if (isYouTube) Color(0xFFFF5A5F) else VeyraColors.TextPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stream.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(VeyraColors.Surface3)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(stream.protocol, style = MaterialTheme.typography.labelSmall, color = VeyraColors.TextSecondary)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(stream.url, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete stream", tint = VeyraColors.TextTertiary)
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
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BitStreamLogoMark(modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(22.dp))
        Text("Index Your Local Media", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Grant video & audio access to browse folders with resume bars, audio queues, and instant playback.",
            style = MaterialTheme.typography.bodyMedium,
            color = VeyraColors.TextSecondary,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onGrantClick,
            colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Text("Grant Media Access", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenFileClick, shape = RoundedCornerShape(999.dp), modifier = Modifier.weight(1f).height(46.dp)) {
                Text("Open File", color = VeyraColors.TextPrimary)
            }
            OutlinedButton(onClick = onStreamClick, shape = RoundedCornerShape(999.dp), modifier = Modifier.weight(1f).height(46.dp)) {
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
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(VeyraColors.Surface1).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = VeyraColors.TextPrimary, modifier = Modifier.size(30.dp))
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
                    colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(primaryLabel, fontWeight = FontWeight.SemiBold)
                }
                if (secondaryLabel != null && onSecondary != null) {
                    OutlinedButton(onClick = onSecondary, shape = RoundedCornerShape(999.dp)) {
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
        title = { Text("Add Stream or YouTube URL", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Stream / YouTube URL") },
                    placeholder = { Text("youtube.com · .m3u8 · rtsp:// · smb://", color = VeyraColors.TextTertiary) },
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = {
                            clipboard.getText()?.text?.trim()?.takeIf { it.isNotBlank() }?.let { url = it }
                        }) {
                            Text("Paste", color = VeyraColors.Accent, fontSize = 12.sp)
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
                        OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password (optional)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = VeyraColors.TextSecondary) }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(enabled = url.isNotBlank(), onClick = { onAdd(name, url, username, password) }) { Text("Save", color = VeyraColors.TextPrimary) }
                Button(
                    enabled = url.isNotBlank(),
                    onClick = { onPlayNow(name, url, username, password) },
                    colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent),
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(video.title, style = MaterialTheme.typography.titleMedium)
            DetailRow("File", video.displayName)
            DetailRow("Folder", video.folderPath)
            DetailRow("Resolution", if (video.width > 0) "${video.width} × ${video.height} (${video.resolutionTag})" else "Unknown")
            DetailRow("Duration", formatMs(video.durationMs))
            DetailRow("Size", formatFileSize(video.sizeBytes))
            DetailRow("Hidden", if (video.isHidden) "Yes (.nomedia / dotfolder)" else "No")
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
