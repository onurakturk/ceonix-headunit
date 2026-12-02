package com.andrerinas.headunitrevived.main.drive

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.Settings
import com.andrerinas.headunitrevived.utils.themeColor

/**
 * Colours and type for the Drive gauges under the three handoff styles (design handoff
 * "Drive Pitch & Roll" / "Drive G-Force", 1a-1c dark, 2a-2c light). Resolved once per view: a style or
 * mode change recreates the activity. Material never builds one - its drawing is untouched.
 */
class DriveStylePalette(private val context: Context, val style: Settings.UiStyle) {

    private fun c(id: Int) = ContextCompat.getColor(context, id)
    private fun font(id: Int): Typeface =
        try { ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT } catch (_: Exception) { Typeface.DEFAULT }

    val card: Int
    val divider: Int
    val tick: Int
    val tickWidth: Float
    val text: Int
    val muted: Int
    val icon: Int
    val gold = context.themeColor(R.attr.cx_gold_stroke)
    val goldFill = context.themeColor(R.attr.cx_gold_fill)
    val goldText = context.themeColor(R.attr.cx_primary)
    val brake = context.themeColor(R.attr.cx_brake)
    val warn = context.themeColor(R.attr.cx_warn)

    // Car figures
    val bodyFill: Int
    val bodyStroke: Int        // 0 = no outline (Soft Depth's solid silhouettes)
    val bodyStrokeWidth: Float
    val window: Int
    val wheelFill: Int
    val wheelStroke: Int
    val wheelStrokeWidth: Float
    val tyre: Int

    // G-Force extras
    val track: Int
    val inner: Int
    val segmentOff: Int

    val valueFont: Typeface
    val labelFont: Typeface
    val monoLabels: Boolean

    init {
        when (style) {
            Settings.UiStyle.SOFT_DEPTH -> {
                card = c(R.color.sd_card); divider = c(R.color.sd_divider); tick = c(R.color.sd_tick); tickWidth = 3f
                text = c(R.color.sd_text); muted = c(R.color.sd_text2); icon = c(R.color.sd_icon)
                bodyFill = c(R.color.sd_tick); bodyStroke = 0; bodyStrokeWidth = 0f
                window = c(R.color.sd_car_window); wheelFill = c(R.color.sd_car_wheel)
                wheelStroke = c(R.color.sd_car_ring); wheelStrokeWidth = 3f; tyre = c(R.color.sd_car_wheel)
                track = c(R.color.sd_track); inner = c(R.color.sd_inner); segmentOff = c(R.color.sd_track)
                valueFont = font(R.font.saira_bold); labelFont = font(R.font.saira_semibold); monoLabels = false
            }
            Settings.UiStyle.INSTRUMENT -> {
                card = c(R.color.in_card); divider = c(R.color.in_card_border); tick = c(R.color.in_tick_major); tickWidth = 1.5f
                text = c(R.color.in_text); muted = c(R.color.in_label); icon = c(R.color.in_icon)
                bodyFill = c(R.color.in_card); bodyStroke = c(R.color.in_icon); bodyStrokeWidth = 1.75f
                window = c(R.color.in_car_window); wheelFill = c(R.color.in_icon)
                wheelStroke = c(R.color.in_card); wheelStrokeWidth = 3f; tyre = c(R.color.in_icon)
                track = c(R.color.in_button_border); inner = c(R.color.in_card); segmentOff = c(R.color.in_g_segment_off)
                valueFont = font(R.font.jbmono_medium); labelFont = font(R.font.jbmono_regular); monoLabels = true
            }
            else -> { // HAIRLINE
                card = c(R.color.hl_card); divider = c(R.color.hl_card_border); tick = c(R.color.hl_tick); tickWidth = 1.5f
                text = c(R.color.hl_text); muted = c(R.color.hl_text3); icon = c(R.color.hl_icon)
                bodyFill = c(R.color.hl_card); bodyStroke = c(R.color.hl_icon); bodyStrokeWidth = 1.5f
                window = c(R.color.hl_track); wheelFill = c(R.color.hl_card)
                wheelStroke = c(R.color.hl_icon); wheelStrokeWidth = 1.5f; tyre = c(R.color.hl_icon)
                track = c(R.color.hl_track); inner = c(R.color.hl_card); segmentOff = c(R.color.hl_track)
                valueFont = font(R.font.outfit_extralight); labelFont = font(R.font.outfit_medium); monoLabels = false
            }
        }
    }
}
