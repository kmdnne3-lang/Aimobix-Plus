package com.aimobix.plus.ui.screens.servers

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aimobix.plus.AimobixApp
import com.aimobix.plus.R
import com.aimobix.plus.data.ConnectionMethod
import com.aimobix.plus.data.NetworkClient
import com.aimobix.plus.data.WgServerConfig
import com.aimobix.plus.ui.components.EmptyState
import com.aimobix.plus.ui.components.GradientButton
import com.aimobix.plus.ui.components.SectionLabel
import com.aimobix.plus.ui.screens.home.stringResourceCompat
import com.aimobix.plus.ui.theme.accentBrush
import com.aimobix.plus.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One selectable entry in the server list (public DNS resolver or imported WireGuard server). */
data class ServerEntry(
    val id: String,
    val name: String,
    val host: String,
    val isWireGuard: Boolean,
    val latency: Long? = null,
    val tested: Boolean = false
)

class ServersViewModel(private val app: AimobixApp) {

    private val scope = CoroutineScope(Dispatchers.Default)

    private val _entries = MutableStateFlow<List<ServerEntry>>(emptyList())
    val entries: MutableStateFlow<List<ServerEntry>> = _entries

    private val _selectedId = MutableStateFlow<String?>(null)
    val selectedId: MutableStateFlow<String?> = _selectedId

    private val _testing = MutableStateFlow(false)
    val testing: MutableStateFlow<Boolean> = _testing

    init {
        reload()
    }

    fun reload() {
        val settings = app.settingsRepo
        val selectedDns = settings.selectedDnsHost.value
        val selectedWg = settings.selectedWgName.value

        val list = mutableListOf<ServerEntry>()
        NetworkClient.publicDnsServers.forEach { dns ->
            list += ServerEntry(
                id = "dns:${dns.host}",
                name = dns.name,
                host = dns.host,
                isWireGuard = false,
                latency = if (dns.host == selectedDns) _entries.value
                    .firstOrNull { it.id == "dns:${dns.host}" }?.latency else null,
                tested = _entries.value.any { it.id == "dns:${dns.host}" && it.tested }
            )
        }
        app.secureConfigStore.getAll().forEach { wg ->
            list += ServerEntry(
                id = "wg:${wg.name}",
                name = wg.name,
                host = endpointOf(wg) ?: "-",
                isWireGuard = true,
                latency = _entries.value.firstOrNull { it.id == "wg:${wg.name}" }?.latency,
                tested = _entries.value.any { it.id == "wg:${wg.name}" && it.tested }
            )
        }
        _entries.value = list
        _selectedId.value = when (settings.method.value) {
            ConnectionMethod.DNS_ONLY -> "dns:$selectedDns"
            ConnectionMethod.WIREGUARD -> selectedWg?.let { "wg:$it" }
        }
    }

    private fun endpointOf(wg: WgServerConfig): String? = runCatching {
        val text = wg.confText
        val endpointLine = text.lines().firstOrNull { it.trim().startsWith("Endpoint") }
        endpointLine?.substringAfter("=")?.trim()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun select(entry: ServerEntry) {
        val settings = app.settingsRepo
        if (entry.isWireGuard) {
            settings.setMethod(ConnectionMethod.WIREGUARD)
            settings.setSelectedWg(entry.name)
        } else {
            settings.setMethod(ConnectionMethod.DNS_ONLY)
            settings.setDns(entry.host, settings.dnsSecondary.value.ifBlank { null })
            settings.setSelectedDns(entry.host)
        }
        _selectedId.value = entry.id
    }

    /** Real TCP handshake latency measurement against every listed endpoint. */
    fun testLatencies() {
        if (_testing.value) return
        _testing.value = true
        scope.launch {
            val snapshot = _entries.value
            val updated = snapshot.map { entry ->
                if (entry.host == "-" || !entry.host.contains('.')) {
                    entry.copy(latency = null, tested = true)
                } else {
                    val port = if (entry.isWireGuard) {
                        entry.host.substringAfterLast(':', "51820").toIntOrNull() ?: 51820
                    } else 53
                    val hostOnly = if (entry.isWireGuard && entry.host.contains(':')) {
                        entry.host.substringBeforeLast(':')
                    } else entry.host
                    val ms = NetworkClient.measureLatency(hostOnly, port, 3000)
                    entry.copy(latency = ms, tested = true)
                }
            }
            withContext(Dispatchers.Main) {
                _entries.value = updated
                _testing.value = false
            }
        }
    }

    /**
     * Validates and stores a real WireGuard configuration via the official SDK parser.
     * Returns null on success or an error message key on failure.
     */
    fun addServer(name: String, confText: String): Boolean {
        val valid = runCatching {
            val config = com.wireguard.config.Config.parse(
                java.io.BufferedReader(java.io.StringReader(confText))
            )
            config.getInterface().addresses.isNotEmpty()
        }.getOrDefault(false)
        if (!valid) return false
        val storedName = app.secureConfigStore.save(name, confText.trim())
        app.settingsRepo.setMethod(ConnectionMethod.WIREGUARD)
        app.settingsRepo.setSelectedWg(storedName)
        reload()
        return true
    }

    fun deleteServer(name: String) {
        app.secureConfigStore.delete(name)
        if (app.settingsRepo.selectedWgName.value == name) {
            app.settingsRepo.setSelectedWg(null)
        }
        reload()
    }
}

@Composable
fun ServersScreen(vm: ServersViewModel, accent: com.aimobix.plus.data.AccentColor, dark: Boolean) {
    val entries by vm.entries.collectAsState()
    val selectedId by vm.selectedId.collectAsState()
    val testing by vm.testing.collectAsState()
    val context = LocalContext.current

    var showAddDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ServerEntry?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = stringResourceCompat(R.string.servers_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResourceCompat(R.string.method_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (testing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResourceCompat(R.string.latency_testing),
                    style = MaterialTheme.typography.labelSmall
                )
            } else {
                TextButton(onClick = { vm.testLatencies() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResourceCompat(R.string.latency_update))
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        if (entries.isEmpty()) {
            EmptyState(Icons.Rounded.Shield, stringResourceCompat(R.string.reports_empty))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.id }) { entry ->
                    ServerRow(
                        entry = entry,
                        selected = entry.id == selectedId,
                        onSelect = { vm.select(entry) },
                        onDelete = if (entry.isWireGuard) ({ deleteTarget = entry }) else null
                    )
                }
                item { Spacer(Modifier.height(70.dp)) }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(29.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { showAddDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = stringResourceCompat(R.string.add_server),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            GradientButton(
                text = stringResourceCompat(R.string.btn_connect_server),
                icon = Icons.Rounded.CheckCircle,
                brush = accentBrush(accent, dark),
                onClick = {
                    val appCtx = context.applicationContext as AimobixApp
                    val selected = entries.firstOrNull { it.id == selectedId }
                    if (selected != null && selected.isWireGuard &&
                        appCtx.secureConfigStore.getAll().isEmpty()
                    ) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.wg_no_server_reason),
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        appCtx.connectionManager.requestConnect()
                    }
                }
            )
        }
    }

    if (showAddDialog) {
        AddServerDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, conf ->
                val ok = vm.addServer(name, conf)
                showAddDialog = false
                Toast.makeText(
                    context,
                    context.getString(
                        if (ok) R.string.server_added else R.string.server_invalid
                    ),
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResourceCompat(R.string.confirm_delete_server)) },
            text = { Text(target.name) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteServer(target.name)
                    deleteTarget = null
                }) {
                    Text(
                        stringResourceCompat(R.string.btn_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResourceCompat(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun ServerRow(
    entry: ServerEntry,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .then(
                if (selected) Modifier.border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(18.dp)
                ) else Modifier
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.isWireGuard) Icons.Rounded.Shield else Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(text = entry.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    text = if (entry.isWireGuard)
                        stringResourceCompat(R.string.server_type_wg) + " • " + entry.host
                    else
                        stringResourceCompat(R.string.server_type_dns) + " • " + entry.host,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.tested) {
                Text(
                    text = entry.latency?.let { stringResourceCompat(R.string.latency_ms, it.toInt()) }
                        ?: stringResourceCompat(R.string.latency_failed),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.latency != null) Color(0xFF22C55E) else MaterialTheme.colorScheme.error
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (selected) {
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (onDelete != null) {
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResourceCompat(R.string.btn_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddServerDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var conf by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResourceCompat(R.string.add_server)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResourceCompat(R.string.server_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = conf,
                    onValueChange = { conf = it },
                    label = { Text(stringResourceCompat(R.string.add_server_hint)) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = conf.isNotBlank(),
                onClick = { onSave(name, conf) }
            ) { Text(stringResourceCompat(R.string.btn_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResourceCompat(R.string.btn_cancel)) }
        }
    )
}
