package app.veyra.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object VeyraColors {
    val Black = Color(0xFF000000)
    val DeepSlate = Color(0xFF090B0F)
    val Surface1 = Color(0xFF0E1117)
    val Surface2 = Color(0xFF161A22)
    val Surface3 = Color(0xFF1E232E)
    val Hairline = Color(0x1FFFFFFF)
    val HairlineStrong = Color(0x33FFFFFF)

    val Cyan = Color(0xFF38E1FF)
    val CyanMuted = Color(0x2638E1FF)
    val Amber = Color(0xFFFFB84D)
    val AmberMuted = Color(0x26FFB84D)
    val Emerald = Color(0xFF2AE58B)
    val Rose = Color(0xFFFF4D6A)

    val TextPrimary = Color(0xFFF3F6FA)
    val TextSecondary = Color(0xFF9BA4B5)
    val TextTertiary = Color(0xFF636D7E)
    val OverlayScrim = Color(0xB8000000)
    val GlassBg = Color(0xD90A0D12)
}

private val OledColorScheme = darkColorScheme(
    primary = VeyraColors.Cyan,
    onPrimary = Color(0xFF00141A),
    primaryContainer = VeyraColors.CyanMuted,
    onPrimaryContainer = VeyraColors.Cyan,
    secondary = VeyraColors.Amber,
    onSecondary = Color(0xFF1A1000),
    background = VeyraColors.Black,
    onBackground = VeyraColors.TextPrimary,
    surface = VeyraColors.Surface1,
    onSurface = VeyraColors.TextPrimary,
    surfaceVariant = VeyraColors.Surface2,
    onSurfaceVariant = VeyraColors.TextSecondary,
    outline = VeyraColors.Hairline,
    outlineVariant = VeyraColors.HairlineStrong,
    error = VeyraColors.Rose,
    onError = Color.White,
)

private val NonPureBlackScheme = OledColorScheme.copy(
    background = VeyraColors.DeepSlate,
    surface = VeyraColors.Surface2,
)

private val VeyraTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        color = VeyraColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.2).sp,
        color = VeyraColors.TextPrimary,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        color = VeyraColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = VeyraColors.TextSecondary,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        color = VeyraColors.TextSecondary,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun VeyraTheme(
    pureBlack: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (pureBlack) OledColorScheme else NonPureBlackScheme,
        typography = VeyraTypography,
        content = content,
    )
}
