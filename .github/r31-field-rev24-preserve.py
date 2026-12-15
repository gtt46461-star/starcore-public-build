"""Independent Android 14 preservation campaign for signed W01. Uses a disposable,
offline emulator. No handset input or external transactions. Synthetic draws are
only engineering retention witnesses, never future or qualification samples."""
import datetime,hashlib,json,os,random,re,shutil,sqlite3,subprocess,sys,time,traceback,uuid,zipfile
from pathlib import Path
from functools import partial

BASE='8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78'
SOURCE='6ac5e21fbe4f87fe7e830fd486e8f7c8a09f92e3'
APK='3d89b6cf03d8a681258ec88f2c90123f3b4169709b8e088f47f0acd4f240e5ae'
OLD='4801b5db8315d55b284a1cb25765ed7040975f3bf51c08275c98270cfcd003be'
PACKAGE='com.starcore.research.r13'
DB='binance_k3_nova_one_pro_v57.db'
ROOT=Path(os.environ['RUNNER_TEMP'])
APP=Path(os.environ['GITHUB_WORKSPACE'])/'app-source'
BOOK=ROOT/'proof'
sys.path[:0]=[str(APP/'tools'/v) for v in ('r342','r33','r344')]
from b01_report_cases import instrument_command,verify_native_log
import report_interactions as menu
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
    print('REV24_W01',key,flush=True)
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
                       (issue,opened,opened+40,'ISOLATED_ENGINEERING_W01',*numbers,
                        json.dumps(dict(engineering=True,numbers=numbers,issue=issue)),0,opened+40,2,h))
        require(db.execute('PRAGMA quick_check').fetchone()==('ok',),'TEMPLATE_INTEGRITY')
    save('engineering',dict(origin='SYNTHETIC_PERMUTATIONS_IN_ARCHIVED_SCHEMA',uses=['UPGRADE','REPORT'],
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

def control(case,name):
    command=instrument_command(ui.DEVICE,'VivoReportOverlayTest#'+case,'R344-preservation-'+uuid.uuid4().hex,real=True)
    raw=subprocess.check_output(command,timeout=360)
    (BOOK/(name+'.log')).write_bytes(raw);verify_native_log(raw)

def reader():
    # Add an independent byte sink to the repository test receiver, outside the
    # clean app checkout. No change to the target APK, its signer or its code.
    path=ROOT/'reader'
    shutil.copytree(APP/'tools/r344/share-reader',path)
    f=path/'ReadReport.java'
    old=f.read_text()
    a='try (InputStream input = getContentResolver().openInputStream(uri)) {'
    b='hash.update(block, 0, read);'
    require(old.count(a)==1 and old.count(b)==1,'RECEIVER_IDENTITY')
    f.write_text(old.replace(a,a[:-3]+'; FileOutputStream actual = openFileOutput("bytes.zip", MODE_PRIVATE)) {')
                 .replace(b,b+' actual.write(block,0,read);'))
    shutil.copyfile(f,BOOK/'ReadReport.java')
    signed=subprocess.check_output(['bash',str(path/'build.sh')],text=True).splitlines()[-1]
    require('Success' in ui.adb('install',signed),'TEST_READER')
    return digest(Path(signed))

def current():
    return read(menu.ROOT+'/current-job.json')['jobId']
def jobstate(job):
    require(re.fullmatch(r'[a-f0-9]{64}',job),'JOB')
    return read(menu.ROOT+'/jobs/'+job+'/job.json')
def activate(source):
    shell('am','force-stop',PACKAGE)
    shell('pm','grant',PACKAGE,'android.permission.POST_NOTIFICATIONS')
    ui.commit=source
    ui.out={'reportReadbacks':[],'activeProfile':'COMPACT_DIAGNOSTIC'}

def record_provider(tag,record):
    menu.provider_readback(ui,record)
    for leaf in shell('ls','-t',menu.ROOT+'/saf').splitlines():
        if not re.fullmatch('[a-f0-9]{64}.json',leaf):continue
        p=menu.ROOT+'/saf/'+leaf
        s=read(p)
        if s.get('jobId')!=record['jobId'] or s.get('state')!='VERIFIED_READBACK':continue
        require(s['actualSha256']==record['sha256'] and s['actualBytes']==record['bytes'] and s['localReceiptDurable'] is True,'PROVIDER_MATCH')
        ui.adb('pull',p,str(BOOK/(tag+'-provider.json')))
        return
    raise ValueError('PROVIDER_ORIGINAL')

def original(tag,record):
    job=record['jobId'];index=menu.delivery_index(ui,job)
    menu.verify_published_zip(index,record)
    save(tag+'-index',index)
    save(tag+'-job',jobstate(job))
    require(index['format']=='SCREPORT_SINGLE_ZIP_R992' and len(index.get('files',[]))==1,'SINGLE_ZIP_REQUIRED')
    item=index['files'][0]
    require(item['path']=='delivery/STARCORE_FULL_REPORT.zip','ORIGINAL_PATH')
    dest=BOOK/(tag+'.zip')
    ui.adb('pull',menu.ROOT+'/jobs/'+job+'/'+item['path'],str(dest),timeout=200)
    require(dest.stat().st_size==record['bytes'] and digest(dest)==record['sha256'],'PRIVATE_ZIP_BYTES')
    return dest

def interrupt(tag,prior):
    path=menu.ROOT+'/current-job.json'
    def live(row):
        token=row.get('jobId','')
        if not re.fullmatch('[a-f0-9]{64}',token) or token==prior:return False
        try:return jobstate(token)['stage'] in menu.ACTIVE_REPORT and bool(ui.adb('shell','pidof',PACKAGE+':diagnostics',check=False).strip())
        except (ValueError,RuntimeError,KeyError):return False
    info=menu.await_json(ui,path,live,100)
    j=info['jobId']
    proc=PACKAGE+':diagnostics'
    pid=shell('pidof',proc)
    require(pid.isdigit() and shell('getprop','ro.kernel.qemu')=='1','EXACT_DIAGNOSTIC_PROCESS')
    snap=jobstate(j);require(snap['stage'] in menu.ACTIVE_REPORT,'ACTIVE_JOB_ONLY')
    shell('kill','-9',pid)
    tick=time.monotonic()+15
    while time.monotonic()<tick and pid==ui.adb('shell','pidof',proc,check=False).strip():time.sleep(.2)
    require(pid!=ui.adb('shell','pidof',proc,check=False).strip(),'PROCESS_DID_NOT_EXIT')
    save(tag+'-interrupted',dict(jobId=j,pid=pid,observed=snap))
    shell('am','force-stop',PACKAGE)
    menu.open_report(ui,'取回上次报告或继续生成')
    return j

def capture(tag,source,apk,*,resume=False):
    milestone(tag+'-start')
    activate(source)
    started=time.monotonic_ns()
    old=ui.adb('shell','cat',menu.ROOT+'/current-job.json',check=False)
    prior=json.loads(old)['jobId'] if old.lstrip().startswith('{') else ''
    menu.open_report(ui)
    interrupted=interrupt(tag,prior) if resume else ''
    tree=ui.wait_for_report(tag)
    job=current();require(job!=prior and (not resume or job==interrupted),'RESTORED_DIFFERENT_JOB')
    save(tag+'-ready',jobstate(job))
    if resume:
        # Reopen the ready report without requesting a new export.
        shell('am','force-stop',PACKAGE)
        menu.open_report(ui,'取回已生成的 ZIP')
        tree=ui.wait_for_report(tag+'-retrieved')
        require(current()==job,'READY_JOB_CHANGED')
        save('restartB',dict(jobId=job,reopened=jobstate(job),active=interrupted))
    record=ui.save_report(tree,tag)
    require(record['jobId']==job and record['checks']==96,'UNEXPECTED_DOCUMENT_JOB')
    record_provider(tag,record)
    path=original(tag,record)
    saved=ui.OUT/(tag+'.zip')
    require(digest(saved)==digest(path),'SAVED_PRIVATE_MISMATCH')
    if tag in {'old','repeat'}:
        shutil.copyfile(saved,BOOK/(tag+'-saved.zip'))
    elapsed=(time.monotonic_ns()-started)//1000000
    with zipfile.ZipFile(path) as z:
        sem=json.loads(z.read('R31_SEMANTIC_RECEIPT.json'))
        src=json.loads(z.read('source-manifest.json'))
        require(sem['jobId']==job and sem['sourceCommit']==source,'ARCHIVE_MIXUP')
        require(src['verifiedInstallationR341']['apkSha256']==apk,'INSTALLATION_MISMATCH')
        scope=src['r341SqlObservationScope']
        missing=[k for k,v in sem['checks'].items() if v['execution_state']!='EXECUTED']
        profile=sem['rawPayloadCoverageR341']
        require(profile['mode']=='DIAGNOSTIC','UNEXPECTED_REPORT_MODE')
        details=dict(tag=tag,apkSha256=apk,source=source,actualMs=elapsed,record=record,missing=missing,
                     database=scope['databaseIdentity'],capturedAt=profile['snapshotCapturedAt'])
        save(tag+'-capture',details)
        milestone(tag+'-saved-'+str(96-len(missing))+'/96')
    save(tag+'-cleanup',menu.verified_ready_cleanup(ui,job))
    return details

def read_pointer(label,record):
    observed=current()
    job=jobstate(observed)
    full=jobstate(record['jobId'])
    select=lambda x:{k:x.get(k) for k in ('jobId','mode','stage','createdWallMs','revision','updatedWallMs')}
    save('pointer-'+label,dict(expected=select(full),observed=select(job),same=observed==record['jobId']))
    return observed

def share(record,uid):
    milestone('cross-uid')
    read_pointer('before-restart',record)
    activate(SOURCE)
    menu.open_report(ui,'取回已生成的 ZIP')
    tree=ui.wait_for_report('cross-uid')
    require(read_pointer('before-share',record)==record['jobId'],'CURRENT_B_CHANGED')
    info=menu.receive(ui,tree)
    save('receiver',info)
    require(info['uid']!=uid and info['sha256']==record['sha256'] and info['archive']['jobId']==record['jobId'],'SHARE_ORIGIN')
    actual=BOOK/'repeat-shared.zip'
    ui.adb('pull','/data/user/0/org.starcore.testreader/files/bytes.zip',str(actual),timeout=180)
    for leaf in ('repeat.zip','repeat-saved.zip','repeat-shared.zip'):
        require(digest(BOOK/leaf)==record['sha256'],'SHARE_DELIVERY_BYTES')
    save('independentUid',dict(jobId=record['jobId'],sender=uid,reader=info['uid'],digest=info['sha256'],uri=info['uri']))

def baseline(db,uid):
    directory='/data/user/0/'+PACKAGE+'/databases'
    shell('am','force-stop',PACKAGE);shell('mkdir','-p',directory)
    ui.adb('push',str(db),directory+'/'+DB,timeout=180)
    shell('chown','-R',str(uid)+':'+str(uid),directory)
    shell('restorecon','-RF',directory)
    control('previousVersionOpensThePreservedHistory','old-open')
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

def seed_preservation():
    scope="R344-b01-upgrade-"+uuid.uuid4().hex[:20]
    method='R344B02StorageNativeTest#seedAcceptedPredecessorRows'
    cmd=instrument_command(ui.DEVICE,method,scope,real=True)
    cmd[-1:-1]=['-e','acceptedVersion','577311294','-e','acceptedApkSha256',OLD]
    result=subprocess.run(cmd,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=210)
    (BOOK/'controlled-seed.log').write_bytes(result.stdout)
    require(result.returncode==0,'PREDECESSOR_FIXTURE')
    verify_native_log(result.stdout)
    save('controlled-seed',dict(scope=scope,method=method,old=OLD,realAccount=False))
    return scope

def preservation(path,tag,scope):
    key=hashlib.sha256(scope.encode()).hexdigest()
    queries={
     'draws':('SELECT issue,open_time,draw_hash_v2,dirty FROM draws WHERE issue=?',('200001010001',),('200001010001',946684800000,key,1)),
     'v48_model_artifact':('SELECT model_id,checksum,payload,promoted FROM v48_model_artifact WHERE model_id=?',(scope,),(scope,key,scope,0)),
     'r26_certificate_protocol':('SELECT certificate_id,protocol,evidence_digest FROM r26_certificate_protocol WHERE certificate_id=?',(scope,),(scope,'INACTIVE_UPGRADE_FIXTURE',key)),
     'r26_certificate_revocation':('SELECT certificate_id,reason,revoked_at FROM r26_certificate_revocation WHERE certificate_id=?',(scope,),(scope,'DISPOSABLE_UPGRADE_FIXTURE',1)),
     'r27_holdout_exposure':('SELECT block_id,policy_hash,looked_at FROM r27_holdout_exposure WHERE policy_hash=?',(key,),(1,key,1)),
     'v57_batch34_alpha_ledger_r930':('SELECT family,initial_alpha,available_alpha,global_index,updated_at FROM v57_batch34_alpha_ledger_r930 WHERE family=?',(scope,),(scope,0.05,0.04,1,1))}
    raw={}
    with sqlite3.connect(path.resolve().as_uri()+'?mode=ro',uri=True) as db:
        db.execute('pragma query_only=ON')
        db.execute('pragma trusted_schema=OFF')
        require(db.execute("PRAGMA quick_check").fetchall()==[('ok',)],'DB_INTEGRITY')
        for table,(sql,args,expected) in queries.items():
            found=db.execute(sql,args).fetchall()
            require(found==[expected],tag+'_'+table)
            raw[table]=dict(row=found[0],shape=[type(x).__name__ for x in found[0]])
        require(db.execute("SELECT COUNT(*) FROM trades").fetchone()==(0,),'DISPOSABLE_NO_TRADE')
        require(db.execute("SELECT count(*) FROM draws WHERE dirty=0").fetchone()==(5000,),'DRAW_COHORT_RETAINED')
    save('case-'+tag,raw)
    return raw

def campaign():
    global ui
    import report_ui_driver as ui
    require(__debug__ and re.fullmatch('emulator-[0-9]+',ui.DEVICE) and shell('getprop','ro.kernel.qemu')=='1' and
            shell('getprop','ro.build.version.sdk')=='34','DISPOSABLE_34_ONLY')
    milestone('initial')
    probe=instrument_command(ui.DEVICE,'VivoReportOverlayTest#overlayReadsThePreviousWrite','R344-preservation-check',real=True)
    require(probe[-1].startswith(PACKAGE+'.test/'),'PROBE_RUNNER')
    old=ROOT/'previous294.apk';new,=(ROOT/'reopened/public').glob('*.apk')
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
    require('Success' in ui.adb('install',str(old),timeout=150),'PRISTINE_294')
    require('Success' in ui.adb('install','-t',str(ROOT/'reopened/tests.apk'),timeout=150),'TEST_APK')
    a=save('old-installed',identity(577311294,OLD))
    baseline(db,a['uid'])
    menu.install_menu_navigator(ui)
    receiver=reader()
    items=[capture('old',BASE,OLD)]
    milestone('seed-previous-nonempty')
    scope=seed_preservation()
    expected=sorted(expected+[('200001010001',946684800000,hashlib.sha256(scope.encode()).hexdigest())])
    before=rows.capture(adb,ui.DEVICE,ROOT/'before',PACKAGE,DB)
    prior=preservation(before,'before',scope)
    first=check_rows(before,expected,'before')
    milestone('cover-install')
    require('Success' in ui.adb('install','-r',str(new),timeout=150),'NONEMPTY_DIRECT_UPGRADE')
    control('overlayReadsThePreviousWrite','new-open')
    b=save('installed',identity(577311297,APK))
    require(a['uid']==b['uid'],'UID_CHANGED')
    after=rows.capture(adb,ui.DEVICE,ROOT/'after',PACKAGE,DB)
    require(first==check_rows(after,expected,'after'),'BASELINE_CHANGED')
    require(prior==preservation(after,'after',scope),'CHANGED_AT_INSTALL')
    proof=rows.verify(before,after)
    save('upgrade',dict(proof,beforeInstall=a,afterInstall=b,drawDigest=first))
    milestone('verified-'+str(proof['tables']['draws']['originalRows'])+'-business-rows')
    items.append(capture('new',SOURCE,APK))
    require(items[0]['database']==items[1]['database']==proof['databaseIdentity'],'DB_CHANGED')
    require(items[0]['record']['jobId']!=items[1]['record']['jobId'],'REPORT_ALIAS')
    require(identity(577311297,APK)==b,'END_INSTALLATION')
    end=rows.capture(adb,ui.DEVICE,ROOT/'last',PACKAGE,DB)
    require(first==check_rows(end,expected,'end'),'END_RETENTION')
    require(prior==preservation(end,'end',scope),'CHANGED_AFTER_EXPORT')
    save('end',rows.verify(before,end))
    if any(x['missing'] for x in items[1:]):raise ValueError('NONEXECUTED_CHECKS')
    save('complete',dict(verified='ISOLATED_ANDROID_NONEMPTY_INACTIVE_WITNESS',apkSha256=APK,versionCode=577311297,
         source=SOURCE,archived=items,readerSha256=receiver,eligibleForRelease=False))
    milestone('complete')

if __name__=='__main__':
    BOOK.mkdir(mode=0o700)
    try:campaign()
    except BaseException as e:
        (BOOK/'diagnosis.txt').write_text(traceback.format_exc())
        # Store only the controlled emulator's app-specific report evidence in the sealed proof.
        try:
            save('stop-current',read(menu.ROOT+'/current-job.json'))
            failures={}
            for j in shell('ls','-t',menu.ROOT+'/jobs').splitlines()[:16]:
                if re.fullmatch(r'[A-Za-z0-9._-]+',j) and j not in ('.','..'):
                    try:
                        details=jobstate(j)
                        failures[j]={key:details.get(key) for key in ('stage','mode','resumeStage','createdWallMs','updatedWallMs','lastReason','failureAttempts','waitReasonR335','publishedQuotaBytes','temporaryReservationBytes','snapshotBytes')}
                    except Exception:pass
            save('stop-jobs',failures)
        except Exception:pass
        try:
            for item in ui.OUT.glob('*-progress.json'):
                if item.stat().st_size<1000000:shutil.copyfile(item,BOOK/item.name)
            save('stop-fs',{'appStorage':shell('df','-k',menu.ROOT)})
        except Exception:pass
        milestone('interrupted-'+type(e).__name__)
        raise SystemExit(1)
