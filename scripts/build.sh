#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Android SDK required}}"
BT="$SDK/build-tools/34.0.0"
ANDROID="$SDK/platforms/android-34/android.jar"
VERSION=$(sed -n 's/^version=//p' module/module.prop)
rm -rf out/classes out/dex out/module out/app-classes out/app-dex
rm -f out/logs-unsigned.apk out/logs-aligned.apk out/resources.zip
mkdir -p out/classes out/dex out/module out/app-classes out/app-dex
for f in module/*.sh; do sh -n "$f"; done
sh tests/recovery-test.sh
sh tests/log-reset-test.sh
sh tests/lock-fd-test.sh
sh tests/report-export-test.sh
mkdir -p out/test-classes
javac --release 8 -d out/test-classes app/src/org/onn/hdr10autofix/Diagnostics.java tests/DiagnosticsTest.java
java -cp out/test-classes org.onn.hdr10autofix.DiagnosticsTest
javac --release 8 -d out/classes src/HdrControl.java
"$BT/d8" --min-api 34 --output out/dex out/classes/HdrControl.class
cp module/* out/module/
cp out/dex/classes.dex out/module/hdrcontrol.dex
chmod 755 out/module/service.sh out/module/action.sh
mapfile -d '' -t SOURCES < <(find app/src -name '*.java' -print0)
javac --release 8 -cp "$ANDROID" -d out/app-classes "${SOURCES[@]}"
mapfile -d '' -t CLASSES < <(find out/app-classes -name '*.class' -print0)
"$BT/d8" --lib "$ANDROID" --min-api 26 --output out/app-dex "${CLASSES[@]}"
# Ensure every compiled application class (including anonymous/inner classes)
# is actually defined in the resulting DEX, not just referenced.
"$BT/dexdump" out/app-dex/classes.dex > out/app-dex-descriptors.txt
for CLASS in "${CLASSES[@]}"; do
    DESCRIPTOR="L${CLASS#out/app-classes/}"
    DESCRIPTOR="${DESCRIPTOR%.class};"
    if ! grep -F 'Class descriptor' out/app-dex-descriptors.txt | grep -Fq "'$DESCRIPTOR'"; then
        echo "Missing DEX class: $DESCRIPTOR"; exit 1
    fi
done
"$BT/aapt2" compile --dir app/res -o out/resources.zip
"$BT/aapt2" link -I "$ANDROID" --manifest app/AndroidManifest.xml -o out/logs-unsigned.apk out/resources.zip
(cd out/app-dex && zip -q ../logs-unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/logs-unsigned.apk out/logs-aligned.apk
if [ -n "${APK_KEYSTORE:-}" ]; then
    "$BT/apksigner" sign --ks "$APK_KEYSTORE" --ks-key-alias "${APK_KEY_ALIAS:?}" --ks-pass env:APK_KEY_PASSWORD --key-pass env:APK_KEY_PASSWORD --out "out/onn-hdr10-logs-v$VERSION.apk" out/logs-aligned.apk
else
    rm -f out/test.keystore
    keytool -genkeypair -keystore out/test.keystore -storepass android -keypass android -alias test -keyalg RSA -keysize 2048 -validity 365 -dname "CN=Local Test" -noprompt
    "$BT/apksigner" sign --ks out/test.keystore --ks-pass pass:android --key-pass pass:android --out "out/onn-hdr10-logs-v$VERSION.apk" out/logs-aligned.apk
fi
"$BT/apksigner" verify "out/onn-hdr10-logs-v$VERSION.apk"
cp "out/onn-hdr10-logs-v$VERSION.apk" out/module/companion.apk
(cd out/module && zip -q "../onn-hdr10-autofix-v$VERSION.zip" ./*)
sha256sum out/onn-hdr10-*
