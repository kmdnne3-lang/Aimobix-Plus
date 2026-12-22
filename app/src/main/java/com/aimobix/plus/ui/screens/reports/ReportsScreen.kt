package com.aimobix.plus.ui.screens.reports

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aimobix.plus.AimobixApp
import com.aimobix.plus.R
import com.aimobix.plus.data.logs.LogsRepository
import com.aimobix.plus.ui.components.ConfirmDialog
import com.aimobix.plus.ui.components.EmptyState
import com.aimobix.plus.ui.components.GradientButton
import com.aimobix.plus.ui.screens.home.stringResourceCompat
import com.aimobix.plus.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

class ReportsViewModel(app: AimobixApp) {

    private val scope = CoroutineScope(Dispatchers.Default)

    private val _logs = MutableStateFlow<List<com.aimobix.plus.data.logs.ConnectionLogEntity>>(emptyList())
    val logs: MutableStateFlow<List<com.aimobix.plus.data.logs.ConnectionLogEntity>> = _logs

    init {
        scope.launch {
            app.logsRepo.observeAll().collectLatest { list ->
                _logs.value = list
            }
        }
    }

    fun clearLogs(app: AimobixApp) {
        scope.launch { app.logsRepo.clear() }
    }

    /** Builds a real CSV export of the current reports. */
    fun exportCsv(): String {
        val sb = StringBuilder()
        sb.appendLine("timestamp,category,success,method,server,duration_seconds,rx_bytes,tx_bytes,message")
        _logs.value.forEach { log ->
            sb.appendLine(
                listOf(
                    log.timestamp.toString(),
                    log.category,
                    log.success.toString(),
                    log.method,
                    escape(log.serverName),
                    log.durationSec.toString(),
                    log.rxBytes.toString(),
                    log.txBytes.toString(),
                    escape(log.message)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun escape(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""
}

@Composable
fun ReportsScreen(vm: ReportsViewModel, app: AimobixApp) {
    val context = LocalContext.current
    val logs by vm.logs.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var showClearDialog by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = vm.exportCsv()
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.let { stream ->
                    stream.write(csv.toByteArray(Charsets.UTF_8))
                    stream.close()
                    true
                } ?: false
            }.getOrDefault(false)
            Toast.makeText(
                context,
                context.getString(if (ok) R.string.export_ok else R.string.export_failed),
                Toast.LENGTH_SHORT
            ).show()
        }
        pendingExport = false
    }

    val filtered = remember(logs, tab) {
        when (tab) {
            1 -> logs.filter { it.category == LogsRepository.CAT_CONNECT || it.category == LogsRepository.CAT_DISCONNECT }
            2 -> logs.filter { it.category == LogsRepository.CAT_ERROR || !it.success }
            else -> logs
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResourceCompat(R.string.reports_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showClearDialog = true }) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResourceCompat(R.string.cd_clear),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResourceCompat(R.string.reports_tab_all)) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResourceCompat(R.string.reports_tab_connections)) })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(stringResourceCompat(R.string.reports_tab_errors)) })
        }
        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            EmptyState(Icons.Rounded.BarChart, stringResourceCompat(R.string.reports_empty))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.id }) { log ->
                    ReportRow(log)
                }
                item { Spacer(Modifier.height(76.dp)) }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        GradientButton(
            text = stringResourceCompat(R.string.btn_export),
            icon = Icons.Rounded.Save,
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                )
            ),
            onClick = { exportLauncher.launch("aimobix_reports_${System.currentTimeMillis()}.csv") }
        )
    }

    if (showClearDialog) {
        ConfirmDialog(
            title = stringResourceCompat(R.string.btn_clear_logs),
            text = stringResourceCompat(R.string.confirm_clear_logs),
            confirmText = stringResourceCompat(R.string.btn_delete),
            dismissText = stringResourceCompat(R.string.btn_cancel),
            onConfirm = {
                vm.clearLogs(app)
                showClearDialog = false
                Toast.makeText(context, context.getString(R.string.logs_cleared), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearDialog = false }
        )
    }
}

@Composable
private fun ReportRow(log: com.aimobix.plus.data.logs.ConnectionLogEntity) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (icon, tint) = when {
                log.success && log.category == LogsRepository.CAT_DISCONNECT ->
                    Icons.Rounded.Info to MaterialTheme.colorScheme.onSurfaceVariant
                log.success -> Icons.Rounded.CheckCircle to Color(0xFF22C55E)
                else -> Icons.Rounded.Error to MaterialTheme.colorScheme.error
            }
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = when (log.category) {
                        LogsRepository.CAT_CONNECT -> stringResourceCompat(R.string.log_connected)
                        LogsRepository.CAT_DISCONNECT -> stringResourceCompat(R.string.log_disconnected)
                        LogsRepository.CAT_ERROR -> stringResourceCompat(R.string.log_failed)
                        else -> stringResourceCompat(R.string.log_service)
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                Text(
                    text = buildString {
                        append(Formatters.formatTimestamp(log.timestamp, Locale.getDefault()))
                        if (log.durationSec > 0) {
                            append(" • ")
                            append(Formatters.formatDuration(log.durationSec))
                        }
                        if (log.rxBytes + log.txBytes > 0) {
                            append(" • ")
                            append(Formatters.formatBytes(log.rxBytes + log.txBytes))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (log.message.isNotBlank() && log.category == LogsRepository.CAT_ERROR) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = log.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2
                    )
                }
            }
        }
    }
}
