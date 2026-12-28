package com.andrerinas.headunitrevived.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientLightDeciderTest {

    @Test
    fun `first reading decides at once`() {
        assertEquals(false, AmbientLightDecider().evaluate(5000f, 0, FULL))
        assertEquals(true, AmbientLightDecider().evaluate(20f, 0, FULL))
    }

    @Test
    fun `tunnel turns night after the hold time and day again at the exit`() {
        val d = AmbientLightDecider()
        d.evaluate(20000f, 0, FULL)
        assertNull(d.evaluate(40f, 1000, FULL))              // enters the tunnel
        assertEquals(3000L, d.msUntilDecision(1000))
        assertNull(d.evaluate(40f, 3999, FULL))
        assertEquals(true, d.evaluate(40f, 4000, FULL))      // 3 s inside -> night
        assertNull(d.evaluate(30000f, 10000, FULL))           // exit
        assertEquals(false, d.evaluate(30000f, 13000, FULL))  // 3 s of daylight -> day
    }

    @Test
    fun `a short shadow does not flip`() {
        val d = AmbientLightDecider()
        d.evaluate(20000f, 0, FULL)
        assertNull(d.evaluate(50f, 1000, FULL))   // under a bridge
        assertNull(d.evaluate(15000f, 2500, FULL)) // out again before 3 s
        assertNull(d.msUntilDecision(2500))
        assertNull(d.evaluate(15000f, 10000, FULL))
        assertFalse(d.isNight!!)
    }

    @Test
    fun `readings inside the band keep the current mode`() {
        val d = AmbientLightDecider()
        d.evaluate(20f, 0, FULL)
        assertTrue(d.isNight!!)
        assertNull(d.evaluate(250f, 1000, FULL))  // street light, gas station edge
        assertNull(d.evaluate(250f, 60000, FULL))
        assertTrue(d.isNight!!)
    }

    @Test
    fun `reset forgets the decision`() {
        val d = AmbientLightDecider()
        d.evaluate(20f, 0, FULL)
        d.reset()
        assertNull(d.isNight)
        assertEquals(false, d.evaluate(2000f, 1, FULL))
    }

    @Test
    fun `sunlit room turns day on the Mi A3`() {
        // Measured 2026-12-21, curtains open: 378-641 lux at brightness 99-119.
        for (b in listOf(99, 119)) {
            val d = AmbientLightDecider()
            d.evaluate(20f, 0, b)
            assertNull(d.evaluate(378f, 1000, b))
            assertEquals(false, d.evaluate(378f, 4000, b))
        }
    }

    @Test
    fun `lamp-lit room stays night`() {
        val d = AmbientLightDecider()
        assertEquals(true, d.evaluate(200f, 0, 60))
        assertNull(d.evaluate(200f, 60000, 60))
        assertTrue(d.isNight!!)
    }

    @Test
    fun `white screen in a dark room still turns night on the Mi 9T`() {
        // The sensor behind the OLED reads up to 400 lux from the screen itself at full brightness.
        val d = AmbientLightDecider()
        d.evaluate(20000f, 0, FULL)
        assertNull(d.evaluate(400f, 1000, FULL))
        assertEquals(true, d.evaluate(400f, 4000, FULL))
    }

    @Test
    fun `day threshold is above the night one at every brightness`() {
        for (b in -1..255) {
            assertTrue(AmbientLightDecider.lightAboveLux(b) > AmbientLightDecider.darkBelowLux(b))
        }
    }

    @Test
    fun `unknown brightness counts as full`() {
        assertEquals(AmbientLightDecider.darkBelowLux(255), AmbientLightDecider.darkBelowLux(-1), 0f)
    }

    private companion object {
        const val FULL = 255
    }
}
