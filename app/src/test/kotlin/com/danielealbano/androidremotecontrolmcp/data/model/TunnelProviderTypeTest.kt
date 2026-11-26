package com.danielealbano.androidremotecontrolmcp.data.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("TunnelProviderType")
class TunnelProviderTypeTest {
    @Test
    fun `CLOUDFLARE is the first entry`() {
        assertEquals(TunnelProviderType.CLOUDFLARE, TunnelProviderType.entries.first())
    }

    @Test
    fun `fromAdbValue resolves CLOUDFLARE and NGROK`() {
        assertEquals(TunnelProviderType.CLOUDFLARE, TunnelProviderType.fromAdbValue("CLOUDFLARE"))
        assertEquals(TunnelProviderType.NGROK, TunnelProviderType.fromAdbValue("NGROK"))
    }

    @Test
    fun `fromAdbValue rejects unknown values`() {
        assertNull(TunnelProviderType.fromAdbValue("UNKNOWN"))
        assertNull(TunnelProviderType.fromAdbValue("cloudflare"))
        assertNull(TunnelProviderType.fromAdbValue("x"))
    }
}
