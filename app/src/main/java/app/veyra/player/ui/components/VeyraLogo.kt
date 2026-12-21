package app.veyra.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Pixel Play mark for BitStream: 4-column right-pointing triangle of rounded pixel squares
 * fading from pure white on the left to muted slate on the right inside a dark rounded squircle.
 */
@Composable
fun BitStreamLogoMark(
    modifier: Modifier = Modifier,
    withSquircleBackground: Boolean = true,
) {
    val content: @Composable () -> Unit = {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pitch = minOf(w, h) * 0.098f
            val dot = pitch * 0.80f
            val radius = dot * 0.24f

            val totalH = 6f * pitch + dot
            val totalW = 3f * pitch + dot
            val startX = (w - totalW) * 0.54f
            val startY = (h - totalH) * 0.5f

            val columns = listOf(
                Triple(0, 0..6, Color(0xFFFFFFFF)),
                Triple(1, 1..5, Color(0xFFCBD1DA)),
                Triple(2, 2..4, Color(0xFF9198A4)),
                Triple(3, 3..3, Color(0xFF5E6572)),
            )
            columns.forEach { (col, rows, color) ->
                val x = startX + col * pitch
                rows.forEach { row ->
                    val y = startY + row * pitch
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(dot, dot),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            }
        }
    }

    if (withSquircleBackground) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(26))
                .background(Color(0xFF171A20))
                .border(0.75.dp, Color(0x1FFFFFFF), RoundedCornerShape(26)),
        ) {
            content()
        }
    } else {
        Box(modifier = modifier) { content() }
    }
}
