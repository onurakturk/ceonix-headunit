package com.andrerinas.headunitrevived.main

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.widget.ImageView
import androidx.annotation.AttrRes
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.themeColor

/**
 * How a status-bar chip or a quick-action button is painted for a given state.
 *
 * The *decisions* (is GPS fixed, is Android Auto connected, ...) stay where they always were, in
 * HomeFragment / StatusBarController / RideFragment / DriveFragment. This only answers "what does
 * active / idle look like", which is what changes between interface styles.
 *
 * The look is chosen by the view's tag, set in the style-specific layouts, not by the active style:
 * a shared layout (Drive, the Material screens) has no tag and keeps the filled chip, recoloured by
 * the style's palette. Tags:
 *  - "chip_ring": Hairline outline. Active = gold outline + gold glyph.
 *  - "nav_item":  Hairline bottom-row item, no resting background. Active = gold fill.
 *  - "sd_fill":   Soft Depth filled circle. Active = gold fill with a gold glow.
 *  - "in_fill":   Instrument outlined square. Active = gold fill (theme toggle, Android Auto).
 *  - "in_ring":   Instrument outlined square. Active = gold outline + gold glyph (GPS).
 * Untagged (filled chip, Material behaviour): active = gold fill + on-gold glyph, idle = [idleBg].
 */
object ChipStyler {

    const val TAG_RING = "chip_ring"
    const val TAG_NAV = "nav_item"
    const val TAG_SD = "sd_fill"
    const val TAG_IN_FILL = "in_fill"
    const val TAG_IN_RING = "in_ring"

    /**
     * @param idleBg background role when not active (status chips use the surface container, the
     *        quick row uses the high container - exactly what each screen used before).
     * @param glyph glyph role when not active; an active chip always uses the gold pair.
     */
    fun paint(view: ImageView, active: Boolean, @AttrRes glyph: Int, @AttrRes idleBg: Int) {
        val ctx = view.context
        val fg: Int
        when (view.tag) {
            TAG_RING -> {
                val bg = if (active) ctx.themeColor(R.attr.cx_gold_stroke) else ContextCompat.getColor(ctx, R.color.hl_button_border)
                view.backgroundTintList = ColorStateList.valueOf(bg)
                fg = if (active) ctx.themeColor(R.attr.cx_gold_stroke) else ctx.themeColor(glyph)
            }
            TAG_NAV -> {
                val bg = if (active) ctx.themeColor(R.attr.cx_gold_fill) else Color.TRANSPARENT
                view.backgroundTintList = ColorStateList.valueOf(bg)
                fg = when {
                    active -> ctx.themeColor(R.attr.cx_on_gold)
                    // The other three items are hl_icon; the resting AA item must match them.
                    glyph == R.attr.cx_on_surface -> ContextCompat.getColor(ctx, R.color.hl_icon)
                    else -> ctx.themeColor(glyph)
                }
            }
            TAG_SD -> {
                val bg = if (active) ctx.themeColor(R.attr.cx_gold_fill) else ContextCompat.getColor(ctx, R.color.sd_button)
                view.backgroundTintList = ColorStateList.valueOf(bg)
                fg = when {
                    active -> ctx.themeColor(R.attr.cx_on_gold)
                    glyph == R.attr.cx_on_surface || glyph == R.attr.cx_on_surface_variant ->
                        ContextCompat.getColor(ctx, R.color.sd_icon)
                    else -> ctx.themeColor(glyph)
                }
                glow(view, active)
            }
            TAG_IN_FILL, TAG_IN_RING -> {
                view.backgroundTintList = null
                view.setBackgroundResource(when {
                    !active -> R.drawable.bg_in_chip
                    view.tag == TAG_IN_FILL -> R.drawable.bg_in_chip_fill
                    else -> R.drawable.bg_in_chip_gold
                })
                fg = when {
                    active && view.tag == TAG_IN_FILL -> ctx.themeColor(R.attr.cx_on_gold)
                    active -> ctx.themeColor(R.attr.cx_gold_stroke)
                    glyph == R.attr.cx_on_surface -> ContextCompat.getColor(ctx, R.color.in_icon)
                    else -> ctx.themeColor(glyph)
                }
            }
            else -> {
                val bg = ctx.themeColor(if (active) R.attr.cx_gold_fill else idleBg)
                view.backgroundTintList = ColorStateList.valueOf(bg)
                fg = if (active) ctx.themeColor(R.attr.cx_on_gold) else ctx.themeColor(glyph)
            }
        }
        ImageViewCompat.setImageTintList(view, ColorStateList.valueOf(fg))
    }

    /**
     * Soft Depth's gold glow, approximated with a gold-tinted shadow (API 28+ colours the shadow;
     * older devices get a plain soft shadow). CSS blur has no View equivalent.
     */
    private fun glow(view: ImageView, on: Boolean) {
        val d = view.resources.displayMetrics.density
        view.elevation = if (on) 10f * d else 0f
        if (Build.VERSION.SDK_INT >= 28) {
            val gold = ContextCompat.getColor(view.context, R.color.tm_gold)
            view.outlineAmbientShadowColor = gold
            view.outlineSpotShadowColor = gold
        }
    }

    /** The theme toggle's glyph: each styled layout carries its own icon set. */
    fun toggleIcon(view: ImageView, materialRes: Int): Int {
        val set = when (view.tag) {
            TAG_RING -> Triple(R.drawable.ic_hl_auto, R.drawable.ic_hl_light, R.drawable.ic_hl_dark)
            TAG_SD -> Triple(R.drawable.ic_sd_auto, R.drawable.ic_sd_light, R.drawable.ic_sd_dark)
            TAG_IN_FILL, TAG_IN_RING -> Triple(R.drawable.ic_in_auto, R.drawable.ic_in_light, R.drawable.ic_in_dark)
            else -> return materialRes
        }
        return when (materialRes) {
            R.drawable.ic_m3_auto -> set.first
            R.drawable.ic_m3_light -> set.second
            else -> set.third
        }
    }
}
