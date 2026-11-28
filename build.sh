#!/usr/bin/env bash
# Builds Epic OS into a signed, installable APK using the Android SDK
# command line tools (aapt2 + javac + d8 + zipalign + apksigner).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/android-sdk}}"
JDK="${JAVA_HOME:-$HOME/tools/jdk}"
BUILD_TOOLS="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"

export JAVA_HOME="$JDK"
export PATH="$JDK/bin:$PATH"

if [ ! -x "$BUILD_TOOLS/aapt2" ]; then
  echo "Android build-tools not found in $BUILD_TOOLS" >&2
  exit 1
fi
if [ ! -f "$PLATFORM" ]; then
  echo "android.jar not found at $PLATFORM" >&2
  exit 1
fi

SRC="$ROOT/app/src/main"
OUT="$ROOT/build"
DIST="$ROOT/dist"
PKG="com.bouncerz.ui"
VERSION_NAME="1.86"
VERSION_CODE="90"

rm -rf "$OUT"
mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$OUT/dex" "$DIST"

echo "==> generating icons"
python3 "$ROOT/tools/make_icons.py"

echo "==> compiling resources"
"$BUILD_TOOLS/aapt2" compile --dir "$SRC/res" -o "$OUT/res"

echo "==> linking resources"
"$BUILD_TOOLS/aapt2" link \
  -o "$OUT/app-unsigned.apk" \
  -I "$PLATFORM" \
  --manifest "$SRC/AndroidManifest.xml" \
  --java "$OUT/gen" \
  --min-sdk-version 24 \
  --target-sdk-version 34 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME" \
  --auto-add-overlay \
  -R "$OUT"/res/*.flat

echo "==> compiling java"
find "$SRC/java" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -encoding UTF-8 --release 8 -nowarn \
  -classpath "$PLATFORM" \
  -d "$OUT/classes" \
  @"$OUT/sources.txt"

echo "==> dexing"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$BUILD_TOOLS/d8" --lib "$PLATFORM" --min-api 24 --release \
  --output "$OUT/dex" \
  @"$OUT/classes.txt"

echo "==> packaging"
cp "$OUT/app-unsigned.apk" "$OUT/app.apk"
(cd "$OUT/dex" && zip -q -X "$OUT/app.apk" classes.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT/app.apk" "$OUT/app-aligned.apk"

KEYSTORE="$ROOT/keystore/bouncerz-release.keystore"
if [ ! -f "$KEYSTORE" ]; then
  echo "==> creating debug signing key"
  mkdir -p "$ROOT/keystore"
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass bouncerz -keypass bouncerz \
    -alias bouncerz \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Bouncerz UI, O=Bouncerz, C=US" >/dev/null
fi

echo "==> signing"
APK="$DIST/EpicOS-$VERSION_NAME.apk"
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:bouncerz \
  --key-pass pass:bouncerz \
  --ks-key-alias bouncerz \
  --min-sdk-version 24 \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --out "$APK" \
  "$OUT/app-aligned.apk"

"$BUILD_TOOLS/apksigner" verify --print-certs "$APK" | head -6
echo
echo "APK: $APK"
ls -lh "$APK"
