"""294 period and attempt reconciliation. Reads immutable local evidence only, emits aggregates."""
from collections import Counter
from pathlib import Path
import argparse, hashlib, json, sqlite3, re

def check(expr, message):
    if not expr: raise ValueError(message)

def sha(data): return hashlib.sha256(data).hexdigest()

def validate_keys(src, candidate):
    root=Path("app/src/main/java/com/ethk3/novaonepro")
    old={}
    fetch=root/'AutoFetchService.java'
    check('if (waitingForIssue)' in (candidate/fetch).read_text() and 'if (waitingForIssue)' not in (src/fetch).read_text(),'recheck cadence patch')
    for name in ("RuntimeHealthLedgerR36 RuntimeEventLedgerR926 RuntimeEventHooksR926 RuntimeObservationScopeR341 "
                 "RuntimeScenarioRecorderR341 AnalysisRequestStoreR36 AnalysisSingleFlightR36 WriteBudgetR341 "
                 "DatabaseCoordinator strategyv2/RuntimeCoordinatorR26").split():
        f=root/(name+".java")
        old[name]=(src/f).read_text()
        check((candidate/f).read_bytes()==(src/f).read_bytes(),"recheck original source "+name)
    test="app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java"
    check('r.attempts AS requestAttempts' in (candidate/test).read_text(),'request aggregate')
    marker="COUNT(DISTINCT NULLIF(e.attempt_id,'')) AS attempts"
    check(marker in (candidate/test).read_text() and marker not in (src/test).read_text(),"unexpected candidate attempt metric")
    check('requestHash.substring(0, 24) + "-" + generation' in old["AnalysisSingleFlightR36"],'attempt id')
    check("safe(r.targetIssue) + '|' + safe(r.attemptId()) + '|' + safe(suffix)" in old["RuntimeEventHooksR926"],'dedup')
    check("row.attempts + (resume ? 0L : 1L)" in old["AnalysisRequestStoreR36"],'attempt counter')
    db=sqlite3.connect(':memory:')
    ledger=old['RuntimeEventLedgerR926']
    check("insertWithOnConflict(TABLE_EVENT, null, cv, SQLiteDatabase.CONFLICT_IGNORE)" in ledger,'event write mode')
    # Extract original event table DDL verbatim and run SQLite conflict semantics.
    text=ledger[ledger.index('public static void ensureSchema'):].split('db.execSQL(')[2].split(');')[0]
    table=re.search('String TABLE_EVENT = "([^"]+)"',ledger)[1]
    db.execute(''.join(re.findall(r'"([^"]*)"',text.replace('TABLE_EVENT','"'+table+'"'))))
    # Synthetic owners A and B have one request and generation. Different event IDs and payloads.
    counts=[]
    for include_claim in [False,True]:
        db.execute("DELETE FROM "+table)
        for n,owner in enumerate(('A','B','B')):
            aid='a'*24+'-9'
            identity='202601010001|'+aid+'|STARTED'+('|'+owner if include_claim else '')
            db.execute("INSERT OR IGNORE INTO "+table+" VALUES(NULL,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                       (str(n),identity,'g','202601010001','9',aid,'STARTED','RUNNING',40,
                        "owner="+owner,sha(owner.encode()),'test',1+n))
        counts.append(list(db.execute("SELECT COUNT(*),"+marker+" FROM "+table+" e").fetchone()))
    check(counts==[[1,1],[2,1]],'counterexample mismatch')
    recorder=old['RuntimeScenarioRecorderR341']
    check('scope.sampleWallAt' in recorder and 'drawnEligible++;' in recorder,'cohort reader')
    part=recorder.split('String SCOPE_JOIN = ')[1].split(';')[0]
    scope=''.join(re.findall(r'"([^"]*)"',part.replace('RuntimeEventLedgerR926.TABLE_EVENT','"'+table+'"')
                           .replace('RuntimeObservationScopeR341.EVENT_SCOPE','"scope"')))
    db.execute('CREATE TABLE scope(event_id TEXT,release_id TEXT,source_commit TEXT,database_identity TEXT,sample_wall_at INT)')
    db.execute('INSERT INTO scope SELECT event_id,"r","s","d",1 FROM '+table)
    db.execute("UPDATE "+table+" SET target_issue='202601010003' WHERE event_id='1'")
    db.execute("UPDATE "+table+" SET game_code='foreign' WHERE event_id='0'")
    bounds=db.execute("SELECT min(e.target_issue),max(e.target_issue)"+scope,('r','s','d',2)).fetchone()
    filtered=db.execute("SELECT min(e.target_issue),max(e.target_issue)"+scope+" AND e.game_code=?",('r','s','d',2,'g')).fetchone()
    check(bounds==('202601010001','202601010003') and filtered==('202601010003','202601010003'),'game filter')
    db.close()
    return {"sameRequestClaims":2,"duplicateReplay":1,"oldRowsAndDistinctIds":counts[0],"claimKeyRowsAndDistinctIds":counts[1],
            "foreignGameExtendedBounds":True,"unchangedSourceFiles":len(old)}

def main(a):
    expected={"DIAGNOSTIC_SCOPE.json":"250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa",
              "runtime-observation.json":"47fb19fe0b30a1ce5a100354e2a1d02eb62b6d1f3251e522acb9a887295a6735",
              "runtime-opportunity-cohort.json":"4ec08dccd6ca599ab2a93bb64223a2617cde47895578dd355c0b320dfc3b3d4c",
              "snapshot-pin-r344.json":"85230ec681b0a2819e7bf9a8323d4d754bc21ecc29d2ba9c285ea94ee381609a"}
    def read(n):
        raw=(a.field/n).read_bytes()
        check(sha(raw)==expected[n],n)
        return json.loads(raw)
    d=read('DIAGNOSTIC_SCOPE.json')
    obs=read('runtime-observation.json')
    o=read('runtime-opportunity-cohort.json')
    sig=read('snapshot-pin-r344.json')
    check(sha(sig['original'].encode())==sig['sha256'],'pin')
    pin=json.loads(sig['original'])
    for v in obs['fullObservations']:
        key="runtime-observation-"+v['key']+'.txt'
        expected[key]=v['sha256']
        buf=(a.field/key).read_bytes()
        check(len(buf)==v['bytes'] and sha(buf)==expected[key],"full observations")
    def readobs(k):return read('runtime-observation-'+k+'.txt')
    b=readobs('businessReceiptsR344')
    f=readobs('fetchCadenceR31')
    owner=b['mainOwner']
    scope=o['scope']
    start=json.loads(obs['r341ProcessStartScope'])
    check(owner==json.loads(obs['r341BusinessScope']),'main scope')
    check(scope['sqlWatermark']==d['snapshotSha256']==pin['snapshotSha256'],'snapshot')
    check(all(scope[k]==owner[k]==pin[k] for k in ['bootId','databaseIdentity','releaseId','sourceCommit']),'shared identity')
    check(pin['observerEpoch']==scope['processEpoch']!=owner['processEpoch']==pin['producerEpoch']==start['processEpoch'],'split processes')
    check(start['sampleMonoAt']==b['fromElapsedMs']<b['toElapsedMs']<pin['pinBeforeMonoMs']<=pin['pinAfterMonoMs']<scope['sampleMonoAt'],'sample cutoff')
    check(not b['truncated'] and not b['unreadableReceipts'],'receipt truncation')
    tables={v['table']:v['rows'] for v in d['recentEvidence']}
    def index(rows,key):
        z={r[key]:r for r in rows}
        check(len(z)==len(rows),'nonunique '+key)
        return z
    draws=index(tables['draws'],'issue')
    tasks=index(tables['v57_settlement_task_r36'],'target_issue')
    events=index(tables['v57_runtime_event_r926'],'event_id')
    outbox=index(tables['v57_runtime_event_outbox_r926'],'dedup_key')
    ledger=index(tables['v57_fetch_ledger_r925'],'request_id')
    rec=index(b['receipts'],'eventId')
    check(len(set(e['game_code'] for e in events.values()))==1,"games in retained events")
    bindings=[x for x in rec.values() if x['event']=='FETCH_CANONICAL_BINDING_R82' and x['stage']=='DRAW_COMMIT_LINKED']
    check(len(bindings)==15 and len({x['issue'] for x in bindings})==11 and len(rec)==17,'receipts')
    for r in rec.values():
        x=events[r['eventId']]
        check((x['event_type'],x['stage'],x['target_issue'],x['payload_hash'])==(r['event'],r['stage'],r['issue'],r['payloadSha256']),'receipt identity')
    rows=o['rows']
    closed=sorted([r['target'] for r in rows if r['drawAt']])
    check(all(draws[r['target']]['dirty']=='0' and int(draws[r['target']]['open_time'])==r['drawAt'] for r in rows if r['drawAt']),'draws')
    check(len(closed)==o['drawnEligibleTargets']==22 and o['drawnWithPredrawCanonical']==0 and not any(r['omittedEvents'] for r in rows),'declared range')
    check(all(tasks[i]['draw_hash']==draws[i]['draw_hash_v2'] and tasks[i]['draw_issue']==i for i in closed),'task binding')
    back=[i for i in closed if tasks[i]['task_class']=='BACKLOG']
    live=[i for i in closed if tasks[i]['task_class']=='LIVE_CURRENT']
    check(len(back)==19 and all(tasks[i]['status']=='PENDING' for i in back),'backfill pending')
    check(len(live)==3 and all(tasks[i]['status']=='NO_PREDRAW_CANONICAL_TERMINAL' and tasks[i]['terminal_code']=='FROZEN_OBSERVATION_MISSING' for i in live),'live terminal')
    check(all(int(draws[i]['open_time'])<start['sampleWallAt'] for i in back+[live[0]]),'previously drawn')
    effects=[(r['target'],e) for r in rows for e in r['effects']]
    for target,e in effects:
        x=events[e['eventId']]
        check(x['target_issue']==target and x['event_type']==e['event'] and x['stage']==e['stage'],'effect identity')
        check(e['bootId']==owner['bootId'] and e['processEpoch']==owner['processEpoch'],'effect process')
    finished=[(t,e) for t,e in effects if e['event']=='SETTLED']
    after=[e['monoAt']-b['toElapsedMs'] for _,e in finished if e['eventId'] not in rec]
    check(after==[5684] and all(e['monoAt']<=pin['pinBeforeMonoMs'] for _,e in finished),'later terminal')
    check(len(finished)==3 and all(e['stage']==tasks[i]['status'] for i,e in finished),'terminal stage')
    requests=sorted([r for r in rows if r['analysisRequestR342']],key=lambda r:r['target'])
    check([r['target'] for r in requests[:2]]==live[1:] and len(requests)==3 and requests[-1]['drawAt'] is None,'request split')
    attempts=[]
    for r in requests:
        original=r['analysisRequestR342']
        req=next(e for e in r['effects'] if e['event']=='REQUESTED')
        aid=original['request_hash'][:24]+'-'+req['requestGeneration']
        group=[e for e in events.values() if e['target_issue']==r['target'] and e['attempt_id']==aid]
        accept,=[z for z in group if z['event_type']=='ACCEPTED']
        begin,=[z for z in group if z['event_type']=='STARTED']
        for z in [accept,begin]:
            handoff=outbox[z['dedup_key']]
            check(handoff['status']=='COMPLETED' and handoff['payload_text']==z['payload_text'] and handoff['payload_hash']==z['payload_hash'],'handoff identity')
        start_effect,=[e for e in r['effects'] if e['event']=='STARTED']
        check(start_effect['eventId']==begin['event_id'] and int(begin['created_at'])==start_effect['wallAt'],'start wall')
        check(all(z['payload_text'].startswith('owner=') for z in [accept,begin]),'owners')
        attempts.append(dict(startBeforeDeadlineWallMs=original['deadline_at']-start_effect['wallAt'],
                          superseded=original['error_code']=='SUPERSEDED_BY',
                          finishedAfterDeadlineWallMs=original['finished_at']-original['deadline_at'] if original['finished_at'] else None,
                          status=original['status'],claimCount=original['attempts'],recordedStarts=1,
                          differentOwners=accept['payload_text']!=begin['payload_text'],acceptMinusStartCreatedMs=int(accept['created_at'])-int(begin['created_at']),
                          inputFreezes=sum(e['event_type']=='FROZEN' and e['stage']=='PIT_FROZEN' for e in group),
                          canonicalEvents=sum(e['event_type']=='CANONICAL' for e in group)))
    check([x['claimCount'] for x in attempts]==[3,1,2] and attempts[-1]['differentOwners'] and attempts[-1]['acceptMinusStartCreatedMs']==44706,'attempt count')
    check(all(z['superseded'] and z['status']=='EXPIRED' and z['startBeforeDeadlineWallMs']>0 for z in attempts[:2]),'request expiry')
    rounds=f['recentRoundClocks']
    check(all(x['boot']==owner['bootId'] and x['process']==owner['processEpoch'] and x['httpAttemptsOmitted']==0 for x in rounds),'fetch scope')
    attempts_http=[k for r in rounds for k in r['httpAttempts']]
    check(len(index(attempts_http,'requestId'))==25,'HTTP')
    matched=[ledger[q['requestId']] for q in attempts_http if q['requestId'] in ledger]
    written=[r for r in rounds if r.get('writeOutcome')]
    stages=Counter(ledger[r['requestId']]['status'] for r in written)
    for r in written:
        z=ledger[r['requestId']]
        check(z['received_boot_id']==owner['bootId'] and int(z['received_mono_ms'])==r['httpBodyCompleteMono'],'request clocks')
        links=[json.loads(events[k]['payload_text']) for k,v in rec.items() if v['event']=='FETCH_CANONICAL_BINDING_R82' and v['issue']==r['issue']]
        check(any(p['request_id']==r['requestId'] and p['draw_hash']==r['drawHash']==draws[r['issue']]['draw_hash_v2'] and p['http_payload_sha256']==z['response_hash'] for p in links),'binding')
    failure={sha(p.read_bytes()):json.loads(p.read_bytes()) for p in a.field.glob('startup-failure-*.json')}
    counts={}
    for category in ['Service','Research']:
        j=readobs('r341'+category+'StartupJournal')
        current=[x for x in j['frames'] if all(x[k]==owner[k] for k in ['bootId','processEpoch','sourceCommit','releaseId'])]
        check(all(x['databaseIdentity']=='UNRESOLVED' for x in current),'database identity changed')
        ends=[x for x in current if x['record']=='END']
        blocks=[x for x in ends if x.get('operation')=='R34_RUNTIME_BASE']
        for x in blocks:
            src=failure[x['failureOriginalSha256']]
            check((src['category'],src['commitOutcome'])==('TEMP_TIMEOUT','ROLLED_BACK') and src['phase'] in ('BEFORE_SQL','WAIT'),'startup timeout')
        counts[category]=dict(frames=len(current),outcomes=Counter(e['outcome'] for e in ends),baseWaitFrames=len(blocks),
            baseWaitPhases=Counter({k:len({v['attempt'] for v in blocks if failure[v['failureOriginalSha256']]['phase']==k}) for k in ['WAIT','BEFORE_SQL']}),baseWaitAttempts=len({x['attempt'] for x in blocks}),baseWaitPayloads=len({x['failureOriginalSha256'] for x in blocks}),
            schemaWaitAttempts=len({x['attempt'] for x in ends if x.get('code')=='SCHEMA_PENDING'}))
    check(len(matched)==7 and len(written)==5 and stages['HTTP_OK_BODY_RECEIVED']==3,'request/ledger reconciliation')
    check(counts['Research']['baseWaitAttempts']==3,'startup attempt reconciliation')
    return dict(scope='294_RETAINED_RECORDS_AND_SQL_CONTROLS_ONLY',coverage=dict(rangeSlots=len(rows),closed=len(closed),
                states=Counter(r['drawState'] for r in rows),backlogBySource=Counter(tasks[i]['source'] for i in back),
                liveNoPredraw=len(live),firstLiveDrawMinusProcessStartSampleMs=int(draws[live[0]]['open_time'])-start['sampleWallAt'],
                requestedClosed=2,requestedHeadUnobserved=1,producerHasActivityEvidence=b['activityVisibility'],
                receipts=len(rec),receiptFetchBindings=len(bindings),receiptFetchDistinctIssues=len({x['issue'] for x in bindings}),observedEffects=len(effects),lateTerminalMs=after[0],pinAfterReceiptsMs=pin['pinBeforeMonoMs']-b['toElapsedMs'],
                liveTaskCreationToTerminalWallMs=[int(tasks[i]['completed_at'])-int(tasks[i]['created_at']) for i in live]),
                claims=attempts,transport=dict(rounds=len(rounds),attempts=len(attempts_http),ledgerIdMatches=len(matched),noMatchInExport=len(attempts_http)-len(matched),
                persistedUniqueIssues=len({r['issue'] for r in written}),persistedRoundOutcomes=Counter(r['writeOutcome'] for r in written),
                persistedRoundsByLedgerStage=stages),startup=counts,controls=validate_keys(a.source,a.candidate))

if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('source','candidate','field'):p.add_argument('--'+k,type=Path,required=True)
    print(json.dumps(main(p.parse_args()),ensure_ascii=False,sort_keys=True,indent=2))
