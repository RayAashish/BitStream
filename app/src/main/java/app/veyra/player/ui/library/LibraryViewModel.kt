package app.veyra.player.ui.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.veyra.player.data.db.NetworkStreamDao
import app.veyra.player.data.db.NetworkStreamEntity
import app.veyra.player.data.db.PlaybackDao
import app.veyra.player.data.db.PlaybackRecordEntity
import app.veyra.player.data.media.LibraryScanWorker
import app.veyra.player.data.media.MediaLibraryRepository
import app.veyra.player.data.media.ThumbnailLoader
import app.veyra.player.data.model.SortOrder
import app.veyra.player.data.model.StreamProtocol
import app.veyra.player.data.model.VideoFolder
import app.veyra.player.data.model.VideoItem
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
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
    STREAMS("Streams"),
    RECENT("Recent"),
}

class LibraryViewModel(
    private val context: Context,
    private val libraryRepo: MediaLibraryRepository,
    private val playbackDao: PlaybackDao,
    private val streamDao: NetworkStreamDao,
    val prefsRepo: UserPreferencesRepository,
    val thumbnailLoader: ThumbnailLoader,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(LibraryTab.FOLDERS)
    val selectedTab: StateFlow<LibraryTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _openedFolderPath = MutableStateFlow<String?>(null)
    val openedFolderPath: StateFlow<String?> = _openedFolderPath.asStateFlow()

    val isScanning: StateFlow<Boolean> = libraryRepo.isScanning

    val prefs: StateFlow<UserPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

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

    val folders: StateFlow<List<VideoFolder>> = combine(
        allVideos,
        prefs,
    ) { items, p ->
        items.groupBy { it.folderPath }
            .map { (path, vids) ->
                val sorted = libraryRepo.sortVideos(vids, p.sortOrder)
                VideoFolder(
                    path = path,
                    name = sorted.firstOrNull()?.folderName ?: "Videos",
                    videos = sorted,
                )
            }
            .sortedByDescending { it.latestModifiedSec }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentRecords: StateFlow<List<PlaybackRecordEntity>> = combine(
        playbackDao.observeRecent(),
        _searchQuery,
    ) { list, q ->
        if (q.isBlank()) list else list.filter { it.title.contains(q, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val streams: StateFlow<List<NetworkStreamEntity>> = combine(
        streamDao.observeAll(),
        _searchQuery,
    ) { list, q ->
        if (q.isBlank()) list else list.filter {
            it.name.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
        if (tab != LibraryTab.FOLDERS) {
            _openedFolderPath.value = null
        }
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

    fun toggleGridView() {
        viewModelScope.launch {
            prefsRepo.setGridView(!prefs.value.gridView)
        }
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch {
            prefsRepo.setSortOrder(order)
        }
    }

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
        viewModelScope.launch {
            playbackDao.resetProgress(uri)
        }
    }

    fun deleteHistoryEntry(uri: String) {
        viewModelScope.launch {
            playbackDao.deleteByUri(uri)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            playbackDao.clearAll()
        }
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
        viewModelScope.launch {
            streamDao.touchPlayed(id)
        }
    }

    fun deleteStream(id: Long) {
        viewModelScope.launch {
            streamDao.deleteById(id)
        }
    }
}
