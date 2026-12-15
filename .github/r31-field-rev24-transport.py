"""Reopen isolated R24 instrumentation and bounded originals. No release credentials."""
from collections import Counter
from pathlib import Path
from hashlib import sha256
import base64, json, os, re, secrets, subprocess, sys, time, zipfile

PKG = 'com.starcore.research.r13.inspection'
RUNNER = 'com.ethk3.novaonepro.R30FaultAndroidRunner'
PREFIX = 'com.ethk3.novaonepro.'
SOURCE = Path('app-source')
ROOT = SOURCE / 'app/src/androidTest/java/com/ethk3/novaonepro'
def require(ok, message):
    if not ok:
        raise ValueError(message)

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


def copy_database(path, out):
    adb('shell', 'am', 'force-stop', PKG)
    require(PKG not in check_shell('ps','-A'), 'OWNER_BUSY')
    db = 'binance_k3_nova_one_pro_v57.db'
    names = check_shell('run-as',PKG,'ls','-1',path+'databases/').splitlines()
    require(db in names, 'NO_DATABASE')
    for suffix in ('','-wal','-shm'):
        name = db+suffix
        if name in names:
            file=path+'databases/'+name
            size=int(check_shell('run-as',PKG,'stat','-c','%s',file))
            require(0<=size<268435456,'DB_BUDGET')
            data=adb('exec-out','run-as',PKG,'cat',file)
            require(len(data)==size and check_shell('run-as',PKG,'sha256sum',file).split()[0]==sha256(data).hexdigest(),'DB_READBACK')
            (out/name).write_bytes(data)

def test_case(idx, out, summary, appdigest):
    import contextlib
    serial=adb('get-serialno').decode().strip()
    require(re.fullmatch(r'emulator-\d+',serial), 'VIRTUAL_DEVICE')
    sys.path.insert(0,str(SOURCE/'tools/r344'))
    from b04_realtime_cases import continuity_provider, NATIVE
    scope = ('R344-field-' if idx==0 else 'A30-exp-')+secrets.token_hex(10)
    kind='activity-stopped' if idx==0 else 'provider'
    obj=dict(sourceCommit=os.environ['SOURCE'],sourceTree=os.environ['TREE'],apkSha256=appdigest,
             case=kind,scope='ISOLATED_AVD_CONTROL_NO_RELEASE')
    method=NATIVE['activity-stopped'] if idx==0 else 'ProviderJourneyR24AndroidTest#receiveOwnRawZip'
    test=method.split('#')[-1]
    summary.update(test=method)
    started=time.monotonic_ns()
    sandbox='no_backup/r30-instrumentation/'+scope+'/'+PKG+'/' if idx==0 else ''
    cmd=['adb','-s',serial,'shell','am','instrument','-r','-w','-e','class',PREFIX+method,
         '-e','r30Sandbox',scope,'-e','field173Context',base64.urlsafe_b64encode(json.dumps(obj).encode()).decode()]
    extra=['-e','r31qRealService','true','-e','r24Source',os.environ['SOURCE'],'-e','r24Apk',appdigest]
    if idx == 1:
        extra += ['-e','r24MatrixExercise','true']
    try:
        with (continuity_provider(serial,out/'continuity.json') if idx==0 else contextlib.nullcontext(extra)) as options:
            cmd.extend(options)
            cmd.append(PKG+'.test/'+RUNNER)
            try:
                p=subprocess.run(cmd,capture_output=True,timeout=540 if idx==0 else 6780)
                raw=p.stdout+p.stderr
                rc=p.returncode
            except subprocess.TimeoutExpired as e:
                raw=(e.stdout or b'')+(e.stderr or b'')
                rc=-999
            (out/'android.log').write_bytes(raw)
            summary.update(elapsedMs=(time.monotonic_ns()-started)//1_000_000,adbExit=rc,raw=sha256(raw).hexdigest())
            codes=re.findall(rb'^INSTRUMENTATION_STATUS_CODE: (-?\d+)',raw,re.M)
            require(rc==0 and [c for c in codes if c!=b'2']==[b'1',b'0'] and
                    len(re.findall(rb'^INSTRUMENTATION_STATUS: test='+test.encode()+rb'\s*$',raw,re.M))==2 and
                    re.findall(rb'^INSTRUMENTATION_CODE: (-?\d+)',raw,re.M)==[b'-1'] and b'OK (1 test)' in raw and
                    not re.search(rb'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed',raw),'ORIGINAL_ASSERTION_FAILURE')
        if idx==0:
            d=json.loads((out/'continuity.json').read_bytes())
            require(d['configured'] and d['tlsRequests']>0 and len(d['responseIssues'])>=2,'NO_CONTINUITY')
            summary.update(received=len(d['responseIssues']))
        else:
            log=adb('logcat','-v','raw','-d','-s','R24AndroidArchive:I')
            (out/'service.log').write_bytes(log)
            matches=re.findall(rb'^verified job=([0-9a-f]{64}) bytes=([0-9]+) sha256=([0-9a-f]{64})\s*$',log,re.M)
            require(len(matches)==1,'ONE_JOB_ONLY')
            job,length,digest=[s.decode() for s in matches[0]]
            sys.path.insert(0,str(SOURCE/'tools/r344/testing/coverage'))
            from provider_restore_r24 import reopen,device_reader
            opened=reopen(device_reader(serial,job),out,job,int(length),digest)
            summary.update(job=job,bytes=opened['bytes'],zip=digest,volumes=len(opened['volumes']),
                           deliveryIndexSha256=opened['deliveryIndexSha256'])
    finally:
        (out/'system.txt').write_bytes(adb('logcat','-d','-v','threadtime','-t','5000'))
        copy_database(sandbox,out)
        summary.update(dbCopies={p.name:sha256(p.read_bytes()).hexdigest() for p in out.glob('*.db*')})

def run(idx):
    require(idx in (0,1), 'TRANSPORT_INDEX')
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
    if idx==1:
        for target in ('wifi','data'):
            adb('shell','svc',target,'disable')
        adb('shell','cmd','connectivity','airplane-mode','enable')
        require(check_shell('settings','get','global','airplane_mode_on')=='1','AIRPLANE_MODE')
    for path in (apk, test):
        require(b'Success' in adb('install','-t','--no-streaming',str(path)), 'INSTALL')
    appdigest = installed(PKG, apk)
    testdigest = installed(PKG+'.test', test)
    require('versionCode=577311306 ' in check_shell('dumpsys','package',PKG), 'VERSION')
    adb('shell','pm','grant',PKG,'android.permission.POST_NOTIFICATIONS')
    summary = dict(scope='W10_TRANSPORT_INSPECTION_ONLY',source=identity['source_commit'],tree=identity['source_tree'],
                   installed=appdigest,tests=testdigest,run=os.environ['GITHUB_RUN_ID'],attempt=os.environ['GITHUB_RUN_ATTEMPT'],
                   case=idx,independentFuture=False,releaseAccepted=False,realDevice=False)
    summary['ok']=False
    try:
        test_case(idx,out,summary,appdigest)
        require(installed(PKG,apk)==appdigest and installed(PKG+'.test',test)==testdigest, 'APK_CHANGED')
        summary['ok']=True
    finally:
        (summaries/f'android-{idx}.json').write_text(json.dumps(summary,sort_keys=True))

if __name__=='__main__':
    run(int(sys.argv[1]))
