package com.andrerinas.headunitrevived.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Our own listing on Google Play. */
object PlayStore {
    /** The listing's id, not `packageName`: the sideload build carries a ".dev" suffix. */
    private const val LISTING_ID = "com.ceonix.headunit"

    /** Opens the listing in the Play Store app, or in a browser where there is none. */
    fun openListing(context: Context): Boolean =
        open(context, "market://details?id=$LISTING_ID") ||
            open(context, "https://play.google.com/store/apps/details?id=$LISTING_ID")

    private fun open(context: Context, uri: String): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
