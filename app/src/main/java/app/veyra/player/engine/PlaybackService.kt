package app.veyra.player.engine

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import app.veyra.player.R
import app.veyra.player.VeyraApp
import app.veyra.player.ui.MainActivity
import app.veyra.player.ui.player.PlayerActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Foreground mediaPlayback service for both background video audio and full Audio tab queues.
 * Supports MediaSession lock-screen controls (Play/Pause/Prev/Next/Seek/Stop), AudioFocus, and noisy receiver.
 */
class PlaybackService : Service() {

    private val engine: VeyraPlayerEngine by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var audioManager: AudioManager
    private lateinit var mediaSession: MediaSession
    private var audioFocusRequest: AudioFocusRequest? = null
    private var observerJob: Job? = null
    private var resumeOnFocusGain = false
    private var lastNotifiedPlaying: Boolean? = null
    private var lastNotifiedTitle: String? = null
    private var lastNotifiedAudioMode: Boolean? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                engine.pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                resumeOnFocusGain = engine.state.value.isPlaying
                engine.pause()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    engine.resume()
                }
            }
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                engine.pause()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        mediaSession = MediaSession(this, "BitStreamMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = engine.resume()
                override fun onPause() = engine.pause()
                override fun onSeekTo(pos: Long) = engine.seekTo(pos)
                override fun onSkipToNext() {
                    if (!engine.skipQueueNext()) engine.seekBy(10_000L)
                }
                override fun onSkipToPrevious() {
                    if (!engine.skipQueuePrevious()) engine.seekBy(-10_000L)
                }
                override fun onFastForward() = engine.seekBy(10_000L)
                override fun onRewind() = engine.seekBy(-10_000L)
                override fun onStop() = stopEverything()
            })
            isActive = true
        }
        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        requestAudioFocus()
        startForeground(NOTIFICATION_ID, buildNotification(engine.state.value))

        observerJob = serviceScope.launch {
            engine.state.collectLatest { s ->
                updateMediaSession(s)
                if (lastNotifiedPlaying != s.isPlaying ||
                    lastNotifiedTitle != s.mediaTitle ||
                    lastNotifiedAudioMode != s.isAudioMode
                ) {
                    lastNotifiedPlaying = s.isPlaying
                    lastNotifiedTitle = s.mediaTitle
                    lastNotifiedAudioMode = s.isAudioMode
                    val nm = getSystemService(android.app.NotificationManager::class.java)
                    nm.notify(NOTIFICATION_ID, buildNotification(s))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> engine.togglePlayPause()
            ACTION_PREV -> if (!engine.skipQueuePrevious()) engine.seekBy(-10_000L)
            ACTION_NEXT -> if (!engine.skipQueueNext()) engine.seekBy(10_000L)
            ACTION_REWIND -> engine.seekBy(-10_000L)
            ACTION_FORWARD -> engine.seekBy(10_000L)
            ACTION_STOP -> stopEverything()
        }
        return START_NOT_STICKY
    }

    private fun stopEverything() {
        engine.stopPlayback()
        abandonAudioFocus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun requestAudioFocus() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        audioFocusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
    }

    private fun updateMediaSession(s: PlayerState) {
        mediaSession.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, s.mediaTitle.ifBlank { getString(R.string.app_name) })
                .putString(MediaMetadata.METADATA_KEY_ARTIST, s.mediaSubtitle.ifBlank { "BitStream" })
                .putLong(MediaMetadata.METADATA_KEY_DURATION, s.durationMs)
                .build()
        )
        val playbackState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SEEK_TO or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_REWIND or
                    PlaybackState.ACTION_FAST_FORWARD or
                    PlaybackState.ACTION_STOP
            )
            .setState(
                when {
                    s.isPlaying -> PlaybackState.STATE_PLAYING
                    s.isBuffering -> PlaybackState.STATE_BUFFERING
                    else -> PlaybackState.STATE_PAUSED
                },
                s.positionMs,
                s.playbackSpeed,
            )
            .build()
        mediaSession.setPlaybackState(playbackState)
    }

    private fun buildNotification(s: PlayerState): Notification {
        val openIntent = if (s.isAudioMode) {
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP }
        } else {
            Intent(this, PlayerActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP }
        }
        val contentPi = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prevPi = actionPendingIntent(if (s.isAudioMode) ACTION_PREV else ACTION_REWIND, 1)
        val togglePi = actionPendingIntent(ACTION_PLAY_PAUSE, 2)
        val nextPi = actionPendingIntent(if (s.isAudioMode) ACTION_NEXT else ACTION_FORWARD, 3)
        val stopPi = actionPendingIntent(ACTION_STOP, 4)

        val playPauseIcon = if (s.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseTitle = if (s.isPlaying) getString(R.string.pip_pause) else getString(R.string.pip_play)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, VeyraApp.PLAYBACK_CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val subtitleText = if (s.isAudioMode) {
            s.mediaSubtitle.ifBlank { "BitStream Audio" }
        } else {
            "${s.decoderMode.badge} · Background playback"
        }

        return builder
            .setSmallIcon(R.drawable.ic_stat_veyra)
            .setContentTitle(s.mediaTitle.ifBlank { getString(R.string.app_name) })
            .setContentText(subtitleText)
            .setContentIntent(contentPi)
            .setOngoing(s.isPlaying)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, if (s.isAudioMode) android.R.drawable.ic_media_previous else android.R.drawable.ic_media_rew),
                    getString(if (s.isAudioMode) R.string.action_prev else R.string.pip_rewind),
                    prevPi,
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, playPauseIcon),
                    playPauseTitle,
                    togglePi,
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, if (s.isAudioMode) android.R.drawable.ic_media_next else android.R.drawable.ic_media_ff),
                    getString(if (s.isAudioMode) R.string.action_next else R.string.pip_forward),
                    nextPi,
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    "Stop",
                    stopPi,
                ).build()
            )
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
    }

    private fun actionPendingIntent(action: String, code: Int): PendingIntent {
        val intent = Intent(this, PlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        runCatching { unregisterReceiver(noisyReceiver) }
        abandonAudioFocus()
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4201
        const val ACTION_PLAY_PAUSE = "app.veyra.player.action.PLAY_PAUSE"
        const val ACTION_PREV = "app.veyra.player.action.PREV"
        const val ACTION_NEXT = "app.veyra.player.action.NEXT"
        const val ACTION_REWIND = "app.veyra.player.action.REWIND"
        const val ACTION_FORWARD = "app.veyra.player.action.FORWARD"
        const val ACTION_STOP = "app.veyra.player.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, PlaybackService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PlaybackService::class.java))
        }
    }
}
