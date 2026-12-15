package com.andrerinas.headunitrevived.utils

import java.net.Inet6Address
import java.net.NetworkInterface
import java.util.Locale

/**
 * Recovers an interface's MAC from its IPv6 link-local address.
 *
 * Android 10+ hides this unit's own P2P address from apps, so the Wi-Fi Direct group's BSSID has to
 * come from outside (CEONIX Setup, or typed by hand). The interface's IPv6 addresses are not hidden,
 * and where the kernel built the link-local address by the EUI-64 rule (`addr_gen_mode` 0) that
 * address contains the MAC. Measured from adb on 15 Dec 2026 on two test head units (Android 16 custom
 * ROM, Android 11 stock): both carry their group BSSID there.
 *
 * Since 1.4.3 WifiDirectManager uses it when no Static BSSID is stored (1.4.2 only logged it, next to
 * the stored value). Decoder ported from Open Headunit (Eui64BssidPolicy, b0f26dd5 and
 * 6a6a8777), AGPL-3.0.
 */
object Eui64Bssid {

    private val MASKED = intArrayOf(0x02, 0, 0, 0, 0, 0)

    /**
     * The MAC encoded in a 16-byte IPv6 address, or null where it was not built by the EUI-64 rule.
     *
     * Only `fe80::/64` is read. Bytes 11 and 12 must be the `ff:fe` marker, so a stable-privacy
     * (RFC 7217) address yields nothing instead of a made-up MAC. Bit 1 of byte 8 is the flipped
     * universal/local bit, which the xor undoes. A multicast, all-zero or masked result is no MAC.
     */
    fun fromLinkLocal(address: ByteArray?): String? {
        if (address == null || address.size != 16) return null
        val b = IntArray(16) { address[it].toInt() and 0xFF }
        if (b[0] != 0xFE || b[1] != 0x80 || (2..7).any { b[it] != 0 }) return null
        if (b[11] != 0xFF || b[12] != 0xFE) return null
        val mac = intArrayOf(b[8] xor 0x02, b[9], b[10], b[13], b[14], b[15])
        if (mac[0] and 0x01 != 0) return null
        if (mac.all { it == 0 } || mac.contentEquals(MASKED)) return null
        return mac.joinToString(":") { String.format(Locale.ROOT, "%02x", it) }
    }

    /** The one MAC [addresses] encode; two different ones say nothing, so that is null too. */
    fun fromLinkLocals(addresses: List<ByteArray>): String? =
        addresses.mapNotNull { fromLinkLocal(it) }.distinct().singleOrNull()

    /** What the interface offered and what came of it, for the log. */
    data class Reading(val iface: String, val mac: String?, val reason: String)

    /** Reads [iface]'s link-local addresses as this app sees them. Never throws. */
    fun read(iface: String): Reading = try {
        val nic = NetworkInterface.getByName(iface)
        if (nic == null) {
            Reading(iface, null, "interface not visible to the app")
        } else {
            val linkLocal = nic.inetAddresses.asSequence()
                .filterIsInstance<Inet6Address>()
                .filter { it.isLinkLocalAddress }
                .map { it.address }
                .toList()
            val decoded = linkLocal.mapNotNull { fromLinkLocal(it) }.distinct()
            when {
                linkLocal.isEmpty() -> Reading(iface, null, "no IPv6 link-local address yet")
                decoded.size == 1 -> Reading(iface, decoded[0], "EUI-64")
                decoded.size > 1 -> Reading(iface, null, "conflicting EUI-64 addresses")
                else -> Reading(iface, null, "link-local is not EUI-64 (no ff:fe), MAC cannot be derived")
            }
        }
    } catch (e: Exception) {
        Reading(iface, null, "read failed: ${e.message}")
    }
}
