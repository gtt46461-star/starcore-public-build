#!/usr/bin/env python3
"""Run the frozen REV10 checker and a scoped repair prototype on identical synthetic archives."""
from pathlib import Path
import hashlib, json, tempfile, sys, types
sys.dont_write_bytecode=True
here=Path(__file__).resolve()
dirs=[p/name/'tools' for p in list(here.parents)[:5] for name in ('old','STARCORE_R34_4_FIELD294_REV10')]
td=next(p for p in dirs if (p/'check_research_receipts.py').is_file())
src=Path(sys.argv[1])/'app/src/main/java/com/ethk3/novaonepro/strategyv2'
def pinned(path, sha):
    b=path.read_bytes()
    if hashlib.sha256(b).hexdigest()!=sha: raise ValueError('unexpected baseline '+str(path))
    return b.decode()
for name,digest in {
    "ResearchConsumptionStoreR31":"a0ebb32dff584578a4d1ffa876cc583c12aeddbed6bfa28f8589da5c0e8449c8",
    "ResearchResultContractR31":"35f4c68cbf7a9a0b6b555fbc491ffb57cddb5107f2268e3f3f38cc909754552d",
    "ReportResearchConsumptionR343":"b45bcd6ad91d7b7221d23d1e3af38121f4498e65268a57fe1e092df113856177",
    "ResearchObservatoryR30R1":"25a98a6ea92e3bc248ac035039540f53fdbb11e1473ecf65dcafd0caaf2a7ff5"}.items():
    pinned(src/(name+'.java'),digest)
orig=pinned(td/'check_research_receipts.py','e5e65fcb2d88953dabcfa4cdc3d929c1784a196671eee8c520857b4633d23d70')
test=pinned(td/'test_research_receipts_r8.py','23cfcb299fa33d394363fb99f134fac3fb0e941b15a1e8247247f67838424f06')
def module(name,code):
    m=types.ModuleType(name)
    exec(compile(code,name,'exec'),m.__dict__)
    return m
def sub(code,old,new):
    if code.count(old)!=1: raise ValueError('baseline moved: '+old)
    return code.replace(old,new)

def candidate(code):
    code=sub(code,'    same_native(native_fields, state, "captured business state")','''    # The versioned projection cannot silently skip another field in the same original.
    keys = set(native_fields) if "businessFields" in recorded else set(native_fields) & fields
    need(keys == set(state), "partial business projection")
    same_native(native_fields, state, "captured business state")''')
    code=sub(code,'        captured(base, artifact, consumer.get("readback"))','''        actual_read = captured(base, artifact, consumer.get("readback"), not keys)''')
    code=sub(code,'                 "empty readback without completed source query")','''                 "empty readback without completed source query")
            same_native(actual_read, {"schemaPresent":True, "rows":[]}, "empty readback")
            for field in ("queryKey","snapshotKey","complete","rowCount"):
                if field in actual_read:
                    same_native(actual_read,{field:consumed[field]},"readback scope")
            if manifest["scope"] == "ENGINEERING":
                return "READ_ONLY_EMPTY"''')
    return sub(code,'        need(set(before[0]) == set(after[0]), "business projection changed across snapshots")','''        if consumer["kind"]=="BORN_CANDIDATE_V2" and status=="APPLIED":
            # Narrow adapter for a newly created parentless candidate, not an in-place update.
            child=consumer["objectId"]
            need(hexid(child) and domain["role"]=="SELECT" and writes==1, "wrong birth role or child")
            raw=[]
            for k in ("before","after"):
                snapshot=load_ref(base,consumer[k],True)
                raw.append(captured(base,artifact,snapshot["rawState"],True))
            a,b=raw
            same_native(a,{"businessFields":{"status":"ABSENT"},"rowCount":0,"complete":True,
                           "schemaPresent":True, "lookupKey":child}, "before birth")
            need(string(a.get("writerTx")) and a.get("writerTx")==b.get("writerTx"),"birth transaction")
            same_native(b,{"businessFields":{"status":"CREATED","candidateKey":child,"programHash":child},
                           "rowCount":1,"policyState":"BORN","lookupKey":child,
                           "datasetHash":domain["datasetHash"], "parents":[]},"after birth")
            absent=hashlib.sha256(("R31_ABSENT_CANDIDATE_BEFORE_BIRTH|"+child).encode()).hexdigest()
            need(domain["parent"]==absent,"absence identity")
            driver=b.get("driver")
            need(string(driver) and hexid(b.get("proposalId")) and type(b.get("generation")) is int
                 and b["generation"]>=0, "missing native joined keys")
            receipt=hashlib.sha256("|".join([b["proposalId"],child,str(b["generation"]),driver]).encode()).hexdigest()
            ck=hashlib.sha256("|".join(["R31_RESEARCH_RESULT_CONTRACT_V1",domain["sourceRun"],
                driver,child,producer["product"]["sha256"]]).encode()).hexdigest()
            need(consumer.get("consumeKey")==ck,"typed consumption identity")
            same_native(b,{"receiptHash":receipt,"consumeKey":ck,"before_hash":absent,
                        "after_hash":child,"source_run":domain["sourceRun"],"view":chart,
                        "product_hash":producer["product"]["sha256"],"input_hash":domain["inputHash"]},
                        "birth link")
        else:
            need(set(before[0]) == set(after[0]), "business projection changed across snapshots")''')

def extra_tests(t):
    t=sub(t,'        product = put(','''        if scenario.startswith("birth_") and chart=="R03":
            domain["parent"]=hashlib.sha256(("R31_ABSENT_CANDIDATE_BEFORE_BIRTH|"+"c"*64).encode()).hexdigest()
            domain["target"]="POSITION:1"
        product = put(''')
    return sub(t,'            if scenario=="captured_no_op_claimed_applied" and chart=="R01" and status=="APPLIED":','''            if scenario=="hidden_rejected_write" and chart=="R13" and status=="REJECTED":
                for phase in ("before","after"):
                    full=dict(selectedWindow=8,temperature=1.5 if phase=="after" else 1.0)
                    original=put(dict(objectId=state,kind="WINDOW",businessFields=full),True)
                    ce[phase+"RawSha256"]=original["sha256"]
                    c[phase]=put(dict(objectId=state,kind="WINDOW",businessFields={"selectedWindow":8},rawState=original))
            if scenario.startswith("empty_") and chart=="R18" and status=="READ_ONLY":
                c["sourceKeys"]=ce["sourceKeys"]=[]
                ce.update(complete=True,rowCount=0,queryKey="exactReal",snapshotKey="snapshot-A")
                result=dict(schemaPresent=True,rows=[],queryKey="exactReal",snapshotKey="snapshot-A")
                if scenario=="empty_missing_table": result["schemaPresent"]=False
                if scenario=="empty_has_trade": result["rows"]=[{"tradeId":81}]
                if scenario=="empty_other_snapshot": result["snapshotKey"]="snapshot-B"
                c["readback"]=put(result,True)
                ce["readbackHash"]=c["readback"]["sha256"]
            if scenario.startswith("birth_") and chart=="R03" and status=="APPLIED":
                child="c"*64
                driver="ORIGINAL_BIRTH_GATE_R30_REPAIR1"
                proposal="a"*64
                receipt=hashlib.sha256("|".join((proposal,child,"4",driver)).encode()).hexdigest()
                ck=hashlib.sha256("|".join(("R31_RESEARCH_RESULT_CONTRACT_V1",domain["sourceRun"],
                                  driver,child,product["sha256"])).encode()).hexdigest()
                for item in (c,ce):
                    item.update(kind="BORN_CANDIDATE_V2",objectId=child,consumeKey=ck)
                for phase in ("before","after"):
                    state2={"status":"ABSENT"} if phase=="before" else {"status":"CREATED","candidateKey":child,"programHash":child}
                    original=dict(objectId=child,kind=c["kind"],businessFields=state2,writerTx="tx4",lookupKey=child)
                    if phase=="before":
                        original.update(schemaPresent=True,rowCount=0,complete=scenario!="birth_unproven")
                    else:
                        original.update(policyState="BORN",datasetHash=domain["datasetHash"],parents=[],rowCount=1,
                            receiptHash=receipt,consumeKey=ck,before_hash=domain["parent"],after_hash=child,
                            source_run=domain["sourceRun"],view=chart,product_hash=product["sha256"],
                            input_hash=domain["inputHash"],proposalId=proposal,generation=4,driver=driver)
                        if scenario=="birth_swapped":original["after_hash"]="b"*64
                        if scenario=="birth_other_writer":original["writerTx"]="tx5"
                    rawref=put(original,True)
                    ce[phase+"RawSha256"]=rawref["sha256"]
                    c[phase]=put(dict(objectId=child,kind=c["kind"],businessFields=state2,rawState=rawref))
            if scenario=="captured_no_op_claimed_applied" and chart=="R01" and status=="APPLIED":''')

old=module("pinned",orig)
new=module("candidate",candidate(orig))
tests=module("cases",extra_tests(test))
def result(checker,path):
    try:
        r=checker.inspect(path)
        return "INCOMPLETE" if r["pending"] else "OK"
    except checker.BadEvidence:
        return "INVALID"
expected={"hidden_rejected_write":("OK","INVALID"),"empty_missing_table":("OK","INVALID"),
          "empty_has_trade":("OK","INVALID"),"empty_other_snapshot":("OK","INVALID"),
          "empty_only_engineering":("OK","INCOMPLETE"),"birth_first":("INVALID","OK"),
          "birth_unproven":("INVALID","INVALID"),"birth_swapped":("INVALID","INVALID"),
          "birth_other_writer":("INVALID","INVALID")}
additional={}
for name,values in {**{k:(v[1],v[1]) for k,v in tests.SCENARIOS.items()},**expected}.items():
    with tempfile.TemporaryDirectory() as temp:
        idx=tests.fixture(Path(temp),name)
        got=(result(old,idx),result(new,idx))
        if values!=got: raise AssertionError((name,values,got))
        if name in expected:additional[name]={"old":got[0],"prototype":got[1]}
print(json.dumps({"scope":"SYNTHETIC_W08_INDEX_ONLY","androidExecution":"NOT_VERIFIED",
    "unchanged_original_cases":len(tests.SCENARIOS),"additional":additional},ensure_ascii=False,sort_keys=True,indent=2))
