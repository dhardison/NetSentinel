package com.douglas.netsentinel

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URL
import kotlin.system.measureTimeMillis

data class DiagnosticResult(
    val name: String,
    val success: Boolean,
    val summary: String,
    val detail: String? = null,
    val durationMs: Long? = null
)

object DiagnosticsEngine {
    suspend fun runAll(
        context: Context,
        network: NetworkSnapshot
    ): List<DiagnosticResult> = withContext(Dispatchers.IO) {
        listOf(
            httpsReachability(),
            dnsTiming(),
            publicIp(),
            addressFamilies(network)
        )
    }

    private fun httpsReachability(): DiagnosticResult {
        var code = -1
        val elapsed = runCatching {
            measureTimeMillis {
                val connection = URL("https://connectivitycheck.gstatic.com/generate_204")
                    .openConnection() as HttpURLConnection
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.requestMethod = "GET"
                code = connection.responseCode
                connection.disconnect()
            }
        }.getOrElse {
            return DiagnosticResult(
                name = "HTTPS reachability",
                success = false,
                summary = "Request failed",
                detail = it.message
            )
        }

        return DiagnosticResult(
            name = "HTTPS reachability",
            success = code in 200..399,
            summary = "HTTP $code",
            detail = "Encrypted connectivity probe completed.",
            durationMs = elapsed
        )
    }

    private fun dnsTiming(): DiagnosticResult {
        var addresses: Array<InetAddress> = emptyArray()
        val elapsed = runCatching {
            measureTimeMillis {
                addresses = InetAddress.getAllByName("example.com")
            }
        }.getOrElse {
            return DiagnosticResult(
                name = "DNS response",
                success = false,
                summary = "Lookup failed",
                detail = it.message
            )
        }

        return DiagnosticResult(
            name = "DNS response",
            success = addresses.isNotEmpty(),
            summary = "${addresses.size} address${if (addresses.size == 1) "" else "es"} returned",
            detail = addresses.joinToString { it.hostAddress ?: "Unknown" },
            durationMs = elapsed
        )
    }

    private fun publicIp(): DiagnosticResult {
        var value = ""
        val elapsed = runCatching {
            measureTimeMillis {
                val connection = URL("https://api.ipify.org").openConnection() as HttpURLConnection
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                connection.useCaches = false
                connection.requestMethod = "GET"
                value = connection.inputStream.bufferedReader().use { it.readText().trim() }
                connection.disconnect()
            }
        }.getOrElse {
            return DiagnosticResult(
                name = "Public IP",
                success = false,
                summary = "Lookup failed",
                detail = it.message
            )
        }

        return DiagnosticResult(
            name = "Public IP",
            success = value.isNotBlank(),
            summary = value.ifBlank { "Unknown" },
            detail = "Observed from the current Internet connection.",
            durationMs = elapsed
        )
    }

    private fun addressFamilies(network: NetworkSnapshot): DiagnosticResult {
        val parsed = network.ipAddresses.mapNotNull { value ->
            runCatching { InetAddress.getByName(value.substringBefore('%')) }.getOrNull()
        }
        val ipv4 = parsed.any { it is Inet4Address }
        val ipv6 = parsed.any { it is Inet6Address }
        val summary = when {
            ipv4 && ipv6 -> "IPv4 and IPv6 available"
            ipv4 -> "IPv4 available"
            ipv6 -> "IPv6 available"
            else -> "No address detected"
        }
        return DiagnosticResult(
            name = "Address families",
            success = ipv4 || ipv6,
            summary = summary,
            detail = network.ipAddresses.joinToString().ifBlank { "Android exposed no link address." }
        )
    }
}
