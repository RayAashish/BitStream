package app.veyra.player.data.media

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import app.veyra.player.data.db.PlaybackDao
import app.veyra.player.data.db.PlaybackRecordEntity
import app.veyra.player.data.model.AudioItem
import app.veyra.player.data.model.AudioSortOrder
import app.veyra.player.data.model.SortOrder
import app.veyra.player.data.model.VideoItem
import app.veyra.player.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

class MediaLibraryRepository(
    private val context: Context,
    private val playbackDao: PlaybackDao,
    private val prefsRepo: UserPreferencesRepository,
) {
    private val _rawVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _rawAudios = MutableStateFlow<List<AudioItem>>(emptyList())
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

    val audios: Flow<List<AudioItem>> = _rawAudios.asStateFlow()

    fun sortVideos(list: List<VideoItem>, order: SortOrder): List<VideoItem> = when (order) {
        SortOrder.DATE_DESC -> list.sortedByDescending { it.dateModifiedSec }
        SortOrder.NAME_ASC -> list.sortedBy { it.title.lowercase() }
        SortOrder.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        SortOrder.DURATION_DESC -> list.sortedByDescending { it.durationMs }
    }

    fun sortAudios(list: List<AudioItem>, order: AudioSortOrder): List<AudioItem> = when (order) {
        AudioSortOrder.RECENT -> list.sortedByDescending { it.dateModifiedSec }
        AudioSortOrder.NAME -> list.sortedBy { it.displayName.lowercase() }
        AudioSortOrder.DURATION -> list.sortedByDescending { it.durationMs }
    }

    suspend fun scanDeviceVideos(): Int = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val prefs = runCatching { prefsRepo.preferences.first() }.getOrNull()
            val includeAudio = prefs?.showAudioTab ?: true
            val scanHidden = prefs?.scanHiddenFolders ?: false

            val videoMap = LinkedHashMap<String, VideoItem>()
            val audioMap = LinkedHashMap<String, AudioItem>()

            scanMediaStoreVideos(videoMap)
            if (includeAudio) {
                scanMediaStoreAudios(audioMap)
            }
            if (scanHidden) {
                scanHiddenStorage(videoMap, audioMap, includeAudio)
            }

            _rawVideos.value = videoMap.values.toList()
            _rawAudios.value = if (includeAudio) audioMap.values.toList() else emptyList()
            videoMap.size + if (includeAudio) audioMap.size else 0
        } finally {
            _isScanning.value = false
        }
    }

    private fun scanMediaStoreVideos(target: LinkedHashMap<String, VideoItem>) {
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
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC",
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
                    val filePath = cursor.getString(dataCol).orEmpty()
                    val size = cursor.getLong(sizeCol)
                    if (size <= 0L) continue
                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    val displayName = cursor.getString(displayCol).orEmpty()
                    val rawTitle = cursor.getString(titleCol).orEmpty()
                    val parentFile = if (filePath.isNotBlank()) File(filePath).parentFile else null
                    val folderPath = parentFile?.absolutePath ?: "/media"
                    val bucketName = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                    val folderName = bucketName?.takeIf { it.isNotBlank() }
                        ?: parentFile?.name?.takeIf { it.isNotBlank() }
                        ?: "Videos"
                    val cleanTitle = rawTitle.ifBlank { displayName.substringBeforeLast('.') }
                        .ifBlank { "Video $id" }
                    val key = canonicalKey(filePath.ifBlank { contentUri })

                    target[key] = VideoItem(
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
    }

    private fun scanMediaStoreAudios(target: LinkedHashMap<String, AudioItem>) {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED,
        )
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Audio.Media.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val displayCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val filePath = cursor.getString(dataCol).orEmpty()
                    val displayName = cursor.getString(displayCol).orEmpty()
                    val ext = displayName.substringAfterLast('.', "").lowercase()
                    if (ext.isNotBlank() && ext !in AUDIO_EXTENSIONS) continue
                    val size = cursor.getLong(sizeCol)
                    val dur = cursor.getLong(durCol)
                    if (size <= 0L || dur < 1_000L) continue

                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    val parentFile = if (filePath.isNotBlank()) File(filePath).parentFile else null
                    val folderPath = parentFile?.absolutePath ?: "/audio"
                    val folderName = parentFile?.name?.takeIf { it.isNotBlank() } ?: "Music"
                    val rawTitle = cursor.getString(titleCol).orEmpty()
                    val artist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty().takeUnless { it == "<unknown>" }.orEmpty() else ""
                    val album = if (albumCol >= 0) cursor.getString(albumCol).orEmpty().takeUnless { it == "<unknown>" }.orEmpty() else ""
                    val key = canonicalKey(filePath.ifBlank { contentUri })

                    target[key] = AudioItem(
                        id = id,
                        uri = contentUri,
                        filePath = filePath,
                        title = rawTitle.ifBlank { displayName.substringBeforeLast('.') },
                        displayName = displayName.ifBlank { rawTitle },
                        artist = artist,
                        album = album,
                        folderPath = folderPath,
                        folderName = folderName,
                        durationMs = dur,
                        sizeBytes = size,
                        dateModifiedSec = cursor.getLong(modCol),
                    )
                }
            }
        }
    }

    /**
     * MX Player-style hidden folder & .nomedia scanner:
     * Walks readable storage roots skipping /Android/data and /Android/obb, collecting
     * videos and audio inside dot-folders or folders containing a .nomedia marker file.
     */
    private fun scanHiddenStorage(
        videoTarget: LinkedHashMap<String, VideoItem>,
        audioTarget: LinkedHashMap<String, AudioItem>,
        includeAudio: Boolean,
    ) {
        val root = runCatching { Environment.getExternalStorageDirectory() }.getOrNull() ?: return
        if (!root.exists() || !root.canRead()) return

        val queue = ArrayDeque<Pair<File, Boolean>>() // dir, insideHiddenBranch
        queue.add(root to false)
        var syntheticId = -1L

        while (queue.isNotEmpty()) {
            val (dir, parentHidden) = queue.removeFirst()
            val absPath = dir.absolutePath
            if (absPath.contains("/Android/data", ignoreCase = true) ||
                absPath.contains("/Android/obb", ignoreCase = true)
            ) continue

            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            val isHiddenDir = parentHidden ||
                dir.name.startsWith('.') ||
                children.any { it.isFile && it.name.equals(".nomedia", ignoreCase = true) }

            for (child in children) {
                if (child.isDirectory) {
                    queue.add(child to (isHiddenDir || child.name.startsWith('.')))
                } else if (child.isFile && (isHiddenDir || child.name.startsWith('.'))) {
                    val ext = child.extension.lowercase()
                    val size = child.length()
                    if (size <= 0L) continue
                    val key = canonicalKey(child.absolutePath)
                    val fileUri = Uri.fromFile(child).toString()

                    if (ext in VIDEO_EXTENSIONS && key !in videoTarget) {
                        val meta = probeDurationAndSize(child.absolutePath, isVideo = true)
                        videoTarget[key] = VideoItem(
                            id = syntheticId--,
                            uri = fileUri,
                            filePath = child.absolutePath,
                            title = child.nameWithoutExtension,
                            displayName = child.name,
                            folderPath = dir.absolutePath,
                            folderName = dir.name.ifBlank { "Hidden" },
                            durationMs = meta.first,
                            sizeBytes = size,
                            width = meta.second,
                            height = meta.third,
                            mimeType = "video/*",
                            dateAddedSec = child.lastModified() / 1000L,
                            dateModifiedSec = child.lastModified() / 1000L,
                            isHidden = true,
                        )
                    } else if (includeAudio && ext in AUDIO_EXTENSIONS && key !in audioTarget) {
                        val meta = probeDurationAndSize(child.absolutePath, isVideo = false)
                        audioTarget[key] = AudioItem(
                            id = syntheticId--,
                            uri = fileUri,
                            filePath = child.absolutePath,
                            title = child.nameWithoutExtension,
                            displayName = child.name,
                            folderPath = dir.absolutePath,
                            folderName = dir.name.ifBlank { "Hidden" },
                            durationMs = meta.first,
                            sizeBytes = size,
                            dateModifiedSec = child.lastModified() / 1000L,
                            isHidden = true,
                        )
                    }
                }
            }
        }
    }

    private fun probeDurationAndSize(path: String, isVideo: Boolean): Triple<Long, Int, Int> = runCatching {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(path)
            val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = if (isVideo) mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0 else 0
            val h = if (isVideo) mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0 else 0
            Triple(dur, w, h)
        } finally {
            mmr.release()
        }
    }.getOrDefault(Triple(0L, 0, 0))

    private fun canonicalKey(path: String): String =
        runCatching { File(path).canonicalPath }.getOrDefault(path).lowercase()

    companion object {
        val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "flv", "rmvb", "webm", "ts", "m2ts",
            "mov", "wmv", "m4v", "3gp", "mpg", "mpeg", "ogv", "vob",
        )
        val AUDIO_EXTENSIONS = setOf(
            "mp3", "m4a", "flac", "wav", "ogg", "opus", "aac", "wma", "alac", "mka",
        )
    }
}
