package app.veyra.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * BitStream monochrome OLED palette matching the official design mockups:
 * pure #000000 canvas, #12151A / #161A20 elevated cards with subtle hairline borders,
 * solid crisp white active pills & controls with dark #0C0E12 foreground text.
 */
object VeyraColors {
    val Black = Color(0xFF000000)
    val DeepSlate = Color(0xFF0A0C10)
    val Surface1 = Color(0xFF12151A)
    val Surface2 = Color(0xFF161A20)
    val Surface3 = Color(0xFF20252E)
    val Hairline = Color(0x1CFFFFFF)
    val HairlineStrong = Color(0x2EFFFFFF)

    // Primary high-contrast white accent (replaces old cyan across UI)
    val Accent = Color(0xFFFFFFFF)
    val OnAccent = Color(0xFF0C0E12)
    val AccentSoft = Color(0x1FFFFFFF)

    // Semantic accents (kept restrained & cinema-grade)
    val Cyan = Color(0xFFFFFFFF)       // Unified white accent alias
    val CyanMuted = Color(0x1FFFFFFF)
    val Amber = Color(0xFFE9C46A)      // HDR / 200% boost warning
    val AmberMuted = Color(0x26E9C46A)
    val Emerald = Color(0xFF5AD19A)    // HW+ / completed subtle indicator
    val Rose = Color(0xFFE06C6C)       // Danger / Clear history / Lock
    val LiveRed = Color(0xFFFF5A5F)    // Live TV badge

    // Audio card subtle tinted squares (matching Home · Audio mockup)
    val AudioBlue = Color(0xFF394454)
    val AudioPlum = Color(0xFF453756)
    val AudioSage = Color(0xFF2E433B)

    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF9AA2B1)
    val TextTertiary = Color(0xFF697180)
    val OverlayScrim = Color(0xC2000000)
    val GlassBg = Color(0xE014181F)
    val FloatingBar = Color(0xDE14181E)
}

private val OledColorScheme = darkColorScheme(
    primary = VeyraColors.Accent,
    onPrimary = VeyraColors.OnAccent,
    primaryContainer = VeyraColors.AccentSoft,
    onPrimaryContainer = VeyraColors.Accent,
    secondary = VeyraColors.Amber,
    onSecondary = Color(0xFF1A1200),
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
        fontWeight = FontWeight.SemiBold,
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
        letterSpacing = 0.5.sp,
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
