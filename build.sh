#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/antigravity/LiquidGlassLauncher"
BUILD_DIR="$PROJECT_DIR/build"
SDK="/opt/android-sdk"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"
OUT_APK="/home/antigravity/LiquidGlass-Launcher.apk"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR"/{gen,classes,dex,compiled_res}

echo "[1/6] Compiling resources with aapt2..."
"$BT/aapt2" compile --dir "$PROJECT_DIR/res" -o "$BUILD_DIR/compiled_res/res.zip"

echo "[2/6] Linking resources & generating R.java..."
"$BT/aapt2" link \
    -o "$BUILD_DIR/unsigned.apk" \
    -I "$PLATFORM" \
    --manifest "$PROJECT_DIR/AndroidManifest.xml" \
    --java "$BUILD_DIR/gen" \
    --auto-add-overlay \
    --min-sdk-version 26 \
    --target-sdk-version 35 \
    "$BUILD_DIR/compiled_res/res.zip"

echo "[3/6] Compiling Java sources with javac..."
find "$PROJECT_DIR/src" "$BUILD_DIR/gen" -name "*.java" > "$BUILD_DIR/sources.txt"
javac \
    --release 11 \
    -encoding UTF-8 \
    -cp "$PLATFORM" \
    -Xlint:deprecation \
    -d "$BUILD_DIR/classes" \
    @"$BUILD_DIR/sources.txt"

echo "[4/6] Converting bytecode to DEX with d8..."
find "$BUILD_DIR/classes" -name "*.class" > "$BUILD_DIR/classes.txt"
"$BT/d8" \
    --min-api 26 \
    --lib "$PLATFORM" \
    --output "$BUILD_DIR/dex" \
    $(cat "$BUILD_DIR/classes.txt")

echo "[5/6] Packaging classes.dex & aligning APK..."
cp "$BUILD_DIR/unsigned.apk" "$BUILD_DIR/with_dex.apk"
(cd "$BUILD_DIR/dex" && zip -q -j "$BUILD_DIR/with_dex.apk" classes*.dex)
"$BT/zipalign" -f -p 4 "$BUILD_DIR/with_dex.apk" "$BUILD_DIR/aligned.apk"

echo "[6/6] Signing APK (V1 + V2 + V3)..."
KEYSTORE="$PROJECT_DIR/liquidglass.jks"
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -storepass liquidglass \
        -keypass liquidglass \
        -alias liquidglass \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -dname "CN=LiquidGlass Launcher,OU=UI,O=LiquidGlass,L=IN,ST=IN,C=IN" >/dev/null 2>&1
fi

"$BT/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:liquidglass \
    --key-pass pass:liquidglass \
    --ks-key-alias liquidglass \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "$OUT_APK" \
    "$BUILD_DIR/aligned.apk"

echo "Verifying APK signature..."
"$BT/apksigner" verify --verbose "$OUT_APK" | head -n 12
ls -lh "$OUT_APK"
echo "DONE -> $OUT_APK"
