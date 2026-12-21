package app.veyra.player.data.model

data class VideoItem(
    val id: Long,
    val uri: String,
    val filePath: String,
    val title: String,
    val displayName: String,
    val folderPath: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val resumePositionMs: Long = 0L,
    val isCompleted: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L && resumePositionMs > 0L) {
            (resumePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isNew: Boolean
        get() = playCount == 0 && !isCompleted && resumePositionMs < 2_000L

    val resolutionTag: String
        get() {
            val maxDim = maxOf(width, height)
            val minDim = minOf(width, height)
            return when {
                maxDim >= 7000 || minDim >= 4000 -> "8K"
                maxDim >= 3600 || minDim >= 2000 -> "4K"
                maxDim >= 2400 || minDim >= 1350 -> "2K"
                maxDim >= 1700 || minDim >= 1000 -> "1080p"
                maxDim >= 1150 || minDim >= 700 -> "720p"
                minDim >= 480 -> "480p"
                maxDim > 0 -> "${minDim}p"
                else -> "SD"
            }
        }
}

data class VideoFolder(
    val path: String,
    val name: String,
    val videos: List<VideoItem>,
) {
    val count: Int get() = videos.size
    val totalSizeBytes: Long get() = videos.sumOf { it.sizeBytes }
    val newCount: Int get() = videos.count { it.isNew }
    val latestModifiedSec: Long get() = videos.maxOfOrNull { it.dateModifiedSec } ?: 0L
}

enum class SortOrder(val label: String) {
    DATE_DESC("Newest"),
    NAME_ASC("Name"),
    SIZE_DESC("Size"),
    DURATION_DESC("Duration"),
}

enum class StreamProtocol(val label: String) {
    HTTP("HTTP"),
    HLS("HLS"),
    DASH("DASH"),
    RTSP("RTSP"),
    SMB("SMB"),
    WEBDAV("WebDAV"),
    ;

    companion object {
        fun detect(url: String): StreamProtocol {
            val lower = url.trim().lowercase()
            return when {
                lower.startsWith("smb://") -> SMB
                lower.startsWith("dav://") || lower.startsWith("davs://") -> WEBDAV
                lower.startsWith("rtsp://") || lower.startsWith("rtsps://") -> RTSP
                lower.contains(".m3u8") -> HLS
                lower.contains(".mpd") -> DASH
                else -> HTTP
            }
        }
    }
}
