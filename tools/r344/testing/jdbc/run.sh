#!/usr/bin/env bash
# Give the unmodified compiled application, test cases, JUnit and SDK stubs in HOST_CASE_CP.
# The bridge is host-only, outside app/src. Never include it in an Android artifact.
set -euo pipefail
directory=$(cd "$(dirname "$0")" && pwd)
source "$directory/compile.sh"
java -Xmx720m -cp "$out:$cp" Runner "$@"
