#!/usr/bin/env python3
"""Check an offline 18-chart evidence package. No Android or scientific-effect verdict."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import sys
import zipfile

sys.dont_write_bytecode = True

IDS = {f"R{i:02}" for i in range(1, 19)}
READ_ONLY = {"R11", "R14", "R18"}
STATUSES = {"APPLIED", "NO_ACTION", "READ_ONLY", "REJECTED", "BLOCKED", "UNKNOWN"}


class BadEvidence(ValueError):
    pass


def need(condition, message):
    if not condition:
        raise BadEvidence(message)


def string(value):
    return isinstance(value, str) and bool(value.strip())


def hexid(value, length=64):
    return isinstance(value, str) and re.fullmatch(f"[a-f0-9]{{{length}}}", value) is not None


def number(value):
    return type(value) in (int, float) and math.isfinite(value)


def unique_pairs(pairs):
    obj = {}
    for key, value in pairs:
        need(key not in obj, f"duplicate JSON key {key}")
        obj[key] = value
    return obj


def decode(body):
    def bad_constant(value):
        raise BadEvidence(f"invalid JSON constant {value}")
    val = json.loads(body, object_pairs_hook=unique_pairs, parse_constant=bad_constant)
    need(isinstance(val, dict), "expected JSON object")
    return val


def load_ref(base, ref, want_json=False):
    need(isinstance(ref, dict) and string(ref.get("path")) and hexid(ref.get("sha256")),
         "missing relative path or SHA-256")
    rel = Path(ref["path"])
    need(not rel.is_absolute() and ".." not in rel.parts, "unsafe evidence path")
    path = (base / rel).resolve(strict=True)
    need(base in path.parents and path.is_file(), "reference outside evidence package")
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            digest.update(chunk)
    need(path.stat().st_size > 0 and digest.hexdigest() == ref["sha256"],
         "empty evidence or wrong digest: " + str(rel))
    if want_json:
        return decode(path.read_bytes())


def expected_role(chart):
    if chart == "R11":
        return "CONFIRM"
    if chart in READ_ONLY:
        return "FUTURE"
    return "TRAIN" if chart == "R08" else "SELECT"


def native_entry(value):
    return string(value) and re.fullmatch(r"[a-zA-Z][.\w$]*#[a-zA-Z]\w*", value) and not re.search(
        r"Activity[#.$]|Fragment[#.$]|#onDraw$|#onCreateView$|#onBindViewHolder$", value)


def captured(base, artifact, ref, as_json=False):
    """Independently reopen original bytes in the supplied run archive.

    member defaults to the local reference path. A byte range can point at a
    captured JSONL record; its hash is exact, including any specified newline.
    """
    load_ref(base, ref)
    if ref["sha256"] == artifact["sha256"]:
        return load_ref(base, ref, True) if as_json else None
    archive = (base / artifact["path"]).resolve(strict=True)
    need(zipfile.is_zipfile(archive), "missing extractable capture: supply the original run ZIP")
    member = ref.get("member", ref["path"])
    need(string(member), "empty capture member")
    with zipfile.ZipFile(archive) as z:
        infos = [info for info in z.infolist() if info.filename == member]
        need(len(infos) == 1 and not infos[0].is_dir(), "missing/ambiguous capture member: "+member)
        size = infos[0].file_size
        start, length = ref.get("offset", 0), ref.get("length", size)
        need(type(start) is int and type(length) is int and start >= 0 and length > 0 and start+length <= size,
             "invalid capture byte range")
        need((base/ref["path"]).stat().st_size == length, "capture member length mismatch")
        digest = hashlib.sha256()
        with z.open(infos[0]) as stream:
            stream.seek(start)
            while length:
                data = stream.read(min(length, 1 << 20))
                need(bool(data), "short capture member")
                digest.update(data)
                length -= len(data)
        need(digest.hexdigest() == ref["sha256"], "capture bytes differ: "+member)
    return load_ref(base, ref, True) if as_json else None


def same_native(row, fields, label):
    for key, value in fields.items():
        need(key in row and json.dumps(row[key], sort_keys=True) == json.dumps(value, sort_keys=True),
             label+" mismatched or missing "+key)


def event(base, m, artifact, chart, packet, phase):
    original = load_ref(base, packet.get("original"), True)
    need(native_entry(packet.get("entry")), "missing normal backend class#method")
    for key, value in [("scope", m["scope"]), ("sourceCommit", m["sourceCommit"]), ("chart", chart),
                       ("captureSha256", m["capture"]["sha256"]), ("entry", packet["entry"]), ("phase", phase)]:
        need(original.get(key) == value, "source event mismatch: "+key)
    key = original.get("eventKey")
    need(string(key), "missing source event key")
    raw = original.get("fragment")
    row = captured(base, artifact, raw, True)
    same_native(row, {"chart": chart, "entry": packet["entry"], "eventKey": key, "phase": phase,
                      "scope": m["scope"], "sourceCommit": m["sourceCommit"]}, "captured event")
    return key, raw["sha256"], row


def object_snapshot(base, artifact, ref, consumer):
    snapshot = load_ref(base, ref, True)
    need(snapshot.get("objectId") == consumer["objectId"] and snapshot.get("kind") == consumer["kind"],
         "snapshot object/kind mismatch")
    state = snapshot.get("businessFields")
    need(isinstance(state, dict) and state, "missing business state")
    # The versioned allow-list is intentionally about semantic state, independent of journal time.
    fields = {"weightsHash", "temperature", "selectedWindow", "selectedPolicy", "researchBudget",
              "sourceKeys", "actionHash", "programHash", "componentPath", "replayPolicy", "ruleHash",
              "approvedParents", "selectedMechanisms", "eligibleSources", "trainedThroughIssue",
              "candidateKey", "costPolicy", "eligible", "issuedQuantum", "status"}
    need(set(state) <= fields, "non-business/unknown snapshot field")
    for k, val in state.items():
        need(val is not None and val != "" and val != {} and val != [], "empty semantic field: "+k)
        if k.endswith("Hash"):
            need(hexid(val), "invalid semantic hash: "+k)
        elif k in {"temperature", "selectedWindow", "researchBudget", "issuedQuantum"}:
            need(number(val) and val >= 0, "invalid semantic number: "+k)
        elif k in {"approvedParents", "eligibleSources", "selectedMechanisms", "sourceKeys"}:
            need(isinstance(val, list) and all(string(item) for item in val)
                 and len(set(val)) == len(val), "invalid/duplicate semantic identity: "+k)
        elif k == "eligible":
            need(type(val) is bool, "invalid eligibility flag")
        elif k == "status":
            need(val in {"ABSENT", "REGISTERED", "PROPOSED", "CREATED", "REJECTED", "ACTIVE",
                         "QUARANTINED", "RETIRED", "QUALITY_PRUNED", "APPLIED"}, "unknown lifecycle status")
        else:
            need(string(val), "invalid business identity: "+k)
    raw = snapshot.get("rawState")
    recorded = captured(base, artifact, raw, True)
    same_native(recorded, {"objectId": consumer["objectId"], "kind": consumer["kind"]}, "captured object")
    native_fields = recorded.get("businessFields", recorded)
    need(isinstance(native_fields, dict), "missing captured business fields")
    same_native(native_fields, state, "captured business state")
    return state, raw["sha256"]


def check_case(base, manifest, artifact, chart, case, action_keys):
    status = case.get("status")
    need(status in STATUSES and string(case.get("name")), "invalid case name/status")
    if status in {"BLOCKED", "UNKNOWN"}:
        trace = load_ref(base, case.get("trace"), True)
        for key, value in [("scope", manifest["scope"]), ("sourceCommit", manifest["sourceCommit"]),
                           ("chart", chart), ("status", status), ("name", case["name"])]:
            need(trace.get(key) == value, "trace identity " + key)
        need(string(trace.get("reason")) and string(trace.get("entry")), "missing blocker/entry")
        load_ref(base, trace.get("original"))
        return status

    producer = load_ref(base, case.get("producer"), True)
    consumer = load_ref(base, case.get("consumer"), True)
    for packet in (producer, consumer):
        for key, value in [("scope", manifest["scope"]), ("sourceCommit", manifest["sourceCommit"]),
                           ("chart", chart)]:
            need(packet.get(key) == value, "packet identity " + key)
    pe, ph, produced = event(base, manifest, artifact, chart, producer, "PRODUCED")
    ce, ch, consumed = event(base, manifest, artifact, chart, consumer, "CONSUMED")
    identity = ("consumerEvent", consumer["entry"], ce)
    need(identity not in action_keys, "consumer event counted twice")
    action_keys.add(identity)
    need(producer["entry"] != consumer["entry"] and pe != ce and ph != ch, "same entry/event/fragment")
    need(consumer.get("name") == case["name"] and consumer.get("status") == status,
         "consumer case/status mismatch")
    need(consumer.get("producerSha256") == case["producer"]["sha256"], "different producer")
    domain = producer.get("domain")
    need(isinstance(domain, dict) and consumer.get("sourceDomain") == domain, "different source domains")
    for key in ("abi", "role", "sourceRun", "target", "parent"):
        need(string(domain.get(key)), "empty source dimension " + key)
    need(hexid(domain.get("datasetHash")) and hexid(domain.get("inputHash")), "invalid input identity")
    need(type(domain.get("revision")) is int and domain["revision"] >= 0, "invalid source revision")
    captured(base, artifact, producer.get("product"))
    same_native(produced, {"domain": domain, "productHash": producer["product"]["sha256"]}, "producer")
    same_native(consumed, {"sourceDomain": domain, "productHash": producer["product"]["sha256"],
                           "status": status, "changedObjects": consumer.get("changedObjects"),
                           "consumerVersion": consumer.get("consumerVersion")}, "consumer")
    need(string(consumer.get("consumerVersion")), "missing consumer version")
    writes = consumer.get("changedObjects")
    need(type(writes) is int and writes >= 0, "missing changedObjects")
    if chart in READ_ONLY:
        need(status in {"READ_ONLY", "REJECTED"} and writes == 0, "formal view may never optimize")
    else:
        need(status != "READ_ONLY", "action-capable view marked formal-only")
    if status != "REJECTED":
        need(domain["role"] == expected_role(chart), "view-specific source role mismatch")
    if status in {"APPLIED", "NO_ACTION"}:
        label, decision = producer.get("latestLabelOrdinal"), consumer.get("decisionOrdinal")
        through, available, prepared = (domain.get("throughOrdinal"), domain.get("availableAt"),
                                        consumer.get("preparedAt"))
        used = producer.get("labelsUsed")
        same_native(produced, {"labelsUsed": used}, "label source")
        if used or label is not None or "latestLabelOrdinal" in produced:
            same_native(produced, {"latestLabelOrdinal": label}, "label source")
        same_native(consumed, {"decisionOrdinal": decision, "preparedAt": prepared}, "action time")
        need(type(used) is bool and (type(label) is int and label >= 0 if used else
                                     label is None or type(label) is int and label == -1),
             "missing label-use declaration or ordinal")
        need(all(type(i) is int for i in (through, decision, available, prepared))
             and 0 <= through < decision and 0 <= available <= prepared
             and (not used or label <= through),
             "late label/source/product or missing PIT boundary")
    if status in {"APPLIED", "REJECTED"} or "before" in consumer or "after" in consumer:
        need(string(consumer.get("kind")) and string(consumer.get("objectId")), "unlocated object")
        before, after = (object_snapshot(base, artifact, consumer.get(key), consumer) for key in ("before", "after"))
        same_native(consumed, {"objectId": consumer["objectId"], "kind": consumer["kind"],
                               "beforeRawSha256": before[1], "afterRawSha256": after[1]}, "consumer object")
        need(set(before[0]) == set(after[0]), "business projection changed across snapshots")
        if status == "APPLIED":
            need(before[0] != after[0] and before[1] != after[1], "unchanged business state")
        else:
            need(before[0] == after[0], "rejection/no-change contradicts business state")
    if status == "APPLIED":
        need(writes > 0, "no application")
        if chart in {"R15", "R16"} or consumer.get("kind") in {"RESOURCE_QUANTUM", "REPLAY_ALLOCATION"} or consumer.get("budget") is not None:
            need(number(consumer.get("budget")) and consumer["budget"] > 0, "missing/invalid allocation budget")
        key = consumer.get("consumeKey")
        same_native(consumed, {"consumeKey": key}, "consume key")
        if consumer.get("budget") is not None:
            same_native(consumed, {"budget": consumer["budget"]}, "action budget")
        need(string(key) and key not in action_keys, "missing/duplicate consumeKey")
        semantic_key = (chart, domain["sourceRun"], producer["product"]["sha256"],
                        consumer["entry"], consumer["objectId"], before[1], after[1])
        need(semantic_key not in action_keys, "duplicate application under another key")
        action_keys.update((key, semantic_key))
    elif status == "READ_ONLY":
        keys = consumer.get("sourceKeys")
        need(isinstance(keys, list) and all(string(k) for k in keys) and len(set(keys)) == len(keys),
             "invalid/duplicate read-only source keys")
        captured(base, artifact, consumer.get("readback"))
        same_native(consumed, {"sourceKeys": keys, "readbackHash": consumer["readback"]["sha256"]}, "observer")
        if not keys:
            need(consumed.get("complete") is True and type(consumed.get("rowCount")) is int and
                 consumed["rowCount"] == 0 and string(consumed.get("queryKey")) and string(consumed.get("snapshotKey")),
                 "empty readback without completed source query")
    else:
        need(writes == 0 and string(consumer.get("reason")), "unexplained no-change/rejection")
        gate = captured(base, artifact, consumer.get("gate"), True)
        same_native(consumed, {"reason": consumer["reason"], "gateHash": consumer["gate"]["sha256"]}, "decision")
        same_native(gate, {"chart": chart, "eventKey": ce, "status": status, "reason": consumer["reason"],
                           "changedObjects": 0, "sourceRun": domain["sourceRun"]}, "actual gate")
    return status


def inspect(path):
    path = path.resolve(strict=True)
    m = decode(path.read_bytes())
    need(m.get("format") == "STARCORE_RESEARCH_RECEIPTS_1", "wrong receipt version")
    scope = m.get("scope")
    need(scope in {"ENGINEERING", "FIELD"} and hexid(m.get("sourceCommit"), 40), "scope/sourceCommit")
    capture = load_ref(path.parent, m.get("capture"), True)
    need(capture.get("scope") == scope and capture.get("sourceCommit") == m.get("sourceCommit")
         and string(capture.get("runId")), "wrong capture scope/source/run")
    load_ref(path.parent, capture.get("sourceArtifact"))
    need(isinstance(m.get("charts"), dict) and set(m["charts"]) == IDS, "expected exactly R01–R18")
    need(m.get("quality") == "NOT_EVALUATED_BY_THIS_TOOL", "research receipts cannot certify quality")
    action_keys = set()
    rows, pending = {}, []
    for chart, cases in sorted(m["charts"].items()):
        need(isinstance(cases, list) and cases, chart + ": missing cases, use explicit UNKNOWN")
        seen, names = [], set()
        for case in cases:
            try:
                need(isinstance(case, dict) and string(case.get("name")), "malformed case")
                need(case["name"] not in names, "duplicate case name")
                names.add(case["name"])
                seen.append(check_case(path.parent, m, capture["sourceArtifact"], chart, case, action_keys))
            except (BadEvidence, OSError, TypeError, KeyError, UnicodeError, json.JSONDecodeError) as err:
                raise BadEvidence(f"{chart}/{case.get('name','?') if isinstance(case,dict) else '?'}: {err}") from err
        rows[chart] = {s: seen.count(s) for s in sorted(set(seen))}
        waiting = bool(set(seen) & {"UNKNOWN", "BLOCKED"})
        required = "READ_ONLY" if chart in READ_ONLY else "APPLIED"
        if scope == "ENGINEERING":
            waiting |= required not in seen or "REJECTED" not in seen
        else:
            waiting |= required not in seen and (chart in READ_ONLY or "NO_ACTION" not in seen)
        if waiting:
            pending.append(chart)
    result = "INCOMPLETE" if pending else ("ENGINEERING_EVIDENCE_CHECKED" if scope == "ENGINEERING"
                                          else "FIELD_OBSERVATIONS_CHECKED")
    return {"status": result, "verificationLevel": "INDEX_INTEGRITY_ONLY", "androidExecution": "NOT_VERIFIED", "scope": scope, "sourceCommit": m["sourceCommit"], "charts": rows,
            "pending": pending, "naturalQuality": "NOT_EVALUATED_BY_THIS_TOOL"}


def self_test():
    from test_research_receipts_r8 import run_tests
    run_tests(Path(__file__))


def main():
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("manifest", type=Path, nargs="?")
    args.add_argument("--self-test", action="store_true")
    opts = args.parse_args()
    if opts.self_test:
        self_test()
        return 0
    if not opts.manifest:
        args.error("specify a manifest or --self-test")
    result = inspect(opts.manifest)
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 2 if result["pending"] else 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (BadEvidence, OSError, ValueError, KeyError, TypeError, zipfile.BadZipFile) as error:
        print("INVALID:", error, file=sys.stderr)
        sys.exit(1)
