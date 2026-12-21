"""Fresh API 34 Android checks. Closed, non-release R24 application only.
No controls with a nonempty prerequisite can be accepted through this runner.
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
SHARDS = 2
OWNER = {
    'PairedAuthorityR24AndroidTest': 'owner fixture',
    'SealedOwnerR24AndroidTest': 'owner fixture',
}
SPECIAL = {
    'OriginalGateR24AndroidTest': 'requires original gate authority, distinct from the mandatory inspection refusal',
    'DeviceJourneysR24AndroidTest': 'separate signed owner capture',
    'OverlayPopulationR24AndroidTest': 'two original installed package versions required',
    'ProviderJourneyR24AndroidTest': 'dedicated real service and URI transport readback',
    'WriterDrainR24AndroidTest': 'committed original fault spool required',
    'r952.HistoryContinuationR24AndroidTest': 'original partial history database required',
    'r952.TrainingOwnerR24AndroidTest': 'original open and learned databases required',
    'strategyv2.RecordedKernelR24AndroidTest': 'recorded original JSON required'
}
def require(ok, message):
    if not ok:
        raise ValueError(message)

def catalog():
    owned = []
    special = {}
    independent = []
    for path in sorted(ROOT.rglob('*R24*Test.java')):
        name = path.relative_to(ROOT).with_suffix('').as_posix().replace('/', '.')
        code = path.read_text(encoding='utf-8')
        methods = sorted(re.findall(r'@(?:org.junit.)?Test\b(?:\([^)]*\))?\s*(?:@SuppressWarnings\("[^"]+"\)\s*)?public\s+(?:final\s+)?void\s+(\w+)\s*\(', code))
        require(len(methods) == len(re.findall(r'@(?:org.junit.)?Test\b', code)) == len(set(methods)), 'TEST_PARSE_'+name)
        if not methods:
            require(name in OWNER, 'NEW_FIXTURE_'+name)
            owned.append(name)
        elif name in SPECIAL:
            special[name] = dict(reason=SPECIAL[name], methods=methods)
        else:
            independent.append(dict(name=name, methods=methods, source=sha256(path.read_bytes()).hexdigest()))
    require(set(owned) == set(OWNER) and set(special) == set(SPECIAL) and len(independent) >= 190, 'SOURCE_INVENTORY')
    # Disperse same-package slow cases, keep class bundles intact and stable.
    independent.sort(key=lambda r: sha256(r['name'].encode()).digest())
    return independent, special

NATIVE = {'AfterWriterR24AndroidTest', 'strategyv2.OnlineStructureR24AndroidTest',
          'strategyv2.RegisteredLiveR24AndroidTest', 'strategyv2.ObserverAllocationR24AndroidTest',
          'strategyv2.LateRejectionR24AndroidTest'}

def read_events(raw, name, expected, context):
    if not isinstance(raw, str):
        raw = raw.decode('utf-8', 'replace')
    started, ended, codes = [], [], []
    active = method = cls = entry = None
    position = 0
    def bad():
        return False, 'UNEXPECTED_EVENT', started, ended, codes
    for line in raw.splitlines():
        if line.startswith('INSTRUMENTATION_STATUS: test='):
            if method is not None: return bad()
            method = line.split('=',1)[1]
        elif line.startswith('INSTRUMENTATION_STATUS: class='):
            if cls is not None: return bad()
            cls = line.split('=',1)[1]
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
            if code == 2:
                if (entry is None or method or cls or active is None or
                        name not in NATIVE or position >= 3): return bad()
                kind, row = entry
                if not isinstance(row, dict) or any(row.get(k) != v for k,v in context.items()): return bad()
                if position == 1:
                    data, values = row.get('dataScope'), row.get('readback')
                    if (kind != 'field173Readback' or not isinstance(data,dict)
                            or data.get('role') != 'ENGINEERING_SYNTHETIC'
                            or not data.get('databaseIdentity')
                            or not isinstance(values,dict) or not values): return bad()
                else:
                    if kind != 'field173Event' or row.get('event') != ('CASE_ENTER' if position == 0 else 'CASE_ASSERTIONS_COMPLETE'): return bad()
                    if position == 2 and (row.get('status') != 'PASS' or
                            type(row.get('assertionCount')) is not int or row['assertionCount'] <= 0): return bad()
                entry = None
                position += 1
                continue
            if cls != PREFIX+name or method not in expected or entry is not None: return bad()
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
    clean = codes == ([1,2,2,2,0] if name in NATIVE else [1,0])*len(expected) and started == ended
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
    tested={'FrozenRecipePlotR24AndroidTest','FrozenPlotR24AndroidTest','FormulaPlotR24AndroidTest','FormulaEmptyR24AndroidTest'}
    rows=[r for r in independent if r['name'] in tested]
    require(len(rows)==4,'VIEW_ROSTER')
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
    # Fresh guest only. Exercise both the standard and narrow phone layouts.
    viewport='800x1480' if idx==0 else '640x1280'
    fontsize='1.0' if idx==0 else '1.25'
    adb('shell','wm','size',viewport)
    adb('shell','wm','density','332')
    adb('shell','settings','put','system','font_scale',fontsize)
    require(viewport in check_shell('wm','size') and '332' in check_shell('wm','density'),'LAYOUT')
    require(float(check_shell('settings','get','system','font_scale'))==float(fontsize),'FONT_SCALE')
    for path in (apk, test):
        require(b'Success' in adb('install','-t','--no-streaming',str(path)), 'INSTALL')
    appdigest = installed(PKG, apk)
    testdigest = installed(PKG+'.test', test)
    require(appdigest == 'f6e48705222d4f577eb04870a7925a7e9641a0088707030e7793af38f322fe86' and testdigest == '50da09d1fbf03d91fd15976c1a1ee802d84bb3a2bd6d2aefaed36974e9fabb69', 'SOURCE_BUILD_PIN')
    require('versionCode=577311332 ' in check_shell('dumpsys','package',PKG), 'VERSION')
    evidence = dict(scope='W10_CONTROLLED_VIEW_DRAWS_ONLY', source=identity['source_commit'], tree=identity['source_tree'],
                    installed=appdigest, tests=testdigest, shard=idx, shards=SHARDS, run=os.environ['GITHUB_RUN_ID'],
                    attempt=os.environ['GITHUB_RUN_ATTEMPT'], registered=rows, viewport=viewport,fontScale=fontsize, separate=special, fixtures=OWNER, results=[],
                    independentFuture=False, releaseAccepted=False, realDevice=False)
    dest = summaries/f'android-{idx}.json'
    dest.write_text(json.dumps(evidence, sort_keys=True))
    errors = []
    for item in rows:
        name = item['name']
        require(check_shell('settings','get','global','airplane_mode_on')=='1','AIRPLANE_MODE_CHANGED')
        nonce = 'R24-'+secrets.token_hex(16)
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
        if not ok:
            errors.append(name)
            frames = re.findall(rb'\bat com\.ethk3\.novaonepro\.[a-zA-Z0-9_$\.]+\([a-zA-Z0-9_$]+\.java:\d+\)', raw)
            for line in frames[:3]: print(line.decode(), flush=True)
            (out/(name+'.system')).write_bytes(adb('logcat','-t','1000','-v','threadtime'))
        result = dict(name=name, rawSha256=sha256(raw).hexdigest(), reason=reason, elapsedMs=elapsed,
                      adbExit=code, started=started, ended=ended, statusCodes=codes, ok=ok)
        if ok and name in {'FormulaPlotR24AndroidTest','FormulaEmptyR24AndroidTest','FrozenPlotR24AndroidTest','FrozenRecipePlotR24AndroidTest'}:
            pictures={
                'FrozenPlotR24AndroidTest': ('model-observation','model-settlement'),
                'FrozenRecipePlotR24AndroidTest': ('model-graph',),
                'FormulaEmptyR24AndroidTest': ('empty-formal',),
                'FormulaPlotR24AndroidTest': ('detail','history','missing-real')
            }
            # These bitmaps are the controlled view draws written by the test.
            # No screen capture. Only seven test-owned view drawings from this fresh
            # inspection app are eligible. The Activity uses the app cache directly.
            result['controlledViews']={}
            for label in pictures[name]:
                file='isolated-account-'+label+'.png'
                path='cache/'+file
                try:
                    data=adb('exec-out','run-as',PKG,'cat',path)
                    if data[:8]!=b'\x89PNG\r\n\x1a\n' or len(data)>5000000: raise ValueError(file)
                    (out/file).write_bytes(data)
                    result['controlledViews'][file]=sha256(data).hexdigest()
                except (subprocess.SubprocessError,ValueError):
                    result['controlledViews'][file]='UNAVAILABLE'
        evidence['results'].append(result)
        dest.write_text(json.dumps(evidence,sort_keys=True))
        print('finish',name,reason,len(started),len(ended),elapsed,flush=True)
    evidence['reopened'] = installed(PKG,apk)
    require(installed(PKG+'.test',test)==testdigest,'TEST_APK_CHANGED')
    evidence['failed'] = errors
    dest.write_text(json.dumps(evidence,sort_keys=True))
    require(not errors,'ANDROID_FAILURES_'+str(len(errors)))
    paths=[out/f for r in evidence['results'] for f in r.get('controlledViews',{})]
    require(len(paths)==7 and all(p.is_file() for p in paths),'VIEW_BYTES_MISSING')

if __name__ == '__main__':
    if sys.argv[1]=='--catalog':
        independent,special=catalog()
        print(len(independent),sum(len(r['methods']) for r in independent),len(special),sum(len(r['methods']) for r in special.values()))
    else: run(int(sys.argv[1]))
