set -euo pipefail
shopt -s nullglob
apks=(app/build/outputs/apk/release/*.apk)
[[ ${#apks[@]} -eq 1 ]]
history_args=(
  --ledger "$R344_LEDGER"
  --output "$RUNNER_TEMP/engineering"
  --build "$RUNNER_TEMP/build/CI_BUILD_RECEIPT.json"
  --apk "${apks[0]}"
  --sdk-tools "$ANDROID_HOME/build-tools/36.0.0"
)
python3 -B tools/r344/b11_delivery_cases.py "${history_args[@]}"
