"""Cross-check isolated application traces. This can reject inconsistent traces, never confer qualification."""
import datetime,hashlib,re,json
ROUTES=('R958','SU1','R31_R27','SU2')
CHECK={'W09':('A28','integratedOnce'),'W10':('A30','W09')}
def need(t,k):
    if not t:raise ValueError('R24 '+k)
def h(*args):return hashlib.sha256('|'.join(map(str,args)).encode()).hexdigest()
def ordinal(s):
    need(type(s)==str and re.fullmatch('[0-9]{12}',s) and 1<=int(s[-4:])<=1440,'issue')
    return datetime.date.fromisoformat(s[:4]+'-'+s[4:6]+'-'+s[6:8]).toordinal()*1440+int(s[8:])
def one(r,route,source):
    need(r['source']==source and r['route']==route and r['mode']=='ISOLATED_APP' and r['externalCalls']==0 and type(r['externalCalls'])is int,'isolation')
    need(ordinal(r['target'])==ordinal(r['base'])+1 and ordinal(r['usedFor'])>ordinal(r['target']),'temporal target')
    need(r['authority']==r['atCommit'] and type(r['authority'])is int and r['authority']>0 and r['enabled']is True,'permission revision')
    for k in 'position actual hit tradeId openAt baseOpen knownAt canonicalAt requestAt commitObservedAt settledAt postedAt updatedAt usedAt nextOpenAt'.split():
        need(type(r[k]) is int and r[k]>=0,k)
    need(r['openAt']-r['baseOpen']==60000 and r['baseOpen']<=r['requestAt']<=r['canonicalAt']<=r['commitObservedAt']
         and r['commitObservedAt']-r['baseOpen']<=5000 and r['openAt']-r['commitObservedAt']>=5000,'timely decision')
    need(r['openAt']<=r['knownAt']<=r['settledAt']<=r['postedAt']<=r['updatedAt']<=r['usedAt']<=r['nextOpenAt']-5000
          and r['settledAt']-r['openAt']<=1000 and r['nextOpenAt']-r['openAt']==60000*(ordinal(r['usedFor'])-ordinal(r['target'])),'feedback clocks')
    need(r['action']=='BET' and r['writer']=='DbStore.insertAuthorizedTradeWithinCanonicalR915' and
          r['gate']=='DecisionGateEngine.decideV51B12' and r['tradeId']>0,'owner')
    for n in ['canonicalRows','tradeRows','terminalRows','learningUpdates']:
        need(type(r[n]) is int and r[n]==1,n)
    for k in 'history space snapshot actionHash auth model certificate drawHash canonical oos real terminal feedbackTerminal learningBase nextModel consumedModel'.split():
        a=r[k];need(type(a)is str and re.fullmatch('[a-f0-9]{64}',a) and len(set(a))>1,k)
    need(r['certificate']==r['commitCertificate'] and r['model']==r['predictionModel'] and
         r['auth']==r['ledgerAuth'] and r['nextModel']==r['consumedModel']!=r['learningBase'],'version join')
    d=r['draw'];p=r['position'];ks=r['numbers']
    need(type(d)is list and all(type(x)is int for x in d)and sorted(d)==list(range(1,11)) and 1<=p<=10,'truth')
    need(type(ks)is list and len(ks)==3 and all(type(x)is int and 1<=x<=10 for x in ks)and len(set(ks))==3,'K3')
    need(r['ledgerNumbers']==ks and all(type(x)is int for x in r['ledgerNumbers'])and type(r['ledgerPosition'])is int and r['ledgerPosition']==p,'ledger K3')
    y=d[p-1];hit=int(y in ks)
    need(y==r['actual'] and hit==r['hit'],'label')
    canonical=h('R36_CANONICAL',r['target'],r['base'],r['history'],r['space'],r['snapshot'],r['actionHash'],r['auth'])
    draw=h('R815_DRAW_V2',r['target'],*d)
    label=h(h('R36_OOS_PROVENANCE',canonical,r['snapshot'],r['space'],r['history'],draw,r['knownAt']),y,hit)
    real=h('R36_REAL',r['tradeId'],draw,y,hit)
    need(canonical==r['canonical'] and draw==r['drawHash'] and label==r['oos'] and real==r['real'],'recompute')
    need(h('R36_SETTLEMENT',draw,label,real,'COMPLETED')==r['terminal']==r['feedbackTerminal'],'terminal')
def verify(rows,source):
    need(type(rows)is list and len(rows)==4,'four routes')
    for r,lane in zip(rows,ROUTES):one(r,lane,source)
    for k in ['target','canonical','auth','terminal']:
        need(len({r[k]for r in rows})==4,'duplicate '+k)
def enforce(g,base,spec):
    wave=spec['wave']
    if wave not in CHECK:return
    card,sid=CHECK[wave];roles=set()
    for x in g.lines(base/'observations.jsonl'):
        if x['id']!=card or x['kind']=='negative':continue
        doc=g.legacy.read_ref(base,x['trace'],x['identity'])
        row,=[v for v in doc['cases23']if v['scenario']==sid]
        verify(row['observed']['details'].get('journeys24'),x['identity']['source'])
        roles.add(x['kind'])
    need(roles=={'producer','consumer'},'two roles')
