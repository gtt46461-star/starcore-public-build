"""Fresh API 34 Android checks. Closed, non-release R24 application only.
An isolated shadow-only fixture crosses exactly two instrumentation processes. No network, financial or release use.
"""
from collections import Counter
from pathlib import Path
from hashlib import sha256
import base64, json, os, re, secrets, subprocess, sys, time, zipfile

PKG = 'com.starcore.research.r13.inspection'
RUNNER = 'com.ethk3.novaonepro.R30FaultAndroidRunner'
PREFIX = 'com.ethk3.novaonepro.'
SOURCE = Path('app-source')
ROOT = SOURCE / 'app/src/androidTest/java/com/ethk3/novaonepro'
SHARDS = 3
OWNER = {}
SPECIAL = {}
EXISTING = [
  [
    "R344B09QualificationNativeTest",
    "captureInspectionShadowAtOriginalSettlementForRestart"
  ],
  [
    "R343RealAuthorityInstrumentedTest",
    "r343_034_user_disabled_rejects_real"
  ],
  [
    "R343RealAuthorityInstrumentedTest",
    "r343_034_expired_original_rejects_real"
  ],
  [
    "R344B09QualificationNativeTest",
    "reopenInspectionShadowAfterProcessRestartAndRetrySameIssue"
  ],
  [
    "R30DecisionChainAndroidTest",
    "correctionRevokesAndNextAuthorityReadRejectsWithinFiveSeconds"
  ],
  [
    "R344B09QualificationNativeTest",
    "originalCalibrationAndSettlementFencesRejectCrossedIdentity"
  ],
  [
    "R344B09QualificationNativeTest",
    "originalR27CalendarAndModernPublisherRejectMissingEvidence"
  ],
  [
    "R344B09QualificationNativeTest",
    "registryReadbackKeepsFailureReasonsAndNeverGrantsReal"
  ]
]
FIRST = '#'.join(EXISTING[0])
SECOND = '#'.join(EXISTING[3])
FENCES = '#'.join(EXISTING[5])
DISABLED = '#'.join(EXISTING[1])
EXPIRED = '#'.join(EXISTING[2])
PURE_LOGIC = {FENCES}
NATIVE = {name+'#'+method for name,method in EXISTING if name!='R30DecisionChainAndroidTest'}
def expected_role(name):
    if name in (FIRST,SECOND):return "ENGINEERING_SHADOW_RESTART"
    if name in (DISABLED,EXPIRED):return "SYNTHETIC_SU2_ORIGINAL_AUTHORITY"
    return "ENGINEERING_SYNTHETIC"

def valid_scope(name,data,values):
    if not isinstance(values,dict) or not values:return False
    if name==FENCES:
        return (data==dict(role="ENGINEERING_SYNTHETIC",target=None,cutoff=None,databaseIdentity=None,
                      notApplicableReason="temporary isolated in-memory clock and exact terminal original")
                and values==dict(scheduledPredrawFence="EARLY_VISIBLE_BASE_ACCEPTED_AND_LATE_OR_DIRTY_BASE_REJECTED",
                                terminalFence="WRONG_TRADE_WRONG_LABEL_AND_DUPLICATE_K3_REJECTED"))
    if not isinstance(data.get('databaseIdentity'),str) or not data['databaseIdentity'].strip():return False
    if name in (DISABLED,EXPIRED):
        return (values.get('injectedBoundary')==('USER_DISABLED' if name==DISABLED else 'EXPIRED_CERTIFICATE')
                and values.get('action') not in ('BET',None) and values.get('canonicalRealReceipts')==0)
    if name in (FIRST,SECOND):
        keys=('target','prediction','history','k3','settlement','terminalAt','processId','actual','position','settledAt')
        if not all(k in values and values[k] not in ('',None) for k in keys):return False
        if name==FIRST and values.get('gate')!='RELEASE_BOUNDARY':return False
        nums=values['k3']
        return (values.get('formalRows')==0 and values['target']==data.get('target')=='202610310241'
                and values['actual']==values['position'] and 1<=values['position']<=10
                and isinstance(nums,list) and len(set(nums))==len(nums)==3 and all(1<=n<=10 for n in nums)
                and min(values['settledAt'],values['terminalAt'])>=data.get('cutoff')>0
                and all(re.fullmatch('[0-9a-f]{64}',values[k]) for k in ('prediction','history','settlement')))
    return True

def require(ok, message):
    if not ok:
        raise ValueError(message)

def catalog():
    rows = []
    for name, method in EXISTING:
        # Two historical files live one directory above their declared Java package.
        exact = {'r952.R344B06TrainingNativeTest': 'R344B06TrainingNativeTest.java',
                 'strategyv2.R344B07EvolutionNativeTest': 'R344B07EvolutionNativeTest.java'}
        file = ROOT / exact.get(name, name.replace('.', '/')+'.java')
        content = file.read_bytes()
        text = content.decode('utf-8')
        packages = re.findall(r'(?m)^\s*package\s+([A-Za-z0-9_.]+)\s*;', text)
        require(len(packages)==1 and packages[0]+'.'+file.stem==PREFIX+name,'PACKAGE_DECLARATION')
        require(len(re.findall(r'\bclass\s+'+re.escape(file.stem)+r'\b',text))==1,'CLASS_DECLARATION')
        require(len(re.findall(r'@Test\s+public void '+method+r'\s*\(', content.decode('utf-8')))==1,'TEST_REGISTRATION')
        rows.append(dict(name=name+'#'+method,methods=[method],source=sha256(content).hexdigest()))
    require(len(rows)==len(set(r['name'] for r in rows))==8,'METHOD_COUNT')
    return rows,SPECIAL

OWNER_FIVE="r952.R344B06TrainingNativeTest#runtimeOwnerTrainsAndFreezesIndependentFamilies"
FAMILIES={'LINEAR','LOGISTIC','NEURAL','TREE','FREQUENCY'}
def owner_update(progress,entry):
    name,row=entry
    if not isinstance(row,dict):return False
    phase=progress['phase']
    if name=='r344B06SchemaPreparation':
        if phase!=0 or set(row)!={'elapsedMs','state'} or not isinstance(row['state'],str):return False
        if type(row['elapsedMs'])!=int or row['elapsedMs']<=progress['last']:return False
        progress['last']=row['elapsedMs']
    elif name=='r344B06SchemaCommitted':
        if phase!=0 or row.get('domain')!='LEGACY' or row.get('step')!='LEGACY_MAIN_CHAIN_R31_V1' or row.get('status')!='COMPLETED':return False
        if not re.fullmatch('[a-f0-9]{64}',str(row.get('schemaHash'))) or row.get('revision')!=2:return False
        if any(type(row.get(k))!=int or row[k]<0 for k in ('faultRows','writerReceiptRows','elapsedMs')) or row['elapsedMs']<progress['last']:return False
        progress.update(phase=1,schema=row)
    elif name=='r344B06OwnerTasks':
        if phase!=1 or row!={'count':5}:return False
        progress['phase']=2
    elif name=='r344B06OwnerState':
        if phase not in (2,3,4) or not isinstance(row.get('writer'),dict):return False
        if any(not isinstance(row.get(k),str) for k in FAMILIES|{'schemaStatus','r344_development_admission','r344_runtime_training_admission','r344_lane13_training_admission','r344_director_train_admission','r912_research_continuity_status'}):return False
        progress.update(phase=4 if phase==4 else 3,state=row)
    elif name=='r344B06Competition':
        if phase!=3 or type(row.get('elapsedMs'))!=int or row['elapsedMs']<120000 or not {'writer','poolBefore','poolAfter'}<=row.keys():return False
        progress['phase']=4
    else:return False
    return True
def owner_readback(progress,values):
    if progress['phase']<3 or progress['schema']!=values.get('legacySchemaPreparation'):return False
    ids,t=values.get('ownerTaskByFamily'),values.get('trainOwner')
    if not isinstance(ids,dict) or set(ids)!=FAMILIES or not isinstance(t,dict):return False
    if not all(re.fullmatch('[a-f0-9]{64}',str(k)) for k in ids.values()) or len(set(ids.values()))!=5:return False
    if t.get('real')!=0 or t.get('certificate')!=0 or t.get('shortSliceRetainedSubslot') is not True:return False
    if not isinstance(t.get('models'),dict) or set(t['models'])!=FAMILIES or set(t.get('claims',{}))!=set(ids.values()):return False
    for family,task in ids.items():
        row=t['models'][family]
        if not isinstance(row,dict) or row.get('task')!=task or not progress['state'][family].startswith("COMPLETED|"):return False
        if not all(re.fullmatch('[a-f0-9]{64}',str(row.get(k))) for k in ('artifact','model','input','protocol','weights','receipt','validation','tape')):return False
    return True

def read_events(raw, name, expected, context):
    if not isinstance(raw, str):
        raw = raw.decode('utf-8', 'replace')
    started, ended, codes = [], [], []
    active = method = cls = entry = None
    position = 0
    progress=dict(phase=0,last=-1)
    def bad():
        return False, 'UNEXPECTED_EVENT', started, ended, codes
    for line in raw.splitlines():
        if line.startswith('INSTRUMENTATION_STATUS: test='):
            if method is not None: return bad()
            method = line.split('=',1)[1]
        elif line.startswith('INSTRUMENTATION_STATUS: class='):
            if cls is not None: return bad()
            cls = line.split('=',1)[1]
        elif line.startswith('INSTRUMENTATION_STATUS: r344B06'):
            if entry is not None or name!=OWNER_FIVE or active is None or position!=1 or method or cls:return bad()
            try:
                kind, text=line[len('INSTRUMENTATION_STATUS: '):].split('=',1)
                entry=(kind,json.loads(text))
            except ValueError:return bad()
        elif line.startswith('INSTRUMENTATION_STATUS: field173'):
            if entry is not None or name not in NATIVE: return bad()
            try:
                kind, item = line[len('INSTRUMENTATION_STATUS: '):].split('=', 1)
                entry = (kind, json.loads(item))
            except ValueError:
                return bad()
        elif line.startswith('INSTRUMENTATION_STATUS_CODE: '):
            try:
                code = int(line.split(': ')[1])
            except ValueError:
                return bad()
            codes.append(code)
            if code==63:
                if name!=OWNER_FIVE or entry is None or active is None or position!=1 or method or cls or not owner_update(progress,entry):return bad()
                entry=None
                continue
            if code == 2:
                if (entry is None or method or cls or active is None or
                        name not in NATIVE or position >= 3): return bad()
                kind, row = entry
                if not isinstance(row, dict) or any(row.get(k) != v for k,v in context.items()): return bad()
                if position == 1:
                    data, values = row.get('dataScope'), row.get('readback')
                    if (kind != 'field173Readback' or not isinstance(data,dict)
                            or data.get('role') != expected_role(name)
                            or not valid_scope(name,data,values)
                            or not isinstance(values,dict) or not values): return bad()
                    if name==OWNER_FIVE and not owner_readback(progress,values):return bad()
                else:
                    if kind != 'field173Event' or row.get('event') != ('CASE_ENTER' if position == 0 else 'CASE_ASSERTIONS_COMPLETE'): return bad()
                    if position == 2 and (row.get('status') != 'PASS' or
                            type(row.get('assertionCount')) is not int or row['assertionCount'] <= 0 or
                            (name in PURE_LOGIC and row['assertionCount']!=2)): return bad()
                entry = None
                position += 1
                continue
            if cls != PREFIX+name.split("#")[0] or method not in expected or entry is not None: return bad()
            if code == 1:
                if active is not None: return bad()
                active = method
                position = 0
                started.append(method)
            else:
                if method != active: return bad()
                if code == 0 and name in NATIVE and position != 3: return bad()
                ended.append(method)
                active = None
            method = cls = None
    exact = sorted(started) == sorted(ended) == sorted(expected)
    if any(x is not None for x in (entry, method, cls, active)): return bad()
    clean = [code for code in codes if code!=63] == ([1,2,2,2,0] if name in NATIVE else [1,0])*len(expected) and started == ended
    done = re.findall(r'^OK \((\d+) tests?\)\s*$', raw, re.M) == [str(len(expected))]
    terminated = re.findall(r'^INSTRUMENTATION_CODE: (-?\d+)\s*$', raw, re.M) == ['-1']
    if not exact: reason = 'PARTIAL'
    elif not clean: reason = 'FAILED_OR_SKIPPED'
    elif not done or not terminated or any(s in raw for s in ('FAILURES!!!','INSTRUMENTATION_FAILED','Process crashed')): reason = 'INCOMPLETE'
    else: reason = 'OK'
    return reason == 'OK', reason, started, ended, codes

def adb(*args, timeout=180):
    return subprocess.run(['adb',*args], capture_output=True, timeout=timeout, check=True).stdout

def check_shell(*args):
    return adb('shell',*args).decode().strip()

def installed(app, target):
    remote = check_shell('pm','path',app)
    require(re.fullmatch(r'package:/data/app/[^ \n]+/base.apk',remote), 'PACKAGE_PATH')
    data = adb('exec-out','cat',remote[8:])
    require(data == target.read_bytes(), 'APK_READBACK')
    return sha256(data).hexdigest()

def run(idx):
    require(0<=idx<SHARDS, 'SHARD_INDEX')
    independent, special = catalog()
    rows = independent[idx::SHARDS]
    base = Path(os.environ['RUNNER_TEMP'])/'bundle'
    out = Path('private')
    out.mkdir()
    summaries = Path('summaries')
    summaries.mkdir()
    apk = base/'inspection.apk'
    test = base/'instrument.apk'
    with zipfile.ZipFile(apk) as z:
        require(z.testzip() is None, 'APK_CRC')
        identity = json.loads(z.read('assets/diagnostics/build-identity-r334.json'))
    require(identity['source_commit']==os.environ['SOURCE'] and identity['source_tree']==os.environ['TREE']
            and identity['source_dirty'] is False and identity['inspectionOnly']['publishable'] is False, 'APK_SOURCE')
    require(check_shell('getprop','ro.boot.qemu')=='1' and check_shell('getprop','ro.build.version.sdk')=='34', 'REQUIRES_34_AVD')
    require(PKG not in check_shell('pm','list','packages'), 'FRESH_AVD_REQUIRED')
    for target in ('wifi','data'):
        adb('shell','svc',target,'disable')
    adb('shell','cmd','connectivity','airplane-mode','enable')
    require(check_shell('settings','get','global','airplane_mode_on')=='1','AIRPLANE_MODE')
    for path in (apk, test):
        require(b'Success' in adb('install','-t','--no-streaming',str(path)), 'INSTALL')
    appdigest = installed(PKG, apk)
    testdigest = installed(PKG+'.test', test)
    require('versionCode=577311328 ' in check_shell('dumpsys','package',PKG), 'VERSION')
    evidence = dict(scope='W10_EXISTING_TEST_METHODS_INSPECTION_ONLY', source=identity['source_commit'], tree=identity['source_tree'],
                    installed=appdigest, tests=testdigest, shard=idx, shards=SHARDS, run=os.environ['GITHUB_RUN_ID'],
                    attempt=os.environ['GITHUB_RUN_ATTEMPT'], registered=rows, separate=special, fixtures=OWNER, results=[],
                    independentFuture=False, releaseAccepted=False, realDevice=False)
    dest = summaries/f'android-{idx}.json'
    dest.write_text(json.dumps(evidence, sort_keys=True))
    errors = []
    restart_scope = None
    first = None
    for item in rows:
        name = item['name']
        require(check_shell('settings','get','global','airplane_mode_on')=='1','AIRPLANE_MODE_CHANGED')
        if name == SECOND:
            require(restart_scope is not None, 'MISSING_INITIAL_SCOPE')
            require(check_shell('settings','get','global','airplane_mode_on')=='1','OFFLINE_RESTART')
            adb('shell','am','force-stop',PKG)
            require(not subprocess.run(['adb','shell','pidof',PKG],capture_output=True,timeout=45).stdout.strip(), 'OLD_PROCESS_STILL_RUNNING')
            nonce=restart_scope
        else:
            nonce = 'R24-'+secrets.token_hex(16)
            if name==FIRST:restart_scope=nonce
        obj = dict(sourceCommit=identity['source_commit'], sourceTree=identity['source_tree'], apkSha256=appdigest,
                   case=name, scope='R24_OFFLINE_AVD_INSPECTION_NOT_PUBLISHED')
        cmd = ['adb','shell','am','instrument','-w','-r','-e','class',PREFIX+name,
               '-e','r30Sandbox',nonce,'-e','field173Context',base64.urlsafe_b64encode(json.dumps(obj).encode()).decode(),
               PKG+'.test/'+RUNNER]
        start = time.monotonic_ns()
        print('begin',name,flush=True)
        try:
            p = subprocess.run(cmd, capture_output=True, timeout=2450)
            raw = p.stdout + p.stderr
            code = p.returncode
        except subprocess.TimeoutExpired as e:
            raw = (e.stdout or b'') + (e.stderr or b'')
            code = -999
            adb('shell','am','force-stop',PKG)
        elapsed = (time.monotonic_ns()-start)//1_000_000
        (out/(name+'.log')).write_bytes(raw)
        ok, reason, started, ended, codes = read_events(raw, name, item['methods'], obj)
        if code: ok, reason = False, 'ADB_TIMEOUT' if code == -999 else 'ADB_EXIT'
        if ok and name in (FIRST,SECOND):
            value=next(json.loads(x.split('=',1)[1])['readback'] for x in raw.decode().splitlines() if x.startswith('INSTRUMENTATION_STATUS: field173Readback='))
            if name==FIRST:first=value
            elif not first or first['processId']==value['processId'] or any(first[k]!=value[k] for k in ('target','prediction','history','k3','terminalAt','position','actual','settledAt','settlement','formalRows')):
                ok,reason=False,'RESTART_ORIGINAL'
        if not ok:
            errors.append(name)
            frames = re.findall(rb'\bat com\.ethk3\.novaonepro\.[a-zA-Z0-9_$\.]+\([a-zA-Z0-9_$]+\.java:\d+\)', raw)
            for line in frames[:3]: print(line.decode(), flush=True)
            (out/(name+'.system')).write_bytes(adb('logcat','-t','1000','-v','threadtime'))
        result = dict(name=name, rawSha256=sha256(raw).hexdigest(), reason=reason, elapsedMs=elapsed,
                      adbExit=code, started=started, ended=ended, statusCodes=codes, ok=ok)
        evidence['results'].append(result)
        dest.write_text(json.dumps(evidence,sort_keys=True))
        print('finish',name,reason,len(started),len(ended),elapsed,flush=True)
    evidence['reopened'] = installed(PKG,apk)
    require(installed(PKG+'.test',test)==testdigest,'TEST_APK_CHANGED')
    evidence['failed'] = errors
    dest.write_text(json.dumps(evidence,sort_keys=True))
    require(not errors,'ANDROID_FAILURES_'+str(len(errors)))

if __name__ == '__main__':
    if sys.argv[1]=='--catalog':
        independent,special=catalog()
        print(len(independent),sum(len(r['methods']) for r in independent),len(special),sum(len(r['methods']) for r in special.values()))
    else: run(int(sys.argv[1]))
