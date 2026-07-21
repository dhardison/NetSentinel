package com.douglas.netsentinel

object SecurityScoring {
    fun score(network: NetworkSnapshot): Int {
        var score = 0
        if (network.vpnActive) score += 30
        if (network.privateDnsActive) score += 20
        if (network.internetAvailable) score += 20
        if (network.dnsServers.isNotEmpty()) score += 10
        if (network.ipAddresses.isNotEmpty()) score += 10
        if (network.transport != "Offline" && network.transport != "Other") score += 10
        return score.coerceIn(0, 100)
    }
}
