# Chop Torch

Chop your phone twice to turn the torch on. Chop twice again to turn it off. Works with the screen off.
English, हिन्दी, मराठी, ਪੰਜਾਬੀ, தமிழ், తెలుగు. Android 10 or newer.

## Privacy

No internet permission, no ads, no tracking. Motion data is used on the phone and never saved.

| Permission | Why |
|---|---|
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE | Watch for a chop in the background |
| WAKE_LOCK | Watch for a chop with the screen off |
| VIBRATE | Buzz when the torch changes |
| RECEIVE_BOOT_COMPLETED | Start again after a restart or an update |
| REQUEST_IGNORE_BATTERY_OPTIMIZATIONS | Ask that battery saving does not stop it |

## Build

Needs a JDK, aapt, zipalign, apksigner, dalvik-exchange and an Android 14 `android.jar`:

    ANDROID_JAR=/path/android.jar ./build.sh

The first build makes your own signing key. Never commit `choptorch.keystore` or `keystore.pass`.

## Translations

Each language is one file: `res/values-<code>/strings.xml`. The fonts hold only the letters in use, so after adding
new letters make the subset again from the full Anek fonts; until then Android shows them in the system font.

## License

The app's code, pictures and translations are under the Apache License 2.0: see LICENSE and NOTICE.
The Anek fonts in `assets/fonts` are not: they are under the SIL Open Font License 1.1, see `licenses/Anek-OFL.txt`.

Not made or endorsed by Motorola or Anthropic.
