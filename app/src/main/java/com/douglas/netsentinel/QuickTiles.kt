package com.douglas.netsentinel

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

object QuickTileUpdater {
    fun request(context: Context) {
        TileService.requestListeningState(context, ComponentName(context, WireGuardTileService::class.java))
        TileService.requestListeningState(context, ComponentName(context, TailscaleTileService::class.java))
    }
}

class WireGuardTileService : TileService() {
    override fun onStartListening() = refresh()
    override fun onClick() {
        super.onClick()
        val controller = VpnController(applicationContext)
        controller.launch(VpnController.WIREGUARD_PACKAGE) || run { controller.openVpnSettings(); true }
        EventHistory.record(this, "WireGuard tile", "Opened WireGuard controls")
        refresh()
    }

    private fun refresh() {
        val active = NetworkStateReader.read(this).vpnActive
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "WireGuard"
            if (android.os.Build.VERSION.SDK_INT >= 29) subtitle = if (active) "VPN active" else "Tap to open"
            updateTile()
        }
    }
}

class TailscaleTileService : TileService() {
    override fun onStartListening() = refresh()
    override fun onClick() {
        super.onClick()
        val active = NetworkStateReader.read(this).vpnActive
        VpnController(applicationContext).setTailscaleEnabled(!active)
        EventHistory.record(this, "Tailscale tile", if (active) "Disconnect requested" else "Connect requested")
        refresh()
    }

    private fun refresh() {
        val active = NetworkStateReader.read(this).vpnActive
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "Tailscale"
            if (android.os.Build.VERSION.SDK_INT >= 29) subtitle = if (active) "Tap to disconnect" else "Tap to connect"
            updateTile()
        }
    }
}
