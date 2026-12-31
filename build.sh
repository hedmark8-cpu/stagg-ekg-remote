#!/bin/sh
set -e
J=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out; mkdir -p out/classes
: "${KEYSTORE_PASS:?Set KEYSTORE_PASS first}"
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname CN=stagg
javac -nowarn --release 8 -cp $J -d out/classes src/app/stagg/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/classes
aapt package -f -M AndroidManifest.xml -I $J -S res -0 arsc -F out/u.apk
(cd out && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 out/u.apk out/a.apk
apksigner sign --ks key.jks --ks-pass env:KEYSTORE_PASS --min-sdk-version 26 --out out/stagg-kettle.apk out/a.apk
apksigner verify out/stagg-kettle.apk && echo BUILT
