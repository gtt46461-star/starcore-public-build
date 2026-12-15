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


def fields(*items):
    h=hashlib.sha256()
    for item in items:
        buf=str(item).encode()
        h.update(str(len(buf)).encode()+b':'+buf)
    return h.hexdigest()


def examine_projection(p,paid):
    """Independently join the projection to the actual writer and ledger readers."""
    require(paid['stage']=='SETTLED_UPDATED_AND_USED' and paid['consent']=='EXPLICIT_SOURCE_CONSENT'
            and paid['ledger']=='SETTLED_EXACT','report role')
    require(all(canon(paid[k])==canon(p[k]) for k in ('base','target','requestAt','certificate','route','hit')),
            'report choice')
    require(paid['authorityGeneration']==p['authority']==p['atCommit'] and
            paid['committedAt']==p['ownerCommittedAt'] and paid['requestAt']<=paid['frozenAt']<=p['canonicalAt']
            and p['knownAt']<=paid['settledAt']<=p['settledAt']<=p['openAt']+1000
            and paid['net']==(6.9 if p['hit'] else -3.0),'report result')
    learning=paid['learning']
    require(learning['state']=='UPDATED_AND_USED' and
            all(learning[k]==p[k] for k in ('terminal','postedAt','updatedAt','usedAt','usedFor','learningBase','nextModel'))
            and learning['searchSha256']==hashlib.sha256(p['search'].encode()).hexdigest(),'report update')
    return learning


def check_sources(p,paid,rows):
    import struct
    from journey_capture24 import seq
    from report_review_r24 import role_scope
    role_scope('latestResult',paid)
    update=examine_projection(p,paid)
    sizes={'request':6,'opening':25,'settlement':22,'posted':5,'step':14,'use':10}
    require(set(rows)==set(sizes) and all(len(rows[k])==v for k,v in sizes.items()),'physical row scope')
    request,opening,book,posted,step,use=(rows[k] for k in sizes)
    target=p['target']
    require(request[:2]==[target,p['base']] and request[4:]==[p['requestAt'],paid['deadline']]
            and request[2]==paid['generation'] and fields(target,p['base'],request[3],request[2])==paid['requestToken'],
            'request index')
    require(opening[0]==target and opening[3:6]==[p['certificate'],paid['roster'],paid['frozenAt']]
            and opening[17]==paid['dispatch'] and opening[22]==p['requestAt']
            and opening[22]<=opening[23]<=opening[5] and paid['opening']==opening[-1]==fields('research_opening_r24',*opening[:-1])
            and paid['candidateSha256']==hashlib.sha256(opening[2].encode()).hexdigest(),'unbound opening')
    require(paid['serviceBound'] is (opening[17]!='NO_SERVICE_CUT') and
            (not paid['serviceBound'] or opening[7:11]==request[1:4]+[request[5]]),'service binding')
    require(book[:3]==[target,p['tradeId'],paid['version']] and book[5:12]==[p['atCommit'],paid['proof'],p['ledgerAuth'],
            opening[2],p['model'],p['certificate'],p['position']] and book[12:15]==p['numbers'] and book[15:]==[
            p['actual'],p['hit'],paid['net'],p['drawHash'],p['ownerCommittedAt'],paid['settledAt'],paid['result']],
            'settlement substitution')
    values=list(book[:-1])
    values[17]='0x1.b99999999999ap2' if p['hit'] else '-0x1.8p1'
    require(fields('R24_RESULT_V1','Binance1-PK10',canon(values).decode())==book[-1],'settlement seal')
    require(posted[1:]==[target,p['terminal'],book[-1],p['postedAt']],'outbox source')
    prefix='R24_PERM_TRANSFER_1|'
    require(step[:2]==posted[:2] and step[3:7]==posted[2:4]+[p['route'],p['position']]
            and step[8:13]==[p['actual'],p['learningBase'],p['nextModel'],p['updatedAt'],'']
            and step[-1]==update['step']==fields(prefix+'STEP',*step[:-1]),'step source')
    require(use[0]==posted[0] and seq(use[1])+1==seq(use[2]) and use[2:5]==[p['usedFor'],p['usedAt'],p['nextOpenAt']]
            and use[6]==p['nextModel'] and use[8]==p['search'],'subsequent forecast')
    body=bytes.fromhex(use[7])
    require(len(body)==80 and use[9]==update['forecast']==fields(prefix+'USE',*use[:7],hashlib.sha256(body).hexdigest(),use[8]),
            'forecast seal')
    values=struct.unpack('>10d',body)
    require(all(0<=v<=1 for v in values) and abs(sum(values)-1)<1e-8,'invalid forecast')
    return hashlib.sha256(canon(rows)).hexdigest()


def changed_sources(p,paid,rows):
    rejected=0
    # Mutate one entire physical column at a time. External readers always retain
    # the original projection, writer and trade. Hash-only links must fail as well.
    for key,indices in {'request':[0,1,2,3,4,5],'opening':[2,3,4,5,10,17,18,22,24],
                        'settlement':range(22),'posted':range(5),'step':range(14),'use':range(10)}.items():
        for i in indices:
            copy=dict(rows)
            copy[key]=list(rows[key])
            value=copy[key][i]
            copy[key][i]=value+1 if type(value) in (int,float) else 'changed'
            try:check_sources(p,paid,copy)
            except (ValueError,TypeError):rejected+=1
            else:raise ValueError("accepted source "+key+"/"+str(i))
    for key,value in (('serviceBound',not paid['serviceBound']),('authorityGeneration',0),('settledAt',0),
                      ('net',0),('proof',''),('stage','NO_REQUEST'),('certificate',''),('requestToken','')):
        try:check_sources(p,dict(paid,**{key:value}),rows)
        except (ValueError,TypeError):rejected+=1
        else:raise ValueError("accepted report "+key)
    return rejected


def examine(path,source):
    raw=path.read_bytes()
    lines=raw.decode().splitlines()
    require("OK (1 test)" in lines and "FAILURES!!!" not in lines, "missing completed test")
    writer=record(lines,"R24_TRANSFER_CONTROL ")
    reader=record(lines,"R24_READBACK_ORIGINAL ")
    p,c=pair(writer,reader,source,"HOST_CONTROL")
    paid=record(lines,'R24_REOPEN_CONTROL '+p['route']+' ')
    originals=record(lines,'R24_SOURCE_ROWS '+p['route']+' ')
    # FIELDS is the frozen original protocol. Bind the additional facts to
    # separate columns, then keep the protocol untouched for its own negatives.
    require(writer['ownerCommittedAt']==reader['proof'][6] and
            writer['search']==originals['use'][8] and paid['proof']==reader['proof'][3],'extra writer identity')
    extended=dict(p,ownerCommittedAt=writer['ownerCommittedAt'],search=writer['search'])
    scope=check_sources(extended,paid,originals)
    times=[line for line in lines if line.startswith('R24_TIMELINE_CONTROL ')]
    require(times==['R24_TIMELINE_CONTROL '+p['route']+' decisionMs='+str(p['commitObservedAt']-p['baseOpen'])
                    +' settlementMs='+str(p['settledAt']-p['openAt'])],'timeline discrepancy')
    n=test_changes(writer,reader,source)
    corrupt=changed_sources(extended,paid,originals)
    return dict(mode=p['mode'],source=p['source'],route=p['route'],target=p['target'],
                decisionMs=p['commitObservedAt']-p['baseOpen'],settlementMs=p['settledAt']-p['openAt'],
                firstUseMs=p['usedAt']-p['openAt'],externalCalls=p['externalCalls'],updates=p['learningUpdates'],
                sourceRowsSha256=scope,invalidOriginalsRejected=corrupt,serviceBound=paid['serviceBound'],
                resultMs=paid['settledAt']-p['openAt'],terminalLagMs=p['settledAt']-paid['settledAt'],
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
