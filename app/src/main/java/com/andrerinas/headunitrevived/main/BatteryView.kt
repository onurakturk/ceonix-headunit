package com.andrerinas.headunitrevived.main

import com.andrerinas.headunitrevived.utils.themeColor
import com.andrerinas.headunitrevived.utils.Settings
import com.andrerinas.headunitrevived.utils.ThemeStyles
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.andrerinas.headunitrevived.R
import kotlin.math.min

/**
 * Small vertical Material-style battery indicator. The fill height tracks the charge level
 * (so the icon visibly changes by level); below 20% the whole glyph switches to the error
 * colour. Theme-aware via the m3_* colour resources. Set the level with [setLevel].
 */
class BatteryView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Design viewBox: 24 wide x 40 tall.
    private val vbW = 24f
    private val vbH = 40f

    private var level = 100

    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val body = RectF()
    private val cap = RectF()
    private val fill = RectF()

    /** Material keeps the vertical glyph; the handoff styles draw their own (see below). */
    private val gaugeStyle: Settings.UiStyle = ThemeStyles.gaugeStyle(context)

    /**
     * Hairline / Soft Depth: the handoff's horizontal battery (viewBox 24 x 24) - outline, terminal
     * and a fill that tracks the level. Gold, red when low.
     */
    private fun drawHorizontal(canvas: Canvas) {
        val color = context.themeColor(if (isLow()) R.attr.cx_error else R.attr.cx_gold_stroke)
        outlinePaint.color = color; fillPaint.color = color
        val s = min(width, height) / 24f
        canvas.save()
        canvas.translate((width - 24f * s) / 2f, (height - 24f * s) / 2f)
        canvas.scale(s, s)
        outlinePaint.strokeWidth = if (gaugeStyle == Settings.UiStyle.SOFT_DEPTH) 2f else 1.5f
        outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
        body.set(2.5f, 7f, 19.5f, 17f)
        canvas.drawRoundRect(body, 2.5f, 2.5f, outlinePaint)
        canvas.drawLine(21.5f, 10.5f, 21.5f, 13.5f, outlinePaint)
        fill.set(4.5f, 9f, 4.5f + 13f * (level / 100f).coerceAtLeast(0.06f), 15f)
        canvas.drawRoundRect(fill, 1f, 1f, fillPaint)
        canvas.restore()
    }

    /** Instrument: five segment bars, one per 20%. */
    private fun drawSegments(canvas: Canvas) {
        val on = context.themeColor(if (isLow()) R.attr.cx_error else R.attr.cx_gold_fill)
        val off = androidx.core.content.ContextCompat.getColor(context, R.color.in_segment_off)
        val lit = ((level + 19) / 20).coerceIn(0, 5)
        val gap = width * 0.09f
        val bw = (width - gap * 4f) / 5f
        // The box is the same in every style; the bars are 31 x 15 in the middle of it.
        val bh = width * 15f / 31f
        val top = (height - bh) / 2f
        val r = bw * 0.33f
        for (i in 0 until 5) {
            fillPaint.color = if (i < lit) on else off
            fill.set(i * (bw + gap), top, i * (bw + gap) + bw, top + bh)
            canvas.drawRoundRect(fill, r, r, fillPaint)
        }
    }

    fun setLevel(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        if (clamped != level) {
            level = clamped
            invalidate()
        }
    }

    /** True once we consider the battery low (drives the error colour). */
    fun isLow(): Boolean = level <= 20

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        when (gaugeStyle) {
            Settings.UiStyle.MATERIAL -> Unit
            Settings.UiStyle.INSTRUMENT -> { drawSegments(canvas); return }
            else -> { drawHorizontal(canvas); return }
        }

        val color = context.themeColor(if (isLow()) R.attr.cx_error else R.attr.cx_primary
        )
        outlinePaint.color = color
        fillPaint.color = color
        capPaint.color = color

        val scale = min(width / vbW, height / vbH)
        val dx = (width - vbW * scale) / 2f
        val dy = (height - vbH * scale) / 2f

        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)

        // Terminal cap
        cap.set(8f, 0f, 16f, 4f)
        canvas.drawRoundRect(cap, 1.5f, 1.5f, capPaint)

        // Body outline
        body.set(3f, 5f, 21f, 39f)
        canvas.drawRoundRect(body, 4f, 4f, outlinePaint)

        // Fill grows from the bottom
        val innerTop = 8f
        val innerBottom = 36f
        val innerH = innerBottom - innerTop
        val fillH = innerH * (level / 100f)
        fill.set(6f, innerBottom - fillH, 18f, innerBottom)
        canvas.drawRoundRect(fill, 2f, 2f, fillPaint)

        canvas.restore()
    }
}
