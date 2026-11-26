package com.danielealbano.androidremotecontrolmcp.services.accessibility

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("CompactScreenDiffCacheImpl")
class CompactScreenDiffCacheTest {
    @Test
    fun `get returns null when empty`() {
        val cache = CompactScreenDiffCacheImpl()
        assertNull(cache.get())
    }

    @Test
    fun `update stores snapshot and makes defensive copy of lines`() {
        val cache = CompactScreenDiffCacheImpl()
        val mutableLines = mutableListOf("[0] button \"OK\" (node_1)")

        cache.update("com.example.app", mutableLines)
        mutableLines.add("[1] text \"Mutated\" (node_2)")

        val snapshot = cache.get()
        assertEquals("com.example.app", snapshot?.packageName)
        assertEquals(listOf("[0] button \"OK\" (node_1)"), snapshot?.lines)
    }

    @Test
    fun `update replaces previous snapshot`() {
        val cache = CompactScreenDiffCacheImpl()
        cache.update("com.example.one", listOf("[0] text \"A\" (n1)"))
        cache.update("com.example.two", listOf("[0] text \"B\" (n2)"))

        val snapshot = cache.get()
        assertEquals("com.example.two", snapshot?.packageName)
        assertEquals(listOf("[0] text \"B\" (n2)"), snapshot?.lines)
    }

    @Test
    fun `clear removes stored snapshot`() {
        val cache = CompactScreenDiffCacheImpl()
        cache.update("com.example.app", listOf("[0] text \"A\" (n1)"))
        cache.clear()

        assertNull(cache.get())
    }
}
