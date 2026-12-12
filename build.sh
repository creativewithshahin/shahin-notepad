#!/usr/bin/env bash
# Manual build pipeline for Shahin Notepad: aapt2 + javac + d8 + zipalign + apksigner.
# No Gradle, Kotlin or AndroidX required.
set -euo pipefail
cd "$(dirname "$0")"

export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
if [ -z "${JAVA_HOME:-}" ]; then
  if command -v java >/dev/null 2>&1; then
    JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")"
  elif [ -d /usr/lib/jvm/java-17-openjdk-amd64 ]; then
    JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
  fi
fi
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

PLATFORM="$ANDROID_HOME/platforms/android-34"
BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$PLATFORM/android.jar"
AAPT2="$BUILD_TOOLS/aapt2"
D8="$BUILD_TOOLS/d8"
ZIPALIGN="$BUILD_TOOLS/zipalign"
APKSIGNER="$BUILD_TOOLS/apksigner"

for f in "$ANDROID_JAR" "$AAPT2" "$D8" "$ZIPALIGN" "$APKSIGNER"; do
  [ -e "$f" ] || { echo "Missing: $f" >&2; echo "Install Android SDK platform 34 + build-tools 34.0.0 first (see README)." >&2; exit 1; }
done
command -v javac >/dev/null || { echo "javac not found; install OpenJDK 17." >&2; exit 1; }

rm -rf build/gen build/classes build/dex build/compiled.zip \
       build/unsigned.apk build/aligned.apk
mkdir -p build/gen build/classes build/dex

echo "==> Compiling resources"
"$AAPT2" compile --dir res -o build/compiled.zip

echo "==> Linking APK"
"$AAPT2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  -A assets \
  --java build/gen \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 2 --version-name 2.0 \
  build/compiled.zip

echo "==> Compiling Java"
find src build/gen -name '*.java' > build/sources.txt
javac -source 17 -target 17 -encoding UTF-8 \
  -classpath "$ANDROID_JAR" -d build/classes @build/sources.txt

echo "==> Dexing"
# shellcheck disable=SC2046
"$D8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')

echo "==> Packaging classes.dex"
(cd build/dex && zip -q ../unsigned.apk classes.dex)

echo "==> Aligning"
"$ZIPALIGN" -f 4 build/unsigned.apk build/aligned.apk

KEYSTORE=build/debug.keystore
if [ ! -f "$KEYSTORE" ]; then
  echo "==> Generating debug keystore"
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=ShahinNotes,C=BD" >/dev/null 2>&1
fi

echo "==> Signing (debug)"
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out ShahinNotepad-v2.apk build/aligned.apk

echo "==> Verifying"
"$ZIPALIGN" -c 4 ShahinNotepad-v2.apk && echo "zipalign: OK"
"$APKSIGNER" verify --verbose ShahinNotepad-v2.apk
"$BUILD_TOOLS/aapt" dump badging ShahinNotepad-v2.apk | head -5
ls -lh ShahinNotepad-v2.apk
sha256sum ShahinNotepad-v2.apk
echo "Done: $(pwd)/ShahinNotepad-v2.apk"
