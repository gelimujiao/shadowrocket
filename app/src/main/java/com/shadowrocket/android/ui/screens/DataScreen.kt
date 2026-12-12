package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.AppSettings
import com.shadowrocket.android.core.model.LogEntry
import com.shadowrocket.android.core.model.RulePolicy
import com.shadowrocket.android.core.vpn.TrafficStats
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketFonts
import com.shadowrocket.android.ui.theme.ShadowrocketIcons
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exact 1:1 port of iOS DLWDataViewController ("数据" tab).
 */
@Composable
fun DataScreen(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenCloudBackup: () -> Unit,
    onOpenTvSync: () -> Unit,
    onOpenProxyLogs: () -> Unit,
    onOpenDnsLogs: () -> Unit,
    onImportServers: () -> Unit,
    onExportServers: () -> Unit,
    onDeleteAllServers: () -> Unit,
    onOpenStatistics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "数据")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Section 0: Cloud / iCloud Backup
            item(key = "data_cloud") {
                IosGroupedSection(
                    topSpacing = 14.dp,
                    footerTitle = "使用云端同步备份配置和配置文件。"
                ) {
                    IosTableRow(
                        title = "云端备份",
                        iconGlyph = ShadowrocketIcons.IMPORT_CLOUD,
                        showChevron = true,
                        onClick = onOpenCloudBackup
                    )
                }
            }

            // Section 1: Android TV LAN Sync (mirrors Apple TV section in iOS Shadowrocket)
            item(key = "data_tv") {
                IosGroupedSection(
                    headerTitle = "Android TV",
                    footerTitle = "用于 Android 手机向同局域网内的 Android TV 设备发送 Shadowrocket 配置文件，代理服务器，脚本，模块等信息。"
                ) {
                    IosTableRow(
                        title = "Android TV",
                        iconGlyph = ShadowrocketIcons.TV_SYNC,
                        showChevron = true,
                        onClick = onOpenTvSync
                    )
                }
            }

            // Section 2: Logs ("日志")
            item(key = "data_logs") {
                IosGroupedSection(headerTitle = "日志") {
                    IosTableRow(
                        title = "自动删除",
                        iconGlyph = ShadowrocketIcons.AUTO_DELETE,
                        detailText = if (settings.logsAutoDelete) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(logsAutoDelete = !settings.logsAutoDelete)) }
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "代理",
                        iconGlyph = ShadowrocketIcons.PROXY,
                        showChevron = true,
                        onClick = onOpenProxyLogs
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "DNS",
                        iconGlyph = ShadowrocketIcons.DNS,
                        showChevron = true,
                        onClick = onOpenDnsLogs
                    )
                }
            }

            // Section 3: Servers ("服务器节点")
            item(key = "data_servers") {
                IosGroupedSection(headerTitle = "服务器节点") {
                    IosTableRow(
                        title = "覆盖现有",
                        iconGlyph = ShadowrocketIcons.OVERWRITE_PASTEBOARD,
                        detailText = if (settings.overwriteExisting) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(overwriteExisting = !settings.overwriteExisting)) }
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "自动重命名",
                        iconGlyph = ShadowrocketIcons.AUTO_RENAME,
                        detailText = if (settings.autoRename) "开启" else "关闭",
                        showChevron = true,
                        onClick = { onUpdateSettings(settings.copy(autoRename = !settings.autoRename)) }
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "导入节点...",
                        iconGlyph = ShadowrocketIcons.IMPORT_SERVERS,
                        iconSize = 20.sp,
                        showChevron = true,
                        onClick = onImportServers
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "导出节点",
                        iconGlyph = ShadowrocketIcons.EXPORT_SERVERS,
                        iconSize = 20.sp,
                        showChevron = true,
                        onClick = onExportServers
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "删除所有节点",
                        iconGlyph = ShadowrocketIcons.DELETE_SERVERS,
                        iconSize = 20.sp,
                        showChevron = true,
                        onClick = onDeleteAllServers
                    )
                }
            }

            // Section 4: Statistics ("统计")
            item(key = "data_statistics") {
                IosGroupedSection(headerTitle = "统计") {
                    IosTableRow(
                        title = "统计",
                        iconGlyph = ShadowrocketIcons.STATISTICS,
                        showChevron = true,
                        onClick = onOpenStatistics
                    )
                }
            }
        }
    }
}

/**
 * Exact 1:1 port of iOS DLWStatisticsViewController + DLWStatisticsTableViewCell + DLWBarChartTableViewCell.
 */
@Composable
fun StatisticsScreen(
    trafficStats: TrafficStats,
    connectedAtMillis: Long?,
    enableArchive: Boolean,
    onToggleArchive: (Boolean) -> Unit,
    onResetStatistics: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(connectedAtMillis) {
        while (connectedAtMillis != null) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val startTimeText = remember(connectedAtMillis) {
        if (connectedAtMillis == null) "00:00"
        else SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(connectedAtMillis))
    }

    val connectDurationText = remember(connectedAtMillis, nowMillis) {
        if (connectedAtMillis == null) "00:00"
        else {
            val sec = ((nowMillis - connectedAtMillis) / 1000L).coerceAtLeast(0L)
            val h = sec / 3600
            val m = (sec % 3600) / 60
            val s = sec % 60
            if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
            else String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(
            title = "统计",
            onBackClick = onBack,
            backLabel = "数据",
            rightContent = {
                IosNavTextButton(text = "重置", onClick = onResetStatistics)
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Section 0: Server ("服务器节点")
            item {
                IosGroupedSection(headerTitle = "服务器节点", topSpacing = 14.dp) {
                    IosTableRow(title = "开始时间", detailText = startTimeText)
                    IosDivider(16.dp)
                    IosTableRow(title = "连接时间", detailText = connectDurationText)
                }
            }

            // Section 1: Bandwidth ("流量") — exact 3-column DLWStatisticsTableViewCell
            item {
                IosGroupedSection(headerTitle = "流量") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            StatColumn(
                                header = "全部",
                                topIcon = ShadowrocketIcons.WIFI_UPLOAD,
                                topValue = formatBytes(trafficStats.wifiBytes + trafficStats.totalUpload + trafficStats.totalDownload),
                                bottomIcon = ShadowrocketIcons.WWAN,
                                bottomValue = formatBytes(trafficStats.wwanBytes),
                                modifier = Modifier.weight(1f)
                            )
                            StatColumn(
                                header = "代理",
                                topIcon = ShadowrocketIcons.UPLOAD_ARROW,
                                topValue = formatBytes(trafficStats.proxyUpload + trafficStats.totalUpload),
                                bottomIcon = ShadowrocketIcons.DOWNLOAD_ARROW,
                                bottomValue = formatBytes(trafficStats.proxyDownload + trafficStats.totalDownload),
                                modifier = Modifier.weight(1f)
                            )
                            StatColumn(
                                header = "直连",
                                topIcon = ShadowrocketIcons.UPLOAD_ARROW,
                                topValue = formatBytes(trafficStats.directUpload),
                                bottomIcon = ShadowrocketIcons.DOWNLOAD_ARROW,
                                bottomValue = formatBytes(trafficStats.directDownload),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Section 2: Config ("配置") — exact 3-bar chart (直连 / 代理 / 拒绝)
            item {
                IosGroupedSection(headerTitle = "配置") {
                    val directCnt = trafficStats.directCount
                    val proxyCnt = trafficStats.proxyCount
                    val rejectCnt = trafficStats.rejectCount
                    val maxVal = maxOf(directCnt, proxyCnt, rejectCnt, 1)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        BarColumn("直连", directCnt, maxVal, colors.pingSuccess)
                        BarColumn("代理", proxyCnt, maxVal, colors.iconTint)
                        BarColumn("拒绝", rejectCnt, maxVal, colors.deleteRed)
                    }
                }
            }

            // Section 3: Archive ("启用存档" / "归档")
            item {
                IosGroupedSection {
                    IosTableRow(
                        title = "启用存档",
                        trailingContent = {
                            IosSwitch(checked = enableArchive, onCheckedChange = onToggleArchive)
                        }
                    )
                    IosDivider(16.dp)
                    IosTableRow(
                        title = "归档",
                        showChevron = true,
                        onClick = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun StatColumn(
    header: String,
    topIcon: String,
    topValue: String,
    bottomIcon: String,
    bottomValue: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = header,
            fontSize = 12.sp,
            color = colors.textDetail,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShadowrocketIcon(glyph = topIcon, size = 13.sp, tint = colors.textDetail)
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = topValue, fontSize = 13.5.sp, color = colors.textPrimary, maxLines = 1)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShadowrocketIcon(glyph = bottomIcon, size = 13.sp, tint = colors.textDetail)
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = bottomValue, fontSize = 13.5.sp, color = colors.textPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun BarColumn(
    label: String,
    value: Int,
    maxValue: Int,
    barColor: androidx.compose.ui.graphics.Color
) {
    val colors = LocalShadowrocketColors.current
    val fraction = (value.toFloat() / maxValue.toFloat()).coerceIn(0.06f, 1f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = Modifier.width(64.dp).fillMaxHeight()
    ) {
        Text(text = "$value", fontSize = 11.sp, color = colors.textDetail)
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(28.dp)
                .height((72 * fraction).dp)
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(barColor)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, fontSize = 12.sp, color = colors.textPrimary)
    }
}

/**
 * Proxy / DNS Log viewer matching iOS DLWLoggingViewController.
 */
@Composable
fun LogsViewerScreen(
    title: String,
    logs: List<LogEntry>,
    onClear: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(
            title = title,
            onBackClick = onBack,
            backLabel = "数据",
            rightContent = {
                IosNavTextButton(text = "清空", onClick = onClear)
            }
        )

        if (logs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无日志记录", color = colors.textDetail, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(logs, key = { _, l -> l.id }) { idx, entry ->
                    Column(modifier = Modifier.background(colors.cellBackground)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.method} ${entry.host}",
                                    fontSize = 14.sp,
                                    fontFamily = ShadowrocketFonts.Mono,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${entry.timestamp} · ${entry.rule}",
                                    fontSize = 11.5.sp,
                                    color = colors.textDetail,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                val c = when (entry.policy) {
                                    RulePolicy.DIRECT -> colors.pingSuccess
                                    RulePolicy.REJECT -> colors.deleteRed
                                    RulePolicy.PROXY -> colors.iconTint
                                }
                                Text(entry.policy.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c)
                                Text("${entry.durationMs}ms", fontSize = 11.sp, color = colors.textDetail)
                            }
                        }
                        if (idx < logs.lastIndex) {
                            IosDivider(16.dp)
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "${bytes} B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}
