package com.andrerinas.headunitrevived.utils

/**
 * Day / night decision for the "Automatic (Sensor)" modes (v1.3.59), shared by the app theme
 * ([AppThemeManager]) and the Android Auto night mode ([NightModeManager]).
 *
 * The rider is not asked for lux values; the thresholds follow the screen brightness (v1.5.8):
 *
 * - Night once the light stays below [darkBelowLux] for [HOLD_MS]: dusk, or the inside of a
 *   lit road tunnel.
 * - Day once it stays above [lightAboveLux] for [HOLD_MS]: daylight, a tunnel exit, a room with
 *   the curtains open.
 *
 * Why the brightness: on the Mi 9T the sensor (ams TCS3701) sits behind the OLED, so the screen
 * lights it. Measured in a dark room at brightness 255: 260-400 lux with the light theme on
 * screen, 0-8 lux with the dark one. The night threshold has to clear that leak, or a white
 * screen never leaves light mode. Fixed thresholds high enough for it (600 / 1000, v1.3.60) kept
 * a sunlit room dark: the Mi A3 reads 380-640 lux there, at brightness 99-119. The leak should
 * shrink with the brightness, so the thresholds do too.
 *
 * The day threshold is always above the night one at the same brightness. Without that, a device
 * whose sensor does not see the screen would flip back and forth in steady light.
 *
 * The hold time keeps street lights, oncoming headlights and short shade (a bridge, a tree line)
 * from flipping the screen.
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
     * decides at once), otherwise null. [brightness] is the screen brightness, 0..255; a negative
     * value means it could not be read and counts as full.
     */
    fun evaluate(lux: Float, nowMs: Long, brightness: Int): Boolean? {
        val darkBelow = darkBelowLux(brightness)
        val lightAbove = lightAboveLux(brightness)
        val current = isNight
        if (current == null) {
            val first = lux < (darkBelow + lightAbove) / 2f
            isNight = first
            candidate = null
            return first
        }

        val wanted: Boolean? = when {
            !current && lux < darkBelow -> true
            current && lux > lightAbove -> false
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
        /** How long a reading has to stay past a threshold before the mode flips. */
        const val HOLD_MS = 3000L

        /** Night threshold with the backlight at its lowest. */
        private const val DARK_BASE_LUX = 150f

        /** Added at full brightness: 150 + 300 clears the 400 lux leak measured on the Mi 9T. */
        private const val DARK_BRIGHTNESS_LUX = 300f

        /** The day threshold never drops below this: a lamp-lit room reads 100-200 lux. */
        private const val LIGHT_MIN_LUX = 300f

        /** Smallest gap between the two thresholds. */
        private const val BAND_LUX = 50f

        /** Below this for [HOLD_MS] -> night. 150 (dimmest) to 450 lux (full brightness). */
        fun darkBelowLux(brightness: Int): Float {
            val level = if (brightness < 0) 1f else brightness.coerceAtMost(255) / 255f
            return DARK_BASE_LUX + DARK_BRIGHTNESS_LUX * level
        }

        /** Above this for [HOLD_MS] -> day. 300 to 500 lux. */
        fun lightAboveLux(brightness: Int): Float =
            maxOf(LIGHT_MIN_LUX, darkBelowLux(brightness) + BAND_LUX)
    }
}
