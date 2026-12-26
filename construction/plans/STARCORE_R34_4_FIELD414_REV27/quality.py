#!/usr/bin/env python3
"""只读 414 现场。校验单位置三号码影子标签、跨版本分母与固定动作筛选偏差。输出不含原始开奖、号码及设备字段。"""
import hashlib, itertools, json, math, sys, zipfile
from collections import Counter, defaultdict
from pathlib import Path

SOURCE='e60d20a39ad3fcd6173761779d892e885d47242a'
ZIP='a6800c0bb8ec40815801bc364f5182e8aacac5c66918952a488eb50ace44fe59'
def need(v,why):
    if not v: raise ValueError(why)

def interval(h,n):
    if not n:return None
    z=1.95996398454
    p=h/n
    m=p+z*z/(2*n)
    d=z*math.sqrt((p*(1-p)+z*z/(4*n))/n)
    return [round(100*(m+t*d)/(1+z*z/n),4) for t in [-1,1]]
def stats(h,n):
    return dict(hits=h,N=n,pct=round(100*h/n,4) if n else None,wilson95_pct=interval(h,n))
def streak(n,p):
    v=[1.]+[0.]*6
    for _ in range(n):
        v=[sum(v)*p]+[x*(1-p) for x in v[:-1]]
    return sum(v)

def scan(draws):
    # 全动作边际计数。每轮 1200 个相关动作，机会数始终为一期。
    m=[[0]*11 for _ in range(10)]
    for d in draws:
        for i,a in enumerate(d): m[i][a]+=1
    scores=[sum(row[k] for k in triple) for row in m for triple in itertools.combinations(range(1,11),3)]
    need(len(scores)==1200 and sum(scores)==360*len(draws),'action universe')
    return scores

def audit(path):
    with open(path,'rb') as f: need(hashlib.file_digest(f,'sha256').hexdigest()==ZIP,'非本次原始 414 ZIP')
    with zipfile.ZipFile(path) as z:
        need(len(z.namelist())==len(set(z.namelist()))==140 and z.testzip() is None,'ZIP 完整性')
        data=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
        manifest=json.loads(z.read('source-manifest.json'))
        need(manifest['sourceCommit']==data['sourceCommit']==SOURCE,'source identity')
        need(data['snapshotSha256']==manifest['snapshotSha256'],'snapshot identity')
        detail=z.read('REPORT_DETAILS.txt').decode()
        c={o['id']:o for o in (json.loads(s) for s in detail.splitlines() if s.startswith('{"kind":"check_result"'))}
        need(len(c)==96,'check set')
        r30=json.loads(z.read('R30_REPORT.json'))
    rows={x['table']:x['rows'] for x in data['recentEvidence'] if 'rows' in x}
    dr={r['issue']:r for r in rows['draws']}
    need(len(dr)==len(rows['draws'])==5000,'draws')
    draw={k:tuple(int(v['n'+str(i)]) for i in range(1,11)) for k,v in dr.items()}
    need(all(sorted(d)==list(range(1,11)) and dr[t]['dirty']=='0' for t,d in draw.items()),'draw invalid')
    by=defaultdict(list)
    sh=rows['v57_shadow_observation_r35']
    need(len({r['target_issue'] for r in sh})==len(sh),'duplicate shadow')
    for r in sh:
        need(r['lane']=='SHADOW' and r['pre_draw_frozen']=='1','lane/freeze')
        by[r['runtime_version']].append(r)
    out={'scope':'414 ZIP • retained shadow rows only • no REAL inference','health96':dict(Counter(x['health'] for x in c.values())),
         'measurement44':dict(Counter(x['status'] for x in r30['metricResults'])),'versions':{}}
    for version,group in sorted(by.items()):
        done=[x for x in group if x['settled']=='1']
        out['versions'][version]=dict(rows=len(group),**stats(sum(int(x['hit_label']) for x in done),len(done)))
    cohort=sorted(by[detail.splitlines()[1].split('：')[-1]],key=lambda x:x['target_issue'])
    done=[r for r in cohort if r['settled']=='1']
    hits=[]; gaps=[]; lead=[]; settle=[]; keys=set()
    for r in done:
        t=r['target_issue']; p=int(r['position']); tri={int(r['n'+str(i)]) for i in (1,2,3)}
        need(t in draw and 1<=p<=10 and len(tri)==3 and tri<=set(range(1,11)),'action')
        actual=draw[t][p-1]; hit=int(actual in tri)
        need(actual==int(r['actual_number']) and hit==int(r['hit_label']),'label')
        need(r['history_max_issue']==r['base_issue']<t,'PIT key')
        need(int(r['commit_at'])<int(dr[t]['open_time']),'ledger commit_at after open')
        hits.append(hit);keys.add((p,*sorted(tri)))
        gaps.append(int(r['commit_at'])-int(r['request_at']))
        lead.append(int(r['deadline_at'])-int(r['commit_at']))
        settle.append(int(r['settled_at'])-int(dr[t]['first_seen_at']))
    miss=longest=0
    for hit in hits:
        miss=0 if hit else miss+1;longest=max(longest,miss)
    need(len(cohort)==211 and len(hits)==209 and sum(hits)==63,'414 totals')
    out['checked414']=dict(**stats(sum(hits),len(hits)),uniqueK3=len(keys),missingHotDrawAmongPending=sum(r['settled']!='1' and r['target_issue'] not in dr for r in cohort),
        maxMissAmongSettled=longest,under5sLead=sum(x<5000 for x in lead),positiveCalibratedField=sum(0<=float(r['selected_hit_p'])<=1 for r in done),
        wallRequestToCommitOver5s=sum(x>5000 for x in gaps),wallFirstSeenToSettlementOver1s=sum(x>1000 for x in settle),wallNegative=sum(x<0 for x in gaps+settle),
        blocks=[stats(sum(hits[i:i+50]),len(hits[i:i+50])) for i in range(0,len(hits),50)])
    out['shadowMulti']=stats(sum(int(r['hit_label']) for r in sh if r['settled']=='1'),sum(r['settled']=='1' for r in sh))
    x=[draw[t] for t in sorted(draw)]
    first,second=scan(x[:2500]),scan(x[2500:])
    winner=max(range(1200),key=lambda i:first[i])
    out['historicalControl']={'selection':stats(first[winner],2500),'sameActionLater':stats(second[winner],2500),
        'selectionTies':first.count(max(first)),'earlyAtLeast34':sum(h>=850 for h in first),'sameBothAtLeast34':sum(a>=850 and b>=850 for a,b in zip(first,second))}
    out['iidStreakOnlyPassProbability']={str(p):{str(n):streak(n,p) for n in (250,500,1000)} for p in (.30,.34,.37,.40)}
    return out
if __name__=='__main__':
    print(json.dumps(audit(Path(sys.argv[1])),ensure_ascii=False,indent=2))
