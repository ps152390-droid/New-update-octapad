# Pramod Octapad Pro Instrument Copy

Standalone copy of the `gradle_build` Pro flavor. Its Android application ID is
`com.pramod.octapadpro.real.inst`; Java classes retain the original
`com.pramod.loopmidi` namespace.

## Active Pad parameters

Tap **PARAM** to choose Instrument, Pitch, or Volume. The shared `-` and `+`
buttons affect only the active pad in the selected bank; A+B mode applies the
change to that pad in both banks. **INSTRUMENT DB** opens the bundled sound
series (Chat, Clap, Crash, Kick, OHat, Rim, Snare, and Tom) and can import a
folder of WAV files. Sound assignments are saved with the current kit and bank.

## Firebase and Actions build

Register `com.pramod.octapadpro.real.inst` as an Android app in Firebase.
Provide its matching `google-services.json` contents as the GitHub Actions
secret `PRO_GOOGLE_SERVICES_JSON`. Add the base64-encoded stable debug keystore
as `ANDROID_DEBUG_KEYSTORE_B64`; neither config nor signing key is stored in
this copy. The build workflow runs the `proDebug` flavor and uploads the APK as
`pramod-octapad-pro-instrument-apk`.
