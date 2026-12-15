package com.andrerinas.headunitrevived.main

import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.connection.BssidAutoDetect
import com.andrerinas.headunitrevived.utils.QrCodeGenerator
import com.andrerinas.headunitrevived.utils.Settings

/**
 * The "set up with your phone" card: a QR code for CEONIX Setup on Google Play plus three steps.
 *
 * Shown in two places that must never drift apart — the first-run [SetupGuideDialog] and the top of
 * Settings › Connection › Wi-Fi Setup — so both inflate `layout_setup_guide_content` and fill it
 * through [bind].
 */
object SetupGuide {

    /** Play listing of the phone-side helper. The QR leads here. */
    const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.ceonix.setup"

    /** Skips after which the first-run card stops for good. "Remind me later" does not count. */
    const val MAX_SKIPS = 3

    /**
     * Android 10+ hides our own Wi-Fi Direct address; below that it is read automatically and the
     * helper is not needed at all.
     */
    private const val MIN_SDK_NEEDING_HELPER = 29

    private var cachedQr: Bitmap? = null

    fun isBssidMissing(settings: Settings): Boolean {
        val bssid = settings.staticBSSID
        return bssid.isNullOrEmpty() || bssid == "0"
    }

    /**
     * Whether the first-run card should be offered at all, ignoring where the rider is.
     *
     * Since 1.4.4 only on a device where both ways to the address came up empty: no Static BSSID,
     * and the IPv6 read ([BssidAutoDetect]) gave nothing for a group that was actually up. Where
     * that read works Android Auto sets itself up, and while no group has come up yet the answer is
     * not known, so the card waits ([MainActivity] brings it up once the read fails).
     */
    fun shouldOffer(settings: Settings): Boolean =
        Build.VERSION.SDK_INT >= MIN_SDK_NEEDING_HELPER &&
            isBssidMissing(settings) &&
            BssidAutoDetect.current(settings) == BssidAutoDetect.FAILED &&
            settings.setupGuideSkipCount < MAX_SKIPS

    /** Fills a `layout_setup_guide_content` view. */
    fun bind(root: View) {
        val context = root.context
        val appName = context.getString(R.string.setup_app_name)
        root.findViewById<TextView>(R.id.setup_guide_step_2).text =
            context.getString(R.string.setup_guide_step_2, appName)
        root.findViewById<TextView>(R.id.setup_guide_step_3).text =
            context.getString(R.string.setup_guide_step_3, appName)

        val qrView = root.findViewById<ImageView>(R.id.setup_guide_qr)
        qrView.contentDescription = context.getString(R.string.setup_guide_qr_desc, appName)
        // Rendered at the exact pixel size the view is laid out at, so the modules stay sharp
        // instead of being smeared by a resample — a blurry code is what a phone camera fails on.
        val size = context.resources.getDimensionPixelSize(R.dimen.setup_guide_qr_size)
        val qr = cachedQr?.takeIf { it.width == size } ?: QrCodeGenerator.generateQrCode(PLAY_URL, size)
        cachedQr = qr
        qrView.setImageBitmap(qr)
    }
}
