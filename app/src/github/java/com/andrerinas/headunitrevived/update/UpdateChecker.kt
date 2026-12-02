package com.andrerinas.headunitrevived.update

import android.content.Context

/**
 * GitHub (sideload / self-built) counterpart of the Play flavour's UpdateChecker. Google Play cannot
 * update this build, so there is nothing to ask and the prompt never appears.
 */
object UpdateChecker {
    val isPending: Boolean get() = false

    fun newRun() {
        // Nothing to check.
    }

    fun resume(context: Context, onReady: () -> Unit) {
        // Nothing to check.
    }

    fun pause() {
        // Nothing to check.
    }

    fun markShown() {
        // Nothing to check.
    }
}
