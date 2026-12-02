package com.andrerinas.headunitrevived.update

import android.content.Context
import android.os.SystemClock
import com.andrerinas.headunitrevived.BuildConfig
import com.andrerinas.headunitrevived.utils.AppLog
import com.ceonix.licensing.NetworkWatch
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Finds out whether Google Play has a newer version, so the rider can be told about it.
 *
 * Head units are offline nearly all the time and Play's own auto-update rarely gets its chance. So
 * the question is asked when it can be answered: while [com.andrerinas.headunitrevived.main.MainActivity]
 * is in front and the device has internet. It goes to the Play Store app on the device through
 * Google's in-app updates library; only the detection is used, the prompt is ours.
 *
 * Deliberately cheap: one answer per app run, no timer, no service, nothing stored. Offline it costs
 * one passive network callback, and that only while the activity is in front.
 *
 * Main thread only. Every decision is logged with the `UPDATE:` prefix.
 */
object UpdateChecker {
    /** In launcher mode the process lives for weeks, so a run also ends by itself after a day. */
    private const val RUN_MAX_MS = 24 * 60 * 60 * 1000L

    /** A failed question is not repeated sooner than this, and never on a timer. */
    private const val RETRY_MS = 10 * 60 * 1000L

    private var watch: NetworkWatch? = null
    private var onReady: (() -> Unit)? = null

    private var run = 0
    private var runStartedAt = SystemClock.elapsedRealtime()
    private var answered = false
    private var asking = false
    private var lastFailureAt = 0L
    private var available = false
    private var shown = false

    /** A newer version is known and this run has not mentioned it yet. */
    val isPending: Boolean get() = available && !shown

    /** The app was opened afresh: ask again, and prompt again even if the last run skipped it. */
    fun newRun() {
        run++
        runStartedAt = SystemClock.elapsedRealtime()
        answered = false
        asking = false
        lastFailureAt = 0L
        available = false
        shown = false
    }

    /** The main screen is in front. [onReady] runs if a newer version is found meanwhile. */
    fun resume(context: Context, onReady: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        if (now - runStartedAt > RUN_MAX_MS) newRun()
        this.onReady = onReady
        if (answered || asking) return
        if (lastFailureAt != 0L && now - lastFailureAt < RETRY_MS) return

        val app = context.applicationContext
        val w = watch ?: NetworkWatch(app, validatedOnly = true).also { watch = it }
        if (w.hasInternet()) ask(app) else w.awaitInternet { ask(app) }
    }

    fun pause() {
        onReady = null
        watch?.cancel()
    }

    /** The prompt is on screen: whatever the rider answers, it stays quiet for this run. */
    fun markShown() {
        shown = true
    }

    private fun ask(app: Context) {
        if (answered || asking) return
        asking = true
        val askedIn = run
        try {
            AppUpdateManagerFactory.create(app).appUpdateInfo
                .addOnSuccessListener { info ->
                    // An answer to a run that is over; the new one asks for itself.
                    if (askedIn != run) return@addOnSuccessListener
                    asking = false
                    answered = true
                    available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        info.availableVersionCode() > BuildConfig.VERSION_CODE
                    AppLog.i(
                        "UPDATE: Play answered availability=${info.updateAvailability()} " +
                            "version=${info.availableVersionCode()} (ours ${BuildConfig.VERSION_CODE})"
                    )
                    if (isPending) onReady?.invoke()
                }
                .addOnFailureListener { if (askedIn == run) failed(it) }
        } catch (e: Exception) {
            // No usable Play Store on this device.
            failed(e)
        }
    }

    private fun failed(e: Exception) {
        asking = false
        lastFailureAt = SystemClock.elapsedRealtime()
        AppLog.w("UPDATE: Play could not be asked: ${e.message}")
    }
}
