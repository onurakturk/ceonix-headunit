# CEONIX Headunit

## What is CEONIX Headunit?

CEONIX Headunit turns an Android phone or tablet into a **wireless Android Auto head unit** for a
motorcycle or a car. Alongside Android Auto it has its own dashboards (**Ride** for motorcycles,
**Drive** for cars), four interface styles, and a home screen you can use as the device launcher.

It is available on [Google Play](https://play.google.com/store/apps/details?id=com.ceonix.headunit).
This repository holds the source code; what changed in each version is in the
[changelog](CHANGELOG.md).

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.ceonix.headunit"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" width="240"></a>
</p>

<p align="center">
  <img src="docs/images/navigation.png" alt="Android Auto navigation projected from the phone" width="49%">
  <img src="docs/images/home.png" alt="CEONIX Headunit home screen" width="49%">
</p>
<p align="center">
  <img src="docs/images/ride-dashboard.png" alt="Ride dashboard with speed, lean angle and g-force" width="49%">
  <img src="docs/images/drive-dashboard.png" alt="Drive dashboard with speed, pitch and roll, altitude and heading" width="49%">
</p>

<p align="center"><sub>The dashboard pictures show the app's built-in demo, not a real ride.</sub></p>

## Getting connected

1. Install CEONIX Headunit on the device that will be the head unit and grant the permissions it
   lists.
2. Pair your phone with it over Bluetooth.
3. Tap **Android Auto** on the home screen.

After that it connects on its own when the phone comes into range or when you unlock the head unit.
There is no cable, no hotspot, and usually nothing to install on the phone.

### If it does not connect: CEONIX Setup

The phone needs the head unit's Wi-Fi Direct address. Android 10 and later hide that address from
apps, but most head units can still work it out by themselves, so no extra step is needed.

Where that fails, the head unit shows a QR code for
[**CEONIX Setup**](https://play.google.com/store/apps/details?id=com.ceonix.setup) (`companion/`), a
free app for the phone. It finds the address and hands it over once; it does not have to keep
running. The address can also be typed in by hand under **Settings › Connection**.

## Features

### Android Auto

- **Wireless, over Wi-Fi Direct**, with no helper app running on the phone.
- **Connects by itself** when the phone is in range, on unlock, and after a restart. *Stay connected*
  decides whether it comes back after you end Android Auto on the phone.
- **Pause** goes back to the home screen while Android Auto keeps running, so music and spoken
  directions continue. **Exit** ends the session.
- **Does not take over the screen.** If Android Auto connects while you are on a dashboard or in
  Settings, it starts in the background. On a dashboard, the Android Auto button turns
  gold to show it is ready.
- **Uses the head unit's GPS** for navigation on the phone.
- **Sound from the phone or the head unit**, and three sizes for the Android Auto interface.

### Ride: the motorcycle dashboard

- GPS speed.
- Lean angle from the motion sensors and GPS, with your maximum left and right.
- A third card you swipe between: acceleration and braking **g-force** with recorded maxima, or
  **altitude** with a route profile and a **sunset countdown** with a headlights reminder.
- **Glove mode** with larger buttons.

### Drive: the car dashboard

Set **Settings › General › Vehicle type** to *Car* and Drive takes Ride's place on the home screen.

- GPS speed.
- A centre card you swipe between: **pitch and roll** (road grade and sideways tilt), or a four-way
  **g-force** gauge for braking, acceleration and cornering. Both keep the maxima.
- Altitude with a route profile, and a heading arrow.

### Four interface styles

**Material**, **Hairline**, **Soft Depth** and **Instrument** each draw the home screen, Ride and
Drive in their own way. All of them come in dark and light.

### On the road

- **Automatic dark mode** that follows the light sensor (tunnels, dusk), sunrise and sunset, or the
  system. The app and the Android Auto picture are set separately.
- **Screen lock while moving**: above 25 km/h (16 mph) the screen can stop reacting to touch, so rain
  does not press buttons. The picture keeps running. Off by default.
- **Launcher Mode**: use CEONIX Headunit as the device home screen, with a drawer for your other apps.
- **Units and clock**: km/h and metres or mph and feet, 24-hour or 12-hour.
- **Settings backup** to a file, and back.
- **20 languages.**

### Privacy

No account, no ads and no analytics, and the head unit does not need an internet connection for
Android Auto. The Google Play version has to be online once, to confirm the purchase. Details are in
the [privacy policy](PRIVACY.md).

## What you need

- An Android phone or tablet for the head unit. The Google Play version needs Android 5.0 or later.
- An Android phone with Android Auto.

## Modified version notice (AGPLv3 §5a)

> **CEONIX Headunit** is a **modified version** of
> [headunit-revived](https://github.com/andreknieriem/headunit-revived) by André Rinas,
> which is itself based on the original
> [headunit](https://github.com/mikereidis/headunit) by Michael A. Reid.
> It is **not** the official Headunit Revived app and is not affiliated with or endorsed
> by its authors.
>
> **First modified:** 21 July 2026
>
> **Main changes made in this fork** (the full list is in the [changelog](CHANGELOG.md)):
> - Rebranded to "CEONIX Headunit": new name, new launcher icon, `applicationId` changed to
>   `com.ceonix.headunit`, version reset to 1.0
> - New home screen, Ride and Drive dashboards, four interface styles, Launcher Mode and a
>   regrouped Settings menu
> - Wi-Fi Direct: the head unit reads its own address from the IPv6 link-local address of the group,
>   with the CEONIX Setup phone app as the fallback
> - Wi-Fi Direct: fixed a crash in `WifiP2pConfig.Builder` on some Android 12+ devices, and repeated
>   Bluetooth events no longer tear down a group that is being created
> - Native AA: reconnects on device unlock, waits longer before giving up a lost connection
>   (60 s instead of 20 s), and recovers from a stalled video stream
> - Android Auto can run in the background while another screen of the app stays open
> - Changed first-install defaults: Native AA connection mode, auto-connect last session, and
>   auto-start on boot are enabled
>
> **Source code for this modified version:**
> <https://github.com/onurakturk/ceonix-headunit> — each published source version is tagged there.
> The AGPL requires that everyone who receives the app can also obtain this source; the same
> address is shown in the app under Settings › Info › Open-source licence.
>
> This program is free software: you can redistribute it and/or modify it under the terms
> of the **GNU Affero General Public License v3** (see [LICENSE](LICENSE)). It is
> distributed **without any warranty**; see the licence for details.
>
> **Safety:** this software can be distracting. Do not operate it while riding or driving.

## License

CEONIX Headunit is distributed under the **GNU Affero General Public License v3**; see
[LICENSE](LICENSE). Copyright notices, including those of the upstream projects, are in
[COPYRIGHT.txt](COPYRIGHT.txt).

Android Auto is a trademark of Google LLC. CEONIX Headunit is not affiliated with or endorsed by
Google. Google Play and the Google Play logo are trademarks of Google LLC.
