#!/usr/bin/env python3
"""Reconstruct the base-draw availability window on the recorded phone clock."""
import argparse
import hashlib
import io
import json
import sys
import zipfile
from collections import Counter
from datetime import date, timedelta
from pathlib import Path
from scan_source import BASE

sys.path.insert(0, str(BASE / "tools"))
from read_field_report import read_report


def previous(issue):
    day, serial = date.fromisoformat(issue[:8]), int(issue[8:])
    if not 1 <= serial <= 1440:
        raise ValueError(issue)
    if serial == 1:
        day, serial = day - timedelta(days=1), 1441
    return day.strftime("%Y%m%d") + f"{serial-1:04}"


def run(path):
    checked = read_report(path)
    with zipfile.ZipFile(path) as outer:
        names = [n for n in outer.namelist() if n.rsplit("/",1)[-1]=="STARCORE_FULL_REPORT.zip"]
        archive = zipfile.ZipFile(io.BytesIO(outer.read(names[0]))) if names else outer
        try:
            diag=json.loads(archive.read("DIAGNOSTIC_SCOPE.json"))
            cohort=json.loads(archive.read("runtime-opportunity-cohort.json"))
        finally:
            if archive is not outer: archive.close()
    draws=next(x["rows"] for x in diag["recentEvidence"] if x["table"]=="draws")
    clean={r["issue"]:r for r in draws if str(r["dirty"])=="0" and sorted(int(r["n"+str(k)]) for k in range(1,11))==list(range(1,11))}
    def row(target):
        out={"target":target,"base":previous(target)}
        a,b=clean.get(out["base"]),clean.get(target)
        if not a or not b: return dict(out,state="NO_CLEAN_PAIR")
        opened,seen,actual=map(int,(a["open_time"],a["first_seen_at"] or 0,b["open_time"]))
        if not 0 < opened <= seen or actual<=opened: return dict(out,state="CLOCK_UNRESOLVED")
        estimated=opened+60000
        delta=min(estimated,actual)-5000-seen
        return dict(out,state="POSITIVE" if delta>0 else "BOUNDARY" if delta==0 else "ALREADY_LATE",
                    remainingMs=delta,actualMinusEstimatedMs=actual-estimated,baseSeenLagMs=seen-opened)
    groups={"cohortDrawn":[r["target"] for r in cohort["rows"] if r["drawAt"] is not None and r["drawState"]=="OBSERVED"],
            "last30Clean":sorted(clean)[-30:]}
    assert len(groups["cohortDrawn"])==cohort["drawnEligibleTargets"]
    out={"reportSha256":hashlib.sha256(path.read_bytes()).hexdigest(),"version":checked["version"],"verifiedMembers":checked["memberDigestsChecked"],"reserveMs":5000,"nominalStepMs":60000,"groups":{}}
    for name,targets in groups.items():
        rows=list(map(row,sorted(targets)))
        positive=[r["remainingMs"] for r in rows if r["state"]=="POSITIVE"]
        out["groups"][name]={"targets":len(rows),"distribution":dict(Counter(r["state"] for r in rows)),
            "differentActualOpen":sum(r.get("actualMinusEstimatedMs",0)!=0 for r in rows),
            "positiveRangeMs":[min(positive),max(positive)] if positive else None,"rows":rows}
    return out


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("report",type=Path);p.add_argument("--out",type=Path,required=True)
    a=p.parse_args();a.out.write_text(json.dumps(run(a.report),sort_keys=True,indent=2)+"\n")
