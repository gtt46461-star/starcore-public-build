"""294 fault archive + training recovery cross-check. Only public aggregates are printed."""
import argparse, json, sqlite3, tempfile, subprocess, re
from pathlib import Path
from hashlib import sha256
from collections import Counter
FILES={
'source-manifest.json':'8e7b93e4b7fd069644b76df8e6be639279ea27e2aa494b47e336b22e18c1a28d',
'FILE_STATE.jsonl':'560e59b6805482d49c72e2d0ebab174c08342edbe8ae640388c6d388c36323dc',
'DIAGNOSTIC_SCOPE.json':'250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa',
'STORAGE_CENSUS.txt':'bef29ac153e8c0ae19d27df5b8a6e10fab7247e0c1210f3c04f64aea506ebcb1',
'r335-fault-originals.jsonl':'3190df506c9f5d47089d7da3128bc0e541c65f50f2f465aa433833871950ab8b',
'snapshot-pin-r344.json':'85230ec681b0a2819e7bf9a8323d4d754bc21ecc29d2ba9c285ea94ee381609a'}
SOURCES='r952/TrainingRecoveryR343 strategyv2/WriterHoldFaultsR31 DatabaseCoordinator ReportAttachmentClosureCP12 RuntimeFaultOriginalStoreR335 ResearchTaskQueueR967 r952/ResearchTrainingHookRegistryR952 r952/TrainingInfrastructurePolicyR343 strategyv2/FailureDispositionR31'.split()
def require(ok,msg):
    if not ok: raise ValueError(msg)
def sha(s):return sha256(s.encode() if isinstance(s,str) else s).hexdigest()
def cut(s,a,b):
    i=s.index(a)
    return s[i:s.index(b,i)]
def jprobe(java):
    d=java['DatabaseCoordinator']
    w=java['WriterHoldFaultsR31']
    hook=java['ResearchTrainingHookRegistryR952']
    require('PENDING.size() + admitting + DurableSpool.pending' in w and 'pending+admitting < 24' in w,'backlog predicate or display changed')
    require('wait?com.ethk3.novaonepro.ResearchTaskQueueR967.waitInputCP12(db,lease,reason,delay)' in hook,'routing changed')
    code='''import com.ethk3.novaonepro.r952.TrainingInfrastructurePolicyR343;
class Host {
 static class DurableSpool {static int pending;}
 static int admitting;
 static java.util.ArrayList<Integer> PENDING=new java.util.ArrayList<>();
'''+cut(w,'public static final int RESEARCH_BACKPRESSURE_AT',';')+';\n'+cut(w,'public static synchronized boolean deferResearch()','\n    }')+'''
    }
'''+cut(d,'public enum CommitOutcome','}')+'}\n'+cut(d,'public static final class WriteRejectedR31','public static final class CommitIdentityR31')+cut(d,'private static String safe(String s)','private static String safeError')+'''
 static RuntimeException failure(String category,String phase,CommitOutcome outcome,Throwable child){
  return new WriteRejectedR31(category,"CP12_TRAIN_FEATURE_PAGE",phase,outcome,child);
 }
 static void check(RuntimeException exception){
    final String reason=TrainingInfrastructurePolicyR343.reason(exception);
'''+cut(hook,'final boolean wait=!', 'Boolean recorded=com.ethk3')+'''
    System.out.println(reason+"|"+wait+"|"+delay);
 }
 public static void main(String[] args){
   for(int n:new int[]{0,23,24,73}){DurableSpool.pending=n;System.out.println(deferResearch());}
   for(CommitOutcome o:CommitOutcome.values()){
    RuntimeException child=failure("RESOURCE_QUEUE","ADMISSION",o,null);
    check(child);
    check(failure("DEPENDENCY","WAIT",CommitOutcome.ROLLED_BACK,child));
   }
 }
}'''
    with tempfile.TemporaryDirectory() as tmp:
        paths=[]
        for n,s in [('Host',code)]+[(name,java[name]) for name in ['TrainingInfrastructurePolicyR343','FailureDispositionR31']]:
            p=Path(tmp)/(n+'.java');p.write_text(s,encoding='utf-8');paths.append(str(p))
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-encoding','UTF-8','-d',tmp,*paths],check=True)
        v=subprocess.check_output(['java','-cp',tmp,'Host'],text=True).splitlines()
    require(v[:4]==['false','false','true','true'],'spool backpressure')
    outcomes=['ROLLED_BACK','COMMITTED','COMMITTED_DIAGNOSTIC_FAILED','UNKNOWN']
    typed={k:v[i*2+4] for i,k in enumerate(outcomes)}
    nested={k:v[i*2+5] for i,k in enumerate(outcomes)}
    require(typed['UNKNOWN']=='INFRA_COMMIT_RESOLUTION_REQUIRED|true|1000' and typed['COMMITTED']=='INFRA_COMMITTED_ACK_RECOVERY|true|1000','typed')
    require(set(nested.values())=={'INFRA_DEPENDENCY|true|1000'},'nested outcome classification changed')
    return dict(spooledOnlyDeferred={str(k):v[i]=='true' for i,k in enumerate([0,23,24,73])},typed=typed,outerRolledBackInner=nested)

def train(t,src,files,hist,probe):
    reg=src['TrainingRecoveryR343']
    task='v57_research_task_r967';recover='research_training_recovery_r343'
    known=[json.loads('['+r+']') for r in re.findall(r'\{("[a-f0-9]{64}","CP12-FAMILY-[^}]+)\}',reg)]
    reason=re.search('String REASON="([^"]+)"',reg).group(1)
    db=sqlite3.connect(':memory:')
    for table in [task,recover,'r952_candidate','r952_artifact','research_action_v2','research_training_protocol_v2','research_training_input_v2','r952_learning_cursor','research_training_feature_cursor_cp12']:
        metadata=t[table]
        rows=metadata['rows']
        require(metadata['complete'] and len(rows)==metadata['totalRows']==metadata['exportedRows'],table)
        cols=list(rows[0])
        require(all(re.fullmatch('[a-z_0-9]+',x) for x in cols),table)
        numeric={'available_at','generation','future_n','may_create_real','updated_at','lease_until'}
        db.execute('CREATE TABLE '+table+'('+','.join(c+(' INTEGER' if c in numeric else ' TEXT') for c in cols)+')')
        db.executemany('INSERT INTO '+table+' VALUES('+','.join('?'*len(cols))+')',[[x[c] for c in cols] for x in rows])
    q=src['ResearchTaskQueueR967']
    for line in q.splitlines():
        if 'CREATE INDEX IF NOT EXISTS idx_r975_task_' in line:
            db.execute(line.split('"',1)[1].rsplit('"',1)[0].replace('"+TABLE+"',task))
    rp=cut(q,'static String readyPredicate()','public static boolean hasReady')
    pred=''.join(re.findall(r'"([^"]*)"',re.sub(r'"\s*\+TABLE\s*\+\s*"',task,rp).replace('"+com.ethk3.novaonepro.r952.TrainingRecoveryR343.TABLE+"',recover)))
    sql='SELECT task_id FROM '+task+' t WHERE '+pred
    ready=lambda now:{x[0] for x in db.execute(sql,('TRAIN_CANDIDATE',now,'synthetic'))}
    alljobs={r['task_id']:r for r in t[task]['rows'] if r['kind']=='TRAIN_CANDIDATE'}
    original={r['task_id']:r for r in alljobs.values() if r['status']=='FAILED_TERMINAL'}
    receipts=t[recover]['rows'];children={r['successor_task_id'] for r in receipts}
    require(len(known)==len(original)==5 and len(receipts)==2 and children.isdisjoint(original),'cohort')
    for key in known:
        o=original[key[0]]
        require(key==[o[k] for k in ['task_id','candidate_id','stream_seq','input_hash','authority_ref']] and o['last_error']==reason,'legacy identity')
    for r in receipts:
        require(sha(r['receipt_json'])==r['receipt_hash'] and sha(reason)==r['reason_hash'],'receipt hash')
        o=original[r['failed_task_id']];n=alljobs[r['successor_task_id']]
        c=json.loads(r['receipt_json'])
        require(c['failedTask']==o['task_id'] and c['successorTask']==n['task_id'] and c['oldError']==reason and c['featureRestart']==c['newStrategyCount']==c['futureCount']==0 and c['realAuthority'] is False,'recovery semantics')
        for a,b in [('candidate_id','candidate_id'),('input_hash','input_hash'),('protocol_hash','stream_seq'),('action_id','authority_ref')]:
            require(r[a]==o[b]==n[b],a)
    query=next(s for s in reg.splitlines() if 'SELECT t.task_id,t.candidate_id,t.stream_seq,t.input_hash' in s)
    query=query.split('db.rawQuery("',1)[1].split('",new String[]')[0].replace('"+TABLE+"',recover)
    matched=[]
    for k in known:
        row=db.execute(query,(k[0],)).fetchall()
        if row:
            require(len(row)==1 and row[0][10:13]==('QUARANTINED','REJECTED',reason),'remaining recovery')
            matched.append(k[0])
    require(len(matched)==3,'recoverable metadata')
    ins=t['research_training_input_v2']['rows']
    require(len(ins)==4 and all(files['files/research-input-v2/'+i['relative_path']]['bytes']==int(i['byte_count']) for i in ins),'input metadata')
    before=max(int(r['updated_at']) for r in original.values())
    require(hist['observationWallMs']>before,'different intervals')
    observation=max(int(x['updated_at']) for x in t[task]['rows'])
    require(ready(observation)==children,'both successors eligible at task cutoff')
    db.execute('SAVEPOINT removed')
    db.execute('DELETE FROM '+recover)
    without=len(ready(observation))
    db.execute('ROLLBACK TO removed')
    # Compare a synthetic wait reason on ONE successor, isolating the predicate only.
    left=sorted(children)[0];counts={}
    for outcome,typed in probe['typed'].items():
        text,wait,ms=typed.split('|')
        require(wait=='true','wait')
        db.execute("UPDATE "+task+" SET status='WAIT_INPUT', available_at=?,last_error=? WHERE task_id=?",(observation+int(ms),text,left))
        counts[outcome]=[left in ready(observation+delta) for delta in (999,1000)]
    require(all(x==[False,True] for x in counts.values()),'ready elapsed')
    return dict(originalFailed=len(original),typedRecoveryIds=len(known),matchingReceipts=len(receipts),remainingMetadataEligible=len(matched),
                registeredInputsWithMatchingLength=len(ins),successorFeatureCursors=sum(x['task_id'] in children for x in t['research_training_feature_cursor_cp12']['rows']),
                readyAtLatestTaskUpdate=len(children),readyWithoutReceipts=without,writerSampleAfterFinalFailureMs=hist['observationWallMs']-before,
                simulatedSuccessorEligibleAt999Then1000ms=counts)

def main(a):
    for f,expected in FILES.items():
        require(sha((a.field/f).read_bytes())==expected,'input mismatch '+f)
    def source(path):
        return {f.split('/')[-1]:(path/'app/src/main/java/com/ethk3/novaonepro'/(f+'.java')).read_text() for f in SOURCES}
    src=source(a.source)
    require(src==source(a.candidate),'source drift: re-audit writer contract')
    load=lambda n: json.loads((a.field/n).read_bytes())
    lines=lambda n:[json.loads(l) for l in (a.field/n).read_bytes().splitlines()]
    manifest=load('source-manifest.json'); scope=load('DIAGNOSTIC_SCOPE.json')
    main=manifest['mainWriterFaultsR342']
    pin=load('snapshot-pin-r344.json')
    require(sha(pin['original'])==pin['sha256'],'pin')
    require(manifest['snapshotSha256']==scope['snapshotSha256']==main['snapshotSha256']==json.loads(pin['original'])['snapshotSha256'],'snapshot')
    require(sha(main['historicalOriginalJson'])==main['historicalOriginalSha256'],'sample')
    hist=json.loads(main['historicalOriginalJson'])
    require(main['reason']=='WRITER_SAMPLE_EXPIRED_BEFORE_SNAPSHOT' and main['observationState']=='UNKNOWN','expired')
    require(hist['pendingMemory']==hist['admitting']==hist['oldestPendingAgeMs']==0 and hist['spooledOriginals']==73 and hist['researchDeferred'],'historical queue')
    require(hist['lastDrainCommitOutcome']=='COMMITTED' and 'commitOutcome=ROLLED_BACK' in hist['lastDrainFailure'] and hist['readBackRows']==0,'outcome scopes')
    raw=lines('FILE_STATE.jsonl'); files={v['path']:v for v in raw if 'path' in v}
    require(raw[-1]['enumerationComplete'] and raw[-1]['unreadable']==0,'manifest incomplete')
    spool=[int(p.split('/')[-1].split('-')[0]) for p in files if p.startswith('no_backup/r344-writer-fault-spool/') and p.endswith('.evt')]
    require(len(spool)==73,'spool')
    evidence=manifest['faultOriginalsR335'];bg=evidence['backgroundAuditR342']
    originals=lines('r335-fault-originals.jsonl')
    expected={'files/'+o['relativePath'] for o in originals}
    allfiles={p for p in files if p.startswith('files/r335-fault-originals/') and p.endswith('.row')}
    require(not expected-allfiles and all(files['files/'+o['relativePath']]['bytes']==o['bytes'] and not o['bodyIncluded'] for o in originals),'metadata coverage')
    require('checked+length>8*MiB' in src['ReportAttachmentClosureCP12'] and 'ORDER BY o.event_id LIMIT 128' in src['ReportAttachmentClosureCP12'] and 'ORDER BY event_id LIMIT 4' in src['RuntimeFaultOriginalStoreR335'],'ordering')
    ids=[r['eventId'] for r in originals]
    require(ids==sorted(set(ids)),'order')
    rank=ids.index(bg['afterEventId'])+1
    require(originals[rank-1]['originalSha256']==bg['lastVerifiedSha256'],'cursor hash')
    n=evidence['hashAndReceiptVerified']
    require(all(x['availability'].startswith('EXACT_ORIGINAL') for x in originals[:n]) and all(x['availability']=='PRESENT_NOT_HASHED_COMPACT_BYTE_BUDGET' for x in originals[n:]),'coverage')
    used=sum(x['bytes'] for x in originals[:n])
    require(used<=8*1024*1024<used+min(x['bytes'] for x in originals[n:]),'budget')
    require(bg['indexChanged'] and rank<=n and bg['unavailable']==0,'background scope')
    current=manifest['snapshotBytes']
    snaps=[v['bytes'] for p,v in files.items() if p.startswith('files/r981_reports/') and p.endswith('/snapshot.db')]
    census=(a.field/'STORAGE_CENSUS.txt').read_text().splitlines()[0]
    parts=dict(v.split('=',1) for v in census.split('|') if '=' in v)
    require(current+sum(snaps)==int(parts['detail.REPORT_OR_RETENTION_SNAPSHOT']),'snapshot bytes')
    probe=jprobe(src)
    tables={x['table']:x for x in scope['recentEvidence']}
    task=train(tables,src,files,hist,probe)
    return dict(scope='294 handed-off aggregates, source and host probes; no device or binary body verification',unchangedRelevantSources=len(src),
        queue=dict(historical=main['reason'],diskCount=hist['spooledOriginals'],memoryCount=hist['pendingMemory'],listedEvents=len(spool),
            observedAgeFieldMs=hist['oldestPendingAgeMs'],wallDifferenceToEarliestListedEventMs=hist['observationWallMs']-min(spool),
            attemptCount=hist['drainAttempts'],failureCount=hist['drainFailures'],readBack=hist['readBackRows'],lastSuccessfulOutcome=hist['lastDrainCommitOutcome'],
            failedPhase=hist['lastDrainFailurePhase'],failedOutcome='ROLLED_BACK',failedCategory=hist['lastDrainFailureCategory']),
        storage=dict(totalRegular=int(parts['total']),previousSnapshots=len(snaps),previousSnapshotBytes=sum(snaps),currentSnapshotBytes=current,totalSnapshotBytes=sum(snaps)+current),
        faultIndex=dict(compactVerified=n,compactBytes=used,unverified=len(ids)-n,total=len(ids),archiveAuditVerified=bg['verified'],lastCursorRank=rank,
            rankMinusVerified=rank-bg['verified'],auditLatestDenominator=bg['pending']+bg['verified'],additionalDistinctProven=0,
            unlinkedFiles=len(allfiles-expected),unlinkedBytes=sum(files[p]['bytes'] for p in allfiles-expected)),
        recovery=task,java=probe)
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for n in ('field','source','candidate'):p.add_argument('--'+n,type=Path,required=True)
    print(json.dumps(main(p.parse_args()),sort_keys=True,indent=2))
