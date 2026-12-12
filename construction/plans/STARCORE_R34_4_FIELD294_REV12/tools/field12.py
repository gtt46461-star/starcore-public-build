"""Read the 294 archive locally, export deidentified durations, and run two isolated 296 role selectors."""
import csv, gzip, hashlib, io, json, re, sqlite3, subprocess, sys, tempfile, zipfile
from pathlib import Path
from collections import Counter
from datetime import date
def require(test,msg):
    if not test:raise ValueError(msg)
def phone(report):
    data=report.read_bytes()
    require(hashlib.sha256(data).hexdigest()=='48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264','294 report identity')
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        inner=z.read(next(n for n in z.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')))
    with zipfile.ZipFile(io.BytesIO(inner)) as z:
        f=json.loads(z.read('runtime-observation-fetchCadenceR31.txt'))
        c=json.loads(z.read('runtime-opportunity-cohort.json'))
    rows=f['recentRoundClocks']
    require([x['wakeSequence'] for x in rows]==list(range(1,24)),'round sequence')
    require(len({(x['process'],x['boot'],x['generation'],x['sourceCommit']) for x in rows})==1,'clock scope')
    series=[]; out=[]; groups={}
    for x in rows:
        attempts=x['httpAttempts'];attempt=attempts[0]
        require(x['httpAttemptsOmitted']==0 and x['http429Count']==0,'incomplete attempts')
        s=dict(seq=x['wakeSequence'],duration=x['finishedMono']-x['wakeMono'],outcome=x['outcome'],codes=[a['httpCode'] for a in attempts])
        if len(attempts)==1:
            require(attempt['requestId']==x['requestId'] and x['httpBodyCompleteMono']==attempt['bodyCompleteMono'],'clock trace')
            s.update(wake_to_body=x['httpBodyCompleteMono']-x['wakeMono'],body_to_bound=x['decodedMono']-x['httpBodyCompleteMono'],
                bound_to_write=x['writeSubmittedMono']-x['decodedMono'],write_to_end=x['finishedMono']-x['writeSubmittedMono'])
            require(sum(s[q] for q in ('wake_to_body','body_to_bound','bound_to_write','write_to_end'))==s['duration'],'durations')
            if x['outcome']=='FETCH_ROUND_FAILED':
                require(x['failureStage']=='INGEST_AND_DURABLE_READBACK' and x['failureCodes']==['R48_DRAW_SAVE_RETRY_REQUIRED','F01_WRITE_FAILED','CP3_DB_BUSY_DEADLINE'] and s['codes']==[200],'failure chain')
                series.append(s)
            groups.setdefault(attempt['payloadSha256'],[]).append((s['seq'],x.get('writeOutcome','FAILED'),x.get('issue')))
        out.append(s)
    def info(k):
        v=[s[k] for s in series];return dict(min=min(v),max=max(v),sum=sum(v))
    require(len(series)==16,'failure count')
    same=[]
    for g in groups.values():
        same.append(dict(sequences=[i for i,_,_ in g],readback_issues=sorted({i for _,_,i in g if i}),outcomes=dict(Counter(o for _,o,_ in g))))
    requests=[]
    for x in c['rows']:
        r=x.get('analysisRequestR342')
        if r:
            requests.append(dict(target=x['target'],attempts=r['attempts'],status=r['status'],
                time_to_guard_at_request=r['deadline_at']-5000-r['request_at'],
                time_to_guard_at_events=[(e['event'],r['deadline_at']-5000-e['wallAt']) for e in x['effects'] if e['event'] in ['REQUESTED','STARTED','HISTORY_BOUND']]))
    return dict(ingest_failures=len(series),failed_stages={k:info(k) for k in ('wake_to_body','body_to_bound','bound_to_write','write_to_end','duration')},
         failed_rounds_with_prior_durable_same_payload=sum(sum(x[1]=='FAILED' and any(y[0]<x[0] and y[1] in ('NEW_COMMIT','DURABLE_REPLAY') for y in g) for x in g) for g in groups.values()),
         groups_of_single_attempts=same,rounds=out,requests=requests)
def run(src):
    j=src/'app/src/main/java/com/ethk3/novaonepro'
    def file(n):return (j/(n+'.java')).read_text().splitlines()
    client=file('ApiClient');ledger=file('FetchLedgerR925');db=file('DatabaseCoordinator');svc=file('AutoFetchService')
    for rows,i,k in [(client,664,'FetchLedgerR925.complete('),(client,1121,'FetchLedgerR925.payload('),(client,142,'bindParsedResultR82'),(ledger,225,'runAtomicWrite'),(ledger,275,'runWrite('),(ledger,516,'observeStageR31(null'),(ledger,528,'decodedMono'),(db,97,'R925_FETCH_COMPLETE'),(db,1055,'critical?2000L:250L'),(svc,11502,'fetchHistoryFresh('),(svc,11512,'fetchTodayBackfillFresh('),(client,172,'new ApiTransportGovernanceEngine.PayloadGate'),(client,223,'new ApiTransportGovernanceEngine.PayloadGate')]:
        require(k in rows[i-1],str(i))
    role=file('strategyv2/IssueTimelineR30')[32]
    writer=file('strategyv2/IssueTimelineWriterR30')
    scope=writer[19]+'\n'+'\n'.join(writer[155:162])
    select=client[1125].split('requestScope(')[1].split('))')[0].replace('com.ethk3.novaonepro.strategyv2.','')
    downgrade=next(s for s in ledger if 'if(!issue.equals(c.getString(1)))role=' in s).strip().replace('com.ethk3.novaonepro.strategyv2.','').replace('c.getString(1)','head')
    require('BACKFILL' in downgrade,'role fallback')
    harness='''class RoleCheck {
    static class IssueTimelineR30 {'''+role+'''}
    '''+scope+'''
    static void run(Object gate,String head) {
        String issue="t";
        try(RequestScope scope=requestScope('''+select+''')) {
          IssueTimelineR30.EventRole role=requestRole();
          '''+downgrade+'''
          System.out.println(requestRole()+"->"+role);
        }
    }
    public static void main(String[] unused) {
        run(null,"t");run(new Object(),"t");run(new Object(),null);
        try(RequestScope outer=requestScope(IssueTimelineR30.EventRole.LIVE)){run(null,"t");}
        System.out.println(requestRole());
    }
}'''
    with tempfile.TemporaryDirectory() as d:
        main=Path(d)/'RoleCheck.java';main.write_text(harness)
        roles=subprocess.check_output(['java',str(main)],text=True).splitlines()
    require(roles==['BACKFILL->BACKFILL','LIVE->LIVE','LIVE->BACKFILL','LIVE->LIVE','UNKNOWN'],'role behavior')
    seed=src/'app/src/main/assets/history_seed.csv.gz'
    with gzip.open(seed,'rt') as f:r=list(csv.DictReader(f))
    def seq(x):return date.fromisoformat(x['period'][:8]).toordinal()*1440+int(x['period'][8:])
    gaps=[seq(b)-seq(a) for a,b in zip(r,r[1:]) if seq(b)-seq(a)!=1]
    cfg=file('AppConfig');require('= false;' in cfg[16] and '= false;' in cfg[19],'old flags')
    with sqlite3.connect(':memory:') as con:
        con.execute('create table tail (issue text primary key)')
        con.executemany('insert into tail values(?)',[(x['period'],) for x in r])
        con.execute('delete from tail where issue not in (select issue from tail order by issue desc limit 5000)')
        boundaries=con.execute('select count(*),min(issue),max(issue) from tail').fetchone()
    return dict(role_components=roles,seed_condition=dict(ordinal_breaks=gaps,tail=boundaries,
         boundary_pair_retained=boundaries[1]==r[0]['period'] and boundaries[2]==r[-1]['period'],import_flags=False))
if __name__=='__main__':
    a=run(Path(sys.argv[1]))
    if len(sys.argv)>2:a['phone']=phone(Path(sys.argv[2]))
    print(json.dumps(a,indent=2,sort_keys=True))
