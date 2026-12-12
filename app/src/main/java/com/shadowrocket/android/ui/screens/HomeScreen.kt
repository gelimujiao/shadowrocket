package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.AppSettings
import com.shadowrocket.android.core.model.ProxyNode
import com.shadowrocket.android.core.model.RoutingMode
import com.shadowrocket.android.core.vpn.ConnectionStatus
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketIcons

/**
 * Exact 1:1 port of iOS DLWHomeViewController.
 */
@Composable
fun HomeScreen(
    connectionStatus: ConnectionStatus,
    selectedNode: ProxyNode?,
    nodes: List<ProxyNode>,
    routingMode: RoutingMode,
    settings: AppSettings,
    isTestingPing: Boolean,
    onToggleVpn: (Boolean) -> Unit,
    onOpenRouting: () -> Unit,
    onRunConnectivityTest: () -> Unit,
    onOpenTestMethod: () -> Unit,
    onSelectNode: (ProxyNode) -> Unit,
    onEditNode: (ProxyNode) -> Unit,
    onAddNode: () -> Unit,
    onQrImport: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onRefreshSubscriptions: () -> Unit,
    onSortNodes: () -> Unit,
    onOpenProxyGroups: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    val isVpnOn = connectionStatus == ConnectionStatus.CONNECTED || connectionStatus == ConnectionStatus.CONNECTING

    // Separate local servers vs subscription groups
    val localNodes = remember(nodes) { nodes.filter { it.subscriptionUrl.isNullOrBlank() } }
    val subGroups = remember(nodes) {
        nodes.filter { !it.subscriptionUrl.isNullOrBlank() }.groupBy { it.group }
    }
    val expandedSubs = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        // Exact DLWHomeViewController Navigation Bar: Left QR (\uE902), Center "Shadowrocket" (18sp bold), Right "+" (\uE95B)
        IosNavigationBar(
            title = "Shadowrocket",
            leftContent = {
                IosNavIconButton(
                    glyph = ShadowrocketIcons.QR_SCAN,
                    contentDescription = "扫描二维码",
                    onClick = onQrImport,
                    size = 24.sp
                )
            },
            rightContent = {
                IosNavIconButton(
                    glyph = ShadowrocketIcons.ADD,
                    contentDescription = "添加节点",
                    onClick = onAddNode,
                    size = 24.sp
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Section 0: Status Switch, Global Routing, Connectivity Test (exact order from DLWHomeViewController.setupTableViewManager)
            item(key = "home_control_section") {
                IosGroupedSection(topSpacing = 14.dp) {
                    // Row 1: Not Connected / Connected + UISwitch (\uE960)
                    val statusLabel = when (connectionStatus) {
                        ConnectionStatus.CONNECTED -> "已连接"
                        ConnectionStatus.CONNECTING -> "连接中..."
                        ConnectionStatus.STOPPING -> "断开..."
                        ConnectionStatus.DISCONNECTED -> "未连接"
                    }
                    IosTableRow(
                        title = statusLabel,
                        iconGlyph = ShadowrocketIcons.VPN_ROCKET,
                        onClick = { onToggleVpn(!isVpnOn) },
                        trailingContent = {
                            IosSwitch(
                                checked = isVpnOn,
                                onCheckedChange = onToggleVpn
                            )
                        }
                    )
                    IosDivider(startIndent = 56.dp)

                    // Row 2: Global Routing (\uE92E)
                    IosTableRow(
                        title = "全局路由",
                        iconGlyph = ShadowrocketIcons.GLOBAL_ROUTING,
                        detailText = routingMode.title,
                        showChevron = true,
                        onClick = onOpenRouting
                    )
                    IosDivider(startIndent = 56.dp)

                    // Row 3: Connectivity Test (\uE926) + detail ("CONNECT"/"PING") + info (i)
                    IosTableRow(
                        title = "连通性测试",
                        iconGlyph = ShadowrocketIcons.CONNECTIVITY_TEST,
                        detailText = if (isTestingPing) null else settings.testMethod.label,
                        showInfoButton = true,
                        onClick = onRunConnectivityTest,
                        onInfoClick = onOpenTestMethod,
                        trailingContent = if (isTestingPing) {
                            {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.textDetail
                                )
                            }
                        } else null
                    )
                }
            }

            // Section 1: Local Servers with DLWSortHeaderFooterView icons (Group \uE985, Paste \uE983, Reload \uE982, Sort \uE929)
            if (localNodes.isNotEmpty()) {
                item(key = "local_servers_section") {
                    IosGroupedSection(
                        headerTitle = "本地节点",
                        headerContent = {
                            HeaderIconButton(
                                glyph = ShadowrocketIcons.PROXY_GROUP,
                                onClick = onOpenProxyGroups
                            )
                            if (!settings.pasteboardPermission) {
                                HeaderIconButton(
                                    glyph = ShadowrocketIcons.PASTE,
                                    onClick = onPasteFromClipboard
                                )
                            }
                            HeaderIconButton(
                                glyph = ShadowrocketIcons.UPDATE_RELOAD,
                                onClick = onRefreshSubscriptions
                            )
                            HeaderIconButton(
                                glyph = ShadowrocketIcons.SORT,
                                onClick = onSortNodes
                            )
                        }
                    ) {
                        localNodes.forEachIndexed { index, node ->
                            ServerTableRow(
                                node = node,
                                isSelected = selectedNode?.id == node.id,
                                onSelect = { onSelectNode(node) },
                                onInfoClick = { onEditNode(node) }
                            )
                            if (index < localNodes.lastIndex) {
                                IosDivider(startIndent = 58.dp)
                            }
                        }
                    }
                }
            }

            // Collapsible Subscription Sections
            subGroups.forEach { (groupName, groupNodes) ->
                item(key = "sub_$groupName") {
                    val isExpanded = expandedSubs[groupName] ?: true
                    IosGroupedSection(headerTitle = groupName) {
                        SubscriptionFolderRow(
                            title = groupName,
                            nodeCount = groupNodes.size,
                            expanded = isExpanded,
                            onToggleExpand = { expandedSubs[groupName] = !isExpanded },
                            onUpdateClick = onRefreshSubscriptions
                        )
                        if (isExpanded) {
                            groupNodes.forEach { node ->
                                IosDivider(startIndent = 58.dp)
                                ServerTableRow(
                                    node = node,
                                    isSelected = selectedNode?.id == node.id,
                                    onSelect = { onSelectNode(node) },
                                    onInfoClick = { onEditNode(node) }
                                )
                            }
                        }
                    }
                }
            }

            // Section: Add Server button (exact DLWHomeViewController.setupAddServerButton)
            item(key = "add_server_section") {
                IosGroupedSection(topSpacing = 18.dp) {
                    IosTableRow(
                        title = "添加节点",
                        showChevron = true,
                        onClick = onAddNode
                    )
                }
            }

            // Exact DLWTableFooterView text from Shadowrocket 2.2.92
            item(key = "home_footer") {
                Text(
                    text = "点击订阅可以折叠和展开子节点。\n圆点代表默认节点。",
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = colors.headerFooterText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 12.dp, start = 24.dp, end = 24.dp)
                )
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    glyph: String,
    onClick: () -> Unit
) {
    val colors = LocalShadowrocketColors.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        ShadowrocketIcon(
            glyph = glyph,
            size = 19.sp,
            tint = colors.headerButton
        )
    }
}
