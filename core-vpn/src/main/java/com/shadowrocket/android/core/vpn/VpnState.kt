package com.shadowrocket.android.core.vpn

import com.shadowrocket.android.core.model.ProxyNode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    STOPPING
}

data class TrafficStats(
    val uploadSpeed: Long = 0L,
    val downloadSpeed: Long = 0L,
    val totalUpload: Long = 0L,
    val totalDownload: Long = 0L,
    val wifiBytes: Long = 0L,
    val wwanBytes: Long = 0L,
    val proxyUpload: Long = 0L,
    val proxyDownload: Long = 0L,
    val directUpload: Long = 0L,
    val directDownload: Long = 0L,
    val directCount: Int = 0,
    val proxyCount: Int = 0,
    val rejectCount: Int = 0
)

object VpnStateHolder {
    private val _status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val status = _status.asStateFlow()

    private val _traffic = MutableStateFlow(TrafficStats())
    val traffic = _traffic.asStateFlow()

    private val _activeNode = MutableStateFlow<ProxyNode?>(null)
    val activeNode = _activeNode.asStateFlow()

    private val _connectedAtMillis = MutableStateFlow<Long?>(null)
    val connectedAtMillis = _connectedAtMillis.asStateFlow()

    fun updateStatus(newStatus: ConnectionStatus) {
        _status.value = newStatus
        if (newStatus == ConnectionStatus.CONNECTED) {
            if (_connectedAtMillis.value == null) {
                _connectedAtMillis.value = System.currentTimeMillis()
            }
        } else if (newStatus == ConnectionStatus.DISCONNECTED) {
            _connectedAtMillis.value = null
        }
    }

    fun updateTraffic(stats: TrafficStats) {
        _traffic.value = stats
    }

    fun resetTraffic() {
        _traffic.value = TrafficStats()
    }

    fun setActiveNode(node: ProxyNode?) {
        _activeNode.value = node
    }
}

/**
 * JNI Bridge to the compiled Go sing-box / tun core.
 */
object NativeCoreBridge {
    init {
        try {
            System.loadLibrary("box")
        } catch (e: UnsatisfiedLinkError) {
            // Loaded when libbox.so is bundled
        }
    }

    external fun startCore(configJson: String): Int
    external fun stopCore(): Int
    external fun queryStats(): LongArray
}
