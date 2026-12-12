"""XR04 evidence checks. These do not issue certificates or infer application success."""
from catalog15 import rev  # register pinned sibling imports
from integration14 import verify as v14,need,body
from datetime import date
import hashlib,json,re
STAGES=('draw','training','child','independent','proof','decision','settlement','consumption')
def canon(x):
    return json.dumps(x,allow_nan=False,ensure_ascii=False,sort_keys=True,separators=(',',':')).encode()
def sha(x):return hashlib.sha256(canon(x)).hexdigest()
def issue(s):
    need(isinstance(s,str) and re.fullmatch('[0-9]{12}',s) and 1<=int(s[8:])<=1440,'issue')
    return date(int(s[:4]),int(s[4:6]),int(s[6:8])).toordinal()*1440+int(s[8:])
def match(a,b,keys):
    for k in keys.split():need(canon(a[k])==canon(b[k]),'changed '+k)
def truth(row):
    draw=row['drawNumbers']; nums=row['numbers']; pos=row['position']
    need(type(pos)==int and 1<=pos<=10 and type(nums)==list and len(nums)==len(set(nums))==3 and all(type(v)==int and 1<=v<=10 for v in nums),'action')
    need(type(draw)==list and all(type(v)==int for v in draw) and sorted(draw)==list(range(1,11)),'draw permutation')
    dh=hashlib.sha256(('R815_DRAW_V2|'+row['issue']+'|'+'|'.join(map(str,draw))).encode()).hexdigest()
    need(row['drawHash']==dh and type(row['actual'])==int and row['actual']==draw[pos-1] and row['hit'] is (row['actual'] in nums),'draw verification')
def verify(x):
    v14(x)
    a,t,c,i,p,d,e,z=[x[k] for k in STAGES]
    need(x['game']=='Binance1-PK10','game')
    for v in (i,p,d):match(c,v,'calendarId child program experiment frozenModel')
    body(c,'calendarId firstIssue lastIssue')
    body(z,'versionBefore versionAfter')
    need(z['versionBefore']!=z['versionAfter'] and z['issue']==e['issue'] and z['decisionId']==e['decisionId'],'applied')
    match(i,p,'calendar n hits')
    need(type(i['rows'])==list and i['rows'] and i['calendar']==sha(i['rows']),'calendar digest')
    start=issue(c['firstIssue']);last=issue(c['lastIssue'])
    need(issue(a['issue'])<start<=last<issue(d['issue']) and len(i['rows'])==last-start+1,'calendar limits')
    n=hits=0; last_open=c['registeredAt']
    for j,r in enumerate(i['rows']):
        need(issue(r['issue'])==start+j and r['partition']=='INDEPENDENT','issue order')
        match(c,r,'calendarId child program experiment frozenModel')
        need(type(r['openedAt'])==int and last_open<r['openedAt']<=i['closedAt'],'open')
        last_open=r['openedAt']
        if r['status']=='EXCLUDED':
            body(r,'reason rule')
            need(r['rule']==c['exclusionRule'] and not any(k in r for k in ('actual','hit','freeze','numbers','settlement')),'excluded')
            continue
        need(r['status']=='SCORED','unresolved')
        body(r,'freeze settlement')
        need(all(type(r[k])==int for k in ('frozenAt','firstSeenAt','settledAt','deadline')),'clock type')
        need(c['registeredAt']<r['frozenAt']<min(r['deadline'],r['firstSeenAt'],r['openedAt']) and
             r['deadline']<=r['openedAt'] and max(r['firstSeenAt'],r['openedAt'])<=r['settledAt']<=i['closedAt'],'label time')
        truth(r);n+=1;hits+=int(r['hit'])
    for k in ('freeze','settlement'):
        values=[r[k] for r in i['rows'] if r['status']=='SCORED']+[e[k],a['priorFreeze' if k=='freeze' else k]]
        need(len(set(values))==n+2,'reused '+k)
    need(type(i['hits'])==int and hits==i['hits'] and n==i['n'],'sample size')
    truth(e)
    for v in (e,a):
        need(type(v['firstSeenAt'])==int and v['firstSeenAt']>0,'first seen')
    truth(a)
    need(all(type(a[k])==int for k in ('frozenAt','deadline','openedAt')) and
         0<a['frozenAt']<min(a['firstSeenAt'],a['deadline']) and a['deadline']<=a['openedAt']
         and max(a['openedAt'],a['firstSeenAt'])<=a['committedAt'],'prior time')
    need(d['frozenAt']<e['firstSeenAt']<=e['settledAt'],'later first seen')
    return True
def bind(base,obs,read_ref,used):
    refs=obs['stageRefs'];facts=obs['value']['facts']
    need(set(refs)==set(STAGES),'8 stages')
    sources=set()
    for k in STAGES:
        receipt=read_ref(base,refs[k],obs['identity'])
        stage=facts[k]
        need(refs[k]['sha256']==stage['receipt'] and receipt['stage']==k and
             receipt['run']==obs['run'] and receipt['objectKey']==obs['objectKey'],'stage ref')
        need(canon(receipt['facts'])==canon({a:b for a,b in stage.items() if a!='receipt'}),'facts != receipt')
        ref=receipt['source']
        read_ref(base,ref,None,json_body=False)
        need(ref['sha256'] not in {refs[j]['sha256'] for j in STAGES},'cyclic stage')
        sources.add(ref['sha256'])
    # Same underlying business receipt for both roles, two separately acquired traces.
    bundle=read_ref(base,obs['trace'],obs['identity'])
    match(bundle,obs,'run objectKey entry kind')
    need(set(bundle['observed'])==set(STAGES),'observations')
    for k in STAGES:
        rec=bundle['observed'][k]
        need(canon(rec['facts'])==canon(facts[k]),'trace mismatch')
        ref=rec['extract']
        read_ref(base,ref,None,json_body=False)
        digest=ref['sha256']
        need(digest not in used and digest not in sources and digest not in {refs[j]['sha256'] for j in STAGES},'extract reuse')
        used.add(digest)
    return True
