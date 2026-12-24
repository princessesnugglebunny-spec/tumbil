package com.tumbil.core.bridge

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** ThreadKey strings from the bridge, turned into links. */
class ThreadKeyRulesTest {

    @Test
    fun `a thread key becomes a thread url`() {
        assertEquals("12345678", ThreadKeyRules.threadId("ONE_TO_ONE:12345678"))
        assertEquals("https://www.messenger.com/t/12345678", ThreadKeyRules.threadUrl("ONE_TO_ONE:12345678"))
        assertEquals("https://www.messenger.com/t/42", ThreadKeyRules.threadUrl("GROUP:42"))
        assertEquals(
            "https://www.messenger.com/t/100001822475083",
            ThreadKeyRules.threadUrl("ONE_TO_ONE:100000063111735:100001822475083"),
        )
    }

    @Test
    fun `keys without a numeric id are refused`() {
        assertNull(ThreadKeyRules.threadUrl(""))
        assertNull(ThreadKeyRules.threadUrl("no-id"))
        assertNull(ThreadKeyRules.threadUrl("TYPE:notnumeric"))
        assertNull(ThreadKeyRules.threadUrl("TYPE:"))
    }
}
