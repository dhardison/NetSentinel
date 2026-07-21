package com.douglas.netsentinel

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.Inet6Address

object NetworkStateReader {
    fun read(context: Context): NetworkSnapshot {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val networks = connectivity.allNetworks

        fun caps(network: android.net.Network): NetworkCapabilities? =
            connectivity.getNetworkCapabilities(network)

        val vpnNetwork = networks.firstOrNull { caps(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
        val physicalNetwork = networks.firstOrNull { network ->
            val c = caps(network) ?: return@firstOrNull false
            !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && (
                c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                )
        }

        val active = connectivity.activeNetwork
        val activeCaps = active?.let(::caps)
        val physicalCaps = physicalNetwork?.let(::caps) ?: activeCaps
        val physicalLinks = (physicalNetwork ?: active)?.let(connectivity::getLinkProperties)
        val vpnLinks = vpnNetwork?.let(connectivity::getLinkProperties)

        val transport = when {
            activeCaps == null && physicalCaps == null -> "Offline"
            physicalCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            physicalCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Cellular"
            physicalCaps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true -> "VPN"
            else -> "Other"
        }

        // Prefer the VPN link's DNS/private-DNS when a tunnel is up (it owns resolution),
        // but keep addressing/interface details from the physical link.
        val dnsLinks = vpnLinks ?: physicalLinks

        return NetworkSnapshot(
            internetAvailable = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            vpnActive = vpnNetwork != null,
            transport = transport,
            interfaceName = physicalLinks?.interfaceName,
            ipv4Address = physicalLinks.firstAddress { it is Inet4Address },
            ipv6Address = physicalLinks.firstAddress { it is Inet6Address && !it.isLinkLocalAddress },
            gateway = physicalLinks?.routes
                ?.firstOrNull { it.destination.prefixLength == 0 && it.gateway != null && it.gateway !is Inet6Address }
                ?.gateway?.hostAddress,
            dnsServers = dnsLinks?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty(),
            mtu = physicalLinks?.mtu?.takeIf { it > 0 },
            privateDnsActive = dnsLinks?.isPrivateDnsActive == true,
            privateDnsServer = dnsLinks?.privateDnsServerName,
            vpnInterface = vpnLinks?.interfaceName,
            vpnMtu = vpnLinks?.mtu?.takeIf { it > 0 },
            vpnAddresses = vpnLinks?.linkAddresses
                ?.mapNotNull { it.address.hostAddress?.substringBefore('%') }
                .orEmpty()
        )
    }

    private fun LinkProperties?.firstAddress(predicate: (java.net.InetAddress) -> Boolean): String? =
        this?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull(predicate)
            ?.hostAddress
            ?.substringBefore('%')
}
