package com.douglas.netsentinel

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow


data class NetworkSnapshot(
    val internetAvailable: Boolean = false,
    val vpnActive: Boolean = false,
    val transport: String = "Offline",
    val interfaceName: String? = null,
    val ipv4Address: String? = null,
    val ipv6Address: String? = null,
    val gateway: String? = null,
    val dnsServers: List<String> = emptyList(),
    val mtu: Int? = null,
    val privateDnsActive: Boolean = false,
    val privateDnsServer: String? = null,
    val vpnInterface: String? = null,
    val vpnMtu: Int? = null,
    val vpnAddresses: List<String> = emptyList()
) {
    val ipAddresses: List<String> get() = listOfNotNull(ipv4Address, ipv6Address)

    // Tailscale assigns addresses from the CGNAT range 100.64.0.0/10, which no
    // sane WireGuard config uses — a reliable heuristic for attributing the tunnel.
    val tailscaleActive: Boolean
        get() = vpnActive && vpnAddresses.any { ip ->
            ip.startsWith("100.") &&
                ip.split(".").getOrNull(1)?.toIntOrNull()?.let { it in 64..127 } == true
        }

    val wireGuardLikely: Boolean get() = vpnActive && !tailscaleActive
}

class NetworkMonitor(private val context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    fun snapshots(): Flow<NetworkSnapshot> = callbackFlow {
        var lastSnapshot: NetworkSnapshot? = null

        fun emitSnapshot() {
            val snapshot = NetworkStateReader.read(context)
            if (snapshot != lastSnapshot) {
                EventHistory.recordNetworkChange(context, lastSnapshot, snapshot)
                lastSnapshot = snapshot
                trySend(snapshot)
                NetSentinelWidget.updateAll(context)
                QuickTileUpdater.request(context)
            }
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = emitSnapshot()
            override fun onLost(network: Network) = emitSnapshot()
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = emitSnapshot()
            override fun onLinkPropertiesChanged(network: Network, links: LinkProperties) = emitSnapshot()
        }

        connectivity.registerDefaultNetworkCallback(callback)
        emitSnapshot()
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }
}
