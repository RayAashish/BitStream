package app.veyra.player.ui.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.veyra.player.data.db.ChannelEntity
import app.veyra.player.data.db.CustomPlaylistEntity
import app.veyra.player.data.db.NetworkStreamDao
import app.veyra.player.data.db.NetworkStreamEntity
import app.veyra.player.data.db.PlaybackDao
import app.veyra.player.data.db.PlaybackRecordEntity
import app.veyra.player.data.iptv.ChannelsRepository
import app.veyra.player.data.media.LibraryScanWorker
import app.veyra.player.data.media.MediaLibraryRepository
import app.veyra.player.data.media.ThumbnailLoader
import app.veyra.player.data.model.AudioItem
import app.veyra.player.data.model.AudioSortOrder
import app.veyra.player.data.model.ChannelCategory
import app.veyra.player.data.model.MediaFolder
import app.veyra.player.data.model.SortOrder
import app.veyra.player.data.model.StreamProtocol
import app.veyra.player.data.model.VideoItem
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.engine.PlayerState
import app.veyra.player.engine.QueueEntry
import app.veyra.player.engine.VeyraPlayerEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryTab(val label: String) {
    FOLDERS("Folders"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    STREAMS("Streams"),
    CHANNELS("Channels"),
}

class LibraryViewModel(
    private val context: Context,
    private val libraryRepo: MediaLibraryRepository,
    private val playbackDao: PlaybackDao,
    private val streamDao: NetworkStreamDao,
    private val channelsRepo: ChannelsRepository,
    private val playerEngine: VeyraPlayerEngine,
    val prefsRepo: UserPreferencesRepository,
    val thumbnailLoader: ThumbnailLoader,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(LibraryTab.FOLDERS)
    val selectedTab: StateFlow<LibraryTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _openedFolderPath = MutableStateFlow<String?>(null)
    val openedFolderPath: StateFlow<String?> = _openedFolderPath.asStateFlow()

    private val _selectedChannelCategory = MutableStateFlow(ChannelCategory.ALL)
    val selectedChannelCategory: StateFlow<ChannelCategory> = _selectedChannelCategory.asStateFlow()

    val isScanning: StateFlow<Boolean> = libraryRepo.isScanning
    val isLoadingChannels: StateFlow<Boolean> = channelsRepo.isLoading
    val channelsError: StateFlow<String?> = channelsRepo.errorMessage
    val playerState: StateFlow<PlayerState> = playerEngine.state

    val prefs: StateFlow<UserPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val visibleTabs: StateFlow<List<LibraryTab>> = combine(prefs) { (p) ->
        buildList {
            add(LibraryTab.FOLDERS)
            add(LibraryTab.VIDEOS)
            if (p.showAudioTab) add(LibraryTab.AUDIO)
            add(LibraryTab.STREAMS)
            if (p.showChannelsTab) add(LibraryTab.CHANNELS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryTab.entries)

    val allVideos: StateFlow<List<VideoItem>> = combine(
        libraryRepo.videos,
        prefs,
        _searchQuery,
    ) { items, p, q ->
        val filtered = if (q.isBlank()) items else items.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.folderName.contains(q, ignoreCase = true) ||
                it.displayName.contains(q, ignoreCase = true)
        }
        libraryRepo.sortVideos(filtered, p.sortOrder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allAudios: StateFlow<List<AudioItem>> = combine(
        libraryRepo.audios,
        prefs,
        _searchQuery,
    ) { items, p, q ->
        if (!p.showAudioTab) return@combine emptyList()
        val filtered = if (q.isBlank()) items else items.filter {
            it.displayName.contains(q, ignoreCase = true) ||
                it.title.contains(q, ignoreCase = true) ||
                it.folderName.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true)
        }
        libraryRepo.sortAudios(filtered, p.audioSortOrder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<MediaFolder>> = combine(
        allVideos,
        allAudios,
        prefs,
    ) { videos, audios, p ->
        val videoGroups = videos.groupBy { it.folderPath }
        val audioGroups = if (p.showAudioTab) audios.groupBy { it.folderPath } else emptyMap()
        val allPaths = (videoGroups.keys + audioGroups.keys).distinct()
        val mapped = allPaths.map { path ->
            val vList = videoGroups[path].orEmpty()
            val aList = audioGroups[path].orEmpty()
            val name = vList.firstOrNull()?.folderName
                ?: aList.firstOrNull()?.folderName
                ?: path.substringAfterLast('/').ifBlank { "Storage" }
            MediaFolder(
                path = path,
                name = name,
                videos = libraryRepo.sortVideos(vList, p.sortOrder),
                audios = libraryRepo.sortAudios(aList, p.audioSortOrder),
            )
        }
        when (p.sortOrder) {
            SortOrder.NAME_ASC -> mapped.sortedBy { it.name.lowercase() }
            SortOrder.SIZE_DESC -> mapped.sortedByDescending { it.totalSizeBytes }
            SortOrder.DURATION_DESC -> mapped.sortedByDescending { it.videos.sumOf { v -> v.durationMs } + it.audios.sumOf { a -> a.durationMs } }
            SortOrder.DATE_DESC -> mapped.sortedByDescending { it.latestModifiedSec }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val continueWatchingVideo: StateFlow<VideoItem?> = combine(
        libraryRepo.videos,
        playbackDao.observeRecent(),
    ) { videos, recents ->
        val recentUnfinished = recents.firstOrNull { !it.isCompleted && it.positionMs > 3_000L && it.durationMs > 0L }
            ?: return@combine videos.firstOrNull { !it.isCompleted && it.resumePositionMs > 3_000L }
        videos.firstOrNull { it.uri == recentUnfinished.uri } ?: VideoItem(
            id = -999L,
            uri = recentUnfinished.uri,
            filePath = "",
            title = recentUnfinished.title,
            displayName = recentUnfinished.title,
            folderPath = recentUnfinished.folderPath,
            folderName = "",
            durationMs = recentUnfinished.durationMs,
            sizeBytes = 0L,
            width = 0,
            height = 0,
            mimeType = "video/*",
            dateAddedSec = 0L,
            dateModifiedSec = 0L,
            resumePositionMs = recentUnfinished.positionMs,
            isCompleted = recentUnfinished.isCompleted,
            playCount = recentUnfinished.playCount,
            lastPlayedAt = recentUnfinished.lastPlayedAt,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val streams: StateFlow<List<NetworkStreamEntity>> = combine(
        streamDao.observeAll(),
        _searchQuery,
    ) { list, q ->
        if (q.isBlank()) list else list.filter {
            it.name.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customPlaylists: StateFlow<List<CustomPlaylistEntity>> = channelsRepo.customPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val channels: StateFlow<List<ChannelEntity>> = combine(
        channelsRepo.channels,
        _selectedChannelCategory,
        _searchQuery,
    ) { all, cat, q ->
        all.filter { ch ->
            val matchesCat = when (cat) {
                ChannelCategory.ALL, ChannelCategory.LIVE -> true
                ChannelCategory.CUSTOM -> ch.sourceId.startsWith("custom_")
                else -> ch.category.equals(cat.label, ignoreCase = true)
            }
            val matchesQuery = q.isBlank() ||
                ch.name.contains(q, ignoreCase = true) ||
                ch.groupTitle.contains(q, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            prefs.collect { p ->
                if (!p.showAudioTab && _selectedTab.value == LibraryTab.AUDIO) {
                    _selectedTab.value = LibraryTab.FOLDERS
                }
                if (!p.showChannelsTab && _selectedTab.value == LibraryTab.CHANNELS) {
                    _selectedTab.value = LibraryTab.FOLDERS
                }
            }
        }
    }

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
        if (tab != LibraryTab.FOLDERS) {
            _openedFolderPath.value = null
        }
        if (tab == LibraryTab.CHANNELS && prefs.value.showChannelsTab) {
            viewModelScope.launch { channelsRepo.ensureLoaded() }
        }
    }

    fun selectChannelCategory(category: ChannelCategory) {
        _selectedChannelCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openFolder(folderPath: String?) {
        _openedFolderPath.value = folderPath
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            libraryRepo.scanDeviceVideos()
            prefsRepo.setLastLibraryScanMs(System.currentTimeMillis())
        }
        LibraryScanWorker.enqueueNow(context)
    }

    fun refreshChannels() {
        if (!prefs.value.showChannelsTab) return
        viewModelScope.launch { channelsRepo.refreshDefaultPlaylists() }
    }

    fun addCustomPlaylist(name: String, url: String) {
        viewModelScope.launch { channelsRepo.addCustomPlaylist(name, url) }
    }

    fun deleteCustomPlaylist(playlist: CustomPlaylistEntity) {
        viewModelScope.launch { channelsRepo.deleteCustomPlaylist(playlist) }
    }

    fun clearChannelsError() {
        channelsRepo.clearError()
    }

    fun toggleGridView() {
        viewModelScope.launch { prefsRepo.setGridView(!prefs.value.gridView) }
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch { prefsRepo.setSortOrder(order) }
    }

    fun cycleSortOrder() {
        val next = when (prefs.value.sortOrder) {
            SortOrder.NAME_ASC -> SortOrder.DATE_DESC
            SortOrder.DATE_DESC -> SortOrder.SIZE_DESC
            SortOrder.SIZE_DESC -> SortOrder.DURATION_DESC
            SortOrder.DURATION_DESC -> SortOrder.NAME_ASC
        }
        setSortOrder(next)
    }

    fun setAudioSortOrder(order: AudioSortOrder) {
        viewModelScope.launch { prefsRepo.setAudioSortOrder(order) }
    }

    fun cycleAudioSortOrder() {
        val next = when (prefs.value.audioSortOrder) {
            AudioSortOrder.RECENT -> AudioSortOrder.NAME
            AudioSortOrder.NAME -> AudioSortOrder.DURATION
            AudioSortOrder.DURATION -> AudioSortOrder.RECENT
        }
        setAudioSortOrder(next)
    }

    fun playAudioList(items: List<AudioItem>, startIndex: Int, shuffle: Boolean = false) {
        val entries = items.mapIndexed { idx, a ->
            QueueEntry(
                uri = a.uri,
                title = a.displayName,
                subtitle = a.folderName,
                colorIndex = idx % 3,
            )
        }
        playerEngine.playAudioQueue(entries, startIndex, shuffle)
    }

    fun toggleAudioPlayPause() = playerEngine.togglePlayPause()
    fun skipAudioNext() { playerEngine.skipQueueNext() }
    fun skipAudioPrev() { playerEngine.skipQueuePrevious() }

    fun markCompleted(uri: String, completed: Boolean) {
        viewModelScope.launch {
            val existing = playbackDao.getByUri(uri)
            if (existing != null) {
                playbackDao.setCompleted(uri, completed)
            } else {
                playbackDao.upsert(
                    PlaybackRecordEntity(
                        uri = uri,
                        title = allVideos.value.firstOrNull { it.uri == uri }?.title ?: "Video",
                        durationMs = allVideos.value.firstOrNull { it.uri == uri }?.durationMs ?: 0L,
                        positionMs = if (completed) allVideos.value.firstOrNull { it.uri == uri }?.durationMs ?: 0L else 0L,
                        isCompleted = completed,
                        playCount = if (completed) 1 else 0,
                        lastPlayedAt = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    fun resetProgress(uri: String) {
        viewModelScope.launch { playbackDao.resetProgress(uri) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { playbackDao.clearAll() }
    }

    fun addStream(name: String, rawUrl: String, username: String, password: String) {
        val url = rawUrl.trim()
        if (url.isBlank()) return
        val protocol = StreamProtocol.detect(url)
        val resolvedName = name.trim().ifBlank {
            url.substringAfterLast('/').substringBefore('?').ifBlank { "${protocol.label} Stream" }
        }
        viewModelScope.launch {
            streamDao.insert(
                NetworkStreamEntity(
                    name = resolvedName,
                    url = url,
                    protocol = protocol.label,
                    username = username.trim(),
                    password = password,
                )
            )
        }
    }

    fun touchStream(id: Long) {
        viewModelScope.launch { streamDao.touchPlayed(id) }
    }

    fun deleteStream(id: Long) {
        viewModelScope.launch { streamDao.deleteById(id) }
    }
}
