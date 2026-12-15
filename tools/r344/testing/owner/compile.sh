#!/usr/bin/env bash
# Owned by tools/r344/testing/shadow/run.sh. JVM-only profile, no classes in an Android variant.
set -euo pipefail
d=$1
p=$PWD
tag=owner
out=$d
test -d "$d"
test -z "$(git status --porcelain --untracked-files=no)"
test ! -e "$d/bin"
GRADLE_USER_HOME=${GRADLE_USER_HOME:-"$HOME/.gradle"}
export PATH="$ANDROID_HOME/build-tools/36.0.0:$PATH"
mkdir "$d/bin" "$d/test"
echo "HOST_ONLY JAVAC test profile verification/r36-stubs NO_APK" >"$out/$tag-profile.log"
git rev-parse HEAD 'HEAD^{tree}' >>"$out/$tag-profile.log"
python3 - "$d" <<'PY'
import sys,re,json
from pathlib import Path
sys.path.insert(0,"scripts")
import r926_release_manifest as r
d=Path(sys.argv[1])
r.check()
m,digest,*_=r.expected()
f=Path("app/build/generated/source/buildConfig/inspection/com/ethk3/novaonepro/BuildConfig.java").read_text()
host=r.HOST_BUILD_CONFIG.read_text()
import subprocess
for key,ref in [('SOURCE_COMMIT_R26','HEAD'),('SOURCE_TREE_R31','HEAD^{tree}')]:
 value=subprocess.check_output(['git','rev-parse',ref],text=True).strip()
 if f'{key} = "{value}";' not in f:
  raise SystemExit('Expected matching source and tree for Java controls')
# Same source provenance, in addition to the repository's canonical Java test profile.
fields=[]
for t,k,v in re.findall(r'public static final (String|boolean|int) (\w+) = ([^;]+);',f):
 if (k.endswith(("_R26","_R31")) or k=="R24_REPAIR_WAVE") and not re.search(r'\b'+k+r'\b',host):
  fields.append("    public static final "+t+" "+k+" = "+v+";")
(d/"BuildConfig.java").write_text(host.rstrip()[:-1]+"\n"+"\n".join(fields)+"\n}\n")
(d/"AndroidManifest.xml").write_text(f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{m['applicationId']}" android:versionName="{m['versionName']}" android:versionCode="{m['versionCode']}"><uses-sdk android:minSdkVersion="{m['minSdk']}" android:targetSdkVersion="{m['targetSdk']}"/><application android:label="Host testing only"/></manifest>""")
PY
sha256sum "$d"/{AndroidManifest.xml,BuildConfig.java} >>"$out/$tag-profile.log"
sdk=$ANDROID_HOME/platforms/android-36/android.jar
aapt2 link --manifest "$d/AndroidManifest.xml" -I "$sdk" -o "$d/manifest.ap_"
mkdir -p "$d/com/android/tools"
echo "android_resource_apk=$d/manifest.ap_" >"$d/com/android/tools/test_config.properties"
echo "android_merged_manifest=$d/AndroidManifest.xml" >>"$d/com/android/tools/test_config.properties"
echo "android_custom_package=com.ethk3.novaonepro" >>"$d/com/android/tools/test_config.properties"
extra=$(find "$GRADLE_USER_HOME"/caches/8.14.6/transforms -name '*-api.jar'|paste -sd ':')
junit=$(find "$GRADLE_USER_HOME"/caches/modules-2/files-2.1 -name 'junit-4.13.2.jar' -o -name "hamcrest-core-1.3.jar" -o -name "lifecycle-common-2.3.1.jar" -o -name "annotation-1.3.0.jar" |paste -sd ':')
rjar=app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/inspection/processInspectionResources/R.jar
cp="$p/$rjar:$junit:$extra:$sdk"
echo "$cp" >"$d/cp"
cp "$rjar" "$d/R.jar"
find app/src/main/java app/build/generated/source/{r815,r967} -name '*.java' >"$d/files"
echo "$d/BuildConfig.java" >> "$d/files"
find app/src/androidTest/java app/build/generated/source/androidTestParity -name '*.java' >"$d/tests"
wc -l "$d/files" "$d/tests"
for kind in files tests;do
 if test "$kind" = files;then dest=bin;else dest=test;fi
 log="$out/$tag-$kind.log"
 javac -J-Xmx2400m -J-XX:ActiveProcessorCount=3 -proc:none -encoding UTF-8 -source 17 -target 17 -d "$d/$dest" -cp "$d/bin:$cp" @"$d/$kind" >"$log" 2>&1 || { rg 'error:|symbol:|location:' "$log" |head -18|cut -c1-122;exit 3; }
done
cat "$out/$tag-profile.log"
echo HOST_COMPILED
