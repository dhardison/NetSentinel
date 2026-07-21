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
    val ipAddresses: List<String> = emptyList(),
    val dnsServers: List<String> = emptyList(),
    val mtu: Int? = null,
    val privateDnsActive: Boolean = false,
    val privateDnsServer: String? = null
)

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
