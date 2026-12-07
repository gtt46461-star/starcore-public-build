"""Read the original dispatch, candidate builder and application contracts at independent Git pins."""
import argparse
import json
import re
import subprocess
from pathlib import Path

APP = "3d1743718be7905fd700856f6a336e26afe9f7c9"
SIGN = "34a22825b42d84c842495313d0a7985f1c6f70f1"
PUBLIC = "971143803b4a8528186dc5960ab5cf6d34a47550"
WORKFLOW = ".github/workflows/build-apk.yml"


def inspect(source):
    def read(commit, name):
        return subprocess.check_output(["git", "-C", str(source), "show", commit + ":" + name], text=True)

    def need(ok, label):
        if not ok:
            raise ValueError(label)

    control = read(SIGN, WORKFLOW)
    gate = re.search(r'"\$stage" =~ (\^B[^ ]+\$)', control)
    need(gate is not None, "pinned signed dispatch gate")
    accepted = [f"B{i:02}" for i in range(1, 13)]
    waves = [f"W{i:02}" for i in range(1, 11)]
    cases = accepted + ["B00", "B13", "W00", "W11"] + waves
    need([x for x in cases if re.fullmatch(gate[1], x)] == accepted, "legacy dispatch acceptance set")
    for token in ('github.ref == \'refs/heads/construction/r27-20261028\'', '.repairBatch[1:] | tonumber',
                  'batch_guard.py" accept', 'tools/r342/release_delivery.py'):
        need(token in control, "signed workflow binding " + token)
    old = json.loads(read(APP, "release/field211_plan_binding.json"))
    current = json.loads(read(APP, "release/release_manifest.json"))
    need(old["repairBatch"] == "B11" and old["transportStage"] == "B12", "governance predecessor")
    need(current["versionCode"] == 577311296 and "R34.2-B12-" in current["versionName"], "296 application source")
    need(":app:assembleDebug" in read(PUBLIC, WORKFLOW) and "batch_guard.py" not in read(PUBLIC, WORKFLOW),
         "public plan branch build differs from signer")
    field = read(SIGN, ".github/workflows/field-296.yml")
    cross = read(SIGN, ".github/workflows/field-296-cross.yml")
    need("field-295-signed" in field and "run-id: 47617751446" in field and 'needs: build-and-test' in field,
         "296 field workflow predecessor")
    need("field-296-signed" in cross and "run-id: 47619764818" in cross, "296 cross-run inputs")
    return {"applicationVersion": current["versionCode"], "previousGovernanceBatch": old["repairBatch"],
            "transportStage": old["transportStage"], "signedDispatchCommit": SIGN,
            "validLegacyStages": len(accepted), "WStagesRejectedByExistingDispatch": waves,
            "publicPlanCommit": PUBLIC, "scope": "PINNED_SOURCE_ONLY"}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True)
    print(json.dumps(inspect(parser.parse_args().source), indent=2))
