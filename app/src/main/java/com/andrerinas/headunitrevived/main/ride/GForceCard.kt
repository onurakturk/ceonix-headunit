package com.andrerinas.headunitrevived.main.ride

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import android.widget.Toast
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.ThemeStyles
import com.andrerinas.headunitrevived.license.LicenseGuard
import com.andrerinas.headunitrevived.sensors.GForceEstimator
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * G-FORCE card: how hard the bike is accelerating or braking, on a vertical bar pinned at 0.0.
 *
 * The reading is signed at the source, but only the bar shows the direction and the number stays
 * unsigned - the same split the LEAN card uses, where the gauge carries the side and the readout
 * carries the magnitude.
 *
 * [GForceEstimator] is held only while this page is the one on screen, so swiping to another card
 * releases its sensors and its GPS listener. Android Auto keeps its own claim on the engine, so the
 * maxima still accumulate through a projected ride.
 */
class GForceCard : RideCard(ID, R.layout.item_ride_card_gforce) {

    override fun layoutFor(context: Context): Int = ThemeStyles.layout(context, layoutRes,
        hairline = R.layout.item_ride_card_gforce_hairline,
        softDepth = R.layout.item_ride_card_gforce_softdepth,
        instrument = R.layout.item_ride_card_gforce_instrument)

    private var gauge: GForceGaugeView? = null
    private var tvValue: TextView? = null
    private var tvMaxAcc: TextView? = null
    private var tvMaxBrake: TextView? = null
    /** Instrument: ACCEL / BRAKE word above the value. Absent elsewhere. */
    private var tvDir: TextView? = null
    private var lastDir = 0

    /** Eased for display: the engine emits at ~20 Hz and the screen draws at ~60. */
    private var disp = 0f

    // Last values actually written, so a frame that changes nothing does not touch a TextView
    // (each setText can trigger a relayout, sixty times a second, on a screen shared with AA).
    private var lastCenti = Int.MIN_VALUE
    private var lastMaxAccCenti = Int.MIN_VALUE
    private var lastMaxBrakeCenti = Int.MIN_VALUE

    override fun onBind(v: View) {
        gauge = v.findViewById(R.id.gforce_gauge)
        tvValue = v.findViewById(R.id.tv_gforce)
        tvMaxAcc = v.findViewById(R.id.tv_gforce_max_acc)
        tvMaxBrake = v.findViewById(R.id.tv_gforce_max_brake)
        tvDir = v.findViewById(R.id.tv_gforce_dir)
        lastDir = 0
        lastCenti = Int.MIN_VALUE
        lastMaxAccCenti = Int.MIN_VALUE
        lastMaxBrakeCenti = Int.MIN_VALUE

        // Long-press to clear the recorded maxima - the same gesture the lean gauge uses.
        gauge?.setOnLongClickListener { view ->
            GForceEstimator.resetMax()
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            Toast.makeText(view.context, R.string.ride_gforce_reset, Toast.LENGTH_SHORT).show()
            true
        }
    }

    override fun onUnbind() {
        gauge?.setOnLongClickListener(null)
        gauge = null
        tvValue = null
        tvMaxAcc = null
        tvMaxBrake = null
        tvDir = null
    }

    override fun onPageActive(context: Context) {
        // No measuring without a verified licence (Play build); the card simply stays at zero.
        if (LicenseGuard.isUsable(context)) GForceEstimator.acquire(OWNER, context)
    }

    override fun onPageInactive() = GForceEstimator.release(OWNER)

    override fun render(t: RideTelemetry) {
        val s = GForceEstimator.state.value
        // Dashboard demo (debug builds): the synthetic ride stands in for the estimator on screen.
        val currentG = if (t.demo) t.demoLongG else s.currentG
        val maxAccG = if (t.demo) t.demoMaxAccG else s.maxAccG
        val maxBrakeG = if (t.demo) t.demoMaxBrakeG else s.maxBrakeG
        disp = ease(disp, currentG, t.frameDtSec, TAU_G)

        // Below this the reading is GPS and sensor noise rather than the bike doing anything, and
        // drawing it made the last digit flicker at a steady cruise. Squelched only on the way to
        // the screen: the estimator and the telemetry keep the raw value.
        val shown = if (abs(disp) < DISPLAY_DEADBAND) 0f else disp

        gauge?.let {
            it.value = shown
            it.maxAcc = maxAccG
            it.maxBrake = maxBrakeG
        }

        tvDir?.let { d ->
            val dir = if (shown < 0f) -1 else 1
            if (dir != lastDir) {
                lastDir = dir
                d.setText(if (dir < 0) R.string.ride_gforce_dir_brake else R.string.ride_gforce_dir_acc)
            }
        }

        val tv = tvValue ?: return
        val centi = (abs(shown) * 100f).roundToInt()
        if (centi != lastCenti) {
            lastCenti = centi
            tv.text = format(centi)
        }

        val accCenti = (maxAccG * 100f).roundToInt()
        if (accCenti != lastMaxAccCenti) {
            lastMaxAccCenti = accCenti
            tvMaxAcc?.text = format(accCenti)
        }
        val brakeCenti = (maxBrakeG * 100f).roundToInt()
        if (brakeCenti != lastMaxBrakeCenti) {
            lastMaxBrakeCenti = brakeCenti
            tvMaxBrake?.text = format(brakeCenti)
        }
    }

    /** Fixed two decimals, from an already-rounded hundredth so the text only changes when it must. */
    private fun format(centi: Int): String =
        String.format(Locale.US, "%d.%02d", centi / 100, centi % 100)

    companion object {
        const val ID = "gforce"
        private const val OWNER = "ride-gforce"

        /** Short: the engine has already smoothed this; here we only bridge 20 Hz to 60 Hz. */
        private const val TAU_G = 0.05f

        /** ~0.25 m/s2 - below this nothing the rider did is being measured. */
        private const val DISPLAY_DEADBAND = 0.025f
    }
}
