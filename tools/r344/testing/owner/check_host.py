"""Verify independently captured host controls. Does not produce application receipts."""
import argparse
import hashlib
from pathlib import Path
import sys

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT))
from capture24 import load,canon
from journey_capture24 import require,pair,ROUTES,verify,from_store


def record(lines,marker):
    (one,)=[load(v[len(marker):]) for v in lines if v.startswith(marker)]
    return one


def test_changes(original, readback, source):
    changed=0
    for key in ('authority','canonicalAt','ledgerPosition','hit','tradeId','tradeRows','ledgerAuth',
                'certificate','requestAt','knownAt','learningBase','nextModel','consumedModel','terminal',
                'externalCalls','feedbackTerminal','draw','canonical','mode','usedFor'):
        bad=dict(original)
        bad[key]=dict(canonicalAt=0,requestAt=0,knownAt=0,mode='ISOLATED_APP',
                      draw=list(reversed(bad['draw'])),learningBase=bad['nextModel'],usedFor=bad['target']).get(key,0)
        if bad[key]==original[key]:bad[key]=1
        try: pair(bad,readback,source,"HOST_CONTROL")
        except (ValueError,TypeError):changed+=1
        else:raise ValueError("accepted "+key)
    for key in ('request','book','grant','shadow','label','paid','observedDraw','gradient','sizes','proof'):
        bad=dict(readback)
        bad[key]=list(bad[key]);bad[key][0]=False
        try:pair(original,bad,source,"HOST_CONTROL")
        except (ValueError,TypeError):changed+=1
        else:raise ValueError("accepted readback "+key)
    return changed


def examine(path,source):
    raw=path.read_bytes()
    lines=raw.decode().splitlines()
    require("OK (1 test)" in lines and "FAILURES!!!" not in lines, "missing completed test")
    writer=record(lines,"R24_TRANSFER_CONTROL ")
    reader=record(lines,"R24_READBACK_ORIGINAL ")
    p,c=pair(writer,reader,source,"HOST_CONTROL")
    n=test_changes(writer,reader,source)
    return dict(mode=p['mode'],source=p['source'],route=p['route'],target=p['target'],
                decisionMs=p['commitObservedAt']-p['baseOpen'],settlementMs=p['settledAt']-p['openAt'],
                firstUseMs=p['usedAt']-p['openAt'],externalCalls=p['externalCalls'],updates=p['learningUpdates'],
                rejected=n,sha256=hashlib.sha256(raw).hexdigest(),applicationReceipt=False)


if __name__=="__main__":
    ap=argparse.ArgumentParser()
    ap.add_argument("--source",required=True)
    ap.add_argument("logs",nargs='+',type=Path)
    args=ap.parse_args()
    controls=[examine(p,args.source) for p in args.logs]
    require(len(set(row['route'] for row in controls))==len(controls),"duplicate route")
    require(len(set(row['target'] for row in controls))==len(controls),"duplicate target")
    print(canon(dict(controls=controls,missingRoutes=[r for r in ROUTES if all(c['route']!=r for c in controls)],
                     independentFuture=False,formalSettlement=False)).decode())
