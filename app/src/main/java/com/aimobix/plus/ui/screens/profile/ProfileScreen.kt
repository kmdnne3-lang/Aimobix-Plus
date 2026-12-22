package com.aimobix.plus.ui.screens.profile

import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.aimobix.plus.ui.components.ConfirmDialog
import com.aimobix.plus.ui.components.GradientButton
import com.aimobix.plus.ui.components.SettingsRow
import com.aimobix.plus.ui.screens.home.stringResourceCompat
import com.aimobix.plus.ui.theme.accentBrush
import kotlinx.coroutines.launch

class ProfileViewModel(private val app: AimobixApp) {

    fun versionName(): String = runCatching {
        val pm = app.packageManager
        pm.getPackageInfo(app.packageName, 0).versionName ?: "1.0.0"
    }.getOrDefault("1.0.0")

    fun clearAllData() {
        app.secureConfigStore.clear()
        app.settingsRepo.clearAll()
        app.appScope.launch {
            app.logsRepo.clear()
        }
    }
}

@Composable
fun ProfileScreen(vm: ProfileViewModel, accent: com.aimobix.plus.data.AccentColor, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    var showAccount by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showClearData by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResourceCompat(R.string.profile_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 12.dp)
        )

        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(accentBrush(accent, dark = true)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Aimobix User",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResourceCompat(R.string.profile_guest),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(18.dp))
        SettingsRow(
            icon = Icons.Rounded.Info,
            title = stringResourceCompat(R.string.profile_account_info),
            value = null,
            onClick = { showAccount = true }
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            icon = Icons.Rounded.Settings,
            title = stringResourceCompat(R.string.profile_app_settings),
            value = null,
            onClick = onOpenSettings
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            icon = Icons.Rounded.Shield,
            title = stringResourceCompat(R.string.profile_about),
            value = null,
            onClick = { showAbout = true }
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            icon = Icons.Rounded.PrivacyTip,
            title = stringResourceCompat(R.string.profile_privacy),
            value = null,
            onClick = { showPrivacy = true }
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            icon = Icons.Rounded.Info,
            title = stringResourceCompat(R.string.profile_version),
            value = stringResourceCompat(R.string.version_fmt, vm.versionName()),
            showChevron = false,
            onClick = null
        )
        Spacer(Modifier.height(18.dp))

        GradientButton(
            text = stringResourceCompat(R.string.profile_clear_data),
            icon = Icons.Rounded.Delete,
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(Color(0xFFEF4444), Color(0xFFB91C1C))
            ),
            onClick = { showClearData = true }
        )
        Spacer(Modifier.height(20.dp))
    }

    if (showAccount) {
        InfoDialog(
            title = stringResourceCompat(R.string.profile_account_info),
            text = stringResourceCompat(R.string.profile_account_desc),
            onDismiss = { showAccount = false }
        )
    }
    if (showAbout) {
        InfoDialog(
            title = stringResourceCompat(R.string.profile_about),
            text = stringResourceCompat(R.string.about_text) +
                "\n\n" + stringResourceCompat(R.string.version_fmt, vm.versionName()),
            onDismiss = { showAbout = false }
        )
    }
    if (showPrivacy) {
        InfoDialog(
            title = stringResourceCompat(R.string.profile_privacy),
            text = stringResourceCompat(R.string.privacy_text),
            onDismiss = { showPrivacy = false }
        )
    }
    if (showClearData) {
        ConfirmDialog(
            title = stringResourceCompat(R.string.profile_clear_data),
            text = stringResourceCompat(R.string.confirm_clear_data),
            confirmText = stringResourceCompat(R.string.btn_delete),
            dismissText = stringResourceCompat(R.string.btn_cancel),
            onConfirm = {
                vm.clearAllData()
                showClearData = false
                Toast.makeText(context, context.getString(R.string.data_cleared), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearData = false }
        )
    }
}

@Composable
private fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResourceCompat(R.string.btn_ok)) }
        }
    )
}
