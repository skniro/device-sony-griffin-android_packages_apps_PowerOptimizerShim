#!/bin/bash
# Build the jp.co.sony.mc.poprovider replacement APK.
# Run from Git Bash on the PC. Requires Android build-tools 35 and JDK 17.
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="/c/Users/T/AppData/Local/Android/Sdk"
BT="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
JAVAC="/c/Program Files/Java/jdk-17/bin/javac.exe"
export JAVA_HOME="C:\\Program Files\\Java\\jdk-17"

OUT="$ROOT/build"
CLASSES="$OUT/classes"
DEX="$OUT/dex"
rm -rf "$OUT"
mkdir -p "$CLASSES" "$DEX"

echo "== javac"
"$JAVAC" -source 8 -target 8 -Xlint:-options \
    -classpath "$ANDROID_JAR" \
    -d "$CLASSES" \
    $(find "$ROOT/src" -name '*.java')

echo "== d8"
"$BT/d8.bat" --release --min-api 30 --lib "$ANDROID_JAR" \
    --output "$DEX" \
    $(find "$CLASSES" -name '*.class')

echo "== aapt package (manifest only)"
"$BT/aapt.exe" package -f -M "$ROOT/AndroidManifest.xml" \
    -I "$ANDROID_JAR" -F "$OUT/PoProviderShim-unsigned.apk"

echo "== add classes.dex"
(cd "$DEX" && "$BT/aapt.exe" add -f "$OUT/PoProviderShim-unsigned.apk" classes.dex)

echo "== zipalign"
"$BT/zipalign.exe" -f 4 "$OUT/PoProviderShim-unsigned.apk" "$OUT/PoProviderShim-aligned.apk"

echo "== sign"
"$BT/apksigner.bat" sign \
    --ks "$ROOT/../../testkey.keystore" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --ks-key-alias testkey \
    --min-sdk-version 30 \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "$OUT/PoProviderShim.apk" \
    "$OUT/PoProviderShim-aligned.apk"

echo "== verify"
"$BT/apksigner.bat" verify --print-certs "$OUT/PoProviderShim.apk"
ls -l "$OUT/PoProviderShim.apk"
sha256sum "$OUT/PoProviderShim.apk"
