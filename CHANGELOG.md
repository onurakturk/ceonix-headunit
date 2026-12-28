# Changelog

CEONIX Headunit is a fork of [headunit-revived](https://github.com/andreknieriem/headunit-revived),
taken from its 3.1.1 release. This file lists only the changes made in CEONIX Headunit and
CEONIX Setup. For the history before the fork, see the upstream project.

## 1.5.8 (2026-12-21)

- Dark mode, Automatic (Sensor): a daylit room can now switch to the light theme. The light thresholds
  follow the screen brightness instead of being fixed.

## 1.5.7 (2026-12-20)

- Ride and Drive: when Android Auto connects in the background while one of these screens is open,
  the Android Auto quick action turns gold and a small bubble ("Android Auto connected") points at it
  for 10 seconds. A tap anywhere closes it. It stops once the rider has tapped the gold button on Ride
  or Drive, and appears at most five times otherwise.

## 1.5.5 (2026-12-20)

Same code as 1.5.4, which was built but never published (its version code was used up by a deleted
upload draft).


- Material style: the recorded maximums on the Lean and G-Force gauges (Ride) and on the G-Force and
  Pitch & Roll gauges (Drive) are drawn in the brake orange the other styles use, and stay orange past
  the warning threshold. Material's Pitch & Roll now draws the same hatchback as Soft Depth.
- Instrument style: the Ride G-Force peak-hold frame is no longer clipped at the left edge.
- The launcher app shortcuts (long-press on the icon: Connect, Self Mode, Disconnect, Exit App, and
  three night-mode ones) are removed. The automation actions behind them are unchanged, so Tasker and
  MacroDroid setups keep working.

## 1.5.1 (2026-12-16)

- Developer › Debug › Dashboard demo is available in every build, not only debug builds: the Ride
  and Drive dashboards play a synthetic ride so the gauges can be checked on the bench. Advanced
  stays hidden behind seven taps on Info › Version; nothing is stored while the demo runs.

## 1.5.0 (2026-12-15)

- Android Auto sets itself up without CEONIX Setup on most head units: with no Static BSSID
  stored, the head unit reads its own Wi-Fi Direct address from the IPv6 link-local address of
  the group interface (EUI-64). Head units that already have a Static BSSID skip this entirely
  and behave as before; if the read fails, the earlier fallbacks run as they did.
- The CEONIX Setup card (QR code) on the home screen appears only where both ways failed: no
  Static BSSID and no address from the IPv6 read for a group that was actually up.
- Settings › Connection now says it is the place to go if Android Auto does not connect on its own.
- Bluetooth pairing help: with no paired device, the Android Auto card opens a short card with a
  button to Bluetooth settings (instead of a toast), and the device list has "Pair a new device".
- Location sent to the phone carries bearing, speed and altitude only when the fix has them, so
  the arrow no longer turns north when stopped. GPS goes to the phone once a second on time alone,
  so a parked bike keeps reporting instead of Android Auto falling back to the phone's GPS; the
  stored last location is rewritten only when it changed.
- Connection: the one-second wait before the Wi-Fi details go to the phone is gone, a low-latency
  Wi-Fi lock is held while the head unit is in front with the screen on (Android 10+), and a
  one-byte last video fragment no longer counts as an error.

## CEONIX Setup 3.1 (2026-12-15)

- Setup is now the fallback: from CEONIX Headunit 1.4.3 on, most head units read their own
  Wi-Fi Direct address, so the opening text and the guide say the app is needed only if Android
  Auto does not connect on its own.
- The head unit screen it sends you to is called Settings › Connection (it still said "Wi-Fi
  Setup"). The guide's steps and pictures are unchanged.

## 1.4.0 (2026-12-02)

- Interface styles: Settings › Display › Theme offers Material (the classic look), Hairline, Soft
  Depth and Instrument. Each draws Home, Ride and Drive in its own design with its own fonts;
  dark/light mode stays a separate choice and the Android Auto picture is not styled. Every style
  shows recorded maximum markers and uses the same full scales (lean and pitch/roll ±45°).
- Dark mode: a new Automatic (Sensor) mode for both the app and the Android Auto night mode
  follows the light sensor with fixed thresholds — dark after 3 s below about 600 lux, light after
  3 s above about 1000 lux — so it switches by itself in tunnels and at dusk. Android Auto also
  gets Automatic (System). The status bar theme button now cycles Light, Dark and Auto, where Auto
  is the automatic mode last chosen in Dark Mode Settings.
- Screen lock while moving (Off / 15 / 30 / 60 s): above 25 km/h the screen stops taking touches a
  while after the last one; it unlocks after a minute at a standstill. The picture keeps running.
- Glove mode: larger buttons on the Ride screen's bottom row, cards unchanged.
- Update notice (Google Play version): once per session, when Google Play has a newer version.
- Audio output: new installs keep the sound on the phone. The old "Audio Sink" switch is now an
  Audio output choice between Phone and Head unit.
- Settings regrouped. General: Launcher Mode, App Language, Vehicle type, Vehicle information,
  Connection Settings (Stay connected, Auto-start, Auto-Connect), Permissions. Display: Theme,
  Screen Settings (Dark Mode, Glove mode, Android Auto Interface Size, Screen lock, Screen mode,
  Stretch to fill), Units, Clock format. "Interface size" is now "Android Auto Interface Size".
- Advanced settings are hidden; tap Info › Version seven times to show them. Bluetooth Adapter,
  Close app on disconnect and Auto-start on Wi-Fi are no longer listed (stored values still apply).
- How to leave Android Auto: a short card, matched to the phone's navigation (gesture, on-screen
  buttons or Back key), appears a few seconds into a session until the Exit menu has been used.
- Exit in Android Auto's own launcher now works like Pause: back to the home screen while Android
  Auto keeps running. It used to drop the connection, which then reconnected by itself.
- Fixes: changing the vehicle type with a dashboard open switches to the other dashboard; speed
  digits fit narrow cards; Drive labels stay legible on short screens; Pitch & Roll is centred on
  tablets.

## 1.3.20 (2026-11-28)

- Settings › Display › Units: Automatic, Metric (km/h, m) or Imperial (mph, ft) for the speed and
  altitude shown on the Ride and Drive dashboards. Automatic picks Imperial when the device region
  is the US, Liberia or Myanmar. Display only: measurements, thresholds and telemetry stay metric.
  The altitude figure still steps one unit at a time, with about a metre of hysteresis in either
  unit.
- Settings › Display › Clock format: Automatic (follows Android's 24-hour setting), 24-hour or
  12-hour for the status bar clock and the Ride sunset time. 12-hour shows the AM/PM marker at half
  size so the time still fits the sunset card.
- The Display card in Settings now mentions units and clock.
- Settings › Advanced no longer lists Navigation, Graphic, Video, Input Settings and Audio (nor the
  Microphone, Keymap and Loading screen pages behind them). Only the menu entries were removed;
  the settings keep their stored values and effect.
- Debug builds: the dashboard demo (formerly Drive demo) now animates the Ride dashboard too —
  speed, lean, g-force and maxima on the screen only, with a DEMO badge. Nothing is measured or
  stored.

## 1.3.16 (2026-11-22)

- First-run setup guide: once the licence, permissions and safety notice are done, the home screen
  shows a QR code for CEONIX Setup on Google Play with three short steps. On Android 10 and later
  the head unit cannot read its own Wi-Fi Direct address and Android Auto does not connect without
  it; CEONIX Setup provides it. The guide returns on each start until the address is set; "Skip"
  stops it after three times, "Remind me later" does not count. Not shown on Android 9 and older,
  where the address is read automatically.
- Settings › Connection › Wi-Fi Setup opens with the same QR card instead of the long explanation.

## 1.3.15 (2026-11-13)

- Drive: a dashboard for cars. Settings › General › Vehicle type › Car turns the home screen's Ride
  card into Drive. Speed on the left; a swipeable centre card with pitch and roll (pitch is the
  road grade, from the barometer or GPS altitude; roll is a 3-second average of the phone's tilt
  against an axis it learns from braking and cornering) or a four-way g-force cross gauge (0.5 g
  full scale); altitude and a heading arrow (GPS course plus gyroscope) on the right. Maxima for
  each direction are kept; a long press offers "Reset maxima" and "Set level here". While Android
  Auto is on screen in car mode, the Drive estimator runs instead of the motorcycle's lean and
  g-force ones. The motorcycle Ride dashboard is unchanged.
- Removed the map and navigation intent filters inherited from upstream (`geo:`,
  `google.navigation:`, `http(s)://maps.google.com`, `NAVIGATE`, `APP_MAPS`): no code handled
  them, so the app only appeared in the chooser for map links, and Google Play reported the
  maps.google.com links as unverifiable deep links.
- Google Play build: Conscrypt is no longer bundled. It was only installed below Android 5.0,
  which the Play build does not support, and Play flagged its native library for 16 KB page
  devices. The sideload build keeps it.
- Google Play build: carries the review access code from 1.3.3.1.

## 1.3.3.1 (2026-11-09)

- Google Play build: an access code for Google Play's app review. Review devices are told the app
  was not bought, so the reviewers only ever saw the purchase screen. A long press on its title
  now asks for a code that is given to the reviewers in Play Console; the app holds only its
  SHA-256 hash. Nothing changes for buyers.

## 1.3.3 (2026-10-28)

- Google Play build: on a head unit with a screen lock, the licence was asked for again after
  every restart. The app starts before the first unlock, when the stored licence cannot be read
  yet; it now waits for the unlock instead of concluding there is none, then starts Android Auto.

## 1.3.2 (2026-10-28)

- Google Play build: fixes the "This copy has been modified" screen shown after installing from
  Google Play on recent Android versions. Google Play's APK carries a signing-key rotation record
  there, so the platform reports a newer Play key as the current signer; the check now accepts
  the proven key history (`PackageManager.hasSigningCertificate`), which a re-signed copy cannot
  fake.

## 1.3.1 (2026-10-28)

- Google Play build only: the purchase is confirmed once with Google Play, on first launch. An
  internet connection is needed only for that one check; after it the app works offline for good.
  Until the purchase is confirmed, a screen explains what to do and Android Auto and Ride stay
  closed. Settings › Info shows when it was confirmed. Builds made from the source code have no
  such check.
- New module `licensing/`: Play licence check (LVL) that verifies Google's RSA signature and keeps
  the signed answer encrypted with an Android Keystore key bound to the device.

## 1.3.0 · CEONIX Setup 3.0 (2026-10-27)

- The apps have new names: **CEONIX Headunit** (was CEONIX Ride) and **CEONIX Setup** (was
  CEONIX Ride Helper). "Ride" is now only the name of the riding dashboard.
- New package names: `com.ceonix.headunit` (Google Play), `com.ceonix.headunit.dev` (built from
  source) and `com.ceonix.setup`. They install next to the old apps, not over them; move your
  settings with Settings › Backup and remove the old app, since two head unit apps cannot run at
  the same time.
- The phone now sees the head unit as "CEONIX Headunit". If Android Auto does not reconnect,
  remove the old head unit from Android Auto's connected cars on the phone and connect again.
- CEONIX Setup: a step-by-step "How to set up" guide with pictures that covers the whole first
  setup (permissions, Bluetooth pairing, finding the head unit). It opens on first launch and from
  the top of the home screen.

## 1.2.32 (2026-10-26)

- New setting, **Stay connected** (Settings › General). When it is off, disconnecting Android Auto
  from the phone keeps it disconnected instead of reconnecting a few seconds later, and Exit on the
  head unit also ends the Wi-Fi Direct link, so the phone no longer shows Android Auto as
  available. Turn the screen off and on, or tap Android Auto on the home screen, to connect again.
  It is on by default, which keeps the previous behaviour.
- The Google Play build has its own package name.

## 1.2.29 (2026-10-13) · first public release

Everything below changed between the fork and the first public release.

### Connection

- Wireless Android Auto without a helper app on the phone is the default. The head unit connects
  on its own when the app starts, when the phone comes into Bluetooth range and when you unlock the
  screen.
- Android 10 and later do not let an app read its own Wi-Fi Direct address, which the phone needs
  to connect. A new **Wi-Fi Setup** screen (Settings › Connection) receives the address from the
  CEONIX Setup app on the phone; it can also be typed in by hand. You do this once.
- A warning appears when the phone was sent the network details but never joined.
- Fixed a crash creating the Wi-Fi Direct group on Android 12 and later.
- Fixed reconnecting after Exit, which could need an app restart.
- Fixed cases where the Bluetooth handshake stopped listening (Bluetooth slow to start at boot, or
  a socket error) and the phone was poked but never connected.
- The phone is poked once at boot instead of several times at once.
- Wi-Fi Direct peer discovery stops once the phone has joined. It kept the radio busy and caused
  stutter and freezes.
- First-time setup no longer rebuilds the Wi-Fi Direct group over and over while the address is
  missing.

### Picture and touch

- New **Interface size** setting (Small / Medium / Large) chooses the resolution and density for
  you. It replaces the manual resolution and DPI settings and the setup wizard.
- Correct aspect ratio and margins on wide screens; the picture is no longer stretched or
  zoomed.
- Fixed touch landing in the wrong place when a session started in the background.
- Fixed video freezing after a decoder restart (an H.264 stream was taken for HEVC).
- Recovery from short link drops: the head unit asks the phone for a fresh picture, shows
  "Reconnecting" after 10 seconds and restarts the session if the picture does not return. After a
  decoder restart it waits for a clean frame instead of showing a smeared picture.

### Android Auto on the head unit

- **Pause** (back button › Pause) returns to the CEONIX home screen while music, calls and
  navigation keep running; the Android Auto button brings the picture back.
- Android Auto no longer takes over the screen while you are on Ride, Apps or Settings. It connects
  in the background and you open it when you want.
- The Exit / Pause dialog has two large, glove-friendly buttons and fits short screens.

### Ride dashboard

- New **Ride** screen: speed from the head unit's GPS, and lean angle from its motion sensors, with
  the maximum left and right lean remembered (long-press resets).
- A third card you swipe between, and the choice is remembered:
  - **G-force**: acceleration and braking, with recorded maxima.
  - **Altitude and sunset**: altitude with a route profile, and the sunset time with a countdown
    and a headlights reminder after dark.
- Lean, g-force and altitude keep being recorded while Android Auto is on screen.
- The last GPS position is remembered, so sunset and altitude appear right away after a cold start.

### Home screen and look

- New Material 3 home screen with four cards: Android Auto, Ride, Apps and Settings.
- Status bar with clock, battery, GPS status (searching, locked, off), a light / dark / automatic
  theme button and a warning when Bluetooth is off.
- **Launcher mode**: use the app as the device's home screen, with a drawer for other apps.
- New logo, app icon (including Android 13 themed icon), splash screen and colour palette.

### Settings

- Settings is reorganised into categories: General, Display, Audio, Connection, Backup, Advanced
  and Info. Low-level connection options moved under Advanced.
- Changes are saved immediately; there is no Save button.
- A permission screen explains each permission and shows what is missing.
- Dark mode settings were simplified. Night mode follows your real location, or fixed hours if no
  location is known yet.
- The open-source licence is shown in Settings › Info.
- 20 languages.
- The Google Play build drops the VPN service and permissions the app does not use.
