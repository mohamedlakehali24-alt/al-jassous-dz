#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/antigravity/AlJassousDZ"
SDK_DIR="/opt/android-sdk"
BUILD_TOOLS="$SDK_DIR/build-tools/35.0.0"
ANDROID_JAR="$SDK_DIR/platforms/android-35/android.jar"

SRC_DIR="$PROJECT_DIR/app/src/main/java"
RES_DIR="$PROJECT_DIR/app/src/main/res"
ASSETS_DIR="$PROJECT_DIR/app/src/main/assets"
MANIFEST="$PROJECT_DIR/app/src/main/AndroidManifest.xml"

BUILD_DIR="$PROJECT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
CLASSES_DIR="$BUILD_DIR/classes"
DEX_DIR="$BUILD_DIR/dex"
RES_ZIP="$BUILD_DIR/compiled_res.zip"
UNALIGNED_APK="$BUILD_DIR/app-unaligned.apk"
ALIGNED_APK="$BUILD_DIR/app-aligned.apk"
KEYSTORE="$PROJECT_DIR/aljassous-release.jks"
OUT_APK="$PROJECT_DIR/AlJassousDZ.apk"

rm -rf "$BUILD_DIR"
mkdir -p "$GEN_DIR" "$CLASSES_DIR" "$DEX_DIR"

echo "1) Compiling Android resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$RES_DIR" -o "$RES_ZIP"

echo "2) Linking resources and generating R.java..."
"$BUILD_TOOLS/aapt2" link \
  -o "$UNALIGNED_APK" \
  -I "$ANDROID_JAR" \
  --manifest "$MANIFEST" \
  --java "$GEN_DIR" \
  -A "$ASSETS_DIR" \
  --auto-add-overlay \
  "$RES_ZIP"

echo "3) Compiling Java sources (Java 8 bytecode for Android 7+ compatibility)..."
JAVA_FILES=$(find "$SRC_DIR" "$GEN_DIR" -name "*.java")
javac --release 8 \
  -encoding UTF-8 \
  -cp "$ANDROID_JAR" \
  -d "$CLASSES_DIR" \
  $JAVA_FILES

echo "4) Dexing classes with d8..."
CLASS_FILES=$(find "$CLASSES_DIR" -name "*.class")
"$BUILD_TOOLS/d8" \
  --release \
  --min-api 24 \
  --lib "$ANDROID_JAR" \
  --output "$DEX_DIR" \
  $CLASS_FILES

echo "5) Packaging classes.dex into APK..."
(cd "$DEX_DIR" && zip -u "$UNALIGNED_APK" classes.dex)

echo "6) Zip-aligning APK..."
"$BUILD_TOOLS/zipalign" -f -p 4 "$UNALIGNED_APK" "$ALIGNED_APK"

echo "7) Signing APK (v1 + v2 + v3 schemes)..."
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair \
    -v \
    -keystore "$KEYSTORE" \
    -alias aljassous \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -storepass aljassous2026 \
    -keypass aljassous2026 \
    -dname "CN=AlJassousDZ, OU=Games, O=AlJassousDZ, L=Algiers, ST=Algiers, C=DZ"
fi

"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias aljassous \
  --ks-pass pass:aljassous2026 \
  --key-pass pass:aljassous2026 \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out "$OUT_APK" \
  "$ALIGNED_APK"

echo "8) Verifying APK signature..."
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs "$OUT_APK"

echo "9) Checking APK size and contents..."
ls -lh "$OUT_APK"
echo "DONE: $OUT_APK"
