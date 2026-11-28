package com.andrerinas.headunitrevived.main.ride

import android.os.SystemClock
import kotlin.math.PI
import kotlin.math.sin

/**
 * Debug builds only: a synthetic ride for the Ride dashboard, driven by Developer › Debug ›
 * Dashboard demo (the same switch that animates Drive). It exists so the gauges can be judged on
 * the bench.
 *
 * Deliberately a screen-side stand-in: LeanEstimator and GForceEstimator are never touched (the lean
 * measurement is frozen by decision), nothing is persisted and nothing reaches the telemetry CSVs.
 * The maxima below belong to this demo run only; the rider's real maxima stay as they were.
 *
 * Same idea as DriveEstimator.emitDemo: overlapping slow waves with no common period, so it never
 * visibly repeats.
 */
class RideDemo {

    private var startMs = SystemClock.elapsedRealtime()

    var speedKmh = 0f; private set
    var leanDeg = 0f; private set            // + right / - left, the LeanEstimator convention
    var longG = 0f; private set              // + accelerating / - braking, GForceEstimator's sign
    var maxLeftDeg = 0; private set
    var maxRightDeg = 0; private set
    var maxAccG = 0f; private set
    var maxBrakeG = 0f; private set

    fun restart() {
        startMs = SystemClock.elapsedRealtime()
        maxLeftDeg = 0; maxRightDeg = 0
        maxAccG = 0f; maxBrakeG = 0f
    }

    /** Advance to "now". Cheap: a handful of sines, no allocation. */
    fun update() {
        val t = (SystemClock.elapsedRealtime() - startMs) / 1000.0
        fun w(period: Double, phase: Double = 0.0) = sin(2 * PI * t / period + phase).toFloat()

        // Corners both ways up to ~40 deg, with straights in between (the envelope dips near zero).
        val envelope = (0.55f + 0.45f * w(29.0)).coerceAtLeast(0f)
        leanDeg = 38f * w(11.0, 0.6) * envelope
        // Pulls and stops up to ~0.85 g, so the bar crosses into amber now and then.
        longG = 0.5f * w(13.0) + 0.35f * w(31.0, 1.3)
        speedKmh = (65f + 35f * w(27.0)).coerceAtLeast(0f)

        if (-leanDeg > maxLeftDeg) maxLeftDeg = (-leanDeg).toInt()
        if (leanDeg > maxRightDeg) maxRightDeg = leanDeg.toInt()
        if (longG > maxAccG) maxAccG = longG
        if (-longG > maxBrakeG) maxBrakeG = -longG
    }
}
