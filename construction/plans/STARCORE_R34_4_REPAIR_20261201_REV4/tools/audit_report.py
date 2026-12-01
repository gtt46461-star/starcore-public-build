#!/usr/bin/env python3
"""Read an original STARCORE diagnostic ZIP, verify raw members, and retain exact scopes.

This is a read-only report reader. It never treats EXECUTED as business PASS,
empty tables as successful capability, or historical observations as current.
"""
import argparse
import collections
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import zipfile


def sha(data):
    return hashlib.sha256(data).hexdigest()


def strict_json(data):
    def pairs(items):
        obj = {}
        for key, value in items:
            if key in obj:
                raise ValueError("DUPLICATE_JSON_KEY:" + key)
            obj[key] = value
        return obj
    return json.loads(data, object_pairs_hook=pairs)


def verify_check_summary(check_rows, summary):
    counts = dict(collections.Counter(item["execution_state"] for item in check_rows.values()))
    if summary["registeredCheckDenominator"] != len(check_rows) or summary["execution"] != counts:
        raise ValueError("CHECK_SUMMARY_DIFFERS_FROM_ROWS")
    return counts


def metric_index(rows, expected_ids=None):
    result = {}
    for row in rows:
        key = row["id"]
        if key in result:
            raise ValueError("DUPLICATE_METRIC:" + key)
        if not isinstance(row.get("r31Evaluation"), dict) or row["r31Evaluation"].get("id") != key:
            raise ValueError("R31_EVALUATION_IDENTITY:" + key)
        for field in (row.get("status"), row["r31Evaluation"].get("status")):
            if not isinstance(field, str) or not field:
                raise ValueError("METRIC_STATUS_MISSING:" + key)
        result[key] = row
    if expected_ids is not None and set(result) != set(expected_ids):
        raise ValueError("REGISTERED_METRIC_SET_CHANGED")
    return result


def checked_names(z):
    names = z.namelist()
    if len(names) != len(set(names)):
        raise ValueError("DUPLICATE_ZIP_MEMBER")
    for item in z.infolist():
        p = PurePosixPath(item.filename)
        if p.is_absolute() or ".." in p.parts or (item.external_attr >> 16) & 0o170000 == 0o120000:
            raise ValueError("UNSAFE_ZIP_MEMBER")
    if sum(i.file_size for i in z.infolist()) > 2_000_000_000:
        raise ValueError("REPORT_SIZE_LIMIT")
    if z.testzip() is not None:
        raise ValueError("ZIP_CRC_FAILED")


def summarize(path, expected_checks=None, expected_metrics=None):
    original = Path(path).read_bytes()
    with zipfile.ZipFile(io.BytesIO(original)) as outer:
        checked_names(outer)
        inners = [n for n in outer.namelist() if PurePosixPath(n).name == "STARCORE_FULL_REPORT.zip"]
        if len(inners) != 1:
            raise ValueError("ONE_INNER_REPORT_REQUIRED")
        indexes = [n for n in outer.namelist() if PurePosixPath(n).name == "index.json"]
        if len(indexes) != 1:
            raise ValueError("ONE_DELIVERY_INDEX_REQUIRED")
        index = json.loads(outer.read(indexes[0]))
        raw_inner = outer.read(inners[0])
    entries = index["files"]
    if len(entries) != 1 or entries[0]["bytes"] != len(raw_inner) or entries[0]["sha256"] != sha(raw_inner):
        raise ValueError("INNER_REPORT_IDENTITY")
    with zipfile.ZipFile(io.BytesIO(raw_inner)) as inner:
        checked_names(inner)
        manifest_raw = inner.read("ARCHIVE_MANIFEST.jsonl")
        if sha(manifest_raw) != index["manifestSha256"]:
            raise ValueError("ARCHIVE_MANIFEST_IDENTITY")
        manifest = [json.loads(line) for line in manifest_raw.splitlines() if line.strip()]
        members = [r for r in manifest if r.get("kind") == "member"]
        names = [r["name"] for r in members]
        if len(names) != len(set(names)) or set(names) != set(inner.namelist()) - {"ARCHIVE_MANIFEST.jsonl"}:
            raise ValueError("MANIFEST_MEMBER_SET")
        checksums = []
        for member in members:
            data = inner.read(member["name"])
            if len(data) != member["raw_bytes"] or sha(data) != member["raw_sha256"]:
                raise ValueError("RAW_MEMBER_IDENTITY:" + member["name"])
            checksums.append({"path": member["name"], "bytes": len(data), "sha256": sha(data)})
        footer = [r for r in manifest if r.get("kind") == "footer"]
        if len(footer) != 1 or footer[0]["members"] != len(members):
            raise ValueError("MANIFEST_MEMBER_COUNT")
        source = json.loads(inner.read("source-manifest.json"))
        semantics = strict_json(inner.read("R31_SEMANTIC_RECEIPT.json"))
        report = json.loads(inner.read("R30_REPORT.json"))
        if sha(inner.read("R30_REPORT.json")) != semantics["reportSha256"]:
            raise ValueError("REPORT_SEMANTIC_SHA_DIFFERS")
        runtime = json.loads(inner.read("runtime-observation.json"))
        for item in (source, semantics):
            if item["snapshotSha256"] != index["rawPayloadCoverageR341"]["snapshotSha256"]:
                raise ValueError("SNAPSHOT_IDENTITY")
        install = source["verifiedInstallationR341"]
        if install["sourceCommit"] != source["sourceCommit"] or install["apkSha256"] != source["apkSha256"]:
            raise ValueError("INSTALLATION_IDENTITY")
        check_rows = semantics["checks"]
        counts = verify_check_summary(check_rows, semantics["checkAssessmentR342"])
        if expected_checks is not None and set(check_rows) != set(expected_checks):
            raise ValueError("REGISTERED_CHECK_SET_CHANGED")
        if semantics.get("jobId") != index["jobId"] or semantics.get("sourceCommit") != source["sourceCommit"]:
            raise ValueError("SEMANTIC_RECEIPT_IDENTITY")
        metrics = metric_index(report["metricResults"], expected_metrics)
        errors = []
        detailed = {}
        for line in inner.read("REPORT_DETAILS.txt").decode().splitlines():
            try:
                row = json.loads(line)
            except json.JSONDecodeError:
                continue
            if row.get("kind") == "check_result":
                detailed[row["id"]] = row
        for key, value in check_rows.items():
            if value["execution_state"] != "EXECUTED":
                detail = detailed.get(key, {})
                errors.append({"id": key, **value, "reason": detail.get("reason"),
                               "error_detail": detail.get("error_detail")})
        business_scope = runtime.get("r341BusinessScope")
        try:
            json.loads(business_scope)
            scope_valid = True
        except (ValueError, TypeError):
            scope_valid = False
        return {"schema": "R344_REVIEWED_REPORT_4", "inputFile": Path(path).name,
                "outerBytes": len(original), "outerSha256": sha(original),
                "innerBytes": len(raw_inner), "innerSha256": sha(raw_inner),
                "manifestSha256": sha(manifest_raw), "verifiedRawMembers": len(members),
                "jobId": index["jobId"], "installation": install,
                "snapshotSha256": source["snapshotSha256"],
                "snapshotCapturedAt": index["rawPayloadCoverageR341"]["snapshotCapturedAt"],
                "rawPayloadCoverage": index["rawPayloadCoverageR341"],
                "registeredCheckIds": sorted(check_rows),
                "checksById": {key: {"execution": row["execution_state"], "outcome": row["domain_outcome"]}
                               for key, row in check_rows.items()},
                "checkExecution": counts,
                "checkDomainOutcomes": dict(collections.Counter(r["domain_outcome"] for r in check_rows.values())),
                "readErrors": errors,
                "metricStatuses": dict(collections.Counter(r["status"] for r in report["metricResults"])),
                "r31EvaluationStatuses": dict(collections.Counter(r["r31Evaluation"]["status"] for r in metrics.values())),
                "metrics": [{k: r.get(k) for k in ("id", "name", "status", "missingReason", "observations", "denominator", "numerator",
                                                     "r31Evaluation", "sampleCount", "role", "population")}
                            for r in metrics.values()],
                "businessScopeValidJson": scope_valid,
                "businessScopeCharacters": len(business_scope or ""),
                "fetchCadence": json.loads(runtime["fetchCadenceR31"]),
                "mainWriterFaultsCurrentProjection": {k: source["mainWriterFaultsR342"].get(k) for k in
                    ("observationState", "reason", "pending", "admitting", "historicalEvidenceScope")},
                "memberChecksums": checksums,
                "boundary": "DIAGNOSTIC_SNAPSHOT; EXECUTED_IS_NOT_PASS; EXCLUDED_RAW_BYTES_NOT_RECONSTRUCTED"}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    parser.add_argument("--check-registry", type=Path)
    parser.add_argument("--metric-registry", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    expected = None
    if args.check_registry:
        expected = [row["check_id"] for row in json.loads(args.check_registry.read_text())]
    expected_metrics = None
    if args.metric_registry:
        expected_metrics = [row["metric_id"] for row in json.loads(args.metric_registry.read_text())]
    result = summarize(args.report, expected, expected_metrics)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x", encoding="utf-8") as stream:
        json.dump(result, stream, ensure_ascii=False, indent=2)
        stream.write("\n")
    print(json.dumps({"output": str(args.output), "versionCode": result["installation"]["installedVersionCode"],
                      "membersVerified": result["verifiedRawMembers"], "checks": result["checkExecution"],
                      "metricStatuses": result["metricStatuses"], "r31EvaluationStatuses": result["r31EvaluationStatuses"]}, ensure_ascii=False))


if __name__ == "__main__":
    main()
