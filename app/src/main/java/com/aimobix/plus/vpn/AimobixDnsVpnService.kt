package com.aimobix.plus.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.aimobix.plus.MainActivity
import com.aimobix.plus.R
import com.aimobix.plus.AimobixApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.InetAddress

/**
 * Standard Android VPNService implementation used for the "Local DNS change" mode.
 * - Applies the user's DNS setting (real effect on the device)
 * - Honors the excluded-apps setting (addDisallowedApplication)
 * - Runs the DNS relay to actually forward DNS queries through protected sockets
 */
class AimobixDnsVpnService : VpnService() {

    private var relay: DnsRelay? = null
    private var tunFd: ParcelFileDescriptor? = null
    private var connectedAt: Long = 0

    private val app: AimobixApp get() = application as AimobixApp

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_CONNECT -> startVpn()
            else -> startVpn()
        }
        return START_NOT_STICKY
    }

    private fun startVpn() {
        val manager = app.connectionManager
        val settings = app.settingsRepo
        startForeground(NOTIFICATION_ID, buildNotification())
        try {
            val primary = runCatching { InetAddress.getByName(settings.dnsPrimary.value) }.getOrNull()
            val secondary = settings.dnsSecondary.value.takeIf { it.isNotBlank() }
                ?.let { runCatching { InetAddress.getByName(it) }.getOrNull() }
            if (primary == null || primary.hostAddress == null) {
                throw IllegalArgumentException(app.getString(R.string.error_invalid_dns))
            }
            val servers = listOfNotNull(primary, secondary?.takeIf { it != primary })

            val builder = Builder()
                .setSession("Aimobix Plus")
                .setMtu(1500)
                .addAddress("10.111.222.3", 32)
            for (server in servers) {
                builder.addDnsServer(server)
                builder.addRoute(server, 32)
            }
            // Real per-app exclusion (works in DNS mode)
            settings.excludedApps.value.forEach { pkg ->
                runCatching { builder.addDisallowedApplication(pkg) }
            }
            builder.setConfigureIntent(configureIntent())

            val fd = builder.establish()
                ?: throw IllegalStateException("establish() returned null")
            tunFd = fd
            connectedAt = System.currentTimeMillis()
            relay = DnsRelay(fd, servers) { socket ->
                runCatching { protect(socket) }
            }
            relay?.start()
            // Periodic traffic reporting
            app.appScope.launch {
                kotlinx.coroutines.delay(1000)
                relay?.let { manager.updateDnsTraffic(it.rxBytes.get(), it.txBytes.get()) }
            }
            manager.onDnsConnected(primary.hostAddress ?: "DNS")
        } catch (t: Throwable) {
            manager.onDnsError(t.message ?: t.javaClass.simpleName)
            stopVpn(cleanupOnly = true)
        }
    }

    private fun stopVpn(cleanupOnly: Boolean = false) {
        val relay = this.relay
        this.relay = null
        relay?.stop()
        runCatching { tunFd?.close() }
        tunFd = null
        val duration = if (connectedAt > 0) (System.currentTimeMillis() - connectedAt) / 1000 else 0
        val rx = relay?.rxBytes?.get() ?: 0
        val tx = relay?.txBytes?.get() ?: 0
        app.connectionManager.onDnsDisconnected(duration, rx, tx)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (cleanupOnly) connectedAt = 0
    }

    private fun configureIntent(): PendingIntent =
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun buildNotification(): Notification {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val silent = !app.settingsRepo.notificationsEnabled.value
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            if (silent) NotificationManager.IMPORTANCE_MIN else NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)
        val disconnectIntent = Intent(this, AimobixDnsVpnService::class.java)
            .setAction(ACTION_DISCONNECT)
        val disconnectPending = PendingIntent.getService(
            this, 1, disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(getString(R.string.notif_title_connected))
            .setContentText(getString(R.string.notif_text_connected))
            .setOngoing(true)
            .setSilent(silent)
            .addAction(0, getString(R.string.notif_action_disconnect), disconnectPending)
            .build()
    }

    override fun onDestroy() {
        val relay = this.relay
        this.relay = null
        relay?.stop()
        runCatching { tunFd?.close() }
        tunFd = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_CONNECT = "com.aimobix.plus.action.CONNECT"
        const val ACTION_DISCONNECT = "com.aimobix.plus.action.DISCONNECT"
        private const val CHANNEL_ID = "aimobix_vpn_service"
        private const val NOTIFICATION_ID = 1

        fun prepare(context: android.content.Context): Intent? = VpnService.prepare(context)
    }
}
