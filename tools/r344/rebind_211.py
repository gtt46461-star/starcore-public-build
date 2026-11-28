#!/usr/bin/env python3
"""Recompute the current semantic proof from the exact 211 inventory and reviewed bytes."""
import argparse
import copy
import hashlib
import json
import os
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.extend([str(ROOT / "scripts"), str(ROOT / "tools/r33")])
import r967_semantic_identity as semantics
import advance_release_version as version
from build_identity import BASE, BINDING, PLAN_SHA
from verify_plan_binding import require, safe

OUTPUTS = ("release/research_dependencies_r967.json", "release/r82_training_invalidation.json")


def original(name):
    return subprocess.check_output(["git", "-C", str(ROOT), "show", BASE + ":" + name])


def encode(value):
    return (json.dumps(value, ensure_ascii=False, sort_keys=True, indent=2) + "\n").encode()


def derive():
    manifest, proof = (semantics.identity_json(original(n)) for n in OUTPUTS)
    rows = semantics.identity_json((ROOT / "tools/r344/b00_reviewed_inputs.json").read_bytes())
    approved = {r["path"]:r for r in rows}
    require(len(rows) == len(approved), "duplicate semantic review")
    records = {r["path"]:r for r in manifest["files"]}
    require(set(records) == semantics.controlled_paths(ROOT), "production inventory requires explicit review")
    deltas = {r["path"]:r for r in proof["controlled_changes"]}
    old = {r["path"]:r for r in semantics.identity_json(original(proof["controlled_baseline_file"]))["files"]}
    provenance = []
    verified = set()
    changes = subprocess.check_output(["git", "-C", str(ROOT), "diff", "--name-only", BASE, "--"]).decode().splitlines()
    for path, row in sorted(records.items()):
        if row["role"] == "PROVENANCE":
            continue
        raw = safe(ROOT, path).read_bytes()
        actual = semantics.digest(raw)
        provenance.append([path, actual])
        if path not in changes:
            continue
        entry = approved.get(path)
        require(entry and entry["role"] == row["role"] and entry["after_sha256"] == actual
                and entry["before_sha256"] == semantics.digest(original(path)),
                "unreviewed semantic delta: " + path)
        verified.add(path)
        if "dynamic_review_sha256" in row or (row["role"] in ("NUMERIC","BUILD_CONTRACT") and
                path.endswith(".java") and semantics.DYNAMIC.search(raw.decode())):
            row["dynamic_review_sha256"] = actual
        base = old.get(path, {})
        if (base.get("sha256"), base.get("role")) == (actual, row["role"]):
            deltas.pop(path, None)
        else:
            deltas[path] = dict(path=path, before_role=base.get("role", ""), after_role=row["role"],
                                before_sha256=base.get("sha256", ""), after_sha256=actual,
                                reviewer="STARCORE R34.4 exact 211 source review", rationale=entry["rationale"])
    require(verified == set(approved), "semantic review coverage mismatch")
    proof["controlled_changes"] = [deltas[k] for k in sorted(deltas)]
    proof["reviewed_input_provenance_sha256"] = semantics.digest(semantics.canonical(provenance).encode())
    return [encode(manifest), encode(proof)]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--journal", type=Path, required=True)
    parser.add_argument("--resume", action="store_true")
    args = parser.parse_args()
    journal = args.journal.absolute()
    require(not journal.resolve().is_relative_to(ROOT) and
            not any(p.is_symlink() for p in (journal, *journal.parents)), "external journal required")
    binding = json.loads((ROOT / BINDING).read_bytes())
    require(binding["repairBatch"] == "B00" and binding["planSha256"] == PLAN_SHA, "B00 identity required")
    with version.repo_version_lock(ROOT):
        pair = derive()
        hashes = {name:{"before":semantics.digest(original(name)), "after":semantics.digest(body)}
                  for name, body in zip(OUTPUTS, pair)}
        record = {"plan":PLAN_SHA, "sourceBaseline":BASE, "binding":binding, "files":hashes}
        if args.resume:
            require(json.loads((journal/"semantic.json").read_bytes()) == record, "semantic journal drift")
        else:
            require(all(safe(ROOT,n).read_bytes() == original(n) for n in OUTPUTS), "retain existing semantic changes")
            journal.mkdir(mode=0o700, parents=True, exist_ok=False)
            version.atomic(journal/"semantic.json", encode(record))
        for name, body in zip(OUTPUTS, pair):
            require(safe(ROOT,name).read_bytes() in (original(name), body), "retain changed input: " + name)
        for name, body in zip(OUTPUTS, pair):
            if safe(ROOT,name).read_bytes() != body:
                version.atomic(safe(ROOT,name), body)
        value = semantics.build(ROOT)
        require(not value["compatible_predecessor_rules_sha256"], "unexpected historical qualification")
        subprocess.run([sys.executable, "-B", str(ROOT / "scripts/r967_semantic_identity.py")], check=True)
        subprocess.run([sys.executable, "-B", str(ROOT / "scripts/r967_semantic_identity.py"), "--check"], check=True)
        version.atomic(journal/"readback.json", encode({"rule":value["training_rule_sha256"], "files":hashes}))


if __name__ == "__main__":
    main()
