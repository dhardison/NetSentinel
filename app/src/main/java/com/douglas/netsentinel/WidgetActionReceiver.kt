package com.douglas.netsentinel

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val controller = VpnController(context.applicationContext)
        val state = NetworkStateReader.read(context)
        when (intent.action) {
            NetSentinelWidget.ACTION_WIREGUARD -> {
                EventHistory.record(context, "WireGuard action", "Opened WireGuard controls")
                controller.launch(VpnController.WIREGUARD_PACKAGE) || run { controller.openVpnSettings(); true }
            }
            NetSentinelWidget.ACTION_TAILSCALE -> {
                val enable = !state.tailscaleActive
                controller.setTailscaleEnabled(enable)
                EventHistory.record(context, "Tailscale action", if (enable) "Connect requested" else "Disconnect requested")
            }
            NetSentinelWidget.ACTION_REFRESH -> Unit
        }
        NetSentinelWidget.updateAll(context)
        QuickTileUpdater.request(context)
    }
}
