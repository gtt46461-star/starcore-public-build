#!/usr/bin/env bash
# Same host-only JDBC classpath as run.sh, including compiled Su1QueueR24AndroidTest.
set -euo pipefail
directory=$(cd "$(dirname "$0")" && pwd)
source "$directory/compile.sh"
javac -proc:none -encoding UTF-8 -cp "$out:$cp" -d "$out" "$directory/../Su1RestartR24.java"
runner=(java -Xmx720m -cp "$out:$cp" com.ethk3.novaonepro.strategyv2.Su1RestartR24)
status=0
"${runner[@]}" interrupt "$out" || status=$?
test "$status" = 86
"${runner[@]}" recover "$out"
