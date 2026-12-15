"""Recheck engineering controls from one clean source. Never writes a device trace."""
import argparse
import re
from pathlib import Path
from check_host import examine,require,canon,load,hashlib
from check_populations import examine_audit

LANES={"modern":"R958","sealed":"SU1","paired":"R31_R27","league":"SU2"}
CONTROLS=("gate","trade","canonical","after","revoke","comparison","unsupported",*LANES)


def check(folder,source,work):
    require(re.fullmatch("[0-9a-f]{40}",source) and (folder/"source").read_text()==source+"\n","checkout")
    require(work["wave"]=="W09","plan wave")
    card=work["revision23"]["A28"]
    events={}
    logs={}
    digests={}
    for k in CONTROLS:
        p=folder/(k+".log")
        raw=p.read_bytes()
        logs[k]=s=raw.decode()
        digests[k]=hashlib.sha256(raw).hexdigest()
        require(s.count("R24_HOST_CONTROL_ONLY ")==1 and "R24_HOST_CONTROL_ONLY "+source+" " in s and
                "no_device_no_release_no_natural_quality" in s and s.splitlines().count("OK (1 test)")==1
                and "FAILURES!!!" not in s,"complete source control "+k)
        for name,gate,action,valid in re.findall(r"^R24_GATE (\w+) (\w+) (\w+) (\w+)$",s,re.M):
            require(name not in events,"ambiguous gate "+name)
            require((action,valid)==(("BET","true") if gate=="NONE" else ("SHADOW","false")),"authorization state")
            events[name]=gate
    for name,gate in card["pinned"].items():
        require(events.get(name)==gate,"different reason "+name)
    require(events["reentry"]=="NONE" and events["positionRebind"]=="MODEL_NOT_PROVEN"
            and events["swappedChecksum"]=="MODEL_NOT_PROVEN","identity replay")
    require("R24_NEGATIVE rollback gate=NONE durableTrades=0" in logs["gate"],"failed atomic commit")
    revoke=re.findall(r"R30_ANDROID_REVOCATION\|SAME_TX_ROLLBACK\|ACTUAL_NEXT_AUTHORITY_REJECT\|MS=(\d+)\|OLD_EVIDENCE_REISSUE_BLOCKED",logs["revoke"])
    require(len(revoke)==1 and int(revoke[0])<=5000,"revocation")
    require("R24_LAB_LINEAGE NO_UPGRADE " in logs["comparison"],"unproven improvement")
    require("R24_LAB_R27_REVIEW [Q05_SUPPORT] " in logs["unsupported"],"insufficient support")
    require("R24_LAB_CERT status=ACTIVE failing=[]" in logs["paired"] and
            "TYPED_RETURN_BEFORE_FIRST_CHOICE" in logs["paired"],"typed live selection")
    require("R24_SYNTHETIC_SU1_PARENT original=4096 baseline=4096 comparisons=2" in logs["sealed"],"missing paired parent")
    require("R24_SYNTHETIC_PAIRED controls=2 planned=4096 qualified=1 NO_FUTURE_CLAIM" in logs["sealed"],"fixed sealed endpoint")
    checked={}
    for name,route in LANES.items():
        row=examine(folder/(name+".log"),source)
        require(row["route"]==route and row["updates"]==1 and row["rejected"]>0 and row["externalCalls"]==0,route)
        require(row["invalidOriginalsRejected"]==74 and 0<=row["resultMs"]<=row["settlementMs"]<=1000
                and row["resultMs"]+row["terminalLagMs"]==row["settlementMs"],"reopened source "+route)
        row["assetAudit"]=examine_audit(folder/(name+".log"),source)
        checked[route]=row
    require(len({v['sourceRowsSha256'] for v in checked.values()})==len(LANES),'reused projection')
    require(len({v["target"] for v in checked.values()})==len(LANES),"shared target")
    require(set(card["ids"])==set(card["pinned"])|{"integratedOnce","reentry","revoke","rollback","settle"},
            "plan scope changed")
    return dict(mode="HOST_CONTROL",source=source,logSha256=digests,gates=events,rollbackTrades=0,
                revokeReadMs=int(revoke[0]),controls=checked,applicationReceipt=False,formalSettlement=False,
                independentFuture=False)


if __name__=="__main__":
    ap=argparse.ArgumentParser()
    ap.add_argument("--work",type=Path,required=True)
    ap.add_argument("--source",required=True)
    ap.add_argument("directory",type=Path)
    args=ap.parse_args()
    print(canon(check(args.directory,args.source,load(args.work.read_text()))).decode())
