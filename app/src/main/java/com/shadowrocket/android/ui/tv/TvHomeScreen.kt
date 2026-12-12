package com.shadowrocket.android.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.ProxyNode
import com.shadowrocket.android.core.model.RoutingMode
import com.shadowrocket.android.core.vpn.ConnectionStatus
import com.shadowrocket.android.ui.components.FlagKitImage
import com.shadowrocket.android.ui.components.IosSwitch
import com.shadowrocket.android.ui.components.ShadowrocketIcon
import com.shadowrocket.android.ui.theme.*

/**
 * 10-foot Android TV interface matching Shadowrocket iOS/tvOS Dark Mode aesthetic:
 * #000000 backdrop, #1A1A1A cells, #2473BD Shadowrocket blue, #FF9400 orange selection dot,
 * Shadowrocket.ttf icons, FlagKit flags, and full D-Pad focus highlights.
 */
@Composable
fun TvHomeScreen(
    connectionStatus: ConnectionStatus,
    selectedNode: ProxyNode?,
    nodes: List<ProxyNode>,
    routingMode: RoutingMode,
    isTestingPing: Boolean,
    onToggleVpn: (Boolean) -> Unit,
    onSelectNode: (ProxyNode) -> Unit,
    onCycleRoutingMode: () -> Unit,
    onRunConnectivityTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVpnOn = connectionStatus == ConnectionStatus.CONNECTED || connectionStatus == ConnectionStatus.CONNECTING

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(32.dp)
    ) {
        // Left Column: Brand Header + Exact Control Rows (D-Pad Focusable)
        Column(
            modifier = Modifier
                .weight(0.38f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShadowrocketIcon(
                    glyph = ShadowrocketIcons.TAB_HOME,
                    size = 32.sp,
                    tint = ShadowrocketPrimaryBlue
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Shadowrocket",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Android TV · v2.2.92",
                        fontSize = 12.sp,
                        color = Color(0xFF808080)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Row 1: Connection Status + iOS Switch
            TvControlCard(
                iconGlyph = ShadowrocketIcons.VPN_ROCKET,
                title = when (connectionStatus) {
                    ConnectionStatus.CONNECTED -> "已连接"
                    ConnectionStatus.CONNECTING -> "连接中..."
                    ConnectionStatus.STOPPING -> "断开..."
                    ConnectionStatus.DISCONNECTED -> "未连接"
                },
                subtitle = selectedNode?.name ?: "未选择节点",
                onClick = { onToggleVpn(!isVpnOn) },
                trailing = {
                    IosSwitch(checked = isVpnOn, onCheckedChange = onToggleVpn)
                }
            )

            // Row 2: Global Routing
            TvControlCard(
                iconGlyph = ShadowrocketIcons.GLOBAL_ROUTING,
                title = "全局路由",
                subtitle = routingMode.subtitle,
                onClick = onCycleRoutingMode,
                trailing = {
                    Text(
                        text = routingMode.title,
                        fontSize = 15.sp,
                        color = ShadowrocketPrimaryBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )

            // Row 3: Connectivity Test
            TvControlCard(
                iconGlyph = ShadowrocketIcons.CONNECTIVITY_TEST,
                title = "连通性测试",
                subtitle = if (isTestingPing) "正在检测所有节点延迟..." else "按确认键开始测速",
                onClick = onRunConnectivityTest,
                trailing = {
                    if (isTestingPing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = ShadowrocketPrimaryBlue
                        )
                    } else {
                        Text("CONNECT", fontSize = 13.sp, color = Color(0xFFCCCCCC))
                    }
                }
            )
        }

        Spacer(modifier = Modifier.width(28.dp))

        // Right Column: Local Nodes (FlagKit + Orange Dot + Ping Green/Red)
        Column(
            modifier = Modifier
                .weight(0.62f)
                .fillMaxHeight()
        ) {
            Text(
                text = "本地节点 (${nodes.size})",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF808080),
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(nodes, key = { it.id }) { node ->
                    var isFocused by remember { mutableStateOf(false) }
                    val isSelected = selectedNode?.id == node.id

                    Card(
                        onClick = { onSelectNode(node) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusable()
                            .onFocusChanged { isFocused = it.isFocused }
                            .border(
                                BorderStroke(
                                    if (isFocused) 2.5.dp else 0.dp,
                                    if (isFocused) ShadowrocketPrimaryBlue else Color.Transparent
                                ),
                                RoundedCornerShape(10.dp)
                            ),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isFocused) Color(0xFF28282C) else Color(0xFF1A1A1A)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.width(16.dp), contentAlignment = Alignment.Center) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(ShadowrocketOrangeDot)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            FlagKitImage(flagCode = node.flagCode)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = node.name,
                                    fontSize = 17.sp,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = node.detailTypeText(),
                                    fontSize = 11.sp,
                                    color = Color(0xFFCCCCCC)
                                )
                            }
                            val pingText = when {
                                node.pingMs >= 0L -> "${node.pingMs}ms"
                                node.pingMs == -2L -> "超时"
                                else -> ""
                            }
                            if (pingText.isNotEmpty()) {
                                Text(
                                    text = pingText,
                                    fontSize = 14.sp,
                                    color = if (node.pingMs >= 0L) ShadowrocketPingGreen else ShadowrocketPingRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvControlCard(
    iconGlyph: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .focusable()
            .onFocusChanged { isFocused = it.isFocused }
            .border(
                BorderStroke(
                    if (isFocused) 2.5.dp else 0.dp,
                    if (isFocused) ShadowrocketPrimaryBlue else Color.Transparent
                ),
                RoundedCornerShape(10.dp)
            ),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused) Color(0xFF28282C) else Color(0xFF1A1A1A)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShadowrocketIcon(glyph = iconGlyph, size = 24.sp, tint = ShadowrocketPrimaryBlue)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White)
                Text(text = subtitle, fontSize = 11.sp, color = Color(0xFF999999), maxLines = 1)
            }
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}
