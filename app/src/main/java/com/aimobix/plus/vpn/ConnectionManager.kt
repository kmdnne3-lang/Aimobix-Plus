package com.aimobix.plus.vpn

import android.content.Context
import android.content.Intent
import com.aimobix.plus.AimobixApp
import com.aimobix.plus.data.ConnectionMethod
import com.aimobix.plus.data.SecureConfigStore
import com.aimobix.plus.data.SettingsRepository
import com.aimobix.plus.data.logs.LogsRepository
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.StringReader

enum class VpnState { DISCONNECTED, CONNECTING, CONNECTED, DISCONNECTING, ERROR }

data class ConnectionState(
    val state: VpnState = VpnState.DISCONNECTED,
    val method: ConnectionMethod = ConnectionMethod.DNS_ONLY,
    val serverName: String = "",
    val connectedAt: Long? = null,
    val rxBytes: Long = 0,
    val txBytes: Long = 0,
    val errorMessage: String? = null
)

/**
 * Single source of truth for the connection lifecycle.
 * The DNS tunnel service and the WireGuard backend both report here;
 * the whole UI observes these StateFlows.
 */
class ConnectionManager(private val app: AimobixApp) {

    private val _state = MutableStateFlow(ConnectionState())
    val state: StateFlow<ConnectionState> = _state

    /** Emits the VpnService consent intent that the UI must launch, then resets to null. */
    private val _pendingPermissionIntent = MutableStateFlow<Intent?>(null)
    val pendingPermissionIntent: StateFlow<Intent?> = _pendingPermissionIntent

    private var wgTunnel: Tunnel? = null
    private var connectRequestedAt: Long = 0

    private val settings: SettingsRepository get() = app.settingsRepo
    private val logs: LogsRepository get() = app.logsRepo

    fun requestConnect() {
        if (_state.value.state == VpnState.CONNECTED ||
            _state.value.state == VpnState.CONNECTING
        ) return
        connectRequestedAt = System.currentTimeMillis()
        val method = settings.method.value
        _state.value = ConnectionState(
            state = VpnState.CONNECTING,
            method = method,
            serverName = currentServerName()
        )
        when (method) {
            ConnectionMethod.DNS_ONLY -> requestDnsPermissionAndStart()
            ConnectionMethod.WIREGUARD -> requestWireGuardPermissionAndStart()
        }
    }

    fun requestDisconnect() {
        when (_state.value.state) {
            VpnState.CONNECTED -> {
                _state.value = _state.value.copy(state = VpnState.DISCONNECTING)
                when (_state.value.method) {
                    ConnectionMethod.DNS_ONLY -> stopDnsService()
                    ConnectionMethod.WIREGUARD -> disconnectWireGuard()
                }
            }
            VpnState.CONNECTING -> {
                _state.value = ConnectionState(state = VpnState.DISCONNECTED, method = _state.value.method)
                stopDnsService()
            }
            else -> Unit
        }
    }

    /** Clears the pending consent intent after the UI has consumed it. */
    fun consumePendingPermission() {
        _pendingPermissionIntent.value = null
    }

    /** Called by the UI after the VPN consent dialog finishes. */
    fun onPermissionResult(granted: Boolean) {
        if (!granted) {
            logError(settings.method.value, "VPN permission denied", durationSec = 0)
            _state.value = ConnectionState(
                state = VpnState.ERROR,
                method = settings.method.value,
                errorMessage = app.getString(com.aimobix.plus.R.string.error_vpn_permission)
            )
            return
        }
        when (settings.method.value) {
            ConnectionMethod.DNS_ONLY -> startDnsService()
            ConnectionMethod.WIREGUARD -> connectWireGuard()
        }
    }

    // ---------------- DNS mode (Android VPNService + local DNS relay) ----------------

    private fun requestDnsPermissionAndStart() {
        val consentIntent = AimobixDnsVpnService.prepare(app)
        if (consentIntent != null) {
            _pendingPermissionIntent.value = consentIntent
        } else {
            startDnsService()
        }
    }

    private fun startDnsService() {
        val intent = Intent(app, AimobixDnsVpnService::class.java)
            .setAction(AimobixDnsVpnService.ACTION_CONNECT)
        app.startForegroundService(intent)
    }

    private fun stopDnsService() {
        val intent = Intent(app, AimobixDnsVpnService::class.java)
            .setAction(AimobixDnsVpnService.ACTION_DISCONNECT)
        app.startService(intent)
    }

    // Called by AimobixDnsVpnService
    fun onDnsConnected(serverName: String) {
        _state.value = ConnectionState(
            state = VpnState.CONNECTED,
            method = ConnectionMethod.DNS_ONLY,
            serverName = serverName,
            connectedAt = System.currentTimeMillis(),
            rxBytes = 0,
            txBytes = 0,
            errorMessage = null
        )
        val duration = (System.currentTimeMillis() - connectRequestedAt) / 1000
        app.appScope.launch {
            logs.add(
                category = LogsRepository.CAT_CONNECT,
                success = true,
                method = "DNS_ONLY",
                serverName = serverName,
                durationSec = duration,
                message = "Tunnel established"
            )
        }
    }

    fun onDnsError(message: String?) {
        logError(ConnectionMethod.DNS_ONLY, message ?: "unknown", durationSec = 0)
        _state.value = ConnectionState(
            state = VpnState.ERROR,
            method = ConnectionMethod.DNS_ONLY,
            errorMessage = message ?: app.getString(com.aimobix.plus.R.string.error_unknown)
        )
    }

    fun onDnsDisconnected(durationSec: Long, rx: Long, tx: Long) {
        val previous = _state.value
        val wasConnected = previous.state == VpnState.CONNECTED ||
            previous.state == VpnState.DISCONNECTING
        val serverName = previous.serverName.ifBlank { "-" }
        _state.value = ConnectionState(state = VpnState.DISCONNECTED, method = ConnectionMethod.DNS_ONLY)
        if (wasConnected) {
            app.appScope.launch {
                logs.add(
                    category = LogsRepository.CAT_DISCONNECT,
                    success = true,
                    method = "DNS_ONLY",
                    serverName = serverName,
                    durationSec = durationSec,
                    rxBytes = rx,
                    txBytes = tx,
                    message = "Tunnel closed"
                )
            }
        }
    }

    fun updateDnsTraffic(rx: Long, tx: Long) {
        if (_state.value.method == ConnectionMethod.DNS_ONLY) {
            _state.value = _state.value.copy(rxBytes = rx, txBytes = tx)
        }
    }

    // ---------------- WireGuard mode (official GoBackend SDK) ----------------

    private fun requestWireGuardPermissionAndStart() {
        val consentIntent = com.wireguard.android.backend.GoBackend.VpnService.prepare(app)
        if (consentIntent != null) {
            _pendingPermissionIntent.value = consentIntent
        } else {
            connectWireGuard()
        }
    }

    private fun currentServerName(): String = when (settings.method.value) {
        ConnectionMethod.DNS_ONLY -> settings.selectedDnsHost.value
        ConnectionMethod.WIREGUARD -> settings.selectedWgName.value ?: "-"
    }

    private fun connectWireGuard() {
        val selectedName = settings.selectedWgName.value
        val stored = selectedName?.let { app.secureConfigStore.get(it) }
            ?: app.secureConfigStore.getAll().firstOrNull()
        if (stored == null) {
            onWireGuardError(app.getString(com.aimobix.plus.R.string.error_no_config), serverName = "-")
            return
        }
        app.appScope.launch {
            try {
                val config = withContext(Dispatchers.IO) {
                    Config.parse(java.io.BufferedReader(java.io.StringReader(stored.confText)))
                }
                val tunnel = object : Tunnel {
                    override fun getName() = stored.name
                    override fun onStateChange(newState: Tunnel.State) { /* handled via state flow */ }
                }
                wgTunnel = tunnel
                app.wireGuardBackend.setState(tunnel, Tunnel.State.UP, config)
                _state.value = ConnectionState(
                    state = VpnState.CONNECTED,
                    method = ConnectionMethod.WIREGUARD,
                    serverName = stored.name,
                    connectedAt = System.currentTimeMillis(),
                    rxBytes = 0,
                    txBytes = 0,
                    errorMessage = null
                )
                app.appScope.launch {
                    logs.add(
                        category = LogsRepository.CAT_CONNECT,
                        success = true,
                        method = "WIREGUARD",
                        serverName = stored.name,
                        message = "WireGuard tunnel up"
                    )
                }
                pollWireGuardStats(tunnel)
            } catch (t: Throwable) {
                onWireGuardError(t.message ?: t.javaClass.simpleName, stored.name)
            }
        }
    }

    private fun disconnectWireGuard() {
        val tunnel = wgTunnel
        if (tunnel == null) {
            _state.value = ConnectionState(state = VpnState.DISCONNECTED, method = ConnectionMethod.WIREGUARD)
            return
        }
        app.appScope.launch {
            try {
                app.wireGuardBackend.setState(tunnel, Tunnel.State.DOWN, null)
            } catch (_: Throwable) {
            }
            val s = _state.value
            val duration = s.connectedAt?.let { (System.currentTimeMillis() - it) / 1000 } ?: 0
            wgTunnel = null
            _state.value = ConnectionState(
                state = VpnState.DISCONNECTED,
                method = ConnectionMethod.WIREGUARD,
                rxBytes = s.rxBytes,
                txBytes = s.txBytes
            )
            logs.add(
                category = LogsRepository.CAT_DISCONNECT,
                success = true,
                method = "WIREGUARD",
                serverName = s.serverName,
                durationSec = duration,
                rxBytes = s.rxBytes,
                txBytes = s.txBytes,
                message = "WireGuard tunnel down"
            )
        }
    }

    private fun onWireGuardError(message: String, serverName: String) {
        logError(ConnectionMethod.WIREGUARD, message, durationSec = 0, serverName = serverName)
        _state.value = ConnectionState(
            state = VpnState.ERROR,
            method = ConnectionMethod.WIREGUARD,
            serverName = serverName,
            errorMessage = message
        )
    }

    /** Polls real per-tunnel statistics from the WireGuard backend. */
    private suspend fun pollWireGuardStats(tunnel: Tunnel) {
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            while (kotlin.coroutines.coroutineContext.isActive &&
                wgTunnel === tunnel &&
                _state.value.state == VpnState.CONNECTED
            ) {
                runCatching {
                    val stats = app.wireGuardBackend.getStatistics(tunnel)
                    _state.value = _state.value.copy(
                        rxBytes = stats.totalRx(),
                        txBytes = stats.totalTx()
                    )
                }
                delay(1000)
            }
        }
    }

    private fun logError(method: ConnectionMethod, message: String, durationSec: Long, serverName: String = "-") {
        app.appScope.launch {
            logs.add(
                category = LogsRepository.CAT_ERROR,
                success = false,
                method = method.name,
                serverName = serverName,
                durationSec = durationSec,
                message = message
            )
        }
    }
}
