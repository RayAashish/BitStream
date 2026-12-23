package app.veyra.player.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

enum class AppThemeMode(val label: String) {
    DARK("Dark OLED"),
    LIGHT("Light"),
    SYSTEM("System"),
    ;

    companion object {
        fun fromStored(value: String?): AppThemeMode =
            entries.firstOrNull { it.name == value } ?: DARK
    }
}

data class BitStreamPalette(
    val isDark: Boolean,
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val accent: Color,
    val onAccent: Color,
    val progressOrange: Color,
    val progressTrack: Color,
    val progressBuffered: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val danger: Color,
    val emerald: Color,
    val amber: Color,
    val liveRed: Color,
    val audioBlue: Color,
    val audioPlum: Color,
    val audioSage: Color,
    val newCardBg: Color,
    val newCardBorder: Color,
    val newCardTextSecondary: Color,
    val newBadgeBg: Color,
    val newBadgeText: Color,
)

val DarkBitStreamPalette = BitStreamPalette(
    isDark = true,
    background = Color(0xFF000000),
    surface1 = Color(0xFF12151A),
    surface2 = Color(0xFF181C24),
    surface3 = Color(0xFF232833),
    hairline = Color(0x1CFFFFFF),
    hairlineStrong = Color(0x30FFFFFF),
    accent = Color(0xFFFFFFFF),
    onAccent = Color(0xFF0C0E12),
    progressOrange = Color(0xFFFF9933),
    progressTrack = Color(0x45FFFFFF),
    progressBuffered = Color(0x73FFFFFF),
    textPrimary = Color(0xFFF5F7FA),
    textSecondary = Color(0xFF9AA2B1),
    textTertiary = Color(0xFF697180),
    danger = Color(0xFFE06C6C),
    emerald = Color(0xFF5AD19A),
    amber = Color(0xFFFFB84D),
    liveRed = Color(0xFFFF5A5F),
    audioBlue = Color(0xFF394454),
    audioPlum = Color(0xFF453756),
    audioSage = Color(0xFF2E433B),
    newCardBg = Color(0xFF282E3A),
    newCardBorder = Color(0xFF404A5E),
    newCardTextSecondary = Color(0xFFBBC3D1),
    newBadgeBg = Color(0xFFFFFFFF),
    newBadgeText = Color(0xFF0C0E12),
)

val LightBitStreamPalette = BitStreamPalette(
    isDark = false,
    background = Color(0xFFF4F6F9),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFECEFF4),
    surface3 = Color(0xFFE0E5EE),
    hairline = Color(0x18000000),
    hairlineStrong = Color(0x2B000000),
    accent = Color(0xFF0D1016),
    onAccent = Color(0xFFFFFFFF),
    progressOrange = Color(0xFFFF9933),
    progressTrack = Color(0x24000000),
    progressBuffered = Color(0x45000000),
    textPrimary = Color(0xFF0D1016),
    textSecondary = Color(0xFF525B6B),
    textTertiary = Color(0xFF7B8596),
    danger = Color(0xFFD64545),
    emerald = Color(0xFF1E9B63),
    amber = Color(0xFFC97800),
    liveRed = Color(0xFFE53935),
    audioBlue = Color(0xFF3F5168),
    audioPlum = Color(0xFF5A446E),
    audioSage = Color(0xFF355C4C),
    newCardBg = Color(0xFFFAC5B4),
    newCardBorder = Color(0xFFE6A48F),
    newCardTextSecondary = Color(0xFF4A2E25),
    newBadgeBg = Color(0xFF0D1016),
    newBadgeText = Color(0xFFFFFFFF),
)

val LocalBitStreamPalette = staticCompositionLocalOf { DarkBitStreamPalette }

/**
 * Legacy-compatible color bridge + dynamic palette accessor (`VeyraColors.palette`).
 * Cinema Player screen keeps pure dark constants via `DarkBitStreamPalette` / `FloatingBar`.
 */
object VeyraColors {
    val Black = Color(0xFF000000)
    val DeepSlate = Color(0xFF0A0C10)
    val ProgressOrange = Color(0xFFFF9933)
    val FloatingBar = Color(0xE014181E)
    val GlassBg = Color(0xE614181F)
    val OverlayScrim = Color(0xC2000000)

    // Observable dynamic aliases so Dark/Light switches propagate cleanly across Activity transitions
    var Surface1 by mutableStateOf(DarkBitStreamPalette.surface1)
    var Surface2 by mutableStateOf(DarkBitStreamPalette.surface2)
    var Surface3 by mutableStateOf(DarkBitStreamPalette.surface3)
    var Hairline by mutableStateOf(DarkBitStreamPalette.hairline)
    var HairlineStrong by mutableStateOf(DarkBitStreamPalette.hairlineStrong)
    var Accent by mutableStateOf(DarkBitStreamPalette.accent)
    var OnAccent by mutableStateOf(DarkBitStreamPalette.onAccent)
    var Cyan by mutableStateOf(DarkBitStreamPalette.accent)
    var CyanMuted by mutableStateOf(Color(0x1FFFFFFF))
    var Amber by mutableStateOf(DarkBitStreamPalette.amber)
    var Emerald by mutableStateOf(DarkBitStreamPalette.emerald)
    var Rose by mutableStateOf(DarkBitStreamPalette.danger)
    var LiveRed by mutableStateOf(DarkBitStreamPalette.liveRed)
    var AudioBlue by mutableStateOf(DarkBitStreamPalette.audioBlue)
    var AudioPlum by mutableStateOf(DarkBitStreamPalette.audioPlum)
    var AudioSage by mutableStateOf(DarkBitStreamPalette.audioSage)
    var TextPrimary by mutableStateOf(DarkBitStreamPalette.textPrimary)
    var TextSecondary by mutableStateOf(DarkBitStreamPalette.textSecondary)
    var TextTertiary by mutableStateOf(DarkBitStreamPalette.textTertiary)

    fun apply(p: BitStreamPalette) {
        Surface1 = p.surface1
        Surface2 = p.surface2
        Surface3 = p.surface3
        Hairline = p.hairline
        HairlineStrong = p.hairlineStrong
        Accent = p.accent
        OnAccent = p.onAccent
        Cyan = p.accent
        CyanMuted = if (p.isDark) Color(0x1FFFFFFF) else Color(0x14000000)
        Amber = p.amber
        Emerald = p.emerald
        Rose = p.danger
        LiveRed = p.liveRed
        AudioBlue = p.audioBlue
        AudioPlum = p.audioPlum
        AudioSage = p.audioSage
        TextPrimary = p.textPrimary
        TextSecondary = p.textSecondary
        TextTertiary = p.textTertiary
    }
}

private fun typographyFor(p: BitStreamPalette) = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp, color = p.textPrimary),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, color = p.textPrimary),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = p.textPrimary),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal, color = p.textSecondary),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, color = p.textSecondary),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, fontFeatureSettings = "tnum"),
)

@Composable
fun VeyraTheme(
    pureBlack: Boolean = true,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = forceDark || when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val palette = when {
        useDark && pureBlack -> DarkBitStreamPalette
        useDark -> DarkBitStreamPalette.copy(background = Color(0xFF0A0C10))
        else -> LightBitStreamPalette
    }
    VeyraColors.apply(palette)

    // Re-apply this Activity's palette whenever it returns to foreground (e.g. exiting dark PlayerActivity to Light library)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, palette) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                VeyraColors.apply(palette)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.progressOrange,
            onPrimary = Color(0xFF1A0D00),
            primaryContainer = Color(0x26FF9933),
            onPrimaryContainer = palette.progressOrange,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface1,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.hairline,
            outlineVariant = palette.hairlineStrong,
            error = palette.danger,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = palette.progressOrange,
            onPrimary = Color.White,
            primaryContainer = Color(0x1FFF9933),
            onPrimaryContainer = Color(0xFFB35D00),
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface1,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.hairline,
            outlineVariant = palette.hairlineStrong,
            error = palette.danger,
            onError = Color.White,
        )
    }

    CompositionLocalProvider(LocalBitStreamPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typographyFor(palette),
            content = content,
        )
    }
}
