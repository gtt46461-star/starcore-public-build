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
HOST_CASE_CP="$base:$junit:$hamcrest:${ANDROID_HOME:?}/platforms/android-36/android.jar"
source "$directory/compile.sh"
if [[ -n "${REV35_COMPILE:-}" ]];then
  javac -proc:none -encoding UTF-8 -cp "$cp" -d "$out" @"$REV35_COMPILE"
fi
files=()
for name;do
  file="tools/rev35/${name//.//}.java"
  if [[ ! -f "$file" ]];then file="app/src/test/java/com/ethk3/novaonepro/${name//.//}.java";fi
  files+=("$file")
done
javac -proc:none -encoding UTF-8 -cp "$out:$cp" -d "$out" "${files[@]}"
java -Xmx2200m -cp "$out:$cp" Runner "$@"
