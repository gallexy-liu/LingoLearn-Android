#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_JAR:?Set ANDROID_JAR to platforms/android-35/android.jar}"
: "${BUILD_TOOLS:?Set BUILD_TOOLS to Android build-tools 35.0.0 path}"
: "${ECJ_JAR:?Set ECJ_JAR to Eclipse Java compiler 3.38.0 jar}"
out="${BUILD_DIR:-$PWD/build/manual}"
key="${DEBUG_KEYSTORE:-$PWD/build/lingo-debug.keystore}"
mkdir -p "$out/classes" "$out/dex" "$(dirname "$key")"
java -jar "$ECJ_JAR" -1.8 -cp "$ANDROID_JAR" -d "$out/classes" $(find app/src/main/java -name '*.java')
(cd "$out/classes" && zip -q -r "$out/classes.jar" .)
"$BUILD_TOOLS/d8" --min-api 23 --lib "$ANDROID_JAR" --output "$out/dex" "$out/classes.jar"
"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o "$out/res.zip"
sed 's/<manifest /<manifest package="com.gallexy.lingolearn" /' app/src/main/AndroidManifest.xml > "$out/AndroidManifest.xml"
"$BUILD_TOOLS/aapt2" link -o "$out/unsigned.apk" -I "$ANDROID_JAR" --manifest "$out/AndroidManifest.xml" --min-sdk-version 23 --target-sdk-version 35 --version-code 2 --version-name 1.1.0 -A app/src/main/assets "$out/res.zip"
(cd "$out/dex" && zip -q -j "$out/unsigned.apk" classes*.dex)
"$BUILD_TOOLS/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
if [[ ! -f "$key" ]]; then keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Android Debug,O=Gallexy Develop,C=CN' >/dev/null; fi
"$BUILD_TOOLS/apksigner" sign --ks "$key" --ks-pass pass:android --key-pass pass:android --out "$out/LingoLearn-1.1.0.apk" "$out/aligned.apk"
"$BUILD_TOOLS/apksigner" verify --verbose "$out/LingoLearn-1.1.0.apk"
