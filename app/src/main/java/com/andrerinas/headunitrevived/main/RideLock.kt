package com.andrerinas.headunitrevived.main

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.andrerinas.headunitrevived.App
import com.andrerinas.headunitrevived.aap.AapProjectionActivity
import com.andrerinas.headunitrevived.location.GpsFixMonitor
import com.andrerinas.headunitrevived.utils.AppLog

/**
 * Screen lock while moving: touches on our screens (Android Auto included) are swallowed, so a rider's
 * stray touch or a rain drop does nothing. The picture keeps running; only touch is locked.
 *
 * Works like a phone's screen timeout, but only during a ride:
 *  - a ride starts once GPS reads [START_KMH] on two fixes in a row;
 *  - after the chosen time without a touch the screen locks. Rain counts as touching, which would
 *    push that moment away forever, so it locks after [MAX_DELAY_FACTOR] times the delay regardless;
 *  - standing still for [STOP_MS] ends the ride and unlocks; so does [NO_FIX_MS] without any fix.
 *    Slowing down, or losing GPS in a tunnel, changes nothing.
 *  - unlocking by hand ([RideLockOverlay]) starts the same countdown over.
 *
 * No GPS listener of its own ([GpsFixMonitor] already runs while any of our screens is up) and no
 * polling: one delayed callback, and nothing at all while the setting is off.
 *
 * Main thread only. Every decision is logged with the `LOCK:` prefix.
 */
object RideLock {
    const val START_KMH = 25f
    private const val STOP_KMH = 5f
    private const val FIXES_TO_START = 2
    private const val STOP_MS = 60_000L
    private const val NO_FIX_MS = 5 * 60_000L
    private const val MAX_DELAY_FACTOR = 3

    /** Coming back from another app counts as a touch; switching between our own screens does not. */
    private const val AWAY_MS = 3_000L

    private const val DEMO_KMH = 40f
    private const val DEMO_TICK_MS = 5_000L

    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { evaluate() }

    private var delayMs = 0L
    private var riding = false
    private var fastFixes = 0
    private var lastFixAt = 0L
    private var stoppedSince = 0L
    private var countingSince = 0L
    private var lastTouchAt = 0L

    private var activity: Activity? = null
    private var awaySince = 0L
    private var overlay: RideLockOverlay? = null

    var isLocked = false
        private set

    /** Debug builds only: pretends the bike is moving. Held in memory, never stored. */
    var demo = false
        set(value) {
            if (field == value) return
            field = value
            AppLog.i("LOCK: demo $value")
            handler.removeCallbacks(demoTick)
            if (value) {
                demoTick.run()
                handleSpeed(DEMO_KMH)
            } else {
                handleSpeed(0f)
            }
        }

    private val demoTick = object : Runnable {
        override fun run() {
            handleSpeed(DEMO_KMH)
            handler.postDelayed(this, DEMO_TICK_MS)
        }
    }

    /** Once per process, after the user storage is readable. */
    fun init(context: Context) {
        GpsFixMonitor.onSpeedKmh = { if (!demo) handleSpeed(it) }
        onSettingChanged(context)
    }

    fun onSettingChanged(context: Context) {
        val delay = App.provide(context).settings.rideLockSeconds * 1000L
        if (delay == delayMs) return
        delayMs = delay
        AppLog.i("LOCK: delay ${delay / 1000}s")
        if (delay == 0L) endRide("switched off") else evaluate()
    }

    /** A touch that reached one of our screens. Reported, never altered. */
    fun onUserTouch() {
        if (delayMs == 0L) return
        lastTouchAt = now()
    }

    fun unlockByHand() {
        if (!isLocked) return
        AppLog.i("LOCK: unlocked by the rider")
        restartCountdown()
        setLocked(false)
        evaluate()
    }

    fun onActivityResumed(resumed: Activity) {
        if (!isOurs(resumed)) return
        val away = activity == null && awaySince != 0L && now() - awaySince > AWAY_MS
        activity = resumed
        if (delayMs == 0L) return
        if (away) lastTouchAt = now()
        evaluate()
        // Posted: the activity's own window must exist before ours goes on top of it.
        if (isLocked) resumed.window.decorView.post { attachOverlay() }
    }

    fun onActivityPaused(paused: Activity) {
        if (activity !== paused) return
        detachOverlay()
        activity = null
        awaySince = now()
        handler.removeCallbacks(tick)
    }

    private fun isOurs(a: Activity) =
        a is MainActivity || a is SettingsActivity || a is AapProjectionActivity

    private fun handleSpeed(kmh: Float) {
        if (delayMs == 0L) return
        val now = now()
        lastFixAt = now
        if (!riding) {
            fastFixes = if (kmh >= START_KMH) fastFixes + 1 else 0
            if (fastFixes >= FIXES_TO_START) {
                riding = true
                stoppedSince = 0L
                restartCountdown()
                AppLog.i("LOCK: ride started")
            }
        } else if (kmh >= STOP_KMH) {
            stoppedSince = 0L
        } else if (stoppedSince == 0L) {
            stoppedSince = now
        }
        evaluate()
    }

    private fun restartCountdown() {
        countingSince = now()
    }

    /** Applies whatever is due and schedules the next thing that will be. */
    private fun evaluate() {
        handler.removeCallbacks(tick)
        if (delayMs == 0L || !riding) return
        val now = now()

        val stopDue = if (stoppedSince != 0L) stoppedSince + STOP_MS else Long.MAX_VALUE
        val noFixDue = lastFixAt + NO_FIX_MS
        if (now >= stopDue) return endRide("standing still")
        if (now >= noFixDue) return endRide("no GPS fix")

        var next = minOf(stopDue, noFixDue)
        // Nothing of ours in front: nothing to lock, and the next resume evaluates again.
        if (!isLocked && activity != null) {
            val lockDue = minOf(
                maxOf(countingSince, lastTouchAt) + delayMs,
                countingSince + delayMs * MAX_DELAY_FACTOR
            )
            if (now >= lockDue) {
                AppLog.i("LOCK: locked")
                setLocked(true)
            } else {
                next = minOf(next, lockDue)
            }
        }
        handler.postDelayed(tick, next - now)
    }

    private fun endRide(reason: String) {
        handler.removeCallbacks(tick)
        if (riding) AppLog.i("LOCK: ride ended ($reason)")
        riding = false
        fastFixes = 0
        stoppedSince = 0L
        setLocked(false)
    }

    private fun setLocked(locked: Boolean) {
        if (isLocked == locked) return
        isLocked = locked
        if (locked) attachOverlay() else detachOverlay()
    }

    private fun attachOverlay() {
        val a = activity ?: return
        if (!isLocked || overlay != null || a.isFinishing) return
        overlay = RideLockOverlay.attach(a)
    }

    private fun detachOverlay() {
        overlay?.detach()
        overlay = null
    }

    private fun now() = SystemClock.elapsedRealtime()
}
