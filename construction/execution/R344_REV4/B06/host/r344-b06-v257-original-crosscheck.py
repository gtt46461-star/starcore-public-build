from pathlib import Path
import hashlib
import json
import sys

sys.path.insert(0, "/workspace/r344-b06-cases/tools/r344")
import b06_training_cases as cases

root = Path("/workspace/r344-plan/construction/plans/STARCORE_R34_4_REPAIR_20261128_COMPLETE/evidence")
old, old_meta, _ = cases.diagnostic(root / "ORIGINAL_DIAGNOSTIC_211.zip", cases.REPORT_211)
new, new_meta, _ = cases.diagnostic(Path("/tmp/r344-b06-report220-original.zip"), cases.REPORT_220)
rule = cases.exact_row(new, "v57_research_task_r967", "task_id", cases.RULE_TASK)
selected = {cases.RULE_INPUT: rule["stream_seq"], **{row["input_hash"]: row["protocol_hash"] for row in new["research_training_recovery_r343"]}}
assert len(selected) == 3
records = {}
for input_hash in sorted(selected):
    registry = cases.exact_row(new, "research_training_input_v2", "input_hash", input_hash)
    protocol = cases.exact_row(new, "research_training_protocol_v2", "protocol_hash", selected[input_hash])
    header = json.loads(protocol["protocol_json"])["header"].encode()
    reconstructed, rows, overlap = cases.encode_original_input(old["draws"], new["draws"], registry, header)
    independently_saved = Path("/tmp/r344-b06-reopened-original", input_hash + ".scdev")
    assert reconstructed == independently_saved.read_bytes() and hashlib.sha256(reconstructed).hexdigest() == input_hash
    old_range = {r["issue"] for r in old["draws"] if r["dirty"] == "0" and registry["first_issue"] <= r["issue"] <= registry["last_issue"]}
    overlap_issue = next(r["issue"] for r in new["draws"] if r["dirty"] == "0" and r["issue"] in old_range)
    only_old = min(old_range - {r["issue"] for r in new["draws"] if r["dirty"] == "0"})
    mutations = [
        ("overlapOpenTimeChanged", old["draws"], [dict(r, open_time=str(int(r["open_time"])+1)) if r["issue"] == overlap_issue else r for r in new["draws"]], "R344_B06_ARCHIVED_DRAW_DISAGREEMENT"),
        ("oneOldOnlyRowRemoved", [r for r in old["draws"] if r["issue"] != only_old], new["draws"], "R344_B06_EXACT_ORIGINAL_SCDEV_REQUIRED")
    ]
    observed = {}
    for label, past, recent, expected in mutations:
        try:
            cases.encode_original_input(past, recent, registry, header)
        except ValueError as error:
            assert str(error) == expected
            observed[label] = str(error)
        else:
            raise RuntimeError("Mutated archive was accepted: " + label)
    records[input_hash] = dict(rows=rows, overlappingRows=overlap, bytes=len(reconstructed), independentlyReopenedSha256=input_hash, observedRefusals=observed)
print(json.dumps(dict(source="4df2d269f794f9c53a98852cf75c3d4f57fe1b10", report211=old_meta, report220=new_meta, originalHostRoundTrip=records), indent=2))
