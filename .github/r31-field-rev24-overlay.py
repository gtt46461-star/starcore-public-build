"""Original-certificate upgrade readback on one disposable offline emulator only."""
import datetime,hashlib,json,os,random,re,shutil,sqlite3,subprocess,sys,time,traceback,uuid,zipfile
from pathlib import Path

BASE='8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78'
SOURCE='0d40b3d5348fdee82417d97f502f279df466ceb4'
VERSION="R34.2-B12-2026-12-22-577311356"
APK=os.environ['OVERLAY_HASH']
OLD='4801b5db8315d55b284a1cb25765ed7040975f3bf51c08275c98270cfcd003be'
PACKAGE='com.starcore.research.r13'
DB='binance_k3_nova_one_pro_v57.db'
ROOT=Path(os.environ['RUNNER_TEMP'])
APP=Path(os.environ['GITHUB_WORKSPACE'])/'app-source'
BOOK=ROOT/'proof'
sys.path[:0]=[str(APP/'tools'/v) for v in ('r342','r33','r344')]
from b01_report_cases import instrument_command,verify_native_log
import upgrade_readback as rows

def digest(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def save(key,item):
    path=BOOK/(key+'.json')
    data=(json.dumps(item,ensure_ascii=False,sort_keys=True,indent=2)+'\n').encode()
    if path.exists():assert path.read_bytes()==data,key
    else:path.write_bytes(data)
    return item

def require(ok,name):
    if not ok:raise ValueError(name)

def milestone(key):
    print('UPGRADE_CHECK',key,flush=True)
    with (BOOK/'progress.jsonl').open('a') as f:
        f.write(json.dumps(dict(stage=key,atMs=time.time_ns()//1000000))+'\n')

def fixture(file):
    """Fill only the new disposable fixture before the first installation."""
    rng=random.Random(240294)
    since=datetime.datetime(2026,10,1,tzinfo=datetime.timezone(datetime.timedelta(hours=8)))
    population=[]
    # The original restoration tool restores only schema and two metadata tables.
    # Do not inherit a completed initializer for the intentionally absent UUID.
    # Change a new, never-installed staging copy only. APK 294 itself must assign it.
    require(file.resolve()==(ROOT/'field.db').resolve(),'STAGING_ONLY')
    with sqlite3.connect(file) as db:
        require(db.execute('SELECT count(*) FROM draws').fetchone()==(0,),'EMPTY_TEMPLATE_ONLY')
        require(db.execute("SELECT count(*) FROM app_state WHERE state_key='field-upgrade-fixture-history'").fetchone()==(1,),'TEMPLATE')
        require(db.execute("SELECT count(*) FROM r341_observation_database").fetchone()==(0,),'UNEXPECTED_IDENTITY')
        marker=('R341_OBSERVATION_SCOPE',3,'R342_OBSERVATION_SCOPE_APPEND_EFFECT_V3','COMPLETED')
        key=' FROM v57_schema_migration_journal_r926 WHERE domain=? AND revision=? AND step_id=? AND status=?'
        absent=db.execute('SELECT *'+key,marker).fetchall()
        require(len(absent)==1,'TEMPLATE_MIGRATION_CONTEXT')
        save('unrestored-initializer',dict(marker=marker,archiveObservation='SINGLETON_NOT_RESTORED',
             oldReceiptSha256=hashlib.sha256(json.dumps(absent).encode()).hexdigest()))
        db.execute('DELETE'+key,marker)
        require(db.execute('SELECT changes()').fetchone()==(1,),'TEMPLATE_MIGRATION_SUBSET')
        for i in range(5000):
            slot=since+datetime.timedelta(minutes=i)
            issue=slot.strftime('%Y%m%d')+'%04d'%(i%1440+1)
            opened=int(slot.timestamp()*1000)
            numbers=rng.sample(range(1,11),10)
            label='R815_DRAW_V2|'+issue+'|'+'|'.join(map(str,numbers))
            h=hashlib.sha256(label.encode()).hexdigest()
            population.append((issue,opened,h))
            db.execute('INSERT INTO draws(issue,open_time,fetch_time,source_line,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,'+
                       'raw_json,dirty,first_seen_at,draw_hash_version,draw_hash_v2) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)',
                       (issue,opened,opened+40,'ISOLATED_ENGINEERING_OVERLAY',*numbers,
                        json.dumps(dict(engineering=True,numbers=numbers,issue=issue)),0,opened+40,2,h))
        require(db.execute('PRAGMA quick_check').fetchone()==('ok',),'TEMPLATE_INTEGRITY')
    save('engineering',dict(origin='SYNTHETIC_PERMUTATIONS_IN_ARCHIVED_SCHEMA',uses=['UPGRADE'],
          installedBeforeFirstOpen=True,independentFuture=False,realSettlement=False,count=len(population),
          begin=population[0],end=population[-1],seed=240294,sha256=hashlib.sha256(json.dumps(population).encode()).hexdigest()))
    return population

def adb(serial,*args):
    require(serial==ui.DEVICE,'SERIAL')
    return ui.adb(*map(str,args),timeout=900).strip()
def shell(*args):
    return ui.adb('shell',*map(str,args),timeout=160).strip()
def read(path):
    return json.loads(shell('cat',path))
def identity(version,digest):
    package=shell('pm','list','packages','-U',PACKAGE)
    uid=re.search(r'^package:'+re.escape(PACKAGE)+r' uid:(\d+)$',package,re.M)
    require(uid,'UID')
    path=shell('pm','path',PACKAGE)
    require(re.fullmatch(r'package:/[a-zA-Z0-9/_=~+.-]+\.apk',path),'SINGLE_APK')
    installed=shell('sha256sum',path[8:]).split()[0]
    declared=int(re.search(r'\bversionCode=(\d+)',shell('dumpsys','package',PACKAGE))[1])
    require(installed==digest and declared==version,'INSTALLED_BYTES')
    require(shell('settings','get','global','airplane_mode_on')=='1','AIRPLANE')
    return dict(uid=int(uid[1]),apkSha256=installed,versionCode=declared,package=PACKAGE,path=path[8:],airplaneMode=True)

def diagnostic(blob):
    # Disclose predefined method and class names only.
    names=sorted(set(re.findall(rb'(?:j\$|java)(?:[./]util)?[./](?:function[./])?(?:Comparator|ToIntFunction|IntFunction|Function|ToLongFunction|LongFunction)(?:\$[-a-zA-Z0-9_]+)?|(?:comparingInt|thenComparing|reversed|NoSuchMethodError|NoClassDefFoundError|VerifyError|AbstractMethodError|IncompatibleClassChangeError|ClassNotFoundException|ExceptionInInitializerError)\b|(?:ResearchRetentionR30|SchemaDomainCoordinatorR926|ResearchRetentionStoreR30|DatabaseCoordinator|DbStore)\.java:[0-9]+',blob)))
    print('LIBRARY_DIAGNOSTIC',[d.decode()for d in names[:30]],flush=True)

def verify_marker(dbfile,expected,tag):
    with sqlite3.connect(dbfile.resolve().as_uri()+'?mode=ro',uri=True) as db:
        kv=dict(db.execute("SELECT state_key,state_value FROM app_state WHERE state_key IN ('field294-overlay-readback','r817_runtime_epoch_version','r817_runtime_epoch_at')"))
        require(kv.get('field294-overlay-readback')=='before-install','LOST_294_MARKER')
        if kv.get('r817_runtime_epoch_version')!=expected:
            diagnostic(ui.adb('logcat','-d',timeout=80).encode())
            raise ValueError('NO_RUNTIME_EPOCH')
        require(int(kv.get('r817_runtime_epoch_at','-1'))>0,'EPOCH_TIME')
        save('runtime-'+tag,kv)

def control(case,name):
    command=instrument_command(ui.DEVICE,'VivoReportOverlayTest#'+case,'R344-preservation-'+uuid.uuid4().hex,real=True)
    raw=subprocess.check_output(command,timeout=360)
    (BOOK/(name+'.log')).write_bytes(raw)
    try:
        verify_native_log(raw)
    except Exception:
        errors=ui.adb('logcat','-b','crash','-d',timeout=90).encode()
        # Public failure classes & app source file positions only.
        desc=sorted(set(re.findall(rb'(?:[a-zA-Z0-9_$.]+(?:Exception|Error)\b|[a-zA-Z0-9_$]+\.java:[0-9]+|INSTRUMENTATION_(?:FAILED|CODE: -?[0-9]+)|Process crashed)',raw+b'\n'+errors)))
        print('EMULATOR_READBACK_FAILED',name,[d.decode()for d in desc[:42]],flush=True)
        diagnostic(raw+b'\n'+errors)
        raise

def baseline(db,uid,tag='old-open'):
    directory='/data/user/0/'+PACKAGE+'/databases'
    shell('am','force-stop',PACKAGE);shell('mkdir','-p',directory)
    ui.adb('push',str(db),directory+'/'+DB,timeout=180)
    shell('chown','-R',str(uid)+':'+str(uid),directory)
    shell('restorecon','-RF',directory)
    control('previousVersionOpensThePreservedHistory',tag)
    require(identity(577311294,OLD)['uid']==uid,'BASELINE_UID')

def check_rows(file,expected,tag):
    with sqlite3.connect(file.resolve().as_uri()+'?mode=ro',uri=True) as db:
        a=list(db.execute('select issue,open_time,draw_hash_v2 from draws order by issue'))
        save(tag+'-rows',a)
        require(a==expected,'DRAW_POPULATION_CHANGED_'+tag)
        n=db.execute('select count(*) from trades').fetchone()[0];require(n==0,'TEST_CAN_NEVER_TRADE')
        identities=list(db.execute('SELECT singleton,identity FROM r341_observation_database'))
        save(tag+'-identity',dict(rows=identities,scope='STAGED_ANDROID_DATABASE'))
        require(len(identities)==1 and identities[0][0]==1 and uuid.UUID(identities[0][1]).version==4,'UNASSIGNED_DB_IDENTITY_'+tag)
    return digest(BOOK/(tag+'-rows.json'))

def previous_overlay(before,expected,first,new):
    # A second, fresh installation of the delivered overlay in the same
    # disposable offline emulator. The primary 294 proof is already closed.
    require(re.fullmatch('emulator-[0-9]+',ui.DEVICE) and shell('getprop','ro.kernel.qemu')=='1'
            and shell('getprop','ro.build.version.sdk')=='34','PREVIOUS_EMULATOR')
    old=ROOT/'prior-verified'/'STARCORE-577311354-overlay-2b91a9536cee.apk'
    sha='e1e4f077a796a01a82de47e79f14baf630c6d617894389683151e46ace86830f'
    require(digest(old)==sha and digest(new)==APK,'PREVIOUS_DIGEST')
    require(shell('settings','get','global','airplane_mode_on').strip()=='1','OFFLINE_RELAY')
    milestone('fresh-disposable-294-to-354-to-current')
    origin=ROOT/'previous294.apk'
    require(digest(origin)==OLD,'BASELINE_DIGEST')
    require('Success' in ui.adb('install',str(origin),timeout=240),'PRISTINE_RELAY')
    require('Success' in ui.adb('install','-t',str(ROOT/'control294/tests.apk'),timeout=150),'RELAY_TEST_APK')
    uid=identity(577311294,OLD)['uid']
    # An independent 294 instance has a new database identity assigned
    # by the app. Preserve that identity across both actual upgrades.
    baseline(ROOT/'field.db',uid,'relay-old-open')
    prior=rows.capture(adb,ui.DEVICE,ROOT/'relay-294',PACKAGE,DB)
    require(check_rows(prior,expected,'prior-source')==first,'PRIOR_SEED_ROWS')
    with sqlite3.connect(prior.resolve().as_uri()+'?mode=ro',uri=True) as db:
        require(db.execute("SELECT state_value FROM app_state WHERE state_key='field294-overlay-readback'").fetchone()==('before-install',),'PRIOR_SEED_MARKER')
        require(db.execute("SELECT state_value FROM app_state WHERE state_key='r817_runtime_epoch_version'").fetchone()[0].endswith('577311294'),'PRIOR_SEED_VERSION')
    require('Success' in ui.adb('install','-r',str(old),timeout=180),'PRIOR_VERIFICATION_INSTALL')
    def ordinary(label,version,stamp,hash256):
        milestone('previous-verification-'+label)
        shell('am','force-stop',PACKAGE)
        shell('logcat','-c')
        run=shell('am','start','-W','-n',ui.ACTIVITY)
        require('Status: ok' in run and 'Error:' not in run,'PREVIOUS_UI')
        elapsed=re.search(r'TotalTime: (\d+)',run)
        time.sleep(35)
        require(identity(version,hash256)['uid']==uid,'PREVIOUS_UID')
        require(shell('pidof',PACKAGE).isdigit() and PACKAGE in shell('dumpsys','window','windows'),'PREVIOUS_WINDOW')
        require('Process: '+PACKAGE not in ui.adb('logcat','-b','crash','-d',timeout=90),'PREVIOUS_CRASH')
        path=rows.capture(adb,ui.DEVICE,ROOT/label,PACKAGE,DB)
        verify_marker(path,stamp,label)
        require(check_rows(path,expected,label)==first,'PREVIOUS_ROWS')
        return path,int(elapsed[1]) if elapsed else None
    prev,t1=ordinary('prior-open',577311354,'R34.2-B12-2026-12-22-577311354',sha)
    require(rows.verify(prior,prev)['databaseIdentity'],'PRIOR_MARKER')
    require('Success' in ui.adb('install','-r',str(new),timeout=180),'PRIOR_OVERLAY_COVER')
    next_db,t2=ordinary('prior-upgrade',577311356,VERSION,APK)
    verified=rows.verify(prev,next_db)
    require(verified['databaseIdentity'] and verified['tables']['draws']['originalRows']==len(expected)
            and verified['tables']['draws']['missingRows']==0,'PRIOR_PRESERVATION')
    return dict(previousVersion=577311354,previousSha256=sha,nextVersion=577311356,nextSha256=APK,
                uidPreserved=True,databaseIdPreserved=True,rows=len(expected),drawDigest=first,trades=0,
                ordinaryLaunchMs=[t1,t2],adbInstallReplace=True,offlineEmulator=True)

def campaign():
    global ui
    import report_ui_driver as ui
    require(__debug__ and re.fullmatch('emulator-[0-9]+',ui.DEVICE) and shell('getprop','ro.kernel.qemu')=='1' and
            shell('getprop','ro.build.version.sdk')=='34','DISPOSABLE_34_ONLY')
    milestone('initial')
    probe=instrument_command(ui.DEVICE,'VivoReportOverlayTest#overlayReadsThePreviousWrite','R344-preservation-check',real=True)
    require(probe[-1].startswith(PACKAGE+'.test/'),'PROBE_RUNNER')
    old=ROOT/'previous294.apk';new,=(ROOT/'delivery').glob('*.apk')
    require(digest(new)==APK and digest(old)==OLD,'GITHUB_SIGNED_INPUT')
    ui.adb('root');ui.adb('wait-for-device')
    shell('cmd','connectivity','airplane-mode','enable');shell('svc','wifi','disable');shell('svc','data','disable')
    shell('wm','size','480x850');shell('wm','density','195')
    shell('settings','put','system','screen_off_timeout','7200000')
    shell('svc','power','stayon','true')
    template=ROOT/'field.db'
    # Both the source evidence and the untouched reconstruction are retained.
    shutil.copyfile(template,ROOT/'unmodified-archive-template.db')
    db=template
    expected=fixture(db)
    require('Success' in ui.adb('install',str(old),timeout=240),'PRISTINE_294')
    require('Success' in ui.adb('install','-t',str(ROOT/'control294/tests.apk'),timeout=150),'BASELINE_TEST_APK')
    a=save('old-installed',identity(577311294,OLD))
    baseline(db,a['uid'])
    before=rows.capture(adb,ui.DEVICE,ROOT/'before',PACKAGE,DB)
    first=check_rows(before,expected,'before')
    require(next(sqlite3.connect(before).execute("select state_value from app_state where state_key='r817_runtime_epoch_version'"))[0].endswith('577311294'),'OLD_VERSION')
    milestone('cover-install')
    require('Success' in ui.adb('install','-r',str(new),timeout=150),'NONEMPTY_DIRECT_UPGRADE')
    # Launch without instrumentation. The app must write its new runtime version itself.
    milestone('ordinary-ui-before-any-instrumented-open')
    shell('logcat','-c')
    start=shell('am','start','-W','-n',ui.ACTIVITY)
    require('Status: ok' in start and 'Error:' not in start,'CLEAN_LAUNCH')
    time.sleep(23)
    diagnostic(ui.adb('logcat','-d',timeout=80).encode())
    require(PACKAGE in shell('dumpsys','window','windows'),'NO_WINDOW')
    startup=rows.capture(adb,ui.DEVICE,ROOT/'first-launch',PACKAGE,DB)
    verify_marker(startup,VERSION,'ordinary')
    require(check_rows(startup,expected,'unassisted')==first,'LOST_HISTORY_FIRST_LAUNCH')
    require(rows.verify(before,startup)['databaseIdentity'],'NO_FIRST_OPEN_IDENTITY')
    # Same archived instrumentation and method for every read of the 294 marker.
    milestone('ordinary-open-proven-now-read-original-marker')
    control('overlayReadsThePreviousWrite','new-open')
    b=save('installed',identity(577311356,APK))
    require(a['uid']==b['uid'],'UID_CHANGED')
    after=rows.capture(adb,ui.DEVICE,ROOT/'after',PACKAGE,DB)
    require(first==check_rows(after,expected,'after'),'BASELINE_CHANGED')
    verify_marker(after,VERSION,'upgraded')
    proof=rows.verify(before,after)
    save('upgrade',dict(proof,beforeInstall=a,afterInstall=b,drawDigest=first))
    milestone('verified-'+str(proof['tables']['draws']['originalRows'])+'-business-rows')
    require(proof['tables']['draws']['originalRows']==len(expected),'SIZE')
    timings=[]
    for k in (1,2):
        milestone("start-"+str(k))
        shell('am','force-stop',PACKAGE)
        started=shell('am','start','-W','-n',ui.ACTIVITY)
        require('Status: ok' in started and 'Error:' not in started,'LAUNCH')
        times=re.search(r'TotalTime: (\d+)',started)
        timings.append(int(times[1]) if times else None)
        time.sleep(10)
        pid=shell('pidof',PACKAGE)
        require(pid.isdigit() and int(pid)>0,'NOT_LIVE')
        require('mResumedActivity' in shell('dumpsys','activity','activities') or
                PACKAGE in shell('dumpsys','window','windows'),'NO_UI')
        require(PACKAGE in shell('dumpsys','window','windows'),'PACKAGE_UI')
        status=identity(577311356,APK)
        require(status['uid']==a['uid'],'RESTART_UID')
        control('overlayReadsThePreviousWrite','after-'+str(k))
        current=rows.capture(adb,ui.DEVICE,ROOT/('restart-'+str(k)),PACKAGE,DB)
        verify_marker(current,VERSION,'restart-'+str(k))
        require(check_rows(current,expected,'restarted-'+str(k))==first,'ROWS_AFTER_RESTART')
        require(rows.verify(before,current)['databaseIdentity']==proof['databaseIdentity'],'IDENTITY_AFTER_RESTART')
    errors=ui.adb('logcat','-b','crash','-d',timeout=90)
    require('Process: '+PACKAGE not in errors,'APP_CRASH')
    final=dict(scope='OFFLINE_API_34_SYNTHETIC_DATABASE_REAL_APKS', source=SOURCE, apkSha256=APK,
          versionCode=577311356, originalApk=OLD, originalVersion=577311294, uidPreserved=True,
          databaseIdPreserved=True, originalHistorySha256=first, launchMs=timings, integrity='ok',
          tables=proof['tables'], runtimeVersionBeforeTest=VERSION, unassistedFirstOpen=True, probe='W01_294_FIXED', installedByteMatch=True, trades=0, online=False, independentFuture=False,
          formalSettlement=None, deviceVerified=False, publishedWave=None)
    require(len(sys.argv)==1,'DIRECT_ONLY')
    (ROOT/'delivery'/'upgrade.json').write_text(json.dumps(final,indent=2)+'\n')
    milestone("two-starts-and-readback-complete")

if __name__=='__main__':
    BOOK.mkdir(mode=0o700,exist_ok=len(sys.argv)==2)
    try:
        if sys.argv[1:]==['relay']:
            import report_ui_driver as ui
            require(ui.DEVICE=='emulator-5554' and shell('getprop','ro.kernel.qemu')=='1','DISPOSABLE_ONLY')
            ui.adb('root');ui.adb('wait-for-device')
            shell('cmd','connectivity','airplane-mode','enable');shell('svc','wifi','disable');shell('svc','data','disable')
            shell('wm','size','480x850');shell('wm','density','195')
            shell('settings','put','system','screen_off_timeout','7200000');shell('svc','power','stayon','true')
            final=json.loads((ROOT/'delivery'/'upgrade.json').read_text())
            with sqlite3.connect((ROOT/'field.db').resolve().as_uri()+'?mode=ro',uri=True) as db:
                expected=list(db.execute('SELECT issue,open_time,draw_hash_v2 FROM draws ORDER BY issue'))
            require(len(expected)==5000 and final['apkSha256']==APK and final['source']==SOURCE,'PRIMARY_EVIDENCE')
            new,=(ROOT/'delivery').glob('*.apk')
            final['previousOverlay']=previous_overlay(None,expected,final['originalHistorySha256'],new)
            (ROOT/'delivery'/'upgrade.json').write_text(json.dumps(final,indent=2)+'\n')
            milestone('previous-upgrade-verified')
        else:
            campaign()
    except BaseException as problem:
        frames=traceback.extract_tb(problem.__traceback__)
        code=str(problem) if isinstance(problem,ValueError) and re.fullmatch('[A-Z_0-9:-]{1,100}',str(problem)) else 'PRIVATE_DETAILS_OMITTED'
        print(type(problem).__name__,code,[(Path(f.filename).name,f.lineno) for f in frames[-6:]],flush=True)
        raise SystemExit(1)
