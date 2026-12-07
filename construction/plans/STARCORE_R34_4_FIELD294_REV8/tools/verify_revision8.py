"""Reconcile instructions and optionally replay the pinned application and original diagnostic artifacts."""
import argparse
from hashlib import sha256
import json
from pathlib import Path
import subprocess
import sys

sys.dont_write_bytecode = True
import inspect_release_routes
import verify_revision7
from verify_plan import ROOT, data, require


def fixture(name, *args):
    result = subprocess.run([sys.executable, "-B", str(ROOT / "tools" / name), *map(str, args)],
                            check=True, stdout=subprocess.PIPE, text=True)
    try:
        body = json.loads(result.stdout)
    except json.JSONDecodeError:
        return result.stdout.strip().splitlines()
    if name == "test_batch_receipt.py":
        return {key: body[key] for key in ("scope", "accepted", "rejected")}
    return body


def verify(args):
    result = verify_revision7.verify(args.source, args.report)
    rows = data("revision8_findings.json")
    cards = {c["id"]: c for c in data("repair_cards.json")}
    expected_ids = [f"D{i:02}" for i in range(1, 16)]
    require([r["id"] for r in rows] == expected_ids, "15 separate revision findings")
    table = (ROOT / "REV8_AUDIT.md").read_text()
    for row in rows:
        key = row["id"]
        owner = cards[row["owner"]]
        require(f'〔{key}〕' + row["change"] in owner["modifications"], "orphan construction instruction " + key)
        require(f'〔{key}〕' + row["accept"] in owner["acceptance"], "orphan acceptance instruction " + key)
        require(row["contract"] in owner["revision6Contracts"] and row["defect"] in table
                and "|" not in row["defect"], "contract or public table differs " + key)
        for cid in row["consumers"]:
            require(key in cards[cid]["acceptance"] and row["contract"] in cards[cid]["revision6Contracts"],
                    "missing downstream readback " + cid + "/" + key)
    old = args.previous_plan
    old_graph = ["--previous", old / "tools/check_research_receipts.py"] if old else []
    old_role = ["--previous-tool", old / "tools/verify_role_evidence.py"] if old else []
    if old:
        known = data("previous_tools.json")
        for name, digest in known.items():
            require(sha256((old / "tools" / name).read_bytes()).hexdigest() == digest, "wrong prior tool " + name)
    result["batchFixture"] = fixture("test_batch_receipt.py")
    result["chartEvidenceFixture"] = fixture("test_research_receipts_r8.py", *old_graph)
    result["roleFixture"] = fixture("test_role_evidence.py", *old_role)
    if args.source:
        result["dispatch"] = inspect_release_routes.inspect(args.source)
        result["chartQuery"] = fixture("test_chart_selection.py", "--source", args.source)
        result["featureBoundary"] = fixture("test_creation_boundary.py", "--source", args.source)
    if args.candidate_artifacts:
        path = args.candidate_artifacts
        output = subprocess.check_output([sys.executable, "-B", str(ROOT / "tools/reopen_candidate_296.py"),
                *[str(path / f"field-296-{name}.zip") for name in ("signed","device-evidence","regression")]], text=True)
        require(json.loads(output) == data("candidate296_replay.json"), "296 original evidence mismatch")
    result.update(findings=len(rows), originalPhone294Reopened=bool(args.report),
                  originalEngineering296Reopened=bool(args.candidate_artifacts), scopedHostSourceTests=bool(args.source),
                  immutableRev7AdversarialComparison=bool(old), newAndroidBuildFromRevision8=False)
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path)
    parser.add_argument("--report", type=Path)
    parser.add_argument("--candidate-artifacts", type=Path)
    parser.add_argument("--previous-plan", type=Path)
    print(json.dumps(verify(parser.parse_args()), ensure_ascii=False, indent=2))
