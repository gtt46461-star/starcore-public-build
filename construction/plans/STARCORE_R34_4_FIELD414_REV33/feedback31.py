#!/usr/bin/env python3
"""Independent arithmetic for one constrained feedback experiment. No promotion or deployment."""
import argparse
from collections import Counter
from copy import deepcopy
import json
import decision30 as d
from decision30 import need, obj, arr, num, sha, digest, hit, pick, Invalid

SCOPE='CONTROLLED_FEEDBACK_31'
POLICY='ANCHOR_SPLIT_ONE_V1'


def index(calls):
    count=Counter()
    result={}
    for call in calls:
        k=call[0]
        result[k,count[k]]=call
        count[k]+=1
    return result


def derive(g,dev):
    """Two chronologically disjoint halves. Compare first scheduled job per source.
    Never backfill a missing first job with a better survivor. HOLD is 0.
    """
    rule=list(g['read'])
    calls=index(g['calls'])
    scores=[]
    for src in range(len(rule)):
        _,graph,state,acts=calls[src,0]
        if graph is None:
            return rule,'NO_ANCHOR',[]
        value=[10*hit(a,y)-3*bool(a) for a,y in zip(acts,dev)]
        h=len(dev)//2
        scores.append([sum(value[:h]),sum(value[h:])])
    win=max(range(len(rule)),key=lambda i:sum(scores[i]))
    if sum(sum(s)==sum(scores[win]) for s in scores)>1:
        return rule,'TIE',scores
    donors=[i for i,k in enumerate(rule) if k>1 and i!=win]
    if not donors:
        return rule,'FLOOR',scores
    take=min(donors,key=lambda i:(sum(scores[i]),i))
    if not all(a>max(b,0) for a,b in zip(scores[win],scores[take])):
        return rule,'UNSTABLE',scores
    rule[win]+=1
    rule[take]-=1
    return rule,'SHIFT',scores


def validate_dev(trace,la,ra,cal,before,threshold):
    jobs=index(la['calls'])
    jobs.update(index(ra['calls']))  # equality on intersection already checked by decision30
    required={k for k,c in jobs.items() if c[1] is not None}
    grids={}
    for t,((j,_,visible,cutoff,events),(o,reveal,y)) in enumerate(zip(
            [arr(x,5) for x in arr(trace,len(cal['dev']))],cal['dev'])):
        need(num(j)==o and before<num(visible)<num(cutoff)<reveal,'dev_clock')
        digest(trace[t][1])
        seen=set()
        for e in arr(events,len(required)):
            src,slot,stamp,used,q=arr(e,5)
            key=num(src),num(slot)
            need(key in required and key not in seen,'dev_job')
            seen.add(key)
            c=jobs[key]
            need(visible<=num(stamp)<cutoff,'dev_freeze')
            need(used==sha(c[1:3]),'dev_reader')
            need(pick(q,threshold)[1]==c[3][t],'dev_action')
            need(grids.setdefault((j,used),q)==q,'dev_model')
        before=reveal
    return before


def replay(probe,role,entry,read,owner,cal,threshold,after,jobs,scores,seen,run_ids):
    obj(probe,'role run executed entry read calls selected rows')
    need(probe['role']==role and probe['entry']==entry,'replay_entry')
    key=digest(probe['run'])
    need(key not in run_ids and num(probe['executed'])>after,'replay_run')
    run_ids.add(key)
    need(d.rule(probe['read'],len(read),sum(read))==read,'replay_rule')
    # All calls are rerun from the matched incoming snapshot, with no new optimization.
    dev=[r[2] for r in cal['dev']]
    calls=arr(probe['calls'],sum(read))
    simple=[]
    for rec in calls:
        source,graph,state,qs=arr(rec,4)
        source=num(source,len(read)-1)
        actions=[]
        if graph is not None or state is not None:
            member=digest(graph),digest(state)
            for (j,_,_),q in zip(cal['dev'],arr(qs,len(dev))):
                actions.append(pick(q,threshold)[1])
                need(seen.setdefault(('dev',j,sha(member)),q)==q,'rerun_dev')
        else:
            arr(qs,0)
        simple.append([source,graph,state,actions])
    # Reuse frozen development selection rule, including unsuccessful job slots.
    spec={'first':1,'last':len(cal['rows'])}
    g=dict(plan=sha(spec),data=owner['data'],read=read,write=read,calls=simple,
           selected=probe['selected'],rows=probe['rows'])
    pool,model,_=d.arm(g,spec,read,True,len(read),sum(read),jobs,dev,scores)
    result=[]
    for record,(oid,x,_,_,_,y) in zip(probe['rows'],cal['rows']):
        j,inp,used,q,p,a=arr(record,6)
        need((num(j),inp,used)==(oid,x,sha(model)),'replay_input')
        need(pick(q,threshold)==(num(p),num(a)),'replay_gate')
        need(seen.setdefault(('test',j,used),q)==q,'rerun_matrix')
        result.append((p,a))
    if role=='restore':
        need(simple==owner['calls'] and list(model)==owner['selected'],'restore_dispatch')
        need(probe['rows']==[r[:2]+r[3:] for r in owner['rows']],'restore_output')
    return pool,model,result


def check(reg,left,right,cal,proof,commit):
    base=d.check(reg,left,right,cal,commit)
    obj(proof,'scope policy registry channels experiment rounds')
    need(proof['scope']==SCOPE and proof['policy']==POLICY and proof['registry']==sha(reg),'protocol')
    channels=arr(proof['channels'],4)
    need(len(set(map(digest,channels)))==4,'channels')
    design=sha([SCOPE,POLICY,sha(reg),channels])
    need(proof['experiment']==design,'registration')
    init=reg['init']
    need(min(init)>0 and sum(init)>len(init),'anchor_budget')
    before=reg['registered']
    replay_time=cal['rounds'][-1]['rows'][-1][4]
    last=sha([design,'initial',init])
    ids=set()
    summary=Counter(rounds=0,writes=0,consumed=0,rollback_changed=0,proposal_changed=0,
                    both_changed=0,saved=0,lost=0,coverage_flip=0,delta10=0)
    detail=[]
    for i,v in enumerate(arr(proof['rounds'],len(reg['rounds']))):
        obj(v,'entry read dev write undo restore')
        la,ra,c=[s['rounds'][i] for s in (left,right,cal)]
        spec=reg['rounds'][i]
        need(len(c['dev'])>=2,'split')
        entry=sha([design,ra['plan'],ra['data']])
        need(v['entry']==entry,'snapshot')
        read_at,receipt=arr(v['read'],2)
        need(before<num(read_at) and receipt==last,'readback')
        finish=validate_dev(v['dev'],la,ra,c,read_at,reg['threshold'])
        want,reason,credit=derive(ra,[e[2] for e in c['dev']])
        need(ra['write']==want,'feedback_rule')
        wrote,last_id=arr(v['write'],2)
        need(finish<num(wrote)<spec['sealed'],'update_clock')
        last=sha([entry,last,read_at,v['dev'],c['dev'],ra['calls'],ra['read'],credit,reason,want,wrote])
        need(last_id==last,'update_receipt')
        before=c['rows'][-1][4]
        old=init if i==0 else right['rounds'][i-1]['read']
        jobs=index(la['calls'])
        jobs.update(index(ra['calls']))
        scores={tuple(w[1:3]):w[3] for w in jobs.values() if w[1] is not None}
        seen={('dev',j,used):q for j,_,_,_,events in v['dev'] for _,_,_,used,q in events}
        seen.update({('test',row[0],row[3]):row[4] for arm in (la,ra) for row in arm['rows']})
        tests=[]
        for key,rule in [('undo',old),('restore',ra['read'])]:
            tests.append(replay(v[key],key,entry,rule,ra,c,reg['threshold'],replay_time,jobs,scores,seen,ids))
            replay_time=v[key]['executed']
        (p0,m0,undo),(p1,m1,restored)=tests
        changed=ra['read']!=old
        need(changed or tests[0]==tests[1],'false_change')
        counts=Counter(rounds=1,writes=int(want!=ra['read']),consumed=int(changed),
                       pool_changed=int(p0!=p1),winner_changed=int(m0!=m1))
        for (u,a),(v1,b),row in zip(undo,restored,c['rows']):
            h,k=hit(a,row[-1]),hit(b,row[-1])
            both=bool(a and b and a!=b)
            counts.update(rollback_changed=int(a!=b),proposal_changed=int(u!=v1),both_changed=int(both),
                          saved=int(both and k>h),lost=int(both and k<h),coverage_flip=int(bool(a)!=bool(b)),
                          delta10=10*(k-h)-3*(bool(b)-bool(a)))
        summary.update(counts)
        detail.append(dict(generation=i+1,reason=reason,**counts))
    need(summary['writes']==summary['consumed']+detail[-1]['writes'],'chain')
    need(summary['rollback_changed']==summary['both_changed']+summary['coverage_flip'],'accounting')
    return dict(authorized=False,scope=SCOPE,stage=reg['stage'],verified='CONSISTENCY_ONLY',
                experiment=design,baseline=base['total'],local=dict(summary),rounds=detail)


def grid(token):
    q=[[100000]*10 for _ in range(10)]
    q[0]=[60000]*10
    for i in range(token,token+3):
        q[0][i]+=130000
    q[0][token]+=10000
    return q


def fixture(mode='positive'):
    reg=dict(scope='CONTROLLED_PAIR_30',stage='REPLAY_FROZEN',registered=1,commit='c'*40,run=sha('fixture'),
             sources=[sha(i) for i in (0,1)],init=[3,1],threshold=340000,rounds=[])
    for i in range(4):
        j=10*(i+1)
        reg['rounds'].append(dict(generation=i+1,train_first=j-2,train_last=j-1,
                first=j+4,last=j+5,sealed=100*(i+1)+60,seed=sha([i,'seed'])))
    left,right,calendar=[dict(registry=sha(reg),rounds=[],role=r) for r in ('fixed','adaptive','calendar')]
    paths=[sha(['channel',j]) for j in range(4)]
    design=sha([SCOPE,POLICY,sha(reg),paths])
    proof=dict(scope=SCOPE,policy=POLICY,registry=sha(reg),channels=paths,experiment=design,rounds=[])
    current=old=reg['init']
    last=sha([design,'initial',current])
    for i,spec in enumerate(reg['rounds']):
        t=100*(i+1)
        j=spec['train_last']+1
        dev=[[j+k,t+10*k+9,list(range(10))] for k in range(4)]
        rows=[]
        for k in range(2):
            r=t+70+k*10
            y=list(range(10))
            if mode=='negative':
                y[0],y[3]=y[3],y[0]
            rows.append([j+4+k,sha(j+4+k),r,r+4,r+5,y])
        calendar['rounds'].append(dict(dev=dev,rows=rows))
        data=sha(['fixture',i])
        entry=sha([design,sha(spec),data])
        # In rounds 1 & 2 generator 1 wins on both halves. In round 3 generator 0 wins.
        # In round 4 both first jobs tie, so an additional shift is unsupported.
        def play(rule):
            jobs=[];scores={};simple=[]
            for src,n in enumerate(rule):
                for slot in range(n):
                    ident=[('%064x'%(100*(src+1)-slot)),sha([i,src,slot])]
                    good=(src==int(i<2) or i==3 or slot>0)
                    qs=[grid(0 if good and not (slot==0 and k==0) else 3) for k in range(4)]
                    if mode in ('nofeedback','forced') and src==1 and not slot:
                        jobs.append([src,None,None,[]])
                        simple.append([src,None,None,[]])
                        continue
                    if not good:
                        qs=[grid(3) for _ in range(4)]
                    if slot and src!=int(i<2) and i!=3:
                        qs=[grid(3) for _ in range(4)]
                    acts=[pick(q,340000)[1] for q in qs]
                    jobs.append([src,*ident,qs]);simple.append([src,*ident,acts])
                    scores[tuple(ident)]=sum(10*hit(a,y)-3 for a,(_,_,y) in zip(acts,dev))
            winner=list(min(scores,key=lambda k:(-scores[k],k)))
            # Predictions are functions of model identity only, not of the role of the arm.
            q=grid(0 if int(winner[0],16) in (199,100,98) else 3)
            p,a=pick(q,340000)
            preds=[[oid,x,visible+1,sha(winner),q,p,a] for oid,x,visible,*_ in rows]
            log=dict(plan=sha(spec),data=data,read=rule,write=rule,calls=simple,selected=winner,rows=preds)
            rerun=dict(entry=entry,read=rule,calls=jobs,selected=winner,rows=[row[:2]+row[3:] for row in preds])
            return log,rerun
        la,fixed=play(reg['init'])
        ra,restore=play(current)
        _,undo=play(old)
        for offset,(role,r) in enumerate([('undo',undo),('restore',restore)]):
            r.update(run=sha([i,role]),role=role,executed=1000+2*i+offset)
        trace=[]
        jobs=index(fixed['calls'])
        jobs.update(index(restore['calls']))
        for k in range(4):
            tm=t+10*k
            events=[[src,slot,tm+4,sha(v[1:3]),v[3][k]] for (src,slot),v in jobs.items() if v[1] is not None]
            trace.append([j+k,sha(j+k),tm+3,tm+8,events])
        new,reason,credit=derive(ra,[x[2] for x in dev])
        if mode=='manual' and i==0:
            new=list(current)
        if mode=='forced' and i==0:
            new=[2,2]
        ra['write']=new
        read=[t+1,last]
        last=sha([entry,last,t+1,trace,dev,ra['calls'],current,credit,reason,new,t+49])
        proof['rounds'].append(dict(entry=entry,read=read,dev=trace,write=[t+49,last],undo=undo,restore=restore))
        old,current=current,new
        left['rounds'].append(la)
        right['rounds'].append(ra)
    return deepcopy((reg,left,right,calendar,proof,reg['commit']))


def selftest():
    examples={}
    for mode in ('positive','negative','nofeedback'):
        output=check(*fixture(mode))
        examples[mode]=output['local']
    a,b,c=examples.values()
    need((a['writes'],a['consumed'],a['both_changed'])==(3,3,4),'positive_fixture')
    need(a['saved']>a['lost'] and b['saved']<b['lost'] and c['writes']==0,'direction')
    forced=fixture('forced')
    legacy=d.check(*forced[:4],forced[-1])['total']
    try:
        check(*forced)
    except Invalid as err:
        need(str(err)=='feedback_rule','forced_credit')
    else:
        raise Invalid('unearned_update')
    rejected=[]
    for case in ('feedback_rule','registration','readback','dev_clock','dev_job','dev_freeze',
                 'dev_action','dev_reader','update_clock','update_receipt','replay_rule','replay_entry',
                 'replay_run','rerun_dev','replay_input','replay_gate','rerun_matrix','restore_dispatch','length'):
        args=fixture('manual' if case=='feedback_rule' else 'positive')
        reg,left,right,cal,proof,commit=args
        v=proof['rounds'][1];event=v['dev'][0][4][0]
        undo=v['undo'];restore=v['restore']
        if case=='registration':proof['experiment']=sha('bad')
        if case=='readback':v['read'][1]=sha('bad')
        if case=='dev_clock':v['dev'][0][3]=cal['rounds'][1]['dev'][0][1]
        if case=='dev_job':event[1]=99
        if case=='dev_freeze':event[2]=v['dev'][0][3]
        if case=='dev_action':event[4]=grid(0)
        if case=='dev_reader':event[3]=sha('bad')
        if case=='update_clock':v['write'][0]=reg['rounds'][1]['sealed']
        if case=='update_receipt':v['write'][1]=sha('bad')
        if case=='replay_rule':undo['read']=restore['read']
        if case=='replay_entry':undo['entry']=sha('bad')
        if case=='replay_run':restore['run']=undo['run']
        if case=='rerun_dev':undo['calls'][0][3][1]=grid(0)
        if case=='replay_input':undo['rows'][0][1]=sha('bad')
        if case=='replay_gate':undo['rows'][0][-1]=0
        if case=='rerun_matrix':
            q=grid(0)
            undo['rows'][0][3:]=[q,*pick(q,340000)]
        if case=='restore_dispatch':restore['calls']=restore['calls'][2:]+restore['calls'][:2]
        if case=='length':undo['rows'].pop()
        # Rev30 accepts the original four streams, even when the quota is manually frozen.
        d.check(reg,left,right,cal,commit)
        try:
            check(*args)
        except Invalid as e:
            need(str(e)==case,'wrong_rejection_'+case+'_'+str(e))
            rejected.append(case)
        else:
            raise Invalid('accepted_'+case)
    return dict(authorized=False,synthetic=True,examples=examples,rejected=rejected,legacy_accepts_manual=True,
                missing_anchor_injection={'legacy_consumed':legacy['update_consumed'],'strict':'feedback_rule'})


def main():
    p=argparse.ArgumentParser(description=__doc__)
    mode=p.add_mutually_exclusive_group(required=True)
    mode.add_argument('--check',metavar='REGISTRY')
    mode.add_argument('--selftest',action='store_true')
    for arg in ('left','right','calendar','evidence','commit'):
        p.add_argument('--'+arg)
    a=p.parse_args()
    paths=[a.left,a.right,a.calendar,a.evidence]
    try:
        if a.selftest:
            need(not any(paths+[a.commit]),'unexpected_arguments')
            result=selftest()
        else:
            need(all(paths+[a.commit]),'missing_arguments')
            result=check(*(d.load(path) for path in [a.check,*paths]),a.commit)
    except (OSError,ValueError,TypeError,LookupError,RecursionError) as e:
        print(json.dumps(dict(authorized=False,error=str(e) if isinstance(e,Invalid) else 'invalid_input')))
        return 1
    print(json.dumps(result,ensure_ascii=False,sort_keys=True,indent=2))
    return 0


if __name__=='__main__':
    raise SystemExit(main())
