#!/usr/bin/env python3
"""Compare an original diagnostic to the frozen 220 report and a published delivery."""
import argparse
import json
from pathlib import Path

from audit_report import metric_index, summarize


def keyed(rows, key):
    result = {row[key]: row for row in rows}
    if len(result) != len(rows):
        raise ValueError("DUPLICATE_REGISTRY_ID:" + key)
    return result


def compare(baseline, report, delivery, coverage):
    apk = delivery["apk"]
    install = report["installation"]
    if install["state"] != "VERIFIED_INSTALLATION" or apk["signatureVerified"] is not True:
        raise ValueError("UNVERIFIED_INSTALLATION_OR_DELIVERY")
    expected = (delivery["sourceCommit"], apk["sha256"], apk["versionCode"], apk["certificateSha256"])
    actual = tuple(install[key] for key in
                   ("sourceCommit", "apkSha256", "installedVersionCode", "certificateSha256"))
    if expected != actual or install["certificateSha256"] != baseline["installation"]["certificateSha256"]:
        raise ValueError("DELIVERY_IDENTITY_DIFFERS")
    if coverage["outerSha256"] != baseline["outerSha256"]:
        raise ValueError("UNBOUND_BASELINE_COVERAGE")
    checks = keyed(coverage["checks"], "check_id")
    metrics = keyed(coverage["metrics"], "id")
    if set(baseline["checksById"]) != set(checks) or set(report["checksById"]) != set(checks):
        raise ValueError("REGISTERED_CHECK_SET_CHANGED")
    old_metrics = metric_index(baseline["metrics"], metrics)
    new_metrics = metric_index(report["metrics"], metrics)
    check_rows = []
    for key, owner in checks.items():
        before = baseline["checksById"][key]
        after = report["checksById"][key]
        check_rows.append({"id": key, "before": before, "after": after, "changed": before != after,
                           "issueIds": owner["issues"], "batches": owner["batches"],
                           "evidenceRef": owner["evidenceRef"]})
    metric_rows = []
    for key, owner in metrics.items():
        def projection(row):
            return {"metricStatus": row["status"], "r31EvaluationStatus": row["r31Evaluation"]["status"],
                    "role": row.get("role"), "sampleCount": row.get("sampleCount"),
                    "numerator": row.get("numerator"), "denominator": row.get("denominator"),
                    "missingReason": row.get("missingReason")}
        before, after = projection(old_metrics[key]), projection(new_metrics[key])
        metric_rows.append({"id": key, "before": before, "after": after, "changed": before != after,
                            "issueIds": owner["issues"], "batches": owner["batches"],
                            "evidenceLocator": "R30_REPORT.json metricResults[id=" + key + "]"})
    same = baseline["outerSha256"] == report["outerSha256"]
    if same:
        comparison = "SAME_REPORT"
    elif baseline["snapshotSha256"] == report["snapshotSha256"]:
        comparison = "SAME_SNAPSHOT"
    elif baseline["installation"]["apkSha256"] == install["apkSha256"]:
        comparison = "SAME_APK_NEW_SNAPSHOT"
    else:
        comparison = "DIFFERENT_APK_SEPARATE_OBSERVATIONS"
    return {"scope": comparison, "baselineReportSha256": baseline["outerSha256"],
            "reportSha256": report["outerSha256"], "snapshotSha256": report["snapshotSha256"],
            "installation": install, "checks": check_rows, "metrics": metric_rows,
            "engineeringAcceptance": "REQUIRES_INDEPENDENT_BATCH_RECEIPT",
            "naturalQuality": "NO_INFERENCE_FROM_STATUS_TRANSITIONS"}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--delivery", type=Path, required=True,
                        help="DELIVERY.json obtained from the matching published release")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    audit = Path(__file__).resolve().parents[1] / "audit"
    read = lambda path: json.loads(path.read_text(encoding="utf-8"))
    coverage = read(audit / "REPORT_220_COVERAGE.json")
    baseline = read(audit / "REPORT_220_VERIFIED.json")
    result = summarize(args.report, [r["check_id"] for r in coverage["checks"]],
                        [r["id"] for r in coverage["metrics"]])
    summary = compare(baseline, result, read(args.delivery), coverage)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x", encoding="utf-8") as stream:
        json.dump(summary, stream, ensure_ascii=False, indent=2)
        stream.write("\n")
    print(json.dumps({"scope": summary["scope"], "checks": len(summary["checks"]),
                      "metrics": len(summary["metrics"]), "output": str(args.output)}, ensure_ascii=False))


if __name__ == "__main__":
    main()
