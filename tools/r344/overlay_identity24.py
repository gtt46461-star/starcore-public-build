"""Identity of a private, original-certificate Android upgrade verification.

This build type carries neither a release wave nor a predecessor claim. It
uses the unchanged B11/B12 ledger. A verifier of published waves must reject
this receipt. The input hashes are pinned again outside the signer job.
"""
from hashlib import sha256
import json
import re
import subprocess

PLAN = "932a83f347b49353f8639c205fcf583885ea9213"
CERT = "d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7"
APP = "com.starcore.research.r13"
DB = "binance_k3_nova_one_pro_v57.db"
SCOPE = "STARCORE_ORIGINAL_SIGNER_OVERLAY_CHECK_1"


def require(value, name):
    if not value:
        raise ValueError("R24_OVERLAY_" + name)


def checked(document, root, env):
    def git(*args):
        return subprocess.check_output(["git", "-C", str(root), *args]).decode().strip()

    require(not any(env.get(k) for k in ("W", "STARCORE_W_BINDING", "PARENT_LOCK_SUM"))
            and not {"repairWaveR344", "inspectionOnly", "overlayVerification"}.intersection(document), "MIXED")
    require((root / "release/repair_wave.txt").read_text().strip() == "W10", "CUMULATIVE_SOURCE")
    source, tree = git("rev-parse", "HEAD"), git("rev-parse", "HEAD^{tree}")
    require(re.fullmatch(r"[0-9a-f]{40}", source) and source == env.get("R24_OVERLAY_SOURCE")
            and source == document["source_commit"] and tree == env.get("R24_OVERLAY_TREE")
            and tree == document["source_tree"] and document["source_dirty"] is False
            and not git("status", "--porcelain"), "UNPINNED_SOURCE")
    require(env.get("R24_OVERLAY_PLAN") == PLAN and env.get("R13_EXPECTED_CERT_SHA256") == CERT, "INPUTS")
    raw = (root / "release/release_manifest.json").read_bytes()
    manifest = json.loads(raw)
    digest = sha256(raw).hexdigest()
    old, field = document["postDeliveryRepair"], document["fieldRepair211"]
    require(old["versionCode"] == 577311293 and field["repairBatch"] == "B11"
            and field["transportStage"] == "B12" and field["sourceCommit"] == source
            and field["sourceTree"] == tree, "HISTORICAL_BINDING")
    require(digest == env.get("R24_OVERLAY_MANIFEST") and manifest["applicationId"] == APP
            and manifest["databaseName"] == DB and manifest["schema"]["userVersion"] == 36
            and type(manifest["versionCode"]) is int and 577311418 < manifest["versionCode"] <= 2100000000
            and type(field["versionCode"]) is int
            and re.fullmatch(r"R34\.2-B12-\d{4}-\d{2}-\d{2}-" + str(manifest["versionCode"]), manifest["versionName"])
            and all(field[k] == manifest[k] for k in ("versionName", "versionCode", "applicationId")),
            "INSTALLATION")
    data = dict(schema=SCOPE, sourceCommit=source, sourceTree=tree, plan=PLAN,
                applicationId=APP, databaseName=DB, expectedCertificateSha256=CERT,
                releaseManifestSha256=digest, versionCode=manifest["versionCode"],
                versionName=manifest["versionName"], buildType="overlay", debuggable=False,
                publishable=False, publishedWave=None, predecessorLock=None, originalReport294=False,
                independentFuture=False, formalSettlement=False)
    return dict(document, overlayVerification=data)
