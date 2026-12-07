"""Reopen the four compact catalog pages and route individual observations on the submitted 294 report."""
import argparse
from hashlib import sha256
import io
import json
from pathlib import Path
import re
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
CHECK_GROUPS = {
  "A01":"027 028 076","A02":"010 011 018 030 302 303 318 319 320",
  "A03":"001 004 009 044 061 062 063 064 065 070 071 074 075 077 301 304 311 324",
  "A04":"006","A05":"043","A06":"022","A07":"048","A08":"029","A09":"",
  "A10":"031 053","A11":"038 039 078 315","A12":"305","A13":"026 032 033 041 052",
  "A14":"","A15":"","A16":"005 015","A17":"003","A18":"","A19":"024 025",
  "A20":"013 017 079 317 321 322 323","A21":"067 068","A22":"007 016 054 055 307",
  "A23":"","A24":"","A25":"","A26":"014 034 059 306","A27":"019 020 035 072 073",
  "A28":"012 036 037 040 056 057 058 060 308 309 310 314 316",
  "A29":"023 066 069 312 313","A30":"002 021 042","A31":""
}
OWNERS = {f"RSEC-{i}":c for c, seq in CHECK_GROUPS.items() for i in seq.split()}
SUB = {
 "RSEC-066": ("NUMBER:A22 RANK:A28 THIRD:A29 WINDOW:A19 REGIME:A19 MOTIF:A20 RELATION:A22 CONSENSUS:A21 CALIBRATION:A26"),
 "RSEC-069": ("K3_ACTION_COMBINATORICS:A28 FIXED_K:A28 DEFERRED_SLICE_UNIVERSE:A11 STRATEGY_PARITY_CERTIFICATE:A27 NUMBER_ARTIFACT:A22 RANK_ARTIFACT:A28 SELECTED_HIT_P:A26 POLICY_GATE:A28 STRICT_OOS_METRICS:A26 SINKHORN_10X10:A22 PIT_LEAKAGE:A15"),
 "RSEC-071": ("API_TRANSPORT:A07 POINT_IN_TIME:A15 EVIDENCE:A10 NUMBER_Q:A22 ACTION_SPACE:A28 ACTION_RANK:A28 SELECTED_HIT_P:A26 LANE_POLICY:A28 REAL_BET:A28 SETTLEMENT:A11 PRODUCTION_RUNTIME:A13 REALTIME_PRESSURE:A06 BUSINESS_TRUTH:A03 RESEARCH_RUNTIME:A18 OWNER_CONFLICT:A30 DIAGNOSIS:A03 SOURCE_GOVERNANCE:A01"),
 "RSEC-074": ("B14-F020-RUNTIME:A13 B14-F130-CODE_OWNER:A03 B14-F040-NUMBER_SURFACE:A22 B14-F080-RANKER:A28 B14-F090-CALIBRATION:A26 B14-F100-FREQUENCY:A29 B14-F030-LEDGER:A10 B14-F050-CROSS_POSITION:A22 B14-F060-K3_FUNNEL:A28 B14-F070-ACTION_SPACE:A28 B14-F110-FAILURE_TREE:A03 B14-F120-ABLATION:A21 B14-F140-IMPROVEMENT:A27 B14-F010-DATA:A07"),
}


def need(ok, why):
    if not ok:
        raise ValueError(why)


def nested(check, evidence):
    owners = dict(pair.split(":") for pair in SUB[check].split())
    lines = evidence.splitlines()
    result = []
    for i,line in enumerate(lines):
        m = (re.match(r"^\d+\|([^|]+)\|[^|]+\|([^|]+)",line) if check == "RSEC-074"
             else re.match(r"^\d+\.([^|]+)\|([^|]+)",line))
        if not m:
            continue
        key,state = m.groups()
        need(key in owners, "subcheck absent from plan " + key)
        end = next((j for j in range(i+1,len(lines)) if re.match(r"^\d+[.|]",lines[j])),len(lines))
        hs = [l.split("=",1)[1] for l in lines[i+1:end] if re.fullmatch(r"(FindingHash|Hash)=[0-9a-f]{64}",l)]
        need(len(hs)==1, "missing original subcheck reference " + key)
        result.append(dict(check=check,key=key,state=state,owner=owners[key],originalDigest=hs[0]))
    need(len(result)==len(owners) and {v["key"] for v in result}==set(owners),"subcheck coverage "+check)
    return result


def read_archive(z):
    docs = {}
    contracts = {}
    pages=sorted(n for n in z.namelist() if re.fullmatch(r"catalog-\d{4}\.jsonl",n))
    for page in pages:
        for line in z.read(page).splitlines():
            row=json.loads(line)
            dest = {"check_result":docs,"check_contract":contracts}.get(row.get("kind"))
            if dest is not None:
                key=row["id"]
                need(key not in dest,"duplicate catalog row "+key)
                dest[key]=row
    official=json.loads(z.read("R31_SEMANTIC_RECEIPT.json"))["checks"]
    need(set(contracts)==set(docs)==set(OWNERS)==set(official) and len(docs)==96,"all 96 real check IDs")
    rows=[]
    for key in sorted(docs):
        r=docs[key]
        contract=contracts[key]
        status={f:r[f] for f in ("execution_state","domain_outcome","health","completes_contract")}
        need(status==official[key],"receipt and catalog differ "+key)
        rows.append(dict(check=key,section=contract["section"],path=contract["source_path"],method=contract["source_method"],
                         captureOwner="A02" if status["execution_state"]=="READ_ERROR" else None,
                         domainOwner=OWNERS[key],evidenceTextSha256=sha256(r.get("evidence","").encode()).hexdigest(),
                         hasEvidenceText=bool(r.get("evidence")),**status))
    details=[s for key in SUB for s in nested(key,docs[key]["evidence"])]
    peer=nested("RSEC-071",docs["RSEC-070"]["evidence"])
    need(peer==[s for s in details if s["check"]=="RSEC-071"],"070 and 071 must share all 17 source observations")
    return {"scope":"294_COMPACT_CATALOG","checks":rows,"nested":details,"mirror":{"RSEC-070":"RSEC-071"}}


def replay(path):
    with ZipFile(path) as outer:
        inn=[n for n in outer.namelist() if n.rsplit("/",1)[-1]=="STARCORE_FULL_REPORT.zip"]
        if not inn:return read_archive(outer)
        need(len(inn)==1,"ambiguous outer archive")
        with ZipFile(io.BytesIO(outer.read(inn[0]))) as inner:return read_archive(inner)


if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__);cli.add_argument("report",type=Path);cli.add_argument("--write",type=Path)
    args=cli.parse_args();result=replay(args.report)
    if args.write:args.write.write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n")
    else:need(result==json.loads((ROOT/"audit/diagnostic_routes.json").read_text()),"294 source/route changed")
    print(json.dumps({"checks":len(result["checks"]),"nested":len(result["nested"]),"mirrored":17}))
