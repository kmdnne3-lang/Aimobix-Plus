package com.aimobix.plus.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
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
import com.aimobix.plus.data.SettingsRepository
import com.aimobix.plus.ui.components.SectionLabel
import com.aimobix.plus.ui.components.SettingsRow
import com.aimobix.plus.ui.screens.home.stringResourceCompat
import kotlinx.coroutines.launch

class SettingsViewModel(private val app: AimobixApp) {
    val settings = app.settingsRepo

    fun setDns(primary: String, secondary: String?) {
        val p = primary.trim()
        val valid = runCatching { java.net.InetAddress.getByName(p) }.isSuccess && p.isNotEmpty()
        if (!valid) return
        settings.setDns(p, secondary?.trim()?.takeIf { it.isNotBlank() })
    }

    fun clearAllData() {
        app.secureConfigStore.clear()
        settings.clearAll()
        app.appScope.launch {
            app.logsRepo.clear()
        }
    }
}

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    onOpenExceptions: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenReports: () -> Unit
) {
    val context = LocalContext.current
    val settings = vm.settings
    val dnsPrimary by settings.dnsPrimary.collectAsState()
    val dnsSecondary by settings.dnsSecondary.collectAsState()
    val excludedApps by settings.excludedApps.collectAsState()
    val notificationsEnabled by settings.notificationsEnabled.collectAsState()
    val themeMode by settings.themeMode.collectAsState()
    val language by settings.language.collectAsState()

    var showDnsDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val darkSummary = when (themeMode) {
        com.aimobix.plus.data.ThemeMode.SYSTEM -> stringResourceCompat(R.string.dark_mode_system)
        com.aimobix.plus.data.ThemeMode.DARK -> stringResourceCompat(R.string.dark_mode_on)
        com.aimobix.plus.data.ThemeMode.LIGHT -> stringResourceCompat(R.string.dark_mode_off)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = stringResourceCompat(R.string.settings_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 12.dp)
        )

        SectionLabel(stringResourceCompat(R.string.section_connection))
        SettingsRow(
            icon = Icons.Rounded.Dns,
            title = stringResourceCompat(R.string.dns_title),
            value = dnsPrimary + (if (dnsSecondary.isNotBlank()) " / $dnsSecondary" else ""),
            onClick = { showDnsDialog = true }
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            icon = Icons.Rounded.Apps,
            title = stringResourceCompat(R.string.exceptions_title),
            value = if (excludedApps.isEmpty())
                stringResourceCompat(R.string.exceptions_none)
            else
                stringResourceCompat(R.string.exceptions_count_fmt, excludedApps.size.toString()),
            onClick = onOpenExceptions
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            icon = Icons.Rounded.Notifications,
            title = stringResourceCompat(R.string.notifications_title),
            value = stringResourceCompat(R.string.notifications_sub),
            toggle = notificationsEnabled,
            onToggle = { vm.settings.setNotificationsEnabled(it) }
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            icon = Icons.Rounded.BarChart,
            title = stringResourceCompat(R.string.settings_reports_link),
            value = null,
            onClick = onOpenReports
        )

        Spacer(Modifier.height(14.dp))
        SectionLabel(stringResourceCompat(R.string.section_appearance))
        SettingsRow(
            icon = Icons.Rounded.Shield,
            title = stringResourceCompat(R.string.dark_mode_title),
            value = darkSummary,
            toggle = themeMode == com.aimobix.plus.data.ThemeMode.DARK,
            onToggle = { enabled ->
                vm.settings.setThemeMode(
                    if (enabled) com.aimobix.plus.data.ThemeMode.DARK
                    else com.aimobix.plus.data.ThemeMode.LIGHT
                )
            }
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            icon = Icons.Rounded.Palette,
            title = stringResourceCompat(R.string.theme_select),
            value = null,
            onClick = onOpenTheme
        )

        Spacer(Modifier.height(14.dp))
        SectionLabel(stringResourceCompat(R.string.section_language))
        SettingsRow(
            icon = Icons.Rounded.Language,
            title = stringResourceCompat(R.string.language_title),
            value = if (language == com.aimobix.plus.data.AppLanguage.FA)
                stringResourceCompat(R.string.language_fa)
            else stringResourceCompat(R.string.language_en),
            onClick = { showLanguageDialog = true }
        )

        Spacer(Modifier.height(20.dp))
    }

    if (showDnsDialog) {
        DnsDialog(
            initialPrimary = dnsPrimary,
            initialSecondary = dnsSecondary,
            onDismiss = { showDnsDialog = false },
            onSave = { primary, secondary ->
                val ok = runCatching {
                    java.net.InetAddress.getByName(primary.trim())
                }.isSuccess && primary.isNotBlank()
                if (ok) {
                    vm.setDns(primary, secondary)
                    showDnsDialog = false
                    Toast.makeText(
                        context,
                        context.getString(R.string.settings_saved),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.dns_invalid),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResourceCompat(R.string.language_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsRow(
                        icon = Icons.Rounded.Language,
                        title = stringResourceCompat(R.string.language_fa),
                        showChevron = false,
                        onClick = {
                            settings.setLanguage(com.aimobix.plus.data.AppLanguage.FA)
                            showLanguageDialog = false
                            recreateActivity(context)
                        }
                    )
                    SettingsRow(
                        icon = Icons.Rounded.Language,
                        title = stringResourceCompat(R.string.language_en),
                        showChevron = false,
                        onClick = {
                            settings.setLanguage(com.aimobix.plus.data.AppLanguage.EN)
                            showLanguageDialog = false
                            recreateActivity(context)
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(stringResourceCompat(R.string.btn_cancel))
                }
            }
        )
    }
}

private fun recreateActivity(context: android.content.Context) {
    (context as? android.app.Activity)?.recreate()
}

@Composable
private fun DnsDialog(
    initialPrimary: String,
    initialSecondary: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var primary by remember { mutableStateOf(initialPrimary) }
    var secondary by remember { mutableStateOf(initialSecondary) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResourceCompat(R.string.dns_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = primary,
                    onValueChange = { primary = it },
                    label = { Text(stringResourceCompat(R.string.dns_primary)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = secondary,
                    onValueChange = { secondary = it },
                    label = { Text(stringResourceCompat(R.string.dns_secondary)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("8.8.8.8", "1.1.1.1", "9.9.9.9").forEach { preset ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clickable { primary = preset }
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(primary, secondary) }) {
                Text(stringResourceCompat(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResourceCompat(R.string.btn_cancel)) }
        }
    )
}
