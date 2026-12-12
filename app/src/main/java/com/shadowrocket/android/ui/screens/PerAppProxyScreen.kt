package com.shadowrocket.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadowrocket.android.core.model.AppInfo
import com.shadowrocket.android.ui.components.*
import com.shadowrocket.android.ui.theme.LocalShadowrocketColors

/**
 * Android-exclusive Per-App Proxy screen styled 100% identically to iOS Shadowrocket InsetGrouped tables.
 */
@Composable
fun PerAppProxyScreen(
    appList: List<AppInfo>,
    onToggleAppProxy: (String, Boolean) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalShadowrocketColors.current
    var searchQuery by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(false) }

    val filteredApps = remember(searchQuery, showSystemApps, appList) {
        appList.filter { app ->
            (showSystemApps || !app.isSystemApp) &&
                (searchQuery.isBlank() ||
                    app.appName.contains(searchQuery, ignoreCase = true) ||
                    app.packageName.contains(searchQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.tableBackground)
    ) {
        IosNavigationBar(
            title = "分应用代理",
            onBackClick = onBack,
            rightContent = {
                val allEnabled = filteredApps.isNotEmpty() && filteredApps.all { it.isProxyAllowed }
                IosNavTextButton(
                    text = if (allEnabled) "全直连" else "全代理",
                    onClick = { onSelectAll(!allEnabled) }
                )
            }
        )

        // iOS-style rounded search field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (colors.isDark) colors.cellBackground else colors.separator.copy(alpha = 0.45f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = colors.textDetail, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("搜索应用名称或包名...", color = colors.textDetail, fontSize = 15.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 15.sp),
                    cursorBrush = SolidColor(colors.iconTint),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                IosGroupedSection(topSpacing = 4.dp) {
                    IosTableRow(
                        title = "显示系统应用",
                        trailingContent = {
                            IosSwitch(checked = showSystemApps, onCheckedChange = { showSystemApps = it })
                        }
                    )
                }
            }

            item {
                Text(
                    text = "应用列表 (${filteredApps.size})",
                    fontSize = 13.sp,
                    color = colors.headerFooterText,
                    modifier = Modifier.padding(start = 32.dp, top = 16.dp, bottom = 6.dp)
                )
            }

            itemsIndexed(filteredApps, key = { _, app -> app.packageName }) { idx, app ->
                Column(modifier = Modifier.background(colors.cellBackground)) {
                    IosTableRow(
                        title = app.appName,
                        subtitleText = app.packageName,
                        trailingContent = {
                            IosSwitch(
                                checked = app.isProxyAllowed,
                                onCheckedChange = { onToggleAppProxy(app.packageName, it) }
                            )
                        }
                    )
                    if (idx < filteredApps.lastIndex) {
                        IosDivider(16.dp)
                    }
                }
            }
        }
    }
}
