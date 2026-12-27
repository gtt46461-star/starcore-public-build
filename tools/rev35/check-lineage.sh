#!/usr/bin/env bash
# Private synthetic experiment. Never install or add the generated files.
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
: "${P:?Rev34 root}" "${CARD35_PRIVATE:?new absolute private output directory}"
[[ $CARD35_PRIVATE == /* && ! -e $CARD35_PRIVATE ]]
[[ -z "$(git status --porcelain --untracked-files=normal)" ]]
export CARD35_COMMIT="$(git rev-parse HEAD)"
mkdir "$CARD35_PRIVATE"
case "$(realpath "$CARD35_PRIVATE")/" in "$PWD/"*) exit 1;; esac
src=tools/rev35/strategyv2
prod=app/src/main/java/com/ethk3/novaonepro/strategyv2
fixtures=(--fixture=strategyv2.CardInputs35 --fixture=strategyv2.CardChain35Test --fixture=strategyv2.ResearchDutyR24AndroidTest)
export CARD35_PATH="$(sha256sum "$src"/Card{Writer,Inputs}35.java "$prod"/Card*R35.java |sha256sum|cut -c1-64)"
for pass in 1 fault 2 3 4;do
    export CARD35_ROUND="$pass" CARD35_FAULT=""
    if [[ $pass == fault ]];then
        export CARD35_ROUND=2 CARD35_FAULT=CRASH_BEFORE_COMMIT
    fi
    code=0
    bash tools/rev35/run-host.sh strategyv2.CardWriter35 "${fixtures[@]}" >"$CARD35_PRIVATE/write-$pass.log" 2>&1 || code=$?
    if [[ $pass == fault ]];then
        [[ $code == 71 && -s "$CARD35_PRIVATE/rollback.json" ]]
    else
        [[ $code == 0 ]]
    fi
    grep '^SYNTHETIC_' "$CARD35_PRIVATE/write-$pass.log"
done
export CARD35_PATH="$(sha256sum "$src"/Card{Reader,Challenges,Inputs}35.java "$prod"/Card{Field,Committee,Layers,Tree,Rows,Window}R35.java |sha256sum|cut -c1-64)"
bash tools/rev35/run-host.sh strategyv2.CardReader35 --fixture=strategyv2.CardChallenges35 "${fixtures[@]}" >"$CARD35_PRIVATE/reader.log" 2>&1
grep '^SYNTHETIC_' "$CARD35_PRIVATE/reader.log"
cd "$CARD35_PRIVATE"
sha256sum *.bin *.json controlled.db > checksums
d=0
python3 -B "$P/diversity.py" --check trace.json > diversity.log || d=$?
l=0
python3 -B "$P/lineage29.py" --check trace.json --replay replay.json --commit "$CARD35_COMMIT" > lineage.log || l=$?
cat diversity.log lineage.log
[[ $d == 0 && $l == 0 ]]
