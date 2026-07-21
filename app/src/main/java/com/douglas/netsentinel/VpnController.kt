package com.douglas.netsentinel

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

class VpnController(private val context: Context) {
    companion object {
        const val WIREGUARD_PACKAGE = "com.wireguard.android"
        const val TAILSCALE_PACKAGE = "com.tailscale.ipn"
        const val TAILSCALE_CONNECT = "com.tailscale.ipn.CONNECT_VPN"
        const val TAILSCALE_DISCONNECT = "com.tailscale.ipn.DISCONNECT_VPN"
    }

    fun isInstalled(packageName: String): Boolean = try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun launch(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    fun setTailscaleEnabled(enabled: Boolean): Boolean = try {
        val intent = Intent(if (enabled) TAILSCALE_CONNECT else TAILSCALE_DISCONNECT).apply {
            setPackage(TAILSCALE_PACKAGE)
        }
        context.sendBroadcast(intent)
        true
    } catch (_: Exception) {
        launch(TAILSCALE_PACKAGE)
    }

    fun openVpnSettings() {
        context.startActivity(
            Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
