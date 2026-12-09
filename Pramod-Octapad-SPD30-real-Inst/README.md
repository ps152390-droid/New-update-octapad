# Pramod Octapad SPD-30 Instrument Copy

Standalone Android project based on the Octapad Pro runtime. The application ID
is `com.pramod.octapadspd30.real.inst`; Java classes retain the existing
`com.pramod.loopmidi` namespace so the copied runtime and resource references
remain unchanged.

The `pro` flavor uses the same `allowedApps/pro` Firebase access as Octapad Pro
and bundles drum sounds only. Loop audio assets are not included.

## Active Pad parameters

Tap **PARAM** to choose Instrument, Pitch, or Volume. The shared `-` and `+`
buttons affect only the active pad in the selected bank; A+B mode applies the
change to that pad in both banks. **INSTRUMENT DB** opens the bundled sound
series (Chat, Clap, Crash, Kick, OHat, Rim, Snare, and Tom) and can import a
folder of WAV files. Sound assignments are saved with the current kit and bank.

## Firebase setup

Register `com.pramod.octapadspd30.real.inst` as an Android app in the existing
`pramod-octapad-loop` Firebase project, add the debug signing SHA-1, and place
that app's downloaded `google-services.json` in `app/`. The matching config
and signing key are not stored in this copy. For GitHub Actions, add its config
contents as `SPD30_GOOGLE_SERVICES_JSON` and the base64-encoded debug keystore
as `ANDROID_DEBUG_KEYSTORE_B64`.

## Build

From this directory, run:

```sh
gradle :app:assembleProDebug
```

The workflow uploads the APK as `pramod-octapad-spd30-instrument-apk`.
