"""Recover the original B04 frozen draw after SIGKILL in a new offline inspection AVD."""
from contextlib import closing
import hashlib
import json
from datetime import datetime, timedelta, timezone
import re
import subprocess
import uuid


def require(ok, code):
    if not ok:
        raise ValueError(code)


def invocation(name,probe):
    # Keep the installed data root on both sides of process death. At
    # initial setup the normal runner disables the default-ON watchdog
    # before Application.onCreate. Only the recovered owner must inherit
    # the switch committed by the UI. Preserve the older offline pair.
    common=['-e','r31qRealService','true']
    if name=='clockedServiceDiesAfterTheDrawBeforeSettlementR35':
        return common
    require(re.fullmatch('[a-f0-9]{32}',probe),'PROBE_ID')
    return common+['-e','field173CoverProbe',probe]


def provider_counts(state):
    # Never print request lines, credentials, headers or the TLS fixture.
    keys=('connects','tlsRequests','tlsErrors','seedRows','clockHolds')
    out={k:state.get(k,0) for k in keys}
    require(all(type(n) is int and 0<=n<=1000000 for n in out.values())
            and type(state['configured']) is bool and type(state['responseIssues']) is dict,'PROVIDER_FORMAT')
    return dict(out,configured=state['configured'],issues=len(state['responseIssues']))


def marker(row, source, cold):
    require(row['sourceCommit']==source and re.fullmatch('[a-f0-9]{40}', source)
            and type(row['pid']) is int and row['pid']>0
            and type(row['elapsedMs']) is int and row['elapsedMs']>0
            and re.fullmatch('[a-f0-9]{24}', row['processEpoch'])
            and re.fullmatch('[a-f0-9]{64}', row['freezeHash'])
            and str(uuid.UUID(row['databaseIdentity']))==row['databaseIdentity']
            and re.fullmatch(r'[0-9]{12}',row['issue']), 'WRONG_COMMITTED_ORIGINAL')
    if not cold and (row['issue']!='202610310241' or 'clockedDue' in row):
        slot=int(row['issue'][8:])
        day=datetime.strptime(row['issue'][:8],'%Y%m%d').replace(tzinfo=timezone.utc)
        require(1<=slot<=1440 and type(row.get('clockedDue')) is int
                and row.get('noLabel') is True and row['clockedDue']==
                int((day+timedelta(minutes=slot,seconds=3)).timestamp()*1000),'INVALID_SOURCE_CLOCK')
    if cold:
        require(row['event']=='COLD_OWNER_COMMITTED_ORIGINAL'
                and re.fullmatch('[a-f0-9]{64}',row['settlementHash']), 'COLD_OWNER')
    else:
        require(row['event']=='WARM_COMMITTED_BEFORE_SIGKILL', 'WARM_OWNER')


def audit(db, source, warm, cold):
    marker(warm,source,False)
    marker(cold,source,True)
    require(warm['processEpoch']!=cold['processEpoch'] and warm['pid']!=cold['pid']
            and warm['elapsedMs']<cold['elapsedMs'] and
            all(warm[name]==cold[name] for name in ('issue','freezeHash','databaseIdentity')), 'OWNER_HANDOFF')
    issue=(warm['issue'],)
    def one(query, args=issue):
        rows=db.execute(query,args).fetchall()
        require(len(rows)==1, 'MISSING_OR_AMBIGUOUS_ORIGINAL')
        return tuple(rows[0])
    require(one('SELECT * FROM r341_observation_database',())[1]==warm['databaseIdentity'],'DATABASE_CHANGED')
    draw=one('SELECT n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM draws WHERE dirty=0 AND issue=?')
    require(sorted(draw)==list(range(1,11)), 'DRAW_PERMUTATION')
    frozen=one("""SELECT position,n1,n2,n3,actual_number,hit_label,pre_draw_frozen,settled,record_hash
           FROM v57_shadow_observation_r35 WHERE target_issue=?""")
    require(frozen[6:]==(1,1,warm['freezeHash']) and 1<=frozen[0]<=10 and
            len(set(frozen[1:4]))==3 and set(frozen[1:4]).issubset(draw), 'FROZEN_TRIPLE')
    original=draw[frozen[0]-1]
    require(frozen[4:6]==(original,int(original in frozen[1:4])), 'OUTCOME_MISMATCH')
    label=one("""SELECT position,n1,n2,n3,actual_number,hit_label,pre_draw_frozen
           FROM v57_oos_label_r35 WHERE target_issue=?""")
    require(label==frozen[:7], 'LABEL_MISMATCH')
    task=one('SELECT status,settlement_hash FROM v57_settlement_task_r36 WHERE target_issue=?')
    require(task==('COMPLETED',cold['settlementHash']),'TERMINAL_MISMATCH')
    writer=one("""SELECT s.process_epoch,s.source_commit,s.database_identity
           FROM v57_runtime_event_r926 e LEFT JOIN r341_runtime_event_scope s ON s.event_id=e.event_id
           WHERE e.target_issue=? AND e.event_type='SETTLED' AND e.stage='COMPLETED'""")
    require(writer==(cold['processEpoch'],source,cold['databaseIdentity']),'WRITER_MISMATCH')
    require(one('SELECT count(*) FROM trades',())==(0,),'UNEXPECTED_ACTION')
    if 'clockedDue' in warm:
        due=warm['clockedDue']
        visible,received,linked,op,role,accepted=one('''SELECT d.first_seen_at,f.received_at,
               e.created_at,d.open_time,f.request_role,f.response_hash=f.payload_hash
               AND length(f.payload_hash)>0 AND f.status='HTTP_PAYLOAD_ACCEPTED' AND f.latest_issue=d.issue
               FROM draws d JOIN v57_runtime_event_r926 e ON e.seq=(
                  SELECT seq FROM v57_runtime_event_r926 a WHERE a.target_issue=d.issue
                  AND a.event_type='FETCH_CANONICAL_BINDING_R82' AND a.stage='DRAW_COMMIT_LINKED'
                  ORDER BY a.seq LIMIT 1) JOIN v57_fetch_ledger_r925 f ON f.request_id=e.attempt_id
               WHERE d.issue=?''')
        require(op==due and due<=received<=visible<=linked and role=='LIVE' and accepted==1,'NOT_ORIGINAL_HTTP')
        committed,=one('SELECT commit_at FROM v57_shadow_observation_r35 WHERE target_issue=?')
        require(due-60000<=committed<=due-55000,'NOT_AN_EARLY_FREEZE')
    return dict(terminal=task[0],uniqueLabels=1,uniqueTerminals=1,writerChanged=True,
                settledOnce=True,originalFreeze=warm['freezeHash'],settlement=task[1],
                trades=0,elapsedMs=cold['elapsedMs']-warm['elapsedMs'])


def run(adb, app, runner, dest, identity, read_only, database, seed_receipts):
    from b01_report_cases import verify_native_log
    from b04_realtime_cases import service_death_readback, continuity_provider
    clocked=identity['run']=='clocked-recovery'
    def command(*argv,timeout=40,check=True):
        return subprocess.run([*adb,*argv],stdout=subprocess.PIPE,stderr=subprocess.STDOUT,
                              timeout=timeout,check=check).stdout
    def shell(*argv):
        return command('shell',*argv).decode().strip()
    def home():
        raw=command('shell','dumpsys','activity','activities')
        rows=[line for line in raw.splitlines() if b'topResumedActivity' in line or b'mResumedActivity' in line]
        require(rows and all(b'com.starcore.research.r13' not in line for line in rows),'HOME_RETURN_REQUIRED')
        return b'\n'.join(rows)
    def digest(data):
        return hashlib.sha256(data).hexdigest()
    probe=uuid.uuid4().hex
    def test(name,*extra):
        return command('shell','am','instrument','-w','-r','--no-window-animation',
                '-e','class','com.ethk3.novaonepro.R344B04RealtimeNativeTest#'+name,
                '-e','r30Sandbox',identity['scope'],*invocation(name,probe),*extra,runner,timeout=400,check=False)
    require(shell('getprop','ro.kernel.qemu')=='1' and app=='com.starcore.research.r13.inspection'
            and (clocked or shell('settings','get','global','airplane_mode_on')=='1'), 'ISOLATED_EMULATOR_ONLY')
    require(not shell('run-as',app,'ls','-a').splitlines().count('databases')
            or database not in shell('run-as',app,'ls','databases').splitlines(), 'FRESH_INSTALL_ONLY')
    source=identity['sourceCommit']
    summary=dict(source=source,apk=identity['apkSha256'],testApk=identity['testApkSha256'],
                 synthetic=True,sdk=int(shell('getprop','ro.build.version.sdk')))
    def log(label,raw):
        (dest/(label+'.log')).write_bytes(raw)
        if clocked and label=='interrupted':
            sample=b'r35MigrationWindow='
            observations=[json.loads(line.partition(sample)[2]) for line in raw.splitlines() if sample in line]
            for point in observations:
                require(set(point)=={'ms','turns','units','ready','state','step','codes'}
                        and all(type(point[k]) is int and point[k]>=0 for k in ('ms','units','turns'))
                        and type(point['ready']) is bool and re.fullmatch('[A-Z0-9_]{1,88}',point['step'])
                        and re.fullmatch('[A-Z0-9_]{1,48}',point['state'])
                        and re.fullmatch('[A-Za-z0-9_ ]{0,205}',point['codes']),'UNTRUSTED_STEP')
            summary['migration']=observations
        summary[label]=dict(sha256=digest(raw),lines=[
                [name.decode(),int(n)] for name,n in re.findall(
                    rb'(R344B04RealtimeNativeTest|R30FaultMatrixTest|AutoFetchService|DbStore|V51RuntimeInputR36|Field173NativeEvidence|StrategySchemaSU1|ResearchSchemaCoordinatorR926).java:(\d+)',raw)[:8]],
                    codes=list(dict.fromkeys(x.decode() for x in re.findall(
                            rb'\b(?:R[0-9]{2,4}|CP[0-9]{1,2}|V51|SU[12]|PIT|B13)_[A-Z][A-Z0-9_]{2,64}\b',raw)))[:8])
    try:
        if clocked:
            provider=dest/'provider.json'
            try:
                with continuity_provider(adb[-1],provider,scheduled=True,bound_history=True) as local:
                    warmtrace=test('clockedServiceDiesAfterTheDrawBeforeSettlementR35',*local)
                    log('interrupted',warmtrace)
            finally:
                if provider.is_file():
                    summary['transport']=provider_counts(json.loads(provider.read_bytes()))
            measurements=summary['migration']
            require(measurements and measurements[-1]['ready'] and measurements[-1]['units']>0
                    and measurements[-1]['ms']<=150000,'INCOMPLETE_COLD_SCHEMA')
            state=json.loads(provider.read_bytes())
            summary['provider']=dict(requests=state['tlsRequests'],errors=state['tlsErrors'],seed=state['seedRows'])
            require(state['configured'] and state['tlsErrors']==0 and state['seedRows']==240,'TLS_ORIGINALS')
        else:
            warmtrace=test('realServiceDiesAfterTheDrawAndBeforeBackgroundSettlement')
            log('interrupted',warmtrace)
        signal=command('logcat','-d','-v','brief','-s','R344_SERVICE_DEATH:I')
        log('signal',signal)
        prefix=b'{"event":"WARM_COMMITTED_BEFORE_SIGKILL"'
        marks=[json.loads(line[line.index(prefix):]) for line in signal.splitlines() if prefix in line]
        require(len(marks)==1 and b'OK (1 test)' not in warmtrace,'NO_UNIQUE_SIGKILL_MARKER')
        warm=marks[0]
        marker(warm,source,False)
        require(shell('settings','get','global','airplane_mode_on')=='1'
                and not shell('ip','route','show'),'COLD_NETWORK_NOT_ISOLATED')
        before=home()
        extra=[]
        method='recoveredServiceClosesTheOriginalWithNoActivityRestart'
        if clocked:
            require('clockedDue' in warm and warm['noLabel'] is True
                    and state['responseIssues'].get(warm['issue'],0)>0,'NOT_CLOCKED')
            method='recoveredServiceClosesClockedOriginalWithNoActivityRestartR35'
            extra=['-e','r35ClockedIssue',warm['issue'],'-e','r35ClockedDue',str(warm['clockedDue'])]
            summary['clockedDue']=warm['clockedDue']
        else:
            require(warm['issue']=='202610310241','WRONG_HISTORICAL_ISSUE')
        coldtrace=test(method,*extra,
                       '-e','r344InterruptedPid',str(warm['pid']),'-e','r344InterruptedEpoch',warm['processEpoch'],
                       '-e','r344OriginalFreeze',warm['freezeHash'],'-e','r344OriginalDatabase',warm['databaseIdentity'])
        log('reopened',coldtrace)
        cold=service_death_readback(warmtrace,coldtrace,before+b'\n'+home(),verify_native_log)
        marker(cold,source,True)
        summary['homeReturn']=True
        summary['reconnected']=cold['recoveryRequested']
        summary['warmProcess']=digest(warm['processEpoch'].encode())
        summary['coldProcess']=digest(cold['processEpoch'].encode())
        summary['databaseIdentity']=digest(warm['databaseIdentity'].encode())
        command('shell','am','force-stop',app)
        require(app not in shell('ps','-A'), 'PROCESS_ALIVE')
        local=dest/database
        files=shell('run-as',app,'ls','databases').splitlines()
        hashes={}
        for ext in ('','-wal','-journal'):
            if ext and database+ext not in files:
                continue
            src='databases/'+database+ext
            before=shell('run-as',app,'sha256sum',src).split()[0]
            file=dest/(database+ext)
            with file.open('xb') as out:
                subprocess.run([*adb,'exec-out','run-as',app,'cat',src],stdout=out,timeout=140,check=True)
            with file.open('rb') as f:
                hashes[database+ext]=hashlib.file_digest(f,'sha256').hexdigest()
            require(before==hashes[database+ext]==shell('run-as',app,'sha256sum',src).split()[0],
                    'COLD_DATABASE_CHANGED')
        summary['files']=hashes
        with closing(read_only(local)) as db:
            if clocked:
                summary['seed']=seed_receipts(db)
                require(summary['seed']==dict(rows=240,links=240,requests=1),'MISSING_R82_SEED')
            summary['readback']=audit(db,source,warm,cold)
            if clocked:
                durable=db.execute('SELECT count(*),count(DISTINCT unit),min(unit),max(unit) FROM su1_migration_unit_v2').fetchone()
                n=measurements[-1]['units']
                require(tuple(durable)==(n,n,0,n-1),'MIGRATION_CHANGED')
    finally:
        print('R35_DEATH',json.dumps(summary,sort_keys=True),flush=True)
    print('R35_CHECKED recovery',flush=True)
    return summary
