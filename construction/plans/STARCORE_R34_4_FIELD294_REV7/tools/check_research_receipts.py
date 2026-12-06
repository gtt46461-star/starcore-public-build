#!/usr/bin/env python3
"""Check an offline 18-chart evidence package. No Android or scientific-effect verdict."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import sys
import tempfile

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


def event(base, m, chart, packet, phase):
    original = load_ref(base, packet.get("original"), True)
    need(native_entry(packet.get("entry")), "missing normal backend class#method")
    for key, value in [("scope", m["scope"]), ("sourceCommit", m["sourceCommit"]), ("chart", chart),
                       ("captureSha256", m["capture"]["sha256"]), ("entry", packet["entry"]), ("phase", phase)]:
        need(original.get(key) == value, "source event mismatch: "+key)
    key = original.get("eventKey")
    need(string(key), "missing source event key")
    raw = original.get("fragment")
    load_ref(base, raw)
    return key, raw["sha256"]


def object_snapshot(base, ref, consumer):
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
    load_ref(base, snapshot.get("rawState"))
    return state, snapshot["rawState"]["sha256"]


def check_case(base, manifest, chart, case, action_keys):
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
    pe, ph = event(base, manifest, chart, producer, "PRODUCED")
    ce, ch = event(base, manifest, chart, consumer, "CONSUMED")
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
    load_ref(base, producer.get("product"))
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
        need(type(used) is bool and (label is not None) == used, "missing label-use declaration or ordinal")
        need(all(type(i) is int for i in (through, decision, available, prepared))
             and 0 <= through < decision and 0 <= available <= prepared
             and (label is None or type(label) is int and 0 <= label <= through),
             "late label/source/product or missing PIT boundary")
    if status in {"APPLIED", "REJECTED"} or "before" in consumer or "after" in consumer:
        need(string(consumer.get("kind")) and string(consumer.get("objectId")), "unlocated object")
        before, after = (object_snapshot(base, consumer.get(key), consumer) for key in ("before", "after"))
        if status == "APPLIED":
            need(before[0] != after[0] and before[1] != after[1], "unchanged business state")
        else:
            need(before == after, "rejection/no-change contradicts business state")
    if status == "APPLIED":
        need(writes > 0, "no application")
        if chart in {"R15", "R16"} or consumer.get("kind") in {"RESOURCE_QUANTUM", "REPLAY_ALLOCATION"} or consumer.get("budget") is not None:
            need(number(consumer.get("budget")) and consumer["budget"] > 0, "missing/invalid allocation budget")
        key = consumer.get("consumeKey")
        need(string(key) and key not in action_keys, "missing/duplicate consumeKey")
        semantic_key = (chart, domain["sourceRun"], producer["product"]["sha256"],
                        consumer["entry"], consumer["objectId"], before[1], after[1])
        need(semantic_key not in action_keys, "duplicate application under another key")
        action_keys.update((key, semantic_key))
    elif status == "READ_ONLY":
        keys = consumer.get("sourceKeys")
        need(isinstance(keys, list) and keys and all(string(k) for k in keys) and len(set(keys)) == len(keys),
             "empty or duplicate read-only source keys")
        load_ref(base, consumer.get("readback"))
        need(consumer["readback"]["sha256"] not in {ph, producer["product"]["sha256"],
             producer["original"]["sha256"], case["producer"]["sha256"]}, "producer substituted for independent readback")
    else:
        need(writes == 0 and string(consumer.get("reason")), "unexplained no-change/rejection")
        load_ref(base, consumer.get("gate"))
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
                seen.append(check_case(path.parent, m, chart, case, action_keys))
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
    # Synthetic offline witnesses, never Android or field evidence.
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        def save(obj):
            body = json.dumps(obj, sort_keys=True).encode()
            key = hashlib.sha256(body).hexdigest()
            (root / key).write_bytes(body)
            return {"path": key, "sha256": key}
        def unpack(ref):
            return decode((root / ref["path"]).read_bytes())
        def build(scope):
            m = {"format": "STARCORE_RESEARCH_RECEIPTS_1", "scope": scope, "sourceCommit": "1"*40,
                 "quality": "NOT_EVALUATED_BY_THIS_TOOL", "charts": {}}
            top = dict(scope=scope, sourceCommit=m["sourceCommit"])
            m["capture"] = save(dict(top, runId=scope+"-session", sourceArtifact=save({"syntheticRun":scope})))
            for chart in sorted(IDS):
                cases = m["charts"][chart] = []
                domain = {"role": expected_role(chart), "abi": "fixture", "sourceRun": chart,
                          "parent": "test-domain", "target": "5", "revision": 1, "throughOrdinal": 3,
                          "availableAt": 10, "datasetHash": "2"*64, "inputHash": "3"*64}
                def eventref(phase, entry, name):
                    fragment = save(dict(testRun=scope, journal=phase, view=chart, name=name))
                    return save(dict(top, entry=entry, chart=chart, phase=phase, eventKey=chart+name+phase,
                                captureSha256=m["capture"]["sha256"], fragment=fragment))
                entry = "SyntheticResearch#produce"
                original = eventref("PRODUCED", entry, "frame")
                prod = save(dict(top, chart=chart, entry=entry, original=original, domain=domain,
                                 labelsUsed=chart!="R08", latestLabelOrdinal=None if chart=="R08" else 1, product=save({"frame":chart})))
                def snap(value):
                    raw = save(dict(synthetic=True, chart=chart, run=scope, selectedWindow=value))
                    return save(dict(kind="TEST", objectId=chart, businessFields={"selectedWindow":value}, rawState=raw))
                actual = "READ_ONLY" if chart in READ_ONLY else "APPLIED" if scope=="ENGINEERING" else "NO_ACTION"
                for status in ([actual, "REJECTED"] if scope=="ENGINEERING" else [actual]):
                    end = "SyntheticConsumer#read" if actual=="READ_ONLY" else "SyntheticConsumer#choose"
                    original = eventref("CONSUMED", end, status)
                    raw = unpack(original)["fragment"]
                    con = dict(top, name=status, status=status, chart=chart, entry=end, original=original,
                               sourceDomain=domain, producerSha256=prod["sha256"], consumerVersion="test",
                               changedObjects=int(status=="APPLIED"), reason="test", gate=raw, sourceKeys=[chart],
                               readback=raw, kind="TEST", objectId=chart, consumeKey=chart,
                               before=snap(8), after=snap(16 if status=="APPLIED" else 8),
                               decisionOrdinal=4, preparedAt=12)
                    if chart in {"R15", "R16"}:
                        con["budget"] = 1
                    cases.append({"name": status, "status": status, "producer": prod, "consumer": save(con)})
            return m
        def run(m):
            index = root/"manifest.json"
            index.write_text(json.dumps(m))
            return inspect(index)
        def must_reject(m, expected):
            try:
                run(m)
            except BadEvidence as err:
                need(expected in str(err), "unexpected rejection "+str(err))
                return
            raise AssertionError("invalid evidence accepted: "+expected)
        def alter(m, chart, mutate, expected, case_index=0):
            case = m["charts"][chart][case_index]
            prev = dict(case)
            p, c = unpack(case["producer"]), unpack(case["consumer"])
            mutate(p,c)
            case["producer"] = save(p)
            c["producerSha256"] = case["producer"]["sha256"]
            case["consumer"] = save(c)
            try:
                must_reject(m, expected)
            finally:
                case.update(prev)
        def role(value):
            def change(p,c):
                p["domain"]["role"] = value
                c["sourceDomain"] = p["domain"]
            return change
        def shared_raw(p,c):
            c["original"] = save(dict(unpack(c["original"]), fragment=unpack(p["original"])["fragment"]))
        def only_clock(p,c):
            old = unpack(c["before"])
            c["after"] = save(dict(old, clock=999))
        def read_own(p,c):
            c["readback"] = p["product"]
        def shared_entry(p,c):
            c["entry"] = p["entry"]
            c["original"] = save(dict(unpack(c["original"]),entry=p["entry"]))
        def ui(p,c):
            for packet in (p,c):
                packet["entry"]="ChartsActivity#onDraw"
                packet["original"]=save(dict(unpack(packet["original"]),entry=packet["entry"]))
        eng=build("ENGINEERING")
        assert run(eng)["status"]=="ENGINEERING_EVIDENCE_CHECKED"
        alter(eng,"R08",role("SELECT"),"view-specific source role")
        alter(eng,"R01",role("TRAIN"),"view-specific source role")
        alter(eng,"R11",lambda p,c:c.update(sourceKeys=["x","x"]),"duplicate read-only")
        alter(eng,"R11",read_own,"independent readback")
        alter(eng,"R18",lambda p,c:c.pop("before"),"missing relative path",1)
        alter(eng,"R01",only_clock,"unchanged business state")
        alter(eng,"R08",shared_raw,"same entry/event/fragment")
        alter(eng,"R08",shared_entry,"same entry/event/fragment")
        alter(eng,"R08",ui,"normal backend class#method")
        alter(eng,"R05",lambda p,c:c.update(sourceDomain={}),"different source domains")
        alter(eng,"R15",lambda p,c:c.pop("budget"),"allocation budget")
        # A formal rejection can carry the wrong input role when its failed attempt and zero write are evidenced.
        r18=eng["charts"]["R18"][1]
        copy=dict(r18)
        p,c=unpack(r18["producer"]),unpack(r18["consumer"])
        role("SELECT")(p,c)
        r18["producer"]=save(p)
        c["producerSha256"]=r18["producer"]["sha256"]
        r18["consumer"]=save(c)
        assert run(eng)["status"]=="ENGINEERING_EVIDENCE_CHECKED"
        r18.update(copy)
        eng["charts"]["R17"].pop()
        assert run(eng)["pending"]==["R17"]
        eng["scope"]="FIELD"
        must_reject(eng,"wrong capture scope")
        field=build("FIELD")
        assert run(field)["status"]=="FIELD_OBSERVATIONS_CHECKED"
        alter(field,"R08",role("SELECT"),"view-specific source role")
        alter(field,"R02",role("TRAIN"),"view-specific source role")
        alter(field,"R13",lambda p,c:c.update(preparedAt=1),"late label/source")
        alter(field,"R13",lambda p,c:p.update(latestLabelOrdinal=4),"late label/source")
        alter(field,"R13",lambda p,c:c.update(decisionOrdinal=3),"late label/source")
        alter(field,"R13",lambda p,c:c.update(original=save(dict(unpack(c["original"]),scope="ENGINEERING"))),"source event mismatch: scope")
        field["charts"]["R04"]=[dict(name="missing",status="UNKNOWN",trace=save(dict(
            chart="R04",scope="FIELD",sourceCommit=field["sourceCommit"],status="UNKNOWN",name="missing",
            entry="test.ordinary",reason="SOURCE_READ_TIMEOUT",original=save("source read attempt"))))]
        assert run(field)["pending"]==["R04"]
        field["quality"]="PASS"
        must_reject(field,"cannot certify quality")
    print("SELF_TEST_OK per-chart roles, PIT, provenance, field scope, state transitions, read-only, rejects, unknown")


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
    except (BadEvidence, OSError, ValueError, KeyError, TypeError) as error:
        print("INVALID:", error, file=sys.stderr)
        sys.exit(1)
