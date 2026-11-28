package com.andrerinas.headunitrevived.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.andrerinas.headunitrevived.App
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.AppLog

/**
 * First-run card pointing the rider at CEONIX Setup. When it shows and how often is decided in
 * [MainActivity.checkSetupFlow]; this only records the rider's answer.
 *
 * Backing out or tapping outside is treated like "Remind me later": it does not count as a skip.
 */
class SetupGuideDialog : DialogFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_TITLE, R.style.SafetyDialogTheme)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.dialog_setup_guide, container, false)
        SetupGuide.bind(view.findViewById(R.id.setup_guide_content))

        view.findViewById<Button>(R.id.btn_setup_guide_skip).setOnClickListener {
            val settings = App.provide(requireContext()).settings
            settings.setupGuideSkipCount = settings.setupGuideSkipCount + 1
            AppLog.i("SETUP: guide skipped (${settings.setupGuideSkipCount}/${SetupGuide.MAX_SKIPS})")
            dismiss()
        }
        view.findViewById<Button>(R.id.btn_setup_guide_remind).setOnClickListener {
            AppLog.i("SETUP: guide postponed — offered again on the next run")
            dismiss()
        }
        return view
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    companion object {
        const val TAG = "SetupGuideDialog"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) {
                SetupGuideDialog().show(manager, TAG)
            }
        }
    }
}
