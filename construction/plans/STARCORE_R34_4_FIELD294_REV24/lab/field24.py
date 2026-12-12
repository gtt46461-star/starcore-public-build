"""Pinned original ZIP -> summaries. Do not export raw phone data."""
from pathlib import Path as P
import zipfile,json,hashlib,io,re,collections,sys
ROOT=P(__file__).resolve().parents[1]
PRE=ROOT.with_name(ROOT.name[:-2]+'23')
REPORT='48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264'
def need(ok,why):
    if not ok:raise ValueError(why)
def sha(data):return hashlib.sha256(data).hexdigest()
def h(*parts):return sha('|'.join(map(str,parts)).encode())
def index(rows,*keys):
    out={}
    for x in rows:
        k=tuple(x[f] for f in keys) if len(keys)>1 else x[keys[0]]
        need(k not in out,'duplicate '+str(keys));out[k]=x
    return out
def count(rows,k):return dict(collections.Counter(x[k] for x in rows))
def read(original):
    buf=P(original).read_bytes();need(sha(buf)==REPORT,'outer report')
    with zipfile.ZipFile(io.BytesIO(buf))as z:
        n,=[x for x in z.namelist()if x.endswith('/STARCORE_FULL_REPORT.zip')]
        buf=z.read(n)
    with zipfile.ZipFile(io.BytesIO(buf))as z:
        j=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
        cohort=json.loads(z.read('runtime-opportunity-cohort.json'))
        summary=json.loads(z.read('runtime-observation.json'))
        def member(k):
            b=z.read('runtime-observation-'+k+'.txt')
            need(summary[k]=='FULL_OBSERVATION_MEMBER:'+k+'|bytes='+str(len(b))+'|sha256='+sha(b),'identity '+k)
            return b.decode()
        beat=member('heartbeatSummary');fps=json.loads(member('fetchCadenceR31'))
        bg=json.loads(member('backgroundRuntimeCapabilityR31'))
        fps['observerScope']=json.loads(summary['r341BusinessScope'])
    ev=index(j['recentEvidence'],'table');sizes={x['table']:x['rows'] for x in j['tables']}
    def rows(k):
        a=ev[k];need(a['complete'] is True and int(a['totalRows'])==int(sizes[k])==len(a['rows']),'partial '+k)
        return a['rows']
    return cohort,beat,fps,bg,rows,sizes
def current(c,beat,f,bg,rows):
    scope=c['scope']
    need(scope['sourceCommit']=='8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78','release')
    need(all(scope[k]==f['observerScope'][k] for k in ('sourceCommit','releaseId','databaseIdentity','bootId')),'process scope')
    slots=f['targetSlots'];wakes=f['wakes'];miss=f['missed_tick']
    need(slots==wakes+miss and miss==sum(f['missedByReason'].values()) and wakes==sum(f['roundOutcomes'].values()),'slot census')
    ar=c['rows'];index(ar,'target')
    obs=[x for x in ar if x['drawAt']!=None]
    req=[x for x in ar if x['request']=='OBSERVED']
    done=[x for x in obs if x['canonicalAt']!=None]
    need(len(obs)==c['drawnEligibleTargets']and len(done)==c['drawnWithPredrawCanonical']and len(req)==c['requestedTargets'],'reported target counts')
    need(all((x['request']=='OBSERVED')==(x['analysisRequestR342']is not None) for x in ar),'request receipts')
    need(all(x['drawAt'] is None or x['analysisRequestR342']['deadline_at']==x['drawAt'] for x in req),'actual deadline versus target open')
    st=index(rows('v57_settlement_task_r36'),'target_issue')
    status=collections.Counter(st[x['target']]['status'] if x['target']in st else 'NO_ROW'for x in obs)
    need('R366_DURABLE_CLAIM_ERROR' in beat and 'operation=R366_ANALYSIS_CLAIM|category=TEMP_TIMEOUT|phase=WAIT|commitOutcome=ROLLED_BACK' in beat,'observed typed refusal')
    need('truth=RUNNING' in beat and 'business=ANALYSIS_FAILED' in beat,'business scope')
    return dict(scope='294_BOUNDED_SQL_PLUS_SEPARATE_PROCESS_SAMPLE',sameProcessEpoch=scope['processEpoch']==f['observerScope']['processEpoch'],sampleGapMs=int(scope['sampleWallAt'])-int(f['observerScope']['sampleWallAt']),rows=len(ar),drawStates=count(ar,'drawState'),drawnRequests=count(obs,'request'),
      stateWhenDrawn=count([x['analysisRequestR342']for x in req if x['drawAt']is not None],'status'),
      requestAttempts=sum(x['analysisRequestR342']['attempts'] for x in req),drawnWithCanonical=len(done),
      joinByTargetOnly=dict(status),slots=slots,wakes=wakes,missed=miss,missedByReason=f['missedByReason'],rounds=f['durableRoundCountsR344'],
      refusal='R366_ANALYSIS_CLAIM/TEMP_TIMEOUT/WAIT/ROLLED_BACK',heartbeat='RUNNING',business='ANALYSIS_FAILED',
      observation=bg['status'])
def shadow(rows):
    st=index(rows('v57_settlement_task_r36'),'target_issue');D=index(rows('draws'),'issue')
    O=rows('v57_shadow_observation_r35');index(O,'target_issue')
    S=[o for o in O if o['settled']=='1'];hits=hot=margin=early=0
    need(all(o['decision_action']=='SHADOW'and o['lane']=='SHADOW'and o['pre_draw_frozen']=='1' for o in O),'shadow identity')
    for x in S:
        k=x['target_issue'];t=st[k]
        need(t['status']=='COMPLETED'and h('R36_SETTLEMENT',t['draw_hash'],x['settlement_hash'],'','COMPLETED')==t['settlement_hash'],'terminal composition')
        nums=[int(x[f])for f in ('n1','n2','n3')]
        y=int(x['actual_number']);v=int(x['hit_label'])
        need(1<=y<=10 and len(set(nums))==3 and min(nums)>=1 and max(nums)<=10 and v==int(y in nums),'k3')
        hits+=v
        if k not in D:continue
        d=D[k];z=[d['n'+str(i)] for i in range(1,11)]
        need(d['dirty']=='0' and h('R815_DRAW_V2',k,*z)==t['draw_hash'] and d['n'+x['position']]==x['actual_number'],'draw identity')
        stamp=h('R36_OOS_PROVENANCE',x['record_hash'],x['snapshot_hash'],x['action_space_hash'],x['history_hash'],t['draw_hash'],d['first_seen_at'])
        need(h(stamp,y,v)==x['settlement_hash'],'label hash')
        lead=int(d['open_time'])-int(x['commit_at'])
        hot+=1;margin+=lead>=5000;early+=lead<=0
    return dict(scope='RETAINED_CROSS_VERSION_ONLY',total=len(O),settled=len(S),unsettled=len(O)-len(S),hits=hits,
      settledVersions=len(count(S,'runtime_version')),compositeLinked=len(S),hotReverified=hot,hotLeadGe5s=margin,
      hotLeadBelow5s=hot-margin,hotAtOrAfterOpen=early,missingHot=len(S)-hot,refusals=count(O,'reject_code'))
def post(rows):
    P=rows('r952_candidate_predraw');T=index(rows('v57_settlement_task_r36'),'target_issue')
    snap=index(rows('r952_matrix_snapshot'),'target_issue');side=index(rows('r952_matrix_feedback'),'target_issue')
    D=index(rows('draws'),'issue');outbox=rows('r952_research_outbox')
    O=index(outbox,'target_issue','candidate_id');A=index(rows('r952_artifact'),'delivery_hash')
    F=index(rows('r952_candidate_funnel'),'target_issue','candidate_id','stage')
    ev=rows('r952_runtime_event')
    for x in ev:
        ident=(x['target_issue'],x['entity_id'],x['event_type'])
        need(F[ident]['stage_hash']==x['payload_hash'] and h('R952_EVENT',ident[2],ident[0],ident[1],x['payload_hash'])==x['event_hash'],'funnel')
    r=rows('v57_research_task_r967');jobs=index([x for x in r if x['kind']=='POST_TRAIN'],'authority_ref')
    rejected=[];waiting=[];linked=0;retired=0;seen=set()
    for p in P:
        k=p['target_issue'];c=p['candidate_id'];key=(k,c)
        need(p['evidence_role']=='TRAIN_STREAM_V2'and T[k]['status']=='COMPLETED' and (k,c,'FROZEN')in F,'frozen')
        m=int(p['prediction_mask']);need(m.bit_count()==3,'K3')
        if p['settled']=='0':
            need(key not in O and k not in side,'partial label')
            if p['proof_error']:
                why=F[k,c,'PROOF_REJECTED']['reason']
                got=re.fullmatch(r'captured=(\d+)\|draw=(\d+)\|mask=(\d+)',why)
                need(got and got[1]==p['captured_at'] and int(got[3])==m and p['proof_error']=='R958_STRICT_FUTURE_PROOF_REJECTED','rejection')
                rejected.append(int(got[1])-int(got[2]))
            else:
                d=D[k];need(d['dirty']=='0','waiting truth');waiting.append(int(d['open_time'])-int(p['captured_at']))
            continue
        s=T[k]['settlement_hash'];o=O[key]
        label=h('R958_LABEL',k,c,m,p['position'],p['actual_number'],s,p['snapshot_hash'])
        need(o['settlement_hash']==s==p['settlement_hash']==side[k]['settlement_hash'] and
             p['input_hash']==o['model_input_hash'] and p['snapshot_hash']==snap[k]['payload_hash']==F[k,c,'FROZEN']['stage_hash'] and h('R958_INPUT',p['frozen_features'],p['snapshot_hash'])==p['input_hash'] and snap[k]['snapshot_hash']==side[k]['snapshot_hash']==h('MATRIX1',k,snap[k]['feature_hash'],p['snapshot_hash']) and
             label==o['label_hash']==p['label_hash']==F[k,c,'STRICT_FUTURE']['stage_hash'],'train label')
        need(side[k]['actual_numbers'].split(',')[int(p['position'])-1]==p['actual_number'],'matrix truth')
        delivery=h('TRAIN',k,c,s,label);need(o['delivery_hash']==delivery and delivery not in seen,'delivery');seen.add(delivery)
        if o['state']=='DEPENDENCY_RETIRED':
            need(o['last_error'].startswith('R969_PRIOR_NUMERIC_RULE_RETIRED') and delivery not in A,'retired dependency')
            retired+=1;continue
        a=A[delivery]
        need(o['state']=='COMPLETED' and a['candidate_id']==c and a['target_issue']==k and jobs[delivery]['status']=='COMPLETED','delivery -> artifact')
        need(a['training_kind']=='LEGACY_ONLINE' and not a['development_receipt_hash'] and h(a['model_payload'])==a['payload_hash'] and
             h('R958_ARTIFACT',c,a['parent_hash'],k,delivery,a['payload_hash'])==a['artifact_hash']==F[k,c,'TRAINED_NUMERIC']['stage_hash'],'numeric')
        linked+=1
    need(len(A)==len(jobs)==linked and len(seen)==len(O)==len(side),'coverage')
    stream=sorted(A.values(),key=lambda a:int(a['numeric_updates']))
    need(len(count(stream,'candidate_id'))==1 and all(int(x['numeric_updates'])==i+1 and x['parent_hash']==(''if not i else stream[i-1]['artifact_hash'])for i,x in enumerate(stream)),'parent')
    cursor,=rows('r952_learning_cursor')
    need(cursor['artifact_hash']==stream[-1]['artifact_hash'] and cursor['last_delivery_hash']==stream[-1]['delivery_hash'],'cursor')
    return dict(scope='RETAINED_TRAINING_STREAM_ONLY',frozen=len(P),trainLabels=len(O),rejectedCaptureAfterOpenMs=rejected,
     pendingCaptureLeadMs=waiting,retired=retired,legacyArtifacts=linked,linkedCursor=True,distinctLearners=len(count(stream,'candidate_id')),
     developmentReceipts=sum(bool(x['development_receipt_hash'])for x in stream),stageRows=count(list(F.values()),'stage'),
     trainingTaskStates=count([x for x in r if x['kind']=='TRAIN_CANDIDATE'],'status'),mayCreateReal=count(rows('r952_candidate'),'may_create_real'))
def run(report):
    c,s,f,b,rows,sizes=read(report)
    return dict(current=current(c,s,f,b,rows),shadow=shadow(rows),post=post(rows))
if __name__=='__main__':print(json.dumps(run(sys.argv[1]),sort_keys=True,indent=2))
