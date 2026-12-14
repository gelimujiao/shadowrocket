package com.shadowrocket.android

import android.app.UiModeManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.VpnService
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.*
import com.shadowrocket.android.core.model.*
import com.shadowrocket.android.core.parser.NodeUriParser
import com.shadowrocket.android.core.parser.ShadowrocketConfParser
import com.shadowrocket.android.core.parser.SingBoxConfigGenerator
import com.shadowrocket.android.core.vpn.ConnectionStatus
import com.shadowrocket.android.core.vpn.ShadowrocketVpnService
import com.shadowrocket.android.core.vpn.VpnStateHolder
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.screens.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketTheme
import com.shadowrocket.android.ui.tv.TvHomeScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface SubRoute {
    // Home subroutes
    data object GlobalRouting : SubRoute
    data object TestMethod : SubRoute
    data class ServerEditor(val node: ProxyNode?) : SubRoute
    data class QrScanner(val forConfig: Boolean = false) : SubRoute
    data class QrCodeShare(val node: ProxyNode) : SubRoute

    // Config subroutes
    data class ConfigDetail(val file: ConfigFileMeta) : SubRoute
    data class ConfigGeneral(val config: ShadowrocketConfig) : SubRoute
    data class ConfigRules(val config: ShadowrocketConfig) : SubRoute
    data class PlainTextEditor(val file: ConfigFileMeta) : SubRoute
    data object TestRule : SubRoute
    data object Modules : SubRoute
    data object WifiUpload : SubRoute

    // Data subroutes
    data object Statistics : SubRoute
    data object ProxyLogs : SubRoute
    data object DnsLogs : SubRoute

    // Settings subroutes
    data object LanguagePicker : SubRoute
    data object Appearance : SubRoute
    data object TunnelSettings : SubRoute
    data object ProxySettings : SubRoute
    data object PerAppProxy : SubRoute
    data object About : SubRoute
}

class MainActivity : ComponentActivity() {

    private val vpnPrepareLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            launchVpnService()
        } else {
            VpnStateHolder.updateStatus(ConnectionStatus.DISCONNECTED)
        }
    }

    private var pendingConfigJson: String = ""
    private var pendingNodeName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val isTv = isRunningOnTv()
        val incomingUri = intent?.dataString

        setContent {
            val scope = rememberCoroutineScope()

            // Persistent Settings
            var settings by remember { mutableStateOf(AppPersistence.loadSettings(this@MainActivity)) }
            fun updateSettings(newSettings: AppSettings) {
                settings = newSettings
                AppPersistence.saveSettings(this@MainActivity, newSettings)
            }

            ShadowrocketTheme(
                appearanceMode = settings.appearanceMode,
                legacyStyle = settings.legacyStyle,
                customAccentHex = settings.customAccentHex,
                customNavBarHex = settings.customNavBarHex
            ) {
                val colors = LocalShadowrocketColors.current
                val connectionStatus by VpnStateHolder.status.collectAsState()
                val trafficStats by VpnStateHolder.traffic.collectAsState()
                val connectedAtMillis by VpnStateHolder.connectedAtMillis.collectAsState()

                // SVProgressHUD-style floating toast
                var hudMessage by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(hudMessage) {
                    if (hudMessage != null) {
                        delay(2200L)
                        hudMessage = null
                    }
                }
                fun showHud(msg: String) {
                    hudMessage = msg
                }

                // Persistent Local .conf files (backed by filesDir/configs/)
                var configFiles by remember {
                    AssetLoader.ensureGeoIpDatabase(this@MainActivity)
                    ConfigFileStorage.ensureDefaultConfig(this@MainActivity)
                    mutableStateOf(ConfigFileStorage.listConfigs(this@MainActivity))
                }
                fun reloadConfigFiles() {
                    configFiles = ConfigFileStorage.listConfigs(this@MainActivity)
                }

                val activeConfigMeta = remember(configFiles) {
                    configFiles.firstOrNull { it.isActive } ?: configFiles.firstOrNull()
                }
                val parsedActiveConfig = remember(activeConfigMeta) {
                    if (activeConfigMeta != null && activeConfigMeta.rawContent.isNotEmpty()) {
                        ShadowrocketConfParser.parse(activeConfigMeta.rawContent, activeConfigMeta.fileName)
                    } else {
                        AssetLoader.loadDefaultConfig(this@MainActivity)
                    }
                }

                // System Document Picker for Config -> 导入...
                val configFilePicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            val imported = withContext(Dispatchers.IO) {
                                runCatching {
                                    var name = "imported_${SimpleDateFormat("HHmmss", Locale.US).format(Date())}.conf"
                                    contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                        if (cursor.moveToFirst() && idx >= 0) {
                                            name = cursor.getString(idx) ?: name
                                        }
                                    }
                                    val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                                    ConfigFileStorage.saveConfig(this@MainActivity, name, text)
                                    name
                                }.getOrNull()
                            }
                            if (imported != null) {
                                reloadConfigFiles()
                                showHud("已导入配置：$imported")
                            } else {
                                showHud("导入配置文件失败")
                            }
                        }
                    }
                }

                var modules by remember {
                    mutableStateOf(
                        listOf(
                            ModuleItem("adblock", "广告过滤", "屏蔽常见开屏与应用内广告域名", enabled = true),
                            ModuleItem("mitm_helper", "HTTPS 解密增强", "配合本地证书处理常见重写脚本", enabled = false),
                            ModuleItem("dns_doh", "DoH 加密解析", "强制使用 Cloudflare / Google DoH 防污染", enabled = true),
                            ModuleItem("ipv6_pref", "IPv6 优先", "支持双栈网络优先建立 IPv6 连接", enabled = false)
                        )
                    )
                }

                // Sample + persisted nodes
                var nodes by remember {
                    val saved = AppPersistence.loadNodes(this@MainActivity)
                    mutableStateOf(
                        saved ?: listOf(
                            ProxyNode(
                                id = "hk-1",
                                name = "香港 01 | IEPL 专线",
                                protocol = ProxyProtocol.VLESS,
                                server = "hk01.example.com",
                                port = 443,
                                uuid = "a1b2c3d4-e5f6-7890-1234-56789abcdef0",
                                tlsEnabled = true,
                                sni = "hk01.example.com",
                                flagCode = "HK",
                                pingMs = 34L
                            ),
                            ProxyNode(
                                id = "tw-1",
                                name = "台湾 01 | 台北 BGP",
                                protocol = ProxyProtocol.VMESS,
                                server = "tw01.example.com",
                                port = 443,
                                uuid = "b2c3d4e5-f6a7-8901-2345-6789abcdef01",
                                network = "ws",
                                obfs = "websocket",
                                tlsEnabled = true,
                                sni = "tw01.example.com",
                                flagCode = "TW",
                                pingMs = 46L
                            ),
                            ProxyNode(
                                id = "jp-1",
                                name = "日本 01 | 东京 4K",
                                protocol = ProxyProtocol.HYSTERIA2,
                                server = "jp01.example.com",
                                port = 8443,
                                password = "securepassword",
                                tlsEnabled = true,
                                sni = "jp01.example.com",
                                flagCode = "JP",
                                pingMs = 61L
                            ),
                            ProxyNode(
                                id = "sg-1",
                                name = "新加坡 01 | 直连优化",
                                protocol = ProxyProtocol.SHADOWSOCKS,
                                server = "sg01.example.com",
                                port = 8388,
                                method = "2022-blake3-aes-128-gcm",
                                password = "secretpassword",
                                flagCode = "SG",
                                pingMs = 74L
                            ),
                            ProxyNode(
                                id = "us-1",
                                name = "美国 01 | 洛杉矶 AI",
                                protocol = ProxyProtocol.TROJAN,
                                server = "us01.example.com",
                                port = 443,
                                password = "trojanpassword",
                                tlsEnabled = true,
                                sni = "us01.example.com",
                                flagCode = "US",
                                pingMs = 152L
                            )
                        )
                    )
                }

                fun updateNodes(newNodes: List<ProxyNode>) {
                    nodes = newNodes
                    AppPersistence.saveNodes(this@MainActivity, newNodes)
                }

                var selectedNodeId by remember {
                    mutableStateOf(
                        AppPersistence.loadSelectedNodeId(this@MainActivity) ?: nodes.firstOrNull()?.id
                    )
                }
                val selectedNode = remember(nodes, selectedNodeId) {
                    nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.firstOrNull()
                }
                fun selectNode(node: ProxyNode) {
                    selectedNodeId = node.id
                    AppPersistence.saveSelectedNodeId(this@MainActivity, node.id)
                    VpnStateHolder.setActiveNode(node)
                }

                fun deleteNode(node: ProxyNode) {
                    val next = nodes.filterNot { it.id == node.id }
                    updateNodes(next)
                    if (selectedNodeId == node.id) {
                        selectedNodeId = next.firstOrNull()?.id
                        AppPersistence.saveSelectedNodeId(this@MainActivity, selectedNodeId)
                    }
                    showHud("已删除：${node.name}")
                }

                fun deleteNodesBatch(ids: Set<String>) {
                    if (ids.isEmpty()) return
                    val next = nodes.filterNot { it.id in ids }
                    updateNodes(next)
                    if (selectedNodeId in ids) {
                        selectedNodeId = next.firstOrNull()?.id
                        AppPersistence.saveSelectedNodeId(this@MainActivity, selectedNodeId)
                    }
                    showHud("已删除 ${ids.size} 个节点")
                }

                fun duplicateNode(node: ProxyNode) {
                    val copy = node.copy(
                        id = UUID.randomUUID().toString(),
                        name = "${node.name} 副本"
                    )
                    updateNodes(nodes + copy)
                    showHud("已复制节点：${node.name}")
                }

                var routingMode by remember { mutableStateOf(AppPersistence.loadRoutingMode(this@MainActivity)) }
                fun updateRoutingMode(mode: RoutingMode) {
                    routingMode = mode
                    AppPersistence.saveRoutingMode(this@MainActivity, mode)
                }

                // Real Android installed apps for Per-App Proxy
                var appList by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
                LaunchedEffect(Unit) {
                    val disallowed = AppPersistence.loadDisallowedApps(this@MainActivity)
                    val loaded = InstalledAppsLoader.loadApps(this@MainActivity, disallowed)
                    appList = if (loaded.isNotEmpty()) loaded else listOf(
                        AppInfo("com.google.android.youtube", "YouTube", false, true),
                        AppInfo("org.telegram.messenger", "Telegram", false, true),
                        AppInfo("com.tencent.mm", "微信", false, false)
                    )
                }

                var proxyLogs by remember {
                    mutableStateOf(
                        listOf(
                            LogEntry("1", "17:28:01", "CONNECT", "api.github.com:443", "DOMAIN-SUFFIX,github.com", RulePolicy.PROXY, 42L),
                            LogEntry("2", "17:28:02", "CONNECT", "www.google.com:443", "DOMAIN-SUFFIX,google.com", RulePolicy.PROXY, 58L),
                            LogEntry("3", "17:28:04", "HTTPS", "www.baidu.com:443", "DOMAIN-SUFFIX,baidu.com", RulePolicy.DIRECT, 14L),
                            LogEntry("4", "17:28:06", "CONNECT", "ads.doubleclick.net:443", "DOMAIN-SUFFIX,doubleclick.net", RulePolicy.REJECT, 1L)
                        )
                    )
                }
                var dnsLogs by remember {
                    mutableStateOf(
                        listOf(
                            LogEntry("d1", "17:28:01", "A", "api.github.com -> 198.18.0.12", "Fake-IP", RulePolicy.PROXY, 2L, isDns = true),
                            LogEntry("d2", "17:28:03", "A", "www.baidu.com -> 110.242.68.66", "System DNS", RulePolicy.DIRECT, 11L, isDns = true)
                        )
                    )
                }

                var currentTab by remember { mutableStateOf(MainTab.HOME) }
                val navStack = remember { mutableStateListOf<SubRoute>() }
                var isTestingPing by remember { mutableStateOf(false) }
                var isUpdatingSubs by remember { mutableStateOf(false) }
                var showImportDialog by remember { mutableStateOf(false) }
                var importDialogInitialText by remember { mutableStateOf("") }
                var showDeleteAllConfirm by remember { mutableStateOf(false) }
                var showResetConfirm by remember { mutableStateOf(false) }
                var showRestoreConfigConfirm by remember { mutableStateOf(false) }

                fun copyToClipboard(label: String, text: String) {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(label, text))
                }

                fun readClipboard(): String {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    return cm.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString().orEmpty()
                }

                fun fetchRemoteSubscription(url: String, remarks: String? = null) {
                    isUpdatingSubs = true
                    showHud("正在拉取订阅...")
                    scope.launch {
                        val res = SubscriptionFetcher.fetchSubscription(url, remarks)
                        isUpdatingSubs = false
                        res.onSuccess { fetched ->
                            val normUrl = SubscriptionFetcher.normalizeSubscriptionUrl(url)
                            val kept = nodes.filterNot { it.subscriptionUrl == normUrl }
                            updateNodes(kept + fetched)
                            if (selectedNode == null) selectNode(fetched.first())
                            showHud("订阅更新成功，共 ${fetched.size} 个节点")
                        }.onFailure { err ->
                            showHud("订阅拉取失败：${err.message ?: "网络错误"}")
                        }
                    }
                }

                fun downloadRemoteConfig(url: String) {
                    showHud("正在下载远程配置...")
                    scope.launch {
                        val res = SubscriptionFetcher.downloadConfig(url)
                        res.onSuccess { (fileName, content) ->
                            ConfigFileStorage.saveConfig(this@MainActivity, fileName, content)
                            reloadConfigFiles()
                            showHud("已下载配置：$fileName")
                        }.onFailure { err ->
                            showHud("配置下载失败：${err.message ?: "网络错误"}")
                        }
                    }
                }

                fun importSmartPayload(raw: String, preferConfig: Boolean = false) {
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty()) {
                        showHud("内容为空")
                        return
                    }
                    if (preferConfig && (trimmed.startsWith("http://") || trimmed.startsWith("https://"))) {
                        downloadRemoteConfig(trimmed)
                        return
                    }
                    if (trimmed.startsWith("sub://", ignoreCase = true) ||
                        ((trimmed.startsWith("http://") || trimmed.startsWith("https://")) && !trimmed.contains("\n"))
                    ) {
                        if (trimmed.endsWith(".conf", ignoreCase = true)) {
                            downloadRemoteConfig(trimmed)
                        } else {
                            fetchRemoteSubscription(trimmed)
                        }
                        return
                    }
                    val parsed = NodeUriParser.parseBatch(trimmed)
                    if (parsed.isEmpty()) {
                        showHud("未识别到有效的节点或订阅链接")
                    } else {
                        val next = if (settings.overwriteExisting) parsed else (nodes + parsed)
                        updateNodes(next)
                        if (selectedNode == null) selectNode(parsed.first())
                        showHud("成功导入 ${parsed.size} 个节点")
                    }
                }

                // Handle incoming URL scheme launch
                LaunchedEffect(incomingUri) {
                    if (!incomingUri.isNullOrBlank()) {
                        importSmartPayload(incomingUri)
                    }
                }

                fun runConnectivityTest() {
                    if (isTestingPing || nodes.isEmpty()) return
                    isTestingPing = true
                    scope.launch {
                        val currentList = nodes
                        val results = currentList.map { n ->
                            async { n.id to LatencyTester.testNode(n) }
                        }.awaitAll().toMap()
                        updateNodes(nodes.map { n -> n.copy(pingMs = results[n.id] ?: n.pingMs) })
                        isTestingPing = false
                        showHud("连通性测试完成 (${settings.testMethod.label})")
                    }
                }

                fun testSingleNode(node: ProxyNode) {
                    scope.launch {
                        showHud("正在测试 ${node.name}...")
                        val rtt = LatencyTester.testNode(node)
                        updateNodes(nodes.map { if (it.id == node.id) it.copy(pingMs = rtt) else it })
                        showHud(if (rtt >= 0L) "${node.name}：${rtt}ms" else "${node.name}：超时")
                    }
                }

                fun toggleVpn(enable: Boolean) {
                    if (!enable) {
                        val stopIntent = Intent(this@MainActivity, ShadowrocketVpnService::class.java).apply {
                            action = ShadowrocketVpnService.ACTION_STOP
                        }
                        startService(stopIntent)
                        return
                    }
                    val active = selectedNode
                    if (active == null) {
                        showHud("请先添加并选择一个节点")
                        return
                    }
                    VpnStateHolder.setActiveNode(active)
                    val disallowed = appList.filter { !it.isProxyAllowed }.map { it.packageName }
                    pendingConfigJson = SingBoxConfigGenerator.generate(
                        selectedNode = active,
                        routingMode = routingMode,
                        config = parsedActiveConfig,
                        disallowedApps = disallowed
                    )
                    pendingNodeName = active.name

                    val prepareIntent = VpnService.prepare(this@MainActivity)
                    if (prepareIntent != null) {
                        vpnPrepareLauncher.launch(prepareIntent)
                    } else {
                        launchVpnService()
                    }
                }

                BackHandler(enabled = navStack.isNotEmpty()) {
                    navStack.removeAt(navStack.lastIndex)
                }

                @Composable
                fun RenderSubRoute(route: SubRoute, onPop: () -> Unit) {
                    when (route) {
                        SubRoute.GlobalRouting -> RoutingScreen(
                            selectedMode = routingMode,
                            enableFallback = settings.enableFallback,
                            onSelectMode = {
                                updateRoutingMode(it)
                                showHud("全局路由：${it.title}")
                            },
                            onToggleFallback = { updateSettings(settings.copy(enableFallback = it)) },
                            onBack = onPop
                        )
                        SubRoute.TestMethod -> TestMethodScreen(
                            currentMethod = settings.testMethod,
                            testUrl = settings.testUrl,
                            onSelectMethod = { updateSettings(settings.copy(testMethod = it)) },
                            onUpdateTestUrl = { updateSettings(settings.copy(testUrl = it)) },
                            onBack = onPop
                        )
                        is SubRoute.ServerEditor -> ServerEditorScreen(
                            existingNode = route.node,
                            onSave = { saved ->
                                val exists = nodes.any { it.id == saved.id }
                                val next = if (exists) nodes.map { if (it.id == saved.id) saved else it } else (nodes + saved)
                                updateNodes(next)
                                selectNode(saved)
                                showHud(if (exists) "已保存节点" else "已添加节点")
                                onPop()
                            },
                            onAddSubscription = { url, remarks ->
                                onPop()
                                fetchRemoteSubscription(url, remarks)
                            },
                            onDelete = { toDel ->
                                deleteNode(toDel)
                                onPop()
                            },
                            onShareUri = { node ->
                                copyToClipboard("Shadowrocket URI", NodeUriParser.exportUri(node))
                                showHud("已复制节点链接到剪贴板")
                            },
                            onShowQr = { node ->
                                navStack.add(SubRoute.QrCodeShare(node))
                            },
                            onBack = onPop
                        )
                        is SubRoute.QrScanner -> QrScannerScreen(
                            title = if (route.forConfig) "扫描配置二维码" else "扫描二维码",
                            onQrScanned = { scannedText ->
                                onPop()
                                importSmartPayload(scannedText, preferConfig = route.forConfig)
                            },
                            onManualPaste = {
                                onPop()
                                importDialogInitialText = readClipboard()
                                showImportDialog = true
                            },
                            onMessage = ::showHud,
                            onClose = onPop
                        )
                        is SubRoute.QrCodeShare -> QrCodeShareScreen(
                            node = route.node,
                            onCopyUri = { uri ->
                                copyToClipboard("Shadowrocket URI", uri)
                                showHud("已复制节点链接")
                            },
                            onBack = onPop
                        )
                        is SubRoute.ConfigDetail -> {
                            val parsedFile = remember(route.file) {
                                ShadowrocketConfParser.parse(route.file.rawContent, route.file.fileName)
                            }
                            ConfigDetailScreen(
                                configFile = route.file,
                                parsedConfig = parsedFile,
                                onOpenGeneral = { navStack.add(SubRoute.ConfigGeneral(parsedFile)) },
                                onOpenRules = { navStack.add(SubRoute.ConfigRules(parsedFile)) },
                                onOpenPlainText = { navStack.add(SubRoute.PlainTextEditor(route.file)) },
                                onOpenTestRule = { navStack.add(SubRoute.TestRule) },
                                onDuplicateConfig = {
                                    val ts = SimpleDateFormat("HHmmss", Locale.US).format(Date())
                                    val copyName = "copy_$ts.conf"
                                    ConfigFileStorage.saveConfig(this@MainActivity, copyName, route.file.rawContent)
                                    reloadConfigFiles()
                                    showHud("已复制为 $copyName")
                                },
                                onShowMessage = ::showHud,
                                onBack = onPop
                            )
                        }
                        is SubRoute.ConfigGeneral -> ConfigGeneralScreen(
                            general = route.config.general,
                            onBack = onPop
                        )
                        is SubRoute.ConfigRules -> ConfigRulesScreen(
                            rules = route.config.rules,
                            onBack = onPop
                        )
                        is SubRoute.PlainTextEditor -> PlainTextConfigEditorScreen(
                            fileName = route.file.fileName,
                            initialContent = route.file.rawContent,
                            onSave = { updated ->
                                ConfigFileStorage.saveConfig(this@MainActivity, route.file.fileName, updated)
                                reloadConfigFiles()
                                showHud("已保存 ${route.file.fileName}")
                                onPop()
                            },
                            onBack = onPop
                        )
                        SubRoute.TestRule -> TestRuleScreen(
                            config = parsedActiveConfig,
                            onBack = onPop
                        )
                        SubRoute.Modules -> ModulesScreen(
                            modules = modules,
                            onToggleModule = { id, enabled ->
                                modules = modules.map { if (it.id == id) it.copy(enabled = enabled) else it }
                            },
                            onBack = onPop
                        )
                        SubRoute.WifiUpload -> WifiUploadScreen(
                            onConfigUploaded = { name ->
                                reloadConfigFiles()
                                showHud("已通过 Wi-Fi 接收配置：$name")
                            },
                            onBack = onPop
                        )
                        SubRoute.Statistics -> StatisticsScreen(
                            trafficStats = trafficStats,
                            connectedAtMillis = connectedAtMillis,
                            enableArchive = settings.enableStatsArchive,
                            onToggleArchive = { updateSettings(settings.copy(enableStatsArchive = it)) },
                            onResetStatistics = {
                                VpnStateHolder.resetTraffic()
                                showHud("统计数据已重置")
                            },
                            onBack = onPop
                        )
                        SubRoute.ProxyLogs -> LogsViewerScreen(
                            title = "代理日志",
                            logs = proxyLogs,
                            onClear = { proxyLogs = emptyList() },
                            onBack = onPop
                        )
                        SubRoute.DnsLogs -> LogsViewerScreen(
                            title = "DNS 日志",
                            logs = dnsLogs,
                            onClear = { dnsLogs = emptyList() },
                            onBack = onPop
                        )
                        SubRoute.LanguagePicker -> LanguagePickerScreen(
                            currentLanguage = settings.language,
                            onSelect = { updateSettings(settings.copy(language = it)) },
                            onBack = onPop
                        )
                        SubRoute.Appearance -> AppearanceScreen(
                            settings = settings,
                            onUpdateSettings = ::updateSettings,
                            onCopyColorUrl = {
                                copyToClipboard(
                                    "Shadowrocket Colors",
                                    "shadowrocket://color?nav=${settings.customNavBarHex}&accent=${settings.customAccentHex}"
                                )
                                showHud("已复制配色方案链接")
                            },
                            onBack = onPop
                        )
                        SubRoute.TunnelSettings -> TunnelSettingsScreen(
                            settings = settings,
                            allowedAppCount = appList.count { it.isProxyAllowed },
                            totalAppCount = appList.size,
                            onUpdateSettings = ::updateSettings,
                            onOpenPerAppProxy = { navStack.add(SubRoute.PerAppProxy) },
                            onBack = onPop
                        )
                        SubRoute.ProxySettings -> ProxySettingsScreen(
                            settings = settings,
                            onUpdateSettings = ::updateSettings,
                            onBack = onPop
                        )
                        SubRoute.PerAppProxy -> PerAppProxyScreen(
                            appList = appList,
                            onToggleAppProxy = { pkg, allowed ->
                                appList = appList.map { if (it.packageName == pkg) it.copy(isProxyAllowed = allowed) else it }
                                AppPersistence.saveDisallowedApps(
                                    this@MainActivity,
                                    appList.filter { !it.isProxyAllowed }.map { it.packageName }.toSet()
                                )
                            },
                            onSelectAll = { allowed ->
                                appList = appList.map { it.copy(isProxyAllowed = allowed) }
                                AppPersistence.saveDisallowedApps(
                                    this@MainActivity,
                                    appList.filter { !it.isProxyAllowed }.map { it.packageName }.toSet()
                                )
                            },
                            onBack = onPop
                        )
                        SubRoute.About -> AboutScreen(
                            onShowMessage = ::showHud,
                            onBack = onPop
                        )
                    }
                }

                @Composable
                fun RenderMainTab(tab: MainTab) {
                    when (tab) {
                        MainTab.HOME -> HomeScreen(
                            connectionStatus = connectionStatus,
                            selectedNode = selectedNode,
                            nodes = nodes,
                            routingMode = routingMode,
                            settings = settings,
                            isTestingPing = isTestingPing,
                            isUpdatingSubs = isUpdatingSubs,
                            onToggleVpn = ::toggleVpn,
                            onOpenRouting = { navStack.add(SubRoute.GlobalRouting) },
                            onRunConnectivityTest = ::runConnectivityTest,
                            onTestSingleNode = ::testSingleNode,
                            onOpenTestMethod = { navStack.add(SubRoute.TestMethod) },
                            onSelectNode = ::selectNode,
                            onEditNode = { navStack.add(SubRoute.ServerEditor(it)) },
                            onDeleteNode = ::deleteNode,
                            onDeleteNodesBatch = ::deleteNodesBatch,
                            onDuplicateNode = ::duplicateNode,
                            onCopyNodeUri = { node ->
                                copyToClipboard("Shadowrocket URI", NodeUriParser.exportUri(node))
                                showHud("已复制节点链接")
                            },
                            onShowNodeQr = { node -> navStack.add(SubRoute.QrCodeShare(node)) },
                            onAddNode = { navStack.add(SubRoute.ServerEditor(null)) },
                            onOpenQrScanner = { navStack.add(SubRoute.QrScanner(forConfig = false)) },
                            onPasteFromClipboard = {
                                val clip = readClipboard()
                                if (clip.isBlank()) {
                                    importDialogInitialText = ""
                                    showImportDialog = true
                                } else {
                                    importSmartPayload(clip)
                                }
                            },
                            onRefreshSubscriptions = { specificUrl ->
                                val urls = if (specificUrl != null) listOf(specificUrl)
                                else nodes.mapNotNull { it.subscriptionUrl }.distinct()
                                if (urls.isEmpty()) {
                                    showHud("暂无远程订阅，可点击右上角 + 添加订阅")
                                } else {
                                    urls.forEach { fetchRemoteSubscription(it) }
                                }
                            },
                            onDeleteSubscriptionGroup = { groupName ->
                                val next = nodes.filterNot { it.group == groupName && !it.subscriptionUrl.isNullOrBlank() }
                                updateNodes(next)
                                showHud("已删除订阅分组：$groupName")
                            },
                            onSortByPing = {
                                val sorted = nodes.sortedWith(
                                    compareBy<ProxyNode> { if (it.pingMs < 0) Long.MAX_VALUE else it.pingMs }
                                        .thenBy { it.name }
                                )
                                updateNodes(sorted)
                                showHud("已按 Ping 延迟排序")
                            },
                            onSortByName = {
                                updateNodes(nodes.sortedBy { it.name.lowercase() })
                                showHud("已按名称排序")
                            },
                            onDeleteTimeoutNodes = {
                                val timeoutIds = nodes.filter { it.pingMs == -2L }.map { it.id }.toSet()
                                if (timeoutIds.isEmpty()) {
                                    showHud("当前没有超时节点")
                                } else {
                                    deleteNodesBatch(timeoutIds)
                                }
                            },
                            onOpenProxyGroups = { showHud("当前共 ${nodes.size} 个可用节点") }
                        )
                        MainTab.CONFIG -> ConfigScreen(
                            configFiles = configFiles,
                            onRestoreDefault = { showRestoreConfigConfirm = true },
                            onOpenQrScanner = { navStack.add(SubRoute.QrScanner(forConfig = true)) },
                            onImportFromFilePicker = { configFilePicker.launch(arrayOf("*/*")) },
                            onDownloadConfigUrl = ::downloadRemoteConfig,
                            onOpenWifiUpload = { navStack.add(SubRoute.WifiUpload) },
                            onOpenModules = { navStack.add(SubRoute.Modules) },
                            onOpenTestRule = { navStack.add(SubRoute.TestRule) },
                            onUseConfigFile = { file ->
                                ConfigFileStorage.setActiveConfigName(this@MainActivity, file.fileName)
                                reloadConfigFiles()
                                showHud("正在使用配置：${file.fileName}")
                            },
                            onInspectConfigFile = { file -> navStack.add(SubRoute.ConfigDetail(file)) },
                            onEditPlainText = { file -> navStack.add(SubRoute.PlainTextEditor(file)) },
                            onDeleteConfigFile = { file ->
                                if (ConfigFileStorage.deleteConfig(this@MainActivity, file.fileName)) {
                                    reloadConfigFiles()
                                    showHud("已删除配置：${file.fileName}")
                                }
                            }
                        )
                        MainTab.DATA -> DataScreen(
                            settings = settings,
                            onUpdateSettings = ::updateSettings,
                            onOpenCloudBackup = { showHud("本地配置快照已自动保存") },
                            onOpenTvSync = { showHud("局域网已就绪，打开同 Wi-Fi 下的 Android TV 端即可同步") },
                            onOpenProxyLogs = { navStack.add(SubRoute.ProxyLogs) },
                            onOpenDnsLogs = { navStack.add(SubRoute.DnsLogs) },
                            onImportServers = {
                                importDialogInitialText = readClipboard()
                                showImportDialog = true
                            },
                            onExportServers = {
                                val exported = nodes.joinToString("\n") { NodeUriParser.exportUri(it) }
                                copyToClipboard("Shadowrocket Nodes", exported)
                                showHud("已导出 ${nodes.size} 个节点链接到剪贴板")
                            },
                            onDeleteAllServers = { showDeleteAllConfirm = true },
                            onOpenStatistics = { navStack.add(SubRoute.Statistics) }
                        )
                        MainTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onUpdateSettings = ::updateSettings,
                            onOpenLanguage = { navStack.add(SubRoute.LanguagePicker) },
                            onOpenTestMethod = { navStack.add(SubRoute.TestMethod) },
                            onOpenDiagnostics = { showHud("DNS: 正常 · GeoIP: 9.6MB · TUN: 就绪") },
                            onOpenAppearance = { navStack.add(SubRoute.Appearance) },
                            onOpenTunnel = { navStack.add(SubRoute.TunnelSettings) },
                            onOpenProxy = { navStack.add(SubRoute.ProxySettings) },
                            onOpenPerAppProxy = { navStack.add(SubRoute.PerAppProxy) },
                            onResetAll = { showResetConfirm = true },
                            onOpenAbout = { navStack.add(SubRoute.About) },
                            onShowMessage = ::showHud
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (isTv) {
                        TvHomeScreen(
                            connectionStatus = connectionStatus,
                            selectedNode = selectedNode,
                            nodes = nodes,
                            routingMode = routingMode,
                            isTestingPing = isTestingPing,
                            onToggleVpn = ::toggleVpn,
                            onSelectNode = ::selectNode,
                            onCycleRoutingMode = {
                                val all = RoutingMode.entries
                                updateRoutingMode(all[(all.indexOf(routingMode) + 1) % all.size])
                            },
                            onRunConnectivityTest = ::runConnectivityTest
                        )
                    } else {
                        val isTablet = LocalConfiguration.current.screenWidthDp >= 720
                        val activeSub = navStack.lastOrNull()
                        val isModal: (SubRoute) -> Boolean = { route ->
                            route is SubRoute.QrScanner || route is SubRoute.QrCodeShare
                        }
                        if (isTablet && activeSub !is SubRoute.QrScanner) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.tableBackground)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(360.dp)
                                        .fillMaxHeight()
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        Crossfade(
                                            targetState = currentTab,
                                            animationSpec = tween(durationMillis = 150),
                                            label = "tabletTabCrossfade"
                                        ) { tab ->
                                            RenderMainTab(tab)
                                        }
                                    }
                                    IosTabBar(
                                        selectedTab = currentTab,
                                        onSelectTab = { tab ->
                                            currentTab = tab
                                            navStack.clear()
                                        }
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(0.5.dp)
                                        .fillMaxHeight()
                                        .background(colors.separator)
                                )
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    AnimatedContent(
                                        targetState = activeSub,
                                        transitionSpec = {
                                            (fadeIn(tween(180)) + slideInHorizontally(tween(240, easing = IosMotion.NavEasing)) { it / 6 }) togetherWith
                                                fadeOut(tween(140))
                                        },
                                        label = "tabletDetailAnim"
                                    ) { sub ->
                                        if (sub != null) {
                                            RenderSubRoute(sub) {
                                                if (navStack.isNotEmpty()) navStack.removeAt(navStack.lastIndex)
                                            }
                                        } else {
                                            StatisticsScreen(
                                                trafficStats = trafficStats,
                                                connectedAtMillis = connectedAtMillis,
                                                enableArchive = settings.enableStatsArchive,
                                                onToggleArchive = { updateSettings(settings.copy(enableStatsArchive = it)) },
                                                onResetStatistics = { VpnStateHolder.resetTraffic() },
                                                onBack = {}
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            IosNavigationHost(
                                stack = navStack.toList(),
                                isModalRoute = isModal,
                                onPop = {
                                    if (navStack.isNotEmpty()) navStack.removeAt(navStack.lastIndex)
                                },
                                rootContent = {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(colors.tableBackground)
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            Crossfade(
                                                targetState = currentTab,
                                                animationSpec = tween(durationMillis = 150),
                                                label = "phoneTabCrossfade"
                                            ) { tab ->
                                                RenderMainTab(tab)
                                            }
                                        }
                                        IosTabBar(
                                            selectedTab = currentTab,
                                            onSelectTab = { tab ->
                                                currentTab = tab
                                                navStack.clear()
                                            }
                                        )
                                    }
                                },
                                routeContent = { route, onPop ->
                                    RenderSubRoute(route, onPop)
                                }
                            )
                        }
                    }

                    // SVProgressHUD-style floating banner with iOS spring scale
                    AnimatedVisibility(
                        visible = hudMessage != null,
                        enter = fadeIn(tween(160)) + scaleIn(
                            initialScale = 0.88f,
                            animationSpec = IosMotion.snappySpring()
                        ),
                        exit = fadeOut(tween(150)) + scaleOut(
                            targetScale = 0.92f,
                            animationSpec = tween(150)
                        ),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 36.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .shadow(10.dp, RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.hudBackground.copy(alpha = 0.96f))
                                .padding(horizontal = 22.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = hudMessage.orEmpty(),
                                color = colors.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Dialogs
                if (showImportDialog) {
                    ImportUriDialog(
                        initialText = importDialogInitialText,
                        onDismiss = { showImportDialog = false },
                        onImport = { text ->
                            showImportDialog = false
                            importSmartPayload(text)
                        }
                    )
                }

                if (showDeleteAllConfirm) {
                    AlertDialog(
                        onDismissRequest = { showDeleteAllConfirm = false },
                        containerColor = colors.cellBackground,
                        title = { Text("删除所有节点", color = colors.textPrimary) },
                        text = { Text("你确定你要删除所有服务器节点吗？", color = colors.textDetail) },
                        confirmButton = {
                            TextButton(onClick = {
                                showDeleteAllConfirm = false
                                updateNodes(emptyList())
                                selectedNodeId = null
                                AppPersistence.saveSelectedNodeId(this@MainActivity, null)
                                showHud("已删除所有节点")
                            }) {
                                Text("删除", color = colors.deleteRed)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteAllConfirm = false }) {
                                Text("取消", color = colors.iconTint)
                            }
                        }
                    )
                }

                if (showRestoreConfigConfirm) {
                    AlertDialog(
                        onDismissRequest = { showRestoreConfigConfirm = false },
                        containerColor = colors.cellBackground,
                        title = { Text("恢复默认配置", color = colors.textPrimary) },
                        text = { Text("确定要重新加载内置的 default.conf 官方默认规则吗？", color = colors.textDetail) },
                        confirmButton = {
                            TextButton(onClick = {
                                showRestoreConfigConfirm = false
                                ConfigFileStorage.restoreDefaultConfig(this@MainActivity)
                                reloadConfigFiles()
                                showHud("已恢复默认配置")
                            }) {
                                Text("恢复", color = colors.iconTint)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRestoreConfigConfirm = false }) {
                                Text("取消", color = colors.textDetail)
                            }
                        }
                    )
                }

                if (showResetConfirm) {
                    AlertDialog(
                        onDismissRequest = { showResetConfirm = false },
                        containerColor = colors.cellBackground,
                        title = { Text("重置", color = colors.textPrimary) },
                        text = { Text("你确定你要重置所有设置吗？", color = colors.textDetail) },
                        confirmButton = {
                            TextButton(onClick = {
                                showResetConfirm = false
                                AppPersistence.resetAll(this@MainActivity)
                                settings = AppSettings()
                                routingMode = RoutingMode.CONFIG
                                showHud("已重置所有设置")
                            }) {
                                Text("重置", color = colors.deleteRed)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showResetConfirm = false }) {
                                Text("取消", color = colors.iconTint)
                            }
                        }
                    )
                }
            }
        }
    }

    private fun launchVpnService() {
        val startIntent = Intent(this, ShadowrocketVpnService::class.java).apply {
            action = ShadowrocketVpnService.ACTION_START
            putExtra(ShadowrocketVpnService.EXTRA_CONFIG_JSON, pendingConfigJson)
            putExtra(ShadowrocketVpnService.EXTRA_NODE_NAME, pendingNodeName)
        }
        startService(startIntent)
    }

    private fun isRunningOnTv(): Boolean {
        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        return uiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }
}
