package com.andrerinas.headunitrevived.utils

/**
 * Day / night decision for the "Automatic (Sensor)" modes (v1.3.59), shared by the app theme
 * ([AppThemeManager]) and the Android Auto night mode ([NightModeManager]).
 *
 * The thresholds are fixed on purpose: the rider is not asked for lux values.
 *
 * - Night once the light stays below [DARK_BELOW_LUX] for [HOLD_MS]: dusk, or the inside of a
 *   lit road tunnel.
 * - Day once it stays above [LIGHT_ABOVE_LUX] for [HOLD_MS]: daylight, a tunnel exit (daylight
 *   is in the thousands of lux).
 *
 * Why so high (v1.3.60): on the Mi 9T the sensor (ams TCS3701) sits behind the OLED, so the
 * screen lights it. Measured in a dark room at brightness 255: 260-400 lux with the light theme
 * on screen, 0-8 lux with the dark one. The first thresholds (100 / 400) therefore kept a white
 * screen in light mode after the room went dark. 600 clears that leak; 1000 is still well under
 * any daylight while a dark screen adds almost nothing to it.
 * - The wide band between the two keeps street lights, oncoming headlights and short shade
 *   (a bridge, a tree line) from flipping the screen; the hold time keeps a single bright or
 *   dark moment from doing it.
 *
 * Light sensors are on-change: inside a tunnel the reading can stay put and no further events
 * arrive. The caller therefore asks [msUntilDecision] after every sample and re-evaluates when
 * that time is up, with the last reading.
 */
class AmbientLightDecider {

    /** Current decision; null until the first reading. */
    var isNight: Boolean? = null
        private set

    private var candidate: Boolean? = null
    private var candidateSinceMs = 0L

    /**
     * Feeds one reading. Returns the new decision when it changed (the first reading always
     * decides at once), otherwise null.
     */
    fun evaluate(lux: Float, nowMs: Long): Boolean? {
        val current = isNight
        if (current == null) {
            val first = lux < FIRST_READING_SPLIT_LUX
            isNight = first
            candidate = null
            return first
        }

        val wanted: Boolean? = when {
            !current && lux < DARK_BELOW_LUX -> true
            current && lux > LIGHT_ABOVE_LUX -> false
            else -> null
        }

        if (wanted == null) {
            candidate = null
            return null
        }
        if (candidate != wanted) {
            candidate = wanted
            candidateSinceMs = nowMs
        }
        if (nowMs - candidateSinceMs >= HOLD_MS) {
            isNight = wanted
            candidate = null
            return wanted
        }
        return null
    }

    /** Milliseconds until a pending change would be decided, or null when nothing is pending. */
    fun msUntilDecision(nowMs: Long): Long? {
        if (candidate == null) return null
        return (HOLD_MS - (nowMs - candidateSinceMs)).coerceAtLeast(0L)
    }

    fun reset() {
        isNight = null
        candidate = null
    }

    companion object {
        /** Below this for [HOLD_MS] -> night. */
        const val DARK_BELOW_LUX = 600f

        /** Above this for [HOLD_MS] -> day. */
        const val LIGHT_ABOVE_LUX = 1000f

        /** How long a reading has to stay past a threshold before the mode flips. */
        const val HOLD_MS = 3000L

        /** With no previous decision, readings below this start in night mode. */
        const val FIRST_READING_SPLIT_LUX = 800f
    }
}
