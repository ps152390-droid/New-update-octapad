# Pramod Octapad Pro Instrument Copy

Standalone copy of the `gradle_build` Pro flavor. Its Android application ID is
`com.pramod.octapadpro.real.inst`; Java classes retain the original
`com.pramod.loopmidi` namespace.

The instrument APK requires the separate `allowedApps/proInstrument` Firebase
grant.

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

## Firebase and Actions build

Register `com.pramod.octapadpro.real.inst` as an Android app in Firebase.
Provide its matching `google-services.json` contents as the GitHub Actions
secret `PRO_GOOGLE_SERVICES_JSON`. Configure `ANDROID_DEBUG_KEYSTORE_B64` with
the Base64-encoded PKCS12 signing keystore. Optional
`ANDROID_DEBUG_KEYSTORE_PASSWORD`, `ANDROID_DEBUG_KEY_ALIAS`, and
`ANDROID_DEBUG_KEY_PASSWORD` secrets default to `android`, `androiddebugkey`,
and `android`. The workflow prints the keystore's SHA-1 fingerprint before
building. The build workflow runs the `proDebug` flavor and uploads the APK as
`pramod-octapad-pro-instrument-apk`.
