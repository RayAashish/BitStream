package app.veyra.player.ui.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import app.veyra.player.R
import app.veyra.player.data.model.ScreenOrientationMode
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.engine.AspectMode
import app.veyra.player.engine.DecoderMode
import app.veyra.player.engine.PlaybackService
import app.veyra.player.engine.PlayerState
import app.veyra.player.engine.QueueEntry
import app.veyra.player.engine.VeyraPlayerEngine
import app.veyra.player.ui.settings.SettingsActivity
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.ui.theme.VeyraTheme
import app.veyra.player.util.formatMs
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

private enum class PlayerSheetType { NONE, AUDIO, SUBTITLES, SPEED, INFO }

class PlayerActivity : ComponentActivity() {

    private val engine: VeyraPlayerEngine by inject()
    private val prefsRepo: UserPreferencesRepository by inject()

    private var inPipMode by mutableStateOf(false)
    private var backgroundAudioHandedOff = false
    private var navigatingToSettings = false
    private var latestBgAudioEnabled = false
    private var playlistUris: ArrayList<String> = arrayListOf()
    private var playlistTitles: ArrayList<String> = arrayListOf()
    private var currentIndex: Int = -1
    private var currentBrightness by mutableFloatStateOf(-1f)
    private var currentOrientationMode by mutableStateOf(ScreenOrientationMode.AUTO_ROTATION)

    private val subtitlePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryDisplayName(uri) ?: "external.srt"
            engine.addExternalSubtitle(uri.toString(), name)
        }
    }

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                PIP_ACTION_PLAY_PAUSE -> engine.togglePlayPause()
                PIP_ACTION_REWIND -> engine.seekBy(-10_000L)
                PIP_ACTION_FORWARD -> engine.seekBy(10_000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureImmersiveWindow()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        ContextCompat.registerReceiver(
            this,
            pipReceiver,
            IntentFilter().apply {
                addAction(PIP_ACTION_PLAY_PAUSE)
                addAction(PIP_ACTION_REWIND)
                addAction(PIP_ACTION_FORWARD)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        engine.ensureInitialized()
        lifecycleScope.launch {
            val prefs = prefsRepo.preferences.first()
            latestBgAudioEnabled = prefs.backgroundAudioEnabled
            currentOrientationMode = prefs.playerOrientationMode
            applyOrientation(prefs.playerOrientationMode, engine.state.value.videoWidth, engine.state.value.videoHeight)
            if (prefs.rememberBrightness && prefs.lastBrightness in 0.01f..1f) {
                applyBrightness(prefs.lastBrightness)
            }
        }

        handleLaunchIntent(intent)

        setContent {
            val prefs by prefsRepo.preferences.collectAsState(initial = UserPreferences())
            val state by engine.state.collectAsState()
            val scope = rememberCoroutineScope()

            LaunchedEffect(prefs.backgroundAudioEnabled) { latestBgAudioEnabled = prefs.backgroundAudioEnabled }
            LaunchedEffect(prefs.playerOrientationMode, state.videoWidth, state.videoHeight) {
                currentOrientationMode = prefs.playerOrientationMode
                if (!state.isAudioMode) applyOrientation(prefs.playerOrientationMode, state.videoWidth, state.videoHeight)
            }
            LaunchedEffect(state.isPlaying, state.videoWidth, state.videoHeight) {
                updatePipParams(state)
            }

            // Explicit back handling enforcing strict audio isolation
            BackHandler { handleExitPlayer() }

            VeyraTheme(pureBlack = true, forceDark = true) {
                PlayerScreen(
                    state = state,
                    prefs = prefs,
                    inPipMode = inPipMode,
                    currentBrightness = currentBrightness,
                    hasPrev = currentIndex > 0 || state.queueIndex > 0,
                    hasNext = (currentIndex >= 0 && currentIndex < playlistUris.lastIndex) || (state.queueSize > 0 && state.queueIndex < state.queueSize - 1),
                    onBack = ::handleExitPlayer,
                    onOpenSettings = {
                        navigatingToSettings = true
                        startActivity(Intent(this, SettingsActivity::class.java))
                    },
                    onSelectOrientation = { mode ->
                        scope.launch { prefsRepo.setPlayerOrientationMode(mode) }
                        applyOrientation(mode, state.videoWidth, state.videoHeight)
                        engine.showBanner("Orientation: ${mode.label}")
                    },
                    onToggleBgAudio = {
                        val next = !prefs.backgroundAudioEnabled
                        scope.launch { prefsRepo.setBackgroundAudioEnabled(next) }
                        engine.showBanner(if (next) "Background audio enabled" else "Background audio disabled")
                    },
                    onPrev = {
                        if (state.isAudioMode && engine.skipQueuePrevious()) return@PlayerScreen
                        playPlaylistIndex(currentIndex - 1)
                    },
                    onNext = {
                        if (state.isAudioMode && engine.skipQueueNext()) return@PlayerScreen
                        playPlaylistIndex(currentIndex + 1)
                    },
                    onTogglePlay = engine::togglePlayPause,
                    onSeekBy = engine::seekBy,
                    onSeekTo = engine::seekTo,
                    onCycleDecoder = engine::cycleDecoderMode,
                    onSelectDecoder = { engine.setDecoderMode(it) },
                    onSelectAspect = engine::setAspectMode,
                    onResetZoom = engine::resetZoomAndPan,
                    onRetryCurrent = { handleLaunchIntent(intent) },
                    onBrightnessChange = ::applyBrightness,
                    onVolumeChange = engine::setVolumePercent,
                    onZoomPanChange = engine::setZoomAndPan,
                    onSpeedChange = { speed, toast -> engine.setPlaybackSpeed(speed, toast) },
                    onSelectAudio = engine::selectAudioTrack,
                    onToggleMute = engine::toggleMute,
                    onAudioDelayChange = engine::setAudioDelayMs,
                    onSelectSub = engine::selectSubtitleTrack,
                    onSelectSecondarySub = engine::selectSecondarySubtitleTrack,
                    onSubDelayChange = engine::setSubtitleDelayMs,
                    onSubScaleChange = engine::setSubtitleScale,
                    onSubPosChange = engine::setSubtitlePosY,
                    onJumpSubLine = engine::jumpSubtitleLine,
                    onPickExternalSub = { subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream")) },
                    onEnterPip = ::enterPipSafely,
                    onEnterBackgroundAudio = {
                        if (prefs.backgroundAudioEnabled) {
                            backgroundAudioHandedOff = true
                            PlaybackService.start(this)
                            moveTaskToBack(true)
                        } else {
                            scope.launch { prefsRepo.setBackgroundAudioEnabled(true) }
                            engine.showBanner("Background audio enabled — tap again to minimize")
                        }
                    },
                    onAttachSurface = engine::attachSurface,
                    onSurfaceChanged = engine::onSurfaceChanged,
                    onDetachSurface = engine::detachSurface,
                )
            }
        }
    }

    /**
     * Strict Audio Isolation on Back (#4):
     * - Live TV & Sports channels OR when Background Audio is OFF -> ALWAYS stop & release immediately!
     * - Background Audio ON (Audio / Radio / Video) -> start foreground MediaSession service so
     *   Home shows the persistent floating mini-player bar with swipe-down-to-stop & Close (X).
     */
    private fun handleExitPlayer() {
        val st = engine.state.value
        val isLiveBroadcast = st.mediaType == "TV" || st.mediaType == "SPORT"
        if (!latestBgAudioEnabled || isLiveBroadcast || !st.isPlaying) {
            backgroundAudioHandedOff = false
            engine.stopPlayback()
        } else {
            backgroundAudioHandedOff = true
            PlaybackService.start(this)
        }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        intent ?: return
        backgroundAudioHandedOff = false

        val uriStr = intent.getStringExtra(EXTRA_URI) ?: intent.dataString ?: return
        // Reopening the exact active track from the floating mini-player keeps it playing uninterrupted
        val cur = engine.state.value
        if (cur.hasMedia && cur.mediaUri == uriStr && cur.isPlaying && !intent.getBooleanExtra(EXTRA_FROM_START, false)) {
            return
        }

        val title = intent.getStringExtra(EXTRA_TITLE)
            ?: intent.data?.let(::queryDisplayName)
            ?: Uri.decode(uriStr.substringAfterLast('/').substringBefore('?'))
        val subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty()
        val artworkUrl = intent.getStringExtra(EXTRA_ARTWORK_URL)
        val folderPath = intent.getStringExtra(EXTRA_FOLDER_PATH).orEmpty()
        val mediaType = intent.getStringExtra(EXTRA_MEDIA_TYPE) ?: "VIDEO"
        val isAudioOnly = intent.getBooleanExtra(EXTRA_IS_AUDIO_ONLY, false) || mediaType == "AUDIO" || mediaType == "RADIO"
        val isLive = intent.getBooleanExtra(EXTRA_IS_LIVE, false) || mediaType == "TV" || mediaType == "RADIO"
        val smbUser = intent.getStringExtra(EXTRA_SMB_USER).orEmpty()
        val smbPass = intent.getStringExtra(EXTRA_SMB_PASS).orEmpty()
        val fromStart = intent.getBooleanExtra(EXTRA_FROM_START, false)

        playlistUris = intent.getStringArrayListExtra(EXTRA_PLAYLIST_URIS) ?: arrayListOf()
        playlistTitles = intent.getStringArrayListExtra(EXTRA_PLAYLIST_TITLES) ?: arrayListOf()
        currentIndex = playlistUris.indexOf(uriStr)

        if (isAudioOnly && playlistUris.isNotEmpty()) {
            val entries = playlistUris.mapIndexed { idx, u ->
                QueueEntry(uri = u, title = playlistTitles.getOrElse(idx) { title }, subtitle = subtitle, mediaType = mediaType, isLive = isLive)
            }
            engine.setAudioQueue(entries, currentIndex.coerceAtLeast(0), shuffle = false)
        }

        engine.loadMedia(
            uriString = uriStr,
            title = title,
            subtitle = subtitle,
            artworkUrl = artworkUrl,
            folderPath = folderPath,
            mediaType = mediaType,
            smbUsername = smbUser,
            smbPassword = smbPass,
            forceFromStart = fromStart,
            isAudioOnly = isAudioOnly,
            isLiveStream = isLive,
            keepQueue = isAudioOnly && playlistUris.isNotEmpty(),
        )
    }

    private fun playPlaylistIndex(index: Int) {
        if (index !in playlistUris.indices) return
        currentIndex = index
        engine.loadMedia(uriString = playlistUris[index], title = playlistTitles.getOrElse(index) { "Media" })
    }

    private fun applyOrientation(mode: ScreenOrientationMode, videoW: Int, videoH: Int) {
        requestedOrientation = when (mode) {
            ScreenOrientationMode.AUTO_ROTATION -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            ScreenOrientationMode.VIDEO_ORIENTATION -> {
                if (videoW > 0 && videoH > 0) {
                    if (videoW >= videoH) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                }
            }
            ScreenOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            ScreenOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            ScreenOrientationMode.REVERSE_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
            ScreenOrientationMode.REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            ScreenOrientationMode.SYSTEM_DEFAULT -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun applyBrightness(value: Float) {
        val clamped = value.coerceIn(0.01f, 1.0f)
        currentBrightness = clamped
        window.attributes = window.attributes.apply { screenBrightness = clamped }
        lifecycleScope.launch {
            if (prefsRepo.preferences.first().rememberBrightness) prefsRepo.setLastBrightness(clamped)
        }
    }

    private fun configureImmersiveWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun buildPipParams(state: PlayerState): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        if (state.videoWidth > 0 && state.videoHeight > 0) {
            val ratio = (state.videoWidth.toFloat() / state.videoHeight.toFloat()).coerceIn(0.45f, 2.35f)
            builder.setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
        } else {
            builder.setAspectRatio(Rational(16, 9))
        }
        builder.setActions(
            listOf(
                RemoteAction(Icon.createWithResource(this, android.R.drawable.ic_media_rew), getString(R.string.pip_rewind), getString(R.string.pip_rewind), PendingIntent.getBroadcast(this, 1, Intent(PIP_ACTION_REWIND).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)),
                RemoteAction(Icon.createWithResource(this, if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play), getString(if (state.isPlaying) R.string.pip_pause else R.string.pip_play), getString(if (state.isPlaying) R.string.pip_pause else R.string.pip_play), PendingIntent.getBroadcast(this, 2, Intent(PIP_ACTION_PLAY_PAUSE).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)),
                RemoteAction(Icon.createWithResource(this, android.R.drawable.ic_media_ff), getString(R.string.pip_forward), getString(R.string.pip_forward), PendingIntent.getBroadcast(this, 3, Intent(PIP_ACTION_FORWARD).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)),
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setAutoEnterEnabled(state.isPlaying && !state.isAudioMode)
        return builder.build()
    }

    private fun updatePipParams(state: PlayerState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            runCatching { setPictureInPictureParams(buildPipParams(state)) }
        }
    }

    private fun enterPipSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) runCatching { enterPictureInPictureMode(buildPipParams(engine.state.value)) }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S &&
            engine.state.value.isPlaying && !engine.state.value.isAudioMode && !backgroundAudioHandedOff
        ) enterPipSafely()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
        if (!isInPictureInPictureMode) configureImmersiveWindow()
    }

    override fun onResume() {
        super.onResume()
        backgroundAudioHandedOff = false
        navigatingToSettings = false
        engine.syncSystemVolume()
        configureImmersiveWindow()
    }

    override fun onPause() {
        super.onPause()
        engine.persistCurrentState()
        val st = engine.state.value
        val isLiveBroadcast = st.mediaType == "TV" || st.mediaType == "SPORT"
        if (!isInPictureInPictureMode && !backgroundAudioHandedOff && !navigatingToSettings && (!latestBgAudioEnabled || isLiveBroadcast)) {
            engine.pause()
        }
    }

    override fun onStop() {
        super.onStop()
        val st = engine.state.value
        val isLiveBroadcast = st.mediaType == "TV" || st.mediaType == "SPORT"
        if (!isInPictureInPictureMode && !isChangingConfigurations && !navigatingToSettings && !backgroundAudioHandedOff &&
            (!latestBgAudioEnabled || isLiveBroadcast)
        ) {
            // Hard stop so audio never lingers invisibly when leaving via Home/Recents/gestures
            engine.stopPlayback()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipReceiver) }
        if (isFinishing) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val st = engine.state.value
            val isLiveBroadcast = st.mediaType == "TV" || st.mediaType == "SPORT"
            if (!backgroundAudioHandedOff || !latestBgAudioEnabled || isLiveBroadcast) {
                engine.stopPlayback()
            }
        }
        super.onDestroy()
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    companion object {
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_ARTWORK_URL = "extra_artwork_url"
        const val EXTRA_FOLDER_PATH = "extra_folder_path"
        const val EXTRA_MEDIA_TYPE = "extra_media_type"
        const val EXTRA_IS_AUDIO_ONLY = "extra_is_audio_only"
        const val EXTRA_FROM_START = "extra_from_start"
        const val EXTRA_IS_LIVE = "extra_is_live"
        const val EXTRA_SMB_USER = "extra_smb_user"
        const val EXTRA_SMB_PASS = "extra_smb_pass"
        const val EXTRA_PLAYLIST_URIS = "extra_playlist_uris"
        const val EXTRA_PLAYLIST_TITLES = "extra_playlist_titles"

        private const val PIP_ACTION_PLAY_PAUSE = "app.veyra.player.pip.PLAY_PAUSE"
        private const val PIP_ACTION_REWIND = "app.veyra.player.pip.REWIND"
        private const val PIP_ACTION_FORWARD = "app.veyra.player.pip.FORWARD"

        fun createIntent(
            context: Context,
            uri: String,
            title: String,
            subtitle: String = "",
            artworkUrl: String? = null,
            folderPath: String = "",
            mediaType: String = "VIDEO",
            isAudioOnly: Boolean = false,
            isLive: Boolean = false,
            forceFromStart: Boolean = false,
            smbUser: String = "",
            smbPass: String = "",
            playlistUris: ArrayList<String> = arrayListOf(),
            playlistTitles: ArrayList<String> = arrayListOf(),
        ): Intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_URI, uri)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            artworkUrl?.let { putExtra(EXTRA_ARTWORK_URL, it) }
            putExtra(EXTRA_FOLDER_PATH, folderPath)
            putExtra(EXTRA_MEDIA_TYPE, mediaType)
            putExtra(EXTRA_IS_AUDIO_ONLY, isAudioOnly)
            putExtra(EXTRA_IS_LIVE, isLive)
            putExtra(EXTRA_FROM_START, forceFromStart)
            putExtra(EXTRA_SMB_USER, smbUser)
            putExtra(EXTRA_SMB_PASS, smbPass)
            if (playlistUris.isNotEmpty()) {
                putStringArrayListExtra(EXTRA_PLAYLIST_URIS, playlistUris)
                putStringArrayListExtra(EXTRA_PLAYLIST_TITLES, playlistTitles)
            }
        }
    }
}

@Composable
private fun PlayerScreen(
    state: PlayerState,
    prefs: UserPreferences,
    inPipMode: Boolean,
    currentBrightness: Float,
    hasPrev: Boolean,
    hasNext: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectOrientation: (ScreenOrientationMode) -> Unit,
    onToggleBgAudio: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long, Boolean) -> Unit,
    onCycleDecoder: () -> Unit,
    onSelectDecoder: (DecoderMode) -> Unit,
    onSelectAspect: (AspectMode) -> Unit,
    onResetZoom: () -> Unit,
    onRetryCurrent: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onZoomPanChange: (Float, Float, Float) -> Unit,
    onSpeedChange: (Float, Boolean) -> Unit,
    onSelectAudio: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onAudioDelayChange: (Long) -> Unit,
    onSelectSub: (Int) -> Unit,
    onSelectSecondarySub: (Int) -> Unit,
    onSubDelayChange: (Long) -> Unit,
    onSubScaleChange: (Float) -> Unit,
    onSubPosChange: (Int) -> Unit,
    onJumpSubLine: (Boolean) -> Unit,
    onPickExternalSub: () -> Unit,
    onEnterPip: () -> Unit,
    onEnterBackgroundAudio: () -> Unit,
    onAttachSurface: (android.view.Surface, Int, Int) -> Unit,
    onSurfaceChanged: (Int, Int) -> Unit,
    onDetachSurface: (android.view.Surface) -> Unit,
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var controlsVisible by remember { mutableStateOf(true) }
    var showAspectBar by remember { mutableStateOf(false) } // Hidden by default per user screenshot!
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockPill by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showOrientationDialog by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(PlayerSheetType.NONE) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragFraction by remember { mutableFloatStateOf(0f) }

    val rootView = LocalView.current
    DisposableEffect(rootView, inPipMode) {
        val listener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !inPipMode) {
                val density = v.resources.displayMetrics.density
                val edgeW = (40f * density).toInt()
                val maxH = (200f * density).toInt().coerceAtMost(v.height)
                val top = ((v.height - maxH) / 2).coerceAtLeast(0)
                ViewCompat.setSystemGestureExclusionRects(v, listOf(Rect(0, top, edgeW, top + maxH), Rect((v.width - edgeW).coerceAtLeast(0), top, v.width, top + maxH)))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ViewCompat.setSystemGestureExclusionRects(v, emptyList())
            }
        }
        rootView.addOnLayoutChangeListener(listener)
        listener.onLayoutChange(rootView, 0, 0, rootView.width, rootView.height, 0, 0, 0, 0)
        onDispose { rootView.removeOnLayoutChangeListener(listener) }
    }

    LaunchedEffect(controlsVisible, state.isPlaying, activeSheet, isDraggingSlider, showOverflowMenu, showOrientationDialog, state.isAudioMode, interactionTick) {
        if (controlsVisible && state.isPlaying && !state.isAudioMode && activeSheet == PlayerSheetType.NONE && !isDraggingSlider && !showOverflowMenu && !showOrientationDialog) {
            delay(4_500L)
            controlsVisible = false
            showAspectBar = false
        }
    }

    LaunchedEffect(showUnlockPill) {
        if (showUnlockPill) {
            delay(2_800L)
            showUnlockPill = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(VeyraColors.Black)) {
        // Dedicated zero-copy SurfaceView (never TextureView!)
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    val surfaceView = SurfaceView(ctx).apply {
                        keepScreenOn = true
                        holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: SurfaceHolder) {
                                val f = holder.surfaceFrame
                                onAttachSurface(holder.surface, f.width(), f.height())
                            }
                            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) { onSurfaceChanged(width, height) }
                            override fun surfaceDestroyed(holder: SurfaceHolder) { onDetachSurface(holder.surface) }
                        })
                    }
                    addView(surfaceView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Centered rich artwork/waveform card for Audio & Radio modes
        if (state.isAudioMode && !inPipMode) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(if (state.mediaType == "RADIO") VeyraColors.AudioPlum else VeyraColors.AudioBlue)
                        .border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(36.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (state.mediaType == "RADIO") Icons.Rounded.Radio else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(78.dp),
                    )
                    if (!state.artworkUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = state.artworkUrl,
                            contentDescription = state.mediaTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(state.mediaTitle.ifBlank { "Audio" }, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (state.mediaSubtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(state.mediaSubtitle, style = MaterialTheme.typography.bodyMedium, color = VeyraColors.TextSecondary)
                }
            }
        }

        // Gesture Overlay
        if (!inPipMode) {
            PlayerGestureOverlay(
                isLocked = isLocked,
                seekStepSec = prefs.seekStepSeconds,
                doubleTapEnabled = prefs.doubleTapSeekEnabled,
                allowVolumeBoost = prefs.allowVolumeBoost,
                currentPositionMs = state.positionMs,
                durationMs = state.durationMs,
                currentVolume = state.volume,
                currentBrightness = currentBrightness,
                currentZoom = state.zoomScale,
                currentPanX = state.panX,
                currentPanY = state.panY,
                currentSubScale = state.subtitleScale,
                currentSubPosY = state.subtitlePosY,
                currentSpeed = state.playbackSpeed,
                hasActiveSubtitle = state.activeSubtitleTrackId >= 0,
                onSingleTap = {
                    if (isLocked) showUnlockPill = !showUnlockPill
                    else {
                        if (!state.isAudioMode) {
                            controlsVisible = !controlsVisible
                            if (!controlsVisible) showAspectBar = false
                        }
                        interactionTick++
                    }
                },
                onDoubleTapCenter = onTogglePlay,
                onSeekBy = onSeekBy,
                onSeekTo = onSeekTo,
                onBrightnessChange = onBrightnessChange,
                onVolumeChange = onVolumeChange,
                onZoomPanChange = onZoomPanChange,
                onSubScaleChange = onSubScaleChange,
                onSubPosChange = onSubPosChange,
                onJumpSubLine = onJumpSubLine,
                onTempSpeedChange = { onSpeedChange(it, false) },
                onSwipeDownToMinimize = onBack,
            )
        }

        if ((state.isBuffering || state.isResolvingStream) && state.errorMessage == null && !inPipMode) {
            Column(
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(18.dp)).background(VeyraColors.GlassBg).border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(18.dp)).padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = VeyraColors.ProgressOrange, strokeWidth = 2.5.dp, modifier = Modifier.size(34.dp))
                if (state.isResolvingStream) {
                    Spacer(Modifier.height(10.dp))
                    Text(state.resolvingMessage ?: "Resolving stream…", color = VeyraColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        AnimatedVisibility(visible = state.statusBanner != null && !inPipMode, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter).padding(top = 128.dp)) {
            Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(VeyraColors.GlassBg).border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(999.dp)).padding(horizontal = 16.dp, vertical = 7.dp)) {
                Text(state.statusBanner.orEmpty(), style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextPrimary)
            }
        }

        state.errorMessage?.let { err ->
            Column(
                modifier = Modifier.align(Alignment.Center).padding(28.dp).clip(RoundedCornerShape(20.dp)).background(VeyraColors.GlassBg).border(1.dp, VeyraColors.Rose.copy(alpha = 0.5f), RoundedCornerShape(20.dp)).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Playback Error", color = VeyraColors.Rose, style = MaterialTheme.typography.titleMedium)
                Text(err, color = VeyraColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(999.dp), color = VeyraColors.Accent, modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable(onClick = onRetryCurrent)) {
                        Text("Retry", color = VeyraColors.OnAccent, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                    Surface(shape = RoundedCornerShape(999.dp), color = VeyraColors.Surface2, modifier = Modifier.clip(RoundedCornerShape(999.dp)).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(999.dp)).clickable { onSelectDecoder(DecoderMode.SW) }) {
                        Text("SW Mode", color = VeyraColors.TextPrimary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
            }
        }

        AnimatedVisibility(visible = isLocked && showUnlockPill && !inPipMode, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopStart).displayCutoutPadding().padding(24.dp)) {
            Row(
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(VeyraColors.GlassBg).border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(999.dp))
                    .clickable { isLocked = false; showUnlockPill = false; controlsVisible = true }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock", tint = VeyraColors.Accent, modifier = Modifier.size(18.dp))
                Text("Unlock", color = VeyraColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
            }
        }

        val audioMutedOrOff = state.isMuted || state.volume == 0 || (state.audioTracks.isNotEmpty() && state.activeAudioTrackId < 0)

        AnimatedVisibility(visible = (controlsVisible || state.isAudioMode) && !isLocked && !inPipMode, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding()
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = if (isLandscape) 12.dp else 20.dp, // Portrait bottom lift!
                    ),
            ) {
                // Top cluster
                Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(VeyraColors.FloatingBar).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(20.dp)).padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White) }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(state.mediaTitle.ifBlank { "BitStream" }, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val meta = buildPlayerMetaLine(state)
                            if (meta.isNotBlank()) Text(meta, color = if (state.volume > 100) VeyraColors.Amber else VeyraColors.TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = Color.White) }
                            DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }, containerColor = VeyraColors.Surface2) {
                                DropdownMenuItem(text = { Text("Decoder: ${state.decoderMode.badge} (cycle)") }, onClick = { showOverflowMenu = false; onCycleDecoder() })
                                DropdownMenuItem(text = { Text("Orientation: ${prefs.playerOrientationMode.label}") }, onClick = { showOverflowMenu = false; showOrientationDialog = true })
                                DropdownMenuItem(text = { Text("Background audio: ${if (prefs.backgroundAudioEnabled) "ON" else "OFF"}") }, onClick = { showOverflowMenu = false; onToggleBgAudio() })
                                DropdownMenuItem(text = { Text("Stats & stream info") }, onClick = { showOverflowMenu = false; activeSheet = PlayerSheetType.INFO })
                                DropdownMenuItem(text = { Text("Settings") }, onClick = { showOverflowMenu = false; onOpenSettings() })
                            }
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Crossed-out audio icon when muted/disabled!
                        QuickPill(
                            icon = if (audioMutedOrOff) Icons.AutoMirrored.Rounded.VolumeOff else Icons.Rounded.MusicNote,
                            label = if (audioMutedOrOff) "Muted" else "Audio",
                            tint = if (audioMutedOrOff) VeyraColors.Rose else Color.White,
                        ) { activeSheet = PlayerSheetType.AUDIO }
                        if (!state.isAudioMode) QuickPill(Icons.Rounded.ClosedCaption, "Subs") { activeSheet = PlayerSheetType.SUBTITLES }
                        QuickPill(Icons.Rounded.Speed, "${"%.1f".format(state.playbackSpeed)}×") { activeSheet = PlayerSheetType.SPEED }
                        if (!state.isAudioMode) QuickPill(Icons.Rounded.PictureInPictureAlt, "PiP", onClick = onEnterPip)
                        // Always-visible Headphones / Crossed-out Headphones button for Background Audio state!
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(VeyraColors.FloatingBar)
                                .border(1.dp, if (prefs.backgroundAudioEnabled) VeyraColors.HairlineStrong else VeyraColors.Rose.copy(alpha = 0.5f), CircleShape)
                                .clickable(onClick = onEnterBackgroundAudio),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Headphones,
                                contentDescription = if (prefs.backgroundAudioEnabled) "Minimize to background audio" else "Background audio disabled",
                                tint = if (prefs.backgroundAudioEnabled) Color.White else VeyraColors.TextTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            if (!prefs.backgroundAudioEnabled) {
                                Canvas(modifier = Modifier.size(22.dp)) {
                                    drawLine(
                                        color = Color(0xFFE06C6C),
                                        start = Offset(2f, 2f),
                                        end = Offset(size.width - 2f, size.height - 2f),
                                        strokeWidth = 2.4f * density,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom cluster
                Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Hidden by default! Opens on Fit pill tap & auto-collapses immediately on selection
                    AnimatedVisibility(visible = showAspectBar && !state.isAudioMode, enter = fadeIn(), exit = fadeOut()) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = if (isLandscape) Alignment.CenterEnd else Alignment.Center) {
                            AspectRatioBar(
                                selected = state.aspectMode,
                                onSelect = {
                                    onSelectAspect(it)
                                    showAspectBar = false // Auto-collapse immediately!
                                    interactionTick++
                                },
                                modifier = if (isLandscape) Modifier else Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Floating Seek / Transport Dock
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(VeyraColors.FloatingBar).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        val dur = state.durationMs.coerceAtLeast(1L)
                        val shownFraction = if (isDraggingSlider) sliderDragFraction else (state.positionMs.toFloat() / dur).coerceIn(0f, 1f)
                        val bufferedFraction = if (state.durationMs > 0L && state.bufferedMs > 0L) (state.bufferedMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
                        val shownPosMs = if (isDraggingSlider) (sliderDragFraction * dur).toLong() else state.positionMs

                        if (isLandscape) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (state.isLiveStream) "LIVE" else formatMs(shownPosMs), color = if (state.isLiveStream) VeyraColors.LiveRed else Color.White, style = MaterialTheme.typography.labelMedium)
                                BitStreamSeekBar(
                                    fraction = if (state.isLiveStream) 1f else shownFraction,
                                    bufferedFraction = if (state.isLiveStream) 0f else bufferedFraction,
                                    enabled = !state.isLiveStream,
                                    isLive = state.isLiveStream,
                                    onDragStart = { f -> isDraggingSlider = true; sliderDragFraction = f; interactionTick++ },
                                    onDrag = { f -> sliderDragFraction = f; interactionTick++ },
                                    onDragEnd = { f -> onSeekTo((f * dur).toLong(), true); isDraggingSlider = false },
                                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                )
                                Text(if (state.isLiveStream) "LIVE" else formatMs(state.durationMs), color = VeyraColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                TactilePill3D(onClick = { isLocked = true; showUnlockPill = true; controlsVisible = false }) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Lock", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                TransportCluster(state.isPlaying, hasPrev, hasNext, prefs.seekStepSeconds, onPrev, { interactionTick++; onSeekBy(-prefs.seekStepSeconds * 1000L) }, { interactionTick++; onTogglePlay() }, { interactionTick++; onSeekBy(prefs.seekStepSeconds * 1000L) }, onNext)
                                if (!state.isAudioMode) FitTogglePill(state.aspectMode.label) { showAspectBar = !showAspectBar; interactionTick++ } else Spacer(Modifier.width(48.dp))
                            }
                        } else {
                            BitStreamSeekBar(
                                fraction = if (state.isLiveStream) 1f else shownFraction,
                                bufferedFraction = if (state.isLiveStream) 0f else bufferedFraction,
                                enabled = !state.isLiveStream,
                                isLive = state.isLiveStream,
                                onDragStart = { f -> isDraggingSlider = true; sliderDragFraction = f; interactionTick++ },
                                onDrag = { f -> sliderDragFraction = f; interactionTick++ },
                                onDragEnd = { f -> onSeekTo((f * dur).toLong(), true); isDraggingSlider = false },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (state.isLiveStream) "LIVE" else formatMs(shownPosMs), color = if (state.isLiveStream) VeyraColors.LiveRed else Color.White, style = MaterialTheme.typography.labelMedium)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TactilePill3D(onClick = { isLocked = true; showUnlockPill = true; controlsVisible = false }) {
                                        Icon(Icons.Rounded.Lock, contentDescription = "Lock", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    if (!state.isAudioMode) FitTogglePill(state.aspectMode.label) { showAspectBar = !showAspectBar; interactionTick++ }
                                }
                                Text(if (state.isLiveStream) "LIVE" else formatMs(state.durationMs), color = VeyraColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                            Spacer(Modifier.height(10.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TransportCluster(state.isPlaying, hasPrev, hasNext, prefs.seekStepSeconds, onPrev, { interactionTick++; onSeekBy(-prefs.seekStepSeconds * 1000L) }, { interactionTick++; onTogglePlay() }, { interactionTick++; onSeekBy(prefs.seekStepSeconds * 1000L) }, onNext)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showOrientationDialog) {
        AlertDialog(
            onDismissRequest = { showOrientationDialog = false },
            containerColor = VeyraColors.Surface1,
            title = { Text("Screen Orientation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScreenOrientationMode.entries.forEach { mode ->
                        val selected = prefs.playerOrientationMode == mode
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (selected) VeyraColors.Accent else VeyraColors.Surface2)
                                .clickable { onSelectOrientation(mode); showOrientationDialog = false }.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) { Text(mode.label, color = if (selected) VeyraColors.OnAccent else VeyraColors.TextPrimary, fontWeight = FontWeight.Medium) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOrientationDialog = false }) { Text("Close", color = VeyraColors.TextSecondary) } },
        )
    }

    when (activeSheet) {
        PlayerSheetType.AUDIO -> AudioTrackSheet(state, onSelectAudio, onToggleMute, onAudioDelayChange) { activeSheet = PlayerSheetType.NONE }
        PlayerSheetType.SUBTITLES -> SubtitleSheet(state, onSelectSub, onSelectSecondarySub, onPickExternalSub, onSubDelayChange, onSubScaleChange, onSubPosChange, onJumpSubLine) { activeSheet = PlayerSheetType.NONE }
        PlayerSheetType.SPEED -> SpeedSheet(state.playbackSpeed, { onSpeedChange(it, false) }) { activeSheet = PlayerSheetType.NONE }
        PlayerSheetType.INFO -> DecoderAndInfoSheet(state, onSelectDecoder, onSelectAspect, onResetZoom) { activeSheet = PlayerSheetType.NONE }
        PlayerSheetType.NONE -> Unit
    }
}

private fun buildPlayerMetaLine(state: PlayerState): String {
    if (state.isLiveStream) return "LIVE · ${state.mediaType} · ${state.decoderMode.badge}"
    if (state.isAudioMode) return listOfNotNull(state.mediaSubtitle.takeIf { it.isNotBlank() }, state.audioCodec.uppercase().takeIf { it.isNotBlank() }, state.decoderMode.badge).joinToString(" · ")
    val parts = mutableListOf<String>()
    if (state.videoWidth >= 3600 || state.videoHeight >= 2000) parts += "4K" else if (state.videoHeight > 0) parts += "${state.videoHeight}p"
    if (state.audioCodec.isNotBlank()) parts += state.audioCodec.uppercase()
    if (state.volume > 100) parts += "BOOST ${state.volume}%"
    parts += state.decoderMode.badge
    return parts.joinToString(" · ")
}

@Composable
private fun QuickPill(icon: ImageVector, label: String, tint: Color = Color.White, onClick: () -> Unit) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(VeyraColors.FloatingBar).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(999.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(label, color = tint, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun AspectRatioBar(selected: AspectMode, onSelect: (AspectMode) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(
        Triple(AspectMode.FIT, Icons.Rounded.FitScreen, "Fit"),
        Triple(AspectMode.STRETCH, Icons.Rounded.OpenWith, "Stretch"),
        Triple(AspectMode.FILL, Icons.Rounded.CropFree, "Fill"),
        Triple(AspectMode.RATIO_16_9, Icons.Rounded.CropLandscape, "16:9"),
        Triple(AspectMode.RATIO_4_3, Icons.Rounded.CropSquare, "4:3"),
    )
    Row(
        modifier = modifier.clip(RoundedCornerShape(20.dp)).background(VeyraColors.FloatingBar).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(20.dp)).padding(6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (mode, icon, label) ->
            val isActive = selected == mode
            Column(
                modifier = Modifier.width(64.dp).clip(RoundedCornerShape(14.dp)).background(if (isActive) VeyraColors.Accent else Color.Transparent).clickable { onSelect(mode) }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(icon, contentDescription = label, tint = if (isActive) VeyraColors.OnAccent else Color.White, modifier = Modifier.size(20.dp))
                Text(label, color = if (isActive) VeyraColors.OnAccent else Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
            }
        }
    }
}

/**
 * Slim custom uniform-height progress/seek bar (#10):
 * - Uniform 4dp track (6dp while dragging) — no oversized Material3 vertical bar thumb!
 * - High-contrast #FF9933 played fill + buffered segment + sleek circular thumb.
 */
@Composable
private fun BitStreamSeekBar(
    fraction: Float,
    bufferedFraction: Float,
    enabled: Boolean,
    isLive: Boolean,
    onDragStart: (Float) -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var lastFrac by remember { mutableFloatStateOf(fraction) }
    val trackHeightDp by animateDpAsState(if (dragging) 6.dp else 4.dp, spring(stiffness = 500f), label = "trackH")
    val thumbRadiusDp by animateDpAsState(if (dragging) 7.5.dp else 5.5.dp, spring(stiffness = 500f), label = "thumbR")

    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onDragStart(f)
                    onDragEnd(f)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        val f = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        lastFrac = f
                        onDragStart(f)
                    },
                    onDragEnd = {
                        dragging = false
                        onDragEnd(lastFrac)
                    },
                    onDragCancel = {
                        dragging = false
                        onDragEnd(lastFrac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        lastFrac = f
                        onDrag(f)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
            val h = trackHeightDp.toPx()
            val yTop = (size.height - h) / 2f
            val radius = CornerRadius(h / 2f, h / 2f)
            val w = size.width

            // Base track
            drawRoundRect(
                color = Color(0x45FFFFFF),
                topLeft = Offset(0f, yTop),
                size = Size(w, h),
                cornerRadius = radius,
            )

            // Buffered segment
            val buf = bufferedFraction.coerceIn(0f, 1f)
            if (buf > 0.005f) {
                drawRoundRect(
                    color = Color(0x73FFFFFF),
                    topLeft = Offset(0f, yTop),
                    size = Size(w * buf, h),
                    cornerRadius = radius,
                )
            }

            // Active played segment in crisp #FF9933 (or LiveRed when live)
            val active = fraction.coerceIn(0f, 1f)
            val activeColor = if (isLive) VeyraColors.LiveRed else VeyraColors.ProgressOrange
            if (active > 0.001f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, yTop),
                    size = Size(w * active, h),
                    cornerRadius = radius,
                )
            }

            // Sleek circular thumb (same color family, no giant vertical line)
            if (enabled) {
                val r = thumbRadiusDp.toPx()
                val cx = (w * active).coerceIn(r, (w - r).coerceAtLeast(r))
                val cy = size.height / 2f
                drawCircle(color = Color(0x66000000), radius = r + 1.5.dp.toPx(), center = Offset(cx, cy + 1.dp.toPx()))
                drawCircle(color = activeColor, radius = r, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFFFD8A8), radius = r * 0.42f, center = Offset(cx - r * 0.14f, cy - r * 0.14f))
            }
        }
    }
}

@Composable
private fun TactilePill3D(onClick: () -> Unit, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shift by animateDpAsState(if (pressed) 2.dp else 0.dp, spring(stiffness = 650f), label = "pillShift")

    Box(modifier = Modifier.height(36.dp), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .size(width = 38.dp, height = 32.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF0A0D12)),
        )
        Box(
            modifier = Modifier
                .offset(y = shift)
                .shadow(if (pressed) 1.dp else 4.dp, RoundedCornerShape(999.dp), clip = false)
                .size(width = 38.dp, height = 32.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF39414E), Color(0xFF222730))))
                .border(0.75.dp, Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x18FFFFFF))), RoundedCornerShape(999.dp))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
private fun FitTogglePill(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shift by animateDpAsState(if (pressed) 2.dp else 0.dp, spring(stiffness = 650f), label = "fitShift")

    Box(contentAlignment = Alignment.TopCenter) {
        Row(
            modifier = Modifier
                .padding(top = 3.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF0A0D12))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Spacer(Modifier.size(16.dp))
            Text(label, color = Color.Transparent, style = MaterialTheme.typography.labelMedium)
        }
        Row(
            modifier = Modifier
                .offset(y = shift)
                .shadow(if (pressed) 1.dp else 5.dp, RoundedCornerShape(999.dp), clip = false)
                .clip(RoundedCornerShape(999.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF3B4352), Color(0xFF232833))))
                .border(0.75.dp, Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x18FFFFFF))), RoundedCornerShape(999.dp))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect mode", tint = Color.White, modifier = Modifier.size(16.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * Tactile 3D-sculpted transport buttons (#11):
 * - Vertical metallic/gloss gradient sheen, specular top highlight rim, darker lower bevel lip,
 *   drop shadow, and physical press-down spring dip.
 */
@Composable
private fun TransportCluster(isPlaying: Boolean, hasPrev: Boolean, hasNext: Boolean, seekStepSec: Int, onPrev: () -> Unit, onRewind: () -> Unit, onTogglePlay: () -> Unit, onForward: () -> Unit, onNext: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TransportButton3D(
            icon = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous",
            enabled = hasPrev,
            buttonSize = 42.dp,
            iconSize = 22.dp,
            onClick = onPrev,
        )
        TransportButton3D(
            icon = Icons.Rounded.Replay10,
            contentDescription = "-${seekStepSec}s",
            enabled = true,
            buttonSize = 46.dp,
            iconSize = 24.dp,
            onClick = onRewind,
        )
        PrimaryPlayButton3D(isPlaying = isPlaying, onClick = onTogglePlay)
        TransportButton3D(
            icon = Icons.Rounded.Forward10,
            contentDescription = "+${seekStepSec}s",
            enabled = true,
            buttonSize = 46.dp,
            iconSize = 24.dp,
            onClick = onForward,
        )
        TransportButton3D(
            icon = Icons.Rounded.SkipNext,
            contentDescription = "Next",
            enabled = hasNext,
            buttonSize = 42.dp,
            iconSize = 22.dp,
            onClick = onNext,
        )
    }
}

@Composable
private fun TransportButton3D(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    buttonSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shiftY by animateDpAsState(if (pressed) 3.dp else 0.dp, spring(stiffness = 650f), label = "btnY")
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = 650f), label = "btnScale")

    Box(
        modifier = Modifier
            .size(width = buttonSize, height = buttonSize + 4.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        contentAlignment = Alignment.TopCenter,
    ) {
        // Lower 3D bevel base
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(buttonSize)
                .clip(CircleShape)
                .background(if (enabled) Color(0xFF0A0D12) else Color(0x660A0D12)),
        )
        // Raised specular face
        Box(
            modifier = Modifier
                .offset(y = shiftY)
                .shadow(if (pressed || !enabled) 1.dp else 7.dp, CircleShape, clip = false)
                .size(buttonSize)
                .clip(CircleShape)
                .background(
                    if (enabled) {
                        Brush.verticalGradient(listOf(Color(0xFF475060), Color(0xFF282E38), Color(0xFF1A1E26)))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF232730), Color(0xFF181B22)))
                    }
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(if (enabled) Color(0x66FFFFFF) else Color(0x22FFFFFF), Color(0x14FFFFFF))),
                    CircleShape,
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) Color.White else VeyraColors.TextTertiary,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun PrimaryPlayButton3D(
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shiftY by animateDpAsState(if (pressed) 3.5.dp else 0.dp, spring(stiffness = 620f), label = "playY")
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = 620f), label = "playScale")

    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 68.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        contentAlignment = Alignment.TopCenter,
    ) {
        // Warm deep 3D lip under Play/Pause orb
        Box(
            modifier = Modifier
                .padding(top = 4.5.dp)
                .size(64.dp)
                .clip(CircleShape)
                .background(Color(0xFFB5BAC6)),
        )
        Box(
            modifier = Modifier
                .offset(y = shiftY)
                .shadow(if (pressed) 2.dp else 12.dp, CircleShape, ambientColor = Color(0x66FF9933), spotColor = Color(0x66000000))
                .size(64.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF3F5F8), Color(0xFFDCE1EA)))
                )
                .border(
                    1.25.dp,
                    Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0x33000000))),
                    CircleShape,
                )
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Play/Pause",
                tint = Color(0xFF0C0E12),
                modifier = Modifier.size(34.dp),
            )
        }
    }
}
