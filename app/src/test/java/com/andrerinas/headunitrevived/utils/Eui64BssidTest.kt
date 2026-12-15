package com.andrerinas.headunitrevived.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetAddress

class Eui64BssidTest {

    private fun addr(text: String): ByteArray = InetAddress.getByName(text).address

    @Test
    fun `EUI-64 link-local decodes to the MAC`() {
        assertEquals("aa:bb:cc:dd:ee:ff", Eui64Bssid.fromLinkLocal(addr("fe80::a8bb:ccff:fedd:eeff")))
    }

    @Test
    fun `compressed zero group decodes too`() {
        assertEquals("12:34:05:78:9a:bc", Eui64Bssid.fromLinkLocal(addr("fe80::1034:5ff:fe78:9abc")))
    }

    @Test
    fun `stable privacy address yields nothing`() {
        // RFC 7217 style: random interface id, no ff:fe marker.
        assertNull(Eui64Bssid.fromLinkLocal(addr("fe80::1c2d:3e4f:5a6b:7c8d")))
    }

    @Test
    fun `non link-local and malformed input yield nothing`() {
        assertNull(Eui64Bssid.fromLinkLocal(addr("2001:db8::a8bb:ccff:fedd:eeff")))
        assertNull(Eui64Bssid.fromLinkLocal(null))
        assertNull(Eui64Bssid.fromLinkLocal(ByteArray(4)))
    }

    @Test
    fun `masked and multicast results are not a MAC`() {
        // 02:00:00:00:00:00 flips to 00 in byte 8.
        assertNull(Eui64Bssid.fromLinkLocal(addr("fe80::ff:fe00:0")))
        // 01:... is multicast; byte 8 = 01 xor 02 = 03.
        assertNull(Eui64Bssid.fromLinkLocal(addr("fe80::300:ff:fe00:1")))
    }

    @Test
    fun `two different MACs on one interface say nothing`() {
        val a = addr("fe80::a8bb:ccff:fedd:eeff")
        val b = addr("fe80::1034:5ff:fe78:9abc")
        assertNull(Eui64Bssid.fromLinkLocals(listOf(a, b)))
        assertEquals("aa:bb:cc:dd:ee:ff", Eui64Bssid.fromLinkLocals(listOf(a, a, addr("fe80::1c2d:3e4f:5a6b:7c8d"))))
    }
}
