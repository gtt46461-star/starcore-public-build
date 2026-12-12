#!/usr/bin/env bash
# Requires the same compiled inspection classes and plan roots as run.sh.
# Pass --archives, --manifest, --cases and --out. Keep inputs outside the APK.
set -euo pipefail
directory=$(cd "$(dirname "$0")" && pwd)
source "$directory/compile.sh"
javac -encoding UTF-8 -proc:none -cp "$out:$cp" -d "$out" "$directory/../StudyRulesR24.java"
python3 -B "$directory/../../study_rules24.py" --cp "$out:$cp" --registry app/src/main/assets/cp4_atom_registry.jsonl "$@"
