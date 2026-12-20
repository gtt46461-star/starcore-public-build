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
SHARDS = 3
OWNER = {}
SPECIAL = {}
EXISTING=[['R344B08MatrixNativeTest','currentGalleryRetainsDrawnGeometry'],
          ['R344B08MatrixNativeTest','historicalGalleryRetainsDrawnGeometry'],
          ['Field173ChartGalleryCapture','galleryRefreshPreservesOriginalSourceRows']]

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
    require(len(rows)==len(set(r['name'] for r in rows))==3,'METHOD_COUNT')
    return rows,SPECIAL


def gallery_record(raw, item, obj, nonce):
    name=item['name']
    geometry=name.startswith('R344B08MatrixNativeTest#')
    expected={'currentGalleryRetainsDrawnGeometry':'CURRENT',
              'historicalGalleryRetainsDrawnGeometry':'STALE_AND_MISSING',
              'galleryRefreshPreservesOriginalSourceRows':'PRESERVATION'}[item['methods'][0]]
    headers=[]
    events=[]
    for line in raw.decode('utf8','strict').splitlines():
        if line.startswith('INSTRUMENTATION_STATUS: '):
            k,sep,value = line.split(': ',1)[1].partition('=')
            if sep and (k.startswith('field173') or k.startswith('b08') or k in ('class','test')):
                require(not any(h==k for h,_ in headers),'DUPLICATE_STATUS')
                headers.append((k,value))
        elif line.startswith('INSTRUMENTATION_STATUS_CODE: '):
            events.append((int(line.split(': ',1)[1]),dict(headers)))
            headers=[]
    codes=[x[0] for x in events]
    text=raw.decode('utf8','strict')
    require(not headers and codes==([1,2,2,2,2,0] if geometry else [1,2,2,2,0]),'TERMINAL_STATUS')
    require(re.findall(r'(?m)^OK \((\d+) tests?\)\s*$',text)==['1'] and
            re.findall(r'(?m)^INSTRUMENTATION_CODE: (-?\d+)\s*$',text)==['-1'] and
            'FAILURES!!!' not in text and 'INSTRUMENTATION_FAILED' not in text,'TEST_EXECUTION')
    for index in [0,-1]:
        require(events[index][1]=={'test':item['methods'][0],'class':PREFIX+name.partition('#')[0]},'TEST_ID')
    data={}
    for i,kind in enumerate(['field173Event','field173Readback','field173Event'],1):
        row=events[i][1]
        require(set(row)=={kind},'EVENT_TYPE')
        entry=json.loads(row[kind])
        require(all(entry.get(k)==v for k,v in obj.items()),'TARGET_PIN')
        if i==1: require(entry.get('event')=='CASE_ENTER','OPEN_EVENT')
        if i==2: data=entry
        if i==3:
            require(entry.get('status')=='PASS' and entry.get('event')=='CASE_ASSERTIONS_COMPLETE' and
                    type(entry.get('assertionCount')) is int and entry['assertionCount']>0,'NO_ASSERTIONS')
            assertions=entry['assertionCount']
    scope=data['dataScope']
    r=data['readback']
    require(scope['role']=='SYNTHETIC' and scope['target']=='202610240025' and
            scope['cutoff']==1792772640000 and re.fullmatch('[0-9a-f-]{36}',scope['databaseIdentity']),'SCOPE')
    require(r['scope']=='SYNTHETIC_ANDROID_GALLERY_COLLECTION' and r['scenario']==expected
            and r['chartCount']==47 and r['logicalTableCount']==16,'COUNT')
    loc=r['galleryDirectory']
    suffix='Android/data/'+PKG+'/files/field173-galleries/'+nonce
    require(re.fullmatch('R343_[a-f0-9]{32}',nonce) and loc in
            ('/storage/emulated/0/'+suffix,'/sdcard/'+suffix),'SANDBOX')
    signal=None
    if geometry:
        g=events[4][1]
        require(set(g)=={'b08GeometrySha256'},'MISSING_GEOMETRY')
        signal=g['b08GeometrySha256']
    return expected,loc,scope['databaseIdentity'],assertions,r['gallerySha256'],signal,codes

CATALOG_PATH=SOURCE/'construction/plans/STARCORE_R34_3_REPAIR_20261126/coverage/chart_source_mapping_63.json'
def validate_files(directory, obj, record):
    expected,loc,identity,assertions,signal,g,codes=record
    payload=(directory/'gallery.json').read_bytes()
    require(sha256(payload).hexdigest()==signal,'GALLERY_DIGEST')
    m=json.loads(payload)
    require(m['sourceCommit']==obj['sourceCommit'] and m['scope']=='SYNTHETIC_ANDROID_GALLERY_COLLECTION'
            and m['scenario']==expected and m['databaseIdentity']==identity,'GALLERY_IDENTITY')
    charts=m['charts']
    tables=m['logicalTables']
    definition=json.loads(CATALOG_PATH.read_bytes())['objects']
    names={r['id'] for r in definition if r['category'] in ('researchCharts','legacyCharts')}
    require(len(charts)==len(names)==47 and {c['id'] for c in charts}==names,'CHART_SET')
    require(len(tables)==16 and {r['id'] for r in tables}=={'T%02d'%i for i in range(1,17)},'TABLE_SET')
    known={'gallery.json'}
    byid={}
    if g is not None:
        raw=(directory/'b08-geometry.json').read_bytes()
        require(sha256(raw).hexdigest()==g,'GEOMETRY_DIGEST')
        known.add('b08-geometry.json')
        measures=json.loads(raw)
        byid={a['id']:a for a in measures}
        require(len(measures)==47 and set(byid)==names,'GEOMETRY_SET')
    drawn=0
    for c in charts:
        k=c['id']
        fn=k+'.png'
        require(re.fullmatch('[A-Za-z0-9_-]{1,48}',k) and c['screenshotFile']==fn,'CHART_FILENAME')
        img=(directory/fn).read_bytes()
        require(img.startswith(b'\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR') and
                img.endswith(b'\x00\x00\x00\x00IEND\xaeB\x60\x82') and
                sha256(img).hexdigest()==c['screenshotSha256'],'CHART_PIXELS')
        known.add(fn)
        native=c['capture'].get('nativeDrawing')
        if native is not None: drawn+=1
        if byid:
            s=byid[k]
            require(s['screenshotSha256']==c['screenshotSha256']
                    and s.get('originalFrameHash')==c['sourceTrace'].get('frameHash'),'FRAME')
            if native is not None:
                require(s['source']==c['source'] and s['drawnDataElements']>0,'VISIBLE_PRIMITIVES')
            else: require(s.get('drawnDataElements') is None,'INVENTED_GEOMETRY')
    require({p.name for p in directory.iterdir()}==known,'FILES')
    require(drawn>0,'EMPTY_GALLERY')
    return dict(scenario=expected,chartCount=len(charts),logicalTables=len(tables),drawn=drawn,
                gallerySha256=signal,geometrySha256=g,assertions=assertions,statusCodes=codes)

def collect(out, obj, record):
    gallery=out/'gallery'
    gallery.mkdir()
    loc=record[1]
    def read(fn,limit):
        require(re.fullmatch('[A-Za-z0-9_-]{1,48}[.](png|json)',fn),'FILE_COMPONENT')
        source=loc+'/'+fn
        size=check_shell('wc','-c',source).split()[0]
        require(size.isdecimal() and 0<int(size)<=limit,'FILE_SIZE')
        data=adb('exec-out','cat',source,timeout=90)
        require(len(data)==int(size) and not (gallery/fn).exists(),'COMPLETE_FILE')
        (gallery/fn).write_bytes(data)
    read('gallery.json',4<<20)
    if record[5] is not None: read('b08-geometry.json',4<<20)
    raw=(gallery/'gallery.json').read_bytes()
    require(sha256(raw).hexdigest()==record[4],'GALLERY_SHA')
    charts=json.loads(raw)['charts']
    require(len(charts)==47,'CHART_COUNT')
    for c in charts:read(c['id']+'.png',8<<20)
    return validate_files(gallery,obj,record)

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
    require('versionCode=577311326 ' in check_shell('dumpsys','package',PKG), 'VERSION')
    evidence = dict(scope='W10_47_CHARTS_16_TABLES_SYNTHETIC_GALLERY_ONLY', source=identity['source_commit'], tree=identity['source_tree'],
                    installed=appdigest, tests=testdigest, shard=idx, shards=SHARDS, run=os.environ['GITHUB_RUN_ID'],
                    attempt=os.environ['GITHUB_RUN_ATTEMPT'], registered=rows, separate=special, fixtures=OWNER, results=[],
                    independentFuture=False, releaseAccepted=False, realDevice=False)
    dest = summaries/f'android-{idx}.json'
    dest.write_text(json.dumps(evidence, sort_keys=True))
    errors = []
    for item in rows:
        name = item['name']
        require(check_shell('settings','get','global','airplane_mode_on')=='1','AIRPLANE_MODE_CHANGED')
        nonce = 'R343_'+secrets.token_hex(16)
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
        result = dict(name=name, rawSha256=sha256(raw).hexdigest(), elapsedMs=elapsed,
                      adbExit=code, ok=False,context=obj,nonce=nonce)
        try:
            require(code==0,'ADB_EXIT')
            report=gallery_record(raw,item,obj,nonce)
            result['readback']=collect(out,obj,report)
            ok,reason=True,'PASS'
        except Exception as problem:
            errors.append(name)
            ok,reason=False,type(problem).__name__
            if isinstance(problem, ValueError) and re.fullmatch('[A-Z_]{2,48}',str(problem)):reason=str(problem)
            frames=re.findall(rb'\bat com\.ethk3\.novaonepro\.[a-zA-Z0-9_$\.]+\([a-zA-Z0-9_$]+\.java:\d+\)',raw)
            for frame in frames[:3]: print(frame.decode(),flush=True)
        result.update(ok=ok,reason=reason)
        evidence['results'].append(result)
        dest.write_text(json.dumps(evidence,sort_keys=True))
        print('finish',name,reason,elapsed,flush=True)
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
