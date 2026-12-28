package peach.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddressTest {
    @Test
    fun aBareNameOpensOverHttps() {
        assertEquals("https://example.com", address(" example.com "))
        assertEquals("https://example.com/a?b=c", address("example.com/a?b=c"))
        assertEquals("https://localhost:8765/lab", address("localhost:8765/lab"))
    }

    @Test
    fun aWholeAddressIsLeftAsTyped() {
        assertEquals("http://example.com/", address("http://example.com/"))
        assertEquals("https://example.com", address("https://example.com"))
    }

    @Test
    fun otherTextIsNotAnAddress() {
        for (text in listOf("", "  ", "cheap flights", "flights", "file:///sdcard/a", "javascript:alert(1)", "about:config", "https://"))
            assertNull(text, address(text))
    }
}
