"""Read the exact 294 scope. Emit aggregate counts only, not issues, draws, task keys or messages."""
from pathlib import Path
from hashlib import sha256
from collections import Counter
from datetime import datetime
import json, argparse

SOURCE='250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa'
def check(ok):
    if not ok:raise ValueError("diagnostic identity, input or window invariant failed")

def turn(issue):
    d=datetime.strptime(issue[:8],'%Y%m%d').toordinal()
    seq=int(issue[8:])
    check(1<=seq<=1440 and len(issue)==12)
    return 1440*d+seq

def index(seq, key):
    out={e[key]:e for e in seq}
    check(len(out)==len(seq))
    return out

def tags(t):
    hot=index(t['draws'],'issue')
    tasks=index(t['v57_settlement_task_r36'],'target_issue')
    canon=index(t['v57_draw_canonical_r811'],'target_issue')
    status={}
    for issue,d in hot.items():
        c=canon.get(issue,{})
        numbers=[int(d['n'+str(i)]) for i in range(1,11)]
        check(sorted(numbers)==list(range(1,11)))
        payload='|'.join(['R815_DRAW_V2',issue]+list(map(str,numbers)))
        legacy='|'.join(['R36_DRAW',issue,str(max(0,int(d['open_time'])))]+list(map(str,numbers)))
        match=sha256(payload.encode()).hexdigest()
        check(match==d['draw_hash_v2'])
        if d['dirty']!='0' or c.get('status')!='CONFIRMED_CANONICAL_DRAW' or c.get('canonical_draw_hash') not in (match,sha256(legacy.encode()).hexdigest()):
            mark='invalid'
        else:
            mark={'NO_PREDRAW_CANONICAL_TERMINAL':'terminal','PENDING':'pending','COMPLETED':'done'}.get(tasks.get(issue,{}).get('status'),'unknown')
        status[turn(issue)]=mark
    return status

ROLE=('warmup','train','embargo','validation')
DEFECT=('absent','invalid','terminal','pending','unknown')
def inspect(status,warmup):
    length=warmup+421
    first,last=min(status),max(status)
    start=first-length+1
    totals={k:[0] for k in DEFECT}
    for i in range(start,last+1):
        tag=status.get(i,'absent')
        for k,s in totals.items():s.append(s[-1]+int(tag==k))
    def count(a,b):
        return tuple(s[b-start]-s[a-start] for s in totals.values())
    def vector(cut):
        # Half-open interval. Train is [T-420,T-120), embargo T-120, validation [T-119,T].
        edges=(cut-length+1,cut-420,cut-120,cut-119,cut+1)
        return [count(a,b) for a,b in zip(edges,edges[1:])]
    def deficit(matrix):
        return [sum(col) for col in zip(*matrix)]
    def eligible(issues):
        return not sum(issues[:2])
    digest=sha256()
    reasons=Counter()
    byRole=Counter()
    missingTasks=[]
    allDone=0
    damaged=0
    for seq,cut in enumerate(sorted(status)):
        matrix=vector(cut)
        gaps=deficit(matrix)
        check(gaps==list(count(cut-length+1,cut+1)))
        digest.update((json.dumps([seq,matrix],separators=(',',':'))+'\n').encode())
        if not eligible(gaps):
            damaged+=1
            continue
        missingTasks.append(sum(gaps[2:]))
        if not sum(gaps):allDone+=1
        for k,n in zip(DEFECT[2:],gaps[2:]):
            if n: reasons[k]+=1
        for role,row in zip(ROLE,matrix):
            if sum(row[2:]):byRole[role]+=1
    def suffix(allowed):
        n=0
        while status.get(last-n) in allowed:n+=1
        return n
    clean=suffix({'done','pending','terminal','unknown'})
    complete=suffix({'done'})
    optimistic=suffix({'done','pending'})
    def lower(n):return max(0,length-n)
    tail=vector(last)
    return dict(warmup=warmup,window=length,examined=len(status),minDrawRowsBlocked=damaged,
        minDrawRowsPresent=len(missingTasks),alsoPassSettlement=allDone,
        settlementBlockersAmongDrawWindows=reasons,rolesWithSettlementGapsAmongDrawWindows=byRole,
        fewestUnsettledAmongDrawWindows=min(missingTasks,default=None),
        currentDeficits={k:dict(zip(DEFECT,v)) for k,v in zip(ROLE,tail)},
        suffix=dict(draws=clean,completed=complete,completedOrPending=optimistic),
        minimumNewIssuesForNewCutoff=dict(drawOnly=lower(clean),boundWithoutBackfill=lower(complete),
          boundIfPendingAllLegitimatelyComplete=lower(optimistic)),orderedWindowDeficitsSha256=digest.hexdigest())

def main(field):
    raw=(field/'DIAGNOSTIC_SCOPE.json').read_bytes()
    check(sha256(raw).hexdigest()==SOURCE)
    t={z['table']:z['rows'] for z in json.loads(raw)['recentEvidence']}
    status=tags(t)
    check(len(status)==5000)
    rows=t['research_family_creation_cp12']
    required=sorted({20,500}|{max(20,int(json.loads(r['ast'][5:])['featureManifest']['requiredHistory'])) for r in rows})
    windows=[inspect(status,n) for n in required]
    check(windows[0]['minDrawRowsPresent']==1891 and windows[-1]['minDrawRowsPresent']==371)
    check(all(w['alsoPassSettlement']==0 for w in windows))
    protocols=t['research_training_protocol_v2']
    cursor=index(t['research_training_feature_cursor_cp12'],'task_id')
    attempts=Counter()
    withCursor=[]
    for p in protocols:
        parsed=json.loads(p['protocol_json'])
        check(sha256(p['protocol_json'].encode()).hexdigest()==p['protocol_hash'])
        check(p['model_kind']=='FIXED_GRAPH' and p['train_n']=='1200' and parsed['inputSelectionPolicy']=='DATA_UP_TO1200' and not parsed['boundFiles'])
        for task in t['v57_research_task_r967']:
            if task['kind']!='TRAIN_CANDIDATE' or task['candidate_id']!=p['candidate_id']:continue
            check(task['stream_seq']==p['protocol_hash'] and task['input_hash']==p['input_hash'])
            if task['status']=='FAILED_TERMINAL':
                err=task['last_error']
                check(all(k in err for k in ('CP12_TRAIN_FEATURE_PAGE','phase=ADMISSION','commitOutcome=ROLLED_BACK','WRITER_HOLD_FAULT_BACKLOG_PENDING')))
                attempts['featurePageRejectedAtWriter']+=1
                seen=cursor.get(task['task_id'])
                if seen:
                    check(seen['protocol_hash']==p['protocol_hash'] and seen['input_hash']==p['input_hash'])
                    withCursor.append(int(seen['next_index']))
            else:
                check(task['status'] in ('WAIT_INPUT','PENDING'))
                attempts[task['status']]+=1
    # Boundary controls with perfect, absent, invalid, pending and terminal rows.
    toy={k:'done' for k in range(441)}
    check(inspect(toy,20)['alsoPassSettlement']==1)
    for idx,role in [(19,'warmup'),(319,'train'),(320,'embargo'),(321,'validation'),(440,'validation')]:
        for mark in ('absent','invalid','pending','terminal'):
            v=inspect({**toy,idx:mark},20)
            check(v['currentDeficits'][role][mark]==1 and v['alsoPassSettlement']==0)
    return dict(scope='294 retained history only; minimum draw/settlement conditions, not enrollment or performance',
        testedWindowRoles=ROLE,sha256=SOURCE,windows=windows,fixedGraphUnbound1200Protocols=len(protocols),
        matchedTaskAttempts=attempts,failedTaskFeatureCursorRows=sorted(withCursor),
        latestRetainedStatuses=Counter(status.values()),boundaryControls=21)
if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('--field',type=Path,required=True)
    print(json.dumps(main(a.parse_args().field),sort_keys=True,indent=2))
