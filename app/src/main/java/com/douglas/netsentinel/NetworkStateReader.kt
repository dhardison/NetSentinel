package com.douglas.netsentinel

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

object NetworkStateReader {
    fun read(context: Context): NetworkSnapshot {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val networks = connectivity.allNetworks
        val vpnNetwork = networks.firstOrNull { network ->
            connectivity.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
        val active = connectivity.activeNetwork
        val capabilities = active?.let(connectivity::getNetworkCapabilities)
        val links = (vpnNetwork ?: active)?.let(connectivity::getLinkProperties)

        val transport = when {
            capabilities == null -> "Offline"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }

        return NetworkSnapshot(
            internetAvailable = capabilities?.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_VALIDATED
            ) == true,
            vpnActive = vpnNetwork != null,
            transport = transport,
            interfaceName = links?.interfaceName,
            ipAddresses = links?.linkAddresses
                ?.mapNotNull { it.address.hostAddress }
                .orEmpty(),
            dnsServers = links?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty(),
            mtu = links?.mtu?.takeIf { it > 0 },
            privateDnsActive = links?.isPrivateDnsActive == true,
            privateDnsServer = links?.privateDnsServerName
        )
    }
}
