# Stillpoint

An original minimalist Android launcher. Written from scratch: it contains no code,
artwork, text files or branding from any other app. No permissions, no libraries.

## Features
- Text-only home screen with clock, date and favourites
- **Custom wallpaper** from any picture on the phone (Android 9 or newer)
- **Today's intention**: one line on the home screen that clears each day
- No trackers, ads, analytics or internet permission
- All-apps list with search; hide and rename (hold an app)
- **Mindful pause**: an 8-second wait before opening apps you choose
- **Daily open limit**: 3, 5, 10 or 20 opens per app
- **Focus session**: 15 to 90 minutes where only favourites and the phone open.
  Ending early takes a 20-second wait.

Limits apply to launches from Stillpoint only. Notifications, recent apps and links
can still open a blocked app.

## Build the APK
**Android Studio:** open this folder, let it sync, then Build > Build APK(s).

**GitHub (no PC tools):** put these files, including `.github`, at the root of a
repository. Open Actions > Build APK, then download `stillpoint-debug-apk`.

Install the APK, press Home and choose Stillpoint. To switch back:
Settings > Apps > Default apps > Home app.

## Status
The rule logic passed 7 checks. The Android app has not been compiled or run.
