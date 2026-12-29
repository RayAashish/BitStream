package app.veyra.player.engine

enum class DecoderMode(val badge: String, val mpvHwdec: String, val description: String) {
    HW("HW", "mediacodec", "Zero-copy MediaCodec straight to SurfaceView"),
    HW_PLUS("HW+", "mediacodec-copy", "Hardware decode with full filter & libass pipeline"),
    SW("SW", "no", "FFmpeg + dav1d multi-threaded software decode"),
    ;

    fun next(): DecoderMode = when (this) {
        HW -> HW_PLUS
        HW_PLUS -> SW
        SW -> HW
    }

    companion object {
        fun fromStored(value: String?): DecoderMode =
            entries.firstOrNull { it.name == value } ?: HW
    }
}

enum class VideoOutputMode(val voName: String, val label: String, val description: String) {
    GPU_NEXT("gpu-next", "GPU-Next", "libplacebo renderer (recommended for 4K HDR & 10-bit HEVC)"),
    GPU("gpu", "GPU", "Legacy OpenGL ES renderer for compatibility on older drivers"),
    ;

    fun next(): VideoOutputMode = when (this) {
        GPU_NEXT -> GPU
        GPU -> GPU_NEXT
    }

    companion object {
        fun fromStored(value: String?): VideoOutputMode =
            entries.firstOrNull { it.name == value } ?: GPU_NEXT
    }
}

enum class AspectMode(val label: String) {
    FIT("Fit"),
    STRETCH("Stretch"),
    FILL("Fill"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    RATIO_21_9("21:9"),
    ORIGINAL("100%"),
    ;

    fun next(): AspectMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromStored(value: String?): AspectMode =
            entries.firstOrNull { it.name == value } ?: FIT
    }
}

data class TrackInfo(
    val id: Int,
    val type: String,
    val title: String,
    val language: String,
    val codec: String,
    val isExternal: Boolean = false,
) {
    val displayLabel: String
        get() = buildString {
            when {
                title.isNotBlank() -> append(title)
                language.isNotBlank() -> append(language.uppercase())
                else -> append("Track #$id")
            }
            if (language.isNotBlank() && title.isNotBlank() && !title.contains(language, ignoreCase = true)) {
                append(" · ${language.uppercase()}")
            }
            if (codec.isNotBlank()) {
                append(" (${codec.uppercase()})")
            }
            if (isExternal) {
                append(" · EXT")
            }
        }
}

data class QueueEntry(
    val uri: String,
    val title: String,
    val subtitle: String = "",
    val folderPath: String = "",
    val mediaType: String = "AUDIO",
    val isAudioOnly: Boolean = mediaType == "AUDIO" || mediaType == "RADIO",
    val isLive: Boolean = false,
)

data class PlayerState(
    val isInitialized: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isBuffering: Boolean = false,
    val isResolvingStream: Boolean = false,
    val resolvingMessage: String? = null,
    val isSeeking: Boolean = false,
    val isEnded: Boolean = false,
    val hasMedia: Boolean = false,
    val isAudioMode: Boolean = false,
    val isLiveStream: Boolean = false,
    val isMuted: Boolean = false,
    val mediaType: String = "VIDEO",
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val mediaUri: String = "",
    val mediaTitle: String = "",
    val mediaSubtitle: String = "",
    val artworkUrl: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val fps: Double = 0.0,
    val videoCodec: String = "",
    val audioCodec: String = "",
    val hwdecCurrent: String = "",
    val bitrateKbps: Long = 0L,
    val decoderMode: DecoderMode = DecoderMode.HW,
    val videoOutputMode: VideoOutputMode = VideoOutputMode.GPU_NEXT,
    val volume: Int = 100,
    val playbackSpeed: Float = 1.0f,
    val audioTracks: List<TrackInfo> = emptyList(),
    val subtitleTracks: List<TrackInfo> = emptyList(),
    val activeAudioTrackId: Int = -1,
    val activeSubtitleTrackId: Int = -1,
    val activeSecondarySubtitleTrackId: Int = -1,
    val audioDelayMs: Long = 0L,
    val subtitleDelayMs: Long = 0L,
    val subtitleScale: Float = 1.0f,
    val subtitlePosY: Int = 95,
    val aspectMode: AspectMode = AspectMode.FIT,
    val zoomScale: Float = 1.0f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val queueIndex: Int = -1,
    val queueSize: Int = 0,
)
