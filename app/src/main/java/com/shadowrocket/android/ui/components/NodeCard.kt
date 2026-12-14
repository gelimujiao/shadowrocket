package com.shadowrocket.android.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.ProxyNode
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketIcons
import kotlin.math.roundToInt

/**
 * Pixel-accurate port of iOS DLWServerTableViewCell with:
 * - Authentic iOS Rubber-Band Spring Swipe-Left trailing actions: 二维码 (#FF9400), 测试 (#2473BD), 删除 (#ED402E)
 * - Long-press context menu trigger with haptic feedback
 * - Animated batch editing multi-select mode
 * - Animated 10dp Orange Dot (#FF9400), FlagKit 26x19 PNG, 16sp title + 10sp uppercase protocol,
 *   animated 12sp right-aligned ping (#45995E / #CE5747), and blue (i) info button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ServerTableRow(
    node: ProxyNode,
    isSelected: Boolean,
    isEditing: Boolean = false,
    isCheckedForEdit: Boolean = false,
    onSelect: () -> Unit,
    onInfoClick: () -> Unit,
    onDelete: () -> Unit = {},
    onShowQr: () -> Unit = {},
    onTestSingle: () -> Unit = {},
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val actionWidthDp = 64.dp
    val totalActionsPx = with(density) { (actionWidthDp * 3).toPx() }
    val maxOverDragPx = with(density) { 28.dp.toPx() }

    var rawOffset by remember(node.id, isEditing) { mutableFloatStateOf(0f) }
    var isDragging by remember(node.id, isEditing) { mutableStateOf(false) }

    val animatedOffset by animateFloatAsState(
        targetValue = if (isEditing) 0f else rawOffset,
        animationSpec = if (isDragging) tween(durationMillis = 0) else IosMotion.swipeSpring(),
        label = "swipeOffset"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(colors.cellBackground)
    ) {
        // Trailing iOS Swipe Action Buttons (revealed when swiping left)
        if (!isEditing && animatedOffset < -1f) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SwipeActionButton(
                    label = "二维码",
                    bgColor = colors.defaultDot,
                    width = actionWidthDp,
                    onClick = {
                        rawOffset = 0f
                        onShowQr()
                    }
                )
                SwipeActionButton(
                    label = "测试",
                    bgColor = colors.iconTint,
                    width = actionWidthDp,
                    onClick = {
                        rawOffset = 0f
                        onTestSingle()
                    }
                )
                SwipeActionButton(
                    label = "删除",
                    bgColor = colors.deleteRed,
                    width = actionWidthDp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        rawOffset = 0f
                        onDelete()
                    }
                )
            }
        }

        // Foreground Cell Content
        Row(
            modifier = Modifier
                .offset { IntOffset(animatedOffset.roundToInt(), 0) }
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .background(colors.cellBackground)
                .pointerInput(node.id, isEditing) {
                    if (isEditing) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            val shouldOpen = rawOffset < -totalActionsPx * 0.32f
                            if (shouldOpen && rawOffset > -totalActionsPx) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            rawOffset = if (shouldOpen) -totalActionsPx else 0f
                        },
                        onDragCancel = {
                            isDragging = false
                            rawOffset = if (rawOffset < -totalActionsPx * 0.32f) -totalActionsPx else 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val next = rawOffset + dragAmount
                            rawOffset = when {
                                next > 0f -> 0f
                                next < -totalActionsPx -> {
                                    // Authentic iOS rubber-band resistance beyond full reveal
                                    val extra = (-totalActionsPx - next) * 0.25f
                                    (-totalActionsPx - extra).coerceAtLeast(-totalActionsPx - maxOverDragPx)
                                }
                                else -> next
                            }
                        }
                    )
                }
                .combinedClickable(
                    onClick = {
                        if (rawOffset < -1f) {
                            rawOffset = 0f
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect()
                        }
                    },
                    onLongClick = {
                        if (!isEditing) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    }
                )
                .padding(start = 5.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Animated Multi-Select Circle Checkbox in Batch Edit mode
            AnimatedVisibility(
                visible = isEditing,
                enter = expandHorizontally(IosMotion.snappySpring()) + fadeIn(tween(150)),
                exit = shrinkHorizontally(IosMotion.snappySpring()) + fadeOut(tween(120))
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp, end = 10.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isCheckedForEdit) colors.iconTint else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (isCheckedForEdit) colors.iconTint else colors.disclosureChevron,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isCheckedForEdit,
                        enter = scaleIn(IosMotion.bouncySpring()) + fadeIn(tween(100)),
                        exit = scaleOut(tween(100)) + fadeOut(tween(100))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            if (!isEditing) {
                // Animated Orange selection dot (10dp circle, 5dp left offset)
                Box(
                    modifier = Modifier.width(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isSelected,
                        enter = scaleIn(IosMotion.bouncySpring()) + fadeIn(tween(140)),
                        exit = scaleOut(tween(140)) + fadeOut(tween(120))
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(colors.defaultDot)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            // Crisp FlagKit PNG flag
            FlagKitImage(flagCode = node.flagCode)

            Spacer(modifier = Modifier.width(12.dp))

            // Node name + 10sp uppercase protocol subtitle
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.name,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = node.detailTypeText(),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = colors.textDetail,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isEditing) {
                val pingText = when {
                    node.pingMs >= 0L -> "${node.pingMs}ms"
                    node.pingMs == -2L -> "超时"
                    else -> ""
                }
                AnimatedContent(
                    targetState = pingText to (node.pingMs >= 0L),
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 }) togetherWith
                            fadeOut(tween(120))
                    },
                    label = "pingAnim"
                ) { (text, ok) ->
                    if (text.isNotEmpty()) {
                        Text(
                            text = text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            color = if (ok) colors.pingSuccess else colors.pingTimeout,
                            maxLines = 1,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(2.dp))
                IosInfoButton(onClick = onInfoClick)
            }
        }
    }
}

@Composable
private fun SwipeActionButton(
    label: String,
    bgColor: Color,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Collapsible subscription header row inside Home server list (mirrors iOS Subscribe fold/unfold).
 */
@Composable
fun SubscriptionFolderRow(
    title: String,
    nodeCount: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteGroup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onToggleExpand)
            .padding(start = 19.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShadowrocketIcon(
            glyph = ShadowrocketIcons.SUBSCRIBE_FOLDER,
            size = 22.sp,
            tint = colors.iconTint
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (expanded) "已展开 · $nodeCount 个节点" else "已折叠 · $nodeCount 个节点",
                fontSize = 10.sp,
                color = colors.textDetail
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(onClick = onUpdateClick),
            contentAlignment = Alignment.Center
        ) {
            ShadowrocketIcon(
                glyph = ShadowrocketIcons.UPDATE_RELOAD,
                size = 20.sp,
                tint = colors.iconTint
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(onClick = onDeleteGroup),
            contentAlignment = Alignment.Center
        ) {
            ShadowrocketIcon(
                glyph = ShadowrocketIcons.DELETE_SERVERS,
                size = 18.sp,
                tint = colors.deleteRed
            )
        }
    }
}
