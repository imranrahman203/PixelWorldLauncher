#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"

OUT="$PROJECT_DIR/build"
GEN="$OUT/gen"
OBJ="$OUT/obj"
DEX="$OUT/dex"
RES_DIR="$PROJECT_DIR/app/src/main/res"
MANIFEST="$PROJECT_DIR/app/src/main/AndroidManifest.xml"
SRC_DIR="$PROJECT_DIR/app/src/main/java"
KEYSTORE="$OUT/debug.keystore"
APK_UNSIGNED="$OUT/unsigned.apk"
APK_ALIGNED="$OUT/aligned.apk"
APK_FINAL="$OUT/PixelWorldLauncher.apk"

rm -rf "$OUT"
mkdir -p "$GEN" "$OBJ" "$DEX"

echo "[1/6] Compiling resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$RES_DIR" -o "$OUT/res.zip"

echo "[2/6] Linking resources & generating R.java..."
"$BUILD_TOOLS/aapt2" link \
  -o "$APK_UNSIGNED" \
  -I "$PLATFORM" \
  --manifest "$MANIFEST" \
  --java "$GEN" \
  --auto-add-overlay \
  "$OUT/res.zip"

echo "[3/6] Compiling Java sources..."
find "$SRC_DIR" "$GEN" -name '*.java' > "$OUT/sources.txt"
javac \
  -source 11 -target 11 \
  -classpath "$PLATFORM" \
  -d "$OBJ" \
  @"$OUT/sources.txt"

echo "[4/6] Dexing bytecode with d8..."
find "$OBJ" -name '*.class' > "$OUT/classes.txt"
"$BUILD_TOOLS/d8" \
  --lib "$PLATFORM" \
  --min-api 26 \
  --output "$DEX" \
  $(cat "$OUT/classes.txt")

echo "[5/6] Packaging & zipaligning APK..."
(cd "$DEX" && zip -q "$APK_UNSIGNED" classes.dex)
"$BUILD_TOOLS/zipalign" -f 4 "$APK_UNSIGNED" "$APK_ALIGNED"

echo "[6/6] Signing & verifying APK..."
keytool -genkeypair \
  -keystore "$KEYSTORE" \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Pixel World Launcher,O=Android,C=US" \
  >/dev/null 2>&1

"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --out "$APK_FINAL" \
  "$APK_ALIGNED"

"$BUILD_TOOLS/apksigner" verify --verbose "$APK_FINAL"
ls -lh "$APK_FINAL"
echo "SUCCESS: Built $APK_FINAL"
