package com.douglas.netsentinel

data class ScoreFactor(
    val title: String,
    val detail: String,
    val points: Int,
    val earned: Boolean
)

object SecurityModel {

    fun factors(snapshot: NetworkSnapshot, diagnostics: DiagnosticsResults): List<ScoreFactor> {
        val leak = diagnostics.dnsLeak ?: DiagnosticsEngine.dnsLeakCheck(snapshot)
        val ipv6Bypass = snapshot.vpnActive && snapshot.ipv6Address != null
        val unprotectedWifi = snapshot.transport == "Wi-Fi" && !snapshot.vpnActive

        return buildList {
            add(
                ScoreFactor(
                    "VPN Active",
                    if (snapshot.vpnActive) "A VPN tunnel is connected" else "No VPN transport detected",
                    30,
                    snapshot.vpnActive
                )
            )
            add(
                ScoreFactor(
                    "Private DNS",
                    if (snapshot.privateDnsActive) snapshot.privateDnsServer?.let { "$it (encrypted)" } ?: "Encrypted DNS active"
                    else "DNS queries are not encrypted by Android",
                    20,
                    snapshot.privateDnsActive
                )
            )
            add(
                ScoreFactor(
                    "Internet Validated",
                    if (snapshot.internetAvailable) "Reachable via HTTPS" else "Connectivity is not validated",
                    20,
                    snapshot.internetAvailable
                )
            )
            add(
                ScoreFactor(
                    "No Leaks Detected",
                    leak.value,
                    20,
                    leak.state == TestState.PASS
                )
            )
            add(
                ScoreFactor(
                    "Network Visibility",
                    if (snapshot.ipv4Address != null && snapshot.dnsServers.isNotEmpty()) "IP and DNS details readable"
                    else "Link details are incomplete",
                    10,
                    snapshot.ipv4Address != null && snapshot.dnsServers.isNotEmpty()
                )
            )
            if (ipv6Bypass) {
                add(
                    ScoreFactor(
                        "IPv6 Not Tunneling",
                        "IPv6 traffic may not be routed through the VPN",
                        -5,
                        true
                    )
                )
            }
            if (unprotectedWifi) {
                add(
                    ScoreFactor(
                        "Unprotected Wi-Fi",
                        "On Wi-Fi without a VPN tunnel",
                        -3,
                        true
                    )
                )
            }
        }
    }

    fun score(factors: List<ScoreFactor>): Int =
        factors.sumOf { if (it.earned) it.points else 0 }.coerceIn(0, 100)

    fun label(score: Int): String = when {
        score >= 90 -> "Very Good"
        score >= 70 -> "Good"
        score >= 50 -> "Needs Attention"
        else -> "At Risk"
    }

    fun summary(score: Int): String = when {
        score >= 90 -> "Your connection is secure with minor issues."
        score >= 70 -> "Your network is secure with minor issues."
        score >= 50 -> "Several protections are missing — review the breakdown."
        else -> "Your connection needs attention now."
    }
}
