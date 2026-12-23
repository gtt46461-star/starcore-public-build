"""Original-certificate upgrade readback on one disposable offline emulator only."""
import datetime,hashlib,json,os,random,re,shutil,sqlite3,subprocess,sys,time,traceback,uuid,zipfile
from pathlib import Path

BASE='8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78'
SOURCE='e60d20a39ad3fcd6173761779d892e885d47242a'
VERSION="R34.2-B12-2026-12-23-577311414"
APK='5ea2e912d70c8996a36f6499b689e300f327c80f7d0ddb69874d2fd1ff448268'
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

import shlex,threading
ZONE=datetime.timezone(datetime.timedelta(hours=8))
FEED='ENGINEERING_MINUTE_ONLY'
def ms():
    return int(shell('date','+%s'))*1000
def number_for(slot):
    return slot.strftime('%Y%m%d')+'%04d'%(slot.hour*60+slot.minute+1)
def label_at(t):
    return number_for(datetime.datetime.fromtimestamp(t/1000,ZONE))

def sql_on_fixture(statement):
    raw=shell('sqlite3 -bail '+shlex.quote(path)+' '+shlex.quote('PRAGMA busy_timeout=20000; '+statement))
    parts=raw.splitlines()
    require(parts and parts[0].strip()=='20000','SQLITE_ENGINE')
    return parts[1:]
def fixture(file):
    """Fill only the new disposable fixture before the first installation."""
    rng=random.Random(240294)
    since=datetime.datetime.fromtimestamp(((ms()//60000-4999)*60),ZONE)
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
            issue=number_for(slot)
            opened=int(slot.timestamp()*1000)
            numbers=rng.sample(range(1,11),10)
            label='R815_DRAW_V2|'+issue+'|'+'|'.join(map(str,numbers))
            h=hashlib.sha256(label.encode()).hexdigest()
            population.append((issue,opened,h))
            db.execute('INSERT INTO draws(issue,open_time,fetch_time,source_line,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,'+
                       'raw_json,dirty,first_seen_at,draw_hash_version,draw_hash_v2) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)',
                       (issue,opened,opened+40,'ISOLATED_ENGINEERING_OVERLAY',*numbers,
                        json.dumps(dict(engineering=True,numbers=numbers,issue=issue)),0,opened+40,2,h))
            # Synthetic originals in an uninstalled, disposable test DB. These
            # rows are used solely to compare their bytes across Android upgrades.
            if i%250==0:
                event=hashlib.sha256(('R26_SETTLED|'+issue).encode()).hexdigest()
                ordinal=(slot.date()-datetime.date(2020,1,1)).days*1440+slot.hour*60+slot.minute+1
                data=issue+','+','.join(map(str,numbers))
                db.execute('INSERT INTO r26_feedback(event_id,issue_ordinal,source_hash,payload,ready_at) VALUES(?,?,?,?,?)',
                           (event,ordinal,h,data,opened+40))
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


import xml.etree.ElementTree as ET
import report_ui_driver as ui
base='/data/user/0/'+PACKAGE
path=base+'/databases/'+DB
def tap(view):
    for attempt in range(7):
        output=shell('uiautomator','dump','--compressed','/data/local/tmp/layout.xml')
        raw=shell('cat','/data/local/tmp/layout.xml')
        if '<hierarchy' not in raw:
            time.sleep(2);continue
        tree=ET.fromstring(raw)
        ids=[]
        for item in tree.iter('node'):
            name=item.get('resource-id','')
            if name.startswith(PACKAGE+':id/'):ids.append(name.split('/')[-1])
            if name!=PACKAGE+':id/'+view or item.get('enabled')!='true':continue
            l,t,r,b=map(int,re.findall(r'\d+',item.get('bounds')))
            if r>l and b>t and item.get('package')==PACKAGE:
                shell('input','tap',str((r+l)//2),str((b+t)//2));return True
        print('UI_IDS',sorted(set(ids))[:34],flush=True)
        if attempt>0:shell('input','swipe','360','1330','360','640','340')
        time.sleep(3)
    return False

def visual_state():
    dump='/data/local/tmp/starcore-ui.xml'
    for t in range(3):
        shell('uiautomator','dump','--compressed',dump)
        raw=shell('cat',dump)
        if '<hierarchy' in raw:
            nodes=[node for node in ET.fromstring(raw).iter("node") if node.get('package')==PACKAGE]
            if nodes:return nodes
        time.sleep(2)
    raise RuntimeError('NO_APP_LAYOUT')

DOMAIN='v57_schema_domain_r926'
JOURNAL='v57_schema_migration_journal_r926'
STEP='R24_FEEDBACK_READ_WITNESS_V1_RECOVER'
EPOCH='r24_retention_read_epoch'
PRIOR='29f65e0ae0937ec3f2784de7be5863492987f3b34fbbec5e6e5ed75a1d8243bf'
PRIOR_VERSION='R34.2-B12-2026-12-23-577311413'
WATCHES=['r24_source_r26_feedback_'+str(i) for i in range(1,4)]
EPOCH_SQL='CREATE TABLE '+EPOCH+'(source TEXT PRIMARY KEY NOT NULL,token TEXT)'
def previous_ddl(i):
    return "CREATE TRIGGER "+WATCHES[i]+" AFTER "+('INSERT','UPDATE','DELETE')[i]+" ON r26_feedback BEGIN UPDATE "+EPOCH+" SET token=NULL WHERE source='r26_feedback' AND token IS NOT NULL; END"
def closed_snapshot(tag,expected,version,apk,uid,check_epoch=True):
    require(identity(version,apk)['uid']==uid,'UID_CHANGED')
    current=rows.capture(adb,ui.DEVICE,ROOT/('snap-'+tag),PACKAGE,DB)
    with sqlite3.connect(current.resolve().as_uri()+'?mode=ro',uri=True) as db:
        require(db.execute('PRAGMA quick_check').fetchall()==[('ok',)],'SQLITE_INTEGRITY')
        one=lambda q:db.execute(q).fetchone()[0]
        manifest=one("SELECT state_value FROM app_state WHERE state_key='r817_runtime_epoch_version'")
        require(not check_epoch or manifest.endswith(str(version)),'NO_APPLICATION_EPOCH')
        require(one('SELECT count(*) FROM trades')==0,'TRADE_NOT_ALLOWED')
        seen=db.execute('SELECT issue,open_time,draw_hash_v2 FROM draws ORDER BY issue').fetchall()
        require(seen==expected,'DRAW_LOSS')
        seal=one("SELECT fingerprint FROM "+DOMAIN+" WHERE domain='CRITICAL' AND state='READY'")
        require(re.fullmatch('[a-f0-9]{64}',seal),'MISSING_SEAL')
        defs=dict(db.execute("SELECT name,sql FROM sqlite_master WHERE name GLOB 'r24_source_r26_feedback_*' OR name=?",(EPOCH,)))
        recovered=db.execute("SELECT status,cursor,before_hash,after_hash FROM "+JOURNAL+" WHERE domain='CRITICAL' AND step_id=?",(STEP,)).fetchall()
        feedback=db.execute("SELECT event_id,issue_ordinal,source_hash,payload,ready_at FROM r26_feedback ORDER BY event_id").fetchall()
        stamp=lambda x:hashlib.sha256(json.dumps(x,sort_keys=True,default=repr).encode()).hexdigest()
        progress={'CRITICAL_'+s:n for s,n in db.execute("SELECT status,count(*) FROM "+JOURNAL+" WHERE domain='CRITICAL' GROUP BY status")}
        r=save(tag,dict(scope='OFFLINE_ANDROID_34_SYNTHETIC',version=version,installed=apk,source=SOURCE,
              userIdPreserved=True,rows=len(seen),draws=stamp(seen),feedbackCount=len(feedback),feedback=stamp(feedback),trades=0,
              epochReadback=manifest,seal=seal,recovered=recovered,guardCount=sum(x in defs for x in WATCHES),
              guardSqlExact=all(defs.get(k)==previous_ddl(i) for i,k in enumerate(WATCHES)) and defs.get(EPOCH)==EPOCH_SQL,
              databaseIdentity=stamp(db.execute('SELECT * FROM r341_observation_database').fetchall()),journal=progress))
        print('DATABASE',tag,r['guardCount'],len(feedback),len(recovered),progress,flush=True)
        return current,r,defs,feedback
def old_pattern(uid,defs):
    # No source code, stamp, journal, draws, disposition, grants or APK are edited here.
    # Only the known legacy additive DDL on the detached synthetic database.
    require(ui.DEVICE=='emulator-5554' and shell('getprop','ro.kernel.qemu')=='1','DISPOSABLE_ONLY')
    require(identity(577311413,PRIOR)['uid']==uid,'PRIOR_APP')
    require(path=='/data/user/0/com.starcore.research.r13/databases/binance_k3_nova_one_pro_v57.db','TEST_DB_ONLY')
    shell('am','force-stop',PACKAGE)
    existing=sum(k in defs for k in WATCHES)
    require(set(defs)<=set([EPOCH]+WATCHES[:existing]) and all(defs.get(WATCHES[i])==previous_ddl(i)
            for i in range(existing)),'UNEXPECTED_FEEDBACK_GUARD')
    print('PRESENT_BEFORE_FIXTURE',existing,flush=True)
    if EPOCH not in defs:sql_on_fixture('BEGIN IMMEDIATE; '+EPOCH_SQL+'; COMMIT;')
    else:require(defs[EPOCH]==EPOCH_SQL,'ORIGINAL_EPOCH_DDL')
    for i in range(existing,3):sql_on_fixture('BEGIN IMMEDIATE; '+previous_ddl(i)+'; COMMIT;')
    shell('chown','-R',str(uid)+':'+str(uid),base+'/databases')
    shell('restorecon','-RF',base+'/databases')
def guarded_launch(tag,wait=22):
    milestone('cold-'+tag)
    shell('am','force-stop',PACKAGE)
    shell('logcat','-c')
    raw=shell('am','start','-W','-n',ui.ACTIVITY)
    require('Status: ok' in raw and 'Error:' not in raw,'NO_UI')
    elapsed=re.search(r'TotalTime: (\d+)',raw)
    time.sleep(wait)
    require(shell('pidof',PACKAGE).isdigit() and PACKAGE in shell('dumpsys','window','windows'),'NO_LIVE_WINDOW')
    require('Process: '+PACKAGE not in ui.adb('logcat','-b','crash','-d',timeout=90),'PROCESS_CRASH')
    markers=('R341_INTEGRITY_UNRECOGNIZED_CR','R341_LEGACY_PREDRAW_CRITICAL_V1','CRITICAL_SCHEMA_FAILED',
             '数据库未就绪','未通过启动校验','数据库启动失败','数据库初始化失败','FINGERPRINT_MISMATCH')
    body=''
    try:
        body='\n'.join(n.get('text','') for n in visual_state())
    except Exception:pass
    log=ui.adb('logcat','-d',timeout=90)
    # Exact boolean markers only. No logs, database files, device identity or arbitrary screen text.
    screen={k:k in body for k in markers}
    flags={k:k in log for k in markers}
    r=save('launch-'+tag,dict(launchMs=int(elapsed[1]) if elapsed else None,screen=screen,log=flags,
            packageVisible=True,layoutRead=bool(body),appCrash=False,live='LIVE' in body))
    print('COLD',tag,r['launchMs'],[k for k in screen if screen[k] or flags[k]],flush=True)
    return r
def start_service():
    require(tap('btn_start'),'NO_START_BUTTON')
    time.sleep(45)
    require('Process: '+PACKAGE not in ui.adb('logcat','-b','crash','-d',timeout=90),'SERVICE_CRASH')
    processes=shell('ps','-A')
    names=set(re.findall(re.escape(PACKAGE)+r'(?::[a-zA-Z0-9_]+)?(?=\s|$)',processes))
    reason='R341_INTEGRITY_UNRECOGNIZED_CRITICAL_STAMP' in ui.adb('logcat','-d',timeout=120)
    tables=set(sql_on_fixture("SELECT name FROM sqlite_master WHERE type='table'"))
    status={k:k in tables for k in ['r27_live_frozen','r27_generation','r26_feedback','r24_retention_read_epoch']}
    services=shell('dumpsys','activity','services',PACKAGE)
    running='AutoFetchService' in services
    fg='isForeground=true' in services
    save('service-button',dict(clicked=True,processes=sorted(names),tables=status,knownStartupFault=reason,observedAutoFetchService=running,foreground=fg))
    print('SERVICE running',running,'foreground',fg,flush=True)
    require(running and fg,'NO_FOREGROUND_SERVICE')
    print('SERVICE',sorted(names),status,reason,flush=True)
    require(PACKAGE in names and not reason,'SERVICE_STARTUP_STAMP')
    return len(names)

def run():
    require(ui.DEVICE=='emulator-5554' and shell('getprop','ro.kernel.qemu')=='1' and shell('getprop','ro.build.version.sdk')=='34','DISPOSABLE_ONLY')
    ui.adb('root');ui.adb('wait-for-device')
    shell('cmd','connectivity','airplane-mode','enable');shell('svc','wifi','disable');shell('svc','data','disable')
    shell('wm','size','720x2260');shell('wm','density','250')
    shell('settings','put','system','screen_off_timeout','7200000');shell('svc','power','stayon','true')
    current,=(ROOT/'overlay').glob('*.apk')
    original=ROOT/'previous294.apk'
    require(digest(current)==APK and digest(original)==OLD,'PINNED_APK')
    require(shell('command -v sqlite3').endswith('/sqlite3'),'TEST_IMAGE_SQLITE')
    expected=fixture(ROOT/'field.db')
    require(len(expected)==5000,'FIXTURE_SIZE')
    require('Success' in ui.adb('install',str(original),timeout=240),'INSTALL_ORIGINAL')
    uid=identity(577311294,OLD)['uid']
    directory=base+'/databases'
    shell('am','force-stop',PACKAGE);shell('mkdir','-p',directory)
    ui.adb('push',str(ROOT/'field.db'),path,timeout=240)
    shell('chown','-R',str(uid)+':'+str(uid),directory);shell('restorecon','-RF',directory)
    require('Status: ok'in shell('am','start','-W','-n',ui.ACTIVITY),'FIRST_LAUNCH')
    time.sleep(25)
    shell('am','force-stop',PACKAGE)
    prior,=(ROOT/'prior').glob('*.apk')
    require(digest(prior)==PRIOR,'ORIGINAL_413')
    require('Success' in ui.adb('install','-r',str(prior),timeout=210),'INSTALL_413')
    shell('pm','grant',PACKAGE,'android.permission.POST_NOTIFICATIONS')
    guarded_launch('healthy413',32)
    prev,a,defs,feedback=closed_snapshot('healthy413',expected,577311413,PRIOR,uid)
    require(not a['recovered'] and a['feedbackCount']>=20,'TEST_SEED_FEEDBACK')
    old_pattern(uid,defs)
    old=guarded_launch('interrupted413',21)
    fault,b,_,old_feedback=closed_snapshot('interrupted413',expected,577311413,PRIOR,uid)
    require(b['guardCount']==3 and b['guardSqlExact'] and a['seal']==b['seal'] and not b['recovered'],'FIXTURE_NOT_REPRESENTATIVE')
    same=lambda x,y:x['databaseIdentity']==y['databaseIdentity'] and x['draws']==y['draws']
    require(same(a,b) and old_feedback==feedback,'PRIOR_ROWS')
    markers=('R341_INTEGRITY_UNRECOGNIZED_CR','R341_LEGACY_PREDRAW_CRITICAL_V1','CRITICAL_SCHEMA_FAILED','数据库初始化失败')
    observed=any(old[where][m] for where in ['screen','log'] for m in markers)
    print('PREVIOUS_STAMP_ERROR_OBSERVED',observed,flush=True)
    require('Success' in ui.adb('install','-r',str(current),timeout=210),'RECOVERY_UPGRADE')
    starts=[]
    previous=None
    for name in ('recovery','restart'):
        live=guarded_launch(name,32 if name=='recovery' else 20)
        starts.append(live['launchMs'])
        after,c,_,kept=closed_snapshot(name,expected,577311414,APK,uid)
        proof=rows.verify(fault,after)
        require(proof['databaseIdentity'] and same(b,c) and set(old_feedback)<=set(kept),'HISTORY_LOSS')
        require(c['recovered']==[('COMPLETED','EXACT_PREFIX_3',b['seal'],c['seal'])] or
                (len(c['recovered'])==1 and c['recovered'][0][:3]==('COMPLETED','EXACT_PREFIX_3',b['seal'])
                and c['recovered'][0][3]!=b['seal'] and c['seal']!=b['seal']),'NO_FINGERPRINT_RECEIPT')
        require(previous is None or previous==c['recovered'],'REPLAYED_SEAL')
        previous=c['recovered']
        require(c['guardSqlExact'] and c['guardCount']==3,'GUARD_LOSS')
        require(not any(live['screen'].values()) and not live['log'][markers[0]],'STARTUP_ERROR')
    guarded_launch('service',15)
    process_count=start_service()
    last,d,_,kept=closed_snapshot('service',expected,577311414,APK,uid)
    require(same(b,d) and set(old_feedback)<=set(kept),'SERVICE_HISTORY_LOSS')
    require(previous==d['recovered'] and d['guardSqlExact'],'SERVICE_REPLAYED_OR_REMOVED_SEAL')
    final=guarded_launch('afterService',20)
    last2,e,_,kept=closed_snapshot('afterService',expected,577311414,APK,uid)
    require(same(b,e) and set(old_feedback)<=set(kept) and e['recovered']==previous,'FINAL_RESTART')
    require(not any(final['screen'].values()) and not final['log'][markers[0]],'POST_SERVICE_STARTUP_ERROR')
    summary=save('summary',dict(source=SOURCE,code=577311414,prior=PRIOR,apk=APK,
        scope='ISOLATED_ANDROID_API_34_SYNTHETIC_PREIMAGE_REAL_SIGNED_APKS',offline=True,handset=False,
        reproducedOldInUIOrLog=observed,seededLegacyDdl=3-a['guardCount'],preexistingLegacyDdl=a['guardCount'],unchangedOldStamp=True,recoveryReceiptCount=len(previous),
        preservedDraws=len(expected),preservedFeedbackRows=len(old_feedback),drawDigest=e['draws'],feedbackDigestBefore=b['feedback'],
        UID=True,identityPreserved=True,quickCheck=True,buttonTapped=True,processCountAfterStart=process_count,
        installedByReplace=True,reopenedAfterService=True,upgradedColdLaunchMs=starts+[final['launchMs']],
        previousSeal=b['seal'],recoverySeal=previous[0][3],lastSeal=e['seal'],independentFuture=False,trades=0))
    print('R24_COLD_REPORT',json.dumps(summary,sort_keys=True),flush=True)
if __name__=='__main__':
    BOOK.mkdir()
    run()
