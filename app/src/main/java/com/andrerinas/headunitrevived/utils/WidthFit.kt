package com.andrerinas.headunitrevived.utils

import android.text.TextPaint
import android.util.TypedValue
import android.widget.TextView
import androidx.core.widget.TextViewCompat

/**
 * Keeps a big numeric readout inside its card on any screen width: when a number with this many
 * digits could be wider than the view, the text size is scaled down just enough to fit; with fewer
 * digits it goes back to the size the layout asked for. It never grows past that size.
 *
 * Meant for the speed figure of the handoff styles, whose layouts set a fixed size per screen
 * bucket (84-120 sp) that a three-digit speed can outgrow on a narrow card. TextViews that use
 * the platform's autosizing (Material, Instrument) are left alone - setting a size would switch
 * their autosizing off.
 *
 * The size is decided by the widest digit repeated, not by the digits on screen: the faces are not
 * guaranteed to be tabular, so "111" fitting says nothing about "188". It also keeps the figure
 * steady - it changes size only when the digit count changes, never from one speed to the next.
 *
 * Cheap enough to call every frame: it only measures when the text length or the view width has
 * changed since the last call.
 */
class WidthFit(private val tv: TextView) {

    private val autosized = TextViewCompat.getAutoSizeTextType(tv) != TextViewCompat.AUTO_SIZE_TEXT_TYPE_NONE
    private val baseSize = tv.textSize
    private val paint = TextPaint()
    private var lastLength = -1
    private var lastWidth = -1

    fun apply() {
        if (autosized) return
        val length = tv.text?.length ?: return
        val width = tv.width - tv.compoundPaddingLeft - tv.compoundPaddingRight
        if (width <= 0 || length == 0) return
        if (length == lastLength && width == lastWidth) return
        lastLength = length
        lastWidth = width

        paint.set(tv.paint)
        paint.textSize = baseSize
        var needed = 0f
        for (d in '0'..'9') needed = maxOf(needed, paint.measureText(d.toString().repeat(length)))
        val target = if (needed > width) baseSize * width / needed * 0.97f else baseSize
        if (kotlin.math.abs(tv.textSize - target) > 0.5f) tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, target)
    }
}
