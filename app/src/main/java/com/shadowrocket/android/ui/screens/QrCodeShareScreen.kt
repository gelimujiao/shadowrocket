package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.QrCodeUtils
import com.shadowrocket.android.core.model.ProxyNode
import com.shadowrocket.android.core.parser.NodeUriParser
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors
import com.shadowrocket.android.ui.theme.ShadowrocketFonts

/**
 * Exact port of iOS DLWQRCodeViewController ("二维码"):
 * Generates and displays a crisp scannable QR code for any proxy node.
 */
@Composable
fun QrCodeShareScreen(
    node: ProxyNode,
    onCopyUri: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    val uri = remember(node) { NodeUriParser.exportUri(node) }
    val qrBitmap = remember(uri) { QrCodeUtils.generateQrBitmap(uri, 640)?.asImageBitmap() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(title = "二维码", onBackClick = onBack, backLabel = "首页")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                IosGroupedSection(topSpacing = 20.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FlagKitImage(flagCode = node.flagCode)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = node.name,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${node.protocol.displayName} · ${node.server}:${node.port}",
                            fontSize = 12.sp,
                            color = colors.textDetail,
                            fontFamily = ShadowrocketFonts.Mono
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .size(240.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = qrBitmap,
                                    contentDescription = "Node QR Code",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "使用 Shadowrocket 扫描此二维码即可导入节点",
                            fontSize = 12.5.sp,
                            color = colors.textDetail,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item {
                IosGroupedSection {
                    IosTableRow(
                        title = "复制节点链接",
                        titleColor = colors.iconTint,
                        onClick = { onCopyUri(uri) }
                    )
                }
            }
        }
    }
}
