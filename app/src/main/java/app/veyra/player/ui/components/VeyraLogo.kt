package app.veyra.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Official BitStream v1.3.0 logo: solid white rounded squircle with warm
 * orange-to-coral-to-blush pixel 'B' + Play triangle.
 */
@Composable
fun BitStreamLogoMark(
    modifier: Modifier = Modifier,
    withSquircleBackground: Boolean = true,
) {
    val content: @Composable () -> Unit = {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width / 108f
            val sy = size.height / 108f
            val dotW = 5.2f * sx
            val dotH = 5.2f * sy
            val r = CornerRadius(1.25f * minOf(sx, sy), 1.25f * minOf(sx, sy))

            fun px(x: Float, y: Float, c: Color) {
                drawRoundRect(c, Offset(x * sx, y * sy), Size(dotW, dotH), r)
            }

            // Pixel 'B'
            val ys = listOf(32.2f, 38.6f, 45.0f, 51.4f, 57.8f, 64.2f, 70.6f)
            ys.forEach { px(24.8f, it, Color(0xFFFF981A)) }
            listOf(32.2f, 51.4f, 70.6f).forEach {
                px(31.2f, it, Color(0xFFFF8720))
                px(37.6f, it, Color(0xFFFF7529))
            }
            listOf(38.6f, 45.0f, 57.8f, 64.2f).forEach { px(44.0f, it, Color(0xFFFC6436)) }

            // Pixel Play Triangle
            ys.forEach { px(57.6f, it, Color(0xFFF65B4B)) }
            listOf(38.6f, 45.0f, 51.4f, 57.8f, 64.2f).forEach { px(64.0f, it, Color(0xFFF87870)) }
            listOf(45.0f, 51.4f, 57.8f).forEach { px(70.4f, it, Color(0xFFFB9996)) }
            px(76.8f, 51.4f, Color(0xFFFDBDBE))
        }
    }

    if (withSquircleBackground) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(26))
                .background(Color(0xFFFFFFFF))
                .border(0.75.dp, Color(0x22000000), RoundedCornerShape(26)),
        ) {
            content()
        }
    } else {
        Box(modifier = modifier) { content() }
    }
}
