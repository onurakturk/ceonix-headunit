package com.andrerinas.headunitrevived.main

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.ContextThemeWrapper
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.Settings
import com.andrerinas.headunitrevived.utils.themeColor

/**
 * A symbolic miniature of the Ride screen in a given interface style: background, top bar, the
 * three cards with that style's lean gauge, and the bottom row. Drawn in the design handoff's
 * 1170 x 540 reference space and scaled to the view, so it keeps the screen's proportions.
 *
 * Colours are read through a ContextThemeWrapper with the style's own overlay - the same
 * attributes the real screens read - so a preview can never drift from the style it shows. It is
 * drawn in the current dark / light mode, because that is what the rider will get.
 */
class ThemePreviewView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var style: Settings.UiStyle = Settings.UiStyle.MATERIAL
        set(value) { field = value; resolve(); invalidate() }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()

    private var bg = 0; private var card = 0; private var cardEdge = 0; private var high = 0
    private var onSurface = 0; private var muted = 0; private var gold = 0; private var goldLine = 0
    private var onGold = 0; private var border = 0
    private var face: Typeface = Typeface.DEFAULT_BOLD

    init { resolve() }

    private fun resolve() {
        val c = ContextThemeWrapper(context, style.overlayRes)
        bg = c.themeColor(R.attr.cx_bg)
        card = c.themeColor(R.attr.cx_surface_container)
        high = c.themeColor(R.attr.cx_surface_container_high)
        onSurface = c.themeColor(R.attr.cx_on_surface)
        muted = c.themeColor(R.attr.cx_on_surface_variant)
        gold = c.themeColor(R.attr.cx_gold_fill)
        goldLine = c.themeColor(R.attr.cx_gold_stroke)
        onGold = c.themeColor(R.attr.cx_on_gold)
        border = when (style) {
            Settings.UiStyle.HAIRLINE -> ContextCompat.getColor(context, R.color.hl_card_border)
            Settings.UiStyle.INSTRUMENT -> ContextCompat.getColor(context, R.color.in_card_border)
            else -> 0
        }
        cardEdge = if (style == Settings.UiStyle.SOFT_DEPTH)
            ContextCompat.getColor(context, R.color.sd_card_bottom) else card
        face = when (style) {
            Settings.UiStyle.MATERIAL -> Typeface.create("sans-serif-medium", Typeface.BOLD)
            Settings.UiStyle.HAIRLINE -> font(R.font.outfit_extralight)
            Settings.UiStyle.SOFT_DEPTH -> font(R.font.saira_bold)
            Settings.UiStyle.INSTRUMENT -> font(R.font.jbmono_medium)
        }
    }

    private fun font(id: Int): Typeface =
        try { ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT } catch (_: Exception) { Typeface.DEFAULT }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (w * REF_H / REF_W).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = width / REF_W
        canvas.save()
        canvas.scale(s, s)
        val hair = 1f / s   // one real pixel, whatever the scale

        // Screen
        rect.set(0f, 0f, REF_W, REF_H)
        fill.shader = null
        fill.color = bg
        canvas.drawRoundRect(rect, 40f, 40f, fill)
        if (style == Settings.UiStyle.SOFT_DEPTH) {
            fill.shader = RadialGradient(REF_W / 2, 0f, REF_W * 0.45f,
                ContextCompat.getColor(context, R.color.sd_bg_glow), bg, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(rect, 40f, 40f, fill)
            fill.shader = null
        }

        drawTopBar(canvas, hair)

        // Cards: speed | lean | right, the handoff's 300 : flex : 330 split.
        val top = 104f; val bottom = 440f
        val speed = RectF(28f, top, 318f, bottom)
        val lean = RectF(334f, top, 816f, bottom)
        val right = RectF(832f, top, 1142f, bottom)
        for (r in arrayOf(speed, lean, right)) drawCard(canvas, r, hair)

        // Speed figure
        text.typeface = face
        text.color = onSurface
        text.textSize = if (style == Settings.UiStyle.INSTRUMENT) 120f else 140f
        if (style == Settings.UiStyle.INSTRUMENT) {
            text.textAlign = Paint.Align.RIGHT
            canvas.drawText("72", speed.right - 26f, speed.centerY() + 44f, text)
            fill.color = high
            rect.set(speed.left + 24f, speed.bottom - 40f, speed.right - 24f, speed.bottom - 32f)
            canvas.drawRoundRect(rect, 4f, 4f, fill)
            fill.color = gold
            rect.right = rect.left + rect.width() * 0.36f
            canvas.drawRoundRect(rect, 4f, 4f, fill)
        } else {
            text.textAlign = Paint.Align.CENTER
            canvas.drawText("72", speed.centerX(), speed.centerY() + 40f, text)
        }

        drawLean(canvas, lean, hair)

        // Right card: an altitude trace in the style's line.
        stroke.pathEffect = null
        if (style == Settings.UiStyle.INSTRUMENT) {
            val n = 12; val gap = 6f
            val bw = (right.width() - 48f - gap * (n - 1)) / n
            for (i in 0 until n) {
                val h = 40f + 120f * (i / (n - 1f)) * (0.7f + 0.3f * ((i * 7) % 5) / 4f)
                fill.color = if (i == n - 1) gold else high
                val x = right.left + 24f + i * (bw + gap)
                rect.set(x, right.bottom - 40f - h, x + bw, right.bottom - 40f)
                canvas.drawRoundRect(rect, 2f, 2f, fill)
            }
        } else {
            path.reset()
            val x0 = right.left + 28f; val x1 = right.right - 28f; val yb = right.bottom - 70f
            path.moveTo(x0, yb)
            path.cubicTo(x0 + 70f, yb - 10f, x0 + 90f, yb - 70f, x0 + 140f, yb - 60f)
            path.cubicTo(x0 + 190f, yb - 50f, x1 - 60f, yb - 140f, x1, yb - 150f)
            stroke.color = goldLine
            stroke.strokeWidth = when (style) {
                Settings.UiStyle.HAIRLINE -> 3f
                Settings.UiStyle.SOFT_DEPTH -> 7f
                else -> 6f
            }
            canvas.drawPath(path, stroke)
        }

        drawNav(canvas, hair)
        canvas.restore()
    }

    private fun drawTopBar(canvas: Canvas, hair: Float) {
        fill.color = goldLine
        canvas.drawCircle(52f, 52f, 16f, fill)
        text.typeface = face
        text.textAlign = Paint.Align.LEFT
        text.color = onSurface
        text.textSize = 40f
        canvas.drawText("15:55", 86f, 66f, text)
        drawChip(canvas, 1018f, 52f, active = false, hair = hair)
        drawChip(canvas, 1090f, 52f, active = true, hair = hair)
    }

    private fun drawChip(canvas: Canvas, cx: Float, cy: Float, active: Boolean, hair: Float) {
        val r = 26f
        rect.set(cx - r, cy - r, cx + r, cy + r)
        val corner = if (style == Settings.UiStyle.INSTRUMENT) 12f else r
        when {
            style == Settings.UiStyle.HAIRLINE -> {
                stroke.pathEffect = null
                stroke.strokeWidth = 2f.coerceAtLeast(hair)
                stroke.color = if (active) goldLine else border
                canvas.drawRoundRect(rect, corner, corner, stroke)
                fill.color = if (active) goldLine else muted
            }
            active -> { fill.color = gold; canvas.drawRoundRect(rect, corner, corner, fill); fill.color = onGold }
            else -> {
                fill.color = high
                canvas.drawRoundRect(rect, corner, corner, fill)
                if (style == Settings.UiStyle.INSTRUMENT) {
                    stroke.pathEffect = null; stroke.strokeWidth = 2f; stroke.color = border
                    canvas.drawRoundRect(rect, corner, corner, stroke)
                }
                fill.color = muted
            }
        }
        canvas.drawCircle(cx, cy, 7f, fill)
    }

    private fun drawCard(canvas: Canvas, r: RectF, hair: Float) {
        val radius = when (style) {
            Settings.UiStyle.MATERIAL, Settings.UiStyle.HAIRLINE -> 28f
            Settings.UiStyle.SOFT_DEPTH -> 32f
            Settings.UiStyle.INSTRUMENT -> 20f
        }
        if (style == Settings.UiStyle.SOFT_DEPTH) {
            fill.shader = LinearGradient(0f, r.top, 0f, r.bottom,
                ContextCompat.getColor(context, R.color.sd_card_top), cardEdge, Shader.TileMode.CLAMP)
        } else {
            fill.shader = null
            fill.color = card
        }
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = null
        if (border != 0) {
            stroke.pathEffect = null
            stroke.strokeWidth = 2f.coerceAtLeast(hair)
            stroke.color = border
            canvas.drawRoundRect(r, radius, radius, stroke)
        }
    }

    private fun drawLean(canvas: Canvas, r: RectF, hair: Float) {
        val cx = r.centerX()
        stroke.pathEffect = null
        if (style == Settings.UiStyle.INSTRUMENT) {
            val cy = r.top + 150f
            stroke.strokeWidth = 2f.coerceAtLeast(hair)
            stroke.color = border
            stroke.pathEffect = DashPathEffect(floatArrayOf(8f, 12f), 0f)
            canvas.drawLine(r.left + 40f, cy, r.right - 40f, cy, stroke)
            stroke.pathEffect = null
            canvas.save()
            canvas.rotate(-14f, cx, cy)
            stroke.color = goldLine
            stroke.strokeWidth = 6f
            canvas.drawLine(r.left + 40f, cy, r.left + 150f, cy, stroke)
            canvas.drawLine(r.right - 150f, cy, r.right - 40f, cy, stroke)
            canvas.restore()
            return
        }
        val radius = 160f
        val cy = r.top + 60f + radius
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        val (track, prog) = when (style) {
            Settings.UiStyle.HAIRLINE -> 3f to 5f
            Settings.UiStyle.SOFT_DEPTH -> 26f to 26f
            else -> 22f to 22f
        }
        stroke.color = high
        stroke.strokeWidth = track
        canvas.drawArc(rect, 180f, 180f, false, stroke)
        stroke.color = goldLine
        stroke.strokeWidth = prog
        canvas.drawArc(rect, 270f, -58f, false, stroke)
        if (style == Settings.UiStyle.HAIRLINE) {
            val a = Math.toRadians(270.0 - 58.0)
            fill.color = goldLine
            canvas.drawCircle(cx + radius * Math.cos(a).toFloat(), cy + radius * Math.sin(a).toFloat(), 12f, fill)
        }
    }

    private fun drawNav(canvas: Canvas, hair: Float) {
        val y = 490f; val w = 92f; val h = 44f; val gap = 14f
        val total = 4 * w + 3 * gap
        var x = (REF_W - total) / 2
        for (i in 0 until 4) {
            rect.set(x, y - h / 2, x + w, y + h / 2)
            val corner = if (style == Settings.UiStyle.INSTRUMENT) 12f else h / 2
            if (i == 1) {
                fill.color = gold
                canvas.drawRoundRect(rect, corner, corner, fill)
            } else if (style == Settings.UiStyle.HAIRLINE || style == Settings.UiStyle.INSTRUMENT) {
                stroke.pathEffect = null
                stroke.strokeWidth = 2f.coerceAtLeast(hair)
                stroke.color = border
                canvas.drawRoundRect(rect, corner, corner, stroke)
            } else {
                fill.color = high
                canvas.drawRoundRect(rect, corner, corner, fill)
            }
            x += w + gap
        }
    }

    companion object {
        private const val REF_W = 1170f
        private const val REF_H = 540f
    }
}
