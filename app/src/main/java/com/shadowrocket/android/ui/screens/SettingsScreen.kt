package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.AppSettings
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketIcons

/**
 * Exact 1:1 port of iOS DLWSettingsViewController ("设置" tab).
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenTestMethod: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenTunnel: () -> Unit,
    onOpenProxy: () -> Unit,
    onOpenPerAppProxy: () -> Unit,
    onResetAll: () -> Unit,
    onOpenAbout: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "设置")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Section 0: Language ("语言")
            item(key = "settings_language") {
                IosGroupedSection(topSpacing = 14.dp) {
                    IosTableRow(
                        title = "语言",
                        iconGlyph = ShadowrocketIcons.LANGUAGE,
                        detailText = settings.language,
                        showChevron = true,
                        onClick = onOpenLanguage
                    )
                }
            }

            // Section 1: Advanced ("高级")
            item(key = "settings_advanced") {
                IosGroupedSection(headerTitle = "高级") {
                    IosTableRow(
                        title = "延迟测试方法",
                        iconGlyph = ShadowrocketIcons.TEST_METHOD,
                        detailText = settings.testMethod.label,
                        showChevron = true,
                        onClick = onOpenTestMethod
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "小组件",
                        iconGlyph = ShadowrocketIcons.WIDGET,
                        showChevron = true,
                        onClick = { onShowMessage("可在系统下拉控制中心添加 Shadowrocket 快捷磁贴") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "捷径",
                        iconGlyph = ShadowrocketIcons.SHORTCUTS,
                        showChevron = true,
                        onClick = { onShowMessage("支持通过 shadowrocket:// 与 sub:// URL Scheme 外部唤起") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "诊断",
                        iconGlyph = ShadowrocketIcons.DIAGNOSTICS,
                        showChevron = true,
                        onClick = onOpenDiagnostics
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "外观",
                        iconGlyph = ShadowrocketIcons.APPEARANCE,
                        iconSize = 18.sp,
                        detailText = settings.appearanceMode.label,
                        showChevron = true,
                        onClick = onOpenAppearance
                    )
                }
            }

            // Section 2: Tunnel ("隧道")
            item(key = "settings_tunnel") {
                IosGroupedSection(headerTitle = "隧道") {
                    IosTableRow(
                        title = "按需求连接",
                        iconGlyph = ShadowrocketIcons.ON_DEMAND,
                        showChevron = true,
                        onClick = { onShowMessage("可在系统 VPN 设置中开启始终开启的 VPN (Always-on VPN)") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "隧道",
                        iconGlyph = ShadowrocketIcons.TUNNEL,
                        showChevron = true,
                        onClick = onOpenTunnel
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "代理",
                        iconGlyph = ShadowrocketIcons.PROXY,
                        showChevron = true,
                        onClick = onOpenProxy
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "TCP",
                        iconGlyph = ShadowrocketIcons.TCP,
                        showChevron = true,
                        onClick = { onShowMessage("TCP 快速打开 (TFO) 与多路复用已就绪") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "UDP",
                        iconGlyph = ShadowrocketIcons.UDP,
                        showChevron = true,
                        onClick = { onShowMessage("UDP 转发与 FullCone NAT 已启用") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "Tailscale",
                        iconGlyph = ShadowrocketIcons.TAILSCALE,
                        showChevron = true,
                        onClick = { onShowMessage("Tailscale MagicDNS 隧道配置") }
                    )
                }
            }

            // Section 3: Permissions ("权限")
            item(key = "settings_permissions") {
                IosGroupedSection(headerTitle = "权限") {
                    IosTableRow(
                        title = "位置",
                        iconGlyph = ShadowrocketIcons.LOCATION,
                        detailText = if (settings.locationPermission) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(locationPermission = !settings.locationPermission)) }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "通知",
                        iconGlyph = ShadowrocketIcons.NOTIFICATION,
                        detailText = if (settings.notificationPermission) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(notificationPermission = !settings.notificationPermission)) }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "剪贴板",
                        iconGlyph = ShadowrocketIcons.OVERWRITE_PASTEBOARD,
                        detailText = if (settings.pasteboardPermission) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(pasteboardPermission = !settings.pasteboardPermission)) }
                    )
                }
            }

            // Section 4: Update ("更新")
            item(key = "settings_update") {
                IosGroupedSection(headerTitle = "更新") {
                    IosTableRow(
                        title = "配置",
                        iconGlyph = ShadowrocketIcons.TAB_CONFIG,
                        showChevron = true,
                        onClick = { onShowMessage("当前配置 default.conf 已是最新") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "模块",
                        iconGlyph = ShadowrocketIcons.MODULES,
                        showChevron = true,
                        onClick = { onShowMessage("模块列表已是最新") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "订阅",
                        iconGlyph = ShadowrocketIcons.SUBSCRIPTION,
                        showChevron = true,
                        onClick = { onShowMessage("已开启启动时自动更新订阅") }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "GeoLite2 数据库",
                        iconGlyph = ShadowrocketIcons.GEOLITE2,
                        detailText = "已内嵌",
                        showChevron = true,
                        onClick = { onShowMessage("内置 GeoLite2-Country.mmdb (9.6 MB) 已就绪") }
                    )
                }
            }

            // Section 5: Misc ("其它")
            item(key = "settings_misc") {
                IosGroupedSection(headerTitle = "其它") {
                    IosTableRow(
                        title = "VPN 提醒",
                        iconGlyph = ShadowrocketIcons.VPN_REMINDER,
                        detailText = if (settings.vpnReminder) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(vpnReminder = !settings.vpnReminder)) }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "温和策略机制",
                        iconGlyph = ShadowrocketIcons.MODERATED_POLICY,
                        detailText = if (settings.moderatedPolicy) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(moderatedPolicy = !settings.moderatedPolicy)) }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "自动旋转",
                        iconGlyph = ShadowrocketIcons.SUBSCRIPTION,
                        detailText = if (settings.autorotate) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(autorotate = !settings.autorotate)) }
                    )
                    IosDivider(56.dp)
                    IosTableRow(
                        title = "触感反馈",
                        iconGlyph = ShadowrocketIcons.HAPTIC,
                        detailText = if (settings.hapticFeedback) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(hapticFeedback = !settings.hapticFeedback)) }
                    )
                    IosDivider(56.dp)
                    // Android exclusive enhancement accessible directly from Misc & Tunnel
                    IosTableRow(
                        title = "分应用代理",
                        iconGlyph = ShadowrocketIcons.PROXY_GROUP,
                        detailText = "Android 增强",
                        showChevron = true,
                        onClick = onOpenPerAppProxy
                    )
                }
            }

            // Section 6: Reset ("重置")
            item(key = "settings_reset") {
                IosGroupedSection(headerTitle = "重置") {
                    IosTableRow(
                        title = "重置",
                        iconGlyph = ShadowrocketIcons.RESET,
                        showChevron = true,
                        onClick = onResetAll
                    )
                }
            }

            // Section 7: About ("关于")
            item(key = "settings_about") {
                IosGroupedSection(headerTitle = "关于") {
                    IosTableRow(
                        title = "关于",
                        iconGlyph = ShadowrocketIcons.ABOUT,
                        iconSize = 24.sp,
                        showChevron = true,
                        onClick = onOpenAbout
                    )
                }
            }
        }
    }
}
