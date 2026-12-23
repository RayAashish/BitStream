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
import app.veyra.player.data.db.RadioStationEntity
import app.veyra.player.data.iptv.ChannelsRepository
import app.veyra.player.data.media.FileManagerHelper
import app.veyra.player.data.media.LibraryScanWorker
import app.veyra.player.data.media.MediaLibraryRepository
import app.veyra.player.data.media.ThumbnailLoader
import app.veyra.player.data.model.AudioItem
import app.veyra.player.data.model.AudioSortOrder
import app.veyra.player.data.model.ChannelCategory
import app.veyra.player.data.model.LiveMatchScore
import app.veyra.player.data.model.MediaFolder
import app.veyra.player.data.model.RadioFilter
import app.veyra.player.data.model.SortOrder
import app.veyra.player.data.model.SportFilter
import app.veyra.player.data.model.SportStreamItem
import app.veyra.player.data.model.StreamProtocol
import app.veyra.player.data.model.VideoItem
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.data.radio.RadioRepository
import app.veyra.player.data.sports.SportsRepository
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
    SPORTS("Sports"),
    CHANNELS("Channels"),
    RADIO("Radio"),
    RECENT("Recent"),
}

class LibraryViewModel(
    private val context: Context,
    private val libraryRepo: MediaLibraryRepository,
    private val playbackDao: PlaybackDao,
    private val streamDao: NetworkStreamDao,
    private val channelsRepo: ChannelsRepository,
    private val radioRepo: RadioRepository,
    private val sportsRepo: SportsRepository,
    private val playerEngine: VeyraPlayerEngine,
    val fileManager: FileManagerHelper,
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

    private val _selectedRadioFilter = MutableStateFlow(RadioFilter.ALL)
    val selectedRadioFilter: StateFlow<RadioFilter> = _selectedRadioFilter.asStateFlow()

    private val _selectedSportFilter = MutableStateFlow(SportFilter.ALL)
    val selectedSportFilter: StateFlow<SportFilter> = _selectedSportFilter.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val isScanning: StateFlow<Boolean> = libraryRepo.isScanning
    val isLoadingChannels: StateFlow<Boolean> = channelsRepo.isLoading
    val channelsError: StateFlow<String?> = channelsRepo.errorMessage
    val isLoadingRadio: StateFlow<Boolean> = radioRepo.isLoading
    val radioError: StateFlow<String?> = radioRepo.errorMessage
    val isLoadingSports: StateFlow<Boolean> = sportsRepo.isLoading
    val sportsError: StateFlow<String?> = sportsRepo.errorMessage
    val playerState: StateFlow<PlayerState> = playerEngine.state

    val prefs: StateFlow<UserPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val visibleTabs: StateFlow<List<LibraryTab>> = combine(prefs) { (p) ->
        buildList {
            add(LibraryTab.FOLDERS)
            add(LibraryTab.VIDEOS)
            if (p.showAudioTab) add(LibraryTab.AUDIO)
            add(LibraryTab.STREAMS)
            if (p.showSportsTab) add(LibraryTab.SPORTS)
            if (p.showChannelsTab) add(LibraryTab.CHANNELS)
            if (p.showRadioTab) add(LibraryTab.RADIO)
            add(LibraryTab.RECENT)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), listOf(LibraryTab.FOLDERS, LibraryTab.VIDEOS, LibraryTab.AUDIO, LibraryTab.STREAMS, LibraryTab.RECENT))

    val allVideos: StateFlow<List<VideoItem>> = combine(libraryRepo.videos, prefs, _searchQuery) { items, p, q ->
        val filtered = if (q.isBlank()) items else items.filter {
            it.title.contains(q, true) || it.folderName.contains(q, true) || it.displayName.contains(q, true)
        }
        libraryRepo.sortVideos(filtered, p.sortOrder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allAudios: StateFlow<List<AudioItem>> = combine(libraryRepo.audios, prefs, _searchQuery) { items, p, q ->
        if (!p.showAudioTab) return@combine emptyList()
        val filtered = if (q.isBlank()) items else items.filter {
            it.displayName.contains(q, true) || it.title.contains(q, true) || it.folderName.contains(q, true) || it.artist.contains(q, true)
        }
        libraryRepo.sortAudios(filtered, p.audioSortOrder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<MediaFolder>> = combine(allVideos, allAudios, prefs) { videos, audios, p ->
        val videoGroups = videos.groupBy { it.folderPath }
        val audioGroups = if (p.showAudioTab) audios.groupBy { it.folderPath } else emptyMap()
        val mapped = (videoGroups.keys + audioGroups.keys).distinct().map { path ->
            val vList = videoGroups[path].orEmpty()
            val aList = audioGroups[path].orEmpty()
            val name = vList.firstOrNull()?.folderName ?: aList.firstOrNull()?.folderName ?: path.substringAfterLast('/').ifBlank { "Storage" }
            val sortedAudios = when (p.sortOrder) {
                SortOrder.NAME_ASC -> aList.sortedBy { it.displayName.lowercase() }
                SortOrder.DATE_DESC -> aList.sortedByDescending { it.dateModifiedSec }
                SortOrder.SIZE_DESC -> aList.sortedByDescending { it.sizeBytes }
                SortOrder.DURATION_DESC -> aList.sortedByDescending { it.durationMs }
            }
            MediaFolder(path = path, name = name, videos = libraryRepo.sortVideos(vList, p.sortOrder), audios = sortedAudios)
        }
        when (p.sortOrder) {
            SortOrder.NAME_ASC -> mapped.sortedBy { it.name.lowercase() }
            SortOrder.SIZE_DESC -> mapped.sortedByDescending { it.totalSizeBytes }
            SortOrder.DURATION_DESC -> mapped.sortedByDescending { it.videos.sumOf { v -> v.durationMs } + it.audios.sumOf { a -> a.durationMs } }
            SortOrder.DATE_DESC -> mapped.sortedByDescending { it.latestModifiedSec }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val continueWatchingVideo: StateFlow<VideoItem?> = combine(libraryRepo.videos, playbackDao.observeRecent()) { videos, recents ->
        val rec = recents.firstOrNull { !it.isLive && it.mediaType == "VIDEO" && !it.isCompleted && it.positionMs > 3_000L && it.durationMs > 0L }
            ?: return@combine videos.firstOrNull { !it.isCompleted && it.resumePositionMs > 3_000L }
        videos.firstOrNull { it.uri == rec.uri } ?: VideoItem(
            id = -999L, uri = rec.uri, filePath = "", title = rec.title, displayName = rec.title,
            folderPath = rec.folderPath, folderName = "", durationMs = rec.durationMs,
            sizeBytes = 0L, width = 0, height = 0, mimeType = "video/*",
            dateAddedSec = 0L, dateModifiedSec = 0L, resumePositionMs = rec.positionMs,
            isCompleted = rec.isCompleted, playCount = rec.playCount, lastPlayedAt = rec.lastPlayedAt,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recentPlayed: StateFlow<List<PlaybackRecordEntity>> = combine(playbackDao.observeRecent(), _searchQuery) { list, q ->
        if (q.isBlank()) list else list.filter { it.title.contains(q, true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val streams: StateFlow<List<NetworkStreamEntity>> = combine(streamDao.observeAll(), _searchQuery) { list, q ->
        if (q.isBlank()) list else list.filter { it.name.contains(q, true) || it.url.contains(q, true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customPlaylists: StateFlow<List<CustomPlaylistEntity>> = channelsRepo.customPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val channels: StateFlow<List<ChannelEntity>> = combine(channelsRepo.channels, _selectedChannelCategory, _searchQuery) { all, cat, q ->
        all.filter { ch ->
            val matchesCat = when (cat) {
                ChannelCategory.ALL, ChannelCategory.LIVE -> true
                ChannelCategory.CUSTOM -> ch.sourceId.startsWith("custom_")
                else -> ch.category.equals(cat.label, true)
            }
            val matchesQuery = q.isBlank() || ch.name.contains(q, true) || ch.groupTitle.contains(q, true)
            matchesCat && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val radioStations: StateFlow<List<RadioStationEntity>> = combine(radioRepo.stations, _selectedRadioFilter, _searchQuery) { all, filter, q ->
        all.filter { st ->
            val matchesFilter = when (filter) {
                RadioFilter.ALL -> true
                RadioFilter.INDIA -> st.countryCode.equals("IN", true) || st.filterBucket == "India"
                RadioFilter.NEPAL -> st.countryCode.equals("NP", true) || st.filterBucket == "Nepal"
                else -> st.filterBucket.equals(filter.label, true) || st.tags.contains(filter.label, true)
            }
            val matchesQuery = q.isBlank() || st.name.contains(q, true) || st.country.contains(q, true) || st.tags.contains(q, true)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sportScores: StateFlow<List<LiveMatchScore>> = combine(sportsRepo.scores, _selectedSportFilter, _searchQuery) { all, filter, q ->
        all.filter { m ->
            val matchesFilter = filter == SportFilter.ALL || m.sport.equals(filter.label, true)
            val matchesQuery = q.isBlank() || m.title.contains(q, true) || m.league.contains(q, true) || m.homeName.contains(q, true) || m.awayName.contains(q, true)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sportStreams: StateFlow<List<SportStreamItem>> = combine(sportsRepo.streams, _selectedSportFilter, _searchQuery) { all, filter, q ->
        all.filter { s ->
            val matchesFilter = filter == SportFilter.ALL || s.sportTag.equals(filter.label, true)
            val matchesQuery = q.isBlank() || s.name.contains(q, true) || s.sportTag.contains(q, true)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            prefs.collect { p ->
                if (!p.showAudioTab && _selectedTab.value == LibraryTab.AUDIO) _selectedTab.value = LibraryTab.FOLDERS
                if (!p.showSportsTab && _selectedTab.value == LibraryTab.SPORTS) _selectedTab.value = LibraryTab.FOLDERS
                if (!p.showChannelsTab && _selectedTab.value == LibraryTab.CHANNELS) _selectedTab.value = LibraryTab.FOLDERS
                if (!p.showRadioTab && _selectedTab.value == LibraryTab.RADIO) _selectedTab.value = LibraryTab.FOLDERS
            }
        }
    }

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
        if (tab != LibraryTab.FOLDERS) _openedFolderPath.value = null
        if (tab == LibraryTab.SPORTS && prefs.value.showSportsTab) {
            viewModelScope.launch { sportsRepo.ensureLoaded() }
        }
        if (tab == LibraryTab.CHANNELS && prefs.value.showChannelsTab) {
            viewModelScope.launch { channelsRepo.ensureLoaded() }
        }
        if (tab == LibraryTab.RADIO && prefs.value.showRadioTab) {
            viewModelScope.launch { radioRepo.ensureLoaded() }
        }
    }

    fun selectChannelCategory(category: ChannelCategory) { _selectedChannelCategory.value = category }
    fun selectRadioFilter(filter: RadioFilter) { _selectedRadioFilter.value = filter }
    fun selectSportFilter(filter: SportFilter) { _selectedSportFilter.value = filter }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun openFolder(folderPath: String?) { _openedFolderPath.value = folderPath }
    fun clearToast() { _toastMessage.value = null }

    fun refreshLibrary() {
        viewModelScope.launch {
            libraryRepo.scanDeviceVideos()
            prefsRepo.setLastLibraryScanMs(System.currentTimeMillis())
        }
        LibraryScanWorker.enqueueNow(context)
    }

    fun refreshSports() {
        if (!prefs.value.showSportsTab) return
        viewModelScope.launch { sportsRepo.refreshAll() }
    }

    fun addCustomSportsStream(name: String, url: String, sportTag: String) {
        sportsRepo.addCustomSportsStream(name, url, sportTag)
        _toastMessage.value = "Added sports stream"
    }

    fun refreshChannels() {
        if (!prefs.value.showChannelsTab) return
        viewModelScope.launch { channelsRepo.refreshDefaultPlaylists() }
    }

    fun refreshRadio() {
        if (!prefs.value.showRadioTab) return
        viewModelScope.launch { radioRepo.refreshStations() }
    }

    fun addCustomPlaylist(name: String, url: String) { viewModelScope.launch { channelsRepo.addCustomPlaylist(name, url) } }
    fun deleteCustomPlaylist(playlist: CustomPlaylistEntity) { viewModelScope.launch { channelsRepo.deleteCustomPlaylist(playlist) } }
    fun toggleGridView() { viewModelScope.launch { prefsRepo.setGridView(!prefs.value.gridView) } }
    fun toggleFolderGridView() { viewModelScope.launch { prefsRepo.setFolderGridView(!prefs.value.folderGridView) } }

    fun setSortOrder(order: SortOrder) { viewModelScope.launch { prefsRepo.setSortOrder(order) } }

    fun cycleSortOrder() {
        val next = when (prefs.value.sortOrder) {
            SortOrder.NAME_ASC -> SortOrder.DATE_DESC
            SortOrder.DATE_DESC -> SortOrder.SIZE_DESC
            SortOrder.SIZE_DESC -> SortOrder.DURATION_DESC
            SortOrder.DURATION_DESC -> SortOrder.NAME_ASC
        }
        viewModelScope.launch { prefsRepo.setSortOrder(next) }
    }

    fun cycleAudioSortOrder() {
        val next = when (prefs.value.audioSortOrder) {
            AudioSortOrder.RECENT -> AudioSortOrder.NAME
            AudioSortOrder.NAME -> AudioSortOrder.DURATION
            AudioSortOrder.DURATION -> AudioSortOrder.RECENT
        }
        viewModelScope.launch { prefsRepo.setAudioSortOrder(next) }
    }

    fun prepareAudioQueue(items: List<AudioItem>, startIndex: Int, shuffle: Boolean): QueueEntry? {
        if (items.isEmpty()) return null
        val entries = items.map { QueueEntry(uri = it.uri, title = it.displayName, subtitle = it.folderName, mediaType = "AUDIO", isLive = false) }
        playerEngine.setAudioQueue(entries, startIndex, shuffle)
        return if (shuffle) {
            // Re-read actual shuffled first item via engine state start
            entries.random()
        } else {
            entries[startIndex.coerceIn(0, entries.lastIndex)]
        }
    }

    fun playAudioQueueAndStart(items: List<AudioItem>, startIndex: Int, shuffle: Boolean): Pair<ArrayList<String>, ArrayList<String>> {
        val ordered = if (shuffle) items.shuffled() else items
        val entries = ordered.map { QueueEntry(uri = it.uri, title = it.displayName, subtitle = it.folderName, mediaType = "AUDIO", isLive = false) }
        val idx = if (shuffle) 0 else startIndex.coerceIn(0, ordered.lastIndex.coerceAtLeast(0))
        playerEngine.setAudioQueue(entries, idx, false)
        return ArrayList(ordered.map { it.uri }) to ArrayList(ordered.map { it.displayName })
    }

    fun toggleMiniPlayPause() = playerEngine.togglePlayPause()
    fun skipMiniNext() { playerEngine.skipQueueNext() }
    fun skipMiniPrevious() { playerEngine.skipQueuePrevious() }
    fun closeMiniPlayer() = playerEngine.stopPlayback()

    fun renameFile(filePath: String, newName: String) {
        viewModelScope.launch {
            fileManager.renameFile(filePath, newName)
                .onSuccess {
                    _toastMessage.value = "Renamed to ${it.name}"
                    refreshLibrary()
                }
                .onFailure { _toastMessage.value = it.message ?: "Rename failed" }
        }
    }

    fun renameFolder(folderPath: String, newName: String) {
        viewModelScope.launch {
            fileManager.renameFolder(folderPath, newName)
                .onSuccess {
                    _toastMessage.value = "Folder renamed to ${it.name}"
                    if (_openedFolderPath.value == folderPath) _openedFolderPath.value = it.absolutePath
                    refreshLibrary()
                }
                .onFailure { _toastMessage.value = it.message ?: "Folder rename failed" }
        }
    }

    fun shareFile(uri: String, filePath: String, mimeType: String) {
        fileManager.shareFile(uri, filePath, mimeType)
    }

    fun shareMultipleFiles(items: List<Triple<String, String, String>>) {
        fileManager.shareMultipleFiles(items)
    }

    fun moveToRecycleBin(uri: String, filePath: String, displayName: String, mimeType: String) {
        viewModelScope.launch {
            fileManager.moveToRecycleBin(uri, filePath, displayName, mimeType)
                .onSuccess {
                    _toastMessage.value = "Moved \"$displayName\" to Recycle Bin"
                    refreshLibrary()
                }
                .onFailure { _toastMessage.value = it.message ?: "Move to Recycle Bin failed" }
        }
    }

    fun moveMultipleToRecycleBin(items: List<Pair<Triple<String, String, String>, String>>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val (ok, fail) = fileManager.moveMultipleToRecycleBin(items)
            _toastMessage.value = when {
                fail == 0 -> "Moved $ok ${if (ok == 1) "item" else "items"} to Recycle Bin"
                ok == 0 -> "Failed to move $fail ${if (fail == 1) "item" else "items"} (grant All Files Access if needed)"
                else -> "Moved $ok to Recycle Bin ($fail failed)"
            }
            refreshLibrary()
        }
    }

    fun markMultipleCompleted(videos: List<VideoItem>, completed: Boolean) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            videos.forEach { vid ->
                val existing = playbackDao.getByUri(vid.uri)
                if (existing != null) {
                    playbackDao.setCompleted(vid.uri, completed)
                } else {
                    playbackDao.upsert(
                        PlaybackRecordEntity(
                            uri = vid.uri,
                            title = vid.title,
                            durationMs = vid.durationMs,
                            positionMs = if (completed) vid.durationMs else 0L,
                            isCompleted = completed,
                            playCount = if (completed) 1 else 0,
                            lastPlayedAt = System.currentTimeMillis(),
                            mediaType = "VIDEO",
                        )
                    )
                }
            }
            _toastMessage.value = if (completed) "Marked ${videos.size} watched" else "Marked ${videos.size} unwatched"
        }
    }

    fun moveFoldersToRecycleBin(targetFolders: List<MediaFolder>) {
        if (targetFolders.isEmpty()) return
        viewModelScope.launch {
            val allItems = targetFolders.flatMap { f ->
                f.videos.map { Triple(it.uri, it.filePath, it.displayName) to it.mimeType } +
                    f.audios.map { Triple(it.uri, it.filePath, it.displayName) to "audio/*" }
            }
            val (ok, fail) = fileManager.moveMultipleToRecycleBin(allItems)
            targetFolders.forEach { fileManager.cleanupEmptyFolder(it.path) }
            _toastMessage.value = when {
                fail == 0 -> "Moved $ok ${if (ok == 1) "file" else "files"} from ${targetFolders.size} ${if (targetFolders.size == 1) "folder" else "folders"} to Recycle Bin"
                ok == 0 -> "Failed to delete folder contents (grant All Files Access if needed)"
                else -> "Moved $ok files to Recycle Bin ($fail failed)"
            }
            refreshLibrary()
        }
    }

    /**
     * Marks a video clicked/opened immediately in Room so the NEW badge & highlighted
     * card background clear instantly for BOTH the video and its parent folder.
     */
    fun markVideoClicked(video: VideoItem) {
        if (!video.isNew) return
        viewModelScope.launch {
            val existing = playbackDao.getByUri(video.uri)
            if (existing != null) {
                if (existing.playCount == 0) {
                    playbackDao.upsert(
                        existing.copy(
                            playCount = 1,
                            lastPlayedAt = System.currentTimeMillis(),
                        )
                    )
                }
            } else {
                playbackDao.upsert(
                    PlaybackRecordEntity(
                        uri = video.uri,
                        title = video.title,
                        folderPath = video.folderPath,
                        durationMs = video.durationMs,
                        positionMs = 0L,
                        isCompleted = false,
                        playCount = 1,
                        lastPlayedAt = System.currentTimeMillis(),
                        mediaType = "VIDEO",
                    )
                )
            }
        }
    }

    fun markCompleted(uri: String, completed: Boolean) {
        viewModelScope.launch {
            val existing = playbackDao.getByUri(uri)
            if (existing != null) {
                playbackDao.setCompleted(uri, completed)
            } else {
                val vid = allVideos.value.firstOrNull { it.uri == uri }
                playbackDao.upsert(
                    PlaybackRecordEntity(
                        uri = uri,
                        title = vid?.title ?: "Video",
                        durationMs = vid?.durationMs ?: 0L,
                        positionMs = if (completed) vid?.durationMs ?: 0L else 0L,
                        isCompleted = completed,
                        playCount = if (completed) 1 else 0,
                        lastPlayedAt = System.currentTimeMillis(),
                        mediaType = "VIDEO",
                    )
                )
            }
        }
    }

    fun resetProgress(uri: String) { viewModelScope.launch { playbackDao.resetProgress(uri) } }
    fun deleteHistoryEntry(uri: String) { viewModelScope.launch { playbackDao.deleteByUri(uri) } }
    fun clearAllHistory() { viewModelScope.launch { playbackDao.clearAll() } }

    fun addStream(name: String, rawUrl: String, username: String, password: String) {
        val url = rawUrl.trim()
        if (url.isBlank()) return
        val protocol = StreamProtocol.detect(url)
        val resolvedName = name.trim().ifBlank {
            url.substringAfterLast('/').substringBefore('?').ifBlank { "${protocol.label} Stream" }
        }
        viewModelScope.launch {
            streamDao.insert(NetworkStreamEntity(name = resolvedName, url = url, protocol = protocol.label, username = username.trim(), password = password))
        }
    }

    fun touchStream(id: Long) { viewModelScope.launch { streamDao.touchPlayed(id) } }
    fun deleteStream(id: Long) { viewModelScope.launch { streamDao.deleteById(id) } }
}
