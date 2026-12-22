package com.aimobix.plus.ui.screens.home

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import com.aimobix.plus.AimobixApp
import com.aimobix.plus.R
import com.aimobix.plus.data.IpInfo
import com.aimobix.plus.data.NetworkClient
import com.aimobix.plus.ui.components.AimobixShield
import com.aimobix.plus.ui.components.GradientButton
import com.aimobix.plus.ui.components.StatCard
import com.aimobix.plus.ui.theme.accentBrush
import com.aimobix.plus.util.Formatters
import com.aimobix.plus.vpn.ConnectionManager
import com.aimobix.plus.vpn.ConnectionState
import com.aimobix.plus.vpn.VpnState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class IpStatus { IDLE, LOADING, LOADED, FAILED }

class HomeViewModel(private val app: AimobixApp) : ViewModel() {

    val connectionState: StateFlow<ConnectionState> get() = app.connectionManager.state
    val pendingPermission: StateFlow<Intent?> get() = app.connectionManager.pendingPermissionIntent

    private val _ipInfo = MutableStateFlow<IpInfo?>(null)
    val ipInfo: StateFlow<IpInfo?> = _ipInfo

    private val _ipStatus = MutableStateFlow(IpStatus.IDLE)
    val ipStatus: StateFlow<IpStatus> = _ipStatus

    fun consumePendingPermission() = app.connectionManager.consumePendingPermission()

    fun onPermissionResult(granted: Boolean) = app.connectionManager.onPermissionResult(granted)

    fun connect() = app.connectionManager.requestConnect()

    fun disconnect() = app.connectionManager.requestDisconnect()

    fun fetchPublicIp() {
        if (_ipStatus.value == IpStatus.LOADING) return
        _ipStatus.value = IpStatus.LOADING
        app.appScope.launch {
            val result = NetworkClient.fetchPublicIp()
            result.onSuccess {
                _ipInfo.value = it
                _ipStatus.value = IpStatus.LOADED
            }.onFailure {
                _ipStatus.value = IpStatus.FAILED
            }
        }
    }

    fun resetIp() {
        _ipInfo.value = null
        _ipStatus.value = IpStatus.IDLE
    }
}

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    accent: com.aimobix.plus.data.AccentColor,
    dark: Boolean,
    onOpenSettings: () -> Unit
) {
    val connection by vm.connectionState.collectAsState()
    val ipInfo by vm.ipInfo.collectAsState()
    val ipStatus by vm.ipStatus.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        vm.onPermissionResult(result.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(Unit) {
        vm.pendingPermission.collect { intent ->
            if (intent != null) {
                vm.consumePendingPermission()
                permissionLauncher.launch(intent)
            }
        }
    }

    var showDetails by rememberSaveable { mutableStateOf(false) }
    val isConnected = connection.state == VpnState.CONNECTED

    LaunchedEffect(connection.state) {
        when (connection.state) {
            VpnState.CONNECTED -> {
                showDetails = true
                vm.fetchPublicIp()
            }
            VpnState.DISCONNECTED -> vm.resetIp()
            else -> Unit
        }
    }

    val elapsedSeconds by produceState(0L, connection.connectedAt, connection.state) {
        val startedAt = connection.connectedAt
        if (startedAt == null || connection.state != VpnState.CONNECTED) {
            value = 0
        } else {
            while (true) {
                value = (System.currentTimeMillis() - startedAt) / 1000
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    val brush = accentBrush(accent, dark)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResourceCompat(R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        AimobixShield(
            size = 132.dp,
            glowColor = MaterialTheme.colorScheme.primary,
            shieldColor = MaterialTheme.colorScheme.primary,
            lockColor = MaterialTheme.colorScheme.onPrimary
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Aimobix Plus",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResourceCompat(R.string.tagline),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        val statusText = when (connection.state) {
            VpnState.DISCONNECTED -> stringResourceCompat(R.string.home_status_disconnected)
            VpnState.CONNECTING -> stringResourceCompat(R.string.home_status_connecting)
            VpnState.CONNECTED -> stringResourceCompat(R.string.home_status_connected)
            VpnState.DISCONNECTING -> stringResourceCompat(R.string.home_status_disconnecting)
            VpnState.ERROR -> stringResourceCompat(R.string.home_status_error)
        }
        Text(
            text = statusText,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (connection.state == VpnState.CONNECTED) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResourceCompat(R.string.home_subtitle),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))

        GradientButton(
            text = when (connection.state) {
                VpnState.CONNECTED, VpnState.CONNECTING -> stringResourceCompat(R.string.btn_disconnect)
                else -> stringResourceCompat(R.string.btn_connect)
            },
            icon = if (connection.state == VpnState.CONNECTED) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Bolt,
            brush = brush,
            enabled = connection.state != VpnState.CONNECTING && connection.state != VpnState.DISCONNECTING,
            onClick = {
                if (connection.state == VpnState.CONNECTED) vm.disconnect() else vm.connect()
            }
        )

        connection.errorMessage?.let { message ->
            Spacer(Modifier.height(12.dp))
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2
            )
        }

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard(
                icon = Icons.Rounded.Timer,
                label = stringResourceCompat(R.string.timer_label),
                value = Formatters.formatDuration(elapsedSeconds),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                icon = Icons.Rounded.DataUsage,
                label = stringResourceCompat(R.string.usage_label),
                value = Formatters.formatBytes(connection.rxBytes + connection.txBytes),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))
        IpCard(
            ipInfo = ipInfo,
            ipStatus = ipStatus,
            connected = isConnected
        )
        Spacer(Modifier.height(16.dp))
    }

    if (showDetails && isConnected) {
        ConnectionDetailsDialog(
            connection = connection,
            ipInfo = ipInfo,
            ipStatus = ipStatus,
            onDismiss = { showDetails = false }
        )
    }
}

@Composable
private fun IpCard(ipInfo: IpInfo?, ipStatus: IpStatus, connected: Boolean) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResourceCompat(R.string.ip_public),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val ipText = when {
                    ipInfo != null -> ipInfo.ip
                    ipStatus == IpStatus.LOADING -> stringResourceCompat(R.string.ip_fetching)
                    ipStatus == IpStatus.FAILED -> stringResourceCompat(R.string.ip_fetch_failed)
                    else -> stringResourceCompat(R.string.ip_unknown)
                }
                Text(
                    text = ipText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (ipInfo?.country != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResourceCompat(R.string.location_label) + " " +
                            listOfNotNull(ipInfo.city, ipInfo.country).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResourceCompat(R.string.location_label) + " " +
                            stringResourceCompat(R.string.location_unknown),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (ipStatus == IpStatus.LOADING) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun ConnectionDetailsDialog(
    connection: ConnectionState,
    ipInfo: IpInfo?,
    ipStatus: IpStatus,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val copied = rememberSaveable { mutableStateOf(false) }
    val ipText = ipInfo?.ip ?: stringResourceCompat(R.string.ip_unknown)
    val methodText = if (connection.method == com.aimobix.plus.data.ConnectionMethod.WIREGUARD)
        stringResourceCompat(R.string.method_wg) + " • " + connection.serverName
    else
        stringResourceCompat(R.string.method_dns) + " • " + connection.serverName
    val locationText = ipInfo?.let {
        listOfNotNull(it.city, it.country).joinToString(" • ").ifBlank { null }
    } ?: stringResourceCompat(R.string.location_unknown)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResourceCompat(R.string.details_title)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AimobixShield(
                    size = 84.dp,
                    glowColor = androidx.compose.ui.graphics.Color(0xFF22C55E),
                    shieldColor = androidx.compose.ui.graphics.Color(0xFF22C55E),
                    lockColor = androidx.compose.ui.graphics.Color.White
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResourceCompat(R.string.details_success),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = androidx.compose.ui.graphics.Color(0xFF22C55E)
                )
                Text(
                    text = stringResourceCompat(R.string.details_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                DetailRow(
                    label = stringResourceCompat(R.string.row_ip),
                    value = ipText,
                    trailing = {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(ipText))
                            copied.value = true
                        }) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = stringResourceCompat(R.string.btn_copy),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
                DetailRow(label = stringResourceCompat(R.string.row_location), value = locationText)
                DetailRow(label = stringResourceCompat(R.string.row_method), value = methodText)
                DetailRow(
                    label = stringResourceCompat(R.string.row_duration),
                    value = Formatters.formatDuration(
                        connection.connectedAt?.let { (System.currentTimeMillis() - it) / 1000 } ?: 0L
                    )
                )
                DetailRow(
                    label = stringResourceCompat(R.string.row_data),
                    value = Formatters.formatBytes(connection.rxBytes + connection.txBytes)
                )
                if (copied.value) {
                    Text(
                        text = stringResourceCompat(R.string.copied),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResourceCompat(R.string.btn_confirm)) }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String, trailing: (@Composable () -> Unit)? = null) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(90.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            trailing?.invoke()
        }
    }
    Spacer(Modifier.height(8.dp))
}

/** Small helper to resolve string resources inside screen files. */
@Composable
fun stringResourceCompat(id: Int): String = androidx.compose.ui.res.stringResource(id)

@Composable
fun stringResourceCompat(id: Int, arg: String): String = androidx.compose.ui.res.stringResource(id, arg)

@Composable
fun stringResourceCompat(id: Int, arg: Int): String = androidx.compose.ui.res.stringResource(id, arg)
