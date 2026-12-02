package com.andrerinas.headunitrevived.main.ride

import android.widget.TextView
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.sensors.AltitudeTracker
import kotlin.math.roundToInt

/**
 * Altitude readout and its trace, shared by the Ride sunset card and the Drive altitude/compass
 * card so the two never drift apart. Lifted out of SunsetCard unchanged.
 *
 * The raw figure moves several metres a second - that is GPS vertical accuracy, not the vehicle
 * climbing - so it is filtered on the way to the screen while [AltitudeTracker] keeps the raw
 * value, the same split GForceCard uses for its deadband.
 *
 * Three things happen here, and the look depends on all three:
 *  - an EMA takes the noise out;
 *  - the displayed figure then follows it **one step at a time**, past a little hysteresis, so
 *    the number creeps like a mechanical altimeter instead of jumping and never flickers
 *    between two values at a boundary;
 *  - and while the vehicle is stopped nothing moves at all, because a parked vehicle's altitude
 *    does not change - anything on screen then would be pure noise. Same reasoning as the trace's
 *    one-kilometre gate.
 *
 * The filter always runs in metres. Only the stepping happens in the unit on screen (metres or
 * feet), so a step is always exactly one unit of what the rider reads.
 */
class AltitudeReadout {

    private var tvAltitude: TextView? = null
    private var tvUnit: TextView? = null
    private var spark: AltitudeSparkView? = null

    // Smoothed altitude in metres, and the whole display units actually on screen. Both are also
    // the memoisation keys: most of the 60 frames a second change neither view.
    private var dispAltitude = Float.NaN
    private var shownAltitude = Int.MIN_VALUE
    private var lastSparkVersion = -1
    private var shownImperial: Boolean? = null
    private var shownDemo = false

    fun bind(tv: TextView?, unitView: TextView?, sparkView: AltitudeSparkView?) {
        tvAltitude = tv
        tvUnit = unitView
        spark = sparkView
        // Cleared so the first frame back seeds the filter from the live reading: returning to this
        // card shows the right figure at once instead of easing up to it over a quarter of a minute.
        dispAltitude = Float.NaN
        shownAltitude = Int.MIN_VALUE
        lastSparkVersion = -1
        shownImperial = null
    }

    fun unbind() {
        tvAltitude = null
        tvUnit = null
        spark = null
    }

    /**
     * [demo]: the dashboard demo is running (debug builds). The figure and trace then come from
     * [AltitudeDemo] instead of [AltitudeTracker]; switching either way re-seeds the readout.
     */
    fun render(frameDtSec: Float, speedKmh: Float, imperial: Boolean, demo: Boolean = false) {
        val tv = tvAltitude ?: return

        if (demo != shownDemo) {
            shownDemo = demo
            dispAltitude = Float.NaN
            shownAltitude = Int.MIN_VALUE
            lastSparkVersion = -1
        }

        if (shownImperial != imperial) {
            shownImperial = imperial
            tvUnit?.setText(if (imperial) R.string.ride_altitude_unit_ft else R.string.ride_altitude_unit)
            // Re-seed the stepper in the new unit on this frame.
            shownAltitude = Int.MIN_VALUE
        }

        val raw = if (demo) AltitudeDemo.current() else AltitudeTracker.current
        if (raw.isNaN()) {
            if (shownAltitude != Int.MIN_VALUE) {
                shownAltitude = Int.MIN_VALUE
                tv.text = tv.context.getString(R.string.ride_no_signal)
            }
        } else {
            if (dispAltitude.isNaN()) dispAltitude = raw
            else if (speedKmh >= MOVING_KMH) {
                dispAltitude = ease(dispAltitude, raw, frameDtSec, TAU_ALTITUDE)
            }

            val display = if (imperial) dispAltitude * FEET_PER_METRE else dispAltitude
            val hysteresis = if (imperial) STEP_HYSTERESIS_FT else STEP_HYSTERESIS_M

            val before = shownAltitude
            if (shownAltitude == Int.MIN_VALUE) shownAltitude = display.roundToInt()
            else if (display - shownAltitude > hysteresis) shownAltitude++
            else if (shownAltitude - display > hysteresis) shownAltitude--
            if (shownAltitude != before) tv.text = shownAltitude.toString()
        }

        val v = if (demo) AltitudeDemo.version() else AltitudeTracker.version
        if (v != lastSparkVersion) {
            lastSparkVersion = v
            spark?.refresh(demo)
        }
    }

    companion object {
        /**
         * Long enough to bury GPS vertical noise (about 10 m of it, down to 3), short enough that a
         * climb is not left behind: on a 5% grade at 60 km/h the figure trails by roughly ten metres.
         */
        private const val TAU_ALTITUDE = 12f

        /** The number moves only once the filtered value has genuinely drifted this far. */
        private const val STEP_HYSTERESIS_M = 1f

        /** The same ~1 m of drift, in feet, so imperial is no more twitchy than metric. */
        private const val STEP_HYSTERESIS_FT = 3f

        private const val FEET_PER_METRE = 3.28084f

        /** Below this the vehicle is parked; same threshold family as GForceEstimator's park speed. */
        private const val MOVING_KMH = 3f
    }
}
