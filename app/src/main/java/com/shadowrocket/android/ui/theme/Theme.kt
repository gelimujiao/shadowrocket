package com.shadowrocket.android.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import com.shadowrocket.android.R
import com.shadowrocket.android.core.model.AppearanceMode

/**
 * Exact icon font glyph codepoints extracted from iOS Shadowrocket 2.2.92 (Shadowrocket.ttf).
 */
object ShadowrocketIcons {
    // Bottom Tab Bar
    const val TAB_HOME = "\uE928"
    const val TAB_CONFIG = "\uE963"
    const val TAB_DATA = "\uE964"
    const val TAB_SETTINGS = "\uE94B"

    // Navigation Bar
    const val QR_SCAN = "\uE902"
    const val ADD = "\uE95B"
    const val ADD_CIRCLE = "\uE95C"
    const val CLOSE = "\uE954"

    // Home Screen
    const val VPN_ROCKET = "\uE960"
    const val GLOBAL_ROUTING = "\uE92E"
    const val CONNECTIVITY_TEST = "\uE926"
    const val SUBSCRIBE_FOLDER = "\uE913"
    const val UPDATE_RELOAD = "\uE982"
    const val PASTE = "\uE983"
    const val PROXY_GROUP = "\uE985"
    const val SORT = "\uE929"
    const val SORT_CANCEL = "\uE984"

    // Config Screen
    const val RESTORE_CONFIG = "\uE93D"
    const val IMPORT_CLOUD = "\uE95D"
    const val WIFI_UPLOAD = "\uE969"
    const val MODULES = "\uE97E"
    const val TEST_RULE = "\uE917"

    // Data Screen
    const val TV_SYNC = "\uE91A"
    const val AUTO_DELETE = "\uE95E"
    const val PROXY = "\uE908"
    const val DNS = "\uE909"
    const val OVERWRITE_PASTEBOARD = "\uE942"
    const val AUTO_RENAME = "\uE927"
    const val IMPORT_SERVERS = "\uE93C"
    const val EXPORT_SERVERS = "\uE93E"
    const val DELETE_SERVERS = "\uE94D"
    const val STATISTICS = "\uE96B"
    const val WWAN = "\uE980"
    const val UPLOAD_ARROW = "\uE916"
    const val DOWNLOAD_ARROW = "\uE915"

    // Settings Screen
    const val LANGUAGE = "\uE930"
    const val TEST_METHOD = "\uE925"
    const val WIDGET = "\uE93A"
    const val SHORTCUTS = "\uE974"
    const val DIAGNOSTICS = "\uE919"
    const val APPEARANCE = "\uE903"
    const val ON_DEMAND = "\uE92D"
    const val TUNNEL = "\uE975"
    const val TCP = "\uE958"
    const val UDP = "\uE961"
    const val TAILSCALE = "\uE933"
    const val LOCATION = "\uE935"
    const val NOTIFICATION = "\uE93F"
    const val SUBSCRIPTION = "\uE949"
    const val GEOLITE2 = "\uE96C"
    const val VPN_REMINDER = "\uE94E"
    const val MODERATED_POLICY = "\uE907"
    const val KEYBOARD = "\uE92C"
    const val HAPTIC = "\uE91D"
    const val RESET = "\uE94F"
    const val ABOUT = "\uE900"
    const val STAR_RATE = "\uE94C"
}

object ShadowrocketFonts {
    val Icons: FontFamily = FontFamily(Font(R.font.shadowrocket_icons))
    val Mono: FontFamily = FontFamily(Font(R.font.sf_mono_regular))
}

/**
 * Exact color tokens extracted from +[UIColor(Additions) app*Color] in Shadowrocket 2.2.92.
 */
@Immutable
data class ShadowrocketColors(
    val isDark: Boolean,
    val navBar: Color,
    val navBarText: Color,
    val tabBar: Color,
    val tabBarBorder: Color,
    val tabBarSelected: Color,
    val tabBarUnselected: Color,
    val tableBackground: Color,
    val cellBackground: Color,
    val cellSelectedBackground: Color,
    val separator: Color,
    val headerFooterText: Color,
    val iconTint: Color,
    val headerButton: Color,
    val textPrimary: Color,
    val textDetail: Color,
    val deleteRed: Color,
    val pingSuccess: Color,
    val pingTimeout: Color,
    val defaultDot: Color,
    val switchOffTrack: Color,
    val disclosureChevron: Color,
    val hudBackground: Color
)

fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        when (clean.length) {
            6 -> Color(("FF$clean").toLong(16))
            8 -> Color(clean.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

// Exact Shadowrocket signature blue: RGB(0.14, 0.45, 0.74) = #2473BD
val ShadowrocketPrimaryBlue = Color(0xFF2473BD)
val ShadowrocketOrangeDot = Color(0xFFFF9400)
val ShadowrocketPingGreen = Color(0xFF45995E)
val ShadowrocketPingRed = Color(0xFFCE5747)
val ShadowrocketDeleteRed = Color(0xFFED402E)

fun lightShadowrocketColors(
    accent: Color = ShadowrocketPrimaryBlue,
    navBarColor: Color = ShadowrocketPrimaryBlue
) = ShadowrocketColors(
    isDark = false,
    navBar = navBarColor,
    navBarText = Color.White,
    tabBar = Color(0xFFF5F5F5),
    tabBarBorder = Color(0xFFE6E6E6),
    tabBarSelected = accent,
    tabBarUnselected = Color(0xFF808080),
    tableBackground = Color(0xFFF5F5F5),
    cellBackground = Color.White,
    cellSelectedBackground = Color(0xFFE6E6E6),
    separator = Color(0xFFDCDCE0),
    headerFooterText = Color(0xFF808080),
    iconTint = accent,
    headerButton = Color(0xFF808080),
    textPrimary = Color.Black,
    textDetail = Color(0xFF808080),
    deleteRed = ShadowrocketDeleteRed,
    pingSuccess = ShadowrocketPingGreen,
    pingTimeout = ShadowrocketPingRed,
    defaultDot = ShadowrocketOrangeDot,
    switchOffTrack = Color(0xFFE9E9EA),
    disclosureChevron = Color(0xFFC7C7CC),
    hudBackground = Color.White
)

fun darkShadowrocketColors(
    accent: Color = ShadowrocketPrimaryBlue
) = ShadowrocketColors(
    isDark = true,
    navBar = Color(0xFF1F1F1F),
    navBarText = Color.White,
    tabBar = Color(0xFF1F1F1F),
    tabBarBorder = Color(0xFF2C2C2E),
    tabBarSelected = accent,
    tabBarUnselected = Color(0xFFB3B3B3),
    tableBackground = Color.Black,
    cellBackground = Color(0xFF1A1A1A),
    cellSelectedBackground = Color(0xFF404040),
    separator = Color(0xFF333333),
    headerFooterText = Color(0xFF808080),
    iconTint = accent,
    headerButton = Color(0xFF808080),
    textPrimary = Color.White,
    textDetail = Color(0xFFCCCCCC),
    deleteRed = ShadowrocketDeleteRed,
    pingSuccess = ShadowrocketPingGreen,
    pingTimeout = ShadowrocketPingRed,
    defaultDot = ShadowrocketOrangeDot,
    switchOffTrack = Color(0xFF39393D),
    disclosureChevron = Color(0xFF5A5A5E),
    hudBackground = Color(0xFF1F1F1F)
)

val LocalShadowrocketColors = staticCompositionLocalOf { lightShadowrocketColors() }
val LocalLegacyStyle = staticCompositionLocalOf { false }

@Composable
fun ShadowrocketTheme(
    appearanceMode: AppearanceMode = AppearanceMode.DEFAULT,
    legacyStyle: Boolean = false,
    customAccentHex: String = "#2473BD",
    customNavBarHex: String = "#2473BD",
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (appearanceMode) {
        AppearanceMode.DEFAULT -> systemDark
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    val accent = parseHexColor(customAccentHex, ShadowrocketPrimaryBlue)
    val navBar = parseHexColor(customNavBarHex, ShadowrocketPrimaryBlue)
    val srColors = if (isDark) darkShadowrocketColors(accent) else lightShadowrocketColors(accent, navBar)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = srColors.navBar.toArgb()
                window.navigationBarColor = srColors.tabBar.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false // Always white text on #2473BD or #1F1F1F
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = srColors.iconTint,
            secondary = srColors.pingSuccess,
            background = srColors.tableBackground,
            surface = srColors.cellBackground,
            onPrimary = Color.White,
            onBackground = srColors.textPrimary,
            onSurface = srColors.textPrimary,
            error = srColors.deleteRed
        )
    } else {
        lightColorScheme(
            primary = srColors.iconTint,
            secondary = srColors.pingSuccess,
            background = srColors.tableBackground,
            surface = srColors.cellBackground,
            onPrimary = Color.White,
            onBackground = srColors.textPrimary,
            onSurface = srColors.textPrimary,
            error = srColors.deleteRed
        )
    }

    CompositionLocalProvider(
        LocalShadowrocketColors provides srColors,
        LocalLegacyStyle provides legacyStyle
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
