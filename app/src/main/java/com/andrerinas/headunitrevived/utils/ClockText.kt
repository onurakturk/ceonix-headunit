package com.andrerinas.headunitrevived.utils

import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import java.text.DateFormatSymbols
import java.util.Calendar

/**
 * The one place a wall-clock time is turned into text for the screen: the status bar clock (Home,
 * Ride, Drive) and the Ride sunset time. 24-hour gives "17:26"; 12-hour gives "5:26 PM" with the
 * AM/PM marker at half size, so the digits keep their size and still fit the narrow sunset card.
 */
object ClockText {

    private const val AM_PM_SCALE = 0.5f

    fun format(millis: Long, use24: Boolean): CharSequence {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        if (use24) return "%02d:%02d".format(hour, minute)

        val h12 = if (hour % 12 == 0) 12 else hour % 12
        val marker = DateFormatSymbols.getInstance().amPmStrings[if (hour < 12) 0 else 1]
        val digits = "%d:%02d".format(h12, minute)
        return SpannableString("$digits $marker").apply {
            setSpan(RelativeSizeSpan(AM_PM_SCALE), digits.length + 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
