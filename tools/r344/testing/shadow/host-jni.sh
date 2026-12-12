#!/usr/bin/env bash
# Linux SDK-34 host tests of the owner's actual training CAS and space checks.
set -euo pipefail
out=${1:?separate build folder}
jdk=${JAVA_HOME:-$(dirname "$(dirname "$(realpath "$(command -v javac)")")")}
if ! command -v cmake >/dev/null;then
    export PATH="${ANDROID_HOME:?}/cmake/3.22.1/bin:$PATH"
fi
cmake -S app/src/main/cpp -B "$out" -G Ninja "-DCMAKE_C_FLAGS=-I$jdk/include -I$jdk/include/linux"
cmake --build "$out" --parallel 2
test -s "$out/libstarcore_report_cp4.so"
