package com.andrerinas.headunitrevived.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.andrerinas.headunitrevived.App
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.AppLog
import com.andrerinas.headunitrevived.utils.AppThemeManager
import com.andrerinas.headunitrevived.utils.Settings
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView

/**
 * Settings > Display > Theme. Picks the interface style (Settings.uiStyle). Live-save like the rest
 * of Settings: a tap writes the preference and asks every activity to recreate; SettingsActivity
 * restores this destination after the recreate, so the rider stays on this screen and sees the
 * new style at once. The dark / light mode is a separate setting (Dark Mode Settings).
 */
class UiStyleFragment : Fragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_ui_style, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val settings = App.provide(requireContext()).settings

        view.findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { goBack() }

        val row = view.findViewById<LinearLayout>(R.id.ui_style_cards)
        val current = settings.uiStyle
        val strokePx = resources.displayMetrics.density * 2f
        for (style in Settings.UiStyle.values()) {
            val card = layoutInflater.inflate(R.layout.item_ui_style, row, false) as MaterialCardView
            card.findViewById<ThemePreviewView>(R.id.ui_style_preview).style = style
            card.findViewById<TextView>(R.id.ui_style_name).setText(style.labelRes)
            card.findViewById<TextView>(R.id.ui_style_desc).setText(style.descRes)
            val selected = style == current
            card.strokeWidth = if (selected) strokePx.toInt() else 0
            card.findViewById<ImageView>(R.id.ui_style_check).visibility =
                if (selected) View.VISIBLE else View.INVISIBLE
            card.isSelected = selected
            card.contentDescription = getString(style.labelRes)
            card.setOnClickListener { choose(settings, style) }
            row.addView(card)
        }

        view.findViewById<View>(R.id.ui_style_mode_hint).setOnClickListener {
            try {
                findNavController().navigate(R.id.action_uiStyleFragment_to_darkModeFragment)
            } catch (_: Exception) {}
        }
    }

    private fun choose(settings: Settings, style: Settings.UiStyle) {
        if (settings.uiStyle == style) return
        AppLog.i("THEME: interface style ${settings.uiStyle} -> $style")
        settings.uiStyle = style
        AppThemeManager.signalVisualChange()
    }

    private fun goBack() {
        try {
            if (!findNavController().navigateUp()) requireActivity().finish()
        } catch (_: Exception) {
            requireActivity().finish()
        }
    }
}
