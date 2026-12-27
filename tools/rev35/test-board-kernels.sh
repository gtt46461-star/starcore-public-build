#!/usr/bin/env bash
# After an inspection compilation, check the fallback and the JNI path independently.
set -euo pipefail
cd "$(dirname "$0")/../.."
jhome="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir "$out/empty" "$out/kernel"
cc -std=c11 -O3 -fno-fast-math -ffp-contract=off -Wall -Wextra -Werror -fvisibility=hidden \
    -fPIC -shared -I"$jhome/include" -I"$jhome/include/linux" app/src/main/cpp/board_math_r35.c \
    -lm -o "$out/kernel/libstarcore_board_r35.so"
cases=(strategyv2.BoardOperator35Test strategyv2.BoardMath35Test strategyv2.BoardMoment35Test strategyv2.BoardMotionClockR24Test
       --fixture=strategyv2.BoardFieldR24Test --fixture=strategyv2.BoardMotionTreeR24Test
       --fixture=strategyv2.BoardQueueR24Test --fixture=strategyv2.CausalRowsR24Test)
for kind in empty kernel; do
    JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Xcheck:jni -Djava.library.path=$out/$kind" \
        bash tools/rev35/run-host.sh "${cases[@]}" |tee "$out/$kind.log"
done
grep -q 'R35_MATCHING native=false' "$out/empty.log"
grep -q 'R35_MATCHING native=true' "$out/kernel.log"
JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Djava.library.path=$out/kernel" \
    bash tools/rev35/run-host.sh strategyv2.BoardKernelTiming35Test
