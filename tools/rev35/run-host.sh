#!/usr/bin/env bash
# Host-only JDBC harness. Use the classes from a successful inspection compilation.
set -euo pipefail
cd "$(dirname "$0")/../.."
directory="$PWD/tools/r344/testing/jdbc"
jars="${GRADLE_USER_HOME:?}/caches/modules-2/files-2.1"
junit=$(find "$jars/junit/junit/4.13.2" -name 'junit-4.13.2.jar' -print -quit)
hamcrest=$(find "$jars/org.hamcrest/hamcrest-core" -name 'hamcrest-core-1.3.jar' -print -quit)
base="${REV35_CLASSES:-$PWD/app/build/intermediates/javac/inspection/compileInspectionJavaWithJavac/classes}"
test -f "$base/com/ethk3/novaonepro/RuntimeEventLedgerR926.class"
resources="$PWD/app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/inspection/processInspectionResources/R.jar"
HOST_CASE_CP="${REV35_PATCH_DIR:+$REV35_PATCH_DIR:}$base:$resources:$junit:$hamcrest:${ANDROID_HOME:?}/platforms/android-36/android.jar"
# Instrumented case classes may use AndroidJUnit4 annotations. Runner executes
# their bodies on JDBC only. No instrumented coverage is credited here.
annotation=$(find "$GRADLE_USER_HOME/caches" -name 'junit-1.2.1-api.jar' -print -quit)
if [[ -n "$annotation" ]];then HOST_CASE_CP+=":$annotation";fi
# Recompiling storage owners also resolves the API-level annotation on directory readers.
androidx="$jars/androidx.annotation/annotation-jvm/1.7.0-beta01/920472d40adcdef5e18708976b3e314f9a636fcd/annotation-jvm-1.7.0-beta01.jar"
kotlin="$jars/org.jetbrains.kotlin/kotlin-stdlib/1.8.20/e72fc5e03ec6c064c678a6bd0d955c88d55b0c4a/kotlin-stdlib-1.8.20.jar"
if [[ -r "$androidx" && -n "${REV35_COMPILE:-}" ]];then
  HOST_CASE_CP+=":$androidx"
  if [[ -r "$kotlin" ]];then HOST_CASE_CP+=":$kotlin";fi
fi
source "$directory/compile.sh"
# Optional AOSP JSON from org.robolectric:android-all:14-robolectric-10818077.
# Keep Android's native runtime and storage APIs off the host classpath.
if [[ -n "${REV35_ANDROID_JAR:-}" ]];then
  echo "6be2218c6a53fe3c57bc22ebdc723edcb7270a8a6f187545708aa5c0ed813977  $REV35_ANDROID_JAR" | sha256sum -c -
  # The two report readers build SELECT statements with this pure Android
  # utility. The platform android.jar method throws Stub at runtime.
  unzip -qo "$REV35_ANDROID_JAR" 'org/json/*.class' 'android/database/sqlite/SQLiteQueryBuilder*.class' 'android/text/TextUtils*.class' -d "$out"
fi
if [[ -n "${REV35_COMPILE:-}" ]];then
  javac -proc:none -encoding UTF-8 -cp "$cp" -d "${REV35_PATCH_DIR:-$out}" @"$REV35_COMPILE"
fi
files=()
cases=()
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$out" tools/rev35/host/android/system/*.java
for name;do
  if [[ "$name" == --fixture=* ]];then name="${name#--fixture=}";else cases+=("$name");fi
  file="tools/rev35/${name//.//}.java"
  if [[ ! -f "$file" ]];then file="app/src/test/java/com/ethk3/novaonepro/${name//.//}.java";fi
  if [[ ! -f "$file" ]];then file="app/src/androidTest/java/com/ethk3/novaonepro/${name//.//}.java";fi
  files+=("$file")
done
javac -proc:none -encoding UTF-8 -cp "$out:$cp" -d "$out" "${files[@]}"
runtime=()
# Match the original Gradle module directory for tests that read module assets.
# Do not change the root used to resolve or compile the production sources.
if [[ "${REV35_TEST_PROJECT:-}" == app ]]; then
  runtime+=("-Duser.dir=$PWD/app")
fi
if [[ -n "${REV35_JFR:-}" ]]; then
  runtime+=("-XX:StartFlightRecording=filename=${REV35_JFR},settings=profile,maxsize=64m,dumponexit=true")
fi
java "${runtime[@]}" -Xmx2200m -cp "$out:$cp:$PWD/app/src/test/resources" Runner "${cases[@]}"
