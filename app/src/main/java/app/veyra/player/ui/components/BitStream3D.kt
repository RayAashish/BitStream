package app.veyra.player.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.veyra.player.ui.theme.LocalBitStreamPalette

/**
 * Tactile 3D sculpted floating popup menu for sorting, file/folder actions,
 * settings overflow, and player overflow in both Dark OLED and Light modes.
 */
@Composable
fun BitStream3DDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 176.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    val bevelColor = if (palette.isDark) Color(0xFF07090D) else Color(0xFFC8D0DE)
    val faceBrush = if (palette.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF2D3543), Color(0xFF1A1F28), Color(0xFF13161D)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF5F7FB), Color(0xFFE7ECF4)))
    }
    val rimBrush = if (palette.isDark) {
        Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x1EFFFFFF), Color(0x0DFFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0x28000000), Color(0x18000000)))
    }
    val shape = RoundedCornerShape(20.dp)

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = minWidth, max = 260.dp)
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            // Lower 3D bevel base
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = 4.dp)
                    .shadow(if (palette.isDark) 14.dp else 10.dp, shape, ambientColor = Color(0x55000000), spotColor = Color(0x55000000))
                    .clip(shape)
                    .background(bevelColor),
            )
            // Raised sculpted face
            Column(
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .clip(shape)
                    .background(faceBrush)
                    .border(1.dp, rimBrush, shape)
                    .padding(vertical = 6.dp, horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content,
            )
        }
    }
}

@Composable
fun BitStream3DMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    selected: Boolean = false,
    destructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalBitStreamPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shiftY by animateDpAsState(if (pressed) 1.5.dp else 0.dp, spring(stiffness = 700f), label = "miY")

    val rowBg = when {
        selected -> palette.progressOrange.copy(alpha = if (palette.isDark) 0.16f else 0.14f)
        destructive && pressed -> palette.danger.copy(alpha = 0.18f)
        pressed -> if (palette.isDark) Color(0x22FFFFFF) else Color(0x14000000)
        else -> Color.Transparent
    }
    val textColor = when {
        destructive -> palette.danger
        selected -> palette.progressOrange
        else -> palette.textPrimary
    }
    val iconTint = when {
        destructive -> palette.danger
        selected -> palette.progressOrange
        else -> palette.textSecondary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = shiftY)
            .clip(RoundedCornerShape(13.dp))
            .background(rowBg)
            .border(
                width = if (selected) 0.75.dp else 0.dp,
                color = if (selected) palette.progressOrange.copy(alpha = 0.45f) else Color.Transparent,
                shape = RoundedCornerShape(13.dp),
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected || destructive) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.sp,
            ),
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun BitStream3DMenuDivider() {
    val palette = LocalBitStreamPalette.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        thickness = 0.75.dp,
        color = palette.hairline,
    )
}

/**
 * Tactile 3D beveled dialog shell used across Delete/Recycle Bin confirmation,
 * Rename, Add Stream, Orientation, Language, and Settings modals.
 */
@Composable
fun BitStream3DDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    val shape = RoundedCornerShape(26.dp)
    val bevelColor = if (palette.isDark) Color(0xFF07090D) else Color(0xFFC2CBD9)
    val faceBrush = if (palette.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF282F3D), Color(0xFF171B23), Color(0xFF12151C)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF6F8FC), Color(0xFFE9EEF5)))
    }
    val rimBrush = if (palette.isDark) {
        Brush.verticalGradient(listOf(Color(0x52FFFFFF), Color(0x1CFFFFFF), Color(0x0AFFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0x28000000), Color(0x14000000)))
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = 5.dp)
                    .shadow(if (palette.isDark) 20.dp else 14.dp, shape, ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
                    .clip(shape)
                    .background(bevelColor),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 5.dp)
                    .clip(shape)
                    .background(faceBrush)
                    .border(1.dp, rimBrush, shape)
                    .padding(horizontal = 22.dp, vertical = 20.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(14.dp))
                content()
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    buttons()
                }
            }
        }
    }
}

/**
 * Reusable tactile 3D pill button with spring press dip, bevel lip, and specular border.
 */
@Composable
fun BitStream3DPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    primary: Boolean = false,
    destructive: Boolean = false,
) {
    val palette = LocalBitStreamPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shiftY by animateDpAsState(if (pressed) 2.5.dp else 0.dp, spring(stiffness = 650f), label = "pill3dY")
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = 650f), label = "pill3dS")
    val shape = RoundedCornerShape(999.dp)

    val (faceBrush, bevelColor, textColor, rimBrush) = when {
        !enabled -> listOf(
            Brush.verticalGradient(listOf(palette.surface2, palette.surface1)),
            if (palette.isDark) Color(0xFF0A0D12) else Color(0xFFD5DCE6),
            palette.textTertiary,
            Brush.verticalGradient(listOf(palette.hairline, palette.hairline)),
        )
        destructive -> listOf(
            Brush.verticalGradient(listOf(Color(0xFFEF6A6A), Color(0xFFD64545), Color(0xFFB73232))),
            Color(0xFF7B1F1F),
            Color.White,
            Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x22000000))),
        )
        primary && palette.isDark -> listOf(
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF0F3F8), Color(0xFFD7DCE6))),
            Color(0xFF9EA5B5),
            Color(0xFF0C0E12),
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0x2A000000))),
        )
        primary && !palette.isDark -> listOf(
            Brush.verticalGradient(listOf(Color(0xFF282E3A), Color(0xFF141820), Color(0xFF0A0C10))),
            Color(0xFF040507),
            Color.White,
            Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x18000000))),
        )
        palette.isDark -> listOf(
            Brush.verticalGradient(listOf(Color(0xFF394252), Color(0xFF222833), Color(0xFF181C24))),
            Color(0xFF090B10),
            Color.White,
            Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF))),
        )
        else -> listOf(
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF2F5FA), Color(0xFFE3E8F1))),
            Color(0xFFC2CBD9),
            palette.textPrimary,
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0x24000000))),
        )
    }

    @Suppress("UNCHECKED_CAST")
    val fBrush = faceBrush as Brush
    val bColor = bevelColor as Color
    val tColor = textColor as Color
    val rBrush = rimBrush as Brush

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale },
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 3.dp)
                .clip(shape)
                .background(bColor),
        )
        Row(
            modifier = Modifier
                .offset(y = shiftY)
                .padding(bottom = 3.dp)
                .shadow(if (pressed || !enabled) 1.dp else 4.dp, shape, clip = false)
                .clip(shape)
                .background(fBrush)
                .border(0.85.dp, rBrush, shape)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = tColor, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, color = tColor, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp))
        }
    }
}

/**
 * Unified 3D card wrapper for Settings groups and floating toolbars so mini-panels share one cohesive tactile feel.
 */
@Composable
fun BitStream3DCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    bevelHeight: Dp = 3.5.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalBitStreamPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val bevelColor = if (palette.isDark) Color(0xFF07090D) else Color(0xFFC8D0DE)
    val faceBrush = if (palette.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF1A1F28), Color(0xFF13161D), Color(0xFF101318)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF9FAFD), Color(0xFFF0F3F8)))
    }
    val rimBrush = if (palette.isDark) {
        Brush.verticalGradient(listOf(Color(0x36FFFFFF), Color(0x18FFFFFF), Color(0x0CFFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0x20000000), Color(0x14000000)))
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = bevelHeight)
                .shadow(if (palette.isDark) 6.dp else 5.dp, shape, ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
                .clip(shape)
                .background(bevelColor),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = bevelHeight)
                .clip(shape)
                .background(faceBrush)
                .border(0.9.dp, rimBrush, shape)
                .padding(18.dp),
            content = content,
        )
    }
}
