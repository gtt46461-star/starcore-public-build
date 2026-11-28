#!/usr/bin/env bash
set -euo pipefail
src="$(cd "$(dirname "$0")" && pwd)"
out="$(mktemp -d "${RUNNER_TEMP:-/tmp}/r344-reader-XXXXXX")"
bt="$ANDROID_HOME/build-tools/36.0.0"
jar="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir "$out/classes" "$out/dex"
"$bt/aapt2" link -I "$jar" --manifest "$src/AndroidManifest.xml" -o "$out/reader.apk"
javac --release 8 -classpath "$jar" -d "$out/classes" "$src/ReadReport.java"
"$bt/d8" --min-api 26 --lib "$jar" --output "$out/dex" "$out/classes/org/starcore/testreader/ReadReport.class"
(cd "$out/dex" && zip -q "$out/reader.apk" classes.dex)
"$bt/zipalign" -f 4 "$out/reader.apk" "$out/aligned.apk"
keytool -genkeypair -keystore "$out/fixture.p12" -alias fixture -storepass android -keypass android -keyalg RSA -dname CN=EmulatorTestReader -validity 2 >/dev/null 2>&1
"$bt/apksigner" sign --ks "$out/fixture.p12" --ks-pass pass:android --out "$out/test-reader.apk" "$out/aligned.apk"
printf '%s\n' "$out/test-reader.apk"
