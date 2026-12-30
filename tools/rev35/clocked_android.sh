#!/usr/bin/env bash
# Disposable read-only CI input. Build only the isolated inspection variant.
set -euo pipefail
umask 077
test "$GITHUB_REPOSITORY" = gtt46461-star/starcore-public-build
test "$GITHUB_EVENT_NAME" = push
test "$GITHUB_REF" = refs/heads/construction/r344-repair-20261128
test "$GITHUB_ACTIONS" = true
: "${RUNNER_TEMP:?}" "${ANDROID_HOME:?}"
case "${TEST_API:?}" in
  34) image='system-images;android-34;default;x86_64';;
  35) image='system-images;android-35;google_apis;x86_64';;
  *) exit 1;;
esac
test -c /dev/kvm
test -z "${R13_SIGNING_P12:-}${STARCORE_W_BINDING:-}${PARENT_LOCK_SUM:-}${W:-}"
cd "$GITHUB_WORKSPACE"
repo="$GITHUB_WORKSPACE/app-source"
git -C "$repo" rev-parse HEAD
test "$(git -C "$repo" rev-parse HEAD)" = "$SOURCE"
test "$(git -C "$repo" rev-parse 'HEAD^{tree}')" = "$TREE"
test -z "$(git -C "$repo" status --porcelain)"
harness="$GITHUB_WORKSPACE/runner/tools/rev35"
if [ "$1" = inputs ];then
  git -C "$repo" merge-base --is-ancestor e60d20a39ad3fcd6173761779d892e885d47242a HEAD
  previous=c8d179800de9de678ed52ef229d32fbc160cdc6b
  policy=7ae8bdc059bfc80d9abe71d00a57f677cdccf7b6
  plan=construction/plans/STARCORE_R34_4_REPAIR_20261201_REV4
  git -C "$repo" fetch -q --no-tags origin "$previous" "$policy"
  mkdir -p "$RUNNER_TEMP/rev4" "$RUNNER_TEMP/engineering" "$RUNNER_TEMP/public" "$HOME/.gradle/init.d"
  git -C "$repo" show "$previous:construction/execution/R344_REV4/EXECUTION_LEDGER.json" > "$RUNNER_TEMP/accepted-ledger.json"
  git -C "$repo" archive "$policy" "$plan" |tar -x -C "$RUNNER_TEMP/rev4"
  printf 'R344_PLAN=%s\nR344_LEDGER=%s\n' "$RUNNER_TEMP/rev4/$plan" "$RUNNER_TEMP/accepted-ledger.json" >> "$GITHUB_ENV"
  mirror="$RUNNER_TEMP/field-maven-central.gradle"
  curl -fsSL --retry 3 "https://raw.githubusercontent.com/$GITHUB_REPOSITORY/d364f37c56e572b9f739b20abf3959ff54cbd76f/.github/field-maven-central.gradle" -o "$mirror"
  echo "2c5eb7680ab4dd35fd03438ad3edd0948ebaaae4c8562e653035c73988ffbbdb  $mirror" |sha256sum --check
  cp "$mirror" "$HOME/.gradle/init.d/"
  bash "$repo/tools/r342/ci_plan_inputs.sh" >"$RUNNER_TEMP/public-inputs.log"
  python3 -m pip install -q numpy==2.3.5 'cryptography>=41,<51' PyYAML==6.0.2
  python3 -B "$harness/test_clocked_device.py" -v
  python3 -B "$harness/test_owner_death.py" -v
  python3 -B "$repo/tools/rev35/test_provider_calendar.py" -v
  "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-36' 'build-tools;36.0.0' \
    'ndk;28.2.13676358' 'cmake;3.22.1' 'platform-tools' 'emulator' "$image" > "$RUNNER_TEMP/sdk.log"
  exit 0
fi
if [ "$1" = build ];then
  cd "$repo"
  bash gradlew --no-daemon --max-workers=2 --no-build-cache -Pr24Inspection=true -Pr30Instrumentation=true \
    :app:assembleInspection :app:assembleInspectionAndroidTest
  test -z "$(git status --porcelain)"
  exit 0
fi
test "$1" = device
export ANDROID_AVD_HOME="$RUNNER_TEMP/avd35"
mkdir "$ANDROID_AVD_HOME"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
export ANDROID_SERIAL=emulator-5554
sudo setfacl -m "u:$(id -un):rw" /dev/kvm
echo no | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd -n test35 -p "$ANDROID_AVD_HOME/test35.avd" -k "$image" --device pixel_5
cfg="$ANDROID_AVD_HOME/test35.avd/config.ini"
test -s "$cfg"
sed -i '/^disk.dataPartition.size=/d' "$cfg"
echo 'disk.dataPartition.size=8192M' >> "$cfg"
emulator -accel-check
emulator -avd test35 -port 5554 -no-snapshot -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -accel on -cores 2 -memory 2560 >"$RUNNER_TEMP/emu.log" 2>&1 &
pid=$!
trap 'adb -s "$ANDROID_SERIAL" emu kill >/dev/null 2>&1 || true' EXIT
for j in {1..180};do
  kill -0 "$pid" || { grep -Ei 'error|fatal|KVM' "$RUNNER_TEMP/emu.log" |tail -4 |cut -c1-168 || :;exit 1; }
  boot=$(adb shell getprop sys.boot_completed 2>/dev/null|tr -d '\r' || true)
  if test "$boot" = 1;then break;fi
  sleep 2
done
test "$boot" = 1
test "$(adb shell getprop ro.kernel.qemu |tr -d '\r')" = 1
test "$(adb shell getprop ro.build.version.sdk|tr -d '\r')" = "$TEST_API"
adb shell input keyevent 82
for animation in window_animation_scale transition_animation_scale animator_duration_scale;do
  adb shell settings put global "$animation" 0
done
for file in "$repo"/app/build/outputs/apk/{inspection,androidTest/inspection}/*.apk;do
  "$ANDROID_HOME/build-tools/36.0.0/apksigner" verify "$file"
  "$ANDROID_HOME/build-tools/36.0.0/aapt2" dump badging "$file" >"$RUNNER_TEMP/check-apk"
  grep -E "^package: name='com.starcore.research.r13.inspection(\.test)?'" "$RUNNER_TEMP/check-apk"
  adb install -t -g "$file"
done
adb shell cmd package compile -m speed -f com.starcore.research.r13.inspection
rc=0
app=com.starcore.research.r13.inspection
extra=()
if test "${R35_OFFLINE_PROBE:-charts}" = installed;then
  # This separate offline matrix never produces a HOME timing or a release receipt.
  adb shell cmd connectivity airplane-mode enable
  adb shell svc wifi disable
  adb shell svc data disable
  test "$(adb shell settings get global airplane_mode_on |tr -d '\r')" = 1
  if adb shell 'command -v sqlite3' >/dev/null 2>&1;then
    adb shell sqlite3 --version |cut -d' ' -f1 |grep -E '^[0-9]+[.][0-9]+[.][0-9]+$' || :
  fi
  tests=(WarmTiming35Test AttemptWindow35Test IssueSourceGate35Test DrawReceipt35AndroidTest
    strategyv2.InstalledLedger35Test BaselineInstall35Test PublicationClock35Test HistoryCursor35Test
    NetworkWake35Test RecoveryProbe35Test EventProjection35AndroidTest HistoryHandoff35AndroidTest
    ReportWriterClaim35Test ReportOwnerPointerR24AndroidTest ArchiveCapacity35Test
    ReportCustody35Test ZipCancel35Test ManualStart35Test
    DeferredDrain35AndroidTest ActionReportReceipt35AndroidTest
    LegacyReportBinding35AndroidTest LegacyDelivery35AndroidTest
    strategyv2.RequirementsSnapshot35Test strategyv2.DiagnosticLedger35Test
    FetchGeneration35Test IdentityBatch35AndroidTest
    IdentityConsumer35AndroidTest IdentityRoute35AndroidTest
    ModuleWriter35Test PulseWriter35Test
    ResearchGeneration35Test SettlementIdle35AndroidTest
    SettlementProbe35Test StartupArchivePath35Test
    strategyv2.InlineShare35Test strategyv2.LegacyExport35Test
    strategyv2.PreservationBound35Test strategyv2.ReceiptBinding35Test
    strategyv2.RetentionClock35Test strategyv2.TypedDiagnosis35Test
    FetchTrace35Test strategyv2.AuditProgress35AndroidTest
    strategyv2.CampaignStart35AndroidTest strategyv2.RetentionCatalog35Test
    strategyv2.LegacyCache35Test)
elif test "$TEST_API" = 34 && test "${R35_OFFLINE_PROBE:-charts}" != clocked;then
  python3 -B "$harness/clocked_device.py" "$repo" "$ANDROID_SERIAL" bound "$RUNNER_TEMP/bound" || rc=1
  tests=(EventProjection35AndroidTest HistoryHandoff35AndroidTest NetworkWake35Test RecoveryProbe35Test)
else
  # The original 100-cycle protocol uses the inspection package's own DB,
  # outside any redirected sandbox. Initialize it on this fresh offline VM.
  if test "${R35_OFFLINE_PROBE:-charts}" != clocked;then
    adb shell cmd connectivity airplane-mode enable
    adb shell svc wifi disable
    adb shell svc data disable
    test "$(adb shell settings get global airplane_mode_on |tr -d '\r')" = 1
  fi
  if test "${R35_OFFLINE_PROBE:-charts}" = clocked;then
    # Match the scheduled HOME owner, disable radios before SIGKILL and
    # independently reopen the installed inspection DB after cold settlement.
    python3 -B "$harness/clocked_device.py" "$repo" "$ANDROID_SERIAL" clocked-recovery "$RUNNER_TEMP/recovery" || rc=1
    tests=(NetworkWake35Test RecoveryProbe35Test WarmTiming35Test strategyv2.InstalledLedger35Test BaselineInstall35Test PublicationClock35Test HistoryCursor35Test)
  elif test "${R35_OFFLINE_PROBE:-charts}" = owner;then
    # The original SIGKILL pair needs the empty real inspection database.
    python3 -B "$harness/clocked_device.py" "$repo" "$ANDROID_SERIAL" recovery "$RUNNER_TEMP/recovery" || rc=1
    tests=(NetworkWake35Test RecoveryProbe35Test)
  else
    adb shell am start -W -n "$app/com.ethk3.novaonepro.MainActivity" > "$RUNNER_TEMP/cold-launch"
    grep -q 'Status: ok' "$RUNNER_TEMP/cold-launch"
    database=databases/binance_k3_nova_one_pro_v57.db
    for j in {1..90};do
      if adb shell "run-as $app sh -c 'test -s $database'";then break;fi
      sleep 1
    done
    adb shell "run-as $app sh -c 'test -s $database'"
    adb shell am force-stop "$app"
    tests=(R31ChartLifecycleInstrumentedTest)
    extra=(-e r31qRealService true)
  fi
fi
for test in "${tests[@]}";do
  # These methods deliberately use different database roots. Each needs its
  # own process because the application coordinator is process-scoped, and
  # the backfill test removes its private fixture before returning.
  if [[ "$test" == FetchTrace35Test ]]; then
    passed=0
    for method in backfillResponseOutlivesARefusedBeginAndCompleteButNeverCreatesAnIssue rejectedWriterKeepsTimingUntilARealReadBackWithoutTouchingTheLiveReceipt; do
      scope="Rev35-$(python3 -B -c 'import uuid;print(uuid.uuid4().hex)')"
      log="$RUNNER_TEMP/$test.$method.testlog"
      adb shell am force-stop "$app"
      if adb shell am instrument -w -r --no-window-animation -e class "com.ethk3.novaonepro.$test#$method" -e r30Sandbox "$scope" "${extra[@]}" \
        "$app.test/com.ethk3.novaonepro.R30FaultAndroidRunner" > "$log" &&
        grep -Eq '^OK [(]1 test[)]' "$log" && grep -q '^INSTRUMENTATION_CODE: -1' "$log" &&
        grep -Fq "INSTRUMENTATION_STATUS: test=$method" "$log" &&
        grep -Fq "INSTRUMENTATION_STATUS: class=com.ethk3.novaonepro.$test" "$log" &&
        ! grep -Eq '^INSTRUMENTATION_STATUS_CODE: -|^FAILURES!!!|^INSTRUMENTATION_FAILED:' "$log"; then
        passed=$((passed+1))
        echo "R35_ISOLATED_PASS API=$TEST_API $test#$method $(sha256sum "$log" | cut -d' ' -f1)"
      else
        grep -E '([A-Za-z0-9]+Test.java:[0-9]+|Tests run:)' "$log" |head -6 |cut -c1-150 || :
        rc=1
      fi
      adb shell am force-stop "$app"
    done
    if [ "$passed" -eq 2 ]; then
      echo "R35_INSTALLED_PASS API=$TEST_API $test $passed"
    else
      rc=1
    fi
    continue
  fi
  scope="Rev35-$(python3 -B -c 'import uuid;print(uuid.uuid4().hex)')"
  log="$RUNNER_TEMP/$test.testlog"
  adb shell am instrument -w -r --no-window-animation -e class "com.ethk3.novaonepro.$test" -e r30Sandbox "$scope" "${extra[@]}" \
    "$app.test/com.ethk3.novaonepro.R30FaultAndroidRunner" > "$log" || rc=1
  echo "$test $(sha256sum "$log" | cut -d' ' -f1)"
  if test "$test" = WarmTiming35Test;then
    # A report verdict is already public synthetic output. Allow only
    # the existing fixed vocabulary through, never a logcat line.
    adb logcat -d -v brief -s System.out:I | grep -Eo 'R35_WARM_WINDOW snapshot=[0-9a-f]{64} expected=[A-Z0-9_]{1,57} observed=[A-Z0-9_]{1,57}$' |tail -12 || :
  fi
  count=1
  case "$test" in
    AttemptWindow35Test) count=8;;
    IssueSourceGate35Test) count=4;;
    DrawReceipt35AndroidTest) count=6;;
    EventProjection35AndroidTest) count=2;;
    NetworkWake35Test) count=21;;
    WarmTiming35Test) count=12;;
    RecoveryProbe35Test) count=5;;
    BaselineInstall35Test) count=9;;
    PublicationClock35Test) count=6;;
    HistoryCursor35Test) count=7;;
    ReportWriterClaim35Test) count=3;;
    ReportOwnerPointerR24AndroidTest) count=4;;
    ArchiveCapacity35Test) count=5;;
    ReportCustody35Test) count=5;;
    ZipCancel35Test) count=5;;
    ManualStart35Test) count=4;;
    DeferredDrain35AndroidTest) count=1;;
    ActionReportReceipt35AndroidTest) count=1;;
    LegacyReportBinding35AndroidTest) count=1;;
    LegacyDelivery35AndroidTest) count=1;;
    strategyv2.RequirementsSnapshot35Test) count=5;;
    strategyv2.DiagnosticLedger35Test) count=5;;
    FetchGeneration35Test) count=2;;
    IdentityBatch35AndroidTest) count=1;;
    IdentityConsumer35AndroidTest) count=1;;
    IdentityRoute35AndroidTest) count=1;;
    ModuleWriter35Test) count=1;;
    PulseWriter35Test) count=1;;
    ResearchGeneration35Test) count=1;;
    SettlementIdle35AndroidTest) count=1;;
    SettlementProbe35Test) count=4;;
    StartupArchivePath35Test) count=2;;
    strategyv2.InlineShare35Test) count=2;;
    strategyv2.LegacyExport35Test) count=1;;
    strategyv2.PreservationBound35Test) count=5;;
    strategyv2.ReceiptBinding35Test) count=5;;
    strategyv2.RetentionClock35Test) count=5;;
    strategyv2.TypedDiagnosis35Test) count=6;;
    FetchTrace35Test) count=2;;
    strategyv2.AuditProgress35AndroidTest) count=1;;
    strategyv2.CampaignStart35AndroidTest) count=1;;
    strategyv2.RetentionCatalog35Test) count=1;;
    strategyv2.LegacyCache35Test) count=2;;
  esac
  if ! grep -Eq "^OK [(]$count tests?[)]" "$log" || ! grep -q '^INSTRUMENTATION_CODE: -1' "$log"; then
    grep -E '([A-Za-z0-9]+Test.java:[0-9]+|Tests run:)' "$log" |head -6 |cut -c1-150 || :
    rc=1
  else
    echo "R35_INSTALLED_PASS API=$TEST_API $test $count"
  fi
  adb shell am force-stop "$app"
done
exit "$rc"
