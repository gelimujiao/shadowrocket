package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.ConfigFileMeta
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketIcons

/**
 * Exact 1:1 port of iOS DLWConfigsViewController ("配置" tab).
 */
@Composable
fun ConfigScreen(
    configFiles: List<ConfigFileMeta>,
    onRestoreDefault: () -> Unit,
    onImportConfig: () -> Unit,
    onOpenWifiUpload: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenTestRule: () -> Unit,
    onSelectConfigFile: (ConfigFileMeta) -> Unit,
    onInspectConfigFile: (ConfigFileMeta) -> Unit,
    onAddConfigUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        // Exact DLWConfigsViewController NavBar: Left QR (\uE902), Center "配置", Right "+" (\uE95B)
        IosNavigationBar(
            title = "配置",
            leftContent = {
                IosNavIconButton(
                    glyph = ShadowrocketIcons.QR_SCAN,
                    contentDescription = "扫描二维码",
                    onClick = onImportConfig,
                    size = 24.sp
                )
            },
            rightContent = {
                IosNavIconButton(
                    glyph = ShadowrocketIcons.ADD,
                    contentDescription = "添加配置",
                    onClick = onAddConfigUrl,
                    size = 24.sp
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Section 0: 5 exact action rows from DLWConfigsViewController.setupTableViewManager
            item(key = "config_actions") {
                IosGroupedSection(topSpacing = 14.dp) {
                    IosTableRow(
                        title = "恢复默认配置",
                        iconGlyph = ShadowrocketIcons.RESTORE_CONFIG,
                        onClick = onRestoreDefault
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "导入...",
                        iconGlyph = ShadowrocketIcons.IMPORT_CLOUD,
                        showChevron = true,
                        onClick = onImportConfig
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "Wi-Fi 上传",
                        iconGlyph = ShadowrocketIcons.WIFI_UPLOAD,
                        showChevron = true,
                        onClick = onOpenWifiUpload
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "模块",
                        iconGlyph = ShadowrocketIcons.MODULES,
                        showChevron = true,
                        onClick = onOpenModules
                    )
                    IosDivider(startIndent = 56.dp)
                    IosTableRow(
                        title = "测试规则",
                        iconGlyph = ShadowrocketIcons.TEST_RULE,
                        showChevron = true,
                        onClick = onOpenTestRule
                    )
                }
            }

            // Section 1: Local Files ("本地文件") with exact footer
            item(key = "local_files_section") {
                IosGroupedSection(
                    headerTitle = "本地文件",
                    footerTitle = "圆点代表默认配置， 复选标记代表正在使用的配置。"
                ) {
                    configFiles.forEachIndexed { idx, file ->
                        IosTableRow(
                            title = file.fileName,
                            subtitleText = "${file.modifiedText} - ${file.sizeText}",
                            showOrangeDot = file.isDefault,
                            showCheckmark = file.isActive,
                            showInfoButton = true,
                            onClick = { onSelectConfigFile(file) },
                            onInfoClick = { onInspectConfigFile(file) }
                        )
                        if (idx < configFiles.lastIndex) {
                            IosDivider(startIndent = 16.dp)
                        }
                    }
                }
            }
        }
    }
}
