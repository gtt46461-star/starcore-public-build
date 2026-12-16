#!/usr/bin/env bash
# Linux host, Java 17. Run from a clean Gradle project after compiling the
# inspection variant and Android tests from the same commit.
set -euo pipefail
case "${R24_STUDY:-reopen}" in
    duty|foundry|minimum|pin|refusal|cold|observers|resume|conflict|grouped|allocation|unregistered|qualification|expert|five|owners|chart-switch) sample="$PWD" ;;
    *) sample=$(realpath -e "${1:?synthetic app data folder}");test -d "$sample/databases";;
esac
apk=$(realpath -e "${2:?matching inspection APK}")
test -f "$apk"
test -z "$(git status --porcelain --untracked-files=no)"
commit=$(git rev-parse HEAD)
python3 - "$apk" "$commit" <<'PYCODE'
import sys,json,zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    doc=json.loads(z.read('assets/diagnostics/build-identity-r334.json'))
    if (doc['source_commit']!=sys.argv[2] or doc['source_dirty'] is not False
        or doc['inspectionOnly']['publishable'] is not False):
        raise SystemExit("Expected matching, clean, inspection-only build")
PYCODE
bundle="$PWD/app/build"
cmp "$apk" "$(find "$bundle/outputs/apk/inspection" -name '*.apk' -print -quit)"
H=$(mktemp -d)
trap 'rm -rf -- "$H"' EXIT
runner=ShadowReopenR24Host
jvm=()
case "${R24_STUDY:-reopen}" in
    reopen) ;;
    search|duty|foundry|minimum|pin|refusal|cold|observers|resume|conflict|grouped|allocation|unregistered|qualification|expert|five|owners|chart-switch)
        case "$R24_STUDY" in pin|refusal|cold|observers|resume|conflict|grouped|allocation|unregistered|qualification|expert|five) jvm+=("-Dr24.pin=$R24_STUDY");; esac
        if [[ $R24_STUDY == minimum ]];then jvm+=("-Dr24.minimum=true");fi
        runner=SearchR24Host
        if [[ $R24_STUDY == chart-switch ]];then runner=ChartSwitchR24Host;fi
        if [[ $R24_STUDY == owners ]];then
            runner=AuthorityR24Host
            bash tools/r344/testing/owner/compile.sh "$H"
            cp tools/r344/testing/owner/AuthorityR24Host.java "$H"
            jvm+=("-Dr24.control=${R24_CONTROL:-gate}")
        fi
        if [[ $R24_STUDY == duty ]];then jvm+=("-Dr24.foundry=true" "-Dr24.duty=true");fi
        if [[ $R24_STUDY == foundry ]];then jvm+=("-Dr24.foundry=true");fi
        bash tools/r344/testing/shadow/host-jni.sh "$H/jni"
        jvm+=("-Djava.library.path=$H/jni" "--add-opens=java.base/java.io=ALL-UNNAMED")
        ;;
    *) echo 'Unknown study' >&2; exit 1 ;;
esac
cp tools/r344/testing/shadow/{*.gradle,*.java} "$H/"
shift 2
./gradlew -p "$H" --max-workers=2 "$@" resolveShadow
base=$bundle/intermediates/javac
cd "$H";mkdir -p platform libs runtime
python3 - <<'PY'
from pathlib import Path
import zipfile
sdk=Path(Path("sdk.list").read_text().strip());target=Path("platform")/sdk.name
if not target.exists():target.symlink_to(sdk)
libs=[]
for line in Path("libs.list").read_text().splitlines():
 p=Path(line)
 if p.suffix==".aar":
  with zipfile.ZipFile(p) as f:
   if 'classes.jar' not in f.namelist():continue
   p=Path('libs')/(p.stem+'.jar');p.write_bytes(f.read('classes.jar'))
 libs.append(str(p.resolve()))
Path('classpath').write_text(':'.join(libs))
PY
cp="$(cat classpath):$base/inspection/compileInspectionJavaWithJavac/classes:$base/inspectionAndroidTest/compileInspectionAndroidTestJavaWithJavac/classes:$bundle/intermediates/compile_and_runtime_not_namespaced_r_class_jar/inspection/processInspectionResources/R.jar"
if [[ "$runner" == AuthorityR24Host ]];then cp="$H:$H/bin:$H/test:$H/R.jar:$(cat classpath)"; fi
javac -d "runtime" -encoding UTF-8 -proc:none -cp "$cp:$ANDROID_HOME/platforms/android-36/android.jar" *.java
if [[ "$runner" == AuthorityR24Host && "${R24_CONTROL:-}" == suite ]];then
    # Each case starts its own tightly isolated JVM. Only the source,
    # Android artifact, native library and compile inputs are shared.
    result=${R24_SUITE_OUTPUT:?absolute non-existing directory outside the worktree}
    [[ "$result" == /* && ! -e "$result" ]]
    mkdir -m 700 "$result"
    printf '%s\n' "$commit" > "$result/source"
    failed=0
    for control in gate trade canonical after revoke comparison unsupported modern paired league sealed;do
        echo "R24_OWNER_BEGIN $control"
        if java "${jvm[@]}" "-Dr24.control=$control" -Xmx2400m -Dsample="$sample" -Dinspection="$apk" -Drobolectric.offline=true -Drobolectric.dependency.dir="$H/platform" -cp "runtime:$cp:$(cat sdk.list)" org.junit.runner.JUnitCore com.ethk3.novaonepro.r952."$runner" >"$result/$control.log" 2>&1;then
            echo "R24_OWNER_PASS $control"
        else
            echo "R24_OWNER_FAILED $control" >&2
            failed=1
        fi
    done
    exit "$failed"
fi
java "${jvm[@]}" -Xmx2400m -Dsample="$sample" -Dinspection="$apk" -Drobolectric.offline=true -Drobolectric.dependency.dir="$H/platform" -cp "runtime:$cp:$(cat sdk.list)" org.junit.runner.JUnitCore com.ethk3.novaonepro.r952."$runner"
