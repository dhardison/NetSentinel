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

    // Prompts the user to add both tiles via the system dialog (API 33+).
    // Returns false when the platform can't show the dialog so callers can fall
    // back to manual instructions.
    fun requestAddTiles(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 33) return false
        val statusBar = context.getSystemService(android.app.StatusBarManager::class.java) ?: return false
        val icon = android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_vpn)
        // The platform rejects a second request while the first dialog is open,
        // so the Tailscale tile is requested from the WireGuard dialog's callback.
        statusBar.requestAddTileService(
            ComponentName(context, WireGuardTileService::class.java),
            context.getString(R.string.wireguard_tile),
            icon,
            context.mainExecutor
        ) {
            statusBar.requestAddTileService(
                ComponentName(context, TailscaleTileService::class.java),
                context.getString(R.string.tailscale_tile),
                icon,
                context.mainExecutor
            ) { }
        }
        return true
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
        val active = NetworkStateReader.read(this).wireGuardLikely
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
        val active = NetworkStateReader.read(this).tailscaleActive
        VpnController(applicationContext).setTailscaleEnabled(!active)
        EventHistory.record(this, "Tailscale tile", if (active) "Disconnect requested" else "Connect requested")
        refresh()
    }

    private fun refresh() {
        val active = NetworkStateReader.read(this).tailscaleActive
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "Tailscale"
            if (android.os.Build.VERSION.SDK_INT >= 29) subtitle = if (active) "Tap to disconnect" else "Tap to connect"
            updateTile()
        }
    }
}
