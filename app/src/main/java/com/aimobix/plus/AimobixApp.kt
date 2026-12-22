package com.aimobix.plus

import android.app.Application
import com.aimobix.plus.data.SecureConfigStore
import com.aimobix.plus.data.SettingsRepository
import com.aimobix.plus.data.logs.LogsRepository
import com.aimobix.plus.vpn.ConnectionManager
import com.wireguard.android.backend.GoBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AimobixApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsRepo: SettingsRepository by lazy { SettingsRepository(this) }
    val secureConfigStore: SecureConfigStore by lazy { SecureConfigStore(this) }
    val logsRepo: LogsRepository by lazy { LogsRepository(this) }

    /** Official WireGuard Go backend (SDK: com.wireguard.android:tunnel). */
    val wireGuardBackend: GoBackend by lazy { GoBackend(this) }

    val connectionManager: ConnectionManager by lazy { ConnectionManager(this) }
}
