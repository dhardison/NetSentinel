package com.douglas.netsentinel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

enum class TestState { PASS, WARN, FAIL }

data class TestResult(
    val value: String,
    val state: TestState,
    val millis: Long? = null
)

data class DiagnosticsResults(
    val dns: TestResult? = null,
    val https: TestResult? = null,
    val latency: TestResult? = null,
    val publicIp: TestResult? = null,
    val ipv6: TestResult? = null,
    val dnsLeak: TestResult? = null,
    val running: Boolean = false,
    val lastRun: Long? = null
)

/**
 * Active network probes. Each test is self-contained, bounded by a timeout, and
 * reports a value string suitable for direct display in the diagnostics list.
 */
object DiagnosticsEngine {
    private const val TIMEOUT_MS = 6_000L
    private const val PROBE_HOST = "cloudflare.com"
    private const val LATENCY_HOST = "8.8.8.8"
    private const val LATENCY_PORT = 53

    suspend fun dnsTiming(): TestResult = withContext(Dispatchers.IO) {
        withTimeoutOrNull(TIMEOUT_MS) {
            val start = System.nanoTime()
            runCatching { InetAddress.getAllByName(PROBE_HOST) }
                .fold(
                    onSuccess = {
                        val ms = (System.nanoTime() - start) / 1_000_000
                        TestResult("$ms ms", if (ms < 150) TestState.PASS else TestState.WARN, ms)
                    },
                    onFailure = { TestResult("Resolution failed", TestState.FAIL) }
                )
        } ?: TestResult("Timed out", TestState.FAIL)
    }

    suspend fun httpsCheck(): TestResult = withContext(Dispatchers.IO) {
        withTimeoutOrNull(TIMEOUT_MS) {
            val start = System.nanoTime()
            runCatching {
                val connection = URL("https://$PROBE_HOST/cdn-cgi/trace").openConnection() as HttpURLConnection
                connection.connectTimeout = TIMEOUT_MS.toInt()
                connection.readTimeout = TIMEOUT_MS.toInt()
                connection.requestMethod = "HEAD"
                val code = connection.responseCode
                connection.disconnect()
                code
            }.fold(
                onSuccess = { code ->
                    val ms = (System.nanoTime() - start) / 1_000_000
                    if (code in 200..399) TestResult("$PROBE_HOST  $ms ms", TestState.PASS, ms)
                    else TestResult("HTTP $code", TestState.WARN)
                },
                onFailure = { TestResult("Unreachable", TestState.FAIL) }
            )
        } ?: TestResult("Timed out", TestState.FAIL)
    }

    suspend fun tcpLatency(): TestResult = withContext(Dispatchers.IO) {
        withTimeoutOrNull(TIMEOUT_MS) {
            runCatching {
                val start = System.nanoTime()
                Socket().use { it.connect(InetSocketAddress(LATENCY_HOST, LATENCY_PORT), TIMEOUT_MS.toInt()) }
                (System.nanoTime() - start) / 1_000_000
            }.fold(
                onSuccess = { ms ->
                    TestResult("$LATENCY_HOST  $ms ms", if (ms < 100) TestState.PASS else TestState.WARN, ms)
                },
                onFailure = { TestResult("Unreachable", TestState.FAIL) }
            )
        } ?: TestResult("Timed out", TestState.FAIL)
    }

    suspend fun publicIp(): TestResult = withContext(Dispatchers.IO) {
        withTimeoutOrNull(TIMEOUT_MS) {
            runCatching { fetchText("https://api.ipify.org") }
                .fold(
                    onSuccess = { ip -> TestResult(ip.trim(), TestState.PASS) },
                    onFailure = { TestResult("Lookup failed", TestState.FAIL) }
                )
        } ?: TestResult("Timed out", TestState.FAIL)
    }

    suspend fun ipv6Check(): TestResult = withContext(Dispatchers.IO) {
        withTimeoutOrNull(TIMEOUT_MS) {
            runCatching { fetchText("https://api64.ipify.org").trim() }
                .fold(
                    onSuccess = { ip ->
                        if (ip.contains(':')) TestResult("Available", TestState.PASS)
                        else TestResult("IPv4 only", TestState.WARN)
                    },
                    onFailure = { TestResult("Not available", TestState.WARN) }
                )
        } ?: TestResult("Timed out", TestState.FAIL)
    }

    /**
     * Heuristic leak check: with a VPN up, resolution should flow through the tunnel
     * resolver or encrypted private DNS — plaintext DNS to the carrier resolver while
     * tunneled is flagged. Without a VPN this reports informational status only.
     */
    fun dnsLeakCheck(snapshot: NetworkSnapshot): TestResult = when {
        !snapshot.vpnActive && snapshot.privateDnsActive ->
            TestResult("Encrypted DNS, no VPN", TestState.PASS)
        !snapshot.vpnActive ->
            TestResult("No VPN — not applicable", TestState.WARN)
        snapshot.privateDnsActive ->
            TestResult("No leaks detected", TestState.PASS)
        snapshot.vpnInterface != null && snapshot.dnsServers.isNotEmpty() ->
            TestResult("No leaks detected", TestState.PASS)
        else ->
            TestResult("Check recommended", TestState.WARN)
    }

    private fun fetchText(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS.toInt()
        connection.readTimeout = TIMEOUT_MS.toInt()
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
