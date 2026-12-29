package app.veyra.player.engine

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import app.veyra.player.data.db.PlaybackDao
import app.veyra.player.data.db.PlaybackRecordEntity
import app.veyra.player.data.media.AudioLanguageResolver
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Bulletproof Single-Session Global Playback Engine for BitStream:
 * - Strict sessionGeneration + loadedFileGen + transitioningSession teardown guards so stale
 *   stop/pause/eof events from a previous file never pause, skip, or mute the new video.
 * - Synchronous bounded surfaceDetach (2s latch) + force-window=no before attach so Android
 *   never destroys an ANativeWindow underneath libmpv's active EGL/MediaCodec thread.
 * - Default vo=gpu-next (mpv 0.41 / libplacebo) with automatic fallback to vo=gpu and user
 *   selectable renderer, plus shader cache & fonts.conf generation.
 * - Guarded HW → HW+ → SW auto-fallback with 3.5s cooldown & non-persistent fallback so transient
 *   or burst MediaCodec errors can never cascade straight to SW or poison Room DB.
 */
class VeyraPlayerEngine(
    private val appContext: Context,
    private val playbackDao: PlaybackDao,
    private val prefsRepo: UserPreferencesRepository,
    private val smbProxyServer: SmbProxyServer,
    private val youtubeExtractor: YouTubeStreamExtractor,
) : MPVLib.EventObserver, MPVLib.LogObserver {

    private val engineDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, MPV_THREAD_NAME).apply { isDaemon = true }
    }.asCoroutineDispatcher()
    private val engineScope = CoroutineScope(SupervisorJob() + engineDispatcher)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile
    private var mpv: MPVLib? = null
    private val isInitialized = AtomicBoolean(false)
    private val sessionGeneration = AtomicLong(0L)
    @Volatile
    private var loadedFileGen = -1L
    @Volatile
    private var transitioningSession = false

    @Volatile
    private var activeSurface: Surface? = null
    @Volatile
    private var activeSurfaceWidth = 0
    @Volatile
    private var activeSurfaceHeight = 0
    // Only accessed on engineDispatcher to guarantee nativeAttach/Detach pairing
    private var attachedNativeSurface: Surface? = null
    private var voEnabled = false

    private var activePfd: ParcelFileDescriptor? = null

    private var bannerClearJob: Job? = null
    private var progressSaveJob: Job? = null
    private var extractJob: Job? = null
    private var autoFallbackEnabled = true
    private var allowVolumeBoost = true
    private val fallbackLock = Any()
    @Volatile
    private var activeVideoOutput = VideoOutputMode.GPU_NEXT
    @Volatile
    private var attemptedVoFallback = false
    @Volatile
    private var attemptedHwPlusFallback = false
    @Volatile
    private var attemptedSwFallback = false
    @Volatile
    private var lastFallbackAtMs = 0L
    @Volatile
    private var currentDecoderIsManual = false
    private var currentFolderPath = ""
    private var currentExternalSubUri: String? = null
    private var pendingSeparateAudioUrl: String? = null
    private var pendingResumePositionMs: Long = 0L
    private var savedAudioTrackOverride: Int = -1
    private var autoLanguageAppliedForSession = false
    private var preferredAudioLangPref = "auto"

    private var audioQueue: List<QueueEntry> = emptyList()
    private var audioQueueIndex: Int = -1
    @Volatile
    private var lastAutoAdvancedGen: Long = -1L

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
        preferredAudioLangPref = prefs?.preferredAudioLanguage ?: "auto"
        val initialDecoder = prefs?.defaultDecoder ?: DecoderMode.HW
        val initialVideoOutput = prefs?.videoOutputMode ?: VideoOutputMode.GPU_NEXT
        activeVideoOutput = initialVideoOutput
        val initialSpeed = prefs?.defaultPlaybackSpeed ?: 1.0f
        val initialSubScale = prefs?.defaultSubtitleScale ?: 1.0f
        val initialSubPos = prefs?.defaultSubtitlePosY ?: 95

        val configDir = File(appContext.filesDir, "mpv").apply { mkdirs() }
        val cacheDir = File(appContext.cacheDir, "mpv").apply { mkdirs() }
        ensureFontsConf(configDir)

        val instance = MPVLib.create(appContext) ?: run {
            _state.update { it.copy(errorMessage = "Failed to initialize libmpv core") }
            return
        }

        instance.setOptionString("config", "yes")
        instance.setOptionString("config-dir", configDir.absolutePath)
        instance.setOptionString("gpu-shader-cache-dir", cacheDir.absolutePath)
        instance.setOptionString("icc-cache-dir", cacheDir.absolutePath)
        instance.setOptionString("profile", "fast")
        instance.setOptionString("vo", "null")
        instance.setOptionString("gpu-context", "android")
        instance.setOptionString("opengl-es", "yes")
        // Never enable force-window before a valid Surface/wid is attached (mpv-android / findroid rule)
        instance.setOptionString("force-window", "no")
        instance.setOptionString("hwdec", initialDecoder.mpvHwdec)
        instance.setOptionString("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1")
        instance.setOptionString("vd-lavc-threads", "0")
        instance.setOptionString("tone-mapping", "auto")
        instance.setOptionString("hdr-compute-peak", "no")

        instance.setOptionString("ao", "audiotrack,opensles")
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

        // Generous cache defaults; per-source reconnect/probe tuning is applied in loadResolvedMedia()
        instance.setOptionString("cache", "yes")
        instance.setOptionString("cache-pause-initial", "no")
        instance.setOptionString("cache-pause", "yes")
        instance.setOptionString("cache-pause-wait", "1.0")
        instance.setOptionString("cache-secs", "12")
        instance.setOptionString("demuxer-readahead-secs", "12")
        instance.setOptionString("demuxer-max-bytes", "64MiB")
        instance.setOptionString("demuxer-max-back-bytes", "32MiB")
        instance.setOptionString("demuxer-seekable-cache", "yes")
        instance.setOptionString("stream-buffer-size", "512KiB")
        instance.setOptionString("network-timeout", "10")
        instance.setOptionString("keep-open", "no")
        instance.setOptionString("idle", "yes")
        instance.setOptionString("save-position-on-quit", "no")
        instance.setOptionString("speed", initialSpeed.toString())
        instance.setOptionString("user-agent", "BitStream/1.6.1 Android")

        instance.init()
        instance.addObserver(this)
        instance.addLogObserver(this)

        instance.observeProperty("time-pos", MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("duration", MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("demuxer-cache-time", MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("pause", MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("paused-for-cache", MpvFormat.MPV_FORMAT_FLAG)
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

        activeSurface?.let { s ->
            if (s.isValid && !_state.value.isAudioMode) {
                attachNativeSurfaceLocked(instance, s, activeSurfaceWidth, activeSurfaceHeight)
            }
        }

        _state.update {
            it.copy(
                isInitialized = true,
                decoderMode = initialDecoder,
                videoOutputMode = initialVideoOutput,
                playbackSpeed = initialSpeed,
                subtitleScale = initialSubScale,
                subtitlePosY = initialSubPos,
                volume = readSystemVolumePercent(),
            )
        }
    }

    private fun ensureFontsConf(configDir: File) {
        val configFile = File(configDir, "fonts.conf")
        if (configFile.exists()) return
        val fontCacheDir = File(appContext.cacheDir, "fontconfig").apply { mkdirs() }
        val xml = """
            <fontconfig>
                <dir>/system/fonts/</dir>
                <dir>/product/fonts/</dir>
                <cachedir>${fontCacheDir.absolutePath}</cachedir>
                <alias>
                    <family>serif</family>
                    <prefer><family>Noto Serif</family></prefer>
                </alias>
                <alias>
                    <family>sans-serif</family>
                    <prefer>
                        <family>Roboto</family>
                        <family>Noto Sans</family>
                    </prefer>
                </alias>
                <alias>
                    <family>monospace</family>
                    <prefer><family>Droid Sans Mono</family></prefer>
                </alias>
            </fontconfig>
        """.trimIndent()
        runCatching { configFile.writeText(xml) }
    }

    private fun attachNativeSurfaceLocked(instance: MPVLib, surface: Surface, width: Int, height: Int) {
        if (!surface.isValid) return
        // Avoid libmpv-android render.cpp GlobalRef overwrite/black-screen bug!
        if (attachedNativeSurface != null && attachedNativeSurface !== surface) {
            runCatching { instance.setPropertyString("vo", "null") }
            runCatching { instance.setPropertyString("force-window", "no") }
            runCatching { instance.detachSurface() }
            attachedNativeSurface = null
            voEnabled = false
        }
        if (attachedNativeSurface !== surface) {
            runCatching { instance.attachSurface(surface) }
            attachedNativeSurface = surface
            voEnabled = false
        }
        // Always push android-surface-size BEFORE binding force-window=yes and vo (prevents 0x0 viewport!)
        if (width > 0 && height > 0) {
            runCatching { instance.setPropertyString("android-surface-size", "${width}x${height}") }
        }
        if (!_state.value.isAudioMode) {
            val st = _state.value
            runCatching { instance.setPropertyString("force-window", "yes") }
            if (!voEnabled) {
                runCatching { instance.setPropertyString("vo", activeVideoOutput.voName) }
                runCatching { instance.setPropertyString("vid", "auto") }
                voEnabled = true
            }
            applyAspectAndZoomInternal(instance, st.aspectMode, st.zoomScale, st.panX, st.panY)
            // Only force a gentle keyframe redraw when re-attaching a paused mid-video session
            if (st.hasMedia && st.isPaused && st.videoWidth > 0 && st.positionMs > 0L && !st.isLiveStream) {
                runCatching { instance.command(arrayOf("seek", "0", "relative+keyframes")) }
            }
        }
    }

    fun attachSurface(surface: Surface, width: Int = 0, height: Int = 0) {
        activeSurface = surface
        if (width > 0 && height > 0) {
            activeSurfaceWidth = width
            activeSurfaceHeight = height
        }
        engineScope.launch {
            if (!isInitialized.get()) initInternal()
            val instance = mpv ?: return@launch
            attachNativeSurfaceLocked(instance, surface, activeSurfaceWidth, activeSurfaceHeight)
        }
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val sizeChanged = (width != activeSurfaceWidth || height != activeSurfaceHeight)
        activeSurfaceWidth = width
        activeSurfaceHeight = height
        engineScope.launch {
            val instance = mpv ?: return@launch
            if (!sizeChanged && voEnabled) return@launch
            runCatching { instance.setPropertyString("android-surface-size", "${width}x${height}") }
            val st = _state.value
            if (!st.isAudioMode && attachedNativeSurface != null) {
                if (!voEnabled) {
                    runCatching { instance.setPropertyString("force-window", "yes") }
                    runCatching { instance.setPropertyString("vo", activeVideoOutput.voName) }
                    runCatching { instance.setPropertyString("vid", "auto") }
                    voEnabled = true
                }
                applyAspectAndZoomInternal(instance, st.aspectMode, st.zoomScale, st.panX, st.panY)
                // Workaround for mpv-android #991: redraw ONLY when paused after initial frame,
                // never seek-flush during active playback or initial 4K load!
                if (sizeChanged && st.hasMedia && !st.isLiveStream && st.isPaused && st.videoWidth > 0 && st.positionMs > 0L) {
                    runCatching { instance.command(arrayOf("seek", "0", "relative+exact")) }
                }
            }
        }
    }

    fun detachSurface(surface: Surface? = null) {
        // Only clear activeSurface if it matches the detaching surface (prevents A killing B!)
        if (surface == null || activeSurface === surface) {
            activeSurface = null
        }
        val detachBlock: () -> Unit = {
            val instance = mpv
            val current = attachedNativeSurface
            if (instance != null && current != null && (surface == null || current === surface)) {
                runCatching { instance.setPropertyString("vo", "null") }
                runCatching { instance.setPropertyString("force-window", "no") }
                runCatching { instance.detachSurface() }
                attachedNativeSurface = null
                voEnabled = false
            }
        }
        if (Thread.currentThread().name == MPV_THREAD_NAME) {
            detachBlock()
            return
        }
        // Block boundedly (matching findroid) so Android does not destroy the ANativeWindow
        // while libmpv's EGL/MediaCodec thread is still rendering into it.
        val latch = CountDownLatch(1)
        engineScope.launch {
            try {
                detachBlock()
            } finally {
                latch.countDown()
            }
        }
        runCatching {
            if (!latch.await(SURFACE_DETACH_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                Log.w(LOG_TAG, "mpv did not detach surface within ${SURFACE_DETACH_TIMEOUT_MS}ms")
            }
        }
    }

    fun setAudioQueue(entries: List<QueueEntry>, startIndex: Int, shuffle: Boolean = false) =
        setPlaybackQueue(entries, startIndex, shuffle)

    fun setPlaybackQueue(entries: List<QueueEntry>, startIndex: Int, shuffle: Boolean = false) {
        val ordered = if (shuffle) entries.shuffled() else entries
        audioQueue = ordered
        audioQueueIndex = if (shuffle) 0 else startIndex.coerceIn(0, ordered.lastIndex.coerceAtLeast(0))
        _state.update { it.copy(queueIndex = audioQueueIndex, queueSize = audioQueue.size) }
    }

    fun skipQueueNext(autoAdvance: Boolean = false): Boolean {
        if (audioQueue.isEmpty()) return false
        val next = audioQueueIndex + 1
        if (next !in audioQueue.indices) return false
        audioQueueIndex = next
        val entry = audioQueue[next]
        loadMedia(
            uriString = entry.uri,
            title = entry.title,
            subtitle = entry.subtitle,
            folderPath = entry.folderPath,
            mediaType = entry.mediaType,
            isAudioOnly = entry.isAudioOnly,
            isLiveStream = entry.isLive,
            forceFromStart = autoAdvance || entry.isAudioOnly,
            keepQueue = true,
        )
        return true
    }

    fun skipQueuePrevious(): Boolean {
        if (audioQueue.isEmpty()) return false
        if (_state.value.positionMs > 4_000L && !_state.value.isLiveStream) {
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
            folderPath = entry.folderPath,
            mediaType = entry.mediaType,
            isAudioOnly = entry.isAudioOnly,
            isLiveStream = entry.isLive,
            forceFromStart = true,
            keepQueue = true,
        )
        return true
    }

    fun loadMedia(
        uriString: String,
        title: String,
        subtitle: String = "",
        artworkUrl: String? = null,
        folderPath: String = "",
        mediaType: String = "VIDEO",
        smbUsername: String = "",
        smbPassword: String = "",
        forceFromStart: Boolean = false,
        isAudioOnly: Boolean = false,
        isLiveStream: Boolean = false,
        keepQueue: Boolean = false,
        separateAudioUrl: String? = null,
    ) {
        val gen = sessionGeneration.incrementAndGet()
        transitioningSession = true
        loadedFileGen = -1L
        extractJob?.cancel()
        progressSaveJob?.cancel()
        pendingSeparateAudioUrl = null
        autoLanguageAppliedForSession = false
        if (!keepQueue) {
            audioQueue = emptyList()
            audioQueueIndex = -1
        }

        // Persist previous progress before hard-stopping
        persistCurrentState()
        PlaybackService.stop(appContext)

        // Hard-stop previous source cleanly on mpv thread without emitting a stale pause=true race
        engineScope.launch {
            val inst = mpv
            if (inst != null) {
                runCatching { inst.setPropertyBoolean("mute", true) }
                runCatching { inst.command(arrayOf("stop")) }
                runCatching { inst.command(arrayOf("playlist-clear")) }
            }
            closeActiveFd()
            smbProxyServer.stop()
        }

        val resolvedType = when {
            mediaType != "VIDEO" -> mediaType
            isAudioOnly -> "AUDIO"
            isLiveStream -> "TV"
            isAudioFilePath(uriString) || isAudioFilePath(title) -> "AUDIO"
            YouTubeStreamExtractor.isYouTubeUrl(uriString) || uriString.startsWith("http", true) || uriString.startsWith("rtsp", true) || uriString.startsWith("smb", true) -> "STREAM"
            else -> "VIDEO"
        }
        val effectiveAudioOnly = isAudioOnly || resolvedType == "AUDIO" || resolvedType == "RADIO"

        if (YouTubeStreamExtractor.isYouTubeUrl(uriString)) {
            _state.update {
                PlayerState(
                    isInitialized = it.isInitialized, volume = it.volume, decoderMode = it.decoderMode,
                    mediaUri = uriString, mediaTitle = title.ifBlank { "YouTube" }, mediaSubtitle = subtitle,
                    artworkUrl = artworkUrl, mediaType = "STREAM", hasMedia = true,
                    isAudioMode = effectiveAudioOnly, isResolvingStream = true,
                    resolvingMessage = "Resolving stream…", isBuffering = true,
                )
            }
            extractJob = ioScope.launch {
                when (val result = youtubeExtractor.extract(uriString)) {
                    is YouTubeExtractionResult.Success -> {
                        if (gen != sessionGeneration.get()) return@launch
                        loadResolvedMedia(
                            gen = gen, recordUri = uriString, playbackSource = result.videoUrl,
                            separateAudioUrl = result.separateAudioUrl, httpHeaders = result.headers,
                            title = if (title.isBlank() || title == "YouTube" || title == "Stream") result.title else title,
                            subtitle = if (result.isLive) "LIVE · YouTube" else "${result.resolutionLabel} · YouTube",
                            artworkUrl = result.thumbnailUrl ?: artworkUrl, folderPath = folderPath,
                            mediaType = "STREAM", smbUsername = "", smbPassword = "",
                            forceFromStart = forceFromStart || result.isLive,
                            isAudioOnly = effectiveAudioOnly, isLiveStream = result.isLive,
                        )
                    }
                    is YouTubeExtractionResult.Error -> {
                        if (gen != sessionGeneration.get()) return@launch
                        _state.update { it.copy(isResolvingStream = false, resolvingMessage = null, isBuffering = false, errorMessage = result.message) }
                    }
                }
            }
            return
        }

        loadResolvedMedia(
            gen = gen, recordUri = uriString, playbackSource = uriString,
            separateAudioUrl = separateAudioUrl, httpHeaders = emptyMap(),
            title = title, subtitle = subtitle, artworkUrl = artworkUrl, folderPath = folderPath,
            mediaType = resolvedType, smbUsername = smbUsername, smbPassword = smbPassword,
            forceFromStart = forceFromStart, isAudioOnly = effectiveAudioOnly, isLiveStream = isLiveStream,
        )
    }

    private fun loadResolvedMedia(
        gen: Long,
        recordUri: String,
        playbackSource: String,
        separateAudioUrl: String?,
        httpHeaders: Map<String, String>,
        title: String,
        subtitle: String,
        artworkUrl: String?,
        folderPath: String,
        mediaType: String,
        smbUsername: String,
        smbPassword: String,
        forceFromStart: Boolean,
        isAudioOnly: Boolean,
        isLiveStream: Boolean,
    ) {
        engineScope.launch {
            if (gen != sessionGeneration.get()) return@launch
            if (!isInitialized.get()) initInternal()
            val instance = mpv ?: return@launch
            if (gen != sessionGeneration.get()) return@launch

            // Fix #5 & mpv-android #991: wait up to 1.5s for valid SurfaceView & layout size before loadfile on video!
            if (!isAudioOnly && (attachedNativeSurface == null || activeSurfaceWidth <= 0 || activeSurfaceHeight <= 0)) {
                var waitedMs = 0
                while (waitedMs < 1500 && (activeSurface == null || activeSurfaceWidth <= 0 || activeSurfaceHeight <= 0) && gen == sessionGeneration.get()) {
                    delay(25)
                    waitedMs += 25
                }
                if (gen != sessionGeneration.get()) return@launch
                activeSurface?.let { s ->
                    if (s.isValid) attachNativeSurfaceLocked(instance, s, activeSurfaceWidth, activeSurfaceHeight)
                }
            }

            val prefs = runCatching { prefsRepo.preferences.first() }.getOrNull()
            autoFallbackEnabled = prefs?.autoDecoderFallback ?: true
            allowVolumeBoost = prefs?.allowVolumeBoost ?: true
            preferredAudioLangPref = prefs?.preferredAudioLanguage ?: "auto"
            val preferredVo = prefs?.videoOutputMode ?: VideoOutputMode.GPU_NEXT
            activeVideoOutput = preferredVo

            synchronized(fallbackLock) {
                attemptedVoFallback = false
                attemptedHwPlusFallback = false
                attemptedSwFallback = false
                lastFallbackAtMs = 0L
            }
            currentFolderPath = folderPath
            pendingSeparateAudioUrl = separateAudioUrl

            val existing = if (!isLiveStream) runCatching { playbackDao.getByUri(recordUri) }.getOrNull() else null
            val resumeEnabled = prefs?.autoResumeEnabled ?: true
            val rawResume = if (!forceFromStart && !isLiveStream && resumeEnabled && existing != null && !existing.isCompleted && existing.positionMs > 3_000L) {
                existing.positionMs
            } else {
                0L
            }
            pendingResumePositionMs = if (existing != null && existing.durationMs > 0L && rawResume >= existing.durationMs - 5_000L) {
                0L
            } else {
                rawResume
            }
            savedAudioTrackOverride = existing?.audioTrackId ?: -1

            // Only honor per-video decoderMode when manually chosen; ignore auto-fallback-poisoned SW rows!
            val manualDecoderSaved = existing?.decoderModeManual == true
            currentDecoderIsManual = manualDecoderSaved
            val decoder = if (manualDecoderSaved) {
                DecoderMode.fromStored(existing?.decoderMode)
            } else {
                prefs?.defaultDecoder ?: DecoderMode.HW
            }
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

            val isNetworkSource = resolvedSource.startsWith("http://", true) ||
                resolvedSource.startsWith("https://", true) ||
                resolvedSource.startsWith("rtsp://", true) ||
                resolvedSource.startsWith("rtsps://", true) ||
                resolvedSource.startsWith("rtmp://", true)
            val isLocalFileSource = !isNetworkSource

            // Tune per-media probe, cache & reconnect options cleanly (avoid stalling local 4K HDR MKVs)
            if (mediaType == "RADIO") {
                instance.setPropertyString("demuxer-lavf-probesize", "65536")
                instance.setPropertyString("demuxer-lavf-analyzeduration", "0.6")
                instance.setPropertyString("demuxer-max-bytes", "8MiB")
                instance.setPropertyString("cache-pause", "yes")
                instance.setPropertyString("demuxer-lavf-o", "reconnect=1,reconnect_streamed=1,reconnect_delay_max=3")
            } else if (isLiveStream || mediaType == "TV" || mediaType == "SPORT" || (mediaType == "STREAM" && isNetworkSource)) {
                instance.setPropertyString("demuxer-lavf-probesize", "262144")
                instance.setPropertyString("demuxer-lavf-analyzeduration", "1.2")
                instance.setPropertyString("demuxer-max-bytes", "24MiB")
                instance.setPropertyString("cache-pause", "yes")
                instance.setPropertyString("demuxer-lavf-o", "reconnect=1,reconnect_streamed=1,reconnect_delay_max=3")
            } else if (isLocalFileSource) {
                instance.setPropertyString("demuxer-lavf-probesize", "5000000")
                instance.setPropertyString("demuxer-lavf-analyzeduration", "5.0")
                instance.setPropertyString("demuxer-max-bytes", "64MiB")
                instance.setPropertyString("demuxer-max-back-bytes", "32MiB")
                instance.setPropertyString("cache-pause", "no")
                instance.setPropertyString("demuxer-lavf-o", "")
            } else {
                instance.setPropertyString("demuxer-lavf-probesize", "1048576")
                instance.setPropertyString("demuxer-lavf-analyzeduration", "2.0")
                instance.setPropertyString("demuxer-max-bytes", "64MiB")
                instance.setPropertyString("demuxer-max-back-bytes", "32MiB")
                instance.setPropertyString("cache-pause", "yes")
                instance.setPropertyString("demuxer-lavf-o", "")
            }

            instance.setPropertyString("user-agent", httpHeaders["User-Agent"] ?: "BitStream/1.6.1 Android")
            instance.setPropertyString("referrer", httpHeaders["Referer"].orEmpty())

            instance.setPropertyString("hwdec", decoder.mpvHwdec)
            instance.setPropertyString("video-rotate", "0")
            instance.setPropertyDouble("speed", speed.toDouble())
            instance.setPropertyDouble("sub-scale", subScale.toDouble())
            instance.setPropertyInt("sub-pos", subPos)
            instance.setPropertyDouble("audio-delay", audioDelay / 1000.0)
            instance.setPropertyDouble("sub-delay", subDelay / 1000.0)
            instance.setPropertyBoolean("mute", false)

            if (isAudioOnly) {
                instance.setPropertyString("vo", "null")
                instance.setPropertyString("force-window", "no")
                instance.setPropertyString("vid", "no")
                voEnabled = false
            } else {
                instance.setPropertyString("vid", "auto")
                if (attachedNativeSurface != null) {
                    instance.setPropertyString("force-window", "yes")
                    if (!voEnabled) {
                        instance.setPropertyString("vo", activeVideoOutput.voName)
                        voEnabled = true
                    }
                }
            }
            applyAspectAndZoomInternal(instance, aspect, zoom, panX, panY)

            _state.update {
                it.copy(
                    mediaUri = recordUri,
                    mediaTitle = title.ifBlank { deriveTitle(recordUri) },
                    mediaSubtitle = subtitle,
                    artworkUrl = artworkUrl,
                    mediaType = mediaType,
                    hasMedia = true,
                    isPlaying = true,
                    isPaused = false,
                    isAudioMode = isAudioOnly,
                    isLiveStream = isLiveStream,
                    isMuted = false,
                    isResolvingStream = false,
                    resolvingMessage = null,
                    isBuffering = true,
                    isEnded = false,
                    errorMessage = null,
                    positionMs = pendingResumePositionMs,
                    durationMs = existing?.durationMs ?: 0L,
                    bufferedMs = 0L,
                    videoWidth = 0,
                    videoHeight = 0,
                    fps = 0.0,
                    videoCodec = "",
                    audioCodec = "",
                    hwdecCurrent = "",
                    bitrateKbps = 0L,
                    decoderMode = decoder,
                    videoOutputMode = activeVideoOutput,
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

            if (gen != sessionGeneration.get()) return@launch
            loadedFileGen = gen
            transitioningSession = false
            instance.setPropertyBoolean("pause", false)
            instance.command(arrayOf("loadfile", resolvedSource, "replace"))
            _state.update { it.copy(isPlaying = !it.isEnded, isPaused = false) }
            persistCurrentState(forceRecord = true)

            if (pendingResumePositionMs > 0L) {
                showBanner("Resuming from ${formatMs(pendingResumePositionMs)}")
            }
            startPeriodicProgressSaver()
        }
    }

    private fun resolvePlayableSource(uriString: String, smbUser: String, smbPass: String): String {
        val lower = uriString.lowercase()
        return when {
            lower.startsWith("smb://") -> smbProxyServer.startForUrl(uriString, smbUser, smbPass)
            lower.startsWith("dav://") -> "http://" + uriString.substringAfter("dav://")
            lower.startsWith("davs://") -> "https://" + uriString.substringAfter("davs://")
            lower.startsWith("content://") -> {
                val uri = Uri.parse(uriString)
                val directPath = queryFilesystemPath(uri)
                if (!directPath.isNullOrBlank() && File(directPath).canRead()) directPath
                else {
                    val pfd = runCatching { appContext.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
                    if (pfd != null) { activePfd = pfd; "fd://${pfd.fd}" } else uriString
                }
            }
            else -> uriString
        }
    }

    private fun queryFilesystemPath(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    fun togglePlayPause() {
        engineScope.launch {
            val instance = mpv ?: return@launch
            if (_state.value.isEnded) {
                instance.command(arrayOf("seek", "0", "absolute", "exact"))
                instance.setPropertyBoolean("pause", false)
                _state.update { it.copy(isEnded = false, isPaused = false, isPlaying = true) }
            } else {
                val curPaused = instance.getPropertyBoolean("pause") ?: _state.value.isPaused
                val nextPaused = !curPaused
                instance.setPropertyBoolean("pause", nextPaused)
                _state.update { it.copy(isPaused = nextPaused, isPlaying = !nextPaused && !it.isEnded && it.hasMedia) }
            }
        }
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        _state.update { it.copy(isMuted = next) }
        engineScope.launch { mpv?.setPropertyBoolean("mute", next) }
    }

    fun pause() {
        _state.update { it.copy(isPaused = true, isPlaying = false) }
        engineScope.launch {
            mpv?.setPropertyBoolean("pause", true)
            persistCurrentState()
        }
    }

    fun resume() {
        _state.update { if (it.hasMedia && !it.isEnded) it.copy(isPaused = false, isPlaying = true) else it }
        engineScope.launch { mpv?.setPropertyBoolean("pause", false) }
    }

    fun seekTo(positionMs: Long, exact: Boolean = false) {
        val dur = _state.value.durationMs
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        _state.update { it.copy(positionMs = clamped, isEnded = false) }
        engineScope.launch {
            val mode = if (exact) "absolute+exact" else "absolute+keyframes"
            mpv?.command(arrayOf("seek", (clamped / 1000.0).toString(), mode))
        }
    }

    fun seekBy(deltaMs: Long) = seekTo(_state.value.positionMs + deltaMs, exact = false)

    fun setDecoderMode(
        mode: DecoderMode,
        banner: String? = "Decoder: ${mode.badge}",
        persist: Boolean = true,
        manual: Boolean = true,
    ) {
        currentDecoderIsManual = manual
        _state.update { it.copy(decoderMode = mode) }
        engineScope.launch {
            val instance = mpv ?: return@launch
            val currentPosSec = (_state.value.positionMs / 1000.0).coerceAtLeast(0.0)
            instance.setPropertyString("hwdec", mode.mpvHwdec)
            if (_state.value.hasMedia && !_state.value.isLiveStream && currentPosSec > 0.1) {
                // Use keyframe seek instead of exact seek to avoid multi-second 4K HEVC SW stalls
                instance.command(arrayOf("seek", currentPosSec.toString(), "absolute+keyframes"))
            }
            banner?.let(::showBanner)
            if (persist) persistCurrentState()
        }
    }

    fun setVideoOutputMode(
        mode: VideoOutputMode,
        banner: String? = "Renderer: ${mode.label}",
        persist: Boolean = true,
    ) {
        activeVideoOutput = mode
        _state.update { it.copy(videoOutputMode = mode) }
        if (persist) {
            ioScope.launch { prefsRepo.setVideoOutputMode(mode) }
        }
        engineScope.launch {
            val instance = mpv ?: return@launch
            val st = _state.value
            if (!st.isAudioMode && attachedNativeSurface != null) {
                runCatching { instance.setPropertyString("force-window", "yes") }
                runCatching { instance.setPropertyString("vo", mode.voName) }
                voEnabled = true
                applyAspectAndZoomInternal(instance, st.aspectMode, st.zoomScale, st.panX, st.panY)
                if (st.hasMedia && !st.isLiveStream && st.positionMs > 0L) {
                    runCatching { instance.command(arrayOf("seek", "0", "relative+keyframes")) }
                }
            }
            banner?.let(::showBanner)
        }
    }

    fun cycleDecoderMode() = setDecoderMode(_state.value.decoderMode.next())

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
        _state.update { it.copy(volume = clamped, isMuted = clamped == 0) }
    }

    fun syncSystemVolume() {
        if (_state.value.volume <= 100) _state.update { it.copy(volume = readSystemVolumePercent()) }
    }

    private fun readSystemVolumePercent(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur.toFloat() / max.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun selectAudioTrack(trackId: Int) {
        savedAudioTrackOverride = trackId
        autoLanguageAppliedForSession = true
        engineScope.launch {
            mpv?.setPropertyString("aid", if (trackId < 0) "no" else trackId.toString())
            _state.update { it.copy(activeAudioTrackId = trackId) }
            persistCurrentState()
        }
    }

    fun selectSubtitleTrack(trackId: Int) {
        engineScope.launch {
            mpv?.setPropertyString("sid", if (trackId < 0) "no" else trackId.toString())
            _state.update { it.copy(activeSubtitleTrackId = trackId) }
            persistCurrentState()
        }
    }

    fun selectSecondarySubtitleTrack(trackId: Int) {
        engineScope.launch {
            mpv?.setPropertyString("secondary-sid", if (trackId < 0) "no" else trackId.toString())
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
                appContext.contentResolver.openInputStream(Uri.parse(uriString))?.use { inp ->
                    target.outputStream().use { out -> inp.copyTo(out) }
                } != null
            }.getOrDefault(false)
            if (copied) {
                currentExternalSubUri = target.absolutePath
                engineScope.launch {
                    val inst = mpv ?: return@launch
                    inst.command(arrayOf("sub-add", target.absolutePath, "select"))
                    delay(150)
                    refreshTracks(inst)
                    showBanner("Loaded subtitle: $displayName")
                    persistCurrentState()
                }
            } else showBanner("Could not load subtitle file")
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
            val inst = mpv ?: return@launch
            if (_state.value.activeSubtitleTrackId < 0) { showBanner("No subtitle track active"); return@launch }
            inst.command(arrayOf("sub-seek", if (forward) "1" else "-1"))
            showBanner(if (forward) "Next subtitle line ›" else "‹ Previous subtitle line")
        }
    }

    fun setAspectMode(mode: AspectMode) {
        _state.update { it.copy(aspectMode = mode, zoomScale = 1.0f, panX = 0f, panY = 0f) }
        engineScope.launch {
            val inst = mpv ?: return@launch
            applyAspectAndZoomInternal(inst, mode, 1.0f, 0f, 0f)
            showBanner("Aspect: ${mode.label}")
        }
    }

    fun cycleAspectMode() = setAspectMode(_state.value.aspectMode.next())

    fun setZoomAndPan(zoomScale: Float, panX: Float, panY: Float) {
        val z = zoomScale.coerceIn(0.5f, 4.0f)
        val px = panX.coerceIn(-1.0f, 1.0f)
        val py = panY.coerceIn(-1.0f, 1.0f)
        _state.update { it.copy(zoomScale = z, panX = px, panY = py) }
        engineScope.launch {
            mpv?.setPropertyDouble("video-zoom", ln(z.toDouble()) / ln(2.0))
            mpv?.setPropertyDouble("video-pan-x", px.toDouble())
            mpv?.setPropertyDouble("video-pan-y", py.toDouble())
        }
    }

    fun resetZoomAndPan() { setZoomAndPan(1.0f, 0f, 0f); showBanner("Zoom reset (100%)") }

    private fun applyAspectAndZoomInternal(instance: MPVLib, aspect: AspectMode, zoom: Float, panX: Float, panY: Float) {
        when (aspect) {
            AspectMode.FIT -> { instance.setPropertyString("video-aspect-override", "no"); instance.setPropertyString("keepaspect", "yes"); instance.setPropertyDouble("panscan", 0.0); instance.setPropertyString("video-unscaled", "no") }
            AspectMode.FILL -> { instance.setPropertyString("video-aspect-override", "no"); instance.setPropertyString("keepaspect", "yes"); instance.setPropertyDouble("panscan", 1.0); instance.setPropertyString("video-unscaled", "no") }
            AspectMode.STRETCH -> { instance.setPropertyString("video-aspect-override", "no"); instance.setPropertyString("keepaspect", "no"); instance.setPropertyDouble("panscan", 0.0); instance.setPropertyString("video-unscaled", "no") }
            AspectMode.RATIO_16_9 -> { instance.setPropertyString("video-aspect-override", "16:9"); instance.setPropertyString("keepaspect", "yes"); instance.setPropertyDouble("panscan", 0.0); instance.setPropertyString("video-unscaled", "no") }
            AspectMode.RATIO_4_3 -> { instance.setPropertyString("video-aspect-override", "4:3"); instance.setPropertyString("keepaspect", "yes"); instance.setPropertyDouble("panscan", 0.0); instance.setPropertyString("video-unscaled", "no") }
            AspectMode.RATIO_21_9 -> { instance.setPropertyString("video-aspect-override", "21:9"); instance.setPropertyString("keepaspect", "yes"); instance.setPropertyDouble("panscan", 0.0); instance.setPropertyString("video-unscaled", "no") }
            AspectMode.ORIGINAL -> { instance.setPropertyString("video-aspect-override", "no"); instance.setPropertyString("keepaspect", "yes"); instance.setPropertyDouble("panscan", 0.0); instance.setPropertyString("video-unscaled", "yes") }
        }
        instance.setPropertyDouble("video-zoom", ln(zoom.coerceIn(0.5f, 4.0f).toDouble()) / ln(2.0))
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

    private fun startPeriodicProgressSaver() {
        progressSaveJob?.cancel()
        progressSaveJob = ioScope.launch {
            while (true) {
                delay(4_000L)
                if (_state.value.hasMedia && !_state.value.isEnded && !_state.value.isLiveStream) persistCurrentState()
            }
        }
    }

    fun persistCurrentState(forceRecord: Boolean = false) {
        val snapshot = _state.value
        if (!snapshot.hasMedia || snapshot.mediaUri.isBlank()) return
        if (snapshot.isLiveStream && !forceRecord) return
        ioScope.launch {
            val prev = runCatching { playbackDao.getByUri(snapshot.mediaUri) }.getOrNull()
            val completed = !snapshot.isLiveStream && (snapshot.isEnded || (snapshot.durationMs > 10_000L && snapshot.positionMs >= snapshot.durationMs - 5_000L))
            val record = PlaybackRecordEntity(
                uri = snapshot.mediaUri, title = snapshot.mediaTitle,
                folderPath = currentFolderPath.ifBlank { prev?.folderPath.orEmpty() },
                positionMs = if (snapshot.isLiveStream) 0L else if (completed) snapshot.durationMs else snapshot.positionMs,
                durationMs = if (snapshot.isLiveStream) 0L else snapshot.durationMs.coerceAtLeast(prev?.durationMs ?: 0L),
                lastPlayedAt = System.currentTimeMillis(),
                playCount = (prev?.playCount ?: 0) + if (forceRecord || prev == null) 1 else 0,
                decoderMode = snapshot.decoderMode.name,
                decoderModeManual = currentDecoderIsManual,
                audioTrackId = snapshot.activeAudioTrackId, subtitleTrackId = snapshot.activeSubtitleTrackId,
                secondarySubtitleTrackId = snapshot.activeSecondarySubtitleTrackId,
                externalSubtitleUri = currentExternalSubUri ?: prev?.externalSubtitleUri,
                audioDelayMs = snapshot.audioDelayMs, subtitleDelayMs = snapshot.subtitleDelayMs,
                subtitleScale = snapshot.subtitleScale, subtitlePosY = snapshot.subtitlePosY,
                playbackSpeed = snapshot.playbackSpeed, aspectMode = snapshot.aspectMode.name,
                zoomScale = snapshot.zoomScale, panX = snapshot.panX, panY = snapshot.panY,
                isCompleted = completed, mediaType = snapshot.mediaType,
                subtitle = snapshot.mediaSubtitle, isLive = snapshot.isLiveStream,
            )
            runCatching { playbackDao.upsert(record) }
        }
    }

    /**
     * Complete audio/video teardown: pauses, mutes, stops, clears playlist, closes FD/SMB,
     * drops foreground service & resets UI state immediately.
     */
    fun stopPlayback() {
        sessionGeneration.incrementAndGet()
        transitioningSession = true
        loadedFileGen = -1L
        extractJob?.cancel()
        progressSaveJob?.cancel()
        pendingSeparateAudioUrl = null
        persistCurrentState()
        audioQueue = emptyList()
        audioQueueIndex = -1
        PlaybackService.stop(appContext)
        engineScope.launch {
            val inst = mpv
            if (inst != null) {
                runCatching { inst.setPropertyBoolean("pause", true) }
                runCatching { inst.setPropertyBoolean("mute", true) }
                runCatching { inst.command(arrayOf("stop")) }
                runCatching { inst.command(arrayOf("playlist-clear")) }
                runCatching { inst.setPropertyString("vo", "null") }
                runCatching { inst.setPropertyString("force-window", "no") }
                voEnabled = false
            }
            closeActiveFd()
            smbProxyServer.stop()
        }
        _state.update {
            it.copy(
                hasMedia = false, isPlaying = false, isPaused = true, isBuffering = false,
                isResolvingStream = false, resolvingMessage = null, isEnded = false,
                isAudioMode = false, isLiveStream = false, isMuted = false,
                positionMs = 0L, durationMs = 0L, bufferedMs = 0L,
                videoWidth = 0, videoHeight = 0,
                audioTracks = emptyList(), subtitleTracks = emptyList(),
                queueIndex = -1, queueSize = 0, errorMessage = null,
            )
        }
    }

    private fun closeActiveFd() {
        runCatching { activePfd?.close() }
        activePfd = null
    }

    private fun refreshTracks(instance: MPVLib, applyAutoLanguage: Boolean = false) {
        val count = instance.getPropertyInt("track-list/count") ?: 0
        val audio = mutableListOf<TrackInfo>()
        val subs = mutableListOf<TrackInfo>()
        for (i in 0 until count) {
            val type = instance.getPropertyString("track-list/$i/type").orEmpty()
            val id = instance.getPropertyInt("track-list/$i/id") ?: continue
            val info = TrackInfo(
                id = id, type = type,
                title = instance.getPropertyString("track-list/$i/title").orEmpty(),
                language = instance.getPropertyString("track-list/$i/lang").orEmpty(),
                codec = instance.getPropertyString("track-list/$i/codec").orEmpty(),
                isExternal = instance.getPropertyBoolean("track-list/$i/external") ?: false,
            )
            when (type) { "audio" -> audio += info; "sub" -> subs += info }
        }
        var activeAid = instance.getPropertyString("aid")?.toIntOrNull() ?: -1
        val activeSid = instance.getPropertyString("sid")?.toIntOrNull() ?: -1
        val activeSecSid = instance.getPropertyString("secondary-sid")?.toIntOrNull() ?: -1

        if (applyAutoLanguage && !autoLanguageAppliedForSession && savedAudioTrackOverride < 0 && audio.size >= 2) {
            val best = AudioLanguageResolver.pickBestTrack(audio, preferredAudioLangPref)
            if (best != null && best.id != activeAid) {
                autoLanguageAppliedForSession = true
                activeAid = best.id
                instance.setPropertyString("aid", best.id.toString())
                showBanner("Audio: ${best.title.ifBlank { best.language.uppercase() }} (auto)")
            }
        }
        _state.update {
            it.copy(audioTracks = audio, subtitleTracks = subs, activeAudioTrackId = activeAid, activeSubtitleTrackId = activeSid, activeSecondarySubtitleTrackId = activeSecSid)
        }
    }

    private fun attemptAutoFallback(reason: String) {
        if (!autoFallbackEnabled || _state.value.isAudioMode) return
        if (transitioningSession || loadedFileGen != sessionGeneration.get()) return
        val now = System.currentTimeMillis()
        val nextMode: DecoderMode?
        val banner: String?
        synchronized(fallbackLock) {
            // Prevent a burst of log lines from the same failure cascading HW → HW+ → SW instantaneously!
            if (now - lastFallbackAtMs < FALLBACK_COOLDOWN_MS) return
            val currentMode = _state.value.decoderMode
            when {
                currentMode == DecoderMode.HW && !attemptedHwPlusFallback -> {
                    attemptedHwPlusFallback = true
                    lastFallbackAtMs = now
                    nextMode = DecoderMode.HW_PLUS
                    banner = "HW failed → Switched to HW+ ($reason)"
                }
                (currentMode == DecoderMode.HW || currentMode == DecoderMode.HW_PLUS) && !attemptedSwFallback -> {
                    attemptedSwFallback = true
                    lastFallbackAtMs = now
                    nextMode = DecoderMode.SW
                    banner = "Switched to SW decoder ($reason)"
                }
                else -> {
                    nextMode = null
                    banner = null
                }
            }
        }
        if (nextMode != null) {
            // Never persist auto-fallback mode so reopening retries HW cleanly
            setDecoderMode(nextMode, banner, persist = false, manual = false)
        }
    }

    private fun attemptVoFallback(reason: String) {
        if (_state.value.isAudioMode) return
        val shouldFallback = synchronized(fallbackLock) {
            if (activeVideoOutput == VideoOutputMode.GPU_NEXT && !attemptedVoFallback) {
                attemptedVoFallback = true
                true
            } else {
                false
            }
        }
        if (shouldFallback) {
            Log.w(LOG_TAG, "Falling back from gpu-next to gpu ($reason)")
            setVideoOutputMode(VideoOutputMode.GPU, "Switched renderer to GPU ($reason)", persist = false)
        }
    }

    override fun event(eventId: Int) {
        val instance = mpv ?: return
        val eventGen = sessionGeneration.get()
        val isCurrentLoaded = (eventGen == loadedFileGen && !transitioningSession)
        when (eventId) {
            MpvEvent.MPV_EVENT_START_FILE -> {
                if (isCurrentLoaded) {
                    _state.update { it.copy(isBuffering = true, errorMessage = null, isEnded = false) }
                }
            }
            MpvEvent.MPV_EVENT_FILE_LOADED -> {
                if (!isCurrentLoaded) return
                val actualPaused = runCatching { instance.getPropertyBoolean("pause") }.getOrNull() ?: false
                _state.update {
                    it.copy(
                        isBuffering = false,
                        errorMessage = null,
                        isPaused = actualPaused,
                        isPlaying = !actualPaused && !it.isEnded && it.hasMedia,
                    )
                }
                engineScope.launch {
                    if (eventGen != loadedFileGen || transitioningSession) return@launch
                    val sepAudio = pendingSeparateAudioUrl
                    if (!sepAudio.isNullOrBlank()) {
                        pendingSeparateAudioUrl = null
                        instance.command(arrayOf("audio-add", sepAudio, "select"))
                    }
                    // Ensure video output & exact Surface size stay bound after file load
                    if (!_state.value.isAudioMode && attachedNativeSurface != null) {
                        if (activeSurfaceWidth > 0 && activeSurfaceHeight > 0) {
                            runCatching { instance.setPropertyString("android-surface-size", "${activeSurfaceWidth}x${activeSurfaceHeight}") }
                        }
                        if (!voEnabled) {
                            runCatching { instance.setPropertyString("force-window", "yes") }
                            runCatching { instance.setPropertyString("vo", activeVideoOutput.voName) }
                            runCatching { instance.setPropertyString("vid", "auto") }
                            voEnabled = true
                        }
                        val st = _state.value
                        applyAspectAndZoomInternal(instance, st.aspectMode, st.zoomScale, st.panX, st.panY)
                    }
                    refreshTracks(instance, applyAutoLanguage = true)
                    val savedExternal = currentExternalSubUri
                    if (!savedExternal.isNullOrBlank() && File(savedExternal).exists()) {
                        instance.command(arrayOf("sub-add", savedExternal, "select"))
                    }
                    val resume = pendingResumePositionMs
                    if (resume > 0L) {
                        pendingResumePositionMs = 0L
                        instance.command(arrayOf("seek", (resume / 1000.0).toString(), "absolute+keyframes"))
                    }
                    val syncedPaused = runCatching { instance.getPropertyBoolean("pause") }.getOrNull() ?: false
                    _state.update { it.copy(isPaused = syncedPaused, isPlaying = !syncedPaused && !it.isEnded && it.hasMedia) }
                }
            }
            MpvEvent.MPV_EVENT_VIDEO_RECONFIG -> {
                if (!isCurrentLoaded) return
                engineScope.launch {
                    if (eventGen != loadedFileGen || transitioningSession) return@launch
                    val w = runCatching { instance.getPropertyInt("video-params/w") }.getOrNull() ?: 0
                    val h = runCatching { instance.getPropertyInt("video-params/h") }.getOrNull() ?: 0
                    val fps = runCatching { instance.getPropertyDouble("container-fps") }.getOrNull() ?: 0.0
                    if (!_state.value.isAudioMode && activeSurfaceWidth > 0 && activeSurfaceHeight > 0) {
                        runCatching { instance.setPropertyString("android-surface-size", "${activeSurfaceWidth}x${activeSurfaceHeight}") }
                        val st = _state.value
                        applyAspectAndZoomInternal(instance, st.aspectMode, st.zoomScale, st.panX, st.panY)
                    }
                    _state.update { it.copy(videoWidth = w, videoHeight = h, fps = fps) }
                }
            }
            MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                if (!isCurrentLoaded) return
                val actualPaused = runCatching { instance.getPropertyBoolean("pause") }.getOrNull() ?: false
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isSeeking = false,
                        isPaused = actualPaused,
                        isPlaying = !actualPaused && !it.isEnded && it.hasMedia,
                    )
                }
            }
            MpvEvent.MPV_EVENT_END_FILE -> {
                if (isCurrentLoaded && _state.value.hasMedia && lastAutoAdvancedGen != eventGen) {
                    val st = _state.value
                    val eof = runCatching { instance.getPropertyBoolean("eof-reached") }.getOrNull() ?: false
                    val nearEnd = st.durationMs > 0L && st.positionMs >= st.durationMs - 2_000L
                    if (!st.isLiveStream && (eof || nearEnd)) {
                        lastAutoAdvancedGen = eventGen
                        persistCurrentState()
                        engineScope.launch {
                            if (eventGen == loadedFileGen && !skipQueueNext(autoAdvance = true)) {
                                _state.update { it.copy(isEnded = true, isPlaying = false, isPaused = true) }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String) {}
    override fun eventProperty(property: String, value: Long) {
        if (transitioningSession || loadedFileGen != sessionGeneration.get()) return
        when (property) {
            "video-params/w" -> _state.update { it.copy(videoWidth = value.toInt()) }
            "video-params/h" -> _state.update { it.copy(videoHeight = value.toInt()) }
            "video-bitrate" -> _state.update { it.copy(bitrateKbps = value / 1000L) }
            "track-list/count" -> { val inst = mpv ?: return; engineScope.launch { refreshTracks(inst, false) } }
        }
    }
    override fun eventProperty(property: String, value: Double) {
        if (transitioningSession || loadedFileGen != sessionGeneration.get()) return
        when (property) {
            "time-pos" -> {
                val posMs = (value * 1000.0).toLong().coerceAtLeast(0L)
                _state.update { it.copy(positionMs = posMs) }
            }
            "duration" -> _state.update { it.copy(durationMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
            "demuxer-cache-time" -> _state.update { it.copy(bufferedMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
            "container-fps", "estimated-vf-fps" -> if (value > 0.0) _state.update { it.copy(fps = value) }
        }
    }
    override fun eventProperty(property: String, value: Boolean) {
        val eventGen = sessionGeneration.get()
        if (transitioningSession || loadedFileGen != eventGen) return
        when (property) {
            "pause" -> _state.update { it.copy(isPaused = value, isPlaying = !value && !it.isEnded && it.hasMedia) }
            "paused-for-cache" -> _state.update { it.copy(isBuffering = value) }
            "seeking" -> _state.update { it.copy(isSeeking = value) }
            "eof-reached" -> {
                if (value && _state.value.hasMedia && lastAutoAdvancedGen != eventGen) {
                    val st = _state.value
                    lastAutoAdvancedGen = eventGen
                    if (!st.isLiveStream) {
                        persistCurrentState()
                        engineScope.launch {
                            if (eventGen == loadedFileGen && !skipQueueNext(autoAdvance = true)) {
                                _state.update { it.copy(isEnded = true, isPlaying = false, isPaused = true) }
                            }
                        }
                    } else {
                        _state.update { it.copy(isEnded = true, isPlaying = false, isPaused = true) }
                    }
                }
            }
        }
    }
    override fun eventProperty(property: String, value: String) {
        if (transitioningSession || loadedFileGen != sessionGeneration.get()) return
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
        val clean = text.trim()
        if (level <= MPVLib.MpvLogLevel.MPV_LOG_LEVEL_WARN && clean.isNotEmpty()) {
            if (level <= MPVLib.MpvLogLevel.MPV_LOG_LEVEL_ERROR) {
                Log.e(LOG_TAG, "[$prefix] $clean")
            } else {
                Log.w(LOG_TAG, "[$prefix] $clean")
            }
        }
        if (level <= MPVLib.MpvLogLevel.MPV_LOG_LEVEL_ERROR) {
            val lower = clean.lowercase()
            val isActiveSession = !transitioningSession && loadedFileGen == sessionGeneration.get()
            when {
                isActiveSession && isFatalVoError(lower) -> attemptVoFallback("renderer error")
                isActiveSession && isFatalHwdecError(lower) -> attemptAutoFallback("codec unsupported")
                isActiveSession && lower.contains("failed to open") && _state.value.hasMedia && !_state.value.isPlaying -> {
                    _state.update { it.copy(isBuffering = false, errorMessage = if (it.isLiveStream) "Stream offline or unreachable. Tap retry or pick another channel." else clean.take(180)) }
                }
            }
        }
    }

    private fun isFatalHwdecError(lower: String): Boolean {
        return lower.contains("hardware decoding failed") ||
            lower.contains("failed to initialize hardware decoder") ||
            lower.contains("error configuring mediacodec") ||
            lower.contains("mediacodec") && (lower.contains("failed") || lower.contains("error") || lower.contains("unsupported") || lower.contains("could not")) ||
            lower.contains("hwdec") && (lower.contains("failed") || lower.contains("error") || lower.contains("unsupported"))
    }

    private fun isFatalVoError(lower: String): Boolean {
        return lower.contains("error opening/initializing the selected video_out") ||
            lower.contains("could not initialize libplacebo") ||
            lower.contains("error initializing gpu-next") ||
            (lower.contains("egl") && (lower.contains("failed to create") || lower.contains("egl_bad_")))
    }

    private fun isAudioFilePath(str: String): Boolean {
        val ext = str.substringBefore('?').substringAfterLast('.', "").lowercase()
        return ext in setOf("mp3", "m4a", "flac", "wav", "ogg", "opus", "aac", "wma", "alac", "mka")
    }

    private fun deriveTitle(uriString: String): String {
        val last = uriString.substringAfterLast('/').substringBefore('?')
        return runCatching { Uri.decode(last) }.getOrDefault(last).ifBlank { "Stream" }
    }

    companion object {
        private const val LOG_TAG = "BitStreamMpv"
        private const val MPV_THREAD_NAME = "BitStreamMpvThread"
        private const val SURFACE_DETACH_TIMEOUT_MS = 2_000L
        private const val FALLBACK_COOLDOWN_MS = 3_500L
    }
}
