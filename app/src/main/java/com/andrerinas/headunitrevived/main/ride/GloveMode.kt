package com.andrerinas.headunitrevived.main.ride

import android.view.View
import android.widget.LinearLayout
import com.andrerinas.headunitrevived.R

/**
 * Glove mode: larger buttons in the Ride screen's bottom row, in every interface style.
 *
 * The buttons grow around their own centres and the row grows into the space below it, so the cards
 * do not move at all (see the note in values/dimens_bar.xml). Works on the shared ids and sizes only,
 * so a new style needs nothing for it.
 */
class GloveMode(root: View) {

    private class Button(val view: View) {
        val lp = view.layoutParams as LinearLayout.LayoutParams
        val width = lp.width
        val height = lp.height
        val margin = lp.marginStart
        val padding = view.paddingTop
    }

    private val row: View = root.findViewById(R.id.quick_row)
    private val rowLp = row.layoutParams as LinearLayout.LayoutParams
    private val rowTop = rowLp.topMargin
    private val rowBottom = rowLp.bottomMargin
    private val buttons = BUTTON_IDS.map { Button(root.findViewById(it)) }
    private var on = false

    fun set(enabled: Boolean) {
        if (enabled == on) return
        on = enabled
        val res = row.resources
        val size = res.getDimensionPixelSize(R.dimen.bar_nav_glove)
        val pad = res.getDimensionPixelSize(R.dimen.bar_nav_glove_pad)
        val gap = res.getDimensionPixelSize(R.dimen.bar_nav_glove_gap)

        rowLp.topMargin = if (enabled) gap else rowTop
        // Whatever is left of the row's height, so rounding cannot move the cards by a pixel either.
        rowLp.bottomMargin = if (enabled) rowTop + buttons[0].height + rowBottom - gap - size else rowBottom
        row.layoutParams = rowLp

        for (b in buttons) {
            // A style with wide buttons keeps their width; round and square ones stay round and square.
            val width = if (enabled) maxOf(b.width, size) else b.width
            val margin = b.margin - (width - b.width) / 2
            val padding = if (enabled) pad else b.padding
            b.lp.width = width
            b.lp.height = if (enabled) size else b.height
            b.lp.marginStart = margin
            b.lp.marginEnd = margin
            b.view.layoutParams = b.lp
            b.view.setPadding(padding, padding, padding, padding)
        }
    }

    private companion object {
        val BUTTON_IDS = intArrayOf(
            R.id.quick_home, R.id.quick_android_auto, R.id.quick_apps, R.id.quick_settings
        ).toList()
    }
}
