package com.andrerinas.headunitrevived.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings as SystemSettings
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.lifecycle.MutableLiveData
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.contract.LocationUpdateIntent
import java.util.Calendar

class AppThemeManager(
    private val context: Context,
    private val settings: Settings
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
    private var nightModeCalculator = NightMode(settings, false)

    private var lastEmittedNight: Boolean? = null
    private var currentLux: Float = -1f
    private var currentBrightness: Int = -1
    private var isFirstSensorReading = true
    private var isSensorRegistered = false
    private var isObserverRegistered = false
    private var isCarSignalObserverRegistered = false

    private val handler = Handler(Looper.getMainLooper())

    // Automatic (Sensor): brightness-aware thresholds + hold time, see AmbientLightDecider. The re-check
    // runnable covers readings that stop changing (an on-change sensor in a steady tunnel).
    private val lightDecider = AmbientLightDecider()
    private val lightCheckRunnable = Runnable { evaluateLight() }

    private var pendingValue: Boolean? = null
    private val debounceRunnable = Runnable {
        pendingValue?.let { isNight ->
            if (lastEmittedNight != isNight) {
                lastEmittedNight = isNight
                applyNightMode(isNight)
            }
        }
    }

    private val brightnessObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            update()
        }
    }

    // Car ILL+ is a binary signal already debounced by the car hardware, so emit
    // immediately instead of going through the 2s sensor-noise debounce.
    private val carSignalObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            update(debounce = false)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == LocationUpdateIntent.action) {
                val oldLux = currentLux
                val oldBright = currentBrightness
                nightModeCalculator = NightMode(settings, true)
                nightModeCalculator.currentLux = oldLux
                nightModeCalculator.currentBrightness = oldBright
            }
            update()
        }
    }

    fun start() {
        AppLog.d("AppThemeManager: Starting with mode=${settings.appTheme}, luxThreshold=${settings.appThemeThresholdLux}, brightnessThreshold=${settings.appThemeThresholdBrightness}")
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(LocationUpdateIntent.action)
        }

        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        refreshListeners()

        lastEmittedNight = null
        lightDecider.reset()
        update(debounce = false)
    }

    fun stop() {
        try { context.unregisterReceiver(receiver) } catch (e: Exception) {}
        if (isSensorRegistered) {
            sensorManager.unregisterListener(this)
            isSensorRegistered = false
        }
        if (isObserverRegistered) {
            context.contentResolver.unregisterContentObserver(brightnessObserver)
            isObserverRegistered = false
        }
        if (isCarSignalObserverRegistered) {
            context.contentResolver.unregisterContentObserver(carSignalObserver)
            isCarSignalObserverRegistered = false
        }
        handler.removeCallbacks(debounceRunnable)
        handler.removeCallbacks(lightCheckRunnable)
    }

    private fun refreshListeners() {
        val theme = settings.appTheme

        if (theme == Settings.AppTheme.LIGHT_SENSOR) {
            if (!isSensorRegistered && lightSensor != null) {
                sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
                isSensorRegistered = true
            }
        } else {
            if (isSensorRegistered) {
                sensorManager.unregisterListener(this)
                isSensorRegistered = false
            }
        }

        if (theme == Settings.AppTheme.SCREEN_BRIGHTNESS) {
            if (!isObserverRegistered) {
                context.contentResolver.registerContentObserver(
                    SystemSettings.System.getUriFor(SystemSettings.System.SCREEN_BRIGHTNESS),
                    false, brightnessObserver
                )
                if (Build.VERSION.SDK_INT >= 28) {
                    context.contentResolver.registerContentObserver(
                        SystemSettings.System.getUriFor("screen_brightness_float"),
                        false, brightnessObserver
                    )
                }
                isObserverRegistered = true
            }
        } else {
            if (isObserverRegistered) {
                context.contentResolver.unregisterContentObserver(brightnessObserver)
                isObserverRegistered = false
            }
        }

        if (theme == Settings.AppTheme.CAR_SIGNAL) {
            if (!isCarSignalObserverRegistered) {
                context.contentResolver.registerContentObserver(
                    SystemSettings.System.getUriFor("car_mode"),
                    false, carSignalObserver
                )
                isCarSignalObserverRegistered = true
            }
        } else {
            if (isCarSignalObserverRegistered) {
                context.contentResolver.unregisterContentObserver(carSignalObserver)
                isCarSignalObserverRegistered = false
            }
        }
    }

    private fun update(debounce: Boolean = true) {
        var isNight = false
        val thresholdBrightness = settings.appThemeThresholdBrightness

        when (settings.appTheme) {
            Settings.AppTheme.LIGHT_SENSOR -> {
                if (lightSensor != null) {
                    // Decided and applied on its own schedule (hold time), not the 2 s debounce.
                    evaluateLight()
                    return
                }
                // No light sensor on this device: behave like Sunrise/Sunset instead of
                // never switching.
                nightModeCalculator = NightMode(settings, true)
                isNight = nightModeCalculator.isSunriseSunsetNight
            }
            Settings.AppTheme.SCREEN_BRIGHTNESS -> {
                currentBrightness = readBrightness()
                if (currentBrightness >= 0) {
                    val hyst = 10
                    val currentIsNight = lastEmittedNight ?: false
                    isNight = if (currentIsNight) {
                        currentBrightness < (thresholdBrightness + hyst)
                    } else {
                        currentBrightness < thresholdBrightness
                    }
                    AppLog.d("AppThemeManager: SCREEN_BRIGHTNESS brightness=$currentBrightness threshold=$thresholdBrightness isNight=$isNight")
                }
            }
            Settings.AppTheme.CAR_SIGNAL -> {
                val carMode = try {
                    SystemSettings.System.getInt(context.contentResolver, "car_mode")
                } catch (_: Exception) { -1 }
                if (carMode >= 0) {
                    isNight = carMode != 0
                    AppLog.d("AppThemeManager: CAR_SIGNAL car_mode=$carMode isNight=$isNight")
                } else {
                    AppLog.w("AppThemeManager: CAR_SIGNAL key 'car_mode' not present; treating as day")
                    isNight = lastEmittedNight ?: false
                }
            }
            Settings.AppTheme.AUTO_SUNRISE -> {
                nightModeCalculator = NightMode(settings, true)
                // Decoupled from settings.nightMode so the app theme can use sunrise/sunset
                // even when the Android Auto night-mode is set to DAY/NIGHT/CAR_SIGNAL/etc.
                isNight = nightModeCalculator.isSunriseSunsetNight
                AppLog.d("AppThemeManager: AUTO_SUNRISE isNight=$isNight")
            }
            Settings.AppTheme.MANUAL_TIME -> {
                val now = Calendar.getInstance()
                val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                val start = settings.appThemeManualStart
                val end = settings.appThemeManualEnd
                isNight = if (start <= end) {
                    currentMinutes in start..end
                } else {
                    currentMinutes >= start || currentMinutes <= end
                }
                AppLog.d("AppThemeManager: MANUAL_TIME currentMinutes=$currentMinutes start=$start end=$end isNight=$isNight")
            }
            else -> return
        }

        if (debounce) {
            if (pendingValue != isNight) {
                pendingValue = isNight
                handler.removeCallbacks(debounceRunnable)
                handler.postDelayed(debounceRunnable, 2000)
            }
        } else {
            handler.removeCallbacks(debounceRunnable)
            if (lastEmittedNight != isNight) {
                lastEmittedNight = isNight
                applyNightMode(isNight)
            }
        }
    }

    private fun evaluateLight() {
        handler.removeCallbacks(lightCheckRunnable)
        if (currentLux < 0) return
        val now = SystemClock.elapsedRealtime()
        currentBrightness = readBrightness()
        nightModeCalculator.currentBrightness = currentBrightness
        val changed = lightDecider.evaluate(currentLux, now, currentBrightness)
        if (changed != null) {
            AppLog.i("THEME: app theme -> ${if (changed) "dark" else "light"} (sensor, lux=$currentLux, brightness=$currentBrightness)")
        }
        val decided = changed ?: lightDecider.isNight
        if (decided != null && lastEmittedNight != decided) {
            lastEmittedNight = decided
            applyNightMode(decided)
        }
        lightDecider.msUntilDecision(now)?.let { handler.postDelayed(lightCheckRunnable, it + 50) }
    }

    private fun applyNightMode(isNight: Boolean) {
        val mode = if (isNight) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        AppLog.d("AppThemeManager: Setting night mode to ${if (isNight) "NIGHT" else "DAY"}")
        AppCompatDelegate.setDefaultNightMode(mode)
        signalThemeChange()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_LIGHT) {
            val newLux = event.values[0]
            if (kotlin.math.abs(newLux - currentLux) >= 1.0f || isFirstSensorReading) {
                currentLux = newLux
                nightModeCalculator.currentLux = currentLux
                if (isFirstSensorReading) {
                    isFirstSensorReading = false
                    update(debounce = false)
                } else {
                    update()
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun readBrightness(): Int {
        // On API 28+ (Android 9+) the brightness slider primarily writes to
        // `screen_brightness_float` (0.0..1.0). The legacy integer SCREEN_BRIGHTNESS
        // may be stale, missing (when slider hits 0), or driven by auto-brightness,
        // which on some Android 10 ROMs makes it diverge from the slider. Prefer the
        // float when available and fall back to the integer otherwise.
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                val f = SystemSettings.System.getFloat(
                    context.contentResolver, "screen_brightness_float"
                )
                if (!f.isNaN()) {
                    return (f * 255f).toInt().coerceIn(0, 255)
                }
            } catch (_: Exception) { /* fall through to integer */ }
        }
        return try {
            SystemSettings.System.getInt(
                context.contentResolver, SystemSettings.System.SCREEN_BRIGHTNESS
            ).coerceIn(0, 255)
        } catch (_: Exception) { -1 }
    }

    fun getCurrentLux(): Float = currentLux
    fun getCurrentBrightness(): Int = currentBrightness

    companion object {
        val themeVersion = MutableLiveData<Int>()
        private var versionCounter = 0

        /**
         * Order of the Dark Mode Settings pickers, decoupled from the enum ordinals.
         *
         * The pickers used to pass the raw string-array to setSingleChoiceItems and read the
         * answer back as an ordinal, which only works while the menu is the whole enum in
         * declaration order. These lists are the menu; the enum stays whatever it is.
         *
         * Modes not listed here are still valid stored values and still work — they are just no
         * longer offered (Extreme Dark, Manual Time, Light Sensor, Screen Brightness, Car ILL+).
         * A stored value outside the list makes indexOf return -1, which leaves the dialog with
         * nothing selected instead of silently rewriting the user's setting.
         *
         * Android Auto has no System mode, so its menu is one shorter by design.
         */
        val APP_THEME_MENU = listOf(
            Settings.AppTheme.AUTOMATIC,     // Automatic (System)
            Settings.AppTheme.AUTO_SUNRISE,  // Automatic (Sunrise/Sunset)
            Settings.AppTheme.LIGHT_SENSOR,  // Automatic (Sensor), v1.3.59 — fixed thresholds
            Settings.AppTheme.CLEAR,         // Light
            Settings.AppTheme.DARK,
        )

        /** Same order as [APP_THEME_MENU] since v1.3.61, when System came to Android Auto too. */
        val NIGHT_MODE_MENU = listOf(
            Settings.NightMode.SYSTEM,       // Automatic (System), v1.3.61
            Settings.NightMode.AUTO,         // Automatic (Sunrise/Sunset)
            Settings.NightMode.LIGHT_SENSOR, // Automatic (Sensor), v1.3.59 — fixed thresholds
            Settings.NightMode.DAY,          // Light
            Settings.NightMode.NIGHT,        // Dark
        )

        /** The app-theme modes the status-bar button treats as its "Auto" stop. */
        fun isAutoTheme(theme: Settings.AppTheme): Boolean =
            theme == Settings.AppTheme.AUTOMATIC ||
                theme == Settings.AppTheme.AUTO_SUNRISE ||
                theme == Settings.AppTheme.LIGHT_SENSOR

        /**
         * Applies whatever [Settings.appTheme] now says: a pinned mode directly, an automatic
         * one through a fresh app-scoped manager. Shared by the Dark Mode screen and both
         * copies of the status-bar button.
         */
        fun applyConfiguredTheme(context: Context, settings: Settings) {
            com.andrerinas.headunitrevived.App.appThemeManager?.stop()
            com.andrerinas.headunitrevived.App.appThemeManager = null
            if (isStaticMode(settings.appTheme)) {
                applyStaticTheme(settings)
            } else {
                val manager = AppThemeManager(context.applicationContext, settings)
                com.andrerinas.headunitrevived.App.appThemeManager = manager
                manager.start()
            }
            signalThemeChange()
        }

        /**
         * Label for a mode, safe against short translations.
         *
         * The translated arrays are not all the same length as the base one — values-tr and
         * values-de stop before the Car ILL+ entry — so indexing them by the enum value threw
         * ArrayIndexOutOfBounds for anyone on that mode in those languages.
         */
        fun appThemeLabel(res: android.content.res.Resources, theme: Settings.AppTheme): String =
            res.getStringArray(R.array.app_theme).getOrNull(theme.value) ?: theme.name

        fun nightModeLabel(res: android.content.res.Resources, mode: Settings.NightMode): String =
            // SYSTEM is newer than the night_mode arrays (whose translations are of uneven length),
            // so it borrows the app theme's own "Automatic (System)" label, translated everywhere.
            if (mode == Settings.NightMode.SYSTEM) appThemeLabel(res, Settings.AppTheme.AUTOMATIC)
            else res.getStringArray(R.array.night_mode).getOrNull(mode.value) ?: mode.name

        private fun signalThemeChange() {
            versionCounter++
            themeVersion.value = versionCounter
        }

        fun signalVisualChange() {
            signalThemeChange()
        }

        fun applyStaticTheme(settings: Settings) {
            val mode = when (settings.appTheme) {
                Settings.AppTheme.AUTOMATIC -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                Settings.AppTheme.CLEAR -> AppCompatDelegate.MODE_NIGHT_NO
                Settings.AppTheme.DARK, Settings.AppTheme.EXTREME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> return
            }
            AppCompatDelegate.setDefaultNightMode(mode)
            signalThemeChange()
        }

        /**
         * Next stop for the status-bar theme button (v1.3.59): Light -> Dark -> Auto -> Light,
         * where Auto is the automatic mode last picked in Dark Mode Settings ([autoChoice]:
         * System, Sunrise/Sunset or Sensor).
         *
         * The off-menu modes (manual time, brightness, car signal) join the cycle on the side
         * the user can actually see change, which is what the button always did.
         */
        fun nextToggleTheme(
            current: Settings.AppTheme,
            isNightNow: Boolean,
            autoChoice: Settings.AppTheme
        ): Settings.AppTheme {
            val auto = if (isAutoTheme(autoChoice)) autoChoice else Settings.AppTheme.AUTOMATIC
            return when {
                current == Settings.AppTheme.CLEAR -> Settings.AppTheme.DARK
                current == Settings.AppTheme.DARK || current == Settings.AppTheme.EXTREME_DARK -> auto
                isAutoTheme(current) -> Settings.AppTheme.CLEAR
                else -> if (isNightNow) Settings.AppTheme.CLEAR else Settings.AppTheme.DARK
            }
        }

        /**
         * Icon for the status-bar theme button. Reads the configured theme, not the resolved
         * night mode, so an automatic mode stays distinguishable from a pinned DARK. The modes
         * outside the cycle fall back to whatever is on screen right now.
         */
        fun toggleIconRes(theme: Settings.AppTheme, isNightNow: Boolean): Int = when {
            isAutoTheme(theme) -> R.drawable.ic_m3_auto
            theme == Settings.AppTheme.CLEAR -> R.drawable.ic_m3_light
            theme == Settings.AppTheme.DARK -> R.drawable.ic_m3_dark
            else -> if (isNightNow) R.drawable.ic_m3_dark else R.drawable.ic_m3_light
        }

        fun isStaticMode(theme: Settings.AppTheme): Boolean {
            return theme == Settings.AppTheme.AUTOMATIC ||
                    theme == Settings.AppTheme.CLEAR ||
                    theme == Settings.AppTheme.DARK ||
                    theme == Settings.AppTheme.EXTREME_DARK
        }
    }
}
