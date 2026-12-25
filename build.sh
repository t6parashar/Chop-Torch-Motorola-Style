#!/bin/bash
# Usage: ANDROID_JAR=/path/android.jar ./build.sh   (needs JDK, aapt, zipalign, apksigner, dalvik-exchange)
# Signs with choptorch.keystore, whose password is in keystore.pass. Keep both private and never commit them.
# Updates install over the old app, and keep its settings, only when signed with the same key.
# Without them a new key is made: fine for your own build, but it cannot update someone else's.
set -euo pipefail
cd "$(dirname "$0")"; : "${ANDROID_JAR:?}"
if [ ! -f choptorch.keystore ]; then
  (umask 077; head -c 24 /dev/urandom | base64 | tr -d '/+=' > keystore.pass)
  keytool -genkeypair -keystore choptorch.keystore -storepass:file keystore.pass -alias k \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Chop Torch"
fi
B=$(mktemp -d); mkdir -p $B/gen $B/cls
# The licences travel inside the app too.
cp -r assets $B/assets; mkdir -p $B/assets/licenses; cp LICENSE NOTICE licenses/* $B/assets/licenses/
aapt package -0 arsc -f -m -J $B/gen -M AndroidManifest.xml -S res -A $B/assets -I "$ANDROID_JAR" -F $B/u.apk
javac -nowarn -encoding UTF-8 --release 8 -cp "$ANDROID_JAR" -d $B/cls $(find src $B/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=$B/classes.dex $B/cls
(cd $B && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 $B/u.apk $B/a.apk
apksigner sign --ks choptorch.keystore --ks-pass file:keystore.pass --out ChopTorch.apk $B/a.apk
rm -rf $B; ls -l ChopTorch.apk
