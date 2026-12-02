package com.andrerinas.headunitrevived.main

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.AppLog
import com.andrerinas.headunitrevived.utils.PlayStore

/**
 * "New version available". When it shows is decided in [MainActivity.checkSetupFlow]; both answers
 * keep it quiet for the rest of the run, and the next run with internet brings it back.
 *
 * Back counts as Skip. A tap outside does not close it: a stray touch must not dismiss the update.
 */
class UpdateDialog : DialogFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_TITLE, R.style.SafetyDialogTheme)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.dialog_update, container, false)
        view.findViewById<Button>(R.id.btn_update_skip).setOnClickListener {
            AppLog.i("UPDATE: skipped for this run")
            dismiss()
        }
        view.findViewById<Button>(R.id.btn_update_now).setOnClickListener {
            AppLog.i("UPDATE: opening Google Play")
            PlayStore.openListing(requireContext())
            dismiss()
        }
        return view
    }

    override fun onStart() {
        super.onStart()
        dialog?.setCanceledOnTouchOutside(false)
        val screen = resources.displayMetrics
        dialog?.window?.setLayout(
            minOf((screen.widthPixels * 0.9).toInt(), (MAX_WIDTH_DP * screen.density).toInt()),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        AppLog.i("UPDATE: skipped for this run (back)")
    }

    companion object {
        private const val TAG = "UpdateDialog"
        private const val MAX_WIDTH_DP = 560

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) {
                UpdateDialog().show(manager, TAG)
            }
        }
    }
}
