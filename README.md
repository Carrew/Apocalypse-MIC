# Apocalypse Mic

A minimal native Android app that routes live phone-microphone audio to the current media output. When a Bluetooth A2DP speaker is connected and selected by Android, the app's audio is sent to that speaker.

## What it does
- Captures mono microphone audio at 48 kHz.
- Plays it through Android's normal media output route (including a connected Bluetooth speaker).
- Start / stop controls and an output volume slider.
- No account, network connection, analytics, ads, or cloud service.

## Important limitations
- Bluetooth speaker playback is normally A2DP. It can have noticeable delay; this is a Bluetooth limitation, not a setting this app can fully remove.
- Android chooses the active media output. Pair/connect the speaker in Android Bluetooth settings before pressing Start.
- This first version runs while the app is open. It stops when the activity is closed.
- Keep the phone away from the speaker to reduce acoustic feedback/howling.

## Build an APK
Requirements: JDK 17 or 21, Android SDK Platform 35, Android Build Tools, and Gradle 8.9.

From this folder, run:

```bash
gradle assembleDebug
```

The debug APK will be created at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install it on a connected Android phone with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or copy the APK to the phone and open it to install (allow installs from that file manager if Android asks).
