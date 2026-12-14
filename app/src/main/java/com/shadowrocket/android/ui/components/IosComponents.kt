package com.shadowrocket.android.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.ui.theme.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Renders an exact glyph from iOS Shadowrocket.ttf.
 */
@Composable
fun ShadowrocketIcon(
    glyph: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 22.sp,
    tint: Color = LocalShadowrocketColors.current.iconTint
) {
    Text(
        text = glyph,
        fontFamily = ShadowrocketFonts.Icons,
        fontSize = size,
        lineHeight = size,
        color = tint,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

private val flagBitmapCache = ConcurrentHashMap<String, ImageBitmap>()

/**
 * Renders the exact iOS FlagKit PNG bundled in assets/flags/.
 */
@Composable
fun FlagKitImage(
    flagCode: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val normalized = flagCode.uppercase().ifBlank { "WW" }
    val bitmap = remember(normalized) {
        flagBitmapCache[normalized] ?: run {
            val decoded = runCatching {
                val stream = runCatching { context.assets.open("flags/$normalized.png") }.getOrNull()
                    ?: context.assets.open("flags/WW.png")
                stream.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            }.getOrNull()
            if (decoded != null) {
                flagBitmapCache[normalized] = decoded
            }
            decoded
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = normalized,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(width = 26.dp, height = 19.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .border(0.5.dp, Color.Black.copy(alpha = 0.14f), RoundedCornerShape(2.5.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(width = 26.dp, height = 19.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(LocalShadowrocketColors.current.iconTint.copy(alpha = 0.14f))
                .border(0.5.dp, Color.Black.copy(alpha = 0.14f), RoundedCornerShape(2.5.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = normalized.take(2),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = LocalShadowrocketColors.current.iconTint
            )
        }
    }
}

/**
 * Exact iOS UINavigationBar matching DLWNavigationBar (solid #2473BD light / #1F1F1F dark,
 * 44dp compact height, bold 18sp centered title, white left/right action buttons).
 */
@Composable
fun IosNavigationBar(
    title: String,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    backLabel: String = "返回",
    leftContent: (@Composable RowScope.() -> Unit)? = null,
    rightContent: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = LocalShadowrocketColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.navBar)
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 6.dp)
        ) {
            // Left Slot
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBackClick != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onBackClick)
                            .padding(end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = "Back",
                            tint = colors.navBarText,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = backLabel,
                            color = colors.navBarText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier.offset(x = (-4).dp)
                        )
                    }
                } else if (leftContent != null) {
                    leftContent()
                }
            }

            // Centered Title (exact 18pt bold from DLWHomeViewController.setupTitleView)
            Text(
                text = title,
                color = colors.navBarText,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 72.dp)
            )

            // Right Slot
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (rightContent != null) {
                    rightContent()
                }
            }
        }
    }
}

@Composable
fun IosNavIconButton(
    glyph: String,
    contentDescription: String,
    onClick: () -> Unit,
    size: TextUnit = 24.sp
) {
    val colors = LocalShadowrocketColors.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        ShadowrocketIcon(
            glyph = glyph,
            size = size,
            tint = colors.navBarText
        )
    }
}

@Composable
fun IosNavTextButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val colors = LocalShadowrocketColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) colors.navBarText else colors.navBarText.copy(alpha = 0.45f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Exact 4-Tab iOS UITabBar from DLWTabBarViewController:
 * 首页 (\uE928), 配置 (\uE963), 数据 (\uE964), 设置 (\uE94B).
 */
enum class MainTab(val title: String, val iconGlyph: String) {
    HOME("首页", ShadowrocketIcons.TAB_HOME),
    CONFIG("配置", ShadowrocketIcons.TAB_CONFIG),
    DATA("数据", ShadowrocketIcons.TAB_DATA),
    SETTINGS("设置", ShadowrocketIcons.TAB_SETTINGS)
}

@Composable
fun IosTabBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.tabBar)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.tabBarBorder)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val tint by animateColorAsState(
                    targetValue = if (selected) colors.tabBarSelected else colors.tabBarUnselected,
                    animationSpec = tween(durationMillis = 160),
                    label = "tabTint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = when {
                        isPressed -> 0.86f
                        selected -> 1.04f
                        else -> 1.0f
                    },
                    animationSpec = IosMotion.bouncySpring(),
                    label = "tabScale"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectTab(tab)
                            }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    ShadowrocketIcon(
                        glyph = tab.iconGlyph,
                        size = 22.sp,
                        tint = tint,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.title,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        color = tint
                    )
                }
            }
        }
    }
}

/**
 * Pixel-accurate iOS UISwitch (51dp x 31dp capsule, onTintColor = appButtonIconColor #2473BD)
 * with authentic spring physics, press-stretch thumb, and haptic feedback.
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.iconTint else colors.switchOffTrack,
        animationSpec = tween(durationMillis = 200),
        label = "switchTrack"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (isPressed) 32.dp else 27.dp,
        animationSpec = IosMotion.snappySpring(),
        label = "switchThumbWidth"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) (47.dp - thumbWidth) else 0.dp,
        animationSpec = IosMotion.snappySpring(),
        label = "switchThumbOffset"
    )

    Box(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(RoundedCornerShape(15.5.dp))
            .background(trackColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }
            )
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(width = thumbWidth, height = 27.dp)
                .shadow(elevation = 2.dp, shape = RoundedCornerShape(13.5.dp))
                .clip(RoundedCornerShape(13.5.dp))
                .background(Color.White)
        )
    }
}

/**
 * Exact iOS UITableViewCellAccessoryDetailButton: blue circle with centered "i".
 */
@Composable
fun IosInfoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(21.dp)) {
            val stroke = 1.4.dp.toPx()
            drawCircle(
                color = colors.iconTint,
                radius = (size.minDimension - stroke) / 2f,
                style = Stroke(width = stroke)
            )
            // Dot of 'i'
            drawCircle(
                color = colors.iconTint,
                radius = 1.15.dp.toPx(),
                center = Offset(size.width / 2f, size.height * 0.30f)
            )
            // Stem of 'i'
            drawLine(
                color = colors.iconTint,
                start = Offset(size.width / 2f, size.height * 0.44f),
                end = Offset(size.width / 2f, size.height * 0.72f),
                strokeWidth = 1.7.dp.toPx()
            )
        }
    }
}

@Composable
fun IosDisclosureChevron(modifier: Modifier = Modifier) {
    val colors = LocalShadowrocketColors.current
    Icon(
        imageVector = Icons.Default.ChevronRight,
        contentDescription = null,
        tint = colors.disclosureChevron,
        modifier = modifier.size(20.dp)
    )
}

@Composable
fun IosCheckmark(modifier: Modifier = Modifier) {
    val colors = LocalShadowrocketColors.current
    Icon(
        imageVector = Icons.Default.Check,
        contentDescription = "Selected",
        tint = colors.iconTint,
        modifier = modifier.size(20.dp)
    )
}

/**
 * Exact iOS UITableViewSection supporting both:
 * - Modern InsetGrouped (rounded 10dp cards, 16dp horizontal inset)
 * - Legacy Style (full-width edge-to-edge white cells with top/bottom 0.5dp hairlines)
 */
@Composable
fun IosGroupedSection(
    modifier: Modifier = Modifier,
    headerTitle: String? = null,
    headerContent: (@Composable RowScope.() -> Unit)? = null,
    footerTitle: String? = null,
    topSpacing: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalShadowrocketColors.current
    val legacy = LocalLegacyStyle.current
    val horizontalPad = if (legacy) 0.dp else 16.dp
    val corner = if (legacy) 0.dp else 10.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topSpacing)
    ) {
        if (headerTitle != null || headerContent != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (legacy) 16.dp else 32.dp,
                        end = if (legacy) 12.dp else 20.dp,
                        bottom = 6.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (headerTitle != null) {
                    Text(
                        text = headerTitle,
                        fontSize = 13.sp,
                        color = colors.headerFooterText,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                if (headerContent != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, content = headerContent)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad)
                .clip(RoundedCornerShape(corner))
                .background(colors.cellBackground)
        ) {
            if (legacy) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(colors.separator)
                )
            }
            content()
            if (legacy) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(colors.separator)
                )
            }
        }

        if (footerTitle != null) {
            Text(
                text = footerTitle,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = colors.headerFooterText,
                modifier = Modifier.padding(
                    start = if (legacy) 16.dp else 32.dp,
                    end = if (legacy) 16.dp else 32.dp,
                    top = 6.dp
                )
            )
        }
    }
}

@Composable
fun IosDivider(
    startIndent: Dp = 54.dp
) {
    val colors = LocalShadowrocketColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(0.5.dp)
            .background(colors.separator)
    )
}

/**
 * Exact iOS RETableViewItem / UITableViewCell matching Shadowrocket 2.2.92.
 */
@Composable
fun IosTableRow(
    title: String,
    modifier: Modifier = Modifier,
    iconGlyph: String? = null,
    iconSize: TextUnit = 21.sp,
    detailText: String? = null,
    subtitleText: String? = null,
    titleColor: Color? = null,
    showChevron: Boolean = false,
    showInfoButton: Boolean = false,
    showCheckmark: Boolean = false,
    showOrangeDot: Boolean = false,
    onClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = LocalShadowrocketColors.current
    val clickableMod = if (onClick != null) modifier.clickable(onClick = onClick) else modifier

    Row(
        modifier = clickableMod
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (subtitleText != null) 54.dp else 46.dp)
            .padding(
                start = if (showOrangeDot) 6.dp else 16.dp,
                end = if (showInfoButton) 8.dp else 14.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showOrangeDot) {
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.defaultDot)
            )
        }

        if (iconGlyph != null) {
            Box(
                modifier = Modifier.width(28.dp),
                contentAlignment = Alignment.Center
            ) {
                ShadowrocketIcon(
                    glyph = iconGlyph,
                    size = iconSize,
                    tint = colors.iconTint
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.5.sp,
                color = titleColor ?: colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitleText != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleText,
                    fontSize = 12.sp,
                    color = colors.textDetail,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (detailText != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = detailText,
                fontSize = 15.5.sp,
                color = colors.textDetail,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }

        if (showCheckmark) {
            Spacer(modifier = Modifier.width(6.dp))
            IosCheckmark()
        }

        if (showInfoButton) {
            Spacer(modifier = Modifier.width(2.dp))
            IosInfoButton(onClick = { onInfoClick?.invoke() ?: onClick?.invoke() })
        } else if (showChevron) {
            Spacer(modifier = Modifier.width(4.dp))
            IosDisclosureChevron()
        }
    }
}
