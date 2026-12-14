package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.ConfigFileMeta
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketIcons

/**
 * Exact 1:1 port of iOS DLWConfigsViewController ("配置" tab) with full real actions:
 * - Real QR scanner for remote .conf URLs
 * - Real URL download dialog on "+"
 * - Real Android file picker import on "导入..."
 * - Real embedded HTTP server on "Wi-Fi 上传"
 * - Action sheet on local files (使用配置 / 编辑配置 / 编辑纯文本 / 删除)
 */
@Composable
fun ConfigScreen(
    configFiles: List<ConfigFileMeta>,
    onRestoreDefault: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onImportFromFilePicker: () -> Unit,
    onDownloadConfigUrl: (String) -> Unit,
    onOpenWifiUpload: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenTestRule: () -> Unit,
    onUseConfigFile: (ConfigFileMeta) -> Unit,
    onInspectConfigFile: (ConfigFileMeta) -> Unit,
    onEditPlainText: (ConfigFileMeta) -> Unit,
    onDeleteConfigFile: (ConfigFileMeta) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    var showAddUrlDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<ConfigFileMeta?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(
            title = "配置",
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
                    contentDescription = "下载远程配置",
                    onClick = {
                        urlInput = ""
                        showAddUrlDialog = true
                    },
                    size = 24.sp
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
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
                        onClick = onImportFromFilePicker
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
                            onClick = { actionTarget = file },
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

    // Remote .conf URL download dialog ("+")
    if (showAddUrlDialog) {
        AlertDialog(
            onDismissRequest = { showAddUrlDialog = false },
            containerColor = colors.cellBackground,
            title = { Text("下载远程配置", color = colors.textPrimary, fontSize = 17.sp) },
            text = {
                Column {
                    Text("输入 .conf 配置文件的 HTTP/HTTPS 链接：", fontSize = 13.sp, color = colors.textDetail)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        placeholder = { Text("https://.../shadowrocket.conf", fontSize = 13.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = urlInput.trim().startsWith("http"),
                    onClick = {
                        showAddUrlDialog = false
                        onDownloadConfigUrl(urlInput.trim())
                    }
                ) {
                    Text("下载", color = colors.iconTint)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUrlDialog = false }) {
                    Text("取消", color = colors.textDetail)
                }
            }
        )
    }

    // Config file action sheet
    if (actionTarget != null) {
        val target = actionTarget!!
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            containerColor = colors.cellBackground,
            title = { Text(target.fileName, color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ConfigSheetRow("使用配置", colors.iconTint) {
                        actionTarget = null; onUseConfigFile(target)
                    }
                    IosDivider(0.dp)
                    ConfigSheetRow("编辑配置", colors.textPrimary) {
                        actionTarget = null; onInspectConfigFile(target)
                    }
                    IosDivider(0.dp)
                    ConfigSheetRow("编辑纯文本", colors.textPrimary) {
                        actionTarget = null; onEditPlainText(target)
                    }
                    if (!target.isDefault) {
                        IosDivider(0.dp)
                        ConfigSheetRow("删除", colors.deleteRed) {
                            actionTarget = null; onDeleteConfigFile(target)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { actionTarget = null }) {
                    Text("取消", color = colors.textDetail)
                }
            }
        )
    }
}

@Composable
private fun ConfigSheetRow(label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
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
