package com.andrerinas.headunitrevived.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientLightDeciderTest {

    @Test
    fun `first reading decides at once`() {
        assertEquals(false, AmbientLightDecider().evaluate(5000f, 0))
        assertEquals(true, AmbientLightDecider().evaluate(20f, 0))
    }

    @Test
    fun `tunnel turns night after the hold time and day again at the exit`() {
        val d = AmbientLightDecider()
        d.evaluate(20000f, 0)
        assertNull(d.evaluate(40f, 1000))              // enters the tunnel
        assertEquals(3000L, d.msUntilDecision(1000))
        assertNull(d.evaluate(40f, 3999))
        assertEquals(true, d.evaluate(40f, 4000))      // 3 s inside -> night
        assertNull(d.evaluate(30000f, 10000))           // exit
        assertEquals(false, d.evaluate(30000f, 13000))  // 3 s of daylight -> day
    }

    @Test
    fun `a short shadow does not flip`() {
        val d = AmbientLightDecider()
        d.evaluate(20000f, 0)
        assertNull(d.evaluate(50f, 1000))   // under a bridge
        assertNull(d.evaluate(15000f, 2500)) // out again before 3 s
        assertNull(d.msUntilDecision(2500))
        assertNull(d.evaluate(15000f, 10000))
        assertFalse(d.isNight!!)
    }

    @Test
    fun `readings inside the band keep the current mode`() {
        val d = AmbientLightDecider()
        d.evaluate(20f, 0)
        assertTrue(d.isNight!!)
        assertNull(d.evaluate(250f, 1000))  // street light, gas station edge
        assertNull(d.evaluate(250f, 60000))
        assertTrue(d.isNight!!)
    }

    @Test
    fun `reset forgets the decision`() {
        val d = AmbientLightDecider()
        d.evaluate(20f, 0)
        d.reset()
        assertNull(d.isNight)
        assertEquals(false, d.evaluate(2000f, 1))
    }
}
