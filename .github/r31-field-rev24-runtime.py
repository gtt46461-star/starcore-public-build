"""Original-certificate upgrade readback on one disposable offline emulator only."""
import datetime,hashlib,json,os,random,re,shutil,sqlite3,subprocess,sys,time,traceback,uuid,zipfile
from pathlib import Path

BASE='8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78'
SOURCE='2b91a9536cee052cf556fef24cc5fb70ae6b5852'
VERSION="R34.2-B12-2026-12-22-577311354"
APK='e1e4f077a796a01a82de47e79f14baf630c6d617894389683151e46ace86830f'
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

def snapshot(index,closing=False):
    # Read-only evidence of a disposable test database. No application
    # table or preference is ever changed by this reader.
    target=BOOK/('store'+str(index))
    target.mkdir()
    if closing:shell('am','force-stop',PACKAGE)
    for name in [DB,DB+'-wal']:
        try:ui.adb('pull',base+'/databases/'+name,str(target/name),timeout=300)
        except subprocess.SubprocessError:
            if name==DB:raise
    with sqlite3.connect(str(target/DB))as db:
        db.execute('PRAGMA query_only=ON')
        names=set(s[0]for s in db.execute("select name from sqlite_master where type='table'"))
        def allrows(sql):return db.execute(sql).fetchall()
        out={}
        for name in ('draws','trades','r26_task','r27_dataset','r27_replay_dataset','r27_policy','r27_replay_score','r27_live_shadow','r27_live_frozen','r27_generation','r27_evolution_cursor','r27_chart_cache','r30r1_chart_cache','r30r1_research_measure','r30r1_analysis_run','r27_atom','r27_model_state','r27_expert_proposal','r27_cursor','r27_replay_receipt','r24_seed_path','r24_lab_issue','r24_lab_candidate','r24_lab_receipt'):
            if name in names:out[name]=allrows('select count(*) from '+name)[0][0]
        require(out.get('trades',-1)==0,'NO_TRADES')
        if 'r26_task'in names:
            out['tasks']=allrows("select task_id,status,substr(coalesce(blocked_reason,''),1,146),steps,cursor from r26_task where task_id like 'r27-%' order by task_id")
            out['all']=allrows('select status,count(*),sum(steps) from r26_task group by status')
        if 'r27_evolution_cursor'in names:out['evo']=allrows('select generation,step,length(snapshot) from r27_evolution_cursor')
        if 'r27_chart_cache'in names:out['panels']=allrows('select panel_id,count(*),max(updated_at) from r27_chart_cache group by panel_id order by panel_id limit 38')
        out['runtime']=allrows("select state_value from app_state where state_key='r817_runtime_epoch_version'")
        out['schemaNames']=sorted(n for n in names if any(x in n for x in ('r27_','r24_','startup','stall','fault','error','hold','phase','r341_','pending','block','ready'))) if index==0 or closing else []
        if 'r24_evolution_calculation'in names:
            out['partial']=allrows('select phase,count(*),count(distinct scope),sum(length(value)),max(completed)-min(completed),max(completed) from r24_evolution_calculation group by phase')
        if 'r27_policy'in names:
            out['programs']=allrows('select state,count(*) from r27_policy group by state')
        if 'r30r1_chart_cache'in names:
            out['study']=allrows("select view_id,count(*),max(length(payload_json)) from r30r1_chart_cache where view_id in('R07','R08','R09') group by view_id")
        if 'r26_task'in names:
            out['claim']=allrows("select fence,status,steps,last_cpu_ms,last_progress from r26_task where task_id='r27-evolution'")
        if 'r24_formula_execution'in names:out['receipts']=allrows("select count(*) from r24_formula_execution")[0][0]
        print('EVO_DB',index,{k:out[k]for k in ('evo','programs','partial','claim','receipts','study','r27_live_shadow','r27_generation','r27_replay_score')if k in out},flush=True)
        if closing:out['check']=allrows('PRAGMA quick_check')
    save('record-'+str(index),out)
    print('RUN_STATE',index,{k:v for k,v in out.items() if k not in ('schemaNames','panels','tasks')},flush=True)
    if out.get('tasks'):print('TASKS',index,json.dumps(out['tasks'],ensure_ascii=True),flush=True)
    for f in target.iterdir():
        if f.name in [DB,DB+'-wal',DB+'-shm'] and f.is_file() and not f.is_symlink():f.unlink()
    return out

def trace():
    # Diagnostic locations only, from this freshly installed offline
    # application running on the disposable emulator.
    pid=shell('pidof',PACKAGE).strip()
    if not pid.isdigit() or shell('getprop','ro.kernel.qemu').strip()!='1':return
    try:
        mem=ui.adb('shell','dumpsys','meminfo',pid,timeout=20)
        print('HEAP',re.findall(r'(?:Dalvik Heap|Native Heap|TOTAL PSS:)[\d ]{4,65}',mem)[:5],flush=True)
        dump=ui.adb('shell','debuggerd','-j',pid,timeout=45)
        stacks=[]
        for part in re.split('(?m)^"',dump):
            keys=re.findall(r'at com\.ethk3\.novaonepro\.(?:strategyv2\.)?([A-Za-z0-9_.$]+)\([\w.]+:(\d+)\)',part)
            if keys and re.search(r'EvolutionLoopR27|RuntimeR27.Evolution|EvolutionEvaluationR24|ReplayEvaluatorR27|RuntimeR27.Evo|EvolutionPublicationStoreR31|R27.*(?:Evo|evo)',part):
                stacks.append(['%s:%s'%t for t in keys[:22]])
        print('EVO_STACK',len(dump),stacks[:3],flush=True)
    except (subprocess.SubprocessError,RuntimeError,ValueError):
        print('TRACE_UNAVAILABLE',flush=True)

def run():
    require(ui.DEVICE=='emulator-5554' and shell('getprop','ro.kernel.qemu')=='1' and shell('getprop','ro.build.version.sdk')=='34','DISPOSABLE_ONLY')
    ui.adb('root');ui.adb('wait-for-device')
    shell('cmd','connectivity','airplane-mode','enable');shell('svc','wifi','disable');shell('svc','data','disable')
    shell('wm','size','720x1580');shell('wm','density','250')
    shell('settings','put','system','screen_off_timeout','7200000');shell('svc','power','stayon','true')
    current,=(ROOT/'overlay').glob('*.apk')
    original=ROOT/'previous294.apk'
    require(digest(current)==APK and digest(original)==OLD,'PINNED_APK')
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
    require('Success' in ui.adb('install','-r',str(current),timeout=180),'UPGRADE')
    require(identity(577311354,APK)['uid']==uid,'COVER_IDENTITY')
    shell('pm','grant',PACKAGE,'android.permission.POST_NOTIFICATIONS')
    shell('logcat','-c')
    require('Status: ok'in shell('am','start','-W','-n',ui.ACTIVITY),'NEW_LAUNCH')
    time.sleep(18)
    require(tap('btn_start'),'NO_START_BUTTON')
    mark=time.monotonic()
    print('CLICKED_START', flush=True)
    for i,t in enumerate((40,115,190,254,315,382,455,535,615,708,825,1035,1290,1510)):
        time.sleep(max(0,mark+t-time.monotonic()))
        require(identity(577311354,APK)['uid']==uid,'COVER_IDENTITY')
        print('LIVE',t,shell('pidof',PACKAGE) if PACKAGE in shell('ps','-A') else 'EXIT',flush=True)
        log=ui.adb('logcat','-d','-v','brief',timeout=60)
        # Keep only app stack locations and fixed exception/status codes.
        stack=sorted(set(re.findall(r'(?:[a-zA-Z0-9_.$]+(?:Error|Exception)\b|\b\w+\.java:\d+|\b(?:R2[467]|R3[014])_[A-Z][A-Z0-9_]{4,90})',log)))
        save('stack-'+str(i),stack[:350])
        print('STACK_CODES',stack[:38],flush=True)
        if t>=115:trace()
        try:snapshot(i)
        except (sqlite3.DatabaseError,subprocess.SubprocessError) as busy:print('BUSY_CAPTURE',type(busy).__name__,flush=True)
    after=snapshot(99,True)
    require(after['draws']==5000 and after['check']==[('ok',)],'HISTORY')
    save('summary',dict(source=SOURCE,code=577311354,original=OLD,installed=APK,trigger='btn_start',database='SYNTHETIC_5000',offline=True,handset=False,independent=False,formal=False))
if __name__=='__main__':
    BOOK.mkdir()
    run()
