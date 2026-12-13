#!/usr/bin/env bash
# Requires the same compiled inspection classes and plan roots as run.sh.
# Pass --archives, --manifest, --cases and --out. Keep inputs outside the APK.
set -euo pipefail
directory=$(cd "$(dirname "$0")" && pwd)
source "$directory/compile.sh"
javac -encoding UTF-8 -proc:none -cp "$out:$cp" -d "$out" "$directory/../StudyRulesR24.java" "$directory/../FactorReplayR24.java"
script=study_rules24.py
if [[ "${1:-}" = --splice ]];then
    javac -encoding UTF-8 -proc:none -cp "$out:$cp" -d "$out" "$directory/../CrossReplayR24.java"
    script=cross_replay24.py
    shift
fi
if [[ "${1:-}" = --factors ]];then script=factor_replay24.py; shift;fi
python3 -B "$directory/../../$script" --cp "$out:$cp" --registry app/src/main/assets/cp4_atom_registry.jsonl "$@"
