"""Offline, read-only reconciliation of a preregistered shadow panel. Never certifies or authorizes."""
from decision30 import M,TRIPLES,Invalid,need,obj,arr,num,sha,digest,hit,load
from collections import Counter
import argparse,json,sys

SCOPE='FROZEN_PANEL_32'
MISSING=('NO_INPUT','LATE','WRITE_FAIL','UNAVAILABLE')
def ratio(n,d):return round(n/d,8) if d else None
def record(t,action,y):
    t.update(frozen=1,act=int(action>0))
    if y is None:
        t.update(pending_act=int(action>0))
    else:
        t.update(settled_act=int(action>0),wins=hit(action,y))
def describe(t,n):
    return dict(frozen=t['frozen'],act=t['act'],coverage=ratio(t['act'],n),pending=t['pending_act'],
        settled_act=t['settled_act'],wins=t['wins'],rate=ratio(t['wins'],t['settled_act']))
def pick(codes,totals,m,threshold):
    best=max(totals)
    proposal=codes[totals.index(best)]
    return proposal,proposal if best>=m*threshold else 0
def seen_key(key,ledger):
    need(digest(key) not in ledger,'duplicate_receipt')
    ledger.add(key)
def check(reg,calendar,frozen,settled,commit):
    obj(reg,'scope stage run commit registered first last schedule incumbent sources selector seeds threshold exporters')
    need(reg['scope']==SCOPE and reg['commit']==digest(commit,40),'scope_commit')
    need(reg['stage'] in ('FORWARD_SHADOW','REPLAY_FIXTURE'),'stage')
    t0=num(reg['registered']);first=num(reg['first']);n=num(reg['last'])-first+1
    need(n>0,'range')
    digest(reg['run']);digest(reg['schedule'])
    owners=[digest(x) for x in arr(reg['sources'])]
    need(len(owners)>=3 and len(set(owners+[digest(reg['incumbent']),digest(reg['selector'])]))==len(owners)+2,'roles')
    seeds=[num(i) for i in arr(reg['seeds'])]
    need(len(seeds)>=2 and len(set(seeds))==len(seeds),'seeds')
    exporters=list(map(digest,arr(reg['exporters'],3)))
    need(len(set(exporters))==3,'exporters')
    threshold=num(reg['threshold'],M)
    binding=sha(reg)
    for i,(stream,role) in enumerate(((calendar,'calendar'),(frozen,'frozen'),(settled,'settled'))):
        obj(stream,'role registry exporter rows'+(' asof' if i==2 else ''))
        need(stream['role']==role and stream['registry']==binding and stream['exporter']==exporters[i],'binding')
        arr(stream['rows'],n)
    asof=num(settled['asof'])
    stamps=set();issues=set();prev=t0;schedule=[]
    incumbent=Counter();trial=Counter();byseed=[Counter() for s in seeds];missing=Counter()
    diag=Counter(dict.fromkeys('rows original_both_miss unavailable available captured repeated_old other_wrong retained'.split(),0))
    pair=Counter(dict.fromkeys('rows both_act changed saved lost only_inc only_trial trial_only10 inc_only10 net10'.split(),0))
    pending=0;observed={};finalized={}
    for i,(cal,row,res) in enumerate(zip(calendar['rows'],frozen['rows'],settled['rows'])):
        j,key,deadline,snap=arr(cal,4)
        need(num(j)==first+i and type(key)==str and key and key not in issues,'calendar')
        issues.add(key);schedule.append([j,key,deadline])
        need(prev<num(deadline)<=asof,'calendar_time')
        prev=deadline
        if snap is not None:
            input_hash,max_source,visible=arr(snap,3)
            digest(input_hash)
            need(num(max_source)<j and num(visible)<deadline,'input_time')
            if max_source>=first:
                need(max_source in observed and observed[max_source]<=visible,'unseen_source')
        u,k,inc,shadow=arr(row,4);z,kz,label=arr(res,3)
        need(num(u)==num(z)==j and k==kz==key,'target')
        for name,entry,owner in (('inc',inc,reg['incumbent']),('shadow',shadow,reg['selector'])):
            if type(entry)==str:
                need(entry in MISSING and (entry=='NO_INPUT')==(snap is None),'missing_reason')
                missing[name+'_'+entry]+=1
                continue
            need(snap is not None,'no_input')
            fields=6 if name=='inc' else 9
            obj0,h,when,receipt,state=arr(entry,fields)[:5]
            need(obj0==owner and h==input_hash,'input_binding')
            seen_key(receipt,stamps)
            state_hash,last,ready=arr(state,3)
            digest(state_hash)
            need(num(last)<j and num(ready)<=num(when) and max(t0,visible)<when<deadline,'freeze_time')
            if last>=first:
                need(last in finalized and finalized[last]<=ready,'unsettled_update')
        ok_inc=type(inc)==list;ok_trial=type(shadow)==list
        if ok_inc:baseline=num(inc[5],1200)
        if ok_trial:
            raw,scores,reported,act=shadow[5:]
            offers=[]
            for wanted,source in zip(owners,arr(raw,len(owners))):
                who,code=arr(source,2)
                need(who==wanted and 1<=num(code,1200),'offer')
                offers.append(code)
            codes=sorted(set(offers));totals=[0]*len(codes)
            seed_actions=[]
            for expected,source in zip(seeds,arr(scores,len(seeds))):
                seed,probs=arr(source,2)
                need(num(seed)==expected,'seed_order')
                vals=[num(r,M) for r in arr(probs,len(codes))]
                totals=[a+b for a,b in zip(totals,vals)]
                seed_actions.append(pick(codes,vals,1,threshold)[1])
            proposal,a=pick(codes,totals,len(seeds),threshold)
            need((proposal,a)==(num(reported,1200),num(act,1200)),'selection')
        y=None
        if label=='PENDING':
            pending+=1
        else:
            opened,noticed,finished,sid,y=arr(label,5)
            seen_key(sid,stamps)
            need(deadline<num(opened)<=num(noticed)<=num(finished)<=asof,'settle_time')
            observed[j]=noticed;finalized[j]=finished
            need(sorted(num(v,9) for v in arr(y,10))==list(range(10)),'label')
        if ok_inc:record(incumbent,baseline,y)
        if ok_trial:
            record(trial,a,y)
            for value,log in zip(seed_actions,byseed):record(log,value,y)
            if y is not None:
                diag['rows']+=1
                if not any(hit(s,y) for s in offers[:2]):
                    diag['original_both_miss']+=1
                    if any(hit(s,y) for s in offers[2:]):
                        diag['available']+=1
                        flag='captured' if hit(proposal,y) else ('repeated_old' if proposal in offers[:2] else 'other_wrong')
                        diag[flag]+=1
                    else:diag['unavailable']+=1
                else:diag['retained']+=hit(proposal,y)
        if ok_trial and ok_inc and y is not None:
            b,w=hit(baseline,y),hit(a,y)
            pair['rows']+=1
            pair['net10']+=10*(w-b)-3*(int(bool(a))-int(bool(baseline)))
            if a and baseline:
                pair.update(both_act=1,changed=int(a!=baseline),saved=int(w>b),lost=int(w<b))
            elif a:pair.update(only_trial=1,trial_only10=10*w-3)
            elif baseline:pair.update(only_inc=1,inc_only10=3-10*b)
    need(sha(schedule)==reg['schedule'],'schedule')
    need(diag['original_both_miss']==diag['unavailable']+diag['available'] and
        diag['available']==diag['captured']+diag['repeated_old']+diag['other_wrong'],'attribution')
    need(pair['net10']==10*(pair['saved']-pair['lost'])+pair['trial_only10']+pair['inc_only10'],'net')
    complete=pair['rows']==n
    return dict(authorized=False,stage=reg['stage'],commit=commit,status='RECORDS_CONSISTENT' if complete else 'WAIT_EVIDENCE',registry=binding,
        calendar=n,pending=pending,missing=dict(missing),incumbent=describe(incumbent,n),trial=describe(trial,n),
        by_seed=[describe(v,n) for v in byseed],proposal=dict(diag),paired=dict(pair),
        net_per_opportunity=ratio(pair['net10'],10*n) if complete else None)

def fixture():
    # Contrived fixtures, neither input from an application nor a qualification.
    total=8
    reg=dict(scope=SCOPE,stage='REPLAY_FIXTURE',run=sha('fixture'),registered=1,commit='a'*40,first=100,last=99+total,
        incumbent=sha('live'),selector=sha('shadow'),sources=[sha(['route',i]) for i in range(5)],
        seeds=[11,12,13],threshold=340000,exporters=list(map(sha,range(3))))
    cal,fr,settled=[dict(role=k,exporter=e,rows=[]) for k,e in zip(('calendar','frozen','settled'),reg['exporters'])]
    settled['asof']=10000
    # Identity labels. A wins, B and C miss, D misses.
    a,b,c,d=[1+TRIPLES.index(t) for t in [(0,1,2),(1,2,3),(2,3,4),(3,4,5)]]
    for i,(inc,x,w,active) in enumerate([
        (b,[b,c,a,d,a],a,True),(a,[b,a,c,d,d],c,True),(0,[b,c,a,d,a],b,True),
        (a,[b,c,a,d,b],d,False),(0,[b,c,b,d,c],d,False),(a,[a,c,a,d,c],a,True),
        (c,[b,c,a,d,a],a,True),(0,[b,c,a,d,c],a,True)]):
        j=i+100;uid=str(j);t=(i+1)*100;h=sha(['x',i])
        cal['rows'].append([j,uid,t,[h,j-1,t-9]])
        def raw(role):
            return [reg[role],h,t-2,sha([role,'receipt',i]),[sha([role,'state',i]),j-1,t-5]]
        codes=sorted(set(x))
        scores=[[seed,[((400000 if active else 320000)+k) if q==w else 290000 for q in codes]]
                 for k,seed in enumerate(reg['seeds'])]
        fr['rows'].append([j,uid,raw('incumbent')+[inc],raw('selector')+[list(map(list,zip(reg['sources'],x))),scores,w,w if active else 0]])
        settled['rows'].append([j,uid,[t+5,t+6,t+7,sha(['result',i]),list(range(10))]])
    reg['schedule']=sha([r[:3] for r in cal['rows']])
    for stream in (cal,fr,settled):stream['registry']=sha(reg)
    return reg,cal,fr,settled,reg['commit']

def selftest():
    x=fixture();complete=check(*x);p=complete['proposal'];q=complete['paired']
    need((p['original_both_miss'],p['unavailable'],p['captured'],p['repeated_old'],p['other_wrong'])==(6,1,3,1,1),'fixture_diagnosis')
    need((q['saved'],q['lost'],q['net10'])==(2,1,7),'fixture_net')
    x[3]['rows'][-1][2]='PENDING';x[2]['rows'][-2][3]='LATE'
    incomplete=check(*x)
    need(incomplete['trial']['pending']==1 and incomplete['trial']['settled_act']==4 and
        incomplete['net_per_opportunity'] is None,'incomplete')
    x=fixture()
    for c,f,r in zip(x[1]['rows'],x[2]['rows'],x[3]['rows']):
        r[2]='PENDING'
        c[3][1]=f[2][4][1]=f[3][4][1]=99
    need(check(*x)['trial']['rate'] is None,'pending')
    failures=[]
    for case in ('scope_commit','binding','length','calendar','calendar_time','target','input_time',
                 'input_binding','freeze_time','duplicate_receipt','settle_time','label','seed_order',
                 'offer','selection','integer','missing_reason','no_input','schedule','stage','unseen_source','unsettled_update'):
        x=fixture();r,c,f,s,_=x
        cx=c['rows'][0];fx=f['rows'][0];sx=s['rows'][0];entry=fx[3]
        if case=='stage':r['stage']='UNREGISTERED'
        if case=='unseen_source':c['rows'][1][3][2]=90
        if case=='unsettled_update':f['rows'][1][3][4][2]=90
        if case=='scope_commit':r['commit']='b'*40
        if case=='binding':s['registry']=sha('wrong')
        if case=='length':s['rows'].pop()
        if case=='calendar':c['rows'][1][0]=cx[0]
        if case=='calendar_time':cx[2]=0
        if case=='target':sx[1]='wrong'
        if case=='input_time':cx[3][1]=cx[0]
        if case=='input_binding':entry[1]=sha('drift')
        if case=='freeze_time':entry[2]=cx[2]
        if case=='duplicate_receipt':sx[2][3]=entry[3]
        if case=='settle_time':sx[2][0]=cx[2]
        if case=='label':sx[2][-1][1]=sx[2][-1][2]
        if case=='seed_order':entry[6][0][0]=r['seeds'][1]
        if case=='offer':entry[5][0][1]=0
        if case=='selection':entry[-1]=0
        if case=='integer':entry[6][0][1][0]=M+1
        if case=='missing_reason':fx[3]='UNKNOWN'
        if case=='no_input':cx[3]=None
        if case=='schedule':cx[1]=fx[1]=sx[1]='renamed'
        try:check(*x)
        except Invalid as err:
            need(str(err)==case,'wrong_rejection_'+case);failures.append(case)
        else:raise Invalid('unexpected_pass_'+case)
    return dict(synthetic=True,authorized=False,complete=complete,incomplete=incomplete,rejected=failures)
def main():
    p=argparse.ArgumentParser(description=__doc__)
    mode=p.add_mutually_exclusive_group(required=True)
    mode.add_argument('--selftest',action='store_true');mode.add_argument('--check')
    for k in ('calendar','frozen','settled','commit'):p.add_argument('--'+k)
    a=p.parse_args();required=[a.calendar,a.frozen,a.settled,a.commit]
    try:
        if a.selftest:
            need(not any(required),'extra');out=selftest()
        else:
            need(all(required),'missing')
            out=check(load(a.check),load(a.calendar),load(a.frozen),load(a.settled),a.commit)
    except (OSError,ValueError,TypeError,LookupError,RecursionError) as e:
        print(json.dumps(dict(authorized=False,error=str(e) if isinstance(e,Invalid) else 'invalid_data')))
        return 1
    print(json.dumps(out,sort_keys=True,indent=2,allow_nan=False))
    return 2 if out.get('status')=='WAIT_EVIDENCE' else 0
if __name__=='__main__':sys.exit(main())
