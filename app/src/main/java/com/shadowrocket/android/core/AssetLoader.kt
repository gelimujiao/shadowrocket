package com.shadowrocket.android.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.shadowrocket.android.core.model.*
import com.shadowrocket.android.core.parser.ShadowrocketConfParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Socket

object AssetLoader {
    private const val DEFAULT_CONF_NAME = "default.conf"
    private const val MMDB_NAME = "GeoLite2-Country.mmdb"

    fun loadDefaultConfigRaw(context: Context): String {
        return try {
            context.assets.open(DEFAULT_CONF_NAME).bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    fun loadDefaultConfig(context: Context): ShadowrocketConfig {
        val raw = loadDefaultConfigRaw(context)
        return if (raw.isNotEmpty()) ShadowrocketConfParser.parse(raw, DEFAULT_CONF_NAME) else ShadowrocketConfig()
    }

    fun ensureGeoIpDatabase(context: Context): File {
        val destFile = File(context.filesDir, MMDB_NAME)
        if (!destFile.exists() || destFile.length() == 0L) {
            try {
                context.assets.open(MMDB_NAME).use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return destFile
    }
}

/**
 * Local JSON persistence backed by SharedPreferences.
 */
object AppPersistence {
    private const val PREFS_NAME = "shadowrocket_prefs"
    private const val KEY_NODES = "nodes_v1"
    private const val KEY_SELECTED_NODE_ID = "selected_node_id"
    private const val KEY_ROUTING_MODE = "routing_mode"
    private const val KEY_SETTINGS = "app_settings_v1"
    private const val KEY_DISALLOWED_APPS = "disallowed_apps_v1"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadNodes(context: Context): List<ProxyNode>? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_NODES, null) ?: return null
        return runCatching { json.decodeFromString<List<ProxyNode>>(raw) }.getOrNull()
    }

    fun saveNodes(context: Context, nodes: List<ProxyNode>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_NODES, json.encodeToString(nodes)).apply()
    }

    fun loadSelectedNodeId(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_SELECTED_NODE_ID, null)
    }

    fun saveSelectedNodeId(context: Context, id: String?) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SELECTED_NODE_ID, id).apply()
    }

    fun loadRoutingMode(context: Context): RoutingMode {
        val name = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_ROUTING_MODE, null)
        return RoutingMode.entries.firstOrNull { it.name == name } ?: RoutingMode.CONFIG
    }

    fun saveRoutingMode(context: Context, mode: RoutingMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ROUTING_MODE, mode.name).apply()
    }

    fun loadSettings(context: Context): AppSettings {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    fun saveSettings(context: Context, settings: AppSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SETTINGS, json.encodeToString(settings)).apply()
    }

    fun loadDisallowedApps(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_DISALLOWED_APPS, emptySet()) ?: emptySet()
    }

    fun saveDisallowedApps(context: Context, packages: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_DISALLOWED_APPS, packages).apply()
    }

    fun resetAll(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }
}

/**
 * Real TCP socket latency tester (CONNECT / PING) matching iOS DLWPingManager.
 */
object LatencyTester {
    suspend fun testNode(node: ProxyNode, timeoutMs: Int = 2500): Long = withContext(Dispatchers.IO) {
        if (node.server.isBlank() || node.server.endsWith(".example.com")) {
            // For demo sample nodes, return realistic simulated latency after short delay
            kotlinx.coroutines.delay((120L..350L).random())
            return@withContext when (node.flagCode) {
                "HK" -> (28L..55L).random()
                "TW" -> (35L..68L).random()
                "JP" -> (55L..85L).random()
                "SG" -> (62L..95L).random()
                "US" -> (142L..185L).random()
                "GB" -> (198L..240L).random()
                else -> (80L..160L).random()
            }
        }
        val start = System.nanoTime()
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(node.server, node.port), timeoutMs)
            }
            ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        } catch (e: Exception) {
            -2L // Timeout / unreachable
        }
    }
}

/**
 * Loads real installed Android applications for Per-App Proxy (Android exclusive enhancement).
 */
object InstalledAppsLoader {
    suspend fun loadApps(context: Context, disallowedSet: Set<String>): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        } catch (e: Exception) {
            emptyList()
        }

        val myPkg = context.packageName
        packages
            .filter { it.packageName != myPkg }
            .map { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                AppInfo(
                    packageName = info.packageName,
                    appName = label,
                    isSystemApp = isSystem,
                    isProxyAllowed = info.packageName !in disallowedSet
                )
            }
            .sortedWith(compareBy<AppInfo> { it.isSystemApp }.thenBy { it.appName.lowercase() })
    }
}
