package com.andrerinas.headunitrevived.main.ride

import com.andrerinas.headunitrevived.utils.themeColor
import android.content.Context
import android.location.Location
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.ThemeStyles
import com.andrerinas.headunitrevived.sensors.AltitudeTracker
import com.andrerinas.headunitrevived.utils.ClockText
import com.andrerinas.headunitrevived.utils.SunTimes
import java.util.Calendar

/**
 * ALTITUDE + SUNSET card - two readouts sharing the slot, separated by a rule.
 *
 * Sunset: time (24h), countdown, an ~1-hour "getting dark" colour warning, and a "headlights on"
 * state once the sun is down. Recomputed on each fix - from GPS while riding, or from a coarse
 * network position when GPS cannot lock (indoors). That logic is untouched since it was lifted out
 * of RideFragment; only the layout around it shrank to make room for the altitude block.
 *
 * Altitude comes from [AltitudeTracker], which this card also feeds. The tracker is
 * application-scoped, so the trace keeps filling while Android Auto is projecting and is already
 * populated when the rider swipes back here. Drawing it is [AltitudeReadout]'s job, shared with the
 * Drive screen.
 *
 * NOTE the id stays "sunset" even though the card now shows two things: RideCards documents it as a
 * persisted wire format, and changing it would silently reset every rider page choice.
 */
class SunsetCard : RideCard(ID, R.layout.item_ride_card_sunset) {

    override fun layoutFor(context: Context): Int = ThemeStyles.layout(context, layoutRes,
        hairline = R.layout.item_ride_card_sunset_hairline,
        softDepth = R.layout.item_ride_card_sunset_softdepth,
        instrument = R.layout.item_ride_card_sunset_instrument)

    private var tvSunsetTime: TextView? = null
    private var tvSunsetSub: TextView? = null
    private var ivHeadlight: View? = null
    /** Shared with the Drive screen's altitude/compass card. */
    private val altitude = AltitudeReadout()

    private var haveLocation = false
    private var lastLat = 0.0
    private var lastLon = 0.0
    private var sunsetMillis: Long? = null
    private var sunriseMillis: Long? = null
    // The formatted sunset time, rebuilt only when the time or the clock style changes - render runs
    // at 60 Hz and the 12-hour form carries a span.
    private var sunsetText: CharSequence = ""
    private var sunsetTextKey = Long.MIN_VALUE
    private var sunsetText24: Boolean? = null

    override fun onBind(v: View) {
        tvSunsetTime = v.findViewById(R.id.tv_sunset_time)
        tvSunsetSub = v.findViewById(R.id.tv_sunset_sub)
        ivHeadlight = v.findViewById(R.id.iv_headlight)
        altitude.bind(v.findViewById(R.id.tv_altitude), v.findViewById(R.id.tv_altitude_unit), v.findViewById(R.id.altitude_spark))
    }

    override fun onUnbind() {
        tvSunsetTime = null
        tvSunsetSub = null
        ivHeadlight = null
        altitude.unbind()
    }

    override fun onLocation(loc: Location, precise: Boolean) {
        // Feeds the app-scoped store; it decides what actually lands in the history.
        AltitudeTracker.onLocation(loc)

        lastLat = loc.latitude
        lastLon = loc.longitude
        haveLocation = true
        // Recompute today's sunset + sunrise for the current position (cheap; the render loop ticks).
        sunsetMillis = SunTimes.sunset(lastLat, lastLon, Calendar.getInstance())
        sunriseMillis = SunTimes.sunrise(lastLat, lastLon, Calendar.getInstance())
    }

    override fun render(t: RideTelemetry) {
        altitude.render(t.frameDtSec, t.speedKmh, t.imperial, t.demo)

        val tvTime = tvSunsetTime ?: return
        val tvSub = tvSunsetSub ?: return
        val headlight = ivHeadlight ?: return
        val ctx = tvTime.context

        val sunsetCol = ctx.themeColor(R.attr.cx_sunset)
        val neutralCol = ctx.themeColor(R.attr.cx_on_surface)

        if (!haveLocation) {
            tvTime.text = ctx.getString(R.string.ride_no_signal)
            tvSub.text = ctx.getString(R.string.sunset_waiting)
            tvTime.setTextColor(neutralCol)
            tvSub.setTextColor(sunsetCol)
            headlight.visibility = View.GONE
            return
        }
        val ss = sunsetMillis
        if (ss == null) { // polar day/night: no sunset today
            tvTime.text = ctx.getString(R.string.ride_no_signal)
            tvSub.text = ctx.getString(R.string.sunset_none)
            tvTime.setTextColor(neutralCol)
            tvSub.setTextColor(sunsetCol)
            headlight.visibility = View.GONE
            return
        }

        if (ss != sunsetTextKey || t.clock24h != sunsetText24) {
            sunsetTextKey = ss
            sunsetText24 = t.clock24h
            sunsetText = ClockText.format(ss, t.clock24h)
        }
        tvTime.text = sunsetText
        val now = t.nowMillis
        val diffMin = ((ss - now) / 60000L).toInt()
        // Daytime = between today's sunrise and today's sunset (sun is up). Everything else is night,
        // so the "ride safe" message stays up from sunset all the way to the next sunrise - instead of
        // flipping back to a countdown right after midnight. Falls back to the old rule at the poles.
        val sr = sunriseMillis
        val daytime = if (sr != null) now >= sr && now < ss else now < ss
        if (daytime) {
            // before sunset - sunset icon alone; the time turns warm ~1h out
            val h = diffMin / 60; val m = diffMin % 60
            tvSub.text = if (h > 0) ctx.getString(R.string.sunset_remaining_hm, h, m)
                         else ctx.getString(R.string.sunset_remaining_m, m)
            // Until ~1h out both the time and the countdown stay neutral; then both turn warm.
            val col = if (diffMin <= 60) sunsetCol else neutralCol
            tvTime.setTextColor(col)
            tvSub.setTextColor(col)
            headlight.visibility = View.GONE
        } else {
            // after sunset (until sunrise) - the rider knows it is dark; just a safety message,
            // and a green "headlights on" icon joins the sunset icon.
            tvSub.text = ctx.getString(R.string.sunset_night_msg)
            tvTime.setTextColor(sunsetCol)
            tvSub.setTextColor(sunsetCol)
            headlight.visibility = View.VISIBLE
        }
    }

    companion object {
        const val ID = "sunset"
    }
}
