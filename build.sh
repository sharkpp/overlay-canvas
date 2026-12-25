#!/bin/bash
# OverlayCanvas manual build: aapt2 -> javac -> d8 -> zipalign -> apksigner
# Same pipeline as scoot-back-app/build.sh (no Gradle, no external libraries;
# the shared ui-kit sources are compiled in from vendor/android-ui-kitchen-sink/ui-kit/src (git submodule, v0.3.2))
set -euo pipefail

export JAVA_HOME="$HOME/workspace/tools/jdk17"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="$HOME/workspace/tools/android-sdk"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
PROJ="$HOME/workspace/overlay-canvas"
# ui-kit comes from the android-ui-kitchen-sink git submodule.
if [ ! -d "$PROJ/vendor/android-ui-kitchen-sink/ui-kit/src" ]; then
    echo "ui-kit submodule が初期化されていません。git submodule update --init を実行してください" >&2
    exit 1
fi
BUILD="$PROJ/build"
rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex"

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir "$PROJ/res" -o "$BUILD/compiled.zip"

echo "== aapt2 link =="
"$BT/aapt2" link -o "$BUILD/unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$PROJ/AndroidManifest.xml" \
    --min-sdk-version 26 --target-sdk-version 34 \
    "$BUILD/compiled.zip"

echo "== javac =="
javac -source 8 -target 8 -encoding UTF-8 \
    -cp "$ANDROID_JAR" -d "$BUILD/classes" \
    $(find "$PROJ/src" "$PROJ/vendor/android-ui-kitchen-sink/ui-kit/src" -name '*.java')

echo "== d8 =="
"$BT/d8" --release --lib "$ANDROID_JAR" \
    --output "$BUILD/dex" $(find "$BUILD/classes" -name '*.class')

echo "== add classes.dex =="
cd "$BUILD/dex"
zip -q "$BUILD/unsigned.apk" classes.dex
cd "$PROJ"

echo "== zipalign =="
"$BT/zipalign" -p -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

echo "== keystore (debug) =="
if [ ! -f "$PROJ/debug.keystore" ]; then
  keytool -genkeypair -keystore "$PROJ/debug.keystore" \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android \
    -dname "CN=Android Debug,O=Android,C=US"
fi

APK="$PROJ/overlaycanvas.apk"

echo "== apksigner sign =="
"$BT/apksigner" sign \
    --ks "$PROJ/debug.keystore" --ks-pass pass:android \
    --key-pass pass:android --ks-key-alias androiddebugkey \
    --out "$APK" "$BUILD/aligned.apk"

echo "== verify =="
"$BT/apksigner" verify --print-certs "$APK"
"$BT/aapt2" dump badging "$APK" | head -20 || true
ls -la "$APK"
echo "BUILD OK"
