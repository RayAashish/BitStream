package app.veyra.player.ui.library

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.veyra.player.data.db.ChannelEntity
import app.veyra.player.data.db.NetworkStreamEntity
import app.veyra.player.data.db.PlaybackRecordEntity
import app.veyra.player.data.db.RadioStationEntity
import app.veyra.player.data.media.FileManagerHelper
import app.veyra.player.data.media.ThumbnailLoader
import app.veyra.player.data.model.AudioItem
import app.veyra.player.data.model.MediaFolder
import app.veyra.player.data.model.SortOrder
import app.veyra.player.data.model.SportStreamItem
import app.veyra.player.data.model.VideoItem
import app.veyra.player.data.youtube.YouTubeStreamExtractor
import app.veyra.player.ui.components.BitStream3DCard
import app.veyra.player.ui.components.BitStream3DDialog
import app.veyra.player.ui.components.BitStream3DDropdownMenu
import app.veyra.player.ui.components.BitStream3DMenuDivider
import app.veyra.player.ui.components.BitStream3DMenuItem
import app.veyra.player.ui.components.BitStream3DPillButton
import app.veyra.player.ui.components.BitStreamLogoMark
import app.veyra.player.ui.theme.LocalBitStreamPalette
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.util.formatFileSize
import app.veyra.player.util.formatMs

private sealed class RenameTarget {
    data class MediaFile(val path: String, val currentName: String) : RenameTarget()
    data class Folder(val path: String, val currentName: String) : RenameTarget()
}

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    hasStoragePermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onLaunchPlayer: (
        uri: String,
        title: String,
        subtitle: String,
        artworkUrl: String?,
        folderPath: String,
        mediaType: String,
        isAudioOnly: Boolean,
        isLive: Boolean,
        forceFromStart: Boolean,
        smbUser: String,
        smbPass: String,
        playlistUris: ArrayList<String>,
        playlistTitles: ArrayList<String>,
    ) -> Unit,
) {
    val context = LocalContext.current
    val selectedTab by viewModel.selectedTab.collectAsState()
    val visibleTabs by viewModel.visibleTabs.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val openedFolderPath by viewModel.openedFolderPath.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val isLoadingChannels by viewModel.isLoadingChannels.collectAsState()
    val channelsError by viewModel.channelsError.collectAsState()
    val selectedChannelCategory by viewModel.selectedChannelCategory.collectAsState()
    val isLoadingRadio by viewModel.isLoadingRadio.collectAsState()
    val radioError by viewModel.radioError.collectAsState()
    val selectedRadioFilter by viewModel.selectedRadioFilter.collectAsState()
    val isLoadingSports by viewModel.isLoadingSports.collectAsState()
    val sportsError by viewModel.sportsError.collectAsState()
    val selectedSportFilter by viewModel.selectedSportFilter.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val allVideos by viewModel.allVideos.collectAsState()
    val allAudios by viewModel.allAudios.collectAsState()
    val continueWatching by viewModel.continueWatchingVideo.collectAsState()
    val recentPlayed by viewModel.recentPlayed.collectAsState()
    val streams by viewModel.streams.collectAsState()
    val channels by viewModel.channels.collectAsState()
    val customPlaylists by viewModel.customPlaylists.collectAsState()
    val radioStations by viewModel.radioStations.collectAsState()
    val sportScores by viewModel.sportScores.collectAsState()
    val sportStreams by viewModel.sportStreams.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val toastMsg by viewModel.toastMessage.collectAsState()

    val activeFolder = remember(folders, openedFolderPath) {
        openedFolderPath?.let { path -> folders.firstOrNull { it.path == path } }
    }

    var showSearch by remember { mutableStateOf(false) }
    var showAddStreamDialog by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    var showAllFilesDialog by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }

    fun requireAllFilesAccess(action: () -> Unit) {
        if (FileManagerHelper.hasAllFilesAccess()) {
            action()
        } else {
            showAllFilesDialog = true
        }
    }
    var renameTarget by remember { mutableStateOf<RenameTarget?>(null) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedFolderPaths by remember { mutableStateOf<Set<String>>(emptySet()) }

    val inFileSelectionMode = selectedUris.isNotEmpty()
    val inFolderSelectionMode = selectedFolderPaths.isNotEmpty() && activeFolder == null && selectedTab == LibraryTab.FOLDERS
    val inSelectionMode = inFileSelectionMode || inFolderSelectionMode

    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    LaunchedEffect(selectedTab, openedFolderPath) {
        selectedUris = emptySet()
        selectedFolderPaths = emptySet()
    }

    fun toggleSelection(uri: String) {
        selectedFolderPaths = emptySet()
        selectedUris = if (uri in selectedUris) selectedUris - uri else selectedUris + uri
    }

    fun toggleFolderSelection(path: String) {
        selectedUris = emptySet()
        selectedFolderPaths = if (path in selectedFolderPaths) selectedFolderPaths - path else selectedFolderPaths + path
    }

    val selectableVideos: List<VideoItem> = when {
        activeFolder != null -> activeFolder.videos
        selectedTab == LibraryTab.VIDEOS -> allVideos
        else -> emptyList()
    }
    val selectableAudios: List<AudioItem> = when {
        activeFolder != null && prefs.showAudioTab -> activeFolder.audios
        selectedTab == LibraryTab.AUDIO -> allAudios
        else -> emptyList()
    }
    val allSelectableUris = remember(selectableVideos, selectableAudios) {
        (selectableVideos.map { it.uri } + selectableAudios.map { it.uri }).toSet()
    }
    val allFolderPaths = remember(folders) { folders.map { it.path }.toSet() }
    val selectedVideos = remember(selectableVideos, selectedUris) { selectableVideos.filter { it.uri in selectedUris } }
    val selectedAudios = remember(selectableAudios, selectedUris) { selectableAudios.filter { it.uri in selectedUris } }
    val selectedFolders = remember(folders, selectedFolderPaths) { folders.filter { it.path in selectedFolderPaths } }

    BackHandler(enabled = inSelectionMode) {
        selectedUris = emptySet()
        selectedFolderPaths = emptySet()
    }
    BackHandler(enabled = !inSelectionMode && showSearch) {
        showSearch = false
        viewModel.setSearchQuery("")
    }
    BackHandler(enabled = !inSelectionMode && !showSearch && activeFolder != null) {
        viewModel.openFolder(null)
    }

    fun launchAudioList(list: List<AudioItem>, startIndex: Int, shuffle: Boolean) {
        if (list.isEmpty()) return
        val ordered = if (shuffle) list.shuffled() else list
        val idx = if (shuffle) 0 else startIndex.coerceIn(0, ordered.lastIndex)
        val (uris, titles) = viewModel.playAudioQueueAndStart(ordered, idx, false)
        val target = ordered[idx]
        onLaunchPlayer(target.uri, target.displayName, target.folderName, null, target.folderPath, "AUDIO", true, false, true, "", "", uris, titles)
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
                if (inSelectionMode) {
                    val palette = LocalBitStreamPalette.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.surface1)
                            .border(1.dp, palette.progressOrange.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = {
                            selectedUris = emptySet()
                            selectedFolderPaths = emptySet()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = palette.textPrimary)
                        }
                        val selectionCount = if (inFolderSelectionMode) selectedFolderPaths.size else selectedUris.size
                        Text(
                            text = if (inFolderSelectionMode) "$selectionCount ${if (selectionCount == 1) "folder" else "folders"}" else "$selectionCount selected",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        val allSelected = if (inFolderSelectionMode) {
                            allFolderPaths.isNotEmpty() && selectedFolderPaths.size >= allFolderPaths.size
                        } else {
                            allSelectableUris.isNotEmpty() && selectedUris.size >= allSelectableUris.size
                        }
                        TextButton(onClick = {
                            if (inFolderSelectionMode) {
                                selectedFolderPaths = if (allSelected) emptySet() else allFolderPaths
                            } else {
                                selectedUris = if (allSelected) emptySet() else allSelectableUris
                            }
                        }) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = palette.progressOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (allSelected) "None" else "All", color = palette.progressOrange, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeFolder != null) {
                        IconButton(onClick = { viewModel.openFolder(null) }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = VeyraColors.TextPrimary)
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeFolder.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(buildFolderSubtitle(activeFolder, prefs.showAudioTab), style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        BitStreamLogoMark(modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("BitStream", fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = VeyraColors.TextPrimary, modifier = Modifier.weight(1f))
                    }

                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) viewModel.setSearchQuery("")
                    }) {
                        Icon(if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search, contentDescription = "Search", tint = VeyraColors.TextPrimary.copy(alpha = 0.9f))
                    }
                    IconButton(onClick = { showAddStreamDialog = true }) {
                        Icon(Icons.Rounded.Link, contentDescription = "Add Stream", tint = VeyraColors.TextPrimary.copy(alpha = 0.9f))
                    }
                    IconButton(onClick = onOpenFilePicker) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = "Open File", tint = VeyraColors.TextPrimary.copy(alpha = 0.9f))
                    }
                    Box {
                        IconButton(onClick = { showTopMenu = true }) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Menu", tint = VeyraColors.TextPrimary.copy(alpha = 0.9f))
                        }
                        BitStream3DDropdownMenu(expanded = showTopMenu, onDismissRequest = { showTopMenu = false }) {
                            BitStream3DMenuItem("Settings", leadingIcon = Icons.Rounded.Settings, onClick = { showTopMenu = false; onOpenSettings() })
                            BitStream3DMenuDivider()
                            BitStream3DMenuItem("Recycle Bin", leadingIcon = Icons.Rounded.DeleteOutline, onClick = { showTopMenu = false; onOpenRecycleBin() })
                        }
                    }
                }
                }

                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        placeholder = { Text("Search folders, videos, audio, channels, radio…", color = VeyraColors.TextTertiary) },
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
                                    .border(1.dp, if (selected) VeyraColors.Accent else VeyraColors.Hairline, RoundedCornerShape(999.dp))
                                    .clickable { viewModel.selectTab(tab) },
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (inFolderSelectionMode) {
                Box(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    BitStream3DCard(cornerRadius = 22.dp, bevelHeight = 4.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SelectionActionButton(
                                icon = Icons.Rounded.Share,
                                label = "Share",
                                onClick = {
                                    val shareList = selectedFolders.flatMap { f ->
                                        f.videos.map { Triple(it.uri, it.filePath, it.mimeType) } +
                                            f.audios.map { Triple(it.uri, it.filePath, "audio/*") }
                                    }
                                    viewModel.shareMultipleFiles(shareList)
                                    selectedFolderPaths = emptySet()
                                },
                            )
                            if (selectedFolders.size == 1) {
                                SelectionActionButton(
                                    icon = Icons.Rounded.Edit,
                                    label = "Rename",
                                    onClick = {
                                        requireAllFilesAccess {
                                            val f = selectedFolders.first()
                                            renameTarget = RenameTarget.Folder(f.path, f.name)
                                            selectedFolderPaths = emptySet()
                                        }
                                    },
                                )
                            }
                            SelectionActionButton(
                                icon = Icons.Rounded.DeleteOutline,
                                label = "Delete",
                                destructive = true,
                                onClick = { requireAllFilesAccess { showBulkDeleteDialog = true } },
                            )
                        }
                    }
                }
            } else if (inFileSelectionMode) {
                Box(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    BitStream3DCard(cornerRadius = 22.dp, bevelHeight = 4.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SelectionActionButton(
                                icon = Icons.Rounded.Share,
                                label = "Share",
                                onClick = {
                                    val shareList = selectedVideos.map { Triple(it.uri, it.filePath, it.mimeType) } +
                                        selectedAudios.map { Triple(it.uri, it.filePath, "audio/*") }
                                    viewModel.shareMultipleFiles(shareList)
                                    selectedUris = emptySet()
                                },
                            )
                            if (selectedVideos.isNotEmpty()) {
                                val allDone = selectedVideos.all { it.isCompleted }
                                SelectionActionButton(
                                    icon = Icons.Rounded.Visibility,
                                    label = if (allDone) "Unwatch" else "Watched",
                                    onClick = {
                                        viewModel.markMultipleCompleted(selectedVideos, !allDone)
                                        selectedUris = emptySet()
                                    },
                                )
                            }
                            if (selectedUris.size == 1) {
                                SelectionActionButton(
                                    icon = Icons.Rounded.Edit,
                                    label = "Rename",
                                    onClick = {
                                        requireAllFilesAccess {
                                            val v = selectedVideos.firstOrNull()
                                            val a = selectedAudios.firstOrNull()
                                            if (v != null) renameTarget = RenameTarget.MediaFile(v.filePath, v.displayName)
                                            else if (a != null) renameTarget = RenameTarget.MediaFile(a.filePath, a.displayName)
                                            selectedUris = emptySet()
                                        }
                                    },
                                )
                            }
                            SelectionActionButton(
                                icon = Icons.Rounded.DeleteOutline,
                                label = "Delete",
                                destructive = true,
                                onClick = { requireAllFilesAccess { showBulkDeleteDialog = true } },
                            )
                        }
                    }
                }
            } else if (playerState.hasMedia && (playerState.isAudioMode || prefs.backgroundAudioEnabled)) {
                Box(modifier = Modifier.background(Color.Transparent).navigationBarsPadding()) {
                    FloatingMiniPlayerBar(
                        state = playerState,
                        onClick = {
                            onLaunchPlayer(
                                playerState.mediaUri,
                                playerState.mediaTitle,
                                playerState.mediaSubtitle,
                                playerState.artworkUrl,
                                "",
                                playerState.mediaType,
                                playerState.isAudioMode,
                                playerState.isLiveStream,
                                false, "", "", arrayListOf(), arrayListOf(),
                            )
                        },
                        onTogglePlayPause = viewModel::toggleMiniPlayPause,
                        onNext = viewModel::skipMiniNext,
                        onPrevious = viewModel::skipMiniPrevious,
                        onClose = viewModel::closeMiniPlayer,
                    )
                }
            }
        },
    ) { innerPadding ->
        val isRefreshing = when (selectedTab) {
            LibraryTab.SPORTS -> isLoadingSports
            LibraryTab.CHANNELS -> isLoadingChannels
            LibraryTab.RADIO -> isLoadingRadio
            else -> isScanning
        }
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                when (selectedTab) {
                    LibraryTab.SPORTS -> viewModel.refreshSports()
                    LibraryTab.CHANNELS -> viewModel.refreshChannels()
                    LibraryTab.RADIO -> viewModel.refreshRadio()
                    else -> viewModel.refreshLibrary()
                }
            },
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            when {
                !hasStoragePermission && selectedTab in setOf(LibraryTab.FOLDERS, LibraryTab.VIDEOS, LibraryTab.AUDIO) -> {
                    PermissionOnboarding(onGrantClick = onRequestPermission, onOpenFileClick = onOpenFilePicker, onStreamClick = { showAddStreamDialog = true })
                }

                activeFolder != null -> {
                    FolderDetailContent(
                        folder = activeFolder,
                        showAudio = prefs.showAudioTab,
                        gridView = prefs.gridView,
                        sortOrder = prefs.sortOrder,
                        thumbnailLoader = viewModel.thumbnailLoader,
                        playerState = playerState,
                        selectionMode = inSelectionMode,
                        selectedUris = selectedUris,
                        onToggleSelect = ::toggleSelection,
                        onEnterSelectMode = { toggleSelection(it) },
                        onToggleGrid = viewModel::toggleGridView,
                        onSelectSort = viewModel::setSortOrder,
                        onPlayVideo = { video, fromStart ->
                            if (inFileSelectionMode) toggleSelection(video.uri)
                            else {
                                viewModel.markVideoClicked(video)
                                onLaunchPlayer(
                                    video.uri, video.title, video.folderName, null, video.folderPath,
                                    "VIDEO", false, false, fromStart, "", "",
                                    ArrayList(activeFolder.videos.map { it.uri }),
                                    ArrayList(activeFolder.videos.map { it.title }),
                                )
                            }
                        },
                        onPlayAudio = { idx -> launchAudioList(activeFolder.audios, idx, shuffle = false) },
                        onRenameVideo = { v -> requireAllFilesAccess { renameTarget = RenameTarget.MediaFile(v.filePath, v.displayName) } },
                        onShareVideo = { viewModel.shareFile(it.uri, it.filePath, it.mimeType) },
                        onDeleteVideo = { v -> requireAllFilesAccess { viewModel.moveToRecycleBin(v.uri, v.filePath, v.displayName, v.mimeType) } },
                        onRenameAudio = { a -> requireAllFilesAccess { renameTarget = RenameTarget.MediaFile(a.filePath, a.displayName) } },
                        onShareAudio = { viewModel.shareFile(it.uri, it.filePath, "audio/*") },
                        onDeleteAudio = { a -> requireAllFilesAccess { viewModel.moveToRecycleBin(a.uri, a.filePath, a.displayName, "audio/*") } },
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
                        gridView = prefs.folderGridView,
                        sortOrder = prefs.sortOrder,
                        isScanning = isScanning,
                        thumbnailLoader = viewModel.thumbnailLoader,
                        selectionMode = inFolderSelectionMode,
                        selectedFolderPaths = selectedFolderPaths,
                        onToggleSelectFolder = ::toggleFolderSelection,
                        onToggleGrid = viewModel::toggleFolderGridView,
                        onSelectSort = viewModel::setSortOrder,
                        onContinuePlay = { vid ->
                            viewModel.markVideoClicked(vid)
                            onLaunchPlayer(vid.uri, vid.title, vid.folderName, null, vid.folderPath, "VIDEO", false, false, false, "", "", arrayListOf(), arrayListOf())
                        },
                        onOpenFolder = {
                            if (inFolderSelectionMode) toggleFolderSelection(it.path)
                            else viewModel.openFolder(it.path)
                        },
                        onRenameFolder = { f -> requireAllFilesAccess { renameTarget = RenameTarget.Folder(f.path, f.name) } },
                        onDeleteFolder = { f ->
                            requireAllFilesAccess {
                                selectedFolderPaths = setOf(f.path)
                                showBulkDeleteDialog = true
                            }
                        },
                        onShareFolder = { f ->
                            val shareList = f.videos.map { Triple(it.uri, it.filePath, it.mimeType) } +
                                f.audios.map { Triple(it.uri, it.filePath, "audio/*") }
                            viewModel.shareMultipleFiles(shareList)
                        },
                        onOpenFilePicker = onOpenFilePicker,
                        onAddStream = { showAddStreamDialog = true },
                    )
                }

                selectedTab == LibraryTab.VIDEOS -> {
                    if (allVideos.isEmpty()) {
                        EmptyLibraryState(Icons.Rounded.VideoLibrary, if (isScanning) "Indexing videos…" else "No videos found", "MKV, MP4, AVI, FLV, RMVB, WebM, TS, and M2TS supported.", "Open File", onOpenFilePicker, "Rescan", viewModel::refreshLibrary)
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("VIDEOS · ${allVideos.size}", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SortMenuPill(selected = prefs.sortOrder, onSelect = viewModel::setSortOrder)
                                    IconButton(onClick = viewModel::toggleGridView, modifier = Modifier.size(32.dp)) {
                                        Icon(if (prefs.gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView, contentDescription = "Toggle layout", tint = VeyraColors.TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            VideoCollectionContent(
                                videos = allVideos,
                                gridView = prefs.gridView,
                                thumbnailLoader = viewModel.thumbnailLoader,
                                selectionMode = inSelectionMode,
                                selectedUris = selectedUris,
                                onToggleSelect = ::toggleSelection,
                                onEnterSelectMode = { toggleSelection(it) },
                                onPlay = { video, fromStart ->
                                    if (inFileSelectionMode) toggleSelection(video.uri)
                                    else {
                                        viewModel.markVideoClicked(video)
                                        onLaunchPlayer(
                                            video.uri, video.title, video.folderName, null, video.folderPath,
                                            "VIDEO", false, false, fromStart, "", "",
                                            ArrayList(allVideos.map { it.uri }),
                                            ArrayList(allVideos.map { it.title }),
                                        )
                                    }
                                },
                                onRename = { v -> requireAllFilesAccess { renameTarget = RenameTarget.MediaFile(v.filePath, v.displayName) } },
                                onShare = { viewModel.shareFile(it.uri, it.filePath, it.mimeType) },
                                onDelete = { v -> requireAllFilesAccess { viewModel.moveToRecycleBin(v.uri, v.filePath, v.displayName, v.mimeType) } },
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
                        selectionMode = inSelectionMode,
                        selectedUris = selectedUris,
                        onPlayAll = { launchAudioList(allAudios, 0, shuffle = false) },
                        onShuffle = { launchAudioList(allAudios, 0, shuffle = true) },
                        onCycleSort = viewModel::cycleAudioSortOrder,
                        onPlayTrack = { idx -> launchAudioList(allAudios, idx, shuffle = false) },
                        onToggleSelect = { toggleSelection(it.uri) },
                        onEnterSelectMode = { toggleSelection(it.uri) },
                        onRenameAudio = { a -> requireAllFilesAccess { renameTarget = RenameTarget.MediaFile(a.filePath, a.displayName) } },
                        onShareAudio = { viewModel.shareFile(it.uri, it.filePath, "audio/*") },
                        onDeleteAudio = { a -> requireAllFilesAccess { viewModel.moveToRecycleBin(a.uri, a.filePath, a.displayName, "audio/*") } },
                    )
                }

                selectedTab == LibraryTab.STREAMS -> {
                    if (streams.isEmpty()) {
                        EmptyLibraryState(Icons.Rounded.Public, "No streams saved", "Paste YouTube links, HTTP/HTTPS, HLS (.m3u8), DASH (.mpd), RTSP, WebDAV, or SMBv2/v3 URLs.", "Add Stream URL", { showAddStreamDialog = true })
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                            items(streams, key = { it.id }) { stream ->
                                StreamCard(
                                    stream = stream,
                                    onPlay = {
                                        viewModel.touchStream(stream.id)
                                        onLaunchPlayer(stream.url, stream.name, stream.protocol, null, "", "STREAM", false, false, false, stream.username, stream.password, arrayListOf(), arrayListOf())
                                    },
                                    onDelete = { viewModel.deleteStream(stream.id) },
                                )
                            }
                        }
                    }
                }

                selectedTab == LibraryTab.SPORTS -> {
                    SportsTabContent(
                        scores = sportScores,
                        streams = sportStreams,
                        selectedFilter = selectedSportFilter,
                        isLoading = isLoadingSports,
                        errorMessage = sportsError,
                        onSelectFilter = viewModel::selectSportFilter,
                        onRefresh = viewModel::refreshSports,
                        onPlayStream = { s: SportStreamItem ->
                            onLaunchPlayer(s.url, s.name, s.sportTag, s.logoUrl.ifBlank { null }, "", "SPORT", false, true, true, "", "", arrayListOf(), arrayListOf())
                        },
                        onAddCustomStream = viewModel::addCustomSportsStream,
                    )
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
                            onLaunchPlayer(ch.url, ch.name, ch.category, ch.logoUrl.ifBlank { null }, "", "TV", false, true, true, "", "", arrayListOf(), arrayListOf())
                        },
                        onAddPlaylist = viewModel::addCustomPlaylist,
                        onDeletePlaylist = viewModel::deleteCustomPlaylist,
                    )
                }

                selectedTab == LibraryTab.RADIO -> {
                    RadioTabContent(
                        stations = radioStations,
                        selectedFilter = selectedRadioFilter,
                        isLoading = isLoadingRadio,
                        errorMessage = radioError,
                        onSelectFilter = viewModel::selectRadioFilter,
                        onRefresh = viewModel::refreshRadio,
                        onPlayStation = { st: RadioStationEntity ->
                            onLaunchPlayer(st.streamUrl, st.name, st.country.ifBlank { st.filterBucket }, st.favicon.ifBlank { null }, "", "RADIO", true, true, true, "", "", arrayListOf(), arrayListOf())
                        },
                    )
                }

                selectedTab == LibraryTab.RECENT -> {
                    RecentTabContent(
                        records = recentPlayed,
                        onPlay = { rec ->
                            val audioOnly = rec.mediaType == "AUDIO" || rec.mediaType == "RADIO"
                            onLaunchPlayer(rec.uri, rec.title, rec.subtitle, null, rec.folderPath, rec.mediaType, audioOnly, rec.isLive, false, "", "", arrayListOf(), arrayListOf())
                        },
                        onDelete = viewModel::deleteHistoryEntry,
                    )
                }
            }
        }
    }

    if (showAddStreamDialog) {
        AddStreamDialog(
            onDismiss = { showAddStreamDialog = false },
            onAdd = { name, url, user, pass -> viewModel.addStream(name, url, user, pass); showAddStreamDialog = false },
            onPlayNow = { name, url, user, pass ->
                val cleanUrl = url.trim()
                val label = name.trim().ifBlank { if (YouTubeStreamExtractor.isYouTubeUrl(cleanUrl)) "YouTube" else "Stream" }
                viewModel.addStream(label, cleanUrl, user, pass)
                showAddStreamDialog = false
                onLaunchPlayer(cleanUrl, label, "", null, "", "STREAM", false, false, false, user.trim(), pass, arrayListOf(), arrayListOf())
            },
        )
    }

    renameTarget?.let { target ->
        RenameDialog(
            initialName = when (target) {
                is RenameTarget.MediaFile -> target.currentName.substringBeforeLast('.')
                is RenameTarget.Folder -> target.currentName
            },
            title = if (target is RenameTarget.Folder) "Rename Folder" else "Rename File",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                when (target) {
                    is RenameTarget.MediaFile -> viewModel.renameFile(target.path, newName)
                    is RenameTarget.Folder -> viewModel.renameFolder(target.path, newName)
                }
                renameTarget = null
            },
        )
    }

    if (showBulkDeleteDialog) {
        if (inFolderSelectionMode) {
            val fCount = selectedFolders.size
            val totalFiles = selectedFolders.sumOf { it.videoCount + it.audioCount }
            BitStream3DDialog(
                title = "Delete $fCount ${if (fCount == 1) "folder" else "folders"}?",
                onDismissRequest = { showBulkDeleteDialog = false },
                buttons = {
                    BitStream3DPillButton("Cancel", onClick = { showBulkDeleteDialog = false })
                    Spacer(Modifier.width(10.dp))
                    BitStream3DPillButton(
                        label = "Move to Bin",
                        destructive = true,
                        onClick = {
                            viewModel.moveFoldersToRecycleBin(selectedFolders)
                            selectedFolderPaths = emptySet()
                            showBulkDeleteDialog = false
                        },
                    )
                },
            ) {
                Text(
                    "All $totalFiles media ${if (totalFiles == 1) "file" else "files"} inside will move safely to BitStream's Recycle Bin and can be restored anytime. Empty folders will be removed.",
                    color = VeyraColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            val count = selectedVideos.size + selectedAudios.size
            BitStream3DDialog(
                title = "Move $count ${if (count == 1) "item" else "items"} to Recycle Bin?",
                onDismissRequest = { showBulkDeleteDialog = false },
                buttons = {
                    BitStream3DPillButton("Cancel", onClick = { showBulkDeleteDialog = false })
                    Spacer(Modifier.width(10.dp))
                    BitStream3DPillButton(
                        label = "Move to Bin",
                        destructive = true,
                        onClick = {
                            val batch = selectedVideos.map { Triple(it.uri, it.filePath, it.displayName) to it.mimeType } +
                                selectedAudios.map { Triple(it.uri, it.filePath, it.displayName) to "audio/*" }
                            viewModel.moveMultipleToRecycleBin(batch)
                            selectedUris = emptySet()
                            showBulkDeleteDialog = false
                        },
                    )
                },
            ) {
                Text(
                    "Selected files will be moved safely to BitStream's Recycle Bin and can be restored anytime.",
                    color = VeyraColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }

    if (showAllFilesDialog) {
        BitStream3DDialog(
            title = "Allow All Files Access",
            onDismissRequest = { showAllFilesDialog = false },
            buttons = {
                BitStream3DPillButton("Not now", onClick = { showAllFilesDialog = false })
                Spacer(Modifier.width(10.dp))
                BitStream3DPillButton(
                    label = "Grant Access",
                    primary = true,
                    onClick = {
                        showAllFilesDialog = false
                        FileManagerHelper.openAllFilesAccessSettings(context)
                    },
                )
            },
        ) {
            Text(
                "Android 11+ requires All Files Access so BitStream can rename files/folders and move deleted items safely into the Recycle Bin.",
                color = VeyraColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }

    infoVideo?.let { video -> VideoInfoSheet(video = video, onDismiss = { infoVideo = null }) }
}

@Composable
private fun RecentTabContent(
    records: List<PlaybackRecordEntity>,
    onPlay: (PlaybackRecordEntity) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (records.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = VeyraColors.TextTertiary, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(12.dp))
                Text("No recently played items", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Your last 10 played videos, audio tracks, streams, TV channels, and radio stations appear here.", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary)
            }
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text("RECENTLY PLAYED · ${records.size}/10", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary, modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp))
        }
        items(records, key = { it.uri }) { rec ->
            val fraction = if (!rec.isLive && rec.durationMs > 0L) (rec.positionMs.toFloat() / rec.durationMs).coerceIn(0f, 1f) else 0f
            val icon = when (rec.mediaType) {
                "AUDIO" -> Icons.Rounded.MusicNote
                "SPORT" -> Icons.Rounded.SportsCricket
                "TV" -> Icons.Rounded.LiveTv
                "RADIO" -> Icons.Rounded.Radio
                "STREAM" -> Icons.Rounded.Public
                else -> Icons.Rounded.PlayArrow
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(VeyraColors.Surface1)
                    .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(18.dp))
                    .clickable { onPlay(rec) }
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(VeyraColors.Surface2), contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = VeyraColors.TextPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(rec.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(VeyraColors.Surface3).padding(horizontal = 5.dp, vertical = 2.dp)) {
                                Text(rec.mediaType, style = MaterialTheme.typography.labelSmall, color = if (rec.isLive) VeyraColors.LiveRed else VeyraColors.TextSecondary)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        val meta = when {
                            rec.isLive -> "LIVE"
                            rec.isCompleted -> "Completed"
                            rec.durationMs > 0L -> "${formatMs(rec.positionMs)} / ${formatMs(rec.durationMs)}"
                            else -> rec.subtitle.ifBlank { "Stream" }
                        }
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
                    }
                    IconButton(onClick = { onDelete(rec.uri) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = VeyraColors.TextTertiary, modifier = Modifier.size(18.dp))
                    }
                }
                if (fraction > 0.01f) {
                    val palette = LocalBitStreamPalette.current
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)).background(palette.progressTrack)) {
                        Box(modifier = Modifier.fillMaxWidth(fraction).height(4.dp).clip(RoundedCornerShape(999.dp)).background(if (rec.isCompleted) palette.emerald else palette.progressOrange))
                    }
                }
            }
        }
    }
}

@Composable
private fun FoldersTabContent(
    folders: List<MediaFolder>,
    continueWatching: VideoItem?,
    showAudioBadges: Boolean,
    gridView: Boolean,
    sortOrder: SortOrder,
    isScanning: Boolean,
    thumbnailLoader: ThumbnailLoader,
    selectionMode: Boolean,
    selectedFolderPaths: Set<String>,
    onToggleSelectFolder: (String) -> Unit,
    onToggleGrid: () -> Unit,
    onSelectSort: (SortOrder) -> Unit,
    onContinuePlay: (VideoItem) -> Unit,
    onOpenFolder: (MediaFolder) -> Unit,
    onRenameFolder: (MediaFolder) -> Unit,
    onDeleteFolder: (MediaFolder) -> Unit,
    onShareFolder: (MediaFolder) -> Unit,
    onOpenFilePicker: () -> Unit,
    onAddStream: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = (maxWidth / 168.dp).toInt().coerceIn(2, 5)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            continueWatching?.let { vid ->
                item(key = "continue_watching") {
                    ContinueWatchingCard(video = vid, thumbnailLoader = thumbnailLoader, onClick = { onContinuePlay(vid) })
                    Spacer(Modifier.height(6.dp))
                }
            }

            item(key = "folders_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("FOLDERS · ${folders.size}", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        SortMenuPill(selected = sortOrder, onSelect = onSelectSort)
                        IconButton(onClick = onToggleGrid, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = if (gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = "Toggle folder layout",
                                tint = VeyraColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (folders.isEmpty()) {
                item(key = "empty") {
                    EmptyLibraryState(Icons.Rounded.Folder, if (isScanning) "Scanning device media…" else "No media folders found", "Pull down to rescan, open a file directly, or paste a YouTube/stream URL.", "Open File", onOpenFilePicker, "Add Stream", onAddStream)
                }
            } else if (gridView) {
                val rows = folders.chunked(columns)
                itemsIndexed(rows, key = { idx, row -> "fgrid_${idx}_${row.first().path}" }) { _, rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowItems.forEach { folder ->
                            Box(modifier = Modifier.weight(1f)) {
                                FolderGridCard(
                                    folder = folder,
                                    showAudio = showAudioBadges,
                                    selectionMode = selectionMode,
                                    isSelected = folder.path in selectedFolderPaths,
                                    onClick = { onOpenFolder(folder) },
                                    onLongClick = { onToggleSelectFolder(folder.path) },
                                    onSelect = { onToggleSelectFolder(folder.path) },
                                    onRename = { onRenameFolder(folder) },
                                    onShare = { onShareFolder(folder) },
                                    onDelete = { onDeleteFolder(folder) },
                                )
                            }
                        }
                        repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                items(folders, key = { it.path }) { folder ->
                    FolderCard(
                        folder = folder,
                        showAudio = showAudioBadges,
                        selectionMode = selectionMode,
                        isSelected = folder.path in selectedFolderPaths,
                        onClick = { onOpenFolder(folder) },
                        onLongClick = { onToggleSelectFolder(folder.path) },
                        onSelect = { onToggleSelectFolder(folder.path) },
                        onRename = { onRenameFolder(folder) },
                        onShare = { onShareFolder(folder) },
                        onDelete = { onDeleteFolder(folder) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    val tint = if (destructive) palette.danger else palette.textPrimary
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SortMenuPill(selected: SortOrder, onSelect: (SortOrder) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Text(
            text = "Sort: ${selected.label}",
            style = MaterialTheme.typography.labelMedium,
            color = VeyraColors.TextPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        BitStream3DDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, minWidth = 158.dp) {
            SortOrder.entries.forEach { order ->
                BitStream3DMenuItem(
                    text = order.label,
                    selected = order == selected,
                    leadingIcon = if (order == selected) Icons.Rounded.Check else null,
                    onClick = {
                        expanded = false
                        onSelect(order)
                    },
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(video: VideoItem, thumbnailLoader: ThumbnailLoader, onClick: () -> Unit) {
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
        Box(modifier = Modifier.width(106.dp).height(64.dp).clip(RoundedCornerShape(12.dp)).background(Brush.radialGradient(listOf(Color(0xFF394656), Color(0xFF161B23))))) {
            bitmap?.let { Image(bitmap = it.asImageBitmap(), contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Box(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x66000000))) {
                Box(modifier = Modifier.fillMaxWidth(video.progressFraction.coerceIn(0.03f, 1f)).height(4.dp).background(VeyraColors.ProgressOrange))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("CONTINUE WATCHING", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp), color = VeyraColors.TextSecondary)
            Spacer(Modifier.height(3.dp))
            Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("${formatMs(video.resumePositionMs)} of ${formatMs(video.durationMs)}", style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextSecondary)
        }
        Spacer(Modifier.width(10.dp))
        Surface(shape = CircleShape, color = VeyraColors.Accent, modifier = Modifier.size(46.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = VeyraColors.OnAccent, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun NewBadgePill(label: String = "NEW") {
    val palette = LocalBitStreamPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.newBadgeBg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp),
            color = palette.newBadgeText,
        )
    }
}

@Composable
private fun FolderCard(
    folder: MediaFolder,
    showAudio: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    val hasNew = folder.newVideoCount > 0
    var menuOpen by remember { mutableStateOf(false) }

    val cardBg = when {
        isSelected -> palette.progressOrange.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
        hasNew -> palette.newCardBg
        else -> palette.surface1
    }
    val cardBorder = when {
        isSelected -> palette.progressOrange
        hasNew -> palette.newCardBorder
        else -> palette.hairline
    }
    val titleColor = if (hasNew && !palette.isDark && !isSelected) Color(0xFF1A0E0A) else palette.textPrimary
    val subColor = if (hasNew && !isSelected) palette.newCardTextSecondary else palette.textSecondary
    val iconTileBg = when {
        hasNew && !palette.isDark -> Color(0x70FFFFFF)
        hasNew -> Color(0xFF343D4F)
        else -> palette.surface2
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(if (isSelected) 1.5.dp else 1.dp, cardBorder, RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(iconTileBg), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Folder, contentDescription = null, tint = titleColor.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(folder.name, style = MaterialTheme.typography.titleMedium, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (hasNew) {
                    NewBadgePill(if (folder.newVideoCount > 1) "NEW · ${folder.newVideoCount}" else "NEW")
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(buildFolderSubtitle(folder, showAudio), style = MaterialTheme.typography.bodySmall, color = subColor)
        }
        if (selectionMode) {
            SelectionCheckCircle(isSelected = isSelected, modifier = Modifier.padding(start = 8.dp))
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (folder.hasVideos) {
                    Box(modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(iconTileBg).border(0.75.dp, cardBorder, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = subColor, modifier = Modifier.size(16.dp))
                    }
                }
                if (showAudio && folder.hasAudios) {
                    Box(modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(iconTileBg).border(0.75.dp, cardBorder, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = subColor, modifier = Modifier.size(16.dp))
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Folder actions", tint = subColor, modifier = Modifier.size(18.dp))
                    }
                    BitStream3DDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, minWidth = 188.dp) {
                        BitStream3DMenuItem("Open", leadingIcon = Icons.Rounded.FolderOpen, onClick = { menuOpen = false; onClick() })
                        BitStream3DMenuItem("Select", leadingIcon = Icons.Rounded.CheckBox, onClick = { menuOpen = false; onSelect() })
                        BitStream3DMenuDivider()
                        BitStream3DMenuItem("Rename folder", leadingIcon = Icons.Rounded.Edit, onClick = { menuOpen = false; onRename() })
                        BitStream3DMenuItem("Share files", leadingIcon = Icons.Rounded.Share, onClick = { menuOpen = false; onShare() })
                        BitStream3DMenuDivider()
                        BitStream3DMenuItem("Move to Recycle Bin", leadingIcon = Icons.Rounded.DeleteOutline, destructive = true, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderGridCard(
    folder: MediaFolder,
    showAudio: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    val hasNew = folder.newVideoCount > 0
    var menuOpen by remember { mutableStateOf(false) }

    val cardBg = when {
        isSelected -> palette.progressOrange.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
        hasNew -> palette.newCardBg
        else -> palette.surface1
    }
    val cardBorder = when {
        isSelected -> palette.progressOrange
        hasNew -> palette.newCardBorder
        else -> palette.hairline
    }
    val titleColor = if (hasNew && !palette.isDark && !isSelected) Color(0xFF1A0E0A) else palette.textPrimary
    val subColor = if (hasNew && !isSelected) palette.newCardTextSecondary else palette.textSecondary
    val iconTileBg = when {
        hasNew && !palette.isDark -> Color(0x70FFFFFF)
        hasNew -> Color(0xFF343D4F)
        else -> palette.surface2
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(if (isSelected) 1.5.dp else 1.dp, cardBorder, RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(iconTileBg), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = titleColor.copy(alpha = 0.85f), modifier = Modifier.size(24.dp))
            }
            if (selectionMode) {
                SelectionCheckCircle(isSelected = isSelected)
            } else {
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Folder actions", tint = subColor, modifier = Modifier.size(18.dp))
                    }
                    BitStream3DDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, minWidth = 188.dp) {
                        BitStream3DMenuItem("Open", leadingIcon = Icons.Rounded.FolderOpen, onClick = { menuOpen = false; onClick() })
                        BitStream3DMenuItem("Select", leadingIcon = Icons.Rounded.CheckBox, onClick = { menuOpen = false; onSelect() })
                        BitStream3DMenuDivider()
                        BitStream3DMenuItem("Rename folder", leadingIcon = Icons.Rounded.Edit, onClick = { menuOpen = false; onRename() })
                        BitStream3DMenuItem("Share files", leadingIcon = Icons.Rounded.Share, onClick = { menuOpen = false; onShare() })
                        BitStream3DMenuDivider()
                        BitStream3DMenuItem("Move to Recycle Bin", leadingIcon = Icons.Rounded.DeleteOutline, destructive = true, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(folder.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (hasNew) NewBadgePill("NEW")
            }
            Text(buildFolderSubtitle(folder, showAudio), style = MaterialTheme.typography.labelSmall, color = subColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (folder.hasVideos) {
                Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(iconTileBg).border(0.75.dp, cardBorder, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = subColor, modifier = Modifier.size(14.dp))
                }
            }
            if (showAudio && folder.hasAudios) {
                Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(iconTileBg).border(0.75.dp, cardBorder, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = subColor, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun FolderDetailContent(
    folder: MediaFolder,
    showAudio: Boolean,
    gridView: Boolean,
    sortOrder: SortOrder,
    thumbnailLoader: ThumbnailLoader,
    playerState: app.veyra.player.engine.PlayerState,
    selectionMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    onEnterSelectMode: (String) -> Unit,
    onToggleGrid: () -> Unit,
    onSelectSort: (SortOrder) -> Unit,
    onPlayVideo: (VideoItem, Boolean) -> Unit,
    onPlayAudio: (Int) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onShareVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onRenameAudio: (AudioItem) -> Unit,
    onShareAudio: (AudioItem) -> Unit,
    onDeleteAudio: (AudioItem) -> Unit,
    onMarkCompleted: (String, Boolean) -> Unit,
    onResetProgress: (String) -> Unit,
    onShowInfo: (VideoItem) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = (maxWidth / 172.dp).toInt().coerceIn(2, 5)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            item(key = "folder_controls") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (folder.videos.isNotEmpty()) "VIDEOS · ${folder.videoCount}" else "AUDIO · ${folder.audioCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = VeyraColors.TextSecondary,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        SortMenuPill(selected = sortOrder, onSelect = onSelectSort)
                        IconButton(onClick = onToggleGrid, modifier = Modifier.size(32.dp)) {
                            Icon(if (gridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView, contentDescription = "Toggle layout", tint = VeyraColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (folder.videos.isNotEmpty()) {
                if (gridView) {
                    val rows = folder.videos.chunked(columns)
                    itemsIndexed(rows, key = { idx, row -> "vgrid_${idx}_${row.first().uri}" }) { _, rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowItems.forEach { video ->
                                Box(modifier = Modifier.weight(1f)) {
                                    VideoGridCard(
                                        video, thumbnailLoader,
                                        selectionMode, video.uri in selectedUris,
                                        { onEnterSelectMode(video.uri) },
                                        { if (selectionMode) onToggleSelect(video.uri) else onPlayVideo(video, false) },
                                        { onPlayVideo(video, true) },
                                        { onRenameVideo(video) }, { onShareVideo(video) }, { onDeleteVideo(video) },
                                        { onMarkCompleted(video.uri, !video.isCompleted) }, { onResetProgress(video.uri) }, { onShowInfo(video) },
                                    )
                                }
                            }
                            repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                } else {
                    items(folder.videos, key = { it.uri }) { video ->
                        VideoListRow(
                            video, thumbnailLoader,
                            selectionMode, video.uri in selectedUris,
                            { onEnterSelectMode(video.uri) },
                            { if (selectionMode) onToggleSelect(video.uri) else onPlayVideo(video, false) },
                            { onPlayVideo(video, true) },
                            { onRenameVideo(video) }, { onShareVideo(video) }, { onDeleteVideo(video) },
                            { onMarkCompleted(video.uri, !video.isCompleted) }, { onResetProgress(video.uri) }, { onShowInfo(video) },
                        )
                    }
                }
            }
            if (showAudio && folder.audios.isNotEmpty()) {
                if (folder.videos.isNotEmpty()) {
                    item(key = "audio_header") {
                        Spacer(Modifier.height(6.dp))
                        Text("AUDIO · ${folder.audioCount}", style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextSecondary)
                    }
                }
                itemsIndexed(folder.audios, key = { _, a -> a.uri }) { idx, audio ->
                    AudioTrackRow(
                        audio,
                        listOf(VeyraColors.AudioBlue, VeyraColors.AudioPlum, VeyraColors.AudioSage)[idx % 3],
                        playerState.isAudioMode && playerState.mediaUri == audio.uri,
                        selectionMode = selectionMode,
                        isSelected = audio.uri in selectedUris,
                        onClick = { if (selectionMode) onToggleSelect(audio.uri) else onPlayAudio(idx) },
                        onLongClick = { onEnterSelectMode(audio.uri) },
                        onSelect = { onEnterSelectMode(audio.uri) },
                        onRename = { onRenameAudio(audio) },
                        onShare = { onShareAudio(audio) },
                        onDelete = { onDeleteAudio(audio) },
                    )
                }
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
    selectionMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    onEnterSelectMode: (String) -> Unit,
    onPlay: (VideoItem, Boolean) -> Unit,
    onRename: (VideoItem) -> Unit,
    onShare: (VideoItem) -> Unit,
    onDelete: (VideoItem) -> Unit,
    onMarkCompleted: (String, Boolean) -> Unit,
    onResetProgress: (String) -> Unit,
    onShowInfo: (VideoItem) -> Unit,
) {
    if (gridView) {
        LazyVerticalGrid(columns = GridCells.Adaptive(164.dp), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
            items(videos, key = { it.uri }) { video ->
                VideoGridCard(
                    video, thumbnailLoader,
                    selectionMode, video.uri in selectedUris,
                    { onEnterSelectMode(video.uri) },
                    { if (selectionMode) onToggleSelect(video.uri) else onPlay(video, false) },
                    { onPlay(video, true) },
                    { onRename(video) }, { onShare(video) }, { onDelete(video) },
                    { onMarkCompleted(video.uri, !video.isCompleted) }, { onResetProgress(video.uri) }, { onShowInfo(video) },
                )
            }
        }
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            items(videos, key = { it.uri }) { video ->
                VideoListRow(
                    video, thumbnailLoader,
                    selectionMode, video.uri in selectedUris,
                    { onEnterSelectMode(video.uri) },
                    { if (selectionMode) onToggleSelect(video.uri) else onPlay(video, false) },
                    { onPlay(video, true) },
                    { onRename(video) }, { onShare(video) }, { onDelete(video) },
                    { onMarkCompleted(video.uri, !video.isCompleted) }, { onResetProgress(video.uri) }, { onShowInfo(video) },
                )
            }
        }
    }
}

@Composable
private fun VideoThumbnail(video: VideoItem, thumbnailLoader: ThumbnailLoader, modifier: Modifier = Modifier) {
    var bitmap by remember(video.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(video.uri) { bitmap = thumbnailLoader.load(video.uri) }

    Box(modifier = modifier.clip(RoundedCornerShape(12.dp)).background(VeyraColors.Surface2)) {
        val loaded = bitmap
        if (loaded != null) Image(bitmap = loaded.asImageBitmap(), contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF1A2029), Color(0xFF101318)))), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(26.dp))
        }
        if (video.isNew) {
            Box(modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xF0FFFFFF)).padding(horizontal = 5.dp, vertical = 2.dp)) {
                Text("NEW", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0C0E12))
            }
        }
        val isUhd = video.resolutionTag == "4K" || video.resolutionTag == "8K"
        Box(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(5.dp)).background(if (isUhd) Color(0xCC241C08) else Color(0xBF000000)).border(0.5.dp, if (isUhd) VeyraColors.Amber.copy(alpha = 0.7f) else Color(0x33FFFFFF), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 2.dp)) {
            Text(video.resolutionTag, style = MaterialTheme.typography.labelSmall, color = if (isUhd) Color(0xFFFFC14D) else Color.White)
        }
        if (video.durationMs > 0L) {
            Box(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xD6000000)).padding(horizontal = 5.dp, vertical = 2.dp)) {
                Text(formatMs(video.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
        }
        if (video.progressFraction > 0.01f) {
            Box(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x66000000))) {
                Box(modifier = Modifier.fillMaxWidth(video.progressFraction).height(4.dp).background(if (video.isCompleted) VeyraColors.Emerald else VeyraColors.ProgressOrange))
            }
        }
    }
}

@Composable
private fun VideoListRow(
    video: VideoItem, thumbnailLoader: ThumbnailLoader,
    selectionMode: Boolean, isSelected: Boolean, onEnterSelect: () -> Unit,
    onPlay: () -> Unit, onPlayFromStart: () -> Unit, onRename: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit,
    onMarkCompleted: () -> Unit, onResetProgress: () -> Unit, onShowInfo: () -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    val cardBg = when {
        isSelected -> palette.progressOrange.copy(alpha = if (palette.isDark) 0.14f else 0.10f)
        video.isNew -> palette.newCardBg
        else -> palette.surface1
    }
    val cardBorder = when {
        isSelected -> palette.progressOrange
        video.isNew -> palette.newCardBorder
        else -> palette.hairline
    }
    val titleColor = if (video.isNew && !palette.isDark && !isSelected) Color(0xFF1A0E0A) else palette.textPrimary
    val metaColor = if (video.isNew && !isSelected) palette.newCardTextSecondary else palette.textTertiary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(if (isSelected) 1.5.dp else 1.dp, cardBorder, RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onPlay, onLongClick = onEnterSelect)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumbnail(video = video, thumbnailLoader = thumbnailLoader, modifier = Modifier.width(132.dp).aspectRatio(16f / 9f))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(video.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            val ext = video.displayName.substringAfterLast('.', "").uppercase()
            Text(listOfNotNull(ext.takeIf { it.isNotBlank() && it.length <= 5 }, formatFileSize(video.sizeBytes), if (video.isHidden) "Hidden" else null).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = metaColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (video.resumePositionMs > 3_000L && !video.isCompleted) {
                Spacer(Modifier.height(3.dp)); Text("Resume at ${formatMs(video.resumePositionMs)}", style = MaterialTheme.typography.labelSmall, color = VeyraColors.ProgressOrange)
            }
        }
        if (selectionMode) {
            SelectionCheckCircle(isSelected = isSelected, modifier = Modifier.padding(end = 6.dp))
        } else {
            Box {
                IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = metaColor) }
                VideoContextMenu(menuExpanded, video.isCompleted, video.resumePositionMs > 0L, { menuExpanded = false }, { menuExpanded = false; onEnterSelect() }, { menuExpanded = false; onPlayFromStart() }, { menuExpanded = false; onRename() }, { menuExpanded = false; onShare() }, { menuExpanded = false; onDelete() }, { menuExpanded = false; onMarkCompleted() }, { menuExpanded = false; onResetProgress() }, { menuExpanded = false; onShowInfo() })
            }
        }
    }
}

@Composable
private fun VideoGridCard(
    video: VideoItem, thumbnailLoader: ThumbnailLoader,
    selectionMode: Boolean, isSelected: Boolean, onEnterSelect: () -> Unit,
    onPlay: () -> Unit, onPlayFromStart: () -> Unit, onRename: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit,
    onMarkCompleted: () -> Unit, onResetProgress: () -> Unit, onShowInfo: () -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    val cardBg = when {
        isSelected -> palette.progressOrange.copy(alpha = if (palette.isDark) 0.14f else 0.10f)
        video.isNew -> palette.newCardBg
        else -> palette.surface1
    }
    val cardBorder = when {
        isSelected -> palette.progressOrange
        video.isNew -> palette.newCardBorder
        else -> palette.hairline
    }
    val titleColor = if (video.isNew && !palette.isDark && !isSelected) Color(0xFF1A0E0A) else palette.textPrimary
    val metaColor = if (video.isNew && !isSelected) palette.newCardTextSecondary else palette.textTertiary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(if (isSelected) 1.5.dp else 1.dp, cardBorder, RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onPlay, onLongClick = onEnterSelect),
    ) {
        Box {
            VideoThumbnail(video = video, thumbnailLoader = thumbnailLoader, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f))
            if (selectionMode) {
                SelectionCheckCircle(isSelected = isSelected, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(video.title, style = MaterialTheme.typography.titleSmall, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatFileSize(video.sizeBytes), style = MaterialTheme.typography.bodySmall, color = metaColor)
            }
            if (!selectionMode) {
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = metaColor, modifier = Modifier.size(18.dp)) }
                    VideoContextMenu(menuExpanded, video.isCompleted, video.resumePositionMs > 0L, { menuExpanded = false }, { menuExpanded = false; onEnterSelect() }, { menuExpanded = false; onPlayFromStart() }, { menuExpanded = false; onRename() }, { menuExpanded = false; onShare() }, { menuExpanded = false; onDelete() }, { menuExpanded = false; onMarkCompleted() }, { menuExpanded = false; onResetProgress() }, { menuExpanded = false; onShowInfo() })
                }
            }
        }
    }
}

@Composable
private fun SelectionCheckCircle(isSelected: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalBitStreamPalette.current
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (isSelected) palette.progressOrange else Color(0x66000000))
            .border(2.dp, if (isSelected) palette.progressOrange else Color.White.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun VideoContextMenu(
    expanded: Boolean, isCompleted: Boolean, hasProgress: Boolean, onDismiss: () -> Unit,
    onSelect: () -> Unit, onPlayFromStart: () -> Unit, onRename: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit,
    onMarkCompleted: () -> Unit, onResetProgress: () -> Unit, onShowInfo: () -> Unit,
) {
    BitStream3DDropdownMenu(expanded = expanded, onDismissRequest = onDismiss, minWidth = 200.dp) {
        BitStream3DMenuItem("Play from start", leadingIcon = Icons.Rounded.PlayArrow, onClick = onPlayFromStart)
        BitStream3DMenuItem("Select", leadingIcon = Icons.Rounded.CheckBox, onClick = onSelect)
        BitStream3DMenuDivider()
        BitStream3DMenuItem("Rename", leadingIcon = Icons.Rounded.Edit, onClick = onRename)
        BitStream3DMenuItem("Share", leadingIcon = Icons.Rounded.Share, onClick = onShare)
        BitStream3DMenuItem(if (isCompleted) "Mark unwatched" else "Mark watched", leadingIcon = Icons.Rounded.Visibility, onClick = onMarkCompleted)
        if (hasProgress) BitStream3DMenuItem("Clear resume point", leadingIcon = Icons.Rounded.History, onClick = onResetProgress)
        BitStream3DMenuItem("Media details", leadingIcon = Icons.Rounded.Info, onClick = onShowInfo)
        BitStream3DMenuDivider()
        BitStream3DMenuItem("Move to Recycle Bin", leadingIcon = Icons.Rounded.DeleteOutline, destructive = true, onClick = onDelete)
    }
}

@Composable
private fun StreamCard(stream: NetworkStreamEntity, onPlay: () -> Unit, onDelete: () -> Unit) {
    val isYouTube = stream.protocol.equals("YouTube", true)
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(VeyraColors.Surface1).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(18.dp)).clickable(onClick = onPlay).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(if (isYouTube) Color(0x28FF4A4A) else VeyraColors.Surface2), contentAlignment = Alignment.Center) {
            Icon(if (isYouTube) Icons.Rounded.PlayArrow else Icons.Rounded.Link, contentDescription = null, tint = if (isYouTube) Color(0xFFFF5A5F) else VeyraColors.TextPrimary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stream.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(VeyraColors.Surface3).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text(stream.protocol, style = MaterialTheme.typography.labelSmall, color = VeyraColors.TextSecondary)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(stream.url, style = MaterialTheme.typography.bodySmall, color = VeyraColors.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = VeyraColors.TextTertiary) }
    }
}

@Composable
private fun PermissionOnboarding(onGrantClick: () -> Unit, onOpenFileClick: () -> Unit, onStreamClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        BitStreamLogoMark(modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(22.dp))
        Text("Index Your Local Media", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("Grant video & audio access to browse folders with resume bars, audio queues, and instant playback.", style = MaterialTheme.typography.bodyMedium, color = VeyraColors.TextSecondary)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrantClick, colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent), shape = RoundedCornerShape(999.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("Grant Media Access", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenFileClick, shape = RoundedCornerShape(999.dp), modifier = Modifier.weight(1f).height(46.dp)) { Text("Open File", color = VeyraColors.TextPrimary) }
            OutlinedButton(onClick = onStreamClick, shape = RoundedCornerShape(999.dp), modifier = Modifier.weight(1f).height(46.dp)) { Text("Stream URL", color = VeyraColors.TextPrimary) }
        }
    }
}

@Composable
private fun EmptyLibraryState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, primaryLabel: String? = null, onPrimary: (() -> Unit)? = null, secondaryLabel: String? = null, onSecondary: (() -> Unit)? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(VeyraColors.Surface1).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = VeyraColors.TextPrimary, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(18.dp)); Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp)); Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = VeyraColors.TextTertiary)
        if (primaryLabel != null && onPrimary != null) {
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onPrimary, colors = ButtonDefaults.buttonColors(containerColor = VeyraColors.Accent, contentColor = VeyraColors.OnAccent), shape = RoundedCornerShape(999.dp)) { Text(primaryLabel, fontWeight = FontWeight.SemiBold) }
                if (secondaryLabel != null && onSecondary != null) OutlinedButton(onClick = onSecondary, shape = RoundedCornerShape(999.dp)) { Text(secondaryLabel, color = VeyraColors.TextPrimary) }
            }
        }
    }
}

@Composable
private fun AddStreamDialog(onDismiss: () -> Unit, onAdd: (String, String, String, String) -> Unit, onPlayNow: (String, String, String, String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val showAuth = url.trim().lowercase().let { it.startsWith("smb://") || it.startsWith("dav://") || it.startsWith("davs://") }

    BitStream3DDialog(
        title = "Add Stream or YouTube URL",
        onDismissRequest = onDismiss,
        buttons = {
            BitStream3DPillButton("Cancel", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            BitStream3DPillButton("Save", enabled = url.isNotBlank(), onClick = { onAdd(name, url, username, password) })
            Spacer(Modifier.width(8.dp))
            BitStream3DPillButton("Play", primary = true, enabled = url.isNotBlank(), onClick = { onPlayNow(name, url, username, password) })
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = url, onValueChange = { url = it }, label = { Text("Stream / YouTube URL") },
                placeholder = { Text("youtube.com · .m3u8 · rtsp:// · smb://", color = VeyraColors.TextTertiary) },
                singleLine = true,
                trailingIcon = { TextButton(onClick = { clipboard.getText()?.text?.trim()?.takeIf { it.isNotBlank() }?.let { url = it } }) { Text("Paste", color = VeyraColors.ProgressOrange, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) } },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Label (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            AnimatedVisibility(visible = showAuth) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password (optional)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun RenameDialog(initialName: String, title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    BitStream3DDialog(
        title = title,
        onDismissRequest = onDismiss,
        buttons = {
            BitStream3DPillButton("Cancel", onClick = onDismiss)
            Spacer(Modifier.width(10.dp))
            BitStream3DPillButton("Rename", primary = true, enabled = text.isNotBlank(), onClick = { onConfirm(text) })
        },
    ) {
        OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun VideoInfoSheet(video: VideoItem, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(), containerColor = VeyraColors.Surface1) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
