"""Check the construction dependency graph, report routing, actual batch text and supplied originals."""
import argparse
from collections import Counter
from pathlib import Path
import json
import subprocess
import sys

sys.dont_write_bytecode = True
from verify_plan import ROOT, data, require
import verify_revision8
import reopen_diagnostic_routes


def verify_contracts():
    cards = {r["id"]: r for r in data("repair_cards.json")}
    order = data("construction_order.json")
    require([r["card"] for r in order] == list(cards), "31 cards in construction order")
    seen = set()
    pages = {c["wave"]: (ROOT / "batches" / (c["wave"] + ".md")).read_text() for c in cards.values()}
    for row in order:
        cid = row["card"]
        c = cards[cid]
        require(row["wave"] == c["wave"] and set(row["requires"]) <= seen, "dependent on later or unknown card " + cid)
        require(len(set(row["requires"])) == len(row["requires"]), "duplicate prerequisites " + cid)
        require(row["localReadback"] in c["acceptance"] and row["output"] in c["acceptance"], "local product missing " + cid)
        for doc in c["revision9Contracts"]:
            require((ROOT/doc).is_file() and "(../"+doc+")" in pages[c["wave"]], "missing construction contract " + cid)
        seen.add(cid)
    findings = data("revision9_findings.json")
    require([r["id"] for r in findings] == [f"E{i:02}" for i in range(1,12)],"group coverage")
    for row in findings:
        c = cards[row["card"]]
        require(row["change"] in c["modifications"] and row["acceptance"] in c["acceptance"],"construction text mismatch "+row["id"])
        for cid in [c["id"], *row["consumers"]]:
            require(row["document"] in cards[cid]["revision9Contracts"], "missing connected contract "+cid)
    routes = data("diagnostic_routes.json")
    indexed = {r["id"]:r for r in data("report_coverage.json")["checks"]}
    require(len(indexed) == len(routes["checks"]) == 96,"96 report IDs")
    for row in routes["checks"]:
        r=indexed[row["check"]]
        require(row["domainOwner"] in cards and r["domainOwner"]==row["domainOwner"] and row["domainOwner"] in r["cards"]
                and row["captureOwner"] == r["readFailureOwner"] == ("A02" if r["execution"]=="READ_ERROR" else None)
                and row["execution_state"]==r["execution"] and row["domain_outcome"]==r["outcome"],"lookup route mismatch "+r["id"])
    require(Counter(r["check"] for r in routes["nested"])=={"RSEC-066":9,"RSEC-069":11,"RSEC-071":17,"RSEC-074":14},
            "nested report finding counts")
    return {"orderedCards":len(seen),"correctionGroups":len(findings),"reportRoutes":len(indexed),"subFindings":len(routes["nested"])}


def run(name, *extra):
    p = subprocess.run([sys.executable,"-B",str(ROOT/"tools"/name),*map(str,extra)],text=True,
                       stdout=subprocess.PIPE,check=True)
    try:
        return json.loads(p.stdout)
    except json.JSONDecodeError:
        return p.stdout.strip().splitlines()


def check(args):
    result = verify_revision8.verify(args)
    result["revision9"] = verify_contracts()
    if args.report:
        require(reopen_diagnostic_routes.replay(args.report)==data("diagnostic_routes.json"),"catalog originals differ")
    result["storage"] = run("test_storage_recovery.py", *(["--report",args.report] if args.report else []))
    if args.source:
        result["rolling"] = run("test_live_capacity.py","--repo",args.source)
        result["researchActivation"] = run("test_research_activation.py","--source",args.source,
                                           *(["--report",args.report] if args.report else []))
        if args.candidate_artifacts:
            result["runtimeCause"] = run("test_runtime_causal.py",args.source,args.candidate_artifacts/"field-296-device-evidence.zip")
        if args.android_jar:
            add = ["--runtime-device-evidence",args.candidate_artifacts/"field-296-device-evidence.zip"] if args.candidate_artifacts else []
            result["compiler"] = run("test_compiler_path.py","--source",args.source,"--android-jar",args.android_jar,*add)
    result['scope9'] = {"androidPlatformProbe": bool(args.android_jar and args.source),
                        "releaseBuildUnderRevision9": False,"naturalAssetPerformanceUnderRevision9": "PENDING"}
    return result


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    for k in ["source","report","candidate-artifacts","previous-plan","android-jar"]:
        ap.add_argument("--"+k,type=Path)
    args=ap.parse_args()
    if args.android_jar and not args.source:ap.error("--android-jar requires --source")
    print(json.dumps(check(args),ensure_ascii=False,indent=2))
