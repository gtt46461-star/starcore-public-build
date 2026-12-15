"""Two independent projections of original device or controlled host receipts.

Only the isolated-device entry point can contribute to a revision 24 capture.
Neither entry point alters the mode, fills missing data or confers a qualification.
"""
from datetime import date
import hashlib
import json
import re

ROUTES = ("R958", "SU1", "R31_R27", "SU2")
CHECK = {"W09": ("A28", "integratedOnce"), "W10": ("A30", "W09")}
FIELDS = """source route mode externalCalls base target usedFor authority atCommit enabled
position actual hit tradeId openAt baseOpen knownAt canonicalAt requestAt commitObservedAt settledAt
postedAt updatedAt usedAt nextOpenAt action writer gate canonicalRows tradeRows terminalRows
learningUpdates history space snapshot actionHash auth model certificate drawHash canonical oos real
terminal feedbackTerminal learningBase nextModel consumedModel commitCertificate predictionModel
ledgerAuth draw numbers ledgerNumbers ledgerPosition""".split()
WRITER = 'DbStore.insertAuthorizedTradeWithinCanonicalR915'
GATE = 'DecisionGateEngine.decideV51B12'


def require(cond, info):
    if not cond:
        raise ValueError("R24 original: " + info)


def digest(*parts):
    return hashlib.sha256("|".join(map(str, parts)).encode()).hexdigest()


def plain(obj):
    return json.dumps(obj, sort_keys=True, allow_nan=False, separators=(',', ':'))


def seq(issue):
    require(isinstance(issue, str) and re.fullmatch(r'[0-9]{12}', issue) and 1 <= int(issue[8:]) <= 1440, "issue")
    return date(int(issue[:4]),int(issue[4:6]),int(issue[6:8])).toordinal()*1440 + int(issue[8:])


def exact(a,b,name):
    require(plain(a) == plain(b), name)


def formulas(r):
    p, digits, chosen = r['position'], r['draw'], r['numbers']
    require(type(p) is int and p in range(1,11), "position")
    require(type(digits) is list and all(type(x) is int for x in digits) and sorted(digits)==list(range(1,11)), "permutation")
    require(type(chosen) is list and all(type(x) is int and x in digits for x in chosen)
            and len(chosen)==len(set(chosen))==3, "K3")
    y=digits[p-1]
    hit=int(y in chosen)
    draw=digest("R815_DRAW_V2",r['target'],*digits)
    canonical=digest("R36_CANONICAL",r['target'],r['base'],r['history'],r['space'],r['snapshot'],r['actionHash'],r['auth'])
    provenance=digest("R36_OOS_PROVENANCE",canonical,r['snapshot'],r['space'],r['history'],draw,r['knownAt'])
    label=digest(provenance,y,hit)
    real=digest("R36_REAL",r['tradeId'],draw,y,hit)
    paid=digest("R36_SETTLEMENT",draw,label,real,"COMPLETED")
    return dict(drawHash=draw,canonical=canonical,actual=y,hit=hit,oos=label,real=real,terminal=paid,feedbackTerminal=paid)


def verify(r,source,mode):
    require(set(r)==set(FIELDS), "projection")
    require(r['mode']==mode and r['route'] in ROUTES and re.fullmatch('[a-f0-9]{40}',source)
            and r['source']==source and r['enabled'] is True, "source or permission")
    integers="""externalCalls authority atCommit position actual hit tradeId openAt baseOpen knownAt canonicalAt
        requestAt commitObservedAt settledAt postedAt updatedAt usedAt nextOpenAt canonicalRows tradeRows
        terminalRows learningUpdates ledgerPosition""".split()
    for k in integers:
        require(type(r[k]) is int and r[k]>=0, k)
    require(r['authority']==r['atCommit']>0 and r['externalCalls']==0 and r['tradeId']>0, "owner")
    for k in 'canonicalRows tradeRows terminalRows learningUpdates'.split():
        require(r[k]==1,k)
    require((r['gate'],r['writer'],r['action'])==(GATE,WRITER,'BET'), "callers")
    for k in """history space snapshot actionHash auth model certificate drawHash canonical oos real terminal
                 feedbackTerminal learningBase nextModel consumedModel""".split():
        require(re.fullmatch('[a-f0-9]{64}',r[k]) and len(set(r[k]))>1,k)
    for k,twin in [('auth','ledgerAuth'),('model','predictionModel'),('position','ledgerPosition'),
                   ('numbers','ledgerNumbers'),('certificate','commitCertificate'),('nextModel','consumedModel')]:
        exact(r[k],r[twin],k)
    require(r['nextModel']!=r['learningBase'], "stale gradient")
    target=seq(r['target'])
    later=seq(r['usedFor'])-target
    require(target==seq(r['base'])+1 and later>0, "target")
    require(r['openAt']==r['baseOpen']+60000 and r['nextOpenAt']==r['openAt']+later*60000, "calendar")
    require(r['baseOpen']<=r['requestAt']<=r['canonicalAt']<=r['commitObservedAt']<=r['baseOpen']+5000, "decision clock")
    require(r['openAt']<=r['knownAt']<=r['settledAt']<=r['openAt']+1000, "settlement clock")
    require(r['settledAt']<=r['postedAt']<=r['updatedAt']<=r['usedAt']<=r['nextOpenAt']-5000, "use clock")
    for k,v in formulas(r).items():
        exact(r[k],v,"recompute "+k)
    return r


def from_store(raw):
    require(raw['schema']=='READBACK_24_1', "readback format")
    r=dict(source=raw['commit'],mode=raw['mode'],target=raw['target'],externalCalls=raw['externalCalls'],
           commitObservedAt=raw['observed'],enabled=raw['scope'],gate=GATE,writer=WRITER)
    r['base'],r['baseOpen'],r['requestAt']=raw['request']
    (r['action'],r['canonical'],r['history'],r['space'],r['snapshot'],r['auth'],
     r['position'],a,b,c,r['canonicalAt'])=raw['shadow']
    r['numbers']=[a,b,c]
    r['actionHash'],r['predictionModel'],r['certificate'],proof,issued,expires,commit,captured=raw['proof']
    (r['route'],r['authority'],r['atCommit'],r['commitCertificate'],original,cert,start,end,
     r['model'],other_proof)=raw['grant']
    exact([proof,issued,expires,r['certificate'],r['canonical']],[other_proof,start,end,cert,original],"certificate join")
    require(issued<=captured<=commit<=r['commitObservedAt'] and
            (expires>commit or expires==0 and r['route']=='R958'), "certificate clock")
    r['tradeId'],r['ledgerAuth'],r['ledgerPosition'],a,b,c,action,settled=raw['book']
    exact([action,settled],['BET',1],"settled trade")
    r['ledgerNumbers']=[a,b,c]
    r['openAt'],r['knownAt'],r['drawHash'],*r['draw']=raw['observedDraw']
    r['oos'],r['actual'],r['hit']=raw['label']
    r['terminal'],r['settledAt'],status,draw=raw['paid']
    exact([status,draw],['COMPLETED',r['drawHash']],"task")
    (r['feedbackTerminal'],r['postedAt'],terminal,route,p,r['learningBase'],r['nextModel'],r['updatedAt'],
     reason,r['usedFor'],r['usedAt'],r['nextOpenAt'],r['consumedModel'],base)=raw['gradient']
    exact([terminal,route,p,reason,base],[r['terminal'],r['route'],r['position'],'',r['target']],"gradient join")
    r['canonicalRows'],r['tradeRows'],r['terminalRows'],r['learningUpdates']=raw['sizes']
    r['real']=digest('R36_REAL',r['tradeId'],r['drawHash'],r['actual'],r['hit'])
    return r


def pair(write_event,read_store,source,mode):
    producer=verify({key:write_event[key] for key in FIELDS},source,mode)
    consumer=verify(from_store(read_store),source,mode)
    for key in FIELDS:
        exact(producer[key],consumer[key],"independent "+key)
    return producer,consumer


def isolated(records,source,role):
    require(role in ('producer','consumer') and type(records) is list and len(records)==4, "both roles")
    actual=[];expected=[]
    for lane,raw in zip(ROUTES,records):
        p,c=pair(raw['write'],raw['read'],source,'ISOLATED_APP')
        require(p['route']==lane, "route order")
        obs,other=(p,c) if role=='producer' else (c,p)
        actual.append(obs)
        # Apply the predeclared rules to the other set of originals. Never use
        # the current role's measured fields to calculate its own expectation.
        expected.append(dict(other,**formulas(other)))
    for key in ('canonical','auth','terminal','target'):
        require(len({r[key] for r in actual})==4, "duplicate "+key)
    return actual,expected
