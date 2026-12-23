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
    val isHidden: Boolean = false,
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

data class AudioItem(
    val id: Long,
    val uri: String,
    val filePath: String,
    val title: String,
    val displayName: String,
    val artist: String = "",
    val album: String = "",
    val folderPath: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateModifiedSec: Long,
    val isHidden: Boolean = false,
)

data class MediaFolder(
    val path: String,
    val name: String,
    val videos: List<VideoItem>,
    val audios: List<AudioItem>,
) {
    val videoCount: Int get() = videos.size
    val audioCount: Int get() = audios.size
    val totalSizeBytes: Long get() = videos.sumOf { it.sizeBytes } + audios.sumOf { it.sizeBytes }
    val newVideoCount: Int get() = videos.count { it.isNew }
    val latestModifiedSec: Long
        get() = maxOf(
            videos.maxOfOrNull { it.dateModifiedSec } ?: 0L,
            audios.maxOfOrNull { it.dateModifiedSec } ?: 0L,
        )
    val hasVideos: Boolean get() = videos.isNotEmpty()
    val hasAudios: Boolean get() = audios.isNotEmpty()
}

enum class SortOrder(val label: String) {
    DATE_DESC("Newest"),
    NAME_ASC("Name"),
    SIZE_DESC("Size"),
    DURATION_DESC("Duration"),
}

enum class AudioSortOrder(val label: String) {
    RECENT("Recent"),
    NAME("Name"),
    DURATION("Duration"),
}

enum class ScreenOrientationMode(val label: String, val subtitle: String) {
    AUTO_ROTATION("Auto rotation", "Follows device rotation sensor"),
    VIDEO_ORIENTATION("Video orientation", "Matches portrait or landscape video"),
    PORTRAIT("Portrait", "Locked vertical"),
    LANDSCAPE("Landscape", "Locked horizontal"),
    REVERSE_PORTRAIT("Reverse portrait", "Upside-down vertical"),
    REVERSE_LANDSCAPE("Reverse landscape", "Flipped horizontal"),
    SYSTEM_DEFAULT("System default", "Uses Android system setting"),
    ;

    companion object {
        fun fromStored(value: String?): ScreenOrientationMode =
            entries.firstOrNull { it.name == value } ?: AUTO_ROTATION
    }
}

enum class StreamProtocol(val label: String) {
    YOUTUBE("YouTube"),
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
                lower.contains("youtube.com/") || lower.contains("youtu.be/") -> YOUTUBE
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

enum class ChannelCategory(val label: String, val playlistUrl: String?) {
    ALL("All", null),
    SPORTS("Sports", "https://iptv-org.github.io/iptv/categories/sports.m3u"),
    NEWS("News", "https://iptv-org.github.io/iptv/categories/news.m3u"),
    MOVIES("Movies", "https://iptv-org.github.io/iptv/categories/movies.m3u"),
    MUSIC("Music", "https://iptv-org.github.io/iptv/categories/music.m3u"),
    ENTERTAINMENT("Entertainment", "https://iptv-org.github.io/iptv/categories/entertainment.m3u"),
    LIVE("Live", null),
    CUSTOM("Custom", null),
}

enum class RadioFilter(val label: String) {
    ALL("All"),
    INDIA("India"),
    NEPAL("Nepal"),
    NEWS("News"),
    MUSIC("Music"),
    LOFI("Lo-fi"),
    SPORTS("Sports"),
}

enum class MediaItemType(val label: String) {
    VIDEO("VIDEO"),
    AUDIO("AUDIO"),
    TV("TV"),
    RADIO("RADIO"),
    SPORT("SPORT"),
    STREAM("STREAM"),
}

enum class SportFilter(val label: String) {
    ALL("All"),
    CRICKET("Cricket"),
    FOOTBALL("Football"),
    BASKETBALL("Basketball"),
    TENNIS("Tennis"),
    MOTORSPORT("Motorsport"),
    COMBAT("Combat"),
}

data class LiveMatchScore(
    val id: String,
    val sport: String,
    val league: String,
    val title: String,
    val homeName: String,
    val homeScore: String,
    val awayName: String,
    val awayScore: String,
    val statusText: String,
    val isLive: Boolean,
)

data class SportStreamItem(
    val url: String,
    val name: String,
    val logoUrl: String,
    val sportTag: String,
)
