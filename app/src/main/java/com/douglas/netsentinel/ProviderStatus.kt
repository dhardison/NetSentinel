package com.douglas.netsentinel

enum class ProviderConfidence {
    CONFIRMED,
    INFERRED,
    UNKNOWN
}

data class ProviderStatus(
    val installed: Boolean,
    val active: Boolean?,
    val confidence: ProviderConfidence,
    val explanation: String
)

object ProviderStatusResolver {
    fun fromGenericVpn(installed: Boolean, vpnActive: Boolean): ProviderStatus {
        if (!installed) {
            return ProviderStatus(
                installed = false,
                active = null,
                confidence = ProviderConfidence.UNKNOWN,
                explanation = "Provider application is not installed."
            )
        }
        return ProviderStatus(
            installed = true,
            active = if (vpnActive) true else null,
            confidence = if (vpnActive) ProviderConfidence.INFERRED else ProviderConfidence.UNKNOWN,
            explanation = if (vpnActive) {
                "Android reports an active VPN transport, but provider ownership is not confirmed."
            } else {
                "No provider-specific connection signal is available."
            }
        )
    }
}
