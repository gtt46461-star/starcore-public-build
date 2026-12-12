"""Offline replay of 294's retained learner. Never publishes features, identifiers or outcomes."""
from pathlib import Path
import hashlib, json, argparse, subprocess, tempfile
from collections import Counter
def need(v, label):
    if not v: raise ValueError(label)
def digest(payload):
    return hashlib.sha256(payload.encode() if isinstance(payload,str) else payload).hexdigest()
SRC='app/src/main/java/com/ethk3/novaonepro'
def module(src,name):return (src/SRC/name).read_text()
def replay(src,pred,arts):
    text=module(src,'r952/CandidateCompilerR952.java')
    helper=text[text.index('    public static final class Model {'):text.index('    public static final class Program {')]+text[text.index('    public static int top3('):]
    java='''
import java.util.*;
import java.io.*;
class AppConfig {
 static int buildK3Mask(int x,int y,int z){return (1<<(x-1))|(1<<(y-1))|(1<<(z-1));}
 static int countK3MaskNumbers(int mask){return Integer.bitCount(mask);}
}
class V51ChecksumEngine {
 static String sha256(String x) {
  try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(x.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
  catch(Exception ex){throw new AssertionError(ex);}
 }
}
class Probe {
 enum ModelKind{MLP_D32_16_10}
 static class Modern {
  static final String PREFIX="UNSUPPORTED:"; int inputDimension,uniqueTrainN;
  String featureManifestHash,normalizerHash; ModelKind kind;
  static Modern parse(String payload){throw new AssertionError();}
  String payload(){throw new AssertionError();}
  double[] weights(){throw new AssertionError();}
  double[] probabilities(double[] x){throw new AssertionError();}
  double[] lossGradient(double[] x,int y){throw new AssertionError();}
 }
 public static void main(String[] args)throws Exception{
  BufferedReader r=new BufferedReader(new InputStreamReader(System.in));
  String l;
  while((l=r.readLine())!=null){
   String[] parts=l.split("\\\\t",-1);
   double[] vector=decode(parts[0],true);
   Model model=parts[1].isEmpty()?Model.initial():Model.parse(parts[1]);
   int mask=top3(model.probabilities(vector));
   if(parts[2].isEmpty()){
    System.out.println(model.hash()+" "+mask+" "+top3(Model.initial().probabilities(vector)));
   }else{
    Model expected=Model.parse(parts[2]);
    Model result=model.update(vector,Integer.parseInt(parts[3]));
    double[] a=expected.parameters(),b=result.parameters();
    int equal=0;double max=0;
    for(int j=0;j<a.length;j++){if(a[j]==b[j])equal++;max=Math.max(max,Math.abs(a[j]-b[j]));}
    System.out.println((expected.hash().equals(result.hash())?1:0)+" "+equal+" "+max);
   }
  }
 }
'''+helper
    used={a['payload_hash']:a for a in arts}
    versions={a['artifact_hash']:a for a in arts}
    frozen={r['target_issue']:r for r in pred}
    jobs=[]
    for r in pred:
        jobs.append('\t'.join((r['frozen_features'],used.get(r['model_hash'],{}).get('model_payload',''),'')))
    for a in arts:
        p=frozen[a['target_issue']]
        jobs.append('\t'.join((p['frozen_features'],versions.get(a['parent_hash'],{}).get('model_payload',''),a['model_payload'],p['actual_number'])))
    with tempfile.TemporaryDirectory() as tmp:
        path=Path(tmp)/'Probe.java';path.write_text(java)
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-proc:none',str(path)],check=True)
        rows=subprocess.check_output(['java','-cp',tmp,'Probe'],input='\n'.join(jobs)+'\n',text=True).splitlines()
    need(len(rows)==len(jobs),'missing replay rows')
    checked=changed=effect=positives=negatives=old=new=0
    for row,p in zip(rows,pred):
        model,k,initial=row.split()
        need(int(k)==int(p['prediction_mask']),'mask mismatch')
        checked+=int(p['model_hash']==model)
        changed+=int(k!=initial)
        if p['settled']=='1':
            left=int(bool(int(initial)&(1<<(int(p['actual_number'])-1))))
            right=int(bool(int(k)&(1<<(int(p['actual_number'])-1))))
            need(right==int(p['hit']),'hit mismatch')
            positives+=right>left;negatives+=left>right;old+=left;new+=right;effect+=k!=initial
    values=[row.split() for row in rows[len(pred):]]
    return dict(exactModelHashes=checked,masks=len(pred),masksChangedVsInitial=changed,settledChanged=effect,
                settledHitWithInitial=old,settledHitRecorded=new,missToHit=positives,hitToMiss=negatives,
                exactGradientPayloads=sum(int(v[0]) for v in values),
                exactlyEqualParameters=sum(int(v[1]) for v in values),
                stepsWithin1eMinus12=sum(float(v[2])<=1e-12 for v in values),parametersCompared=178*len(arts),
                allStepsWithin1eMinus12=all(float(v[2])<=1e-12 for v in values))
def unique(rows,key):
    index={r[key]:r for r in rows}
    need(len(index)==len(rows),'duplicate '+key)
    return index

def reconcile(src,scope,read):
    import sqlite3,re,copy
    conn=sqlite3.connect(':memory:')
    names=['research_training_protocol_v2','r967_frozen_evaluation_v2','v57_research_task_r967','research_training_feature_cursor_cp12','research_task_checkpoint_v2','research_development_receipt_v2','r952_artifact','r952_candidate_predraw','r952_research_outbox']
    for n in names:
        keys=next(x['columns'] for x in scope['recentEvidence'] if x['table']==n)
        need(all(re.fullmatch('[a-zA-Z0-9_]+',k) for k in keys),'bad column')
        cols=[k+' '+('INTEGER' if k in ['next_index','settled','train_n','validation_n','validation_pass','validation_sample_n','development_sample_n','numeric_updates'] else 'TEXT') for k in keys]
        conn.execute('CREATE TABLE '+n+' ('+','.join(cols)+')')
        conn.executemany('INSERT INTO '+n+' VALUES('+','.join('?' for k in keys)+')',[[r[k] for k in keys] for r in read(n)])
    ui=module(src,'ResearchPipelineStatusR76.java')
    def sql(start):
        q=ui[ui.index('db.rawQuery("SELECT '+start):]
        return ''.join(re.findall('"([^"]*)"',q[:q.index('",null)')+1] if start.startswith('p.candidate_id,p.model') else q[:q.index('",new String[]')+1]))
    view=list(conn.execute(sql('p.candidate_id,p.model_kind')))
    seen=Counter(x[5] for x in view)
    need(seen=={'FAILED_TERMINAL':5},'R76 source behavior')
    cand=unique(read('r952_candidate'),'candidate_id')
    task=unique(read('v57_research_task_r967'),'task_id')
    futures=unique(read('research_family_creation_cp12'),'candidate_id')
    actions=unique(read('research_action_v2'),'action_id')
    curs=unique(read('research_training_feature_cursor_cp12'),'task_id')
    protocols=unique(read('research_training_protocol_v2'),'candidate_id')
    rec=unique(read('research_training_recovery_r343'),'failed_task_id')
    need(len(unique(list(rec.values()),'successor_task_id'))==len(rec),'successor collision')
    reason=re.search(r'public static final String REASON="([^"]+)"',module(src,'r952/TrainingRecoveryR343.java'))[1]
    def follow(t,p,e):
        old=task[t];new=task[e['successor_task_id']];a=actions[e['action_id']]
        receipt=json.loads(e['receipt_json'])
        return (t==e['failed_task_id']==receipt['failedTask'] and old['status']=='FAILED_TERMINAL'
             and t!=new['task_id']==receipt['successorTask'] and old['target_issue']==p['registered_issue']<new['target_issue']
             and old['kind']==new['kind']=='TRAIN_CANDIDATE'
             and old['candidate_id']==p['candidate_id']==e['candidate_id']==new['candidate_id']==receipt['candidate']==a['child_id']
             and p['protocol_hash']==e['protocol_hash']==old['stream_seq']==new['stream_seq']==receipt['protocol']
             and old['input_hash']==p['input_hash']==e['input_hash']==new['input_hash']==receipt['input']
             and old['authority_ref']==e['action_id']==new['authority_ref']
             and old['last_error']==reason==receipt['oldError'] and digest(reason)==e['reason_hash']
             and receipt['ast']==p['ast_hash']==e['ast_hash']==cand[p['candidate_id']]['structural_hash']
             and receipt['oldCursor']==old['cursor'] and receipt['oldGeneration']==old['generation']
             and receipt['newStrategyCount']==receipt['futureCount']==receipt['featureRestart']==0 and receipt['realAuthority'] is False
             and digest(e['receipt_json'])==e['receipt_hash'] and a['last_error']=='R343_INFRA_RECOVERED:'+e['receipt_hash']
             and digest('R343_INFRA_RECOVERY|'+t+'|'+new['task_id'])==e['recovery_id'])
    active={};wrong=0
    for id,p in protocols.items():
        original,=[t['task_id'] for t in task.values() if t['kind']=='TRAIN_CANDIDATE' and t['candidate_id']==id and t['stream_seq']==p['protocol_hash'] and t['target_issue']==p['registered_issue']]
        f=futures[id];a=actions[f['action_id']]
        need(f['state']=='REGISTERED' and f['ast_hash']==p['ast_hash']==cand[id]['structural_hash'] and a['child_id']==id,'experiment binding')
        t=original
        if original in rec:
            e=rec[original]
            need(follow(original,p,e),'recovery inputs')
            for key in ('receipt_json','input_hash','reason_hash','recovery_id'):
                bad={**e,key:e[key]+' '}
                need(not follow(original,p,bad),key+' accepted');wrong+=1
            bad={**e,'successor_task_id':next(other['successor_task_id'] for k,other in rec.items() if k!=original)}
            need(not follow(original,p,bad),'foreign task accepted');wrong+=1
            t=e['successor_task_id']
        active[f['family']]=dict(status=task[t]['status'],candidate=cand[id]['state'],action=a['state'],
            originalProgress=int(curs[original]['next_index']) if original in curs else None,
            activeProgress=int(curs[t]['next_index']) if t in curs else None,
            recovered=(original!=t),hasActiveFeatureReceipt=t in curs)
    need(len(set(acts['action_id'] for acts in futures.values()))==len(futures)==len(actions),'family/action')
    for id,f in futures.items():
        if f['state']=='PROPOSED':
            need(id not in cand and actions[f['action_id']]['state']=='PROPOSED','unregistered proposal')
    q=sql('p.candidate_id,p.settled')
    wait=0;retired=0;missing=0
    for p in read('r952_candidate_predraw'):
        row,=conn.execute(q,(p['target_issue'],p['target_issue'])).fetchall()
        if row[2] is None:missing+=1
        elif not (row[4] and row[5]>0 and row[2]=='COMPLETED'):wait+=1;retired+=row[2]=='DEPENDENCY_RETIRED'
    conn.close()
    return dict(originalR76TaskStatuses=seen,activeByReceipt=Counter(t['status'] for t in active.values()),
        candidateJourneys=active,originalCursors=sum(t['originalProgress'] is not None for t in active.values()),
        effectiveCursors=sum(t['activeProgress'] is not None for t in active.values()),
        rejectedReceiptControls=wrong,unregisteredProposals=sorted(f['family'] for f in futures.values() if f['state']=='PROPOSED'),
        inputFiles=len(set(x['input_hash'] for x in protocols.values())),
        replayAllRetainedPredraw=dict(wouldShowWaiting=wait,retiredAmongWaiting=retired,missingDelivery=missing),
        exportedInputBoundaryRows=next((len(t['rows']) for t in scope['recentEvidence'] if t['table']=='research_action_input_boundary_cp12'),None),
        inventoriedBoundaryRows=next(t['rows'] for t in scope['tables'] if t['table']=='research_action_input_boundary_cp12'))

def lineage(pred,arts,read):
    need(len(set(x['candidate_id'] for x in pred+arts))==1,'mixed candidates')
    need(all(p['evidence_role']=='TRAIN_STREAM_V2' for p in pred),'role')
    need(all(a['training_kind']=='LEGACY_ONLINE' for a in arts),'source')
    c=unique(read('r952_candidate'),'candidate_id')[pred[0]['candidate_id']]
    need(c['ast'].startswith('AST1(') and all(p['structure_hash']==c['structural_hash'] for p in pred),'structure')
    predByTarget=unique(pred,'target_issue');out=unique(read('r952_research_outbox'),'delivery_hash')
    byHash=unique(arts,'payload_hash')
    parents=unique(arts,'artifact_hash')
    used=Counter();trainDiff=Counter();lag=Counter()
    for p in pred:
        target=p['target_issue'];n=0
        need(digest('R958_INPUT|'+p['frozen_features']+'|'+p['snapshot_hash'])==p['input_hash'],'feature')
        if p['model_hash'] in byHash:
            a=byHash[p['model_hash']]
            need(a['target_issue']<target and int(a['created_at'])<int(p['captured_at']),'noncausal')
            used[a['payload_hash']]+=1;n=int(a['numeric_updates'])
        freshest=max([int(b['numeric_updates']) for b in arts if b['target_issue']<target and int(b['created_at'])<int(p['captured_at'])]+[0])
        lag[freshest-n]+=1
        if p['settled']=='1':
            fields=['target_issue','candidate_id','prediction_mask','position','actual_number','settlement_hash','snapshot_hash']
            need(digest('R958_LABEL|'+'|'.join(p[k] for k in fields))==p['label_hash'],'label')
    for a in arts:
        p=predByTarget[a['target_issue']];event=out[a['delivery_hash']]
        need(event['state']=='COMPLETED' and all(event[k]==p[k] for k in ('candidate_id','target_issue','label_hash','settlement_hash')) and event['model_input_hash']==p['input_hash'],'delivery')
        need(digest(a['model_payload'])==a['payload_hash'] and digest('R958_ARTIFACT|'+'|'.join(a[k] for k in ['candidate_id','parent_hash','target_issue','delivery_hash','payload_hash']))==a['artifact_hash'],'artifact')
        parent=int(parents[a['parent_hash']]['numeric_updates']) if a['parent_hash'] else 0
        need(parent+1==int(a['numeric_updates']),'noncontiguous')
        trainingVersion=int(byHash.get(p['model_hash'],{}).get('numeric_updates',0))
        trainDiff[parent-trainingVersion]+=1
    recent={x['target_issue'] for x in pred}&set(sorted(r['issue'] for r in read('draws'))[-3:])
    unresolved=[p for p in pred if p['settled']=='0']
    tasks=unique(read('v57_settlement_task_r36'),'target_issue')
    pending=[x for x in unresolved if not x['proof_error']]
    return dict(candidates=1,legacyNumericUpdates=len(arts),trainLabels=int(c['future_n']),sealedEvaluations=len(read('r967_frozen_evaluation_v2')),
        captureReferencesToPriorPayload=sum(used.values()),distinctPayloadsRecaptured=len(used),
        payloadsWithoutRetainedRecapture=len(arts)-len(used),captureVersionLag=dict(sorted(lag.items())),
        trainingParentMinusCapturedVersion=dict(sorted(trainDiff.items())),inLatestThree=len(recent),
        unresolvedOnCompletedIssue=sum(tasks[p['target_issue']]['status']=='COMPLETED' for p in unresolved),
        withoutProofError=len(pending),pendingWithCleanDraw=sum(any(r['issue']==p['target_issue'] and r['dirty']=='0' and int(r['open_time'])>int(p['captured_at']) for r in read('draws')) for p in pending))


def main(a):
    p=a.field/'DIAGNOSTIC_SCOPE.json'
    need(digest(p.read_bytes())=='250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa','expected 294 only')
    scope=json.loads(p.read_bytes())
    evidence={e['table']:e for e in scope['recentEvidence']}
    def read(name):
        t=evidence[name]
        need(t['complete'] and t['totalRows']==len(t['rows']),name)
        return t['rows']
    preds=read('r952_candidate_predraw');arts=read('r952_artifact')
    result=replay(a.source,preds,arts)
    paths=['r952/CandidateCompilerR952.java','r952/ResearchDirectorR952.java','r952/CandidateSandboxR952.java','ResearchPipelineStatusR76.java','r952/TrainingRecoveryR343.java']
    hashes={k:digest(module(a.source,k)) for k in paths}
    need(all(digest(module(a.candidate,k))==h for k,h in hashes.items()),'candidate changed, re-evaluate')
    return dict(scope='294_CASE_RETAINED_DEVELOPMENT_ONLY',numeric=result,links=lineage(preds,arts,read),
                status=reconcile(a.source,scope,read),identicalSources=hashes)
if __name__=='__main__':
    cli=argparse.ArgumentParser()
    for i in ['field','source','candidate']:cli.add_argument('--'+i,type=Path,required=True)
    print(json.dumps(main(cli.parse_args()),indent=2,sort_keys=True))
