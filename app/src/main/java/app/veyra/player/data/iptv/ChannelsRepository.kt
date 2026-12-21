package app.veyra.player.data.iptv

import app.veyra.player.data.db.ChannelDao
import app.veyra.player.data.db.ChannelEntity
import app.veyra.player.data.db.CustomPlaylistDao
import app.veyra.player.data.db.CustomPlaylistEntity
import app.veyra.player.data.model.ChannelCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class ChannelsRepository(
    private val channelDao: ChannelDao,
    private val playlistDao: CustomPlaylistDao,
    private val httpClient: OkHttpClient,
) {
    val channels: Flow<List<ChannelEntity>> = channelDao.observeAll()
    val customPlaylists: Flow<List<CustomPlaylistEntity>> = playlistDao.observeAll()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    suspend fun ensureLoaded() {
        val existing = withContext(Dispatchers.IO) { channelDao.count() }
        if (existing == 0) {
            refreshDefaultPlaylists()
        }
    }

    suspend fun refreshDefaultPlaylists(): Int = withContext(Dispatchers.IO) {
        _isLoading.value = true
        _errorMessage.value = null
        try {
            val collected = ArrayList<ChannelEntity>(600)
            val targets = listOf(
                ChannelCategory.SPORTS,
                ChannelCategory.NEWS,
                ChannelCategory.MOVIES,
                ChannelCategory.MUSIC,
                ChannelCategory.ENTERTAINMENT,
            )
            var anySuccess = false
            for (cat in targets) {
                val url = cat.playlistUrl ?: continue
                runCatching {
                    val body = fetchText(url)
                    if (body.isNotBlank()) {
                        anySuccess = true
                        collected += M3uParser.parse(
                            content = body,
                            defaultCategory = cat.label,
                            sourceId = "iptv-org",
                            maxChannels = 100,
                        )
                    }
                }
            }
            if (anySuccess) {
                channelDao.deleteBySource("iptv-org")
                channelDao.upsertAll(collected)
            } else {
                _errorMessage.value = "Could not load Live TV playlists. Check your connection."
            }
            collected.size
        } catch (e: Throwable) {
            _errorMessage.value = e.message ?: "Failed to refresh Live TV channels."
            0
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun addCustomPlaylist(name: String, url: String): Result<Int> = withContext(Dispatchers.IO) {
        _isLoading.value = true
        _errorMessage.value = null
        try {
            val trimmed = url.trim()
            val body = fetchText(trimmed)
            val label = name.trim().ifBlank { trimmed.substringAfterLast('/').substringBefore('?').ifBlank { "Custom M3U" } }
            val id = playlistDao.insert(CustomPlaylistEntity(name = label, url = trimmed))
            val parsed = M3uParser.parse(
                content = body,
                defaultCategory = "Custom",
                sourceId = "custom_$id",
                maxChannels = 500,
            )
            if (parsed.isEmpty()) {
                playlistDao.deleteById(id)
                return@withContext Result.failure(IllegalStateException("No playable channels found in playlist."))
            }
            channelDao.upsertAll(parsed)
            playlistDao.updateCount(id, parsed.size)
            Result.success(parsed.size)
        } catch (e: Throwable) {
            _errorMessage.value = e.message ?: "Failed to load custom playlist."
            Result.failure(e)
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun deleteCustomPlaylist(playlist: CustomPlaylistEntity) = withContext(Dispatchers.IO) {
        channelDao.deleteBySource("custom_${playlist.id}")
        playlistDao.deleteById(playlist.id)
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun fetchText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "BitStream/1.1.0 Android")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }
}
