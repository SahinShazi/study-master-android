#!/usr/bin/env bash
set -euo pipefail

PROJ_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$PROJ_DIR/.." && pwd)"
SECRETS_FILE="$ROOT_DIR/secrets.env"
if [ ! -f "$SECRETS_FILE" ]; then
  echo "ERROR: Missing $SECRETS_FILE. Copy secrets.env.example -> secrets.env and fill your keys."
  exit 1
fi
# shellcheck disable=SC1090
source "$SECRETS_FILE"

ANDROID_JAR="${ANDROID_JAR:-$HOME/.android-sdk/platforms/android-34/android.jar}"
BUILD_DIR="$TMPDIR/sm_admin_build"
KEYSTORE="$ROOT_DIR/private-keys/sm_admin.jks"
OUT_APK="$ROOT_DIR/downloads/StudyMaster_Admin.apk"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/gen/com/studymaster/admin/data" "$BUILD_DIR/classes" "$BUILD_DIR/dex" "$ROOT_DIR/downloads" "$ROOT_DIR/private-keys"

cat > "$BUILD_DIR/gen/com/studymaster/admin/data/Secrets.java" <<EOF
package com.studymaster.admin.data;
public final class Secrets {
    public static final String FIREBASE_API_KEY = "$FIREBASE_API_KEY";
    public static final String FIREBASE_RTDB_URL = "$FIREBASE_RTDB_URL";
    public static final String DEFAULT_ADMIN_EMAIL = "$DEFAULT_ADMIN_EMAIL";
    public static final String DEFAULT_ADMIN_PASSWORD = "$DEFAULT_ADMIN_PASSWORD";
    private Secrets() {}
}
EOF

echo "[1/6] Compiling Admin resources..."
aapt2 compile --dir "$PROJ_DIR/res" -o "$BUILD_DIR/res.zip"

echo "[2/6] Linking Admin resources & assets..."
aapt2 link \
  -o "$BUILD_DIR/unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$PROJ_DIR/AndroidManifest.xml" \
  --java "$BUILD_DIR/gen" \
  -A "$PROJ_DIR/assets" \
  "$BUILD_DIR/res.zip" \
  --auto-add-overlay

echo "[3/6] Compiling Admin Java sources..."
mapfile -t JAVA_FILES < <(find "$BUILD_DIR/gen" "$PROJ_DIR/src" -name "*.java" | sort)
javac --release 8 -encoding UTF-8 \
  -cp "$ANDROID_JAR" \
  -d "$BUILD_DIR/classes" \
  "${JAVA_FILES[@]}"

echo "[4/6] Converting bytecode to DEX with d8..."
mapfile -t CLASS_FILES < <(find "$BUILD_DIR/classes" -name "*.class" | sort)
d8 --min-api 24 \
  --lib "$ANDROID_JAR" \
  --output "$BUILD_DIR/dex" \
  "${CLASS_FILES[@]}"

echo "[5/6] Packaging classes.dex into Admin APK..."
(cd "$BUILD_DIR/dex" && jar -uf "$BUILD_DIR/unsigned.apk" classes.dex)

if [ ! -f "$KEYSTORE" ]; then
  echo "[*] Generating Admin signing keystore..."
  keytool -genkeypair \
    -keystore "$KEYSTORE" \
    -storepass "$ADMIN_KEYSTORE_PASS" \
    -keypass "$ADMIN_KEYSTORE_PASS" \
    -alias "$ADMIN_KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Study Master Admin, OU=Admin, O=StudyMaster, L=Dhaka, S=Dhaka, C=BD"
fi

echo "[6/6] Aligning Admin APK with zipalign..."
ALIGNED_APK="$BUILD_DIR/unsigned.apk"
if python3 "$PROJ_DIR/zipalign.py" "$BUILD_DIR/unsigned.apk" "$BUILD_DIR/aligned.apk" 2>/dev/null; then
  ALIGNED_APK="$BUILD_DIR/aligned.apk"
else
  echo "  zipalign.py failed, signing unaligned APK"
fi

echo "[+] Signing Admin APK..."
apksigner sign \
  --ks "$KEYSTORE" \
  --ks-pass "pass:$ADMIN_KEYSTORE_PASS" \
  --key-pass "pass:$ADMIN_KEYSTORE_PASS" \
  --ks-key-alias "$ADMIN_KEY_ALIAS" \
  --out "$OUT_APK" \
  "$ALIGNED_APK"

apksigner verify --verbose "$OUT_APK"
rm -rf "$BUILD_DIR"
ls -lh "$OUT_APK"
