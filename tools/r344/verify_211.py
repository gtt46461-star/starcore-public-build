#!/usr/bin/env python3
"""Verify the original installed 211, its published APK and the selected repair ancestry."""
from case_catalog import contract_inventory
import argparse
import hashlib
import json
import re
import subprocess
from pathlib import Path
from zipfile import ZipFile

PLAN = "c7fd5e8d08e3d8cc361a6b4d6c8fd978fb8fe93f"
BASE = "5c7f1b36eaee6036df280e85835bb0fb4ce0b40d"
PLAN_PATH = "construction/plans/STARCORE_R34_4_REPAIR_20261128_COMPLETE"
SEAL = "26988ad3e5539b6464f9cf771bb1d46622ecd4e6975ee1a28d51a625e5bc45f2"
APK = "47b6de4984ad9235faf8feda723804d0765eec539805e94b29f80bc5a2ad784a"
CERT = "d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7"
PACKAGE = "com.starcore.research.r13"
VERSION = 577311211


def require(test, message):
    if not test:
        raise ValueError(message)


def sha(path):
    with path.open("rb") as stream:
        digest = hashlib.sha256()
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def git(root, *args):
    return subprocess.check_output(["git", "-C", str(root), *args])


def verify(plan_tree, base_tree, source, apk, report_manifest, aapt, apksigner):
    for root, pin in ((plan_tree, PLAN), (base_tree, BASE)):
        require(git(root, "rev-parse", "HEAD").decode().strip() == pin, "incorrect checkout: " + str(root))
    git(source, "merge-base", "--is-ancestor", BASE, "HEAD")
    plan = plan_tree / PLAN_PATH
    require(sha(plan / "MANIFEST.json") == SEAL, "plan seal")
    manifest = json.loads((plan / "MANIFEST.json").read_bytes())
    seals = {row["path"]: row["sha256"] for row in manifest["files"]}

    def inventory(name):
        require(sha(plan / name) == seals[name], "inventory hash: " + name)
        return json.loads((plan / name).read_bytes())

    require(apk.stat().st_size == 29935539 and sha(apk) == APK, "original published APK required")
    props = subprocess.check_output([aapt, "dump", "badging", str(apk)], text=True).splitlines()[0]
    require(props.startswith(f"package: name='{PACKAGE}' versionCode='{VERSION}' "), "package/version mismatch")
    signature = subprocess.check_output([apksigner, "verify", "--print-certs", str(apk)], text=True)
    require(re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$",
                       signature, re.M) == [CERT], "original signer mismatch")
    with ZipFile(apk) as archive:
        require(archive.testzip() is None, "APK member CRC")
        embedded = json.loads(archive.read("assets/diagnostics/build-identity-r334.json"))
    require(embedded["source_commit"] == BASE and embedded["source_tree"] ==
            git(base_tree, "rev-parse", "HEAD^{tree}").decode().strip(), "embedded source/tree")
    require(sha(report_manifest) == "5b773de0bc291cc72f2cdb05b7c4d0ff7e7f54220a07548e577b63c46add3c3b",
            "source-manifest from the pinned 211 diagnostic required")
    report = json.loads(report_manifest.read_bytes())
    installed = report["verifiedInstallationR341"]
    expected_installation = {"state": "VERIFIED_INSTALLATION", "sourceCommit": BASE,
                             "installedVersionCode": VERSION, "apkSha256": APK,
                             "certificateSha256": CERT,
                             "releaseManifestSha256": sha(base_tree / "release/release_manifest.json")}
    require(installed == expected_installation, "installed source identity mismatch")
    java = inventory("inheritance/APPLICATION_SOURCE_BASELINE.json")["files"]
    require(len(java) == 1407, "211 source inventory count")
    for row in java:
        require(sha(base_tree / row["path"]) == row["sha256"], "211 source drift: " + row["path"])
    inheritance = inventory("inheritance/173_PATCH_VS_211.json")
    deltas = []
    for row in inheritance:
        name = row["path"]
        require(sha(base_tree / name) == row["installed211_sha256"], "211 inheritance drift: " + name)
        deltas.append({**row, "working_sha256": sha(source / name)})
    return {"planCommit": PLAN, "planManifestSha256": SEAL, "sourceBaseline": BASE,
            "sourceCommit": git(source, "rev-parse", "HEAD").decode().strip(),
            "sourceTree": git(source, "rev-parse", "HEAD^{tree}").decode().strip(),
            "observedInstallation": installed, "sourceManifestSha256": sha(report_manifest),
            "originalApk": {"sha256": APK, "bytes": apk.stat().st_size, "certificateSha256": CERT,
                            "versionCode": VERSION, "package": PACKAGE, "memberCrcVerified": True},
            "historicalInventories":contract_inventory(plan), "productionJavaFilesVerified": len(java), "inheritedFiles": deltas}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("plan-tree", "base-tree", "source", "apk", "report-manifest", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    parser.add_argument("--aapt", required=True)
    parser.add_argument("--apksigner", required=True)
    args = parser.parse_args()
    roots = [p.resolve() for p in (args.plan_tree, args.base_tree, args.source)]
    output = args.output.resolve()
    require(not args.output.is_symlink() and all(not output.is_relative_to(root) for root in roots),
            "fresh external output required")
    result = verify(*roots, args.apk, args.report_manifest, args.aapt, args.apksigner)
    with output.open("x", encoding="utf-8") as stream:
        json.dump(result, stream, ensure_ascii=False, indent=2)
        stream.write("\n")


if __name__ == "__main__":
    main()
