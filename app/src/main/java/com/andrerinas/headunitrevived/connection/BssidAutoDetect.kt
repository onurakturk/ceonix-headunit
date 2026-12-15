package com.andrerinas.headunitrevived.connection

import android.content.Context
import com.andrerinas.headunitrevived.utils.AppLog
import com.andrerinas.headunitrevived.utils.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether this unit finds its own Wi-Fi Direct address without help (1.4.4).
 *
 * With no Static BSSID stored, [WifiDirectManager] reads the group's MAC from the P2P interface's
 * IPv6 link-local address (B1, see [com.andrerinas.headunitrevived.utils.Eui64Bssid]). Where that
 * works Android Auto connects on its own and CEONIX Setup is not needed, so the first-run Setup
 * card is offered only once a group has come up and the read gave nothing ([FAILED]).
 *
 * Kept in settings (`bssid-auto-status`) so the answer survives a restart and a device that failed
 * once gets the card on the next run before any group exists. It is a property of the device, not
 * a preference: left out of the settings backup. Updated for every group, so it follows a change.
 */
object BssidAutoDetect {
    const val UNKNOWN = 0
    const val OK = 1
    const val FAILED = 2

    private val _status = MutableStateFlow(UNKNOWN)
    val status: StateFlow<Int> = _status.asStateFlow()
    @Volatile private var loaded = false

    fun current(settings: Settings): Int {
        if (!loaded) {
            _status.value = settings.bssidAutoStatus
            loaded = true
        }
        return _status.value
    }

    /** Called by [WifiDirectManager] once per group in which it had to look for the address. */
    fun record(context: Context, found: Boolean) {
        val value = if (found) OK else FAILED
        val settings = Settings(context)
        if (settings.bssidAutoStatus != value) {
            settings.bssidAutoStatus = value
            AppLog.i("SETUP: automatic BSSID ${if (found) "works on this device" else "failed — CEONIX Setup is needed"}")
        }
        loaded = true
        _status.value = value
    }
}
