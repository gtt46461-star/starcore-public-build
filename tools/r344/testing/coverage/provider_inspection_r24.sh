#!/usr/bin/env bash
# Read one real diagnostics Service output from the inspection app only.
set -euo pipefail
umask 077
d=${1:?inspection build directory}
out=${2:?new private destination}
serial=${3:?disposable emulator}
[[ "$serial" =~ ^emulator-[0-9]+$ ]]
export ANDROID_SERIAL="$serial"
app=com.starcore.research.r13.inspection
runner=com.ethk3.novaonepro.R30FaultAndroidRunner
test "$(adb shell settings get global airplane_mode_on|tr -d '\r')" = 1
test "$(adb shell getprop ro.product.device|tr -d '\r')" = emulator64_x86_64
test "$(adb shell getprop ro.boot.qemu|tr -d '\r')" = 1
mkdir -m 700 "$out"
source=$(cat "$d/compile-passed")
sha=$(sha256sum "$d/inspection.apk" |cut -d' ' -f1)
[[ "$source" =~ ^[0-9a-f]{40}$ && "$sha" =~ ^[0-9a-f]{64}$ ]]
echo "$source" >"$out/source"
for id in "$app" "$app.test";do
 file=inspection
 if test "$id" = "$app.test";then file=instrument;fi
 apk=$(adb shell pm path "$id"|tr -d '\r'|sed 's/^package://')
 [[ "$apk" = /data/app/*/base.apk ]]
 installed=$(adb exec-out cat "$apk" |sha256sum|cut -d' ' -f1)
 test "$installed" = "$(sha256sum "$d/$file.apk" |cut -d' ' -f1)"
 echo "$id $installed" >>"$out/installed"
done
scope="A30-exp-$(python3 -c 'import secrets;print(secrets.token_hex(10))')"
echo "$scope" >"$out/scope"
adb shell am force-stop "$app"
begin=$(adb shell date '+%m-%d_%H:%M:%S.000'|tr -d '\r')
test -n "$begin"
date -u +%s%3N >"$out/begin"
rc=0
timeout 6800 adb shell am instrument -r -w -e class com.ethk3.novaonepro.ProviderJourneyR24AndroidTest#receiveOwnRawZip \
  -e r30Sandbox "$scope" -e r31qRealService true -e r24Source "$source" -e r24Apk "$sha" \
  "$app.test/$runner" >"$out/android.log" 2>&1 || rc=$?
date -u +%s%3N >"$out/end"
adb logcat -v raw -d -T "${begin/_/ }" -s R24AndroidArchive:I > "$out/service.log"
if test "$rc" != 0 || ! grep -q '^OK (1 test)' "$out/android.log" || ! grep -q '^INSTRUMENTATION_CODE: -1' "$out/android.log" || grep -qE 'INSTRUMENTATION_STATUS_CODE: -|^FAILURES!!!' "$out/android.log";then
 grep -E 'AssertionError|Exception|INSTRUMENTATION_FAILED|FATAL|crashed' "$out/android.log"|head -6|cut -b1-161||true
 exit 1
fi
read -r job length ziphash < <(sed -n -E 's/^verified job=([0-9a-f]{64}) bytes=([0-9]+) sha256=([0-9a-f]{64})$/\1 \2 \3/p' "$out/service.log")
test "$(grep -c '^verified job=' "$out/service.log")" = 1
[[ "$job" =~ ^[0-9a-f]{64}$ && "$ziphash" =~ ^[0-9a-f]{64}$ ]]
adb exec-out run-as "$app" cat "files/r981_reports/jobs/$job/delivery/STARCORE_FULL_REPORT.zip" >"$out/private.zip"
test "$length" = "$(stat -c %s "$out/private.zip")"
test "$ziphash" = "$(sha256sum "$out/private.zip"|cut -d' ' -f1)"
echo "$ziphash  private.zip" >"$out/delivery.sha256"
echo "Reopened provider and adb bytes. $length $ziphash"
if test -n "${R24_CONTRACTS:-}";then
 root="$(cd "$(dirname "$0")" && pwd)"
 python3 -B "$root/../../report_review_r24.py" "$out/private.zip" --source "$source" --apk "$sha" --contracts "$R24_CONTRACTS" >"$out/report.json"
 python3 -B "$root/reject_report_r24.py" "$out/private.zip" --source "$source" --apk "$sha" --contracts "$R24_CONTRACTS" >"$out/negatives.json"
fi
