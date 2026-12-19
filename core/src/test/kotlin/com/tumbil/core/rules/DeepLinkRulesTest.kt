package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Deep-link parsing. */
class DeepLinkRulesTest {

    @Test
    fun `a record link parses`() {
        assertEquals(DeepLink(DeepLinkKind.DEAL, "abc"), DeepLinkRules.parse("tumbil://deal/abc"))
        assertEquals(DeepLink(DeepLinkKind.JOB, "j1"), DeepLinkRules.parse("TUMBIL://job/j1/"))
        assertEquals(DeepLink(DeepLinkKind.INVOICE, "i9"), DeepLinkRules.parse("tumbil://invoice/i9?ref=notify"))
    }

    @Test
    fun `bad links are rejected`() {
        assertNull(DeepLinkRules.parse("https://tumbil.app/deal/abc"))
        assertNull(DeepLinkRules.parse("tumbil://deal"))
        assertNull(DeepLinkRules.parse("tumbil://nope/1"))
        assertNull(DeepLinkRules.parse(""))
    }

    @Test
    fun `links round-trip`() {
        val link = DeepLinkRules.link(DeepLinkKind.STOCK, "s1")
        assertEquals("tumbil://stock/s1", link)
        assertEquals(DeepLink(DeepLinkKind.STOCK, "s1"), DeepLinkRules.parse(link))
    }
}
