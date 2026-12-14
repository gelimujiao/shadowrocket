package com.shadowrocket.android.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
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
 * Exact 1:1 port of iOS DLWHomeViewController with full interactive features:
 * - Real QR Scanner (\uE902), Add Server / Subscription (\uE95B)
 * - Swipe-left per-node actions (QR / Test / Delete)
 * - Long-press iOS Action Sheet (Edit / Test / QR / Duplicate / Copy URI / Delete)
 * - Sort & Batch Edit mode (multi-select Delete & Duplicate)
 * - Collapsible Subscriptions with Refresh & Delete
 */
@Composable
fun HomeScreen(
    connectionStatus: ConnectionStatus,
    selectedNode: ProxyNode?,
    nodes: List<ProxyNode>,
    routingMode: RoutingMode,
    settings: AppSettings,
    isTestingPing: Boolean,
    isUpdatingSubs: Boolean,
    onToggleVpn: (Boolean) -> Unit,
    onOpenRouting: () -> Unit,
    onRunConnectivityTest: () -> Unit,
    onTestSingleNode: (ProxyNode) -> Unit,
    onOpenTestMethod: () -> Unit,
    onSelectNode: (ProxyNode) -> Unit,
    onEditNode: (ProxyNode) -> Unit,
    onDeleteNode: (ProxyNode) -> Unit,
    onDeleteNodesBatch: (Set<String>) -> Unit,
    onDuplicateNode: (ProxyNode) -> Unit,
    onCopyNodeUri: (ProxyNode) -> Unit,
    onShowNodeQr: (ProxyNode) -> Unit,
    onAddNode: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onRefreshSubscriptions: (String?) -> Unit,
    onDeleteSubscriptionGroup: (String) -> Unit,
    onSortByPing: () -> Unit,
    onSortByName: () -> Unit,
    onDeleteTimeoutNodes: () -> Unit,
    onOpenProxyGroups: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    val isVpnOn = connectionStatus == ConnectionStatus.CONNECTED || connectionStatus == ConnectionStatus.CONNECTING

    val localNodes = remember(nodes) { nodes.filter { it.subscriptionUrl.isNullOrBlank() } }
    val subGroups = remember(nodes) {
        nodes.filter { !it.subscriptionUrl.isNullOrBlank() }.groupBy { it.group }
    }
    val expandedSubs = remember { mutableStateMapOf<String, Boolean>() }

    // Batch Edit Mode state (mirrors DLWHomeViewController editing / doneButtonItem / deleteButtonItem)
    var isEditing by remember { mutableStateOf(false) }
    val checkedIds = remember { mutableStateListOf<String>() }

    // Action Sheet states
    var contextNode by remember { mutableStateOf<ProxyNode?>(null) }
    var showSortSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        // Exact DLWHomeViewController Navigation Bar
        if (isEditing) {
            IosNavigationBar(
                title = if (checkedIds.isEmpty()) "选择节点" else "已选 ${checkedIds.size} 个",
                leftContent = {
                    IosNavTextButton(
                        text = if (checkedIds.size == nodes.size && nodes.isNotEmpty()) "取消全选" else "全选",
                        onClick = {
                            if (checkedIds.size == nodes.size) checkedIds.clear()
                            else {
                                checkedIds.clear()
                                checkedIds.addAll(nodes.map { it.id })
                            }
                        }
                    )
                },
                rightContent = {
                    IosNavTextButton(
                        text = "完成",
                        onClick = {
                            isEditing = false
                            checkedIds.clear()
                        }
                    )
                }
            )
        } else {
            IosNavigationBar(
                title = "Shadowrocket",
                leftContent = {
                    IosNavIconButton(
                        glyph = ShadowrocketIcons.QR_SCAN,
                        contentDescription = "扫描二维码",
                        onClick = onOpenQrScanner,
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
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Section 0: Status Switch, Global Routing, Connectivity Test
            item(key = "home_control_section") {
                IosGroupedSection(topSpacing = 14.dp) {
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

                    IosTableRow(
                        title = "全局路由",
                        iconGlyph = ShadowrocketIcons.GLOBAL_ROUTING,
                        detailText = routingMode.title,
                        showChevron = true,
                        onClick = onOpenRouting
                    )
                    IosDivider(startIndent = 56.dp)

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

            // Section 1: Local Servers with DLWSortHeaderFooterView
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
                            if (isUpdatingSubs) {
                                CircularProgressIndicator(
                                    modifier = Modifier.padding(horizontal = 6.dp).size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.headerButton
                                )
                            } else {
                                HeaderIconButton(
                                    glyph = ShadowrocketIcons.UPDATE_RELOAD,
                                    onClick = { onRefreshSubscriptions(null) }
                                )
                            }
                            HeaderIconButton(
                                glyph = if (isEditing) ShadowrocketIcons.SORT_CANCEL else ShadowrocketIcons.SORT,
                                onClick = {
                                    if (isEditing) {
                                        isEditing = false
                                        checkedIds.clear()
                                    } else {
                                        showSortSheet = true
                                    }
                                }
                            )
                        }
                    ) {
                        localNodes.forEachIndexed { index, node ->
                            val isChecked = node.id in checkedIds
                            ServerTableRow(
                                node = node,
                                isSelected = selectedNode?.id == node.id,
                                isEditing = isEditing,
                                isCheckedForEdit = isChecked,
                                onSelect = {
                                    if (isEditing) {
                                        if (isChecked) checkedIds.remove(node.id) else checkedIds.add(node.id)
                                    } else {
                                        onSelectNode(node)
                                    }
                                },
                                onInfoClick = { onEditNode(node) },
                                onDelete = { onDeleteNode(node) },
                                onShowQr = { onShowNodeQr(node) },
                                onTestSingle = { onTestSingleNode(node) },
                                onLongClick = { contextNode = node }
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
                    val subUrl = groupNodes.firstOrNull()?.subscriptionUrl
                    IosGroupedSection(headerTitle = groupName) {
                        SubscriptionFolderRow(
                            title = groupName,
                            nodeCount = groupNodes.size,
                            expanded = isExpanded,
                            onToggleExpand = { expandedSubs[groupName] = !isExpanded },
                            onUpdateClick = { onRefreshSubscriptions(subUrl) },
                            onDeleteGroup = { onDeleteSubscriptionGroup(groupName) }
                        )
                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically(IosMotion.navSpring()) + fadeIn(tween(180)),
                            exit = shrinkVertically(IosMotion.navSpring()) + fadeOut(tween(140))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                groupNodes.forEach { node ->
                                    val isChecked = node.id in checkedIds
                                    IosDivider(startIndent = 58.dp)
                                    ServerTableRow(
                                        node = node,
                                        isSelected = selectedNode?.id == node.id,
                                        isEditing = isEditing,
                                        isCheckedForEdit = isChecked,
                                        onSelect = {
                                            if (isEditing) {
                                                if (isChecked) checkedIds.remove(node.id) else checkedIds.add(node.id)
                                            } else {
                                                onSelectNode(node)
                                            }
                                        },
                                        onInfoClick = { onEditNode(node) },
                                        onDelete = { onDeleteNode(node) },
                                        onShowQr = { onShowNodeQr(node) },
                                        onTestSingle = { onTestSingleNode(node) },
                                        onLongClick = { contextNode = node }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section: Add Server button
            item(key = "add_server_section") {
                IosGroupedSection(topSpacing = 18.dp) {
                    IosTableRow(
                        title = "添加节点",
                        showChevron = true,
                        onClick = onAddNode
                    )
                }
            }

            // Exact DLWTableFooterView text
            item(key = "home_footer") {
                Text(
                    text = "点击订阅可以折叠和展开子节点。\n圆点代表默认节点。左滑或长按节点可删除或生成二维码。",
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

        // Batch Edit Bottom Toolbar (slides up smoothly when isEditing == true)
        AnimatedVisibility(
            visible = isEditing,
            enter = slideInVertically(IosMotion.snappySpring()) { it } + fadeIn(tween(150)),
            exit = slideOutVertically(IosMotion.snappySpring()) { it } + fadeOut(tween(130))
        ) {
            Column(modifier = Modifier.fillMaxWidth().background(colors.tabBar)) {
                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(colors.tabBarBorder))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "复制 (${checkedIds.size})",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (checkedIds.isNotEmpty()) colors.iconTint else colors.textDetail.copy(alpha = 0.4f),
                        modifier = Modifier.clickable(enabled = checkedIds.isNotEmpty()) {
                            nodes.filter { it.id in checkedIds }.forEach(onDuplicateNode)
                            isEditing = false
                            checkedIds.clear()
                        }
                    )
                    Text(
                        text = "删除 (${checkedIds.size})",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (checkedIds.isNotEmpty()) colors.deleteRed else colors.textDetail.copy(alpha = 0.4f),
                        modifier = Modifier.clickable(enabled = checkedIds.isNotEmpty()) {
                            onDeleteNodesBatch(checkedIds.toSet())
                            isEditing = false
                            checkedIds.clear()
                        }
                    )
                }
            }
        }
    }

    // Long-press Node iOS Action Sheet Dialog
    if (contextNode != null) {
        val target = contextNode!!
        AlertDialog(
            onDismissRequest = { contextNode = null },
            containerColor = colors.cellBackground,
            title = {
                Text(
                    text = target.name,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ActionSheetOption("编辑节点", colors.textPrimary) {
                        contextNode = null; onEditNode(target)
                    }
                    IosDivider(0.dp)
                    ActionSheetOption("测试延迟", colors.textPrimary) {
                        contextNode = null; onTestSingleNode(target)
                    }
                    IosDivider(0.dp)
                    ActionSheetOption("二维码", colors.textPrimary) {
                        contextNode = null; onShowNodeQr(target)
                    }
                    IosDivider(0.dp)
                    ActionSheetOption("复制节点", colors.textPrimary) {
                        contextNode = null; onDuplicateNode(target)
                    }
                    IosDivider(0.dp)
                    ActionSheetOption("复制链接", colors.iconTint) {
                        contextNode = null; onCopyNodeUri(target)
                    }
                    IosDivider(0.dp)
                    ActionSheetOption("删除", colors.deleteRed) {
                        contextNode = null; onDeleteNode(target)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { contextNode = null }) {
                    Text("取消", color = colors.textDetail)
                }
            }
        )
    }

    // Sort & Manage Action Sheet (tapping \uE929 Sort icon)
    if (showSortSheet) {
        AlertDialog(
            onDismissRequest = { showSortSheet = false },
            containerColor = colors.cellBackground,
            title = { Text("排序与管理", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ActionSheetOption("根据 Ping 排序", colors.textPrimary) {
                        showSortSheet = false; onSortByPing()
                    }
                    IosDivider(0.dp)
                    ActionSheetOption("根据名称排序", colors.textPrimary) {
                        showSortSheet = false; onSortByName()
                    }
                    IosDivider(0.dp)
                    ActionSheetOption("批量选择与删除", colors.iconTint) {
                        showSortSheet = false
                        isEditing = true
                        checkedIds.clear()
                    }
                    IosDivider(0.dp)
                    ActionSheetOption("删除超时节点", colors.deleteRed) {
                        showSortSheet = false; onDeleteTimeoutNodes()
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSortSheet = false }) {
                    Text("取消", color = colors.textDetail)
                }
            }
        )
    }
}

@Composable
private fun ActionSheetOption(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text = label, fontSize = 16.sp, color = color)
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
