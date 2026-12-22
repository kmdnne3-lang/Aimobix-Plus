package com.aimobix.plus.ui.screens.services

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Rocket
import com.aimobix.plus.AimobixApp
import com.aimobix.plus.ui.components.SectionLabel
import com.aimobix.plus.ui.components.SettingsRow
import com.aimobix.plus.ui.components.StatusChip
import com.aimobix.plus.ui.screens.home.stringResourceCompat
import com.aimobix.plus.R
import kotlinx.coroutines.flow.MutableStateFlow

/** One supported third-party service; status is computed from the real device state. */
data class ServiceItem(
    val key: String,
    val name: String,
    val packageName: String,
    val descriptionRes: Int,
    val iconRes: Int,
    val installed: Boolean
)

class ServicesViewModel(app: AimobixApp) {
    private val context: Context = app.applicationContext

    private val supportedServices = listOf(
        Triple("lantern", "Lantern", "com.getlantern.lantern"),
        Triple("proton", "Proton VPN", "ch.protonvpn.android"),
        Triple("mozilla", "Mozilla VPN", "org.mozilla.firefox.vpn")
    )

    private val _services = MutableStateFlow<List<ServiceItem>>(emptyList())
    val services: MutableStateFlow<List<ServiceItem>> = _services

    init {
        refresh()
    }

    fun refresh() {
        val pm = context.packageManager
        _services.value = supportedServices.map { (key, name, pkg) ->
            val installed = runCatching {
                pm.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
            ServiceItem(
                key = key,
                name = name,
                packageName = pkg,
                descriptionRes = when (key) {
                    "lantern" -> R.string.service_lantern_desc
                    "proton" -> R.string.service_proton_desc
                    else -> R.string.service_mozilla_desc
                },
                iconRes = when (key) {
                    "lantern" -> R.drawable.ic_service_lantern
                    "proton" -> R.drawable.ic_service_proton
                    else -> R.drawable.ic_service_mozilla
                },
                installed = installed
            )
        }
    }

    fun launchService(item: ServiceItem): Boolean {
        val pm = context.packageManager
        val intent: Intent? = pm.getLaunchIntentForPackage(item.packageName)
        return try {
            intent?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(it)
                true
            } ?: false
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun openStore(item: ServiceItem): Boolean = try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${item.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        runCatching {
            val web = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=${item.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(web)
        }.isSuccess
    }
}

@Composable
fun ServicesScreen(vm: ServicesViewModel, onOpenServers: () -> Unit) {
    val services by vm.services.collectAsState()
    val context = LocalContext.current
    var detailItem by remember { mutableStateOf<ServiceItem?>(null) }
    var launchFailed by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = stringResourceCompat(R.string.services_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
        item {
            // Banner: choose the best connection method (opens the real server selection page)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            )
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Rocket,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResourceCompat(R.string.services_header),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = stringResourceCompat(R.string.services_header_sub),
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = onOpenServers) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        item { SectionLabel(stringResourceCompat(R.string.services_title)) }
        items(services, key = { it.packageName }) { item ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = androidx.compose.ui.res.painterResource(item.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = stringResourceCompat(item.descriptionRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        if (item.installed) {
                            StatusChip(
                                text = stringResourceCompat(R.string.service_status_installed),
                                containerColor = Color(0xFF22C55E).copy(alpha = 0.18f),
                                contentColor = Color(0xFF22C55E)
                            )
                        } else {
                            StatusChip(
                                text = stringResourceCompat(R.string.service_status_not_installed),
                                containerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f),
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { detailItem = item }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    detailItem?.let { item ->
        AlertDialog(
            onDismissRequest = { detailItem = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(item.name) },
            text = {
                Column {
                    if (item.installed) {
                        Text(
                            text = stringResourceCompat(R.string.service_open),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(10.dp))
                    } else {
                        InfoMessageRow(stringResourceCompat(R.string.service_not_installed_reason))
                        Spacer(Modifier.height(10.dp))
                    }
                }
            },
            confirmButton = {
                if (item.installed) {
                    TextButton(onClick = {
                        detailItem = null
                        if (!vm.launchService(item)) launchFailed = true
                    }) { Text(stringResourceCompat(R.string.service_open)) }
                } else {
                    TextButton(onClick = {
                        detailItem = null
                        vm.openStore(item)
                    }) { Text(stringResourceCompat(R.string.service_store)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { detailItem = null }) {
                    Text(stringResourceCompat(R.string.btn_cancel))
                }
            }
        )
    }

    if (launchFailed) {
        AlertDialog(
            onDismissRequest = { launchFailed = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResourceCompat(R.string.service_launch_failed)) },
            confirmButton = {
                TextButton(onClick = { launchFailed = false }) {
                    Text(stringResourceCompat(R.string.btn_ok))
                }
            }
        )
    }
}

@Composable
private fun InfoMessageRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall)
    }
}
