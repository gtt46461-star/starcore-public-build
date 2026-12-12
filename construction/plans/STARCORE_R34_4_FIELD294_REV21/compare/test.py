"""Join R35, R36, R82 and training records across retained reports. Output aggregates only."""
import argparse, hashlib, importlib.util, io, json, zipfile
from collections import Counter
from pathlib import Path

ORDER=['870c','89d1','fabe','9325','173','0a0f','211','294']
TABLES=['draws','v57_shadow_observation_r35','v57_settlement_task_r36','research_champion_probability_r82','r952_candidate_predraw']
ROLES=['r27_live_frozen','r27_certificate','r31_mainline_freeze','trades']
MUTABLE={'settled','actual_number','hit_label','settled_at','settlement_hash'}

def need(x,msg):
    if not x:raise ValueError(msg)

def frozen(before,after):
    if before!=after:
        need(before['settled']=='0' and after['settled']=='1' and before.keys()==after.keys()
            and all(before[k]==after[k] for k in before.keys()-MUTABLE),'shadow revision')

def tally(rows):
    h=sum(int(x['hit_label']) for x in rows)
    n=len(rows)
    need(all(x['settled']=='1' and x['hit_label'] in ('0','1') for x in rows),'non-settled')
    return {'n':n,'hits':h,'rate':round(h/n,7) if n else None}

def read(args,code):
    if code=='294':
        raw=lambda name:(args.field/name).read_bytes()
    else:
        with zipfile.ZipFile(args.originals/(code+'.zip')) as z:
            files=[x for x in z.infolist() if x.filename.endswith('/STARCORE_FULL_REPORT.zip')]
            need(len(files)==1,'inner')
            inner=zipfile.ZipFile(io.BytesIO(z.read(files[0])))
            raw=inner.read
    receipt=json.loads(raw('R31_SEMANTIC_RECEIPT.json'))
    r=raw('R30_REPORT.json')
    need(receipt['reportSha256']==hashlib.sha256(r).hexdigest(),'report digest')
    when=json.loads(r)['snapshotWatermark']['factsReadAt']
    d=json.loads(raw('DIAGNOSTIC_SCOPE.json'))
    tableinfo={row['table']:row['rows'] for row in d['tables']}
    tables={row['table']:row for row in d['recentEvidence']}
    need(len(tables)==len(d['recentEvidence']) and len(tableinfo)==len(d['tables']),'table count')
    need(all(tableinfo[k]==0 for k in ROLES),'role changed')
    result=[]
    for k in TABLES:
        info=tables[k]
        index={x['issue' if k=='draws' else 'target_issue']:x for x in info['rows']}
        need(info['complete'] and len(index)==len(info['rows'])==info['exportedRows']==info['totalRows']==tableinfo[k],'unique complete')
        result.append(index)
    return int(when),tableinfo['v57_oos_label_r35'],result

def run(a):
    spec=importlib.util.spec_from_file_location('shadow20',a.plan/'signal/test.py')
    lib=importlib.util.module_from_spec(spec);spec.loader.exec_module(lib)
    for tree in [a.source,a.candidate]:
        j=tree/'app/src/main/java/com/ethk3/novaonepro'
        reg=(j/'RetentionTableRegistryCP12.java').read_text()
        for k in ('"v57_shadow_observation_r35"','"v57_oos_label_r35"','ChampionProbabilityEvidenceR82.TABLE'):
            need(k+',"ARCHIVE_RAW_TAIL"' in reg,'retention')
        need('R36_OOS_PROVENANCE|' in (j/'OosAfterDrawWriterR36.java').read_text(),'source')
        need('R82_CHAMPION_PROBABILITY_IMMUTABLE' in (j/'ChampionProbabilityEvidenceR82.java').read_text(),'immutable')
    ds,ss,ts,cs,ps={},{},{},{},{}
    rows=[]
    last=0;seen=set();previous=set();champ=set();halt=set()
    for code in ORDER:
        when,oos,(d,s,t,c,p)=read(a,code)
        need(when>last and len(d)==5000,'order and scale')
        last=when
        for i,x in d.items():
            numbers=[int(x['n'+str(j)]) for j in range(1,11)]
            need(x['dirty']=='0' and sorted(numbers)==list(range(1,11)) and x['draw_hash_version']=='2'
                and lib.hash_of('R815_DRAW_V2',i,*numbers)==x['draw_hash_v2']==t[i]['draw_hash']
                and 0<int(x['open_time'])<=int(x['first_seen_at']),'draw proof')
            if i in ds:need(ds[i]==x,'draw revision')
        for i,x in s.items():
            if i in ss:frozen(ss[i],x)
            need(x['lane']==x['decision_action']=='SHADOW' and x['model_proven']=='0'
                and x['pre_draw_frozen']=='1' and x['reject_code']=='MODEL_NOT_PROVEN'
                and float(x['selected_hit_p'])==-1 and x['settled'] in ('0','1'),'shadow role')
            pos,*numbers=lib.action(x)
            need(1<=pos<=10 and len(set(numbers))==3 and all(1<=n<=10 for n in numbers),'K3')
            if x['settled']=='1':
                need(t[i]['status']=='COMPLETED' and int(x['hit_label'])==int(int(x['actual_number']) in numbers),'hit')
                if i in d:lib.verify_direct(x,d[i],t[i])
            else:need(x['hit_label']=='-1','pending')
        for i,x in c.items():
            if i in cs:need(cs[i]==x,'R82 revision')
            proof=json.loads(x['proof_json'])
            need(lib.action(x)==lib.action(s[i])==lib.action(proof)
                and int(s[i]['commit_at'])<int(x['frozen_at'])
                and (s[i]['settled']=='0' or int(x['frozen_at'])<int(s[i]['settled_at']))
                and lib.hash_of(x['proof_json'])==x['proof_hash'] and proof['target_issue']==i
                and not proof['original_calibration_proven'] and proof['original_calibration_support_n']==0
                and x['probability'] is None and x['status']=='MISSING'
                and x['reason']=='ORIGINAL_SELECTOR_ACTION_SCHEMA_BUNDLE_MISMATCH','R82 evidence')
        for i,x in p.items():
            if i in ps and x!=ps[i]:
                need(ps[i]['settled']=='0' and x['settled']=='1' and ps[i].keys()==x.keys() and all(
                    ps[i][k]==x[k] for k in x.keys()-{'settled','actual_number','hit','settlement_hash','label_hash'}),'train revision')
        for i,x in t.items():
            if i in ts:need(x['draw_hash']==ts[i]['draw_hash'],'task source')
        newdraw=len(d.keys()-ds.keys())
        ds.update(d);ss.update(s);ts.update(t);cs.update(c);ps.update(p)
        now={i for i in s if s[i]['settled']=='1'}
        left=previous-now
        if code=='173':halt=left
        settled=lambda ids:tally([ss[i] for i in ids])
        nowStats=settled(now)
        fresh=settled(now-seen)
        lost=settled(left)
        restored=settled((now-previous)&seen)
        for k in ('n','hits'):
            need(nowStats[k]==settled(previous)[k]+fresh[k]+restored[k]-lost[k],'stock flow')
        rows.append(dict(input=code,drawsAdded=newdraw,shadow=nowStats,labels=oos,newSettled=fresh,left=lost,
            returned=restored,R82=settled(c.keys()&now),R82unsettled=len(c.keys()-now),R82freshRows=len(c.keys()-champ),R82left=settled(champ-c.keys())))
        previous=now;seen|=now;champ=set(c)
    need(len({x['game_code'] for x in ss.values()})==1,'mixed games')
    order=sorted(ds);jumps=[lib.seq(x)-lib.seq(y) for x,y in zip(order[1:],order)]
    need(all(z>0 and int(ds[x]['open_time'])-int(ds[y]['open_time'])==z*60000
        for x,y,z in zip(order[1:],order,jumps)),'calendar')
    for i,x in ss.items():
        b=x['base_issue'];base=ds[b]
        need(x['history_max_issue']==b and lib.seq(i)==lib.seq(b)+1
            and int(base['open_time'])+60000==int(x['deadline_at'])
            and 0<int(base['first_seen_at'])<=int(x['request_at'])<=int(x['commit_at'])<int(x['deadline_at']),'base')
        if i in seen:lib.verify_direct(x,ds[i],ts[i])
        else:need(i not in ds and i not in ts,'pending in calendar')
    need(seen=={i for i in ds if ts[i]['status']=='COMPLETED'},'terminal')
    for i,x in ps.items():
        y=ds[i];mask=int(x['prediction_mask'])
        need(x['evidence_role']=='TRAIN_STREAM_V2' and mask.bit_count()==3 and 0<mask<1024,'stream role')
        if x['settled']=='1':
            need(x['actual_number']==y['n'+x['position']] and int(x['hit'])==((mask>>(int(x['actual_number'])-1))&1)
                and int(x['captured_at'])<int(y['open_time']) and x['settlement_hash']==ts[i]['settlement_hash']
                and lib.hash_of('R958_LABEL',i,x['candidate_id'],mask,x['position'],x['actual_number'],x['settlement_hash'],x['snapshot_hash'])==x['label_hash'],'train')
    need(sum(x['newSettled']['n'] for x in rows)==len(seen),'first settlements')
    prior=lib.summary([ss[i] for i in sorted(seen)])
    need(prior['n']==4295 and prior['hits']==1345 and len(ds)==13085,'snapshot drift')
    direct=tally([ss[i] for i in seen-halt])
    need(direct['n']==rows[-1]['labels']==4208 and direct['hits']==1324,'aggregate')
    need(all(i in seen and int(x['frozen_at'])<int(ss[i]['settled_at']) for i,x in cs.items()),'R82 completed')
    late={i for i,x in cs.items() if int(x['frozen_at'])>=int(ss[i]['deadline_at'])}
    i=min(seen);o=ss[i];draw=ds[i]
    bad=[(frozen,(o,dict(o,settled='0'))),(frozen,(dict(o,settled='0'),dict(o,position='99'))),
        (lib.verify_direct,(dict(o,commit_at=o['deadline_at']),draw,ts[i])),
        (lib.verify_direct,(o,dict(draw,**{'n'+o['position']:'11'}),ts[i])),
        (lib.verify_direct,(o,draw,dict(ts[i],draw_hash=''))),
        (lib.verify_direct,(dict(o,snapshot_hash=''),draw,ts[i])),
        (tally,([dict(o,settled='0')],))]
    for f,arg in bad:
        try:f(*arg)
        except ValueError:continue
        raise ValueError('counterexample accepted')
    return dict(scope='OVERLAPPING_RETAINED_REPORTS_NOT_INDEPENDENT_CONFIRMATION',reports=rows,errorsRejected=len(bad),
        draws=dict(unique=len(ds),gaps=sum(z!=1 for z in jumps),missingBetween=sum(z-1 for z in jumps),
            lastObservedTaskStates=Counter(ts[i]['status'] for i in ds)),
        shadow=dict(rawSettledRows=sum(x['shadow']['n'] for x in rows),uniqueSettled=prior,pending=len(ss)-len(seen),
            missingFromLast=settled(seen-previous),recent120=settled(sorted(seen)[-120:]),
            minusFirstExitAggregateOnly=direct,strictOosIndividualKeysProven=False,
            leadUnder5=settled({i for i in seen if int(ss[i]['deadline_at'])-int(ss[i]['commit_at'])<5000}),
            commitByBaseOpenPlus5Settled=settled({i for i in seen if int(ss[i]['commit_at'])<=int(ds[ss[i]['base_issue']]['open_time'])+5000})),
        R82=dict(duplicatesOfShadow=settled(cs),unbound=len(cs),lateVsShadowDeadline=settled(late)),
        train=dict(n=len(ps),resolved=sum(x['settled']=='1' for x in ps.values()),hits=sum(x['hit']=='1' for x in ps.values() if x['settled']=='1'),
            stillOpenWithDraw=sum(x['settled']=='0' for x in ps.values()),lateOpen=sum(x['settled']=='0' and int(x['captured_at'])>=int(ds[i]['open_time']) for i,x in ps.items())))
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('source','candidate','plan','field','originals'):p.add_argument('--'+k,type=Path,required=True)
    print(json.dumps(run(p.parse_args()),sort_keys=True,indent=2,allow_nan=False))
