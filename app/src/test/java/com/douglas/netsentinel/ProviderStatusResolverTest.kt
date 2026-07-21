package com.douglas.netsentinel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderStatusResolverTest {
    @Test
    fun genericVpnIsOnlyInferred() {
        val status = ProviderStatusResolver.fromGenericVpn(installed = true, vpnActive = true)
        assertEquals(ProviderConfidence.INFERRED, status.confidence)
        assertEquals(true, status.active)
    }

    @Test
    fun missingProviderIsUnknown() {
        val status = ProviderStatusResolver.fromGenericVpn(installed = false, vpnActive = true)
        assertEquals(ProviderConfidence.UNKNOWN, status.confidence)
        assertNull(status.active)
    }
}
