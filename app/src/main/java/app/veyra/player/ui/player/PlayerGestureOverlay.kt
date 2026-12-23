package app.veyra.player.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.veyra.player.ui.theme.LocalBitStreamPalette
import app.veyra.player.ui.theme.VeyraColors
import app.veyra.player.util.formatDeltaMs
import app.veyra.player.util.formatMs
import kotlinx.coroutines.delay
import kotlin.math.abs

private enum class ActiveGestureHud {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SEEK,
    ZOOM,
    SUB_SCALE,
    SUB_POS,
    SPEED_BOOST,
}

private enum class ActiveDragMode {
    UNDECIDED,
    BRIGHTNESS,
    VOLUME,
    SEEK,
    SUB_POS,
    SUB_SWIPE,
    PINCH_VIDEO,
    PINCH_SUB,
    MINIMIZE,
}

/**
 * MX Player Pro-grade multi-touch gesture surface:
 * - Left edge vertical swipe = Brightness (0–100%)
 * - Right edge vertical swipe = Volume (0–200% with softvol amber boost)
 * - Horizontal swipe = Fine scrubbing seek with time delta preview
 * - Swipe down from top 18% = Minimize / Exit player (#12)
 * - Two-finger quick tap = Play/Pause toggle (#12)
 * - Double-tap left/center/right = -step / Play-Pause / +step
 * - Pinch-to-zoom & pan video inside libmpv shader (keeps subtitles razor-sharp)
 * - Subtitle zone (bottom 26%): pinch = resize, vertical drag = move, horizontal swipe = prev/next line
 * - Long press = temporary 2.0x speed boost
 */
@Composable
fun PlayerGestureOverlay(
    modifier: Modifier = Modifier,
    isLocked: Boolean,
    seekStepSec: Int,
    doubleTapEnabled: Boolean,
    allowVolumeBoost: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    currentVolume: Int,
    currentBrightness: Float,
    currentZoom: Float,
    currentPanX: Float,
    currentPanY: Float,
    currentSubScale: Float,
    currentSubPosY: Int,
    currentSpeed: Float,
    hasActiveSubtitle: Boolean,
    onSingleTap: () -> Unit,
    onDoubleTapCenter: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long, Boolean) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onZoomPanChange: (Float, Float, Float) -> Unit,
    onSubScaleChange: (Float) -> Unit,
    onSubPosChange: (Int) -> Unit,
    onJumpSubLine: (Boolean) -> Unit,
    onTempSpeedChange: (Float) -> Unit,
    onSwipeDownToMinimize: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current

    val positionRef by rememberUpdatedState(currentPositionMs)
    val durationRef by rememberUpdatedState(durationMs)
    val volumeRef by rememberUpdatedState(currentVolume)
    val brightnessRef by rememberUpdatedState(currentBrightness)
    val zoomRef by rememberUpdatedState(currentZoom)
    val panXRef by rememberUpdatedState(currentPanX)
    val panYRef by rememberUpdatedState(currentPanY)
    val subScaleRef by rememberUpdatedState(currentSubScale)
    val subPosRef by rememberUpdatedState(currentSubPosY)
    val speedRef by rememberUpdatedState(currentSpeed)
    val hasSubRef by rememberUpdatedState(hasActiveSubtitle)
    val lockedRef by rememberUpdatedState(isLocked)
    val maxVolRef by rememberUpdatedState(if (allowVolumeBoost) 200 else 100)
    val doubleTapRef by rememberUpdatedState(doubleTapEnabled)
    val stepMsRef by rememberUpdatedState(seekStepSec * 1000L)

    var activeHud by remember { mutableStateOf(ActiveGestureHud.NONE) }
    var hudBrightness by remember { mutableFloatStateOf(currentBrightness) }
    var hudVolume by remember { mutableIntStateOf(currentVolume) }
    var hudSeekTargetMs by remember { mutableLongStateOf(0L) }
    var hudSeekDeltaMs by remember { mutableLongStateOf(0L) }
    var hudZoom by remember { mutableFloatStateOf(1f) }
    var hudSubScale by remember { mutableFloatStateOf(1f) }
    var hudSubPos by remember { mutableIntStateOf(95) }

    var doubleTapIndicator by remember { mutableStateOf<Pair<Boolean, Int>?>(null) } // forward, accumulated sec
    var doubleTapCounter by remember { mutableIntStateOf(0) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapZone by remember { mutableIntStateOf(-1) } // 0=left, 1=center, 2=right
    var pendingSingleTapJob by remember { mutableStateOf(false) }

    // Clear double-tap ripple after brief pause
    LaunchedEffect(doubleTapCounter) {
        if (doubleTapCounter > 0) {
            delay(650L)
            doubleTapIndicator = null
        }
    }

    // Delayed single-tap dispatch so double-taps don't flicker controls
    LaunchedEffect(pendingSingleTapJob, lastTapTimeMs) {
        if (pendingSingleTapJob) {
            delay(230L)
            if (System.currentTimeMillis() - lastTapTimeMs >= 220L) {
                onSingleTap()
            }
            pendingSingleTapJob = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val viewW = size.width.toFloat().coerceAtLeast(1f)
                    val viewH = size.height.toFloat().coerceAtLeast(1f)
                    val slop = viewConfiguration.touchSlop

                    if (lockedRef) {
                        // Consume quietly and reveal unlock pill on tap
                        var moved = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.none { it.pressed }) break
                            if ((ev.changes.first().position - down.position).getDistance() > slop) moved = true
                        }
                        if (!moved) onSingleTap()
                        return@awaitEachGesture
                    }

                    val downX = down.position.x
                    val downY = down.position.y
                    val inTopMinimizeBand = downY <= viewH * 0.18f
                    val inSubZone = hasSubRef && downY >= viewH * 0.74f
                    val inLeftSide = downX < viewW * 0.42f
                    val inRightSide = downX > viewW * 0.58f

                    val startBright = if (brightnessRef in 0f..1f) brightnessRef else 0.5f
                    val startVol = volumeRef
                    val startPos = positionRef
                    var startZoom = zoomRef
                    var startPanX = panXRef
                    var startPanY = panYRef
                    var startSubScale = subScaleRef
                    val startSubPos = subPosRef

                    val downTime = System.currentTimeMillis()
                    var dragMode = ActiveDragMode.UNDECIDED
                    var totalDx = 0f
                    var totalDy = 0f
                    var movedPastSlop = false
                    var sawTwoFingers = false
                    var multiTouchZoomed = false
                    var longPressTriggered = false
                    var savedSpeed = speedRef
                    var latestSeekTarget = startPos

                    while (true) {
                        val event = withTimeoutOrNull(if (!movedPastSlop && !longPressTriggered) 460L else 10_000L) {
                            awaitPointerEvent()
                        }

                        if (event == null) {
                            // Long press activated (temporary 2.0x speed boost)
                            if (!movedPastSlop && !longPressTriggered) {
                                longPressTriggered = true
                                savedSpeed = speedRef
                                onTempSpeedChange(2.0f)
                                activeHud = ActiveGestureHud.SPEED_BOOST
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            continue
                        }

                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            sawTwoFingers = true
                            movedPastSlop = true
                            val zoomFactor = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (abs(zoomFactor - 1f) > 0.015f || pan.getDistance() > slop * 0.8f) {
                                multiTouchZoomed = true
                                if (dragMode == ActiveDragMode.UNDECIDED) {
                                    val avgY = pressed.map { it.position.y }.average().toFloat()
                                    dragMode = if (hasSubRef && avgY >= viewH * 0.70f) {
                                        ActiveDragMode.PINCH_SUB
                                    } else {
                                        ActiveDragMode.PINCH_VIDEO
                                    }
                                }
                                if (dragMode == ActiveDragMode.PINCH_SUB) {
                                    startSubScale = (startSubScale * zoomFactor).coerceIn(0.4f, 3.0f)
                                    hudSubScale = startSubScale
                                    activeHud = ActiveGestureHud.SUB_SCALE
                                    onSubScaleChange(startSubScale)
                                } else {
                                    startZoom = (startZoom * zoomFactor).coerceIn(0.5f, 4.0f)
                                    if (startZoom > 1.02f) {
                                        startPanX = (startPanX + pan.x / viewW).coerceIn(-1f, 1f)
                                        startPanY = (startPanY + pan.y / viewH).coerceIn(-1f, 1f)
                                    } else {
                                        startPanX = 0f
                                        startPanY = 0f
                                    }
                                    hudZoom = startZoom
                                    activeHud = ActiveGestureHud.ZOOM
                                    onZoomPanChange(startZoom, startPanX, startPanY)
                                }
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            continue
                        }

                        if (longPressTriggered) continue

                        val change = pressed.first()
                        val delta = change.position - down.position
                        totalDx = delta.x
                        totalDy = delta.y

                        if (dragMode == ActiveDragMode.UNDECIDED && (abs(totalDx) > slop || abs(totalDy) > slop)) {
                            movedPastSlop = true
                            val horizontal = abs(totalDx) > abs(totalDy) * 1.15f
                            dragMode = when {
                                inTopMinimizeBand && !horizontal && totalDy > slop * 1.6f -> ActiveDragMode.MINIMIZE
                                inSubZone && horizontal -> ActiveDragMode.SUB_SWIPE
                                inSubZone && !horizontal -> ActiveDragMode.SUB_POS
                                horizontal -> ActiveDragMode.SEEK
                                inLeftSide -> ActiveDragMode.BRIGHTNESS
                                inRightSide -> ActiveDragMode.VOLUME
                                else -> ActiveDragMode.VOLUME
                            }
                        }

                        when (dragMode) {
                            ActiveDragMode.BRIGHTNESS -> {
                                val next = (startBright - totalDy / (viewH * 0.65f)).coerceIn(0.01f, 1f)
                                hudBrightness = next
                                activeHud = ActiveGestureHud.BRIGHTNESS
                                onBrightnessChange(next)
                                change.consume()
                            }
                            ActiveDragMode.VOLUME -> {
                                val maxVol = maxVolRef
                                val deltaVol = ((-totalDy / (viewH * 0.65f)) * maxVol).toInt()
                                val next = (startVol + deltaVol).coerceIn(0, maxVol)
                                hudVolume = next
                                activeHud = ActiveGestureHud.VOLUME
                                onVolumeChange(next)
                                change.consume()
                            }
                            ActiveDragMode.SEEK -> {
                                val dur = durationRef
                                val scrubSpanMs = if (dur > 0L) minOf(dur, 180_000L).coerceAtLeast(60_000L) else 90_000L
                                val deltaMs = ((totalDx / viewW) * scrubSpanMs).toLong()
                                latestSeekTarget = if (dur > 0L) (startPos + deltaMs).coerceIn(0L, dur) else (startPos + deltaMs).coerceAtLeast(0L)
                                hudSeekDeltaMs = latestSeekTarget - startPos
                                hudSeekTargetMs = latestSeekTarget
                                activeHud = ActiveGestureHud.SEEK
                                change.consume()
                            }
                            ActiveDragMode.SUB_POS -> {
                                val nextPos = (startSubPos + (totalDy / (viewH * 0.45f) * 60f).toInt()).coerceIn(10, 100)
                                hudSubPos = nextPos
                                activeHud = ActiveGestureHud.SUB_POS
                                onSubPosChange(nextPos)
                                change.consume()
                            }
                            ActiveDragMode.SUB_SWIPE -> {
                                change.consume()
                            }
                            ActiveDragMode.MINIMIZE -> {
                                change.consume()
                            }
                            else -> Unit
                        }
                    }

                    // Pointer lifted — finalize gesture
                    if (longPressTriggered) {
                        onTempSpeedChange(savedSpeed)
                        activeHud = ActiveGestureHud.NONE
                        return@awaitEachGesture
                    }

                    // Two-finger quick tap -> Play/Pause toggle (#12)
                    if (sawTwoFingers && !multiTouchZoomed && System.currentTimeMillis() - downTime < 340L) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDoubleTapCenter()
                        activeHud = ActiveGestureHud.NONE
                        return@awaitEachGesture
                    }

                    when (dragMode) {
                        ActiveDragMode.MINIMIZE -> {
                            if (totalDy > viewH * 0.14f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSwipeDownToMinimize()
                            }
                        }
                        ActiveDragMode.SEEK -> {
                            onSeekTo(latestSeekTarget, false)
                        }
                        ActiveDragMode.SUB_SWIPE -> {
                            if (abs(totalDx) > 54f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onJumpSubLine(totalDx > 0f)
                            }
                        }
                        ActiveDragMode.UNDECIDED -> {
                            val now = System.currentTimeMillis()
                            if (now - downTime < 350L) {
                                val zone = when {
                                    downX < viewW * 0.34f -> 0
                                    downX > viewW * 0.66f -> 2
                                    else -> 1
                                }
                                if (doubleTapRef && now - lastTapTimeMs < 260L && lastTapZone == zone) {
                                    pendingSingleTapJob = false
                                    lastTapTimeMs = 0L
                                    when (zone) {
                                        0 -> {
                                            val prev = if (doubleTapIndicator?.first == false) doubleTapIndicator?.second ?: 0 else 0
                                            doubleTapIndicator = false to (prev + seekStepSec)
                                            doubleTapCounter++
                                            onSeekBy(-stepMsRef)
                                        }
                                        2 -> {
                                            val prev = if (doubleTapIndicator?.first == true) doubleTapIndicator?.second ?: 0 else 0
                                            doubleTapIndicator = true to (prev + seekStepSec)
                                            doubleTapCounter++
                                            onSeekBy(stepMsRef)
                                        }
                                        else -> onDoubleTapCenter()
                                    }
                                } else {
                                    lastTapTimeMs = now
                                    lastTapZone = zone
                                    pendingSingleTapJob = true
                                }
                            }
                        }
                        else -> Unit
                    }

                    activeHud = ActiveGestureHud.NONE
                }
            },
    ) {
        val palette = LocalBitStreamPalette.current
        val hudBg = if (palette.isDark) VeyraColors.GlassBg else Color(0xF0FFFFFF)

        // Vertical Brightness HUD
        AnimatedVisibility(
            visible = activeHud == ActiveGestureHud.BRIGHTNESS,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 40.dp),
        ) {
            VerticalMeterHud(
                icon = { Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, tint = VeyraColors.Cyan, modifier = Modifier.size(20.dp)) },
                fraction = hudBrightness,
                accent = VeyraColors.Cyan,
                label = "${(hudBrightness * 100).toInt()}%",
            )
        }

        // Vertical Volume HUD (turns Amber above 100% software boost!)
        AnimatedVisibility(
            visible = activeHud == ActiveGestureHud.VOLUME,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 40.dp),
        ) {
            val isBoosted = hudVolume > 100
            VerticalMeterHud(
                icon = {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = if (isBoosted) VeyraColors.Amber else VeyraColors.Cyan,
                        modifier = Modifier.size(20.dp),
                    )
                },
                fraction = (hudVolume / 200f).coerceIn(0f, 1f),
                accent = if (isBoosted) VeyraColors.Amber else VeyraColors.Cyan,
                label = "$hudVolume%",
            )
        }

        // Fine Scrubbing Seek Preview
        AnimatedVisibility(
            visible = activeHud == ActiveGestureHud.SEEK,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(hudBg)
                    .border(1.dp, palette.hairlineStrong, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = formatDeltaMs(hudSeekDeltaMs),
                    color = VeyraColors.ProgressOrange,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${formatMs(hudSeekTargetMs)} / ${formatMs(durationMs)}",
                    color = VeyraColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        // Zoom / Subtitle Scale / Subtitle Position / 2x Speed Pill
        AnimatedVisibility(
            visible = activeHud == ActiveGestureHud.ZOOM ||
                activeHud == ActiveGestureHud.SUB_SCALE ||
                activeHud == ActiveGestureHud.SUB_POS ||
                activeHud == ActiveGestureHud.SPEED_BOOST,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 36.dp),
        ) {
            val (text, color) = when (activeHud) {
                ActiveGestureHud.ZOOM -> "Zoom ${(hudZoom * 100).toInt()}%" to VeyraColors.Cyan
                ActiveGestureHud.SUB_SCALE -> "Subtitle Size ${(hudSubScale * 100).toInt()}%" to VeyraColors.Cyan
                ActiveGestureHud.SUB_POS -> "Subtitle Position $hudSubPos%" to VeyraColors.Cyan
                ActiveGestureHud.SPEED_BOOST -> "2.0× Speed" to VeyraColors.Amber
                else -> "" to VeyraColors.Cyan
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(hudBg)
                    .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (activeHud == ActiveGestureHud.SUB_SCALE || activeHud == ActiveGestureHud.SUB_POS) {
                    Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                }
                Text(text, color = color, style = MaterialTheme.typography.labelMedium)
            }
        }

        // Double-Tap Seek Ripples
        doubleTapIndicator?.let { (forward, seconds) ->
            Box(
                modifier = Modifier
                    .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 56.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(hudBg)
                    .border(1.dp, VeyraColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!forward) {
                        Icon(Icons.Rounded.FastRewind, contentDescription = null, tint = VeyraColors.ProgressOrange)
                    }
                    Text(
                        text = if (forward) "+${seconds}s" else "-${seconds}s",
                        color = VeyraColors.TextPrimary,
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    )
                    if (forward) {
                        Icon(Icons.Rounded.FastForward, contentDescription = null, tint = VeyraColors.ProgressOrange)
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalMeterHud(
    icon: @Composable () -> Unit,
    fraction: Float,
    accent: Color,
    label: String,
) {
    val palette = LocalBitStreamPalette.current
    val hudBg = if (palette.isDark) VeyraColors.GlassBg else Color(0xF0FFFFFF)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(hudBg)
            .border(1.dp, palette.hairlineStrong, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(110.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(palette.progressTrack),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(fraction.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            color = accent,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
