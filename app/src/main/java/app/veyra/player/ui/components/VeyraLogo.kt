package app.veyra.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path

/**
 * Crisp inline vector rendering of the Veyra dual-blade aperture play prism.
 */
@Composable
fun VeyraLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sx = size.width / 108f
        val sy = size.height / 108f

        val upperBlade = Path().apply {
            moveTo(30f * sx, 20f * sy)
            lineTo(86f * sx, 54f * sy)
            lineTo(66.5f * sx, 65.5f * sy)
            lineTo(30f * sx, 43.2f * sy)
            close()
        }
        drawPath(
            path = upperBlade,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF6BF0FF), Color(0xFF38E1FF), Color(0xFF0EA5E9)),
                start = Offset(30f * sx, 20f * sy),
                end = Offset(86f * sx, 62f * sy),
            ),
        )

        val lowerBlade = Path().apply {
            moveTo(30f * sx, 51.5f * sy)
            lineTo(59.8f * sx, 69.5f * sy)
            lineTo(30f * sx, 87.5f * sy)
            close()
        }
        drawPath(
            path = lowerBlade,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF5B6CFF), Color(0xFF229CFF), Color(0xFF38E1FF)),
                start = Offset(30f * sx, 87.5f * sy),
                end = Offset(60f * sx, 69.5f * sy),
            ),
        )
    }
}
