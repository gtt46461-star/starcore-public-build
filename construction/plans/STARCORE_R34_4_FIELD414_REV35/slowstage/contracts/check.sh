#!/bin/sh
set -eu
cd "$(dirname "$0")"
t=$(mktemp -d)
trap 'rm -rf "$t"' EXIT
compile_stage_clock() {
  if [ -n "${STAGE_JAVAC:-}" ]; then
    "$STAGE_JAVAC" "$@"
  elif command -v javac >/dev/null 2>&1; then
    javac "$@"
  else
    java -m jdk.compiler/com.sun.tools.javac.Main "$@"
  fi
}
printf 'class CheckRelease {}\n' > "$t/CheckRelease.java"
if compile_stage_clock --release 7 -d "$t" "$t/CheckRelease.java" 2>"$t/release"; then
  set -- --release 7
elif compile_stage_clock -source 7 -target 7 -d "$t" "$t/CheckRelease.java" 2>"$t/source"; then
  set -- -source 7 -target 7
elif [ "${STAGE_REQUIRE7:-0}" = 1 ]; then
  echo 'Java 7 compiler target unavailable' >&2
  exit 1
else
  set -- -source 8 -target 8
  echo 'Java 7 target unavailable. Host test only.' >&2
fi
echo "StageClock compiler options $*"
compile_stage_clock "$@" -Xlint:-options -encoding UTF-8 -d "$t" StageClock.java StageClockTest.java
java -cp "$t" com.ethk3.novaonepro.research.slowstage.StageClockTest "$t/journal"
