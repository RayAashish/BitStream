package app.veyra.player.data.media

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import app.veyra.player.data.db.PlaybackDao
import app.veyra.player.data.db.PlaybackRecordEntity
import app.veyra.player.data.model.SortOrder
import app.veyra.player.data.model.VideoFolder
import app.veyra.player.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File

class MediaLibraryRepository(
    private val context: Context,
    private val playbackDao: PlaybackDao,
) {
    private val _rawVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val videos: Flow<List<VideoItem>> = combine(
        _rawVideos,
        playbackDao.observeAll(),
    ) { items, records ->
        val recordMap = records.associateBy(PlaybackRecordEntity::uri)
        items.map { item ->
            val rec = recordMap[item.uri] ?: recordMap[item.filePath]
            if (rec != null) {
                item.copy(
                    resumePositionMs = rec.positionMs,
                    isCompleted = rec.isCompleted,
                    playCount = rec.playCount,
                    lastPlayedAt = rec.lastPlayedAt,
                )
            } else {
                item
            }
        }
    }

    fun observeFolders(sortOrder: SortOrder): Flow<List<VideoFolder>> = combine(videos) { (list) ->
        val grouped = list.groupBy { it.folderPath }
        grouped.entries.map { (path, folderVideos) ->
            val sortedVideos = sortVideos(folderVideos, sortOrder)
            VideoFolder(
                path = path,
                name = sortedVideos.firstOrNull()?.folderName ?: File(path).name.ifBlank { "Internal Storage" },
                videos = sortedVideos,
            )
        }.sortedByDescending { it.latestModifiedSec }
    }

    fun sortVideos(list: List<VideoItem>, order: SortOrder): List<VideoItem> = when (order) {
        SortOrder.DATE_DESC -> list.sortedByDescending { it.dateModifiedSec }
        SortOrder.NAME_ASC -> list.sortedBy { it.title.lowercase() }
        SortOrder.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        SortOrder.DURATION_DESC -> list.sortedByDescending { it.durationMs }
    }

    suspend fun scanDeviceVideos(): Int = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val discovered = mutableListOf<VideoItem>()
            val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            )
            val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

            runCatching {
                context.contentResolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    sortOrder,
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val displayCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                    val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                    val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                    val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                    val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val contentUri = ContentUris.withAppendedId(collection, id).toString()
                        val filePath = cursor.getString(dataCol).orEmpty()
                        val displayName = cursor.getString(displayCol).orEmpty()
                        val rawTitle = cursor.getString(titleCol).orEmpty()
                        val size = cursor.getLong(sizeCol)
                        if (size <= 0L) continue

                        val parentFile = if (filePath.isNotBlank()) File(filePath).parentFile else null
                        val folderPath = parentFile?.absolutePath ?: "/media"
                        val bucketName = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                        val folderName = bucketName?.takeIf { it.isNotBlank() }
                            ?: parentFile?.name?.takeIf { it.isNotBlank() }
                            ?: "Videos"
                        val cleanTitle = rawTitle.ifBlank { displayName.substringBeforeLast('.') }
                            .ifBlank { "Video $id" }

                        discovered += VideoItem(
                            id = id,
                            uri = contentUri,
                            filePath = filePath,
                            title = cleanTitle,
                            displayName = displayName.ifBlank { cleanTitle },
                            folderPath = folderPath,
                            folderName = folderName,
                            durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                            sizeBytes = size,
                            width = cursor.getInt(widthCol).coerceAtLeast(0),
                            height = cursor.getInt(heightCol).coerceAtLeast(0),
                            mimeType = cursor.getString(mimeCol).orEmpty().ifBlank { "video/*" },
                            dateAddedSec = cursor.getLong(addedCol),
                            dateModifiedSec = cursor.getLong(modCol),
                        )
                    }
                }
            }
            _rawVideos.value = discovered
            discovered.size
        } finally {
            _isScanning.value = false
        }
    }
}
