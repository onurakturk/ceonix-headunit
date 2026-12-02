package com.andrerinas.headunitrevived.main

import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.andrerinas.headunitrevived.App
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.AppLog

/**
 * Ride and Drive are the same seat in the app; Settings › General › Vehicle type says which one is
 * meant. That setting can be changed on top of an open dashboard (its own settings button leads
 * there), so each dashboard checks it whenever it comes back to the front and hands over to the
 * other one if it no longer matches. The old dashboard leaves the back stack: Back goes Home.
 *
 * Returns true when it handed over - the caller must not start anything (sensors, GPS, frames).
 */
fun Fragment.handOverIfWrongDashboard(): Boolean {
    val nav = findNavController()
    val wanted = if (App.provide(requireContext()).settings.isCar) R.id.driveFragment else R.id.rideFragment
    val here = nav.currentDestination?.id ?: return false
    if (here == wanted || (here != R.id.rideFragment && here != R.id.driveFragment)) return false
    AppLog.i("Dashboard: vehicle type changed, switching to " + if (wanted == R.id.driveFragment) "Drive" else "Ride")
    nav.navigate(wanted, null, navOptions { popUpTo(here) { inclusive = true } })
    return true
}
