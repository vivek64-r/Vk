package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.InstagramOrange
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.InstagramPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipCyan
import com.example.ui.theme.VipEmerald
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldBright
import com.example.ui.theme.VipIndigo
import com.example.ui.theme.VipMagenta
import com.example.ui.theme.VipSunset
import com.example.ui.theme.VipViolet

/**
 * Curated vibrant jewel-tone gradient palettes for colorful icons across Yteem.
 */
object YteemIconGradients {
    val TasksVioletGold = listOf(VipViolet, VipIndigo, VipGold)
    val FeedMagentaSunset = listOf(VipMagenta, InstagramPink, VipSunset)
    val ChatCyanBlue = listOf(VipCyan, StatusInfo, VipIndigo)
    val WalletEmeraldGold = listOf(VipEmerald, Color(0xFF14B8A6), VipGold)

    val GoldAmber = listOf(VipGoldBright, VipGold, VipSunset)
    val RoseCoral = listOf(Color(0xFFFF4D6D), VipMagenta, VipSunset)
    val CyanIndigo = listOf(VipCyan, FacebookBlue, VipIndigo)
    val EmeraldTeal = listOf(StatusSuccess, Color(0xFF0D9488))
    val VioletPink = listOf(VipViolet, InstagramPurple, VipMagenta)
    val CrimsonRed = listOf(StatusError, Color(0xFFE11D48), VipSunset)
    val SkyRoyal = listOf(Color(0xFF38BDF8), StatusInfo, BluePrimary)
    val SunsetOrange = listOf(InstagramOrange, VipSunset, Color(0xFFEF4444))
    val TealCyan = listOf(Color(0xFF14B8A6), VipCyan)
    val WarningAmber = listOf(VipGoldBright, StatusWarning, InstagramOrange)
}

/**
 * Generates a harmonious vibrant 2-color gradient from any single semantic accent color.
 */
fun gradientFromAccent(accent: Color): List<Color> {
    val brighter = lerp(accent, Color.White, 0.22f)
    val deeper = lerp(accent, VipIndigo, 0.28f)
    return listOf(brighter, accent, deeper)
}

/**
 * Vibrant, glossy colorful icon badge for bottom navigation tabs and navigation rail items.
 * Remains colorful even when unselected (vibrant tinted squircle + rich accent icon) and
 * illuminates into a glossy multi-stop gradient pill when selected.
 */
@Composable
fun ColorfulNavTabIcon(
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    gradientColors: List<Color>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val containerWidth by animateDpAsState(
        targetValue = if (selected) 48.dp else 38.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "nav_tab_width"
    )
    val containerHeight by animateDpAsState(
        targetValue = if (selected) 36.dp else 34.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "nav_tab_height"
    )
    val iconSize by animateDpAsState(
        targetValue = if (selected) 22.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "nav_tab_icon_size"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) Color.White else accentColor,
        label = "nav_tab_icon_tint"
    )

    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .size(width = containerWidth, height = containerHeight)
            .then(
                if (selected) {
                    Modifier
                        .shadow(
                            elevation = 5.dp,
                            shape = shape,
                            ambientColor = accentColor.copy(alpha = 0.45f),
                            spotColor = accentColor.copy(alpha = 0.55f)
                        )
                        .clip(shape)
                        .background(Brush.linearGradient(gradientColors))
                        .border(
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                            shape
                        )
                } else {
                    Modifier
                        .clip(shape)
                        .background(
                            Brush.linearGradient(
                                gradientColors.map { it.copy(alpha = 0.16f) }
                            )
                        )
                        .border(
                            BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
                            shape
                        )
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Reusable vibrant gradient icon badge for top bars, headers, stat tiles, drawer sections, and buttons.
 */
@Composable
fun ColorfulIconBadge(
    icon: ImageVector,
    contentDescription: String?,
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
    containerSize: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    shape: Shape = RoundedCornerShape(12.dp),
    iconTint: Color = Color.White,
    elevated: Boolean = true
) {
    Box(
        modifier = modifier
            .size(containerSize)
            .then(
                if (elevated) {
                    Modifier.shadow(
                        elevation = 3.dp,
                        shape = shape,
                        ambientColor = gradientColors.first().copy(alpha = 0.35f),
                        spotColor = gradientColors.last().copy(alpha = 0.45f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(Brush.linearGradient(gradientColors))
            .border(BorderStroke(0.8.dp, Color.White.copy(alpha = 0.35f)), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Circular variant of [ColorfulIconBadge] for compact action buttons and avatars.
 */
@Composable
fun ColorfulCircleIconBadge(
    icon: ImageVector,
    contentDescription: String?,
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
    containerSize: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    iconTint: Color = Color.White
) {
    ColorfulIconBadge(
        icon = icon,
        contentDescription = contentDescription,
        gradientColors = gradientColors,
        modifier = modifier,
        containerSize = containerSize,
        iconSize = iconSize,
        shape = CircleShape,
        iconTint = iconTint
    )
}
