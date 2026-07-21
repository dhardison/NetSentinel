package com.douglas.netsentinel

import org.junit.Assert.assertEquals
import org.junit.Test

class SecurityScoringTest {
    @Test
    fun fullyHealthyNetworkScoresOneHundred() {
        val snapshot = NetworkSnapshot(
            internetAvailable = true,
            vpnActive = true,
            transport = "Wi-Fi",
            interfaceName = "wlan0",
            ipAddresses = listOf("192.0.2.10"),
            dnsServers = listOf("1.1.1.1"),
            mtu = 1500,
            privateDnsActive = true,
            privateDnsServer = "dns.example"
        )
        assertEquals(100, SecurityScoring.score(snapshot))
    }

    @Test
    fun offlineDefaultScoresZero() {
        assertEquals(0, SecurityScoring.score(NetworkSnapshot()))
    }
}
