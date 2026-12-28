"""Run the existing clocked HOME case on one isolated inspection emulator.

No installation on a physical device, provider credentials, real user database,
released application, settlement claim or public report transfer is supported.
"""
from contextlib import closing
from datetime import datetime, timezone, timedelta
from pathlib import Path
import base64
import hashlib
import json
import re
import sqlite3
import subprocess
import sys
import uuid
import zipfile

APP = 'com.starcore.research.r13.inspection'
DATABASE = 'binance_k3_nova_one_pro_v57.db'
RUNNER = APP + '.test/com.ethk3.novaonepro.R30FaultAndroidRunner'
CASES = {'cold': 'scheduledServiceFreezesAndSettlesAfterHomeR35',
         'prior': 'scheduledServiceWithPriorHistoryAfterHomeR35',
         'bound': 'scheduledServiceWithBoundHistoryAfterHomeR35',
         'clocked-recovery':'clockedServiceDiesAfterTheDrawBeforeSettlementR35',
         'recovery': 'realServiceDiesAfterTheDrawAndBeforeBackgroundSettlement'}


def require(valid, code):
    if not valid:
        raise ValueError(code)


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def checked_window(result, provider):
    base = result['baseIssueR35']
    require(re.fullmatch('[0-9]{12}', base), 'INVALID_ISSUE')
    slots = int(base[8:])
    require(1 <= slots <= 1440, 'INVALID_SLOT')
    day = datetime.strptime(base[:8], '%Y%m%d').replace(tzinfo=timezone.utc)
    due = int((day + timedelta(minutes=slots, seconds=3)).timestamp() * 1000)
    require(due == result['baseDueR35'], 'BASE_DUE')
    def issue(offset):
        d, index = divmod(slots - 1 + offset, 1440)
        return (day + timedelta(days=d)).strftime('%Y%m%d') + ('%04d' % (index + 1))
    counts = provider['responseIssues']
    require(provider['configured'] is True and provider['tlsErrors'] == 0
            and sum(counts.values()) == provider['tlsRequests'], 'TLS_DELIVERY')
    require(all(counts.get(issue(i), 0) > 0 for i in (0, 1, 2, 4))
            and issue(3) not in counts, 'PROVIDER_SCHEDULE')
    require([r['issue'] for r in result['persistedIssues']] == [issue(1), issue(2)]
            and result['providerGap']['missingIssue'] == issue(3)
            and result['providerGap']['receivedIssue'] == issue(4), 'GAP_READBACK')
    return due


def read_only(path):
    db = sqlite3.connect(path.resolve().as_uri() + '?mode=ro', uri=True)
    db.execute('PRAGMA query_only=ON')
    require(db.execute('PRAGMA integrity_check').fetchall() == [('ok',)], 'INTEGRITY')
    return db


def database_owner(path):
    with closing(read_only(path)) as db:
        owners = db.execute('SELECT * FROM r341_observation_database').fetchall()
        require(len(owners) == 1 and re.fullmatch('[0-9a-f-]{36}', owners[0][1]), 'DB_OWNER')
        return owners[0][1]


def seed_receipts(db):
    # Only count original R82 request links, never a later same-issue retry.
    rows = db.execute("""SELECT d.issue,e.seq,f.request_id,f.request_role,f.received_at,f.payload_hash,
                                f.response_hash,d.open_time,d.first_seen_at,e.created_at
                           FROM draws d
                           LEFT JOIN v57_runtime_event_r926 e ON e.seq=(
                                SELECT seq FROM v57_runtime_event_r926 a WHERE a.target_issue=d.issue
                                AND a.event_type='FETCH_CANONICAL_BINDING_R82' AND a.stage='DRAW_COMMIT_LINKED'
                                ORDER BY a.seq LIMIT 1)
                           LEFT JOIN v57_fetch_ledger_r925 f ON f.request_id=e.attempt_id
                           ORDER BY d.issue LIMIT 240""").fetchall()
    valid = [r for r in rows if r[1] and r[2] and r[3]=='BACKFILL' and r[4] and r[5]
             and r[5] == r[6] and r[7] <= r[4] <= r[8] <= r[9]]
    return dict(rows=len(rows), links=len(valid), requests=len({r[2] for r in valid}))


def failure_kinds(reason):
    # Do not print arbitrary exception messages, identifiers, credentials or payloads.
    if not reason:
        return []
    codes = re.findall(r"\b(?:Illegal(?:State|Argument)Exception|NullPointerException|"
                       r"SQLite(?:DatabaseLocked|Constraint|Full|DiskIOException|CantOpenDatabase)?Exception|"
                       r"(?:R[0-9]{2,4}|CP[0-9]{1,2}|V51|SU[12]|PIT|B13)_[A-Z][A-Z0-9_]{2,64})\b",reason)
    return list(dict.fromkeys(codes))[:8]


def admission(db, target, opened):
    # Numeric clocks and bounded codes from disposable synthetic data only.
    def status(v):
        if v is None:
            return None
        return re.split(r'[^A-Z0-9_]', v.upper(), maxsplit=1)[0][:64]
    def dt(v):
        return v-opened if v else None
    result = {}
    request = db.execute("""SELECT status,last_stage,error_code,first_error_code,request_at,finished_at,attempts
                        FROM v57_analysis_request_r36 WHERE target_issue=?""", (target,)).fetchone()
    if request:
        result.update(state=status(request[0]), stage=status(request[1]), error=status(request[2]),
                      firstError=status(request[3]), startedMs=dt(request[4]), finishedMs=dt(request[5]),
                      attempts=request[6], kinds=failure_kinds(request[3])+failure_kinds(request[2]))
    result['exits'] = [[status(r[0]), status(r[1]), r[2], dt(r[3]),failure_kinds(r[1])] for r in db.execute(
        """SELECT status,reason,depth,exited_at FROM r35_analysis_attempt
           WHERE target=? ORDER BY first_at LIMIT 8""", (target,))]
    row = db.execute("""SELECT h.depth,h.frozen_at,h.cutoff,h.deadline,a.status,a.returned,a.read_at,
                            o.pre_draw_frozen,o.settled,o.settled_at,i.decision
                      FROM r35_analysis_binding h
                      LEFT JOIN r35_canonical_intent i ON i.target=h.target AND i.boot=h.boot
                      LEFT JOIN r35_canonical_ack a ON a.target=i.target AND a.boot=i.boot AND a.canonical=i.canonical
                      LEFT JOIN v57_shadow_observation_r35 o ON o.target_issue=i.target AND o.record_hash=i.canonical
                            AND o.history_hash=h.history_hash AND o.authorization_hash=i.authorization
                            AND o.decision_action=i.decision AND o.snapshot_hash=i.snapshot AND o.bundle_hash=i.bundle
                      WHERE h.target=?""", (target,)).fetchone()
    if row:
        result.update(depth=row[0], frozenMs=dt(row[1]), cutoffMs=dt(row[2]), deadlineMs=dt(row[3]),
                      ack=status(row[4]), returnedMs=dt(row[5]), readMs=dt(row[6]), frozen=row[7], settled=row[8],
                      settledMs=dt(row[9]), decision=status(row[10]))
    return result


def schedule_sample(clocks):
    # All counters come from one submitted heartbeat. Never turn a lost wake
    # into a request, or count a local denial as a transport or draw.
    def counts(values):
        require(type(values) is dict and all(re.fullmatch('[A-Za-z0-9_]{1,64}',key)
                and type(n) is int and n>=0 for key,n in values.items()),'BAD_COUNTS')
        return values
    result=counts({k:clocks[k] for k in ('wakes','earlyExplicitWakes','missed_tick','targetSlots')})
    for key in ('missedByReason','roundOutcomes','durableRoundCountsR344'):
        result[key]=counts(clocks[key])
    phases=clocks['recentRoundPhases']
    require(type(phases) is dict and all(re.fullmatch('[A-Za-z0-9_]{1,64}',k) for k in phases),'BAD_PHASES')
    result['phases']={k:counts(v) for k,v in phases.items()}
    require(result['wakes']>=result['earlyExplicitWakes']
            and result['targetSlots']==result['wakes']-result['earlyExplicitWakes']+result['missed_tick']
            and result['missed_tick']==sum(result['missedByReason'].values()),'BAD_SCHEDULE')
    totals=result['durableRoundCountsR344']
    require(totals['observed']==sum(totals[k] for k in ('newCommits','durableReplays',
            'recoveredUnknownCommits','withoutDurableReadback')) and
            totals['observed']-sum(result['roundOutcomes'].values()) in (0,1),'BAD_ROUND_TOTAL')
    return result


def verify_hold(clocks):
    # Android elapsedRealtime throughout. The worker was queued 1000 ms
    # before the planned opening, not at the first observed network return.
    c = clocks
    require(c['holdMs']==6500 and 0 < c['pauseQueued'] < c['pauseDue']
            and c['pauseDue'] <= c['pauseStart'] <= c['pauseDue']+1000
            and c['pauseEnd'] >= c['pauseStart']+c['holdMs'], 'SHORT_BOUND_HOLD')
    require(c['writeSubmittedMono'] <= c['commitReturnMono'] <= c['readbackMono']
            <= c['dispatchMono'] < c['pauseEnd'] <= c['startedMono'] <= c['finishedMono']
            and c['pauseStart'] <= c['commitReturnMono'], 'DEPENDENT_PUBLICATION')


def verify_bound(reading):
    require(reading['seed']==dict(rows=240,links=240,requests=1),'HISTORY_RECEIPTS')
    rows=reading['observations']
    require([row['offsetMs'] for row in rows[:2]]==[0,60000],'TWO_CONTROLLED_WINDOWS')
    for row in rows[:2]:
        a=row['main']
        require(row['task']=='COMPLETED' and a.get('frozen')==a.get('settled')==1
                and a.get('ack')=='DURABLE' and a['depth']>=24,'MAIN_CHAIN_INCOMPLETE')
        require(0 <= row['firstMs'] <= a['frozenMs'] < a['cutoffMs'] <= 4000
                and a['frozenMs'] <= a['returnedMs'] <= a['readMs'] <= a['deadlineMs'] <= 5000,
                'MAIN_CHAIN_LATE')


def read_clocks(primary, stages):
    require(stages.name == 's35-' + database_owner(primary) + '.sqlite', 'SCOPE_MISMATCH')
    with closing(read_only(primary)) as db, closing(read_only(stages)) as stage:
        require(db.execute('PRAGMA user_version').fetchone() == (36,), 'DB_SCHEMA')
        seed = db.execute('SELECT open_time FROM draws ORDER BY issue LIMIT 1 OFFSET 239').fetchone()
        require(seed is not None, 'MISSING_SEED')
        base = seed[0] + 120000
        rows = db.execute("""SELECT issue,open_time,fetch_time,first_seen_at FROM draws
                            WHERE open_time>=? ORDER BY open_time""", (base,)).fetchall()
        require(len(rows) <= 5, 'NOT_A_SYNTHETIC_WINDOW')
        requests = db.execute("""SELECT request_at,received_at FROM v57_fetch_ledger_r925
                                WHERE request_role='LIVE' AND request_at>=? ORDER BY request_at""",
                              (base-15000,)).fetchall()
        gaps = [b[0]-a[0] for a,b in zip(requests,requests[1:])]
        # Include P-1: an early predecessor can invalidate the next 23 contiguous suffixes.
        recent = db.execute('''SELECT d.open_time,f.received_at,d.first_seen_at,e.created_at
                           FROM draws d LEFT JOIN v57_runtime_event_r926 e ON e.seq=(
                            SELECT seq FROM v57_runtime_event_r926 a WHERE a.target_issue=d.issue
                              AND a.event_type='FETCH_CANONICAL_BINDING_R82' AND a.stage='DRAW_COMMIT_LINKED'
                              ORDER BY a.seq LIMIT 1)
                           LEFT JOIN v57_fetch_ledger_r925 f ON f.request_id=e.attempt_id
                           WHERE d.open_time>=? ORDER BY d.open_time LIMIT 8''',(base-60000,)).fetchall()
        first_links = [[op-base]+[None if v is None else v-op for v in times] for op,*times in recent]
        records = []
        for issue, opened, parsed, first in rows:
            # An opening P supplies the preceding row for the next target P + 60 s.
            attempts = db.execute("""SELECT request_at,received_at FROM v57_fetch_ledger_r925
                                WHERE request_role='LIVE' AND latest_issue=? AND status='HTTP_PAYLOAD_ACCEPTED'
                                ORDER BY received_at,request_at LIMIT 1""", (issue,)).fetchone()
            minute = stage.execute("""SELECT p.issue,p.at,e.at,e.state,f.at,f.depth,f.prior_first
                       FROM s35_plan p LEFT JOIN s35_end e ON e.game=p.game AND e.issue=p.issue AND e.lane='EARLY'
                       LEFT JOIN s35_frame f ON f.game=p.game AND f.issue=p.issue AND f.lane='EARLY'
                       WHERE p.due=?""", (opened+60000,)).fetchall()
            require(len(minute) <= 1, 'MULTIPLE_EARLY_TERMINALS')
            key = minute[0][0] if minute else None
            task = db.execute("SELECT status FROM v57_settlement_task_r36 WHERE target_issue=?", (key,)).fetchone()
            def elapsed(t):
                return None if not t else t-opened
            r = dict(offsetMs=opened-base, requestMs=elapsed(attempts[0]) if attempts else None,
                     receivedMs=elapsed(attempts[1]) if attempts else None, parsedMs=elapsed(parsed),
                     firstMs=elapsed(first), task=task[0] if task else None, terminal=None,
                     main=admission(db,key,opened))
            if minute:
                target, plan, end, state, frame, depth, prior_first = minute[0]
                r.update(planMs=elapsed(plan), terminal=state, endMs=elapsed(end),
                         frameMs=elapsed(frame), depth=depth, previousMs=elapsed(prior_first))
            records.append(r)
        return dict(baseDue=base, firstLinks=first_links, seed=seed_receipts(db), observations=records, liveRequests=len(requests),
                    intervalsMs=gaps, maxGapMs=max(gaps,default=None),
                    primarySha256=digest(primary), stageSha256=digest(stages))


def run(root, serial, label, dest):
    sys.path[:0] = [str(root/'tools'/p) for p in ('r33', 'r344')]
    from b01_report_cases import verify_native_log
    from b03_scheduler_cases import case_readback, disposable
    from b04_realtime_cases import read_native, continuity_provider
    require(label in CASES and re.fullmatch(r'emulator-\d+', serial), 'EMULATOR_ONLY')
    disposable(serial)
    adb = ['adb','-s',serial]
    def shell(*a):
        return subprocess.check_output([*adb,'shell',*a],timeout=90,text=True).strip()
    def rev(ref):
        return subprocess.check_output(['git','-C',root,'rev-parse',ref],text=True).strip()
    require(RUNNER in shell('pm','list','instrumentation'), 'INSPECTION_ONLY')
    sdk = int(shell('getprop','ro.build.version.sdk'))
    dest.mkdir()
    scope = 'Rev35-' + uuid.uuid4().hex
    sha = []
    outputs = root/'app/build/outputs/apk'
    for suffix, path in (('', 'inspection/*-inspection.apk'),('.test','androidTest/inspection/*-inspection-androidTest.apk')):
        apk, = outputs.glob(path)
        installed = shell('pm','path',APP+suffix)
        require(re.fullmatch(r'package:/data/app/[A-Za-z0-9_.=/~-]+/base\.apk',installed), 'APK_PATH')
        sha.append(digest(apk))
        require(sha[-1] == shell('sha256sum',installed[8:]).split()[0], 'APK_MISMATCH')
        if not suffix:
            with zipfile.ZipFile(apk) as archive:
                proof=json.loads(archive.read('assets/diagnostics/build-identity-r334.json'))
            require(proof['source_commit']==rev('HEAD') and proof['source_tree']==rev('HEAD^{tree}')
                    and proof['source_dirty'] is False and proof['inspectionOnly']['publishable'] is False,
                    'WRONG_APPLICATION')
    method = 'com.ethk3.novaonepro.R344B04RealtimeNativeTest#' + CASES[label]
    identity = dict(sourceCommit=rev('HEAD'), sourceTree=rev('HEAD^{tree}'), apkSha256=sha[0],
                    testApkSha256=sha[1], batch='F02.4-F03.3', run=label, scope=scope,
                    role='INSPECTION_AVD_REV35_SYNTHETIC', method=method)
    if label in ('recovery','clocked-recovery'):
        import owner_death
        return owner_death.run(adb,APP,RUNNER,dest,identity,read_only,DATABASE,seed_receipts)
    token = base64.urlsafe_b64encode(json.dumps(dict(identity,case='activity-stopped')).encode()).decode()
    provider, log = dest/'provider.json', dest/'test.log'
    summary = dict(source=identity['sourceCommit'],apk=sha[0],testApk=sha[1],sdk=sdk,
                   scenario=label,synthetic=True,passed=False)
    try:
        with continuity_provider(serial,provider,scheduled=True,bound_history=label=="bound") as args, log.open('wb') as sink:
            subprocess.run([*adb,'shell','am','instrument','-w','-r','--no-window-animation',
                    '-e','class',method,'-e','r30Sandbox',scope,'-e','field173Context',token,*args,RUNNER],
                    stdout=sink,stderr=subprocess.STDOUT,check=True,timeout=900)
            verify_native_log(log.read_bytes())
        observed = read_native(log.read_bytes(),'activity-stopped',identity,verify_native_log,case_readback)
        summary['expectedBase'] = checked_window(observed['readback'],json.loads(provider.read_bytes()))
        if label=='bound':
            require(observed['readback'].get('boundHistoryR35')==240 and
                    json.loads(provider.read_bytes()).get('seedRows')==240,'MISSING_BOUND_HISTORY')
            require(observed['readback']['projectionDelayMs']>=6500,'BOUND_PROJECTION_HOLD')
        summary['passed'] = True
    finally:
        # Only synthetic, numerical readbacks are printed. No fixture credentials or raw logs.
        if provider.exists():
            stats = json.loads(provider.read_bytes())
            summary.update(requests=stats['tlsRequests'],tlsErrors=stats['tlsErrors'],clockHolds=stats.get('clockHolds',0))
        if log.exists():
            raw = log.read_bytes()
            summary['logDigest'] = digest(log)
            prefix = b'INSTRUMENTATION_STATUS: r344BackgroundStages='
            for line in raw.splitlines():
                if line.startswith((b'INSTRUMENTATION_STATUS: r24ProjectionClocks=',
                                    b'INSTRUMENTATION_STATUS: r24ProjectionGap=')):
                    clocks = json.loads(line.partition(b'=')[2])
                    if label=='bound':
                        summary['cadence']=schedule_sample(clocks)
                    summary['projection'] = {key: clocks[key] for key in (
                        'holdMs','pauseQueued','pauseDue','pauseStart','pauseEnd','writeSubmittedMono',
                        'commitReturnMono','readbackMono','dispatchMono','startedMono','finishedMono')
                        if type(clocks.get(key)) is int}
                if line.startswith(prefix):
                    data = json.loads(line[len(prefix):])
                    summary['roundOutcomes'] = data['roundOutcomes']
                    summary['failureCodes'] = [r.get('codes',[]) for r in data.get('roundFailures',[])]
                    summary['activityStopped'] = data['activityStopped']
            summary['failureLine'] = [int(n) for n in re.findall(rb'R344B04RealtimeNativeTest.java:(\d+)',raw)[:4]]
        summary['instrumentPassed'] = summary.pop('passed')
        print('R35_ATTEMPT',json.dumps(summary,sort_keys=True),flush=True)
        shell('am','force-stop',APP)
        require(APP not in shell('ps','-A'), 'PROCESS_ALIVE')
        root_rel = 'no_backup/r30-instrumentation/'+scope+'/'+APP+'/'
        def pull(name):
            device = root_rel+name
            target = dest/Path(device).name
            before = shell('run-as',APP,'sha256sum',device).split()[0]
            with target.open('xb') as output:
                subprocess.run([*adb,'exec-out','run-as',APP,'cat',device],stdout=output,check=True,timeout=150)
            require(before==digest(target)==shell('run-as',APP,'sha256sum',device).split()[0], 'SCOPE_CHANGED')
            return target
        def image(directory, name):
            files = shell('run-as',APP,'ls',root_rel+directory).split()
            result = pull(directory+'/'+name)
            for extra in ('-wal','-journal'):
                if name+extra in files:
                    pull(directory+'/'+name+extra)
            return result
        db = image('databases',DATABASE)
        stage = image('no_backup','s35-'+database_owner(db)+'.sqlite')
        reading = read_clocks(db,stage)
        print('R35_ON_DISK',json.dumps(reading,sort_keys=True),flush=True)
        if summary['instrumentPassed']:
            require(reading['baseDue']==summary['expectedBase'],'RETARGET')
            if label=='bound':
                verify_hold(summary["projection"])
                verify_bound(reading)
    summary['passed'] = True
    print('R35_CHECKED',label,flush=True)
    return summary


if __name__=='__main__':
    run(Path(sys.argv[1]).resolve(),sys.argv[2],sys.argv[3],Path(sys.argv[4]).resolve())
