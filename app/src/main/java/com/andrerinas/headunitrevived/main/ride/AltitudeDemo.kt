package com.andrerinas.headunitrevived.main.ride

import android.os.SystemClock
import kotlin.math.PI
import kotlin.math.sin

/**
 * Debug builds only: a synthetic altitude profile for the dashboard demo (Developer › Debug ›
 * Dashboard demo), so the altitude figure and its trace can be judged on the bench.
 *
 * Screen-side only, like [RideDemo]: [com.andrerinas.headunitrevived.sensors.AltitudeTracker] is
 * never written, so the real ride history stays exactly as it was and nothing is persisted.
 *
 * The profile is overlapping slow waves with no common period. The trace is the same function
 * sampled backwards in time, one sample every [SAMPLE_SEC], so it scrolls along like a route seen
 * kilometre by kilometre, only much faster.
 */
object AltitudeDemo {

    private const val SAMPLE_SEC = 3.0
    private val startMs = SystemClock.elapsedRealtime()

    private fun now() = (SystemClock.elapsedRealtime() - startMs) / 1000.0

    private fun at(t: Double): Float {
        fun w(period: Double, phase: Double = 0.0) = sin(2 * PI * t / period + phase)
        return (850.0 + 90.0 * w(97.0) + 35.0 * w(37.0, 1.0) + 12.0 * w(13.0, 2.0)).toFloat()
    }

    /** The demo's altitude in metres right now. */
    fun current(): Float = at(now())

    /** Changes once per sample step, so the trace redraws only when it actually moved. */
    fun version(): Int = (now() / SAMPLE_SEC).toInt()

    /** Fills [out] with the latest samples, oldest first, aligned to the sample step. */
    fun snapshot(out: FloatArray): Int {
        val last = version() * SAMPLE_SEC
        val n = out.size
        for (i in 0 until n) out[i] = at(last - (n - 1 - i) * SAMPLE_SEC)
        return n
    }
}
