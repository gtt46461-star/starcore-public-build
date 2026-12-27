#!/usr/bin/env bash
# Exchange closed 1,200-action graphs between independent, unmodified JVM builds.
set -euo pipefail
cd "$(dirname "$0")/../.."
base=e60d20a39ad3fcd6173761779d892e885d47242a
name=app/src/main/java/com/ethk3/novaonepro/PreparedCanonicalCodecR335.java
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
git show "$base:$name" > "$out/PreparedCanonicalCodecR335.java"
echo "fba5ebf02e60dc26c28e219dc956a0f7300d739594aaf1ab5b8b06bf3fb4f92d  $out/PreparedCanonicalCodecR335.java"|sha256sum -c -
export R35_CROSS_DIR="$out"
for phase in new 414 reopen;do
  export R35_CROSS_PHASE=$phase
  mkdir "$out/$phase"
  src=$name
  cases=()
  if [[ "$phase" = 414 ]];then src="$out/PreparedCanonicalCodecR335.java";fi
  if [[ "$phase" = new ]];then cases=(PreparedCost35Test PreparedPage35Test);fi
  printf '%s\n' "$src" > "$out/$phase/list"
  REV35_COMPILE="$out/$phase/list" REV35_PATCH_DIR="$out/$phase" bash tools/rev35/run-host.sh \
    OriginalRestart35 "${cases[@]}" PreparedEncodingR24Test --fixture=SurfaceReplay35Test \
    --fixture=HistoryContract35Test --fixture=AnalysisAttempts35Test
  sha256sum "$src" "$out/$phase/com/ethk3/novaonepro/PreparedCanonicalCodecR335.class"
done
sha256sum "$out"/{flat,full}.{new,414}
