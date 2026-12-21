package app.veyra.player.engine

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.Surface
import app.veyra.player.data.db.PlaybackDao
import app.veyra.player.data.db.PlaybackRecordEntity
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.data.youtube.YouTubeExtractionResult
import app.veyra.player.data.youtube.YouTubeStreamExtractor
import app.veyra.player.util.formatMs
import dev.jdtech.mpv.MPVLib
import dev.jdtech.mpv.MPVLib.MpvEvent
import dev.jdtech.mpv.MPVLib.MpvFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Thread-safe, zero-leak controller wrapping dev.jdtech.mpv:libmpv (mpv 0.41 + FFmpeg 8.1 + libass + dav1d).
 * Supports local videos, audio queues (with background MediaSession), SMBv2/v3 loopback proxy,
 * IPTV live HLS/RTSP streams, and YouTube extraction via NewPipeExtractor with separate DASH audio-add.
 */
class VeyraPlayerEngine(
    private val appContext: Context,
    private val playbackDao: PlaybackDao,
    private val prefsRepo: UserPreferencesRepository,
    private val smbProxyServer: SmbProxyServer,
    private val youtubeExtractor: YouTubeStreamExtractor,
) : MPVLib.EventObserver, MPVLib.LogObserver {

    private val engineDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "BitStreamMpvThread").apply { isDaemon = true }
    }.asCoroutineDispatcher()
    private val engineScope = CoroutineScope(SupervisorJob() + engineDispatcher)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile
    private var mpv: MPVLib? = null
    private val isInitialized = AtomicBoolean(false)
    private var activeSurface: Surface? = null
    private var activePfd: ParcelFileDescriptor? = null

    private var bannerClearJob: Job? = null
    private var progressSaveJob: Job? = null
    private var extractJob: Job? = null
    private var autoFallbackEnabled = true
    private var allowVolumeBoost = true
    private var attemptedHwPlusFallback = false
    private var attemptedSwFallback = false
    private var currentFolderPath = ""
    private var currentExternalSubUri: String? = null
    private var pendingSeparateAudioUrl: String? = null
    private var pendingResumePositionMs: Long = 0L

    private var audioQueue: List<QueueEntry> = emptyList()
    private var audioQueueIndex: Int = -1

    private val _state = MutableStateFlow(PlayerState(volume = readSystemVolumePercent()))
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    fun ensureInitialized() {
        if (isInitialized.get()) return
        engineScope.launch { initInternal() }
    }

    private suspend fun initInternal() {
        if (isInitialized.get()) return
        val prefs = runCatching { prefsRepo.preferences.first() }.getOrNull()
        autoFallbackEnabled = prefs?.autoDecoderFallback ?: true
        allowVolumeBoost = prefs?.allowVolumeBoost ?: true
        val initialDecoder = prefs?.defaultDecoder ?: DecoderMode.HW
        val initialSpeed = prefs?.defaultPlaybackSpeed ?: 1.0f
        val initialSubScale = prefs?.defaultSubtitleScale ?: 1.0f
        val initialSubPos = prefs?.defaultSubtitlePosY ?: 95

        val configDir = File(appContext.filesDir, "mpv").apply { mkdirs() }
        val instance = MPVLib.create(appContext) ?: run {
            _state.update { it.copy(errorMessage = "Failed to initialize libmpv core") }
            return
        }

        instance.setOptionString("config", "yes")
        instance.setOptionString("config-dir", configDir.absolutePath)
        instance.setOptionString("profile", "fast")
        instance.setOptionString("vo", "null")
        instance.setOptionString("gpu-context", "android")
        instance.setOptionString("opengl-es", "yes")
        instance.setOptionString("force-window", "yes")
        instance.setOptionString("hwdec", initialDecoder.mpvHwdec)
        instance.setOptionString("hwdec-codecs", "all")
        instance.setOptionString("vd-lavc-threads", "0")
        instance.setOptionString("tone-mapping", "auto")
        instance.setOptionString("hdr-compute-peak", "no")

        instance.setOptionString("ao", "audiotrack")
        instance.setOptionString("audio-pitch-correction", "yes")
        instance.setOptionString("volume-max", "200")
        instance.setOptionString("volume", "100")

        instance.setOptionString("sub-auto", "fuzzy")
        instance.setOptionString("sub-ass-override", "no")
        instance.setOptionString("sub-font", "sans-serif")
        instance.setOptionString("sub-font-size", "44")
        instance.setOptionString("sub-border-size", "2.4")
        instance.setOptionString("sub-shadow-offset", "0.8")
        instance.setOptionString("sub-scale", initialSubScale.toString())
        instance.setOptionString("sub-pos", initialSubPos.toString())
        instance.setOptionString("blend-subtitles", "no")

        instance.setOptionString("cache", "yes")
        instance.setOptionString("demuxer-max-bytes", "64MiB")
        instance.setOptionString("demuxer-max-back-bytes", "16MiB")
        instance.setOptionString("demuxer-seekable-cache", "yes")
        instance.setOptionString("network-timeout", "18")
        instance.setOptionString("keep-open", "yes")
        instance.setOptionString("idle", "yes")
        instance.setOptionString("save-position-on-quit", "no")
        instance.setOptionString("speed", initialSpeed.toString())
        instance.setOptionString("user-agent", "BitStream/1.1.0 Android")

        instance.init()
        instance.addObserver(this)
        instance.addLogObserver(this)

        instance.observeProperty("time-pos", MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("duration", MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("demuxer-cache-time", MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("pause", MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("paused-for-cache", MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("core-idle", MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("eof-reached", MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("seeking", MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("video-params/w", MpvFormat.MPV_FORMAT_INT64)
        instance.observeProperty("video-params/h", MpvFormat.MPV_FORMAT_INT64)
        instance.observeProperty("container-fps", MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("estimated-vf-fps", MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("video-codec", MpvFormat.MPV_FORMAT_STRING)
        instance.observeProperty("audio-codec-name", MpvFormat.MPV_FORMAT_STRING)
        instance.observeProperty("hwdec-current", MpvFormat.MPV_FORMAT_STRING)
        instance.observeProperty("video-bitrate", MpvFormat.MPV_FORMAT_INT64)
        instance.observeProperty("track-list/count", MpvFormat.MPV_FORMAT_INT64)
        instance.observeProperty("sid", MpvFormat.MPV_FORMAT_STRING)
        instance.observeProperty("secondary-sid", MpvFormat.MPV_FORMAT_STRING)
        instance.observeProperty("aid", MpvFormat.MPV_FORMAT_STRING)

        mpv = instance
        isInitialized.set(true)

        activeSurface?.let { surface ->
            if (surface.isValid) {
                instance.attachSurface(surface)
                instance.setPropertyString("vo", "gpu")
            }
        }

        _state.update {
            it.copy(
                isInitialized = true,
                decoderMode = initialDecoder,
                playbackSpeed = initialSpeed,
                subtitleScale = initialSubScale,
                subtitlePosY = initialSubPos,
                volume = readSystemVolumePercent(),
            )
        }
    }

    fun attachSurface(surface: Surface, width: Int = 0, height: Int = 0) {
        activeSurface = surface
        engineScope.launch {
            if (!isInitialized.get()) initInternal()
            val instance = mpv ?: return@launch
            if (!surface.isValid) return@launch
            instance.attachSurface(surface)
            if (width > 0 && height > 0) {
                instance.setPropertyString("android-surface-size", "${width}x${height}")
            }
            instance.setPropertyString("vo", "gpu")
        }
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        engineScope.launch {
            mpv?.setPropertyString("android-surface-size", "${width}x${height}")
        }
    }

    fun detachSurface() {
        activeSurface = null
        engineScope.launch {
            val instance = mpv ?: return@launch
            runCatching { instance.setPropertyString("vo", "null") }
            runCatching { instance.detachSurface() }
        }
    }

    fun playAudioQueue(entries: List<QueueEntry>, startIndex: Int, shuffle: Boolean = false) {
        if (entries.isEmpty()) return
        val ordered = if (shuffle) entries.shuffled() else entries
        val idx = if (shuffle) 0 else startIndex.coerceIn(0, ordered.lastIndex)
        audioQueue = ordered
        audioQueueIndex = idx
        val target = ordered[idx]
        PlaybackService.start(appContext)
        loadMedia(
            uriString = target.uri,
            title = target.title,
            subtitle = target.subtitle,
            isAudioOnly = true,
            forceFromStart = true,
        )
    }

    fun skipQueueNext(): Boolean {
        if (audioQueue.isEmpty()) return false
        val next = audioQueueIndex + 1
        if (next !in audioQueue.indices) return false
        audioQueueIndex = next
        val entry = audioQueue[next]
        loadMedia(
            uriString = entry.uri,
            title = entry.title,
            subtitle = entry.subtitle,
            isAudioOnly = _state.value.isAudioMode,
            forceFromStart = true,
        )
        return true
    }

    fun skipQueuePrevious(): Boolean {
        if (audioQueue.isEmpty()) return false
        if (_state.value.positionMs > 4_000L) {
            seekTo(0L, exact = true)
            return true
        }
        val prev = audioQueueIndex - 1
        if (prev !in audioQueue.indices) {
            seekTo(0L, exact = true)
            return true
        }
        audioQueueIndex = prev
        val entry = audioQueue[prev]
        loadMedia(
            uriString = entry.uri,
            title = entry.title,
            subtitle = entry.subtitle,
            isAudioOnly = _state.value.isAudioMode,
            forceFromStart = true,
        )
        return true
    }

    fun loadMedia(
        uriString: String,
        title: String,
        subtitle: String = "",
        folderPath: String = "",
        smbUsername: String = "",
        smbPassword: String = "",
        forceFromStart: Boolean = false,
        isAudioOnly: Boolean = false,
        isLiveStream: Boolean = false,
        separateAudioUrl: String? = null,
    ) {
        extractJob?.cancel()

        // Intercept raw YouTube URLs and resolve direct DASH/HLS/MP4 stream URLs first
        if (YouTubeStreamExtractor.isYouTubeUrl(uriString)) {
            _state.update {
                it.copy(
                    mediaUri = uriString,
                    mediaTitle = title.ifBlank { "YouTube" },
                    mediaSubtitle = subtitle,
                    hasMedia = true,
                    isAudioMode = isAudioOnly,
                    isResolvingStream = true,
                    resolvingMessage = "Resolving stream…",
                    isBuffering = true,
                    errorMessage = null,
                    isEnded = false,
                )
            }
            extractJob = ioScope.launch {
                when (val result = youtubeExtractor.extract(uriString)) {
                    is YouTubeExtractionResult.Success -> {
                        _state.update {
                            it.copy(
                                isResolvingStream = false,
                                resolvingMessage = null,
                                isLiveStream = result.isLive,
                            )
                        }
                        loadResolvedMedia(
                            recordUri = uriString,
                            playbackSource = result.videoUrl,
                            separateAudioUrl = result.separateAudioUrl,
                            title = if (title.isBlank() || title == "YouTube" || title == "Stream") result.title else title,
                            subtitle = if (result.isLive) "LIVE · YouTube" else "${result.resolutionLabel} · YouTube",
                            folderPath = folderPath,
                            smbUsername = "",
                            smbPassword = "",
                            forceFromStart = forceFromStart || result.isLive,
                            isAudioOnly = isAudioOnly,
                            isLiveStream = result.isLive,
                        )
                    }
                    is YouTubeExtractionResult.Error -> {
                        _state.update {
                            it.copy(
                                isResolvingStream = false,
                                resolvingMessage = null,
                                isBuffering = false,
                                errorMessage = result.message,
                            )
                        }
                    }
                }
            }
            return
        }

        _state.update { it.copy(isResolvingStream = false, resolvingMessage = null) }
        loadResolvedMedia(
            recordUri = uriString,
            playbackSource = uriString,
            separateAudioUrl = separateAudioUrl,
            title = title,
            subtitle = subtitle,
            folderPath = folderPath,
            smbUsername = smbUsername,
            smbPassword = smbPassword,
            forceFromStart = forceFromStart,
            isAudioOnly = isAudioOnly,
            isLiveStream = isLiveStream,
        )
    }

    private fun loadResolvedMedia(
        recordUri: String,
        playbackSource: String,
        separateAudioUrl: String?,
        title: String,
        subtitle: String,
        folderPath: String,
        smbUsername: String,
        smbPassword: String,
        forceFromStart: Boolean,
        isAudioOnly: Boolean,
        isLiveStream: Boolean,
    ) {
        engineScope.launch {
            if (!isInitialized.get()) initInternal()
            val instance = mpv ?: return@launch

            val prefs = runCatching { prefsRepo.preferences.first() }.getOrNull()
            autoFallbackEnabled = prefs?.autoDecoderFallback ?: true
            allowVolumeBoost = prefs?.allowVolumeBoost ?: true

            attemptedHwPlusFallback = false
            attemptedSwFallback = false
            currentFolderPath = folderPath
            pendingSeparateAudioUrl = separateAudioUrl

            val existing = if (!isLiveStream) runCatching { playbackDao.getByUri(recordUri) }.getOrNull() else null
            val resumeEnabled = prefs?.autoResumeEnabled ?: true
            pendingResumePositionMs = if (!forceFromStart && !isLiveStream && resumeEnabled && existing != null && !existing.isCompleted && existing.positionMs > 3_000L) {
                existing.positionMs
            } else {
                0L
            }

            val decoder = existing?.decoderMode?.let(DecoderMode::fromStored)
                ?: prefs?.defaultDecoder
                ?: DecoderMode.HW
            val speed = existing?.playbackSpeed ?: prefs?.defaultPlaybackSpeed ?: 1.0f
            val aspect = existing?.aspectMode?.let(AspectMode::fromStored) ?: AspectMode.FIT
            val subScale = existing?.subtitleScale ?: prefs?.defaultSubtitleScale ?: 1.0f
            val subPos = existing?.subtitlePosY ?: prefs?.defaultSubtitlePosY ?: 95
            val zoom = existing?.zoomScale ?: 1.0f
            val panX = existing?.panX ?: 0f
            val panY = existing?.panY ?: 0f
            val audioDelay = existing?.audioDelayMs ?: 0L
            val subDelay = existing?.subtitleDelayMs ?: 0L
            currentExternalSubUri = existing?.externalSubtitleUri

            closeActiveFd()
            val resolvedSource = resolvePlayableSource(playbackSource, smbUsername, smbPassword)

            instance.setPropertyString("hwdec", decoder.mpvHwdec)
            instance.setPropertyDouble("speed", speed.toDouble())
            instance.setPropertyDouble("sub-scale", subScale.toDouble())
            instance.setPropertyInt("sub-pos", subPos)
            instance.setPropertyDouble("audio-delay", audioDelay / 1000.0)
            instance.setPropertyDouble("sub-delay", subDelay / 1000.0)
            if (isAudioOnly) {
                instance.setPropertyString("vo", "null")
            } else if (activeSurface?.isValid == true) {
                instance.setPropertyString("vo", "gpu")
            }
            applyAspectAndZoomInternal(instance, aspect, zoom, panX, panY)

            _state.update {
                it.copy(
                    mediaUri = recordUri,
                    mediaTitle = title.ifBlank { deriveTitle(recordUri) },
                    mediaSubtitle = subtitle,
                    hasMedia = true,
                    isAudioMode = isAudioOnly,
                    isLiveStream = isLiveStream,
                    isBuffering = true,
                    isEnded = false,
                    errorMessage = null,
                    positionMs = pendingResumePositionMs,
                    durationMs = existing?.durationMs ?: 0L,
                    decoderMode = decoder,
                    playbackSpeed = speed,
                    aspectMode = aspect,
                    subtitleScale = subScale,
                    subtitlePosY = subPos,
                    zoomScale = zoom,
                    panX = panX,
                    panY = panY,
                    audioDelayMs = audioDelay,
                    subtitleDelayMs = subDelay,
                    audioTracks = emptyList(),
                    subtitleTracks = emptyList(),
                    activeAudioTrackId = -1,
                    activeSubtitleTrackId = -1,
                    activeSecondarySubtitleTrackId = -1,
                    queueIndex = audioQueueIndex,
                    queueSize = audioQueue.size,
                )
            }

            instance.setPropertyBoolean("pause", false)
            instance.command(arrayOf("loadfile", resolvedSource, "replace"))

            if (pendingResumePositionMs > 0L) {
                showBanner("Resuming from ${formatMs(pendingResumePositionMs)}")
            }

            startPeriodicProgressSaver()
        }
    }

    private fun resolvePlayableSource(uriString: String, smbUser: String, smbPass: String): String {
        val lower = uriString.lowercase()
        return when {
            lower.startsWith("smb://") -> {
                smbProxyServer.startForUrl(uriString, smbUser, smbPass)
            }
            lower.startsWith("dav://") -> {
                "http://" + uriString.substringAfter("dav://")
            }
            lower.startsWith("davs://") -> {
                "https://" + uriString.substringAfter("davs://")
            }
            lower.startsWith("content://") -> {
                val uri = Uri.parse(uriString)
                val directPath = queryFilesystemPath(uri)
                if (!directPath.isNullOrBlank() && File(directPath).canRead()) {
                    directPath
                } else {
                    val pfd = runCatching { appContext.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
                    if (pfd != null) {
                        activePfd = pfd
                        "fd://${pfd.fd}"
                    } else {
                        uriString
                    }
                }
            }
            else -> uriString
        }
    }

    private fun queryFilesystemPath(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(
            uri,
            arrayOf(MediaStore.Video.Media.DATA),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val col = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                if (col >= 0) cursor.getString(col) else null
            } else null
        }
    }.getOrNull()

    fun togglePlayPause() {
        engineScope.launch {
            val instance = mpv ?: return@launch
            if (_state.value.isEnded) {
                instance.command(arrayOf("seek", "0", "absolute", "exact"))
                instance.setPropertyBoolean("pause", false)
                _state.update { it.copy(isEnded = false) }
            } else {
                instance.command(arrayOf("cycle", "pause"))
            }
        }
    }

    fun pause() {
        engineScope.launch {
            mpv?.setPropertyBoolean("pause", true)
            persistCurrentState()
        }
    }

    fun resume() {
        engineScope.launch {
            mpv?.setPropertyBoolean("pause", false)
        }
    }

    fun seekTo(positionMs: Long, exact: Boolean = false) {
        val dur = _state.value.durationMs
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        _state.update { it.copy(positionMs = clamped, isEnded = false) }
        engineScope.launch {
            val sec = clamped / 1000.0
            val mode = if (exact) "absolute+exact" else "absolute+keyframes"
            mpv?.command(arrayOf("seek", sec.toString(), mode))
        }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs, exact = false)
    }

    fun setDecoderMode(mode: DecoderMode, banner: String? = "Decoder: ${mode.badge}") {
        _state.update { it.copy(decoderMode = mode) }
        engineScope.launch {
            val instance = mpv ?: return@launch
            val currentPosSec = (_state.value.positionMs / 1000.0).coerceAtLeast(0.0)
            instance.setPropertyString("hwdec", mode.mpvHwdec)
            if (_state.value.hasMedia && !_state.value.isLiveStream && currentPosSec > 0.1) {
                instance.command(arrayOf("seek", currentPosSec.toString(), "absolute+exact"))
            }
            banner?.let(::showBanner)
            persistCurrentState()
        }
    }

    fun cycleDecoderMode() {
        setDecoderMode(_state.value.decoderMode.next())
    }

    fun setPlaybackSpeed(speed: Float, showToast: Boolean = false) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        _state.update { it.copy(playbackSpeed = clamped) }
        engineScope.launch {
            mpv?.setPropertyDouble("speed", clamped.toDouble())
            if (showToast) showBanner("Speed: ${"%.2f".format(clamped)}×")
        }
    }

    fun setVolumePercent(percent: Int) {
        val maxLimit = if (allowVolumeBoost) 200 else 100
        val clamped = percent.coerceIn(0, maxLimit)
        val maxStreamVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

        if (clamped <= 100) {
            val targetStream = ((clamped / 100f) * maxStreamVol).roundToInt().coerceIn(0, maxStreamVol)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStream, 0)
            engineScope.launch { mpv?.setPropertyDouble("volume", 100.0) }
        } else {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxStreamVol, 0)
            engineScope.launch { mpv?.setPropertyDouble("volume", clamped.toDouble()) }
        }
        _state.update { it.copy(volume = clamped) }
    }

    fun syncSystemVolume() {
        if (_state.value.volume <= 100) {
            _state.update { it.copy(volume = readSystemVolumePercent()) }
        }
    }

    private fun readSystemVolumePercent(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur.toFloat() / max.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun selectAudioTrack(trackId: Int) {
        engineScope.launch {
            val instance = mpv ?: return@launch
            instance.setPropertyString("aid", if (trackId < 0) "no" else trackId.toString())
            _state.update { it.copy(activeAudioTrackId = trackId) }
            persistCurrentState()
        }
    }

    fun selectSubtitleTrack(trackId: Int) {
        engineScope.launch {
            val instance = mpv ?: return@launch
            instance.setPropertyString("sid", if (trackId < 0) "no" else trackId.toString())
            _state.update { it.copy(activeSubtitleTrackId = trackId) }
            persistCurrentState()
        }
    }

    fun selectSecondarySubtitleTrack(trackId: Int) {
        engineScope.launch {
            val instance = mpv ?: return@launch
            instance.setPropertyString("secondary-sid", if (trackId < 0) "no" else trackId.toString())
            _state.update { it.copy(activeSecondarySubtitleTrackId = trackId) }
            persistCurrentState()
        }
    }

    fun addExternalSubtitle(uriString: String, displayName: String) {
        ioScope.launch {
            val subDir = File(appContext.cacheDir, "subtitles").apply { mkdirs() }
            subDir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(12)?.forEach { it.delete() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "external.srt" }
            val target = File(subDir, "${System.currentTimeMillis()}_$safeName")

            val copied = runCatching {
                val uri = Uri.parse(uriString)
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } != null
            }.getOrDefault(false)

            if (copied) {
                currentExternalSubUri = target.absolutePath
                engineScope.launch {
                    val instance = mpv ?: return@launch
                    instance.command(arrayOf("sub-add", target.absolutePath, "select"))
                    delay(150)
                    refreshTracks(instance)
                    showBanner("Loaded subtitle: $displayName")
                    persistCurrentState()
                }
            } else {
                showBanner("Could not load subtitle file")
            }
        }
    }

    fun setAudioDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-10_000L, 10_000L)
        _state.update { it.copy(audioDelayMs = clamped) }
        engineScope.launch { mpv?.setPropertyDouble("audio-delay", clamped / 1000.0) }
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-30_000L, 30_000L)
        _state.update { it.copy(subtitleDelayMs = clamped) }
        engineScope.launch { mpv?.setPropertyDouble("sub-delay", clamped / 1000.0) }
    }

    fun setSubtitleScale(scale: Float) {
        val clamped = scale.coerceIn(0.4f, 3.0f)
        _state.update { it.copy(subtitleScale = clamped) }
        engineScope.launch { mpv?.setPropertyDouble("sub-scale", clamped.toDouble()) }
    }

    fun setSubtitlePosY(posY: Int) {
        val clamped = posY.coerceIn(10, 100)
        _state.update { it.copy(subtitlePosY = clamped) }
        engineScope.launch { mpv?.setPropertyInt("sub-pos", clamped) }
    }

    fun jumpSubtitleLine(forward: Boolean) {
        engineScope.launch {
            val instance = mpv ?: return@launch
            if (_state.value.activeSubtitleTrackId < 0) {
                showBanner("No subtitle track active")
                return@launch
            }
            instance.command(arrayOf("sub-seek", if (forward) "1" else "-1"))
            showBanner(if (forward) "Next subtitle line ›" else "‹ Previous subtitle line")
        }
    }

    fun setAspectMode(mode: AspectMode) {
        _state.update { it.copy(aspectMode = mode, zoomScale = 1.0f, panX = 0f, panY = 0f) }
        engineScope.launch {
            val instance = mpv ?: return@launch
            applyAspectAndZoomInternal(instance, mode, 1.0f, 0f, 0f)
            showBanner("Aspect: ${mode.label}")
        }
    }

    fun cycleAspectMode() {
        setAspectMode(_state.value.aspectMode.next())
    }

    fun setZoomAndPan(zoomScale: Float, panX: Float, panY: Float) {
        val z = zoomScale.coerceIn(0.5f, 4.0f)
        val px = panX.coerceIn(-1.0f, 1.0f)
        val py = panY.coerceIn(-1.0f, 1.0f)
        _state.update { it.copy(zoomScale = z, panX = px, panY = py) }
        engineScope.launch {
            val instance = mpv ?: return@launch
            instance.setPropertyDouble("video-zoom", ln(z.toDouble()) / ln(2.0))
            instance.setPropertyDouble("video-pan-x", px.toDouble())
            instance.setPropertyDouble("video-pan-y", py.toDouble())
        }
    }

    fun resetZoomAndPan() {
        setZoomAndPan(1.0f, 0f, 0f)
        showBanner("Zoom reset (100%)")
    }

    private fun applyAspectAndZoomInternal(
        instance: MPVLib,
        aspect: AspectMode,
        zoom: Float,
        panX: Float,
        panY: Float,
    ) {
        when (aspect) {
            AspectMode.FIT -> {
                instance.setPropertyString("video-aspect-override", "no")
                instance.setPropertyString("keepaspect", "yes")
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyString("video-unscaled", "no")
            }
            AspectMode.FILL -> {
                instance.setPropertyString("video-aspect-override", "no")
                instance.setPropertyString("keepaspect", "yes")
                instance.setPropertyDouble("panscan", 1.0)
                instance.setPropertyString("video-unscaled", "no")
            }
            AspectMode.STRETCH -> {
                instance.setPropertyString("video-aspect-override", "no")
                instance.setPropertyString("keepaspect", "no")
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyString("video-unscaled", "no")
            }
            AspectMode.RATIO_16_9 -> {
                instance.setPropertyString("video-aspect-override", "16:9")
                instance.setPropertyString("keepaspect", "yes")
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyString("video-unscaled", "no")
            }
            AspectMode.RATIO_4_3 -> {
                instance.setPropertyString("video-aspect-override", "4:3")
                instance.setPropertyString("keepaspect", "yes")
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyString("video-unscaled", "no")
            }
            AspectMode.RATIO_21_9 -> {
                instance.setPropertyString("video-aspect-override", "21:9")
                instance.setPropertyString("keepaspect", "yes")
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyString("video-unscaled", "no")
            }
            AspectMode.ORIGINAL -> {
                instance.setPropertyString("video-aspect-override", "no")
                instance.setPropertyString("keepaspect", "yes")
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyString("video-unscaled", "yes")
            }
        }
        val z = zoom.coerceIn(0.5f, 4.0f)
        instance.setPropertyDouble("video-zoom", ln(z.toDouble()) / ln(2.0))
        instance.setPropertyDouble("video-pan-x", panX.coerceIn(-1f, 1f).toDouble())
        instance.setPropertyDouble("video-pan-y", panY.coerceIn(-1f, 1f).toDouble())
    }

    fun showBanner(message: String, durationMs: Long = 1600L) {
        bannerClearJob?.cancel()
        _state.update { it.copy(statusBanner = message) }
        bannerClearJob = ioScope.launch {
            delay(durationMs)
            _state.update { if (it.statusBanner == message) it.copy(statusBanner = null) else it }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun startPeriodicProgressSaver() {
        progressSaveJob?.cancel()
        progressSaveJob = ioScope.launch {
            while (true) {
                delay(4_000L)
                if (_state.value.hasMedia && !_state.value.isEnded && !_state.value.isLiveStream) {
                    persistCurrentState()
                }
            }
        }
    }

    fun persistCurrentState() {
        val snapshot = _state.value
        if (!snapshot.hasMedia || snapshot.mediaUri.isBlank() || snapshot.isLiveStream) return
        ioScope.launch {
            val prev = runCatching { playbackDao.getByUri(snapshot.mediaUri) }.getOrNull()
            val completed = snapshot.isEnded || (snapshot.durationMs > 10_000L && snapshot.positionMs >= snapshot.durationMs - 5_000L)
            val record = PlaybackRecordEntity(
                uri = snapshot.mediaUri,
                title = snapshot.mediaTitle,
                folderPath = currentFolderPath.ifBlank { prev?.folderPath.orEmpty() },
                positionMs = if (completed) snapshot.durationMs else snapshot.positionMs,
                durationMs = snapshot.durationMs.coerceAtLeast(prev?.durationMs ?: 0L),
                lastPlayedAt = System.currentTimeMillis(),
                playCount = (prev?.playCount ?: 0) + if (prev == null) 1 else 0,
                decoderMode = snapshot.decoderMode.name,
                audioTrackId = snapshot.activeAudioTrackId,
                subtitleTrackId = snapshot.activeSubtitleTrackId,
                secondarySubtitleTrackId = snapshot.activeSecondarySubtitleTrackId,
                externalSubtitleUri = currentExternalSubUri ?: prev?.externalSubtitleUri,
                audioDelayMs = snapshot.audioDelayMs,
                subtitleDelayMs = snapshot.subtitleDelayMs,
                subtitleScale = snapshot.subtitleScale,
                subtitlePosY = snapshot.subtitlePosY,
                playbackSpeed = snapshot.playbackSpeed,
                aspectMode = snapshot.aspectMode.name,
                zoomScale = snapshot.zoomScale,
                panX = snapshot.panX,
                panY = snapshot.panY,
                isCompleted = completed,
            )
            runCatching { playbackDao.upsert(record) }
        }
    }

    private fun incrementPlayCountIfNeeded() {
        val uri = _state.value.mediaUri
        if (uri.isBlank() || _state.value.isLiveStream) return
        ioScope.launch {
            val prev = runCatching { playbackDao.getByUri(uri) }.getOrNull()
            if (prev != null) {
                runCatching {
                    playbackDao.upsert(
                        prev.copy(
                            lastPlayedAt = System.currentTimeMillis(),
                            playCount = prev.playCount + 1,
                        )
                    )
                }
            }
        }
    }

    fun stopPlayback() {
        extractJob?.cancel()
        persistCurrentState()
        progressSaveJob?.cancel()
        engineScope.launch {
            runCatching { mpv?.command(arrayOf("stop")) }
            closeActiveFd()
            smbProxyServer.stop()
            _state.update {
                it.copy(
                    hasMedia = false,
                    isPlaying = false,
                    isPaused = true,
                    isBuffering = false,
                    isResolvingStream = false,
                    resolvingMessage = null,
                    isEnded = false,
                    isAudioMode = false,
                    isLiveStream = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    audioTracks = emptyList(),
                    subtitleTracks = emptyList(),
                )
            }
        }
    }

    private fun closeActiveFd() {
        runCatching { activePfd?.close() }
        activePfd = null
    }

    private fun refreshTracks(instance: MPVLib) {
        val count = instance.getPropertyInt("track-list/count") ?: 0
        val audio = mutableListOf<TrackInfo>()
        val subs = mutableListOf<TrackInfo>()
        for (i in 0 until count) {
            val type = instance.getPropertyString("track-list/$i/type").orEmpty()
            val id = instance.getPropertyInt("track-list/$i/id") ?: continue
            val title = instance.getPropertyString("track-list/$i/title").orEmpty()
            val lang = instance.getPropertyString("track-list/$i/lang").orEmpty()
            val codec = instance.getPropertyString("track-list/$i/codec").orEmpty()
            val ext = instance.getPropertyBoolean("track-list/$i/external") ?: false
            val info = TrackInfo(id = id, type = type, title = title, language = lang, codec = codec, isExternal = ext)
            when (type) {
                "audio" -> audio += info
                "sub" -> subs += info
            }
        }
        val activeAid = instance.getPropertyString("aid")?.toIntOrNull() ?: -1
        val activeSid = instance.getPropertyString("sid")?.toIntOrNull() ?: -1
        val activeSecSid = instance.getPropertyString("secondary-sid")?.toIntOrNull() ?: -1
        _state.update {
            it.copy(
                audioTracks = audio,
                subtitleTracks = subs,
                activeAudioTrackId = activeAid,
                activeSubtitleTrackId = activeSid,
                activeSecondarySubtitleTrackId = activeSecSid,
            )
        }
    }

    private fun attemptAutoFallback(reason: String) {
        if (!autoFallbackEnabled) return
        val currentMode = _state.value.decoderMode
        when {
            currentMode == DecoderMode.HW && !attemptedHwPlusFallback -> {
                attemptedHwPlusFallback = true
                setDecoderMode(DecoderMode.HW_PLUS, "HW failed → Switched to HW+ ($reason)")
            }
            (currentMode == DecoderMode.HW || currentMode == DecoderMode.HW_PLUS) && !attemptedSwFallback -> {
                attemptedSwFallback = true
                setDecoderMode(DecoderMode.SW, "Switched to SW decoder ($reason)")
            }
        }
    }

    // ---- MPVLib.EventObserver ----

    override fun event(eventId: Int) {
        val instance = mpv ?: return
        when (eventId) {
            MpvEvent.MPV_EVENT_START_FILE -> {
                _state.update { it.copy(isBuffering = true, errorMessage = null, isEnded = false) }
            }
            MpvEvent.MPV_EVENT_FILE_LOADED -> {
                _state.update { it.copy(isBuffering = false, errorMessage = null) }
                engineScope.launch {
                    val sepAudio = pendingSeparateAudioUrl
                    if (!sepAudio.isNullOrBlank()) {
                        pendingSeparateAudioUrl = null
                        instance.command(arrayOf("audio-add", sepAudio, "select"))
                    }
                    refreshTracks(instance)
                    val savedExternal = currentExternalSubUri
                    if (!savedExternal.isNullOrBlank() && File(savedExternal).exists()) {
                        instance.command(arrayOf("sub-add", savedExternal, "select"))
                    }
                    val resume = pendingResumePositionMs
                    if (resume > 0L) {
                        pendingResumePositionMs = 0L
                        instance.command(arrayOf("seek", (resume / 1000.0).toString(), "absolute+keyframes"))
                    }
                    incrementPlayCountIfNeeded()
                }
            }
            MpvEvent.MPV_EVENT_VIDEO_RECONFIG -> {
                val w = instance.getPropertyInt("video-params/w") ?: 0
                val h = instance.getPropertyInt("video-params/h") ?: 0
                val fps = instance.getPropertyDouble("container-fps") ?: 0.0
                _state.update { it.copy(videoWidth = w, videoHeight = h, fps = fps) }
            }
            MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                _state.update { it.copy(isBuffering = false, isSeeking = false) }
            }
            MpvEvent.MPV_EVENT_END_FILE -> {
                val eof = instance.getPropertyBoolean("eof-reached") ?: false
                if (eof) {
                    if (_state.value.isAudioMode && skipQueueNext()) {
                        return
                    }
                    _state.update { it.copy(isEnded = true, isPlaying = false, isPaused = true) }
                    persistCurrentState()
                }
            }
        }
    }

    override fun eventProperty(property: String) {}

    override fun eventProperty(property: String, value: Long) {
        when (property) {
            "video-params/w" -> _state.update { it.copy(videoWidth = value.toInt()) }
            "video-params/h" -> _state.update { it.copy(videoHeight = value.toInt()) }
            "video-bitrate" -> _state.update { it.copy(bitrateKbps = value / 1000L) }
            "track-list/count" -> {
                val instance = mpv ?: return
                engineScope.launch { refreshTracks(instance) }
            }
        }
    }

    override fun eventProperty(property: String, value: Double) {
        when (property) {
            "time-pos" -> _state.update { it.copy(positionMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
            "duration" -> _state.update { it.copy(durationMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
            "demuxer-cache-time" -> _state.update { it.copy(bufferedMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
            "container-fps", "estimated-vf-fps" -> if (value > 0.0) _state.update { it.copy(fps = value) }
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        when (property) {
            "pause" -> _state.update { it.copy(isPaused = value, isPlaying = !value && !it.isEnded && it.hasMedia) }
            "paused-for-cache" -> _state.update { it.copy(isBuffering = value) }
            "seeking" -> _state.update { it.copy(isSeeking = value) }
            "eof-reached" -> if (value) {
                if (_state.value.isAudioMode && skipQueueNext()) {
                    return
                }
                _state.update { it.copy(isEnded = true, isPlaying = false, isPaused = true) }
                persistCurrentState()
            }
        }
    }

    override fun eventProperty(property: String, value: String) {
        when (property) {
            "video-codec" -> _state.update { it.copy(videoCodec = value) }
            "audio-codec-name" -> _state.update { it.copy(audioCodec = value) }
            "hwdec-current" -> _state.update { it.copy(hwdecCurrent = value) }
            "aid" -> _state.update { it.copy(activeAudioTrackId = value.toIntOrNull() ?: -1) }
            "sid" -> _state.update { it.copy(activeSubtitleTrackId = value.toIntOrNull() ?: -1) }
            "secondary-sid" -> _state.update { it.copy(activeSecondarySubtitleTrackId = value.toIntOrNull() ?: -1) }
        }
    }

    override fun logMessage(prefix: String, level: Int, text: String) {
        if (level <= MPVLib.MpvLogLevel.MPV_LOG_LEVEL_ERROR) {
            val lower = text.lowercase()
            when {
                lower.contains("mediacodec") || lower.contains("hwdec") || lower.contains("hardware decoding failed") -> {
                    attemptAutoFallback("codec unsupported")
                }
                lower.contains("failed to open") && _state.value.hasMedia && !_state.value.isPlaying -> {
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            errorMessage = if (it.isLiveStream) "Stream offline or unreachable. Tap retry or pick another channel." else text.trim().take(180),
                        )
                    }
                }
            }
        }
    }

    private fun deriveTitle(uriString: String): String {
        val last = uriString.substringAfterLast('/').substringBefore('?')
        return runCatching { Uri.decode(last) }.getOrDefault(last).ifBlank { "Stream" }
    }
}
