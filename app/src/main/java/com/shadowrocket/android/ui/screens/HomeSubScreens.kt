package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.*
import com.shadowrocket.android.core.parser.FlagDetector
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketFonts
import java.util.UUID

/**
 * Exact port of iOS DLWRoutingViewController ("全局路由").
 */
@Composable
fun RoutingScreen(
    selectedMode: RoutingMode,
    enableFallback: Boolean,
    onSelectMode: (RoutingMode) -> Unit,
    onToggleFallback: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "全局路由", onBackClick = onBack, backLabel = "首页")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                IosGroupedSection(headerTitle = "全局路由") {
                    RoutingMode.entries.forEachIndexed { idx, mode ->
                        IosTableRow(
                            title = mode.title,
                            subtitleText = mode.subtitle,
                            showCheckmark = selectedMode == mode,
                            onClick = { onSelectMode(mode) }
                        )
                        if (idx < RoutingMode.entries.lastIndex) {
                            IosDivider(startIndent = 16.dp)
                        }
                    }
                }
            }

            item {
                IosGroupedSection(
                    footerTitle = "如果当前节点不可用，Shadowrocket 将尝试使用其他可用节点。"
                ) {
                    IosTableRow(
                        title = "启用回退",
                        trailingContent = {
                            IosSwitch(
                                checked = enableFallback,
                                onCheckedChange = onToggleFallback
                            )
                        }
                    )
                }
            }

            item {
                IosGroupedSection(headerTitle = "设置") {
                    IosTableRow(
                        title = "分组",
                        detailText = "默认",
                        showChevron = true,
                        onClick = {}
                    )
                }
            }
        }
    }
}

/**
 * Exact port of iOS DLWTestMethodViewController ("延迟测试方法").
 */
@Composable
fun TestMethodScreen(
    currentMethod: LatencyTestMethod,
    testUrl: String,
    onSelectMethod: (LatencyTestMethod) -> Unit,
    onUpdateTestUrl: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    var urlInput by remember(testUrl) { mutableStateOf(testUrl) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "延迟测试方法", onBackClick = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                IosGroupedSection(headerTitle = "延迟测试方法") {
                    LatencyTestMethod.entries.forEachIndexed { idx, method ->
                        IosTableRow(
                            title = method.label,
                            subtitleText = method.subtitle,
                            showCheckmark = currentMethod == method,
                            onClick = { onSelectMethod(method) }
                        )
                        if (idx < LatencyTestMethod.entries.lastIndex) {
                            IosDivider(startIndent = 16.dp)
                        }
                    }
                }
            }

            item {
                IosGroupedSection(
                    headerTitle = "URL 测试设置",
                    footerTitle = "使用 CONNECT 模式测试连通性时请求的目标 URL。"
                ) {
                    IosTextInputRow(
                        label = "URL",
                        value = urlInput,
                        placeholder = "http://www.gstatic.com/generate_204",
                        onValueChange = {
                            urlInput = it
                            onUpdateTestUrl(it)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Exact port of iOS DLWServerViewController ("添加节点" / "编辑节点").
 */
@Composable
fun ServerEditorScreen(
    existingNode: ProxyNode?,
    onSave: (ProxyNode) -> Unit,
    onAddSubscription: ((url: String, remarks: String) -> Unit)? = null,
    onDelete: ((ProxyNode) -> Unit)? = null,
    onShareUri: ((ProxyNode) -> Unit)? = null,
    onShowQr: ((ProxyNode) -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    var protocol by remember { mutableStateOf(existingNode?.protocol ?: ProxyProtocol.SHADOWSOCKS) }
    var server by remember { mutableStateOf(existingNode?.server ?: "") }
    var port by remember { mutableStateOf(existingNode?.port?.toString() ?: "443") }
    var password by remember { mutableStateOf(existingNode?.password ?: "") }
    var uuid by remember { mutableStateOf(existingNode?.uuid ?: "") }
    var method by remember { mutableStateOf(existingNode?.method?.ifEmpty { "aes-128-gcm" } ?: "aes-128-gcm") }
    var remarks by remember { mutableStateOf(existingNode?.name ?: "") }
    var subUrl by remember { mutableStateOf(existingNode?.subscriptionUrl ?: "") }
    var tlsEnabled by remember { mutableStateOf(existingNode?.tlsEnabled ?: (protocol in listOf(ProxyProtocol.TROJAN, ProxyProtocol.HYSTERIA2, ProxyProtocol.VLESS, ProxyProtocol.TUIC))) }
    var sni by remember { mutableStateOf(existingNode?.sni ?: "") }
    var allowInsecure by remember { mutableStateOf(existingNode?.allowInsecure ?: false) }
    var udpRelay by remember { mutableStateOf(existingNode?.udpRelay ?: true) }
    var obfs by remember { mutableStateOf(existingNode?.obfs ?: "") }
    var showProtocolPicker by remember { mutableStateOf(false) }

    val isSubMode = protocol == ProxyProtocol.SUBSCRIBE
    val canSave = if (isSubMode) {
        subUrl.isNotBlank() && (subUrl.trim().startsWith("http") || subUrl.trim().startsWith("sub://"))
    } else {
        server.isNotBlank() && (port.toIntOrNull() in 1..65535)
    }

    fun buildNode(): ProxyNode {
        val finalName = remarks.trim().ifEmpty { server.trim() }
        val detectedFlag = FlagDetector.detectFlagCode(finalName, server.trim())
        return ProxyNode(
            id = existingNode?.id ?: UUID.randomUUID().toString(),
            name = FlagDetector.stripLeadingFlagEmoji(finalName).ifEmpty { finalName },
            protocol = protocol,
            server = server.trim(),
            port = port.toIntOrNull() ?: 443,
            password = password,
            uuid = uuid,
            method = method,
            tlsEnabled = tlsEnabled,
            sni = sni.trim(),
            allowInsecure = allowInsecure,
            udpRelay = udpRelay,
            obfs = obfs.trim(),
            flagCode = if (detectedFlag != "WW") detectedFlag else (existingNode?.flagCode ?: "WW"),
            pingMs = existingNode?.pingMs ?: -1L,
            subscriptionUrl = existingNode?.subscriptionUrl,
            group = existingNode?.group ?: "Local Servers"
        )
    }

    if (showProtocolPicker) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(colors.tableBackground)
        ) {
            IosNavigationBar(title = "类型", onBackClick = { showProtocolPicker = false })
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item {
                    IosGroupedSection {
                        val selectable = buildList {
                            if (existingNode == null) add(ProxyProtocol.SUBSCRIBE)
                            add(ProxyProtocol.SHADOWSOCKS)
                            add(ProxyProtocol.SHADOWSOCKS_R)
                            add(ProxyProtocol.VMESS)
                            add(ProxyProtocol.VLESS)
                            add(ProxyProtocol.TROJAN)
                            add(ProxyProtocol.HYSTERIA2)
                            add(ProxyProtocol.TUIC)
                            add(ProxyProtocol.WIREGUARD)
                            add(ProxyProtocol.SNELL)
                            add(ProxyProtocol.SOCKS5)
                            add(ProxyProtocol.HTTP)
                            add(ProxyProtocol.HTTPS)
                        }
                        selectable.forEachIndexed { idx, p ->
                            IosTableRow(
                                title = if (p == ProxyProtocol.SUBSCRIBE) "Subscribe (订阅)" else p.displayName,
                                subtitleText = if (p == ProxyProtocol.SUBSCRIBE) "订阅 URL 或 Base64 节点列表" else null,
                                showCheckmark = protocol == p,
                                onClick = {
                                    protocol = p
                                    if (p in listOf(ProxyProtocol.TROJAN, ProxyProtocol.HYSTERIA2, ProxyProtocol.TUIC, ProxyProtocol.HTTPS)) {
                                        tlsEnabled = true
                                    }
                                    showProtocolPicker = false
                                }
                            )
                            if (idx < selectable.lastIndex) {
                                IosDivider(startIndent = 16.dp)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(
            title = if (existingNode == null) "添加节点" else "编辑节点",
            onBackClick = onBack,
            backLabel = "取消",
            rightContent = {
                IosNavTextButton(
                    text = "完成",
                    enabled = canSave,
                    onClick = {
                        if (isSubMode) {
                            onAddSubscription?.invoke(subUrl.trim(), remarks.trim())
                        } else {
                            onSave(buildNode())
                        }
                    }
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Section 0: Protocol Type
            item {
                IosGroupedSection(topSpacing = 14.dp) {
                    IosTableRow(
                        title = "类型",
                        detailText = if (isSubMode) "Subscribe" else protocol.displayName,
                        showChevron = true,
                        onClick = { showProtocolPicker = true }
                    )
                }
            }

            if (isSubMode) {
                item {
                    IosGroupedSection(
                        footerTitle = "支持输入 Shadowrocket 订阅 URL (https:// 或 sub://)，保存后自动拉取节点列表。"
                    ) {
                        IosTextInputRow(
                            label = "URL",
                            value = subUrl,
                            placeholder = "https://...",
                            onValueChange = { subUrl = it }
                        )
                        IosDivider(startIndent = 16.dp)
                        IosTextInputRow(
                            label = "备注",
                            value = remarks,
                            placeholder = "选填 (如：机场订阅)",
                            onValueChange = { remarks = it }
                        )
                    }
                }
            } else {
                // Section 1: Server credentials
                item {
                    IosGroupedSection {
                        IosTextInputRow(
                            label = "地址",
                            value = server,
                            placeholder = "必填",
                            onValueChange = { server = it }
                        )
                        IosDivider(startIndent = 16.dp)
                        IosTextInputRow(
                            label = "端口",
                            value = port,
                            placeholder = "必填",
                            keyboardType = KeyboardType.Number,
                            onValueChange = { port = it.filter { ch -> ch.isDigit() } }
                        )
                        IosDivider(startIndent = 16.dp)
                        if (protocol == ProxyProtocol.VMESS || protocol == ProxyProtocol.VLESS || protocol == ProxyProtocol.TUIC) {
                            IosTextInputRow(
                                label = "UUID",
                                value = uuid,
                                placeholder = "必填",
                                onValueChange = { uuid = it }
                            )
                            IosDivider(startIndent = 16.dp)
                        }
                        if (protocol != ProxyProtocol.VLESS) {
                            IosTextInputRow(
                                label = "密码",
                                value = password,
                                placeholder = "选填",
                                isPassword = true,
                                onValueChange = { password = it }
                            )
                            IosDivider(startIndent = 16.dp)
                        }
                        if (protocol == ProxyProtocol.SHADOWSOCKS || protocol == ProxyProtocol.SHADOWSOCKS_R) {
                            IosTextInputRow(
                                label = "算法",
                                value = method,
                                placeholder = "aes-128-gcm",
                                onValueChange = { method = it }
                            )
                            IosDivider(startIndent = 16.dp)
                        }
                        IosTextInputRow(
                            label = "备注",
                            value = remarks,
                            placeholder = "选填 (如：香港 01)",
                            onValueChange = { remarks = it }
                        )
                    }
                }

                // Section 2: Transport / TLS / UDP
                item {
                    IosGroupedSection {
                        IosTextInputRow(
                            label = "混淆",
                            value = obfs,
                            placeholder = "none / websocket / http",
                            onValueChange = { obfs = it }
                        )
                        IosDivider(startIndent = 16.dp)
                        IosTableRow(
                            title = "TLS",
                            trailingContent = {
                                IosSwitch(checked = tlsEnabled, onCheckedChange = { tlsEnabled = it })
                            }
                        )
                        if (tlsEnabled) {
                            IosDivider(startIndent = 16.dp)
                            IosTextInputRow(
                                label = "SNI",
                                value = sni,
                                placeholder = "选填",
                                onValueChange = { sni = it }
                            )
                            IosDivider(startIndent = 16.dp)
                            IosTableRow(
                                title = "允许不安全",
                                trailingContent = {
                                    IosSwitch(checked = allowInsecure, onCheckedChange = { allowInsecure = it })
                                }
                            )
                        }
                        IosDivider(startIndent = 16.dp)
                        IosTableRow(
                            title = "UDP 转发",
                            trailingContent = {
                                IosSwitch(checked = udpRelay, onCheckedChange = { udpRelay = it })
                            }
                        )
                    }
                }
            }

            // Section 3: QR, Share & Delete (edit mode)
            if (existingNode != null) {
                item {
                    IosGroupedSection {
                        if (onShowQr != null) {
                            IosTableRow(
                                title = "生成二维码",
                                titleColor = colors.iconTint,
                                onClick = { onShowQr(buildNode()) }
                            )
                            IosDivider(startIndent = 16.dp)
                        }
                        if (onShareUri != null) {
                            IosTableRow(
                                title = "复制节点链接",
                                titleColor = colors.iconTint,
                                onClick = { onShareUri(buildNode()) }
                            )
                            IosDivider(startIndent = 16.dp)
                        }
                        if (onDelete != null) {
                            IosTableRow(
                                title = "删除节点",
                                titleColor = colors.deleteRed,
                                onClick = { onDelete(existingNode) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact iOS RETextItem input row: left fixed label + right-aligned BasicTextField.
 */
@Composable
fun IosTextInputRow(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false
) {
    val colors = LocalShadowrocketColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 16.5.sp,
            color = colors.textPrimary,
            modifier = Modifier.width(86.dp)
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 16.sp,
                    color = colors.textDetail.copy(alpha = 0.65f),
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = colors.textPrimary,
                    textAlign = TextAlign.End,
                    fontFamily = if (keyboardType == KeyboardType.Number) ShadowrocketFonts.Mono else null
                ),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                cursorBrush = SolidColor(colors.iconTint),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Dialog for importing single or batch node URIs (ss://, vmess://, vless://, trojan://, hysteria2://, tuic:// or Base64).
 */
@Composable
fun ImportUriDialog(
    initialText: String = "",
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    val colors = LocalShadowrocketColors.current
    var text by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cellBackground,
        title = {
            Text("导入节点 / 订阅链接", color = colors.textPrimary, fontSize = 17.sp)
        },
        text = {
            Column {
                Text(
                    "支持 ss://、vmess://、vless://、trojan://、hysteria2://、tuic:// 单条、多行或 Base64 批量导入：",
                    fontSize = 13.sp,
                    color = colors.textDetail
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 3,
                    maxLines = 6,
                    placeholder = { Text("粘贴节点链接...", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onImport(text) }) {
                Text("导入", color = colors.iconTint)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = colors.textDetail)
            }
        }
    )
}
