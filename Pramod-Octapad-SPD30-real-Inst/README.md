# Pramod Octapad SPD-30 Instrument Copy

Standalone Android project based on the Octapad Pro runtime. The application ID
is `com.pramod.octapadspd30.real.inst`; Java classes retain the existing
`com.pramod.loopmidi` namespace so the copied runtime and resource references
remain unchanged.

The `pro` flavor requires the separate `allowedApps/spd30Instrument` Firebase
grant. It bundles the SPD-20 instrument-series database and drum sounds; loop
audio assets are not included.

## Active Pad parameters

The kit number is shared by Banks A and B. Pad instruments, pitch, volume, and
delay settings are stored separately per bank. The `-` and `+` buttons are
shared controls; holding either repeats and accelerates. They start in
**Kit Change** mode; choose **INST**, **PITCH**, or **VOL** to edit the active
pad. **DLY** and **DECAY** are independent per-pad toggles; selecting another
pad never enables either automatically. When enabled, the active effect takes
priority for the shared `-`/`+` controls: delay changes echo spacing, while
Decay changes the selected pad's release from 0 to 2000 ms. Releasing a touch,
keyboard key, or MIDI note fades that pad through the audio engine. Pitch edits
are sent to active voices immediately and retained for the next hit.
**EXIT** returns to kit changes. **INST** opens a series picker with the
**Roland SPD-20 Wav Ton All Series (704 sounds)** option and 16 individual
sound categories, plus the existing built-in series and folder import. The
first SPD-20 database load extracts about 100 MiB into app storage. The LCD
keeps its existing dimensions and shows the selected series initial, active
bank, and pad on its first line. The full instrument filename and its position
in that series appear in larger scrolling text on the next line.
Edits remain scoped to the current pad and selected bank; A+B applies to that
pad in both banks. Kit-folder exports include separate A/B instruments and
per-bank volume, pitch, delay, and Decay settings. The LCD uses larger bold text
without changing its dimensions. The bundled 25 preset definitions stay
unchanged; pad edits are persisted separately in per-kit preferences.

## Firebase setup

Register `com.pramod.octapadspd30.real.inst` as an Android app in the existing
`pramod-octapad-loop` Firebase project, add the debug signing SHA-1, and place
that app's downloaded `google-services.json` in `app/`. The matching config
is not stored in this copy. For GitHub Actions, add its config contents as
`SPD30_GOOGLE_SERVICES_JSON` and the Base64-encoded PKCS12 signing keystore as
`ANDROID_DEBUG_KEYSTORE_B64`. Optional `ANDROID_DEBUG_KEYSTORE_PASSWORD`,
`ANDROID_DEBUG_KEY_ALIAS`, and `ANDROID_DEBUG_KEY_PASSWORD` secrets default
to `android`, `androiddebugkey`, and `android`. The workflow prints the
keystore's SHA-1 fingerprint before building.

## Build

From this directory, run:

```sh
gradle :app:assembleProDebug
```

The workflow uploads the APK as `pramod-octapad-spd30-instrument-apk`.
