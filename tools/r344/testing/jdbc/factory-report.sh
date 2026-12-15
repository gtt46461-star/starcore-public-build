#!/usr/bin/env bash
set -euo pipefail
directory=$(cd "$(dirname "$0")" && pwd)
source "$directory/compile.sh"
javac -proc:none -encoding UTF-8 -cp "$out:$cp" -d "$out" "$directory/../FactoryReportReadbackR24.java"
java -Xmx1050m -cp "$out:$cp" com.ethk3.novaonepro.strategyv2.FactoryReportReadbackR24 "${1:?retained factory directory}"
echo "R24_JAVA_COMPLETED_OK"
