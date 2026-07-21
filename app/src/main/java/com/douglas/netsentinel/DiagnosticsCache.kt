package com.douglas.netsentinel

import android.content.Context

data class CachedDiagnostics(
    val dns: String?,
    val latency: String?,
    val ipv6: String?,
    val ranAt: Long?
)

// Last diagnostics results, persisted so widgets can show them without
// re-running network probes on every widget update.
object DiagnosticsCache {
    private const val PREFS = "netsentinel_diag_cache"

    fun save(context: Context, results: DiagnosticsResults) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("dns", results.dns?.value)
            .putString("latency", results.latency?.value)
            .putString("ipv6", results.ipv6?.value)
            .putLong("ranAt", results.lastRun ?: System.currentTimeMillis())
            .apply()
    }

    fun load(context: Context): CachedDiagnostics {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return CachedDiagnostics(
            dns = prefs.getString("dns", null),
            latency = prefs.getString("latency", null),
            ipv6 = prefs.getString("ipv6", null),
            ranAt = prefs.getLong("ranAt", 0L).takeIf { it > 0 }
        )
    }
}
