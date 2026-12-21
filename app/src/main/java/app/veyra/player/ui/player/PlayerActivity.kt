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
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import app.veyra.player.data.prefs.UserPreferences
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.engine.AspectMode
import app.veyra.player.engine.DecoderMode
import app.veyra.player.engine.PlaybackService
import app.veyra.player.engine.PlayerState
import app.veyra.player.engine.VeyraPlayerEngine
import app.veyra.player.ui.settings.SettingsActivity
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.ui.theme.VeyraTheme
import app.veyra.player.util.formatMs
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
    private var playlistUris: ArrayList<String> = arrayListOf()
    private var playlistTitles: ArrayList<String> = arrayListOf()
    private var currentIndex: Int = -1
    private var currentBrightness by mutableFloatStateOf(-1f)
    private var isLandscapeLocked by mutableStateOf(false)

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
            if (prefs.rememberBrightness && prefs.lastBrightness in 0.01f..1f) {
                applyBrightness(prefs.lastBrightness)
            }
        }

        handleLaunchIntent(intent)

        setContent {
            val prefs by prefsRepo.preferences.collectAsState(initial = UserPreferences())
            val state by engine.state.collectAsState()

            LaunchedEffect(state.isPlaying, state.videoWidth, state.videoHeight) {
                updatePipParams(state)
            }

            VeyraTheme(pureBlack = true) {
                PlayerScreen(
                    state = state,
                    prefs = prefs,
                    inPipMode = inPipMode,
                    currentBrightness = currentBrightness,
                    hasPrev = currentIndex > 0 || state.queueIndex > 0,
                    hasNext = (currentIndex >= 0 && currentIndex < playlistUris.lastIndex) ||
                        (state.queueSize > 0 && state.queueIndex < state.queueSize - 1),
                    onBack = { finish() },
                    onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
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
                    onAudioDelayChange = engine::setAudioDelayMs,
                    onSelectSub = engine::selectSubtitleTrack,
                    onSelectSecondarySub = engine::selectSecondarySubtitleTrack,
                    onSubDelayChange = engine::setSubtitleDelayMs,
                    onSubScaleChange = engine::setSubtitleScale,
                    onSubPosChange = engine::setSubtitlePosY,
                    onJumpSubLine = engine::jumpSubtitleLine,
                    onPickExternalSub = {
                        subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream"))
                    },
                    onEnterPip = ::enterPipSafely,
                    onEnterBackgroundAudio = {
                        backgroundAudioHandedOff = true
                        PlaybackService.start(this)
                        moveTaskToBack(true)
                    },
                    onToggleRotation = ::toggleRotation,
                    onAttachSurface = engine::attachSurface,
                    onSurfaceChanged = engine::onSurfaceChanged,
                    onDetachSurface = engine::detachSurface,
                )
            }
        }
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
        // If reopening the currently active audio track from the mini-player, keep playing seamlessly
        if (engine.state.value.isAudioMode && engine.state.value.mediaUri == uriStr && engine.state.value.hasMedia) {
            return
        }

        val title = intent.getStringExtra(EXTRA_TITLE)
            ?: intent.data?.let(::queryDisplayName)
            ?: Uri.decode(uriStr.substringAfterLast('/').substringBefore('?'))
        val folderPath = intent.getStringExtra(EXTRA_FOLDER_PATH).orEmpty()
        val smbUser = intent.getStringExtra(EXTRA_SMB_USER).orEmpty()
        val smbPass = intent.getStringExtra(EXTRA_SMB_PASS).orEmpty()
        val fromStart = intent.getBooleanExtra(EXTRA_FROM_START, false)
        val isLive = intent.getBooleanExtra(EXTRA_IS_LIVE, false)

        playlistUris = intent.getStringArrayListExtra(EXTRA_PLAYLIST_URIS) ?: arrayListOf()
        playlistTitles = intent.getStringArrayListExtra(EXTRA_PLAYLIST_TITLES) ?: arrayListOf()
        currentIndex = playlistUris.indexOf(uriStr)

        engine.loadMedia(
            uriString = uriStr,
            title = title,
            folderPath = folderPath,
            smbUsername = smbUser,
            smbPassword = smbPass,
            forceFromStart = fromStart,
            isLiveStream = isLive,
        )
    }

    private fun playPlaylistIndex(index: Int) {
        if (index !in playlistUris.indices) return
        currentIndex = index
        engine.loadMedia(uriString = playlistUris[index], title = playlistTitles.getOrElse(index) { "Video" })
    }

    private fun applyBrightness(value: Float) {
        val clamped = value.coerceIn(0.01f, 1.0f)
        currentBrightness = clamped
        val lp = window.attributes
        lp.screenBrightness = clamped
        window.attributes = lp
        lifecycleScope.launch {
            if (prefsRepo.preferences.first().rememberBrightness) {
                prefsRepo.setLastBrightness(clamped)
            }
        }
    }

    private fun toggleRotation() {
        isLandscapeLocked = !isLandscapeLocked
        requestedOrientation = if (isLandscapeLocked) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        engine.showBanner(if (isLandscapeLocked) "Landscape locked" else "Auto rotation")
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
        val actions = listOf(
            RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_media_rew),
                getString(R.string.pip_rewind),
                getString(R.string.pip_rewind),
                PendingIntent.getBroadcast(this, 1, Intent(PIP_ACTION_REWIND).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            ),
            RemoteAction(
                Icon.createWithResource(this, if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
                getString(if (state.isPlaying) R.string.pip_pause else R.string.pip_play),
                getString(if (state.isPlaying) R.string.pip_pause else R.string.pip_play),
                PendingIntent.getBroadcast(this, 2, Intent(PIP_ACTION_PLAY_PAUSE).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            ),
            RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_media_ff),
                getString(R.string.pip_forward),
                getString(R.string.pip_forward),
                PendingIntent.getBroadcast(this, 3, Intent(PIP_ACTION_FORWARD).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            ),
        )
        builder.setActions(actions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(state.isPlaying && !state.isAudioMode)
        }
        return builder.build()
    }

    private fun updatePipParams(state: PlayerState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            runCatching { setPictureInPictureParams(buildPipParams(state)) }
        }
    }

    private fun enterPipSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { enterPictureInPictureMode(buildPipParams(engine.state.value)) }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S &&
            engine.state.value.isPlaying && !engine.state.value.isAudioMode && !backgroundAudioHandedOff
        ) {
            enterPipSafely()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
        if (!isInPictureInPictureMode) configureImmersiveWindow()
    }

    override fun onResume() {
        super.onResume()
        backgroundAudioHandedOff = false
        engine.syncSystemVolume()
        configureImmersiveWindow()
    }

    override fun onPause() {
        super.onPause()
        engine.persistCurrentState()
        if (!isInPictureInPictureMode && !backgroundAudioHandedOff && !engine.state.value.isAudioMode) {
            engine.pause()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipReceiver) }
        if (!backgroundAudioHandedOff && isFinishing && !engine.state.value.isAudioMode) {
            engine.persistCurrentState()
            PlaybackService.stop(this)
            engine.stopPlayback()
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
        const val EXTRA_FOLDER_PATH = "extra_folder_path"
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
            folderPath: String = "",
            forceFromStart: Boolean = false,
            isLive: Boolean = false,
            smbUser: String = "",
            smbPass: String = "",
            playlist: List<Pair<String, String>> = emptyList(),
        ): Intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_URI, uri)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_FOLDER_PATH, folderPath)
            putExtra(EXTRA_FROM_START, forceFromStart)
            putExtra(EXTRA_IS_LIVE, isLive)
            putExtra(EXTRA_SMB_USER, smbUser)
            putExtra(EXTRA_SMB_PASS, smbPass)
            if (playlist.isNotEmpty()) {
                putStringArrayListExtra(EXTRA_PLAYLIST_URIS, ArrayList(playlist.map { it.first }))
                putStringArrayListExtra(EXTRA_PLAYLIST_TITLES, ArrayList(playlist.map { it.second }))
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
    onToggleRotation: () -> Unit,
    onAttachSurface: (android.view.Surface, Int, Int) -> Unit,
    onSurfaceChanged: (Int, Int) -> Unit,
    onDetachSurface: () -> Unit,
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var controlsVisible by remember { mutableStateOf(true) }
    var showAspectBar by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockPill by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(PlayerSheetType.NONE) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragFraction by remember { mutableFloatStateOf(0f) }

    // Explicit systemGestureExclusionRects (200dp vertical edge cap respected per side)
    val rootView = LocalView.current
    DisposableEffect(rootView, inPipMode) {
        val listener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !inPipMode) {
                val density = v.resources.displayMetrics.density
                val edgeW = (40f * density).toInt()
                val maxH = (200f * density).toInt().coerceAtMost(v.height)
                val top = ((v.height - maxH) / 2).coerceAtLeast(0)
                val bottom = top + maxH
                ViewCompat.setSystemGestureExclusionRects(
                    v,
                    listOf(
                        Rect(0, top, edgeW, bottom),
                        Rect((v.width - edgeW).coerceAtLeast(0), top, v.width, bottom),
                    ),
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ViewCompat.setSystemGestureExclusionRects(v, emptyList())
            }
        }
        rootView.addOnLayoutChangeListener(listener)
        listener.onLayoutChange(rootView, 0, 0, rootView.width, rootView.height, 0, 0, 0, 0)
        onDispose { rootView.removeOnLayoutChangeListener(listener) }
    }

    LaunchedEffect(controlsVisible, state.isPlaying, activeSheet, isDraggingSlider, showOverflowMenu, interactionTick) {
        if (controlsVisible && state.isPlaying && activeSheet == PlayerSheetType.NONE && !isDraggingSlider && !showOverflowMenu) {
            delay(4_500L)
            controlsVisible = false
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
                                val frame = holder.surfaceFrame
                                onAttachSurface(holder.surface, frame.width(), frame.height())
                            }
                            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                onSurfaceChanged(width, height)
                            }
                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                onDetachSurface()
                            }
                        })
                    }
                    addView(surfaceView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Centered subtle music-note placeholder when in audio-only mode
        if (state.isAudioMode && !inPipMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(120.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(VeyraColors.AudioBlue.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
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
                    if (isLocked) {
                        showUnlockPill = !showUnlockPill
                    } else {
                        controlsVisible = !controlsVisible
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
            )
        }

        // Resolving YouTube stream / Buffering indicator
        if ((state.isBuffering || state.isResolvingStream) && state.errorMessage == null && !inPipMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(VeyraColors.GlassBg)
                    .border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = VeyraColors.Accent, strokeWidth = 2.5.dp, modifier = Modifier.size(34.dp))
                if (state.isResolvingStream) {
                    Spacer(Modifier.height(10.dp))
                    Text(state.resolvingMessage ?: "Resolving stream…", color = VeyraColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Transient status banner
        AnimatedVisibility(
            visible = state.statusBanner != null && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 128.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(VeyraColors.GlassBg)
                    .border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text(state.statusBanner.orEmpty(), style = MaterialTheme.typography.labelMedium, color = VeyraColors.TextPrimary)
            }
        }

        // Error card with Retry & SW fallback
        state.errorMessage?.let { err ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(VeyraColors.GlassBg)
                    .border(1.dp, VeyraColors.Rose.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Playback Error", color = VeyraColors.Rose, style = MaterialTheme.typography.titleMedium)
                Text(err, color = VeyraColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VeyraColors.Accent,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable(onClick = onRetryCurrent),
                    ) {
                        Text("Retry", color = VeyraColors.OnAccent, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VeyraColors.Surface2,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).border(1.dp, VeyraColors.Hairline, RoundedCornerShape(999.dp)).clickable { onSelectDecoder(DecoderMode.SW) },
                    ) {
                        Text("SW Mode", color = VeyraColors.TextPrimary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
            }
        }

        // Locked Mode Single Floating Unlock Pill
        AnimatedVisibility(
            visible = isLocked && showUnlockPill && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart).displayCutoutPadding().padding(24.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(VeyraColors.GlassBg)
                    .border(1.dp, VeyraColors.HairlineStrong, RoundedCornerShape(999.dp))
                    .clickable {
                        isLocked = false
                        showUnlockPill = false
                        controlsVisible = true
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock", tint = VeyraColors.Accent, modifier = Modifier.size(18.dp))
                Text("Unlock", color = VeyraColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
            }
        }

        // BitStream Floating Player Controls Overlay (matching main-player mockups!)
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                // Top Cluster: Floating rounded title bar + quick action pills row
                Column(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(VeyraColors.FloatingBar)
                            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(20.dp))
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(
                                text = state.mediaTitle.ifBlank { "BitStream" },
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val metaLine = buildPlayerMetaLine(state)
                            if (metaLine.isNotBlank()) {
                                Text(
                                    text = metaLine,
                                    color = if (state.volume > 100) VeyraColors.Amber else VeyraColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = Color.White)
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = VeyraColors.Surface2,
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Decoder: ${state.decoderMode.badge} (tap to cycle)") },
                                    onClick = { showOverflowMenu = false; onCycleDecoder() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Stats & stream info") },
                                    onClick = { showOverflowMenu = false; activeSheet = PlayerSheetType.INFO },
                                )
                                DropdownMenuItem(
                                    text = { Text("Rotate screen") },
                                    onClick = { showOverflowMenu = false; onToggleRotation() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    onClick = { showOverflowMenu = false; onOpenSettings() },
                                )
                            }
                        }
                    }

                    // Row of floating quick-action pills: Audio | Subs | 1.0x | PiP | Headphones
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        QuickPill(Icons.Rounded.MusicNote, "Audio") { activeSheet = PlayerSheetType.AUDIO }
                        QuickPill(Icons.Rounded.ClosedCaption, "Subs") { activeSheet = PlayerSheetType.SUBTITLES }
                        QuickPill(Icons.Rounded.Speed, "${"%.1f".format(state.playbackSpeed)}×") { activeSheet = PlayerSheetType.SPEED }
                        if (!state.isAudioMode) {
                            QuickPill(Icons.Rounded.PictureInPictureAlt, "PiP", onClick = onEnterPip)
                        }
                        if (prefs.backgroundAudioEnabled) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(VeyraColors.FloatingBar)
                                    .border(1.dp, VeyraColors.Hairline, CircleShape)
                                    .clickable(onClick = onEnterBackgroundAudio),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Headphones, contentDescription = "Background audio", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Bottom Cluster: Floating aspect ratio bar + seek/transport dock
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showAspectBar && !state.isAudioMode) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (isLandscape) Alignment.CenterEnd else Alignment.Center,
                        ) {
                            AspectRatioBar(
                                selected = state.aspectMode,
                                onSelect = {
                                    interactionTick++
                                    onSelectAspect(it)
                                },
                                modifier = if (isLandscape) Modifier else Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Floating Seek / Transport Dock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(VeyraColors.FloatingBar)
                            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        val dur = state.durationMs.coerceAtLeast(1L)
                        val shownFraction = if (isDraggingSlider) sliderDragFraction else (state.positionMs.toFloat() / dur).coerceIn(0f, 1f)
                        val shownPosMs = if (isDraggingSlider) (sliderDragFraction * dur).toLong() else state.positionMs

                        if (isLandscape) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (state.isLiveStream) "LIVE" else formatMs(shownPosMs),
                                    color = if (state.isLiveStream) VeyraColors.LiveRed else Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Slider(
                                    value = if (state.isLiveStream) 1f else shownFraction,
                                    enabled = !state.isLiveStream,
                                    onValueChange = {
                                        isDraggingSlider = true
                                        sliderDragFraction = it
                                        interactionTick++
                                    },
                                    onValueChangeFinished = {
                                        onSeekTo((sliderDragFraction * dur).toLong(), true)
                                        isDraggingSlider = false
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = VeyraColors.Accent,
                                        activeTrackColor = VeyraColors.Accent,
                                        inactiveTrackColor = Color(0x4DFFFFFF),
                                    ),
                                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                )
                                Text(
                                    text = if (state.isLiveStream) "LIVE" else formatMs(state.durationMs),
                                    color = VeyraColors.TextSecondary,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                IconButton(onClick = { isLocked = true; showUnlockPill = true; controlsVisible = false }) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Lock", tint = Color.White)
                                }
                                TransportCluster(
                                    isPlaying = state.isPlaying,
                                    hasPrev = hasPrev,
                                    hasNext = hasNext,
                                    seekStepSec = prefs.seekStepSeconds,
                                    onPrev = onPrev,
                                    onRewind = { interactionTick++; onSeekBy(-prefs.seekStepSeconds * 1000L) },
                                    onTogglePlay = { interactionTick++; onTogglePlay() },
                                    onForward = { interactionTick++; onSeekBy(prefs.seekStepSeconds * 1000L) },
                                    onNext = onNext,
                                )
                                FitTogglePill(label = state.aspectMode.label, onClick = { showAspectBar = !showAspectBar; interactionTick++ })
                            }
                        } else {
                            // Portrait dock (exact match to media_1797873593757_00085b89.jpg)
                            Slider(
                                value = if (state.isLiveStream) 1f else shownFraction,
                                enabled = !state.isLiveStream,
                                onValueChange = {
                                    isDraggingSlider = true
                                    sliderDragFraction = it
                                    interactionTick++
                                },
                                onValueChangeFinished = {
                                    onSeekTo((sliderDragFraction * dur).toLong(), true)
                                    isDraggingSlider = false
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = VeyraColors.Accent,
                                    activeTrackColor = VeyraColors.Accent,
                                    inactiveTrackColor = Color(0x4DFFFFFF),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (state.isLiveStream) "LIVE" else formatMs(shownPosMs),
                                    color = if (state.isLiveStream) VeyraColors.LiveRed else Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(onClick = { isLocked = true; showUnlockPill = true; controlsVisible = false }) {
                                        Icon(Icons.Rounded.Lock, contentDescription = "Lock", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    FitTogglePill(label = state.aspectMode.label, onClick = { showAspectBar = !showAspectBar; interactionTick++ })
                                }
                                Text(
                                    text = if (state.isLiveStream) "LIVE" else formatMs(state.durationMs),
                                    color = VeyraColors.TextSecondary,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TransportCluster(
                                    isPlaying = state.isPlaying,
                                    hasPrev = hasPrev,
                                    hasNext = hasNext,
                                    seekStepSec = prefs.seekStepSeconds,
                                    onPrev = onPrev,
                                    onRewind = { interactionTick++; onSeekBy(-prefs.seekStepSeconds * 1000L) },
                                    onTogglePlay = { interactionTick++; onTogglePlay() },
                                    onForward = { interactionTick++; onSeekBy(prefs.seekStepSeconds * 1000L) },
                                    onNext = onNext,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (activeSheet) {
        PlayerSheetType.AUDIO -> AudioTrackSheet(state, onSelectAudio, onAudioDelayChange) { activeSheet = PlayerSheetType.NONE }
        PlayerSheetType.SUBTITLES -> SubtitleSheet(state, onSelectSub, onSelectSecondarySub, onPickExternalSub, onSubDelayChange, onSubScaleChange, onSubPosChange, onJumpSubLine) { activeSheet = PlayerSheetType.NONE }
        PlayerSheetType.SPEED -> SpeedSheet(state.playbackSpeed, { onSpeedChange(it, false) }) { activeSheet = PlayerSheetType.NONE }
        PlayerSheetType.INFO -> DecoderAndInfoSheet(state, onSelectDecoder, onSelectAspect, onResetZoom) { activeSheet = PlayerSheetType.NONE }
        PlayerSheetType.NONE -> Unit
    }
}

private fun buildPlayerMetaLine(state: PlayerState): String {
    if (state.isLiveStream) return "LIVE · ${state.decoderMode.badge}"
    if (state.isAudioMode) return state.mediaSubtitle.ifBlank { state.audioCodec.uppercase() }
    val parts = mutableListOf<String>()
    if (state.videoWidth >= 3600 || state.videoHeight >= 2000) parts += "4K"
    else if (state.videoHeight > 0) parts += "${state.videoHeight}p"
    if (state.audioCodec.isNotBlank()) parts += state.audioCodec.uppercase()
    if (state.volume > 100) parts += "BOOST ${state.volume}%"
    parts += state.decoderMode.badge
    return parts.joinToString(" · ")
}

@Composable
private fun QuickPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(VeyraColors.FloatingBar)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun AspectRatioBar(
    selected: AspectMode,
    onSelect: (AspectMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        Triple(AspectMode.FIT, Icons.Rounded.FitScreen, "Fit"),
        Triple(AspectMode.STRETCH, Icons.Rounded.OpenWith, "Stretch"),
        Triple(AspectMode.FILL, Icons.Rounded.CropFree, "Fill"),
        Triple(AspectMode.RATIO_16_9, Icons.Rounded.CropLandscape, "16:9"),
        Triple(AspectMode.RATIO_4_3, Icons.Rounded.CropSquare, "4:3"),
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(VeyraColors.FloatingBar)
            .border(1.dp, VeyraColors.Hairline, RoundedCornerShape(20.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (mode, icon, label) ->
            val isActive = selected == mode
            Column(
                modifier = Modifier
                    .width(if (modifier == Modifier) 68.dp else 64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isActive) VeyraColors.Accent else Color.Transparent)
                    .clickable { onSelect(mode) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(icon, contentDescription = label, tint = if (isActive) VeyraColors.OnAccent else Color.White, modifier = Modifier.size(20.dp))
                Text(label, color = if (isActive) VeyraColors.OnAccent else Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
            }
        }
    }
}

@Composable
private fun FitTogglePill(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0x28FFFFFF))
            .border(0.75.dp, VeyraColors.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect mode", tint = Color.White, modifier = Modifier.size(16.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun TransportCluster(
    isPlaying: Boolean,
    hasPrev: Boolean,
    hasNext: Boolean,
    seekStepSec: Int,
    onPrev: () -> Unit,
    onRewind: () -> Unit,
    onTogglePlay: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = onPrev, enabled = hasPrev) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = if (hasPrev) Color.White else VeyraColors.TextTertiary, modifier = Modifier.size(26.dp))
        }
        IconButton(onClick = onRewind) {
            Icon(Icons.Rounded.Replay10, contentDescription = "-${seekStepSec}s", tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Surface(
            shape = CircleShape,
            color = VeyraColors.Accent,
            modifier = Modifier.size(58.dp).clip(CircleShape).clickable(onClick = onTogglePlay),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = VeyraColors.OnAccent,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        IconButton(onClick = onForward) {
            Icon(Icons.Rounded.Forward10, contentDescription = "+${seekStepSec}s", tint = Color.White, modifier = Modifier.size(28.dp))
        }
        IconButton(onClick = onNext, enabled = hasNext) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = if (hasNext) Color.White else VeyraColors.TextTertiary, modifier = Modifier.size(26.dp))
        }
    }
}
