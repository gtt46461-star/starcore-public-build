#!/usr/bin/env bash
# Source before the release tasks. Inputs are external, never synthesized for missing parents.
set -euo pipefail
export PLAN_COMMIT=932a83f347b49353f8639c205fcf583885ea9213
export APP_COMMIT="$(git -C "$APP" rev-parse HEAD)"
export APP_TREE="$(git -C "$APP" rev-parse 'HEAD^{tree}')"
test -z "$(git -C "$APP" status --porcelain)"
test "$(git -C "$PLAN_REPO" rev-parse HEAD)" = "$PLAN_COMMIT"
test -z "$(git -C "$PLAN_REPO" status --porcelain)"
test "$(cat "$APP/release/repair_wave.txt")" = "$W"
export W APP PLAN_REPO ANDROID_BUILD_TOOLS
root="$PLAN_REPO/construction/plans/STARCORE_R34_4_FIELD294_REV"
export PLAN_SUM="$(sha256sum "${root}24/SHA256SUMS"|cut -d' ' -f1)"
export CONTRACT_SUM="$(sha256sum "${root}16/audit/contracts16.json"|cut -d' ' -f1)"
unset PARENT_LOCK_SUM
if [[ $W != W01 ]]; then
    previous=$(printf 'W%02d' "$((10#${W:1}-1))")
    parent="$EVIDENCE/$previous/published.lock.json"
    test -s "$parent" || { echo "R24_PARENT_NOT_PUBLISHED $previous" >&2; return 1; }
    export PARENT_LOCK_SUM="$(sha256sum "$parent"|cut -d' ' -f1)"
fi
mkdir -p "$EVIDENCE/$W"
export STARCORE_W_BINDING="$EVIDENCE/$W/binding.json"
pending=$(mktemp "$EVIDENCE/$W/binding.XXXXXX")
python3 -B "${root}24/tools/wave24.py" binding "$W" --source "$APP" --evidence "$EVIDENCE" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" --build-tools "$ANDROID_BUILD_TOOLS" > "$pending"
if [[ -e "$STARCORE_W_BINDING" ]]; then
    cmp "$pending" "$STARCORE_W_BINDING"
    unlink "$pending"
else
    mv "$pending" "$STARCORE_W_BINDING"
fi
