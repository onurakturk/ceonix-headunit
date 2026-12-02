package com.andrerinas.headunitrevived.utils

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.LayoutRes
import androidx.core.content.ContextCompat
import com.andrerinas.headunitrevived.R

/**
 * The interface style ("theme engine") glue.
 *
 * A style is a ThemeOverlay.Ceonix.* (styles_ceonix.xml) laid on top of AppTheme. It never touches
 * the dark/light mode: that axis stays with [AppThemeManager] and values-night, and every style's
 * palette has a values-night twin.
 */
object ThemeStyles {

    /** Call right after setTheme(AppTheme) and BEFORE the ExtremeDark overlay and setContentView. */
    fun apply(activity: Activity) {
        activity.theme.applyStyle(Settings(activity).uiStyle.overlayRes, true)
    }

    /** The active style's gauge drawing, as declared by ?attr/cx_gauge_style. */
    fun gaugeStyle(context: Context): Settings.UiStyle {
        val tv = TypedValue()
        val id = if (context.theme.resolveAttribute(R.attr.cx_gauge_style, tv, true)) tv.data else 0
        return Settings.UiStyle.fromId(id)
    }

    /**
     * Picks a style-specific layout. The variants share every view id with the Material layout, so
     * the fragment code does not care which one it got; a variant may add optional views that are
     * looked up with findViewById and simply absent elsewhere.
     */
    @LayoutRes
    fun layout(context: Context, @LayoutRes material: Int, @LayoutRes hairline: Int = material,
               @LayoutRes softDepth: Int = material, @LayoutRes instrument: Int = material): Int =
        when (Settings(context).uiStyle) {
            Settings.UiStyle.MATERIAL -> material
            Settings.UiStyle.HAIRLINE -> hairline
            Settings.UiStyle.SOFT_DEPTH -> softDepth
            Settings.UiStyle.INSTRUMENT -> instrument
        }
}

/**
 * Resolves a ?attr/cx_* colour through this context's theme. Falls back to the Material token of the
 * same role only if the attribute is missing entirely (a context that never had AppTheme applied).
 */
@ColorInt
fun Context.themeColor(@AttrRes attr: Int): Int {
    val tv = TypedValue()
    if (theme.resolveAttribute(attr, tv, true)) {
        return if (tv.resourceId != 0) ContextCompat.getColor(this, tv.resourceId) else tv.data
    }
    return ContextCompat.getColor(this, R.color.m3_on_surface)
}

fun Context.themeColorList(@AttrRes attr: Int): ColorStateList = ColorStateList.valueOf(themeColor(attr))
