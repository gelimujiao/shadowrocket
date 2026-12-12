package com.shadowrocket.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.ProxyNode
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketIcons

/**
 * Pixel-accurate port of iOS DLWServerTableViewCell:
 * - Left 10dp Orange Dot (#FF9400, radius 5dp) at x=5dp when selected
 * - FlagKit 26x19 PNG image
 * - Primary title (16.5sp) + 2dp gap + Uppercase protocol typeLabel (10sp)
 * - Right-aligned pingLabel (12sp: #45995E success / #CE5747 timeout)
 * - Far-right blue (i) detail disclosure button
 */
@Composable
fun ServerTableRow(
    node: ProxyNode,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(onClick = onSelect)
            .padding(start = 5.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Orange selection dot (10dp circle, 5dp left offset) - space always reserved for alignment
        Box(
            modifier = Modifier.width(14.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colors.defaultDot)
                )
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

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

        // Right-aligned ping label (exact 12pt from DLWServerTableViewCell)
        val pingText = when {
            node.pingMs >= 0L -> "${node.pingMs}ms"
            node.pingMs == -2L -> "超时"
            else -> ""
        }
        if (pingText.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = pingText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = if (node.pingMs >= 0L) colors.pingSuccess else colors.pingTimeout,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.width(2.dp))

        // Exact iOS blue detail info (i) button
        IosInfoButton(onClick = onInfoClick)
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
    }
}
