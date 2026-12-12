package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.R
import com.shadowrocket.android.core.model.AppSettings
import com.shadowrocket.android.core.model.AppearanceMode
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketIcons
import com.shadowrocket.android.ui.theme.parseHexColor

/**
 * Exact port of iOS DLWAppearanceViewController ("外观"):
 * - Appearance: 默认 / 浅色 / 深色
 * - Legacy Style ("传统样式") switch (toggles InsetGrouped vs classic full-width Grouped)
 * - Colors ("颜色"), Reset Colors ("重设颜色"), Copy URL ("复制网址")
 */
@Composable
fun AppearanceScreen(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onCopyColorUrl: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    var showModePicker by remember { mutableStateOf(false) }
    var showColorEditor by remember { mutableStateOf(false) }

    if (showModePicker) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(colors.tableBackground)
        ) {
            IosNavigationBar(title = "外观", onBackClick = { showModePicker = false })
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item {
                    IosGroupedSection(topSpacing = 14.dp) {
                        AppearanceMode.entries.forEachIndexed { idx, mode ->
                            IosTableRow(
                                title = mode.label,
                                showCheckmark = settings.appearanceMode == mode,
                                onClick = {
                                    onUpdateSettings(settings.copy(appearanceMode = mode))
                                    showModePicker = false
                                }
                            )
                            if (idx < AppearanceMode.entries.lastIndex) {
                                IosDivider(16.dp)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    if (showColorEditor) {
        ColorsEditorScreen(
            settings = settings,
            onSave = { updated ->
                onUpdateSettings(updated)
                showColorEditor = false
            },
            onBack = { showColorEditor = false },
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "外观", onBackClick = onBack, backLabel = "设置")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                IosGroupedSection(topSpacing = 14.dp) {
                    IosTableRow(
                        title = "外观",
                        detailText = settings.appearanceMode.label,
                        showChevron = true,
                        onClick = { showModePicker = true }
                    )
                }
            }

            item {
                IosGroupedSection(
                    footerTitle = "开启传统样式后，列表将切换为经典全宽分组风格；关闭则使用现代圆角分组风格。"
                ) {
                    IosTableRow(
                        title = "传统样式",
                        trailingContent = {
                            IosSwitch(
                                checked = settings.legacyStyle,
                                onCheckedChange = { onUpdateSettings(settings.copy(legacyStyle = it)) }
                            )
                        }
                    )
                }
            }

            item {
                IosGroupedSection(headerTitle = "颜色") {
                    IosTableRow(
                        title = "颜色",
                        showChevron = true,
                        onClick = { showColorEditor = true }
                    )
                    IosDivider(16.dp)
                    IosTableRow(
                        title = "重设颜色",
                        onClick = {
                            onUpdateSettings(
                                settings.copy(
                                    customAccentHex = "#2473BD",
                                    customNavBarHex = "#2473BD"
                                )
                            )
                        }
                    )
                    IosDivider(16.dp)
                    IosTableRow(
                        title = "复制网址",
                        onClick = onCopyColorUrl
                    )
                }
            }
        }
    }
}

/**
 * Exact port of iOS DLWColorsViewController ("颜色" custom hex color editor with 24dp color circles).
 */
@Composable
fun ColorsEditorScreen(
    settings: AppSettings,
    onSave: (AppSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    var navBarHex by remember { mutableStateOf(settings.customNavBarHex) }
    var accentHex by remember { mutableStateOf(settings.customAccentHex) }

    val presets = listOf(
        "默认蓝 (Shadowrocket)" to "#2473BD",
        "苹果蓝 (iOS Blue)" to "#007AFF",
        "深邃靛 (Indigo)" to "#3F51B5",
        "翡翠绿 (Emerald)" to "#2E8B57",
        "暗夜黑 (Pure Black)" to "#1F1F1F",
        "珊瑚红 (Crimson)" to "#C0392B"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(
            title = "颜色",
            onBackClick = onBack,
            rightContent = {
                IosNavTextButton(
                    text = "保存",
                    onClick = {
                        onSave(
                            settings.copy(
                                customNavBarHex = navBarHex,
                                customAccentHex = accentHex
                            )
                        )
                    }
                )
            }
        )

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                IosGroupedSection(headerTitle = "自定义色值 (#RRGGBB)") {
                    ColorInputRow("导航栏颜色", navBarHex) { navBarHex = it }
                    IosDivider(16.dp)
                    ColorInputRow("按钮与图标", accentHex) { accentHex = it }
                }
            }

            item {
                IosGroupedSection(headerTitle = "快速配色预设") {
                    presets.forEachIndexed { idx, (name, hex) ->
                        IosTableRow(
                            title = name,
                            detailText = hex,
                            trailingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(hex, colors.iconTint))
                                        .border(0.5.dp, Color.Gray, CircleShape)
                                )
                            },
                            onClick = {
                                navBarHex = hex
                                accentHex = hex
                            }
                        )
                        if (idx < presets.lastIndex) {
                            IosDivider(16.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorInputRow(label: String, hex: String, onChange: (String) -> Unit) {
    val colors = LocalShadowrocketColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            IosTextInputRow(label = label, value = hex, placeholder = "#2473BD", onValueChange = onChange)
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(parseHexColor(hex, colors.iconTint))
                .border(0.5.dp, Color.Gray, CircleShape)
        )
    }
}

/**
 * Exact port of iOS DLWTunnelViewController ("隧道") + Android Per-App Proxy entry.
 */
@Composable
fun TunnelSettingsScreen(
    settings: AppSettings,
    allowedAppCount: Int,
    totalAppCount: Int,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenPerAppProxy: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "隧道", onBackClick = onBack, backLabel = "设置")

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                IosGroupedSection(
                    topSpacing = 14.dp,
                    footerTitle = "如果是，这个隧道的路由规则将优先于任何本地定义的路由。默认是否。"
                ) {
                    IosTableRow(
                        title = "强制路由",
                        trailingContent = {
                            IosSwitch(
                                checked = settings.enforceRoutes,
                                onCheckedChange = { onUpdateSettings(settings.copy(enforceRoutes = it)) }
                            )
                        }
                    )
                }
            }

            item {
                IosGroupedSection(
                    headerTitle = "包括所有网络",
                    footerTitle = "如果是，所有网络流量都会通过隧道路由，但有一些排除项。"
                ) {
                    IosTableRow(
                        title = "包括所有网络",
                        trailingContent = {
                            IosSwitch(
                                checked = settings.includeAllNetworks,
                                onCheckedChange = { onUpdateSettings(settings.copy(includeAllNetworks = it)) }
                            )
                        }
                    )
                }
            }

            item {
                IosGroupedSection(
                    headerTitle = "包括本地网络",
                    footerTitle = "如果是，所有发送到本地网络的流量将包括在隧道中。"
                ) {
                    IosTableRow(
                        title = "包括本地网络",
                        trailingContent = {
                            IosSwitch(
                                checked = settings.includeLocalNetworks,
                                onCheckedChange = { onUpdateSettings(settings.copy(includeLocalNetworks = it)) }
                            )
                        }
                    )
                }
            }

            // Android-exclusive Per-App Proxy integration
            item {
                IosGroupedSection(
                    headerTitle = "分应用代理 (Android 增强)",
                    footerTitle = "通过 Android VpnService 按应用粒度放行或接管流量，支持已安装的全部应用。"
                ) {
                    IosTableRow(
                        title = "分应用代理",
                        detailText = if (totalAppCount > 0) "$allowedAppCount/$totalAppCount" else "配置",
                        showChevron = true,
                        onClick = onOpenPerAppProxy
                    )
                }
            }
        }
    }
}

/**
 * Exact port of iOS DLWProxyViewController ("代理").
 */
@Composable
fun ProxySettingsScreen(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "代理", onBackClick = onBack, backLabel = "设置")

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                IosGroupedSection(
                    headerTitle = "兼容模式",
                    footerTitle = "该选项将阻止 Shadowrocket 设置为默认路由，以改善和某些应用的兼容性问题。"
                ) {
                    IosTableRow(
                        title = "兼容模式",
                        trailingContent = {
                            IosSwitch(
                                checked = settings.compatibilityMode,
                                onCheckedChange = { onUpdateSettings(settings.copy(compatibilityMode = it)) }
                            )
                        }
                    )
                }
            }

            item {
                IosGroupedSection(headerTitle = "代理共享") {
                    IosTableRow(
                        title = "启用共享",
                        trailingContent = {
                            IosSwitch(
                                checked = settings.proxyShareEnabled,
                                onCheckedChange = { onUpdateSettings(settings.copy(proxyShareEnabled = it)) }
                            )
                        }
                    )
                    IosDivider(16.dp)
                    IosTableRow(title = "代理端口", detailText = "${settings.proxySharePort}")
                }
            }

            item {
                IosGroupedSection(headerTitle = "前置代理") {
                    IosTableRow(title = "前置代理", detailText = "无", showChevron = true, onClick = {})
                }
            }

            item {
                IosGroupedSection(headerTitle = "代理类型") {
                    IosTableRow(title = "代理类型", detailText = "HTTP / SOCKS5", showChevron = true, onClick = {})
                }
            }
        }
    }
}

/**
 * Exact port of iOS DLWAboutViewController ("关于") with centered rounded App Icon header.
 */
@Composable
fun AboutScreen(
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "关于", onBackClick = onBack, backLabel = "设置")

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            // Exact centered rounded App Icon header from DLWAboutViewController
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.mipmap.ic_launcher),
                        contentDescription = "Shadowrocket",
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(17.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Shadowrocket",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Android 原生 1:1 移植版",
                        fontSize = 12.sp,
                        color = colors.textDetail
                    )
                }
            }

            item {
                IosGroupedSection {
                    IosTableRow(title = "版本", detailText = "2.2.92 (3445)")
                    IosDivider(16.dp)
                    IosTableRow(title = "支持平台", detailText = "手机 · 平板 · Android TV")
                }
            }

            item {
                IosGroupedSection {
                    IosTableRow(
                        title = "致谢",
                        iconGlyph = ShadowrocketIcons.STAR_RATE,
                        showChevron = true,
                        onClick = { onShowMessage("开源组件：sing-box, gVisor, BoringSSL, GeoLite2, FlagKit, Jetpack Compose") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "开源仓库",
                        iconGlyph = ShadowrocketIcons.ABOUT,
                        detailText = "gelimujiao/shadowrocket",
                        showChevron = true,
                        onClick = { onShowMessage("https://github.com/gelimujiao/shadowrocket") }
                    )
                }
            }
        }
    }
}

/**
 * Language picker matching DLWSettingsViewController language array.
 */
@Composable
fun LanguagePickerScreen(
    currentLanguage: String,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    val languages = listOf(
        "默认", "English", "中文简体", "中文繁體", "日本語", "한국어",
        "Tiếng Việt", "Русский язык", "Español", "Français", "Deutsch", "Italiano"
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "语言", onBackClick = onBack, backLabel = "设置")
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                IosGroupedSection(topSpacing = 14.dp) {
                    languages.forEachIndexed { idx, lang ->
                        IosTableRow(
                            title = lang,
                            showCheckmark = currentLanguage == lang,
                            onClick = {
                                onSelect(lang)
                                onBack()
                            }
                        )
                        if (idx < languages.lastIndex) {
                            IosDivider(16.dp)
                        }
                    }
                }
            }
        }
    }
}
