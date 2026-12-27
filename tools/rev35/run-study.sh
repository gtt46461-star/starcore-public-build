#!/usr/bin/env bash
# Independent Rev35 integration fixture. Keep W07 and the Android instrumentation
# suite separate. Production classes always match the clean inspection APK.
set -euo pipefail
study=${1:?catalog, pair, owner, foundry, graph, origins, learner, crowded or handoff, atom, atomlive, registered, diagnostics, rolling, neural, displays, bindings, tables, uses, legacy, cache, objects, visits, removal or installed}
case "$study" in catalog|pair|owner|foundry|graph|origins|learner|crowded|handoff|atom|atomlive|registered|diagnostics|rolling|neural|displays|bindings|tables|uses|legacy|cache|objects|visits|removal|installed) ;; *) exit 2 ;; esac
here=$(cd "$(dirname "$0")" && pwd)
entry=CatalogOwnerR35Host
flags=()
case "$study" in
  diagnostics)
    entry=InspectionReport35Host
    # No application data is modified. The native fixture writes only to a fresh copy.
    input=$(realpath -e "${2:?path to an isolated 414 fixture database required}")
    test -s "$input"
    mkdir -m 700 -- "${3:?new output directory required}"
    REV35_REPORT_DIR=$(realpath -e "$3")
    export REV35_REPORT_DIR REV35_EXPECT_HEALTHY=1
    sha256sum "$input" > "$REV35_REPORT_DIR/input.sha256"
    git rev-parse HEAD > "$REV35_REPORT_DIR/head"
    flags+=("-Dr35.input=$input" "-Dr35.migrate=${R35_MIGRATE:-true}" -Dr35.service=true)
    ;;
  rolling) entry=RollingTurn35Host ;;
  neural) entry=NeuralReceipt35Host ;;
  displays) entry=DisplaySources35Host ;;
  bindings) entry=DisplayRead35Host ;;
  tables) entry=TableScope35Host ;;
  uses) entry=DisplayUse35Host ;;
  legacy) entry=LegacyRead35Host ;;
  cache) entry=LegacySnapshot35Host ;;
  objects) entry=ObjectReadback35Host ;;
  visits) entry=ChartVisitScope35Host ;;
  removal) entry=TaskRemoval35Host ;;
  installed) entry=InstallationIdentity35Host ;;
esac
temp=$(mktemp -d)
trap 'rm -rf -- "$temp"' EXIT
base="$PWD/app/build"
apk=$(find "$base/outputs/apk/inspection" -name '*.apk' -print -quit)
test -z "$(git status --porcelain --untracked-files=no)"
python3 - "$apk" "$(git rev-parse HEAD)" <<'PY'
from pathlib import Path
import sys,zipfile,json,hashlib
a=Path(sys.argv[1])
with zipfile.ZipFile(a) as z:
 meta=json.loads(z.read('assets/diagnostics/build-identity-r334.json'))
 if meta['source_commit']!=sys.argv[2] or meta['source_dirty'] or meta['inspectionOnly']['publishable']:
  raise ValueError('CLEAN_MATCHED_INSPECTION_BUILD_REQUIRED')
print('R35_HOST_SYNTHETIC',sys.argv[2],hashlib.sha256(a.read_bytes()).hexdigest(),flush=True)
PY
cp tools/r344/testing/shadow/{*.gradle,*.java} "$temp/"
if [[ "$entry" == CatalogOwnerR35Host ]]; then
  cp "$here"/study/*.java "$temp/"
else
  cp tools/r344/testing/owner/AuthorityR24Host.java "$here/r952/$entry.java" "$temp/"
  if [[ "$study" == diagnostics ]]; then
    cp "$here"/{r952/ScopedReport35Host,ObservedCatalog35Host,ReportCatalog35Host}.java "$temp/"
    sha256sum "$apk" > "$REV35_REPORT_DIR/apk"
  fi
  if [[ "$study" == diagnostics || "$study" == rolling ]]; then
    manifest="$base/intermediates/merged_manifest/inspection/processInspectionMainManifest/AndroidManifest.xml"
    test -s "$manifest"
    mkdir -p "$temp/bin/com/android/tools"
    printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_custom_package=com.ethk3.novaonepro\n' \
      "$apk" "$manifest" > "$temp/bin/com/android/tools/test_config.properties"
  fi
fi
# The owner test driver may be iterated independently of the clean production
# APK. Pin the exact Java file used by the host, never override a production class.
if [[ "$study" == foundry ]]; then
  owner="$(dirname "$0")/../../app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/FoundryOwner35Test.java"
  sha256sum "$owner"
  cp "$owner" "$temp/"
fi
# Reuse the compiler build tree only for this checkout. Always regenerate
# and invoke Ninja so source and header changes invalidate object files.
jni=${R35_JNI_CACHE:-"$temp/jni"}
bash tools/r344/testing/shadow/host-jni.sh "$jni"
sha256sum "$jni/libstarcore_report_cp4.so"
./gradlew -p "$temp" --max-workers=2 --offline --no-daemon resolveShadow
cd "$temp"
mkdir -p libs platform bin
python3 - <<'PY'
from pathlib import Path
from zipfile import ZipFile
sdk=Path(Path('sdk.list').read_text().strip())
(Path('platform')/sdk.name).symlink_to(sdk)
jars=[]
for line in Path('libs.list').read_text().splitlines():
 p=Path(line)
 if p.suffix=='.aar':
  with ZipFile(p) as z:
   if 'classes.jar' not in z.namelist():continue
   p=Path('libs')/(p.stem+'.jar')
   p.write_bytes(z.read('classes.jar'))
 jars.append(str(p.resolve()))
Path('classpath').write_text(':'.join(jars))
PY
j="$base/intermediates/javac"
cp="$(cat classpath):$j/inspection/compileInspectionJavaWithJavac/classes:$j/inspectionAndroidTest/compileInspectionAndroidTestJavaWithJavac/classes:$base/intermediates/compile_and_runtime_not_namespaced_r_class_jar/inspection/processInspectionResources/R.jar"
javac -d bin -encoding UTF-8 -proc:none -cp "$cp:$ANDROID_HOME/platforms/android-36/android.jar" *.java
java "${flags[@]}" -Djava.library.path="$jni" --add-opens=java.base/java.io=ALL-UNNAMED -Xmx2400m \
  -Dr24.minimum=true -Dsample="$temp" -Dinspection="$apk" -Drobolectric.offline=true -Drobolectric.dependency.dir="$temp/platform" \
  -Dr35.study="$study" -cp "bin:$cp:$(cat sdk.list)" org.junit.runner.JUnitCore "com.ethk3.novaonepro.r952.$entry"
if [[ "$study" == diagnostics ]]; then
  sha256sum --check "$REV35_REPORT_DIR/input.sha256"
  z=("$REV35_REPORT_DIR/service/jobs/"*/delivery/STARCORE_FULL_REPORT.zip)
  test "${#z[@]}" = 1
  python3 -B "$here/verify_export.py" "$z" --index "$(dirname "$z")/index.json" \
    --commit "$(cat "$REV35_REPORT_DIR/head")" --apk "$apk" > "$REV35_REPORT_DIR/verified.json"
fi
