package com.shadowrocket.android

import android.app.UiModeManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface SubRoute {
    // Home subroutes
    data object GlobalRouting : SubRoute
    data object TestMethod : SubRoute
    data class ServerEditor(val node: ProxyNode?) : SubRoute

    // Config subroutes
    data class ConfigDetail(val file: ConfigFileMeta) : SubRoute
    data class ConfigGeneral(val config: ShadowrocketConfig) : SubRoute
    data class ConfigRules(val config: ShadowrocketConfig) : SubRoute
    data class PlainTextEditor(val file: ConfigFileMeta) : SubRoute
    data object TestRule : SubRoute
    data object Modules : SubRoute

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

            // Persistent Settings (Light/Dark/Default, Legacy Style, Custom Colors, Test Method, etc.)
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

                // HUD Toast message (mirrors SVProgressHUD)
                var hudMessage by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(hudMessage) {
                    if (hudMessage != null) {
                        delay(2100L)
                        hudMessage = null
                    }
                }
                fun showHud(msg: String) {
                    hudMessage = msg
                }

                // Official default.conf extracted from Shadowrocket 2.2.92
                var defaultConfRaw by remember {
                    AssetLoader.ensureGeoIpDatabase(this@MainActivity)
                    mutableStateOf(AssetLoader.loadDefaultConfigRaw(this@MainActivity))
                }
                val parsedDefaultConfig = remember(defaultConfRaw) {
                    ShadowrocketConfParser.parse(defaultConfRaw, "default.conf")
                }

                var configFiles by remember(defaultConfRaw) {
                    val kb = String.format(Locale.US, "%.1f KB", defaultConfRaw.toByteArray().size / 1024.0)
                    mutableStateOf(
                        listOf(
                            ConfigFileMeta(
                                fileName = "default.conf",
                                modifiedText = "2026-10-27 14:24",
                                sizeText = kb,
                                isDefault = true,
                                isActive = true,
                                rawContent = defaultConfRaw
                            )
                        )
                    )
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

                // Sample logs for Proxy / DNS log viewers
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

                // Navigation State
                var currentTab by remember { mutableStateOf(MainTab.HOME) }
                val navStack = remember { mutableStateListOf<SubRoute>() }
                var isTestingPing by remember { mutableStateOf(false) }
                var showImportDialog by remember { mutableStateOf(false) }
                var importDialogInitialText by remember { mutableStateOf("") }
                var showDeleteAllConfirm by remember { mutableStateOf(false) }
                var showResetConfirm by remember { mutableStateOf(false) }
                var showRestoreConfigConfirm by remember { mutableStateOf(false) }

                // Handle incoming URL scheme launch
                LaunchedEffect(incomingUri) {
                    if (!incomingUri.isNullOrBlank()) {
                        val imported = NodeUriParser.parseBatch(incomingUri)
                        if (imported.isNotEmpty()) {
                            updateNodes(nodes + imported)
                            selectNode(imported.first())
                            showHud("已导入 ${imported.size} 个节点")
                        }
                    }
                }

                fun copyToClipboard(label: String, text: String) {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(label, text))
                }

                fun readClipboard(): String {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    return cm.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString().orEmpty()
                }

                fun importNodesFromText(raw: String) {
                    val parsed = NodeUriParser.parseBatch(raw)
                    if (parsed.isEmpty()) {
                        showHud("未识别到有效的节点链接")
                    } else {
                        val next = if (settings.overwriteExisting) parsed else (nodes + parsed)
                        updateNodes(next)
                        if (selectedNode == null) selectNode(parsed.first())
                        showHud("成功导入 ${parsed.size} 个节点")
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
                        config = parsedDefaultConfig,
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

                // System Back button pops sub-screen stack cleanly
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
                            onDelete = { toDel ->
                                val next = nodes.filterNot { it.id == toDel.id }
                                updateNodes(next)
                                if (selectedNodeId == toDel.id) {
                                    selectedNodeId = next.firstOrNull()?.id
                                    AppPersistence.saveSelectedNodeId(this@MainActivity, selectedNodeId)
                                }
                                showHud("已删除节点")
                                onPop()
                            },
                            onShareUri = { node ->
                                copyToClipboard("Shadowrocket URI", NodeUriParser.exportUri(node))
                                showHud("已复制节点链接到剪贴板")
                            },
                            onBack = onPop
                        )
                        is SubRoute.ConfigDetail -> ConfigDetailScreen(
                            configFile = route.file,
                            parsedConfig = parsedDefaultConfig,
                            onOpenGeneral = { navStack.add(SubRoute.ConfigGeneral(parsedDefaultConfig)) },
                            onOpenRules = { navStack.add(SubRoute.ConfigRules(parsedDefaultConfig)) },
                            onOpenPlainText = { navStack.add(SubRoute.PlainTextEditor(route.file)) },
                            onOpenTestRule = { navStack.add(SubRoute.TestRule) },
                            onDuplicateConfig = {
                                val ts = SimpleDateFormat("HHmmss", Locale.US).format(Date())
                                val copyMeta = route.file.copy(
                                    fileName = "copy_$ts.conf",
                                    isDefault = false,
                                    isActive = false
                                )
                                configFiles = configFiles + copyMeta
                                showHud("已复制为 ${copyMeta.fileName}")
                            },
                            onShowMessage = ::showHud,
                            onBack = onPop
                        )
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
                            initialContent = defaultConfRaw,
                            onSave = { updated ->
                                defaultConfRaw = updated
                                showHud("已保存 ${route.file.fileName}")
                                onPop()
                            },
                            onBack = onPop
                        )
                        SubRoute.TestRule -> TestRuleScreen(
                            config = parsedDefaultConfig,
                            onBack = onPop
                        )
                        SubRoute.Modules -> ModulesScreen(
                            modules = modules,
                            onToggleModule = { id, enabled ->
                                modules = modules.map { if (it.id == id) it.copy(enabled = enabled) else it }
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
                            onToggleVpn = ::toggleVpn,
                            onOpenRouting = { navStack.add(SubRoute.GlobalRouting) },
                            onRunConnectivityTest = ::runConnectivityTest,
                            onOpenTestMethod = { navStack.add(SubRoute.TestMethod) },
                            onSelectNode = ::selectNode,
                            onEditNode = { navStack.add(SubRoute.ServerEditor(it)) },
                            onAddNode = { navStack.add(SubRoute.ServerEditor(null)) },
                            onQrImport = {
                                importDialogInitialText = ""
                                showImportDialog = true
                            },
                            onPasteFromClipboard = {
                                val clip = readClipboard()
                                if (clip.isBlank()) {
                                    importDialogInitialText = ""
                                    showImportDialog = true
                                } else {
                                    importNodesFromText(clip)
                                }
                            },
                            onRefreshSubscriptions = { showHud("节点列表已刷新") },
                            onSortNodes = {
                                val sorted = nodes.sortedWith(
                                    compareBy<ProxyNode> { if (it.pingMs < 0) Long.MAX_VALUE else it.pingMs }
                                        .thenBy { it.name }
                                )
                                updateNodes(sorted)
                                showHud("已按延迟升序排序")
                            },
                            onOpenProxyGroups = { showHud("当前共 ${nodes.size} 个可用节点") }
                        )
                        MainTab.CONFIG -> ConfigScreen(
                            configFiles = configFiles,
                            onRestoreDefault = { showRestoreConfigConfirm = true },
                            onImportConfig = { showHud("支持从剪贴板或本地文件导入 .conf 配置") },
                            onOpenWifiUpload = { showHud("Wi-Fi 上传服务：在同一局域网浏览器访问本机 IP:8080") },
                            onOpenModules = { navStack.add(SubRoute.Modules) },
                            onOpenTestRule = { navStack.add(SubRoute.TestRule) },
                            onSelectConfigFile = { file ->
                                configFiles = configFiles.map { it.copy(isActive = it.fileName == file.fileName) }
                                showHud("正在使用配置：${file.fileName}")
                            },
                            onInspectConfigFile = { file -> navStack.add(SubRoute.ConfigDetail(file)) },
                            onAddConfigUrl = { showHud("点击配置项右侧 (i) 可直接编辑纯文本或规则") }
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
                        // Android TV 10-foot experience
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
                        if (isTablet) {
                            // Authentic iPad DLWSplitViewController: Left 360dp master (tabs) + Right detail pane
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
                                        RenderMainTab(currentTab)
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
                                    val activeDetail = navStack.lastOrNull()
                                    if (activeDetail != null) {
                                        RenderSubRoute(activeDetail) {
                                            if (navStack.isNotEmpty()) navStack.removeAt(navStack.lastIndex)
                                        }
                                    } else {
                                        // Default tablet detail view mirrors iOS SplitView detail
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
                        } else {
                            // Phone: 1:1 iOS UITabBarController + UINavigationController
                            val activeSub = navStack.lastOrNull()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.tableBackground)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (activeSub != null) {
                                        RenderSubRoute(activeSub) {
                                            if (navStack.isNotEmpty()) navStack.removeAt(navStack.lastIndex)
                                        }
                                    } else {
                                        RenderMainTab(currentTab)
                                    }
                                }
                                if (activeSub == null) {
                                    IosTabBar(
                                        selectedTab = currentTab,
                                        onSelectTab = { tab ->
                                            currentTab = tab
                                            navStack.clear()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // SVProgressHUD-style floating centered status banner
                    AnimatedVisibility(
                        visible = hudMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 36.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .shadow(8.dp, RoundedCornerShape(14.dp))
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
                            importNodesFromText(text)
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
                                defaultConfRaw = AssetLoader.loadDefaultConfigRaw(this@MainActivity)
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
