package com.aimobix.plus.ui.screens.settings

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aimobix.plus.AimobixApp
import com.aimobix.plus.R
import com.aimobix.plus.data.ConnectionMethod
import com.aimobix.plus.ui.components.EmptyState
import com.aimobix.plus.ui.components.InfoMessageCard
import com.aimobix.plus.ui.screens.home.stringResourceCompat

data class AppEntry(
    val packageName: String,
    val label: String
)

@Composable
fun ExceptionsScreen(vm: SettingsViewModel) {
    val context = LocalContext.current
    val settings = vm.settings
    val excluded by settings.excludedApps.collectAsState()
    val method by settings.method.collectAsState()

    val apps = remember {
        runCatching {
            val pm = context.packageManager
            pm.getInstalledPackages(PackageManager.GET_META_DATA)
                .mapNotNull { info ->
                    val label = runCatching { pm.getApplicationLabel(info.applicationInfo) }
                        .getOrNull() ?: return@mapNotNull null
                    AppEntry(info.packageName, label.toString())
                }
                .filter { it.packageName != context.packageName && it.packageName.isNotBlank() }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            text = stringResourceCompat(R.string.exceptions_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        InfoMessageCard(
            icon = Icons.Rounded.Info,
            text = if (method == ConnectionMethod.WIREGUARD)
                stringResourceCompat(R.string.exceptions_note_wg)
            else stringResourceCompat(R.string.exceptions_note_dns)
        )
        Spacer(Modifier.padding(vertical = 6.dp))
        if (apps.isEmpty()) {
            EmptyState(Icons.Rounded.Apps, stringResourceCompat(R.string.reports_empty))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(apps, key = { it.packageName }) { appEntry ->
                    val checked = appEntry.packageName in excluded
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = appEntry.label,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = appEntry.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { nowChecked ->
                                    val newSet = excluded.toMutableSet()
                                    if (nowChecked) newSet += appEntry.packageName
                                    else newSet -= appEntry.packageName
                                    settings.setExcludedApps(newSet)
                                },
                                enabled = method != ConnectionMethod.WIREGUARD,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }
                item { Spacer(Modifier.size(70.dp)) }
            }
        }
    }
}
