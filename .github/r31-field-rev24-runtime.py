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

TICKS=[]
END=threading.Event()
def evidence_sql(issue,bind_board):
    # Test-only. Bind all ten rows, rankings and horizon weights inside
    # the same pre-reveal transaction as the original signal columns.
    require(re.fullmatch('[0-9]{12}',issue),'BAD_KEY')
    field=",hex(b.board),IFNULL(b.frozen_at,0)" if bind_board else ""
    table=" LEFT JOIN r24_board_predraw b ON b.policy_hash=f.policy_hash AND b.target_ordinal=f.target_ordinal" if bind_board else ""
    return ("SELECT hex(f.policy_hash),f.target_ordinal,f.position,f.n1,f.n2,f.n3,f.act,f.frozen_at,f.deadline_at,hex(f.probabilities)"+field+
            " FROM r27_live_frozen f"+table+" WHERE f.status='FROZEN' AND f.target_issue='"+issue+"' ORDER BY f.policy_hash,f.target_ordinal;")

def board_fixture(db,entries,refs):
    import struct,math
    panels=[]
    for entry,ref in zip(entries,refs):
        issue=entry[0]
        rows=db.execute("SELECT f.policy_hash,f.position,f.n1,f.n2,f.n3,f.frozen_at,b.frozen_at,b.board FROM r27_live_frozen f JOIN r24_board_predraw b USING(policy_hash,target_ordinal) WHERE f.status='FROZEN' AND f.target_issue=? ORDER BY f.policy_hash",(issue,))
        for p,pos,a,b,c,tm,stamp,data in rows:
            require(ref['bind_board'] and stamp==tm and len(data)==960,'PRE_BOARD_OWNERSHIP')
            v=struct.unpack('>ii114d10i',data)
            ix,n=v[:2];scores=v[2:102];merit=v[102:112];alpha=v[112:116];masks=v[116:]
            require(24<=n<=ix and all(math.isfinite(k)for k in v[2:116]),'PRE_BOARD_VALUES')
            require(all(0<x<=1 for x in alpha) and abs(sum(alpha)-1)<=1e-9,'PRE_HORIZONS')
            for j in range(10):
                row=scores[j*10:j*10+10]
                require(abs(sum(row)-1)<=1e-9 and min(row)>=0 and max(row)<=1,'PRE_BOARD_PROB')
                keys=sorted(range(10),key=lambda k:-row[k])[:3]
                require(masks[j]==sum(1<<k for k in keys) and -2<=merit[j]<=sum(row[k]for k in keys)+1e-12,'PRE_BOARD_RANKING')
            require(merit[pos-1]-max(merit[:pos-1]+merit[pos:])>1e-12 and masks[pos-1]==sum(1<<(k-1) for k in (a,b,c)),'PRE_BOARD_ACTUAL_SITE')
            panels.append([issue,p,stamp,data.hex()])
    save('joint-origins',dict(testOnly=True,formal=False,real=False,independent=False,source=SOURCE,version=577311397,boards=panels,abi='>ii114d10i'))

def commitment(rows):
    joined='\n'.join(rows).encode()
    return hashlib.sha256(joined).hexdigest()

def reveal(issue,opened):
    require(ui.DEVICE=='emulator-5554' and re.fullmatch('[0-9]{12}',issue) and issue==label_at(opened),'FIXTURE_TICK')
    previous=label_at(opened-60000)
    numbers=random.Random(2026731+len(TICKS)).sample(list(range(1,11)),10)
    marker='R815_DRAW_V2|'+issue+'|'+'|'.join(map(str,numbers))
    h=hashlib.sha256(marker.encode()).hexdigest()
    now="CAST((julianday('now')-2440587.5)*86400000 AS INTEGER)"
    # Only the synthetic input is appended. Never touch status, predictions, settlement or permissions.
    # Count visible predraw commitments inside the same transaction BEFORE appending this draw.
    pre="SELECT count(*),coalesce(sum(act),0) FROM r27_live_frozen WHERE status='FROZEN' AND hit=-1 AND target_issue='"+issue+"' AND frozen_at<deadline_at AND deadline_at="+str(opened)+";"
    raw=json.dumps(dict(engineering=True,issue=issue,numbers=numbers),separators=(',',':'))
    bind_board=sql_on_fixture("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='r24_board_predraw'")==['1']
    cmd=("BEGIN IMMEDIATE; "+pre+evidence_sql(issue,bind_board)+
        "SELECT hex(f.policy_hash),hex(s.status) FROM r27_live_frozen f LEFT JOIN r27_live_shadow s ON f.policy_hash=s.policy_hash "+
        "WHERE f.status='FROZEN' AND f.target_issue='"+issue+"' ORDER BY f.policy_hash,f.target_ordinal;"+
        "INSERT INTO draws(issue,open_time,fetch_time,source_line,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,raw_json,dirty,first_seen_at,draw_hash_version,draw_hash_v2) SELECT "+
        "'"+issue+"',"+str(opened)+","+now+",'"+FEED+"',"+','.join(map(str,numbers))+",'"+raw+"',0,"+now+",2,'"+h+"' "+
        "WHERE "+now+">="+str(opened)+" AND (SELECT count(*) FROM draws) BETWEEN 5000 AND "+str(5000+len(TICKS))+
        " AND (SELECT count(*) FROM draws WHERE source_line='ISOLATED_ENGINEERING_OVERLAY')=(SELECT count(*) FROM draws)-"+str(len(TICKS))+
        " AND (SELECT count(*) FROM draws WHERE source_line='"+FEED+"')="+str(len(TICKS))+
        " AND (SELECT min(open_time) FROM draws)="+str(opened)+"-60000*(SELECT count(*) FROM draws)"+
        " AND (SELECT max(issue) FROM draws)='"+previous+"' AND NOT EXISTS(SELECT 1 FROM trades);"+
        " SELECT changes(); COMMIT;")
    # Tracing the JVM can briefly stall adb or SQLite on an overloaded AVD.
    # Refuse to retry after an ambiguous write or a changed input head.
    try:
        result=sql_on_fixture(cmd)
    except (RuntimeError,subprocess.TimeoutExpired) as original:
        prior=sql_on_fixture("SELECT max(issue),count(CASE WHEN source_line='"+FEED+"' THEN 1 END) FROM draws")
        if prior!=[previous+"|"+str(len(TICKS))]:raise ValueError("TICK_COMMIT_UNKNOWN") from original
        require(ms()-opened<360000,'OFFLINE_CLOCK')
        print("CLOCK_BUSY_UNCHANGED_RETRY",issue,flush=True)
        result=sql_on_fixture(cmd)
    require(len(result)>=2 and result[-1]=='1','DRAW_NOT_APPENDED')
    total,actions=map(int,result[0].split('|'))
    require(len(result)==2+2*total,'PREEXISTING_RESULT')
    frozen=commitment(result[1:1+total])
    roles={bytes.fromhex(a).decode():bytes.fromhex(b).decode()for a,b in (line.split('|') for line in result[1+total:-1])}
    require(len(roles)==total,'ROLE_DUPLICATE')
    record=dict(issue=issue,at=opened,beforeReveal=total,active=actions,drawHash=h,frozen=frozen,roles=roles,bind_board=bind_board)
    TICKS.append(record)
    save('tick-'+issue,record)
    print('CLOCK_TICK',issue,len(TICKS),total,actions,flush=True)

def feed(last,failures):
    opened=last+60000
    try:
        while not END.is_set():
            now=ms()
            if now<opened+1000:
                END.wait(min(20,(opened+1000-now)/1000));continue
            require(opened<=now and now-opened<360000 and len(TICKS)<190,'OFFLINE_CLOCK')
            reveal(label_at(opened),opened)
            opened+=60000
    except Exception as exc:
        failures.append(type(exc).__name__)
        print("TICK_ERROR",type(exc).__name__,str(exc) if isinstance(exc,ValueError) and re.fullmatch("[A-Z_]+",str(exc)) else 'OTHER',flush=True)

def verify_ticks(db):
    window=db.execute("SELECT issue,open_time,source_line FROM draws ORDER BY issue").fetchall()
    require(5000<=len(window)<=5000+len(TICKS),'RETAINED_COUNT')
    for i,(issue,slot,kind) in enumerate(window):
        require(slot==TICKS[-1]['at']-(len(window)-1-i)*60000 and issue==label_at(slot),'RETAINED_GAP')
        require(kind==(FEED if i>=len(window)-len(TICKS) else 'ISOLATED_ENGINEERING_OVERLAY'),'RETAINED_ORIGIN')
    entries=db.execute("SELECT issue,open_time,first_seen_at,draw_hash_v2,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM draws WHERE source_line=? ORDER BY issue",(FEED,)).fetchall()
    require(len(entries)==len(TICKS),'HISTORY_TICK_COUNT')
    counts={'marginFailures':0,'decided':0,'pass':0,'pending':0,'resolved':0,'acted':0,'hits':0,'beforeReveal':0}
    unique=set()
    outcomes=[]
    categories={}
    def append(key,hit,act):
        item=categories.setdefault(key,dict(decided=0,skipped=0,pending=0,acted=0,hits=0,maxRun=0,run=0))
        item['decided']+=1
        item['skipped']+=int(act==0)
        item['pending']+=int(hit==-1)
        if hit!=-1 and act:
            item['acted']+=1
            item['hits']+=hit
            item['run']=0 if hit else item['run']+1
            item['maxRun']=max(item['maxRun'],item['run'])
    for entry,ref in zip(entries,TICKS):
        issue,opened,seen,h,*digits=entry
        require(issue==ref['issue'] and h==ref['drawHash'] and opened==ref['at'] and seen>=opened,'HISTORY_CHANGED')
        rows=db.execute("SELECT policy_hash,target_ordinal,position,n1,n2,n3,act,frozen_at,deadline_at,hit,settled_at FROM r27_live_frozen WHERE status='FROZEN' AND target_issue=?",(issue,)).fetchall()
        require(len(rows)==ref['beforeReveal'] and sum(r[6] for r in rows)==ref['active'],'PREDRAW_CHANGED')
        actual=commitment(['|'.join(map(str,row))for row in db.execute(evidence_sql(issue,ref['bind_board']))])
        require(actual==ref['frozen'],'PREDRAW_REPLACED')
        require(len(set(digits))==10 and min(digits)==1 and max(digits)==10 and
                hashlib.sha256(('R815_DRAW_V2|'+issue+'|'+'|'.join(map(str,digits))).encode()).hexdigest()==h,'TICK_BODY')
        counts['beforeReveal']+=ref['beforeReveal']
        for policy,seq,pos,a,b,c,act,locked,deadline,hit,settled in rows:
            require((policy,seq) not in unique and 1<=pos<=10 and len({a,b,c})==3 and min(a,b,c)>0 and max(a,b,c)<=10,'FROZEN_KEY')
            unique.add((policy,seq))
            require(act in (0,1) and locked<deadline==opened<=seen,'PREDRAW_ORDER')
            role=ref['roles'][policy]
            group=('CONTROL' if role in ('CONTROL_I00','CONTROL_NULL') else 'GENERATED'
                  if role in ('ACTIVE','ACTIVE_REPAIR1','OBSERVE','OBSERVE_REPAIR1') else 'OTHER')
            append(group,hit,act)
            append(group+'|'+policy,hit,act)
            outcomes.append([issue,policy,role,pos,a,b,c,act,opened-locked,hit,settled-seen if settled else None])
            counts['marginFailures']+=int(locked>=deadline-5000)
            counts['decided']+=1
            counts['pass']+=int(act==0)
            if hit==-1:
                require(settled==0,'SETTLE_ORDER')
                counts['pending']+=1
            else:
                require(settled>=seen and hit==int(digits[pos-1] in (a,b,c)),'WRONG_LABEL')
                counts['resolved']+=1
                counts['acted']+=act
                counts['hits']+=act*hit
    require(not db.execute('SELECT count(*) FROM trades').fetchone()[0],'FORMAL_FORBIDDEN')
    tables={s[0] for s in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    if 'r29_freeze_verdict_r24' in tables:
        counts['verdicts']=db.execute("SELECT reason,count(*) FROM r29_freeze_verdict_r24 GROUP BY reason").fetchall()
    if 'r29_freeze_return_r24' in tables:
        counts['stamps']=db.execute("SELECT count(*) FROM r29_freeze_return_r24").fetchone()[0]
    for key,result in categories.items():
        if '|' not in key:
            result.pop('maxRun')
            result.pop('run')
            result['identities']=sum(name.startswith(key+'|') for name in categories)
        require(result['hits']<=result['acted']<=result['decided']-result['skipped'],'LEDGER_SCOPE')
    board_fixture(db,entries,TICKS)
    return dict(testOnly=True,preDrawIdentityChecked=True,perPolicy=categories,outcomes=outcomes,independent=False,real=False,count=len(entries),retained=len(window),retired=5000+len(entries)-len(window),**counts)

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

def render_info():
    # Numeric-only telemetry for this disposable emulator. HWUI counters are
    # cumulative, per application process, not a comparison to a user's device.
    result={}
    for kind,fields in (
        ('gfxinfo',{'frames':r'Total frames rendered:\s*(\d+)', 'janky':r'Janky frames:\s*(\d+)',
                    **{f'p{q}ms':rf'{q}th percentile:\s*(\d+)ms' for q in (50,90,95,99)}}),
        ('meminfo',{'pssKiB':r'TOTAL PSS:\s*(\d+)', 'javaKiB':r'^\s*Java Heap:\s*(\d+)',
                    'nativeKiB':r'^\s*Native Heap:\s*(\d+)', 'rssKiB':r'TOTAL RSS:\s*(\d+)'})
    ):
        try:
            data=ui.adb('shell','dumpsys',kind,PACKAGE,timeout=12)
            for name,pattern in fields.items():
                m=re.search(pattern,data,flags=re.M)
                if m:result[name]=int(m.group(1))
        except Exception:result[kind+'Unavailable']=1
    return result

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
        for name in ('draws','trades','r26_task','r27_dataset','r27_replay_dataset','r27_policy','r27_replay_score','r27_live_shadow','r27_live_frozen','r27_generation','r27_evolution_cursor','r27_chart_cache','r30r1_chart_cache','r30r1_research_measure','r30r1_analysis_run','r27_atom','r27_model_state','r27_expert_proposal','r27_cursor','r27_replay_receipt','r24_seed_path','r24_lab_issue','r24_lab_candidate','r24_lab_receipt','r27_atomnet_epoch','r27_atom_score','r27_molecule','r27_lineage','r27_opportunity','r27_task_error','r24_atom_feedback','r24_atom_predraw','r24_rank_validation','r24_evolution_calculation','r24_formula_execution','r29_atomnet_forecast','r29_model_checkpoint'):
            if name in names:out[name]=allrows('select count(*) from '+name)[0][0]
        require(out.get('trades',-1)==0,'NO_TRADES')
        if 'r26_task'in names:
            out['tasks']=allrows("select task_id,status,substr(coalesce(blocked_reason,''),1,146),steps,cursor from r26_task where task_id like 'r27-%' order by task_id")
            out['all']=allrows('select status,count(*),sum(steps) from r26_task group by status')
        if 'r27_evolution_cursor'in names:out['evo']=allrows('select generation,step,length(snapshot) from r27_evolution_cursor')
        if 'r27_chart_cache'in names:out['panels']=allrows('select panel_id,count(*),max(updated_at) from r27_chart_cache group by panel_id order by panel_id limit 38')
        if 'r27_live_shadow'in names:out['roster']=allrows("select status,count(*),min(through_ordinal),max(through_ordinal) from r27_live_shadow group by status")
        if 'r27_live_frozen'in names:out['frozen']=allrows("select status,count(*),sum(act),max(target_ordinal) from r27_live_frozen group by status")
        out['runtime']=allrows("select state_value from app_state where state_key='r817_runtime_epoch_version'")
        out['schemaNames']=sorted(n for n in names if any(x in n for x in ('r27_','r24_','startup','stall','fault','error','hold','phase','r341_','pending','block','ready'))) if index==0 or closing else []
        if 'app_state' in names:
            out['operatorReceipt']=allrows("SELECT state_value,updated_at FROM app_state WHERE state_key='r27_operator_abi'")
        if 'r27_task_error' in names:
            out['witnessErrors']=allrows("SELECT CASE WHEN recorded_at>=? THEN 'current' ELSE 'prior' END version,count(*) FROM r27_task_error WHERE task_id='r27-abi' AND message IN('R27_GOLDEN_SAMPLE:field_motion_tree:RANGE:BOARD_WORD','R27_GOLDEN_SAMPLE:field_interaction_tree:RANGE:BOARD_WORD') GROUP BY 1".replace('?',str(APK_BOUNDARY)))
        if 'r31_task_control' in names and 'r26_task' in names:
            out['ownerReentry']=allrows("SELECT t.task_id,t.status,t.wait_kind,t.steps,c.level,c.fault_rounds,t.fence FROM r26_task t JOIN r31_task_control c ON c.task_id=t.task_id WHERE t.task_id IN('r27-abi','r27-evolution','r27-atomnet','r27-live') ORDER BY 1")
        if 'r31_evolution_publication' in names and 'r27_evolution_cursor' in names:
            out['cursorReceipts']=allrows("SELECT p.generation,p.step,p.snapshot_bytes,p.completed_at,p.state FROM r31_evolution_publication p JOIN r27_evolution_cursor e ON e.loop=p.loop AND e.snapshot='R31_EVOLUTION_SNAPSHOT_V1:'||p.publication_id WHERE e.loop='MAIN_REPAIR1'")
        out['overlayStartMs']=APK_BOUNDARY
        if 'r24_retention_read_epoch' in names:
            out['protectedEpochs']=allrows("SELECT count(*),sum(token IS NOT NULL) FROM r24_retention_read_epoch")
        if 'r27_evolution_cursor' in names and 'r27_replay_dataset' in names:
            out['generationBase']=allrows("SELECT e.generation,e.step,d.rows,d.to_issue, e.updated_at FROM r27_evolution_cursor e LEFT JOIN r27_replay_dataset d USING(dataset_hash) WHERE e.loop='MAIN_REPAIR1'")
        out['protectedTriggers']=allrows("SELECT count(*) FROM sqlite_master WHERE type='trigger' AND instr(sql,'r24_retention_read_epoch')>0")
        if 'r24_evolution_calculation'in names:
            out['partial']=allrows('select phase,count(*),count(distinct scope),sum(length(value)),max(completed)-min(completed),max(completed) from r24_evolution_calculation group by phase')
        if 'r27_policy'in names:
            out['programs']=allrows('select state,count(*) from r27_policy group by state')
        if 'r30r1_chart_cache'in names:
            out['study']=allrows("select view_id,count(*),max(length(payload_json)) from r30r1_chart_cache where view_id in('R07','R08','R09') group by view_id")
        if 'r26_task'in names:
            out['claim']=allrows("select fence,status,steps,last_cpu_ms,last_progress from r26_task where task_id='r27-evolution'")
        if 'r24_formula_execution'in names:out['receipts']=allrows("select count(*) from r24_formula_execution")[0][0]
        print('EVO_DB',index,{k:out[k]for k in ('evo','programs','roster','frozen','partial','claim','receipts','study','r27_live_shadow','r27_generation','r27_replay_score')if k in out},flush=True)
        census={}
        # Summary from the closed, offline synthetic database only.
        # Never export a trace or credit a selection result to a live account.
        if closing and 'r27_generation' in names:
            material=[]
            for gen,body in db.execute("SELECT generation,detail_json FROM r27_generation WHERE loop='MAIN_REPAIR1' ORDER BY generation DESC LIMIT 18"):
                doc=json.loads(body)
                trials=doc.get('boardGrowthR24',[])
                allocation=doc.get('generatedByFamilyR344',{})
                row=dict(generation=gen,scheduled=allocation.get('I07'),attempts=len(trials),tree=[],studyStates={},proposed=0,origin=0)
                for trial in trials:
                    state=str(trial.get('state','UNKNOWN'))
                    domain=str(trial.get('domain','UNKNOWN'))
                    row['studyStates'][state]=1+row['studyStates'].get(state,0)
                    row['proposed']+=int(state=='PROPOSED')
                    row['origin']+=int(bool(trial.get('policy')))
                    if domain in ('field_anchored_cycles','field_inversion_law'):
                        study=dict(domain=domain,state=state,axes='spectrumDiscoveryR24' in trial,policy=bool(trial.get('policy')))
                        z=trial.get("posteriorTrialsR24")
                        if z is not None:
                            require(len(z)==8 and z[0]=='R24_DISCRETE_PERMUTATION_POSTERIOR_1' and z[1].startswith('('+domain+' ') and z[2].startswith('(field_transport ') and trial.get('positions')==1023 and trial.get('scope')=='H_TRAIN' and trial.get('independent') is False and trial.get('formal') is False,'OFFLINE_SPECTRUM_GROUP')
                            require(len(z[3])==4 and z[3][0]>=z[3][1]>=z[3][2]>=0 and z[3][3]<=46 and len(z[4])==len(z[5])==13,'OFFLINE_SPECTRUM_RECEIPT')
                            for u in z[4:6]:
                                require(u[0]>=u[2]+u[6]+u[8] and u[2]>=u[3]>=u[4]+u[5] and u[10]-u[9]-u[5]==u[11]-u[7]-u[4]>=0,'OFFLINE_SPECTRUM_SUPPORT')
                            study.update(fit=z[3],first=z[4],last=z[5],harm=z[6],stable=z[7])
                        row.setdefault('posterior',[]).append(study)
                    if domain not in ('field_motion_tree','field_interaction_tree'):continue
                    info=dict(domain=domain,state=state,axes='conditionalTransportAxes' in trial,policy=bool(trial.get('policy')))
                    t=trial.get('motionTreeR24')
                    if t is not None:
                        require(len(t)==20 and t[0]==('R24_FACTOR_CONTRAST_1' if domain=='field_interaction_tree' else 'R24_CAUSAL_MOTION_TREE_1') and trial.get('scope')=='H_TRAIN' and trial.get('positions')==1023 and trial.get('formal') is False and trial.get('independent') is False,'TREE_STUDY_SCOPE')
                        require(t[2]>=t[3]>=t[4]>=t[5]>=t[6]>=0 and 0<=t[11]<=min(t[9],t[10]),'TREE_STUDY_COUNTS')
                        info.update(issued=t[2],settled=t[3],nominated=t[4],judged=t[5],passed=t[6],depth=t[7],forecasts=t[8],applied=t[9],graded=t[10],changed=t[11],stale=t[12],residualTicks=t[13],gaps=t[16],skipped=t[17],carried=t[18],late=t[19])
                    row['tree'].append(info)
                stability=doc.get('stableSelectionR24') or {}
                if stability.get('scope')=='R24_SELECT_WALK_2':
                    require(stability.get('formal') is False and stability.get('independent') is False,'STABILITY_SCOPE')
                    row['counts']=stability['counts']
                    require(sum(row['counts'][1:6])==row['counts'][0],'STABILITY_COUNTS')
                    pair=stability.get('selected')
                    if pair and pair[1] and len(pair[1])==14:
                        seq=pair[1][-1]
                        require(set(seq)<=set('HL') and len(seq)==min(2000,pair[1][1]),'STABILITY_TAPE')
                        row['selectedCheckpoints']=max(0,len(seq)-249)
                material.append(row)
            census['conditionalStudies']=material
        if closing and 'r24_tree_origin' in names:
            census['conditionalOrigins']=allrows("SELECT count(*),count(DISTINCT t.policy_hash),count(DISTINCT t.target_ordinal),coalesce(sum(length(t.receipt)<>1696 OR b.frozen_at IS NULL OR f.frozen_at IS NULL OR b.frozen_at<>f.frozen_at),0),coalesce(sum(f.act=1),0),coalesce(sum(f.act=1 AND f.hit IN(0,1)),0) FROM r24_tree_origin t LEFT JOIN r24_board_predraw b USING(policy_hash,target_ordinal) LEFT JOIN r27_live_frozen f USING(policy_hash,target_ordinal)")
        if closing and 'r27_lineage' in names:
            census['lineageByGeneration']=allrows("SELECT generation,origin,role,operator,count(*),count(distinct child_hash),count(distinct parent_hash) FROM r27_lineage GROUP BY 1,2,3,4 ORDER BY generation DESC,origin,role,operator LIMIT 128")

        def count_group(table,sql):
            if table in names:
                try:census[table]=allrows(sql)
                except sqlite3.DatabaseError as e:
                    census[table]=dict(error=type(e).__name__)
                    if closing:raise
        count_group("r24_formula_execution","SELECT generation,count(*),sum(CASE WHEN fit_n>0 OR changed_n>0 THEN 1 ELSE 0 END),sum(CASE WHEN select_n>0 THEN 1 ELSE 0 END),sum(changed_n),min(train_from),max(train_to),min(select_from),max(select_to) FROM r24_formula_execution GROUP BY generation ORDER BY generation DESC LIMIT 40")
        count_group("r27_generation","SELECT generation,loop,births,rejected,no_op,duplicates,survivors,retired,verified FROM r27_generation ORDER BY generation DESC LIMIT 48")
        # Only telemetry of executed programs. Never promote or replay them from a probe.
        def components(alias):
            cases=[('field_interaction_tree','BOARD_INTERACTION'),('field_motion_tree','BOARD_TREE'),('field_k3_paired','BOARD_K3PAIRED'),('field_pair_epochs','BOARD_EPOCHS'),('field_order_effect','BOARD_SEQUENCE_EFFECT'),('field_exchange_regret','BOARD_REGRET'),('field_common_component','BOARD_COMMON'),('field_latent_mode','BOARD_MODE'),('field_first_passage','BOARD_PASSAGE'),('field_rectangle_odds','BOARD_ODDS'),('field_triplet_overlap','BOARD_TRIPLE'),('field_cohort','BOARD_COHORT'),('field_motif','BOARD_MOTIF'),('field_contrast','BOARD_CONTRAST'),('field_atomnet','BOARD_NEURAL'),('field_order','BOARD_ORDER'),('field_composition','BOARD_WORDS'),('field_partition','BOARD_BRANCH'),('field_local','BOARD_LOCAL'),('field_monodromy','BOARD_ORBIT'),('field_contraction','BOARD_CONTRACTION'),('field_blend','BOARD_MIX'),('field_preference','BOARD_LEARN_SITE'),('field_switch','BOARD_REGIME'),('field_transfer','BOARD_LINK'),('field_fragment','BOARD_PATH'),('field_transport','BOARD_TRANSFER'),('field_pool','BOARD_POOL'),('field_exchange','BOARD_EXCHANGE'),('field_relation','BOARD_CYCLE'),('field_compatible','BOARD_GRAPH'),('rank_partition','MEMBERSHIP'),('slate_credit','SET_CREDIT'),('receipt_','TIMED_TRANSPORT'),('tensor_','TENSOR'),('remap_','REMAP'),('orbit_','ORBIT'),('model_surface','PREPARED_MODEL'),('subset_','SUBSET')]
            return "CASE "+" ".join("WHEN instr("+alias+".spec_json,'("+test+"')>0 THEN '"+label+"'" for test,label in cases)+" ELSE 'OTHER_OR_UNRESOLVED' END"
        if 'r27_policy' in names and 'r24_formula_execution' in names:
            category=components('p')
            census['executionKinds']=allrows("SELECT e.generation,"+category+",count(*),sum(e.changed_n),sum(e.select_n),sum(e.acts),sum(e.hits) FROM r24_formula_execution e JOIN r27_policy p ON p.policy_hash=e.policy AND p.dataset_hash=e.dataset GROUP BY 1,2 ORDER BY 1 DESC,2 LIMIT 128")
        if 'r27_policy' in names:
            category=components('p')
            census['birthKinds']=allrows("SELECT p.birth_generation,"+category+",p.state,COUNT(*) FROM r27_policy p GROUP BY 1,2,3 ORDER BY 1 DESC,2,3 LIMIT 128")
            census['byFamily']=allrows("""SELECT p.idea_family,p.state,instr(p.spec_json,'"selector"')>0 AND instr(p.spec_json,'"position":0')>0,instr(p.spec_json,'"positions":1023')>0,COUNT(*),COUNT(DISTINCT p.policy_hash) FROM r27_policy p GROUP BY 1,2,3,4 ORDER BY 1,2,3,4 LIMIT 240""")
            if 'r24_formula_execution' in names:
                census['familyFit']=allrows("""SELECT p.idea_family,instr(p.spec_json,'"position":0')>0,e.generation,COUNT(*),COUNT(DISTINCT p.policy_hash),sum(e.fit_n),sum(e.changed_n),sum(e.select_n),sum(e.acts),sum(e.hits) FROM r24_formula_execution e JOIN r27_policy p ON p.policy_hash=e.policy AND p.dataset_hash=e.dataset GROUP BY 1,2,3 ORDER BY 3 DESC,1,2 LIMIT 240""")
        if 'r27_generation' in names:
            census['familyResearch']=allrows("""SELECT generation,loop,instr(detail_json,'jointParentWaitR24')>0,instr(detail_json,'jointMethods372')>0,instr(detail_json,'boardNominationR24')>0,instr(detail_json,'boardParentsR24')>0,instr(detail_json,'geometryPathsR24')>0,instr(detail_json,'jointEpochFitR24')>0,instr(detail_json,'jointK3FitR24')>0,instr(detail_json,'movementFieldR24')>0,instr(detail_json,'ordinalPathContest')>0,instr(detail_json,'jointAtomPriorR24')>0 FROM r27_generation ORDER BY 1 DESC,2 LIMIT 96""")
        if closing and {'r24_board_predraw','r27_live_frozen','r27_policy'}<=set(names):
            census['byFamilyPosition']=allrows("""SELECT k.idea_family,f.policy_hash,f.position,COUNT(*),sum(f.act),SUM(CASE WHEN f.act=1 AND f.hit IN(0,1) THEN 1 ELSE 0 END),SUM(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),SUM(CASE WHEN length(b.board)<>960 OR b.frozen_at<>f.frozen_at THEN 1 ELSE 0 END) FROM (SELECT policy_hash,min(idea_family) idea_family FROM r27_policy GROUP BY policy_hash HAVING count(DISTINCT idea_family)=1) k JOIN r27_live_frozen f USING(policy_hash) JOIN r24_board_predraw b USING(policy_hash,target_ordinal) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 480""")
        if 'r31_runtime_fault' in names:
            census['recovery']=allrows("SELECT task_id,category,count(*) FROM r31_runtime_fault WHERE instr(cause_chain_json,'PIN_ORIGINAL_RECOVERY_VERIFY')>0 OR instr(stack,'ColdPinR24')>0 GROUP BY 1,2 ORDER BY 1,2 LIMIT 128")
        if 'r27_live_shadow' in names:
            category=components('s')
            tag="CASE WHEN s.reason GLOB 'INITIAL_H_SELECT_G[0-9]*' THEN 'INITIAL' WHEN s.reason GLOB 'EXPLORATION_H_SELECT_G[0-9]*' THEN 'EXPLORATION' WHEN s.reason GLOB 'LEFT_EXPLORATION_G[0-9]*' THEN 'RETIRED' ELSE 'OTHER' END"
            census['rosterKinds']=allrows("SELECT "+category+","+tag+",s.status,count(*) FROM r27_live_shadow s GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
        if 'r24_board_predraw' in names and 'r27_eprocess' in names and 'r27_live_shadow' in names:
            census['learningBoards']=allrows("SELECT "+category+","+tag+",s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['routeBoards']=allrows("SELECT "+category+",instr(s.spec_json,'PAIRED_ROLE_ROUTING_1')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['orderBoards']=allrows("SELECT "+category+",instr(s.spec_json,'JOINT_RANK_PERMANENT_1')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['cohortBoards']=allrows("SELECT "+category+",instr(s.spec_json,'FULL_SUBSET_CHARACTER_1')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['matchedBoards']=allrows("SELECT "+category+",instr(s.spec_json,'SAME_ISSUE_EXCHANGE_1')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['renewalBoards']=allrows("SELECT "+category+",instr(s.spec_json,'[-24,29,')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['motifBoards']=allrows("SELECT "+category+",instr(s.spec_json,'JOINT_PARTITION_SCORE_1')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['contrastBoards']=allrows("SELECT "+category+",instr(s.spec_json,'JOINT_RECTANGLE_NETWORK_1')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['rankedSignalBoards']=allrows("SELECT "+category+",instr(s.spec_json,'[-24,8,')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            census['neuralBoards']=allrows("SELECT "+category+",instr(s.spec_json,'ATOMNET_COMPLETE_MATCHING_1')>0,s.status,count(DISTINCT s.policy_hash),count(*),count(DISTINCT b.target_ordinal),sum(f.act),sum(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),sum(CASE WHEN f.settled_at>0 THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) JOIN r27_live_shadow s ON s.policy_hash=b.policy_hash WHERE s.global_index=0 AND s.semantic_abi='' AND s.status IN ('OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND f.status='FROZEN' AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.base_policy,s.policy_hash)) GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 160")
            if 'r30_model_call' in names and 'r30_model_surface' in names:
                census['tenNetworkRows']=allrows("SELECT count(*),coalesce(sum(n=10 AND k=10 AND m=1 AND h=1),0),count(DISTINCT target_ordinal) FROM (SELECT target_ordinal,model_hash,count(*) AS n,count(DISTINCT position) AS k,count(DISTINCT model_available_at) AS m,count(DISTINCT history_hash) AS h FROM r30_model_surface WHERE position BETWEEN 1 AND 10 GROUP BY target_ordinal,model_hash)")
                census['tenNetworkCalls']=allrows("SELECT count(*),coalesce(sum(n=10 AND k=10 AND m=1 AND a=10 AND clock=1),0),count(DISTINCT target_ordinal) FROM (SELECT c.policy_hash,c.target_ordinal,count(*) AS n,count(DISTINCT c.position) AS k,count(DISTINCT c.model_hash) AS m,sum(c.required_count=10) AS a,count(DISTINCT c.frozen_at) AS clock FROM r30_model_call c JOIN r27_live_shadow s ON s.policy_hash=c.policy_hash WHERE instr(s.spec_json,'ATOMNET_COMPLETE_MATCHING_1')>0 AND c.status='MATCHED' GROUP BY c.policy_hash,c.target_ordinal)")

        if 'r30r1_research_measure' in names:
            census['trackedPair']=allrows("SELECT kind,count(*),sum(evaluated_calendar_issues) FROM r30r1_research_measure WHERE kind IN ('ATOM_PAIRED_GAIN','MATRIX_COUNTERFACTUAL') GROUP BY 1 ORDER BY 1")
        if 'r27_policy' in names:
            census['adaptiveActions']=allrows("""SELECT p.birth_generation,p.state,COUNT(*) FROM r27_policy p WHERE instr(p.spec_json,'"conditionalRuleR24":[-24,')>0 GROUP BY 1,2 ORDER BY 1,2 LIMIT 24""")
        if 'r27_generation' in names:
            census['questions']=allrows("SELECT generation,instr(detail_json,'boardActionR24')>0,instr(detail_json,'fieldFeedbackR24')>0,instr(detail_json,'jointMethods372')>0,instr(detail_json,'siteContest')>0,instr(detail_json,'jointCalibration')>0 FROM r27_generation WHERE loop='MAIN_REPAIR1' ORDER BY generation DESC LIMIT 24")
            census['axisDiscovery']=allrows("SELECT generation,instr(detail_json,'DISJOINT_FIELD_TRANSFER_1')>0,instr(detail_json,'CENTERED_TRANSPORT')>0,instr(detail_json,'ANTISYMMETRIC_CURRENT')>0,instr(detail_json,'CROSS_BLOCK_PAIR')>0,instr(detail_json,'pairedPaths')>0,instr(detail_json,'field_contrast')>0 FROM r27_generation WHERE loop='MAIN_REPAIR1' ORDER BY generation DESC LIMIT 24")
            census['wholeBoardRepair']=allrows("SELECT generation,instr(detail_json,'boardParentsR24')>0,instr(detail_json,'TRAIN_EXPOSURE_DRIFT_1')>0,instr(detail_json,'I10Result')>0,instr(detail_json,'I11Result')>0,instr(detail_json,'I13Result')>0,instr(detail_json,'TRAIN_BOARD_AND_ACTION_1')>0,instr(detail_json,'field_innovation')>0 FROM r27_generation WHERE loop='MAIN_REPAIR1' ORDER BY generation DESC LIMIT 24")
            census['wholeBoardFlow']=allrows("SELECT generation,instr(detail_json,'PAIRED_POSITION_FLOW_1')>0,instr(detail_json,'DISJOINT_ADDRESS_MOMENTS_1')>0,instr(detail_json,'ORDERED_ROW_INDUCTION_1')>0,instr(detail_json,'R24_SITE_INNOVATION_1')>0,instr(detail_json,'R24_CONDITIONAL_K3_PERMUTATIONS_1')>0,length(CAST(detail_json AS BLOB)) FROM r27_generation WHERE loop='MAIN_REPAIR1' ORDER BY generation DESC LIMIT 12")
        views={row[0] for row in db.execute("SELECT name FROM sqlite_master WHERE type='view'")}
        if 'r31_atom_score_visible' in views:
            census['publishedAtoms']=allrows("SELECT state,derived,count(*),max(n_select),max(n_holdout) FROM r31_atom_score_visible GROUP BY 1,2")
        if 'r31_molecule_visible' in views:
            census['publishedMolecules']=allrows("SELECT generation,state,count(*) FROM r31_molecule_visible GROUP BY 1,2 ORDER BY generation DESC LIMIT 60")
        if 'r31_atomnet_sample_stage' in names:
            census['hotRows']=allrows("SELECT count(*),min(sample_index),max(sample_index) FROM r31_atomnet_sample_stage")
            census['workingIndex']=allrows("SELECT name FROM sqlite_master WHERE type='index' AND name='r24_atomnet_samples_by_row'")
        if 'r24_atom_predraw' in names and 'r24_atom_feedback' in names:
            census['callsByKind']=allrows("SELECT p.kind,count(DISTINCT p.target),count(f.position),sum(f.selected),sum(f.selected*f.ranked_hit),sum(f.ranked_hit),min(p.deadline-p.frozen_at),max(p.through_ordinal-p.ordinal) FROM r24_atom_predraw p LEFT JOIN r24_atom_feedback f ON f.namespace=p.namespace AND f.target=p.target GROUP BY 1")
            if closing:
                census['networkCalls']=allrows("SELECT p.target,p.kind,p.chosen_position,p.depth,p.deadline-p.frozen_at,p.ordinal-p.through_ordinal,count(f.position),sum(f.selected),sum(f.selected*f.ranked_hit),sum(f.ranked_hit),max(f.calibration_n) FROM r24_atom_predraw p LEFT JOIN r24_atom_feedback f ON f.namespace=p.namespace AND f.target=p.target GROUP BY p.namespace,p.target ORDER BY p.ordinal LIMIT 300")
        if {'r29_opportunity_member_r24','r27_live_frozen','r29_freeze_return_r24','r29_freeze_verdict_r24'}<=names:
            exact="""SELECT m.policy_hash,m.target_ordinal,m.target_issue,m.role,m.registered_status,m.scheduled_at,CASE WHEN t.on_time=1 AND t.target_issue=m.target_issue AND f.target_issue=m.target_issue AND f.status IN('FROZEN','ABSTAIN_SET_SUPPORT') AND (v.reason IS NULL OR v.reason='VALID') THEN 1 ELSE 0 END AS frozen,CASE WHEN f.status='FROZEN' AND f.act=1 THEN 1 ELSE 0 END AS decision,CASE WHEN v.reason='VALID' AND v.target_issue=m.target_issue AND v.stamp_hash=t.stamp_hash AND v.hit=f.hit AND v.settled_at=f.settled_at THEN 1 ELSE 0 END AS completed,CASE WHEN f.status='DEADLINE_MISSED' OR t.returned_at>=f.deadline_at-5000 OR v.reason IN('SCHEDULED_MARGIN_MISSED','ACTUAL_MARGIN_MISSED','FIRST_SEEN_BEFORE_RETURN') THEN 1 ELSE 0 END AS missed FROM r29_opportunity_member_r24 m LEFT JOIN r27_live_frozen f ON f.policy_hash=m.policy_hash AND f.target_ordinal=m.target_ordinal LEFT JOIN r29_freeze_return_r24 t ON t.policy_hash=m.policy_hash AND t.target_ordinal=m.target_ordinal LEFT JOIN r29_freeze_verdict_r24 v ON v.policy_hash=m.policy_hash AND v.target_ordinal=m.target_ordinal"""
            census['eligibleByRole']=allrows("SELECT role,count(DISTINCT target_ordinal),count(*),sum(frozen),sum(frozen*decision),sum(frozen*completed),sum(missed) FROM ("+exact+") GROUP BY role ORDER BY role")
            if closing:
                census['observerRounds']=allrows("SELECT target_ordinal,count(*),sum(frozen),sum(frozen*decision),sum(frozen*completed),sum(missed),max(scheduled_at)-min(scheduled_at) FROM ("+exact+") WHERE role='OBSERVER' GROUP BY target_ordinal ORDER BY target_ordinal LIMIT 650")
                census['observerReturn']=allrows("SELECT m.target_ordinal,count(*),sum(t.on_time),min(t.returned_at-m.scheduled_at),max(t.returned_at-m.scheduled_at),min(f.deadline_at-t.returned_at) FROM r29_opportunity_member_r24 m JOIN r29_freeze_return_r24 t USING(policy_hash,target_ordinal) JOIN r27_live_frozen f USING(policy_hash,target_ordinal) WHERE m.role='OBSERVER' GROUP BY m.target_ordinal ORDER BY m.target_ordinal LIMIT 650")
                census['observerReason']=allrows("SELECT coalesce(v.reason,'WAIT'),coalesce(f.status,'UNFROZEN'),count(*) FROM r29_opportunity_member_r24 m LEFT JOIN r27_live_frozen f USING(policy_hash,target_ordinal) LEFT JOIN r29_freeze_verdict_r24 v USING(policy_hash,target_ordinal) WHERE m.role='OBSERVER' GROUP BY 1,2")
                if 'r30_pit_violation' in names:
                    census['pendingSource']=allrows("SELECT code,count(*),count(DISTINCT target_ordinal) FROM r30_pit_violation WHERE source='LIVE_WAIT' GROUP BY code")
        if 'r34_atomnet_optimizer_step' in names:
            census['gradientWall']=allrows("SELECT role,count(*),sum(sample_count),min(recorded_at),max(recorded_at),min(adam_step),max(adam_step),count(DISTINCT dataset_hash) FROM r34_atomnet_optimizer_step GROUP BY role")
        if 'r34_atomnet_optimizer_step' in names and 'r31_atomnet_publication' in names:
            census['optimizerClosed']=allrows("SELECT g.role,count(*),sum(g.sample_count),sum(g.parameter_change>0),sum(p.status='PUBLISHED' AND p.state_hash=g.state_hash AND p.dataset_hash=g.dataset_hash AND p.previous_state_hash=g.previous_state_hash),count(DISTINCT p.publication_id) FROM r34_atomnet_optimizer_step g LEFT JOIN r31_atomnet_publication p ON g.publication_id=p.publication_id GROUP BY g.role")
            if closing:
                for role,n,rows,updated,bound,unique in census['optimizerClosed']:
                    require(n==bound==unique,'OFFLINE_TRAINING_MANIFEST_LINK')
        if 'r27_expert_proposal' in names:
            census['expertWhole']=allrows("SELECT generation,expert,policy_hash IS NOT NULL,instr(proposal_json,'R24_JOINT_EXPERT_PATH_1')>0,instr(proposal_json,'R24_JOINT_EXPERT_SEED_1')>0 FROM r27_expert_proposal ORDER BY rowid DESC LIMIT 100")
        count_group("r24_expert_gate","SELECT generation,outcome,count(*) FROM r24_expert_gate GROUP BY generation,outcome ORDER BY generation DESC LIMIT 80")
        if closing and 'r27_live_frozen' in names and 'r27_live_shadow' in names:
            census['freezeDelays']=allrows("SELECT f.target_ordinal,f.status,s.status,count(*),min(f.deadline_at-f.frozen_at),max(f.deadline_at-f.frozen_at),min(f.deadline_at-s.promoted_at),max(f.deadline_at-s.promoted_at) FROM r27_live_frozen f LEFT JOIN r27_live_shadow s ON f.policy_hash=s.policy_hash GROUP BY 1,2,3 ORDER BY 1,2,3")
        if closing and 'r31_runtime_fault' in names:
            census['faultOwners']=allrows("SELECT task_id,category,count(*),sum(instr(cause_chain_json,'R30_PREPARED_TASK_CLAIM')>0),sum(instr(cause_chain_json,'CP3_DB_BUSY_DEADLINE')>0) FROM r31_runtime_fault GROUP BY 1,2 ORDER BY 1,2 LIMIT 320")
        if closing and 'r27_expert_proposal' in names and 'r24_expert_gate' in names:
            frozen=[]
            for gen,expert,doc,child in db.execute("SELECT generation,expert,proposal_json,policy_hash FROM r27_expert_proposal ORDER BY rowid"):
                data=json.loads(doc).get('sourceInputs') or {}
                t=data.get('jointSeedR24') or data.get('jointExpertR24')
                if t is None:continue
                require(t.get('positions')==1023 and child and t.get('candidate')==child and t.get('scope')=='H_TRAIN' and t.get('lineage')==data.get('parentsR24'),'OFFLINE_EXPERT_PATH')
                ticket=hashlib.sha256(doc.encode('utf8')).hexdigest()
                gate=db.execute('SELECT outcome FROM r24_expert_gate WHERE generation=? AND ticket=? AND child=?',(gen,ticket,child)).fetchone()
                frozen.append([gen,expert,child,t,gate[0] if gate else 'NO_GATE'])
            census['expertPrograms']=frozen
        if 'r30r1_chart_cache' in names:
            census['expertMap']=allrows("SELECT frame_id,updated_at,instr(payload_json,'sitePairsR24')>0 FROM r30r1_chart_cache WHERE view_id='R09' ORDER BY updated_at DESC LIMIT 80")
            if closing:
                frames=[]
                for key,payload in db.execute("SELECT frame_id,payload_json FROM r30r1_chart_cache WHERE view_id='R09' AND instr(payload_json,'sitePairsR24')>0 ORDER BY updated_at DESC LIMIT 32"):
                    for p in json.loads(payload).get('points',[]):
                        if 'sitePairsR24' not in p:continue
                        field=p['sitePairsR24']
                        require(len(field)==100 and sum(field)==p['rankedBoards'] and p['matchedBoards']>=p['rankedBoards'] and p['position']==0 and p['gateVerifiedR24'] and sum(k for i,k in enumerate(field)if i%11!=0)==p['siteDifferences'],'OFFLINE_EXPERT_MATRIX')
                        frames.append([key,p['label'],p['parentHash'],p['childHash'],p['matchedBoards'],p['rankedBoards'],p['siteDifferences'],field,p['n'],p['value']])
                census['expertFrames']=frames
        if 'r24_formula_sites' in names:
            census['siteHistory']=allrows("SELECT COUNT(*),coalesce(SUM(n),0),SUM(CASE WHEN 2*n<>length(sites) THEN 1 ELSE 0 END) FROM r24_formula_sites")
        if 'r24_molecule_domain' in names:
            census['wholeMolecules']=allrows("SELECT count(*),count(distinct first_parent),count(distinct second_parent) FROM r24_molecule_domain WHERE view_id='R07' AND position=0")
        if 'r31_molecule_stage' in names:
            census['components']=allrows("SELECT generation,state,count(*),sum(instr(reason,'十位训练')>0),count(distinct substr(definition,instr(definition,'@')+1)) FROM r31_molecule_stage GROUP BY generation,state ORDER BY generation DESC LIMIT 20")
        if 'r24_board_reference' in names:
            census['references']=allrows("SELECT r.kind,count(*),sum(r.prior<>f.position),sum(f.act),sum(f.act=1 and f.settled_at>0 and f.position<>r.prior) FROM r24_board_reference r join r27_live_frozen f using(policy_hash,target_ordinal) group by r.kind")
        if 'r24_field_domain' in names:
            census['fieldStudies']=allrows("SELECT view_id,COUNT(*) FROM r24_field_domain GROUP BY view_id ORDER BY 1 LIMIT 24")
        if 'r24_board_predraw' in names and 'r27_live_frozen' in names:
            census['tenPositions']=allrows("SELECT f.policy_hash,f.position,COUNT(*),SUM(f.act),SUM(CASE WHEN f.act=1 AND f.hit>=0 THEN 1 ELSE 0 END),SUM(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),SUM(CASE WHEN length(b.board)<>960 OR b.frozen_at<>f.frozen_at THEN 1 ELSE 0 END) FROM r24_board_predraw b JOIN r27_live_frozen f USING(policy_hash,target_ordinal) GROUP BY f.policy_hash,f.position ORDER BY f.policy_hash,f.position LIMIT 320")
            if closing:
                census['mappedPrograms']=allrows("SELECT DISTINCT s.policy_hash,"+components('s')+" FROM r27_live_shadow s JOIN r24_board_predraw b ON b.policy_hash=s.policy_hash ORDER BY s.policy_hash")
            census['boardGaps']=allrows("SELECT COUNT(*) FROM r27_live_frozen f JOIN r27_live_shadow s USING(policy_hash) LEFT JOIN r24_board_predraw b ON f.policy_hash=b.policy_hash AND b.target_ordinal=f.target_ordinal WHERE f.status='FROZEN' AND instr(s.spec_json,'(field_')>0 AND b.board IS NULL")
        if 'r27_live_shadow' in names and 'r27_live_frozen' in names:
            category=components('s')
            census['observedKinds']=allrows("SELECT "+category+",s.status,f.status,count(distinct f.policy_hash),count(*),sum(f.act),sum(case when f.act=1 and f.hit=1 and f.settled_at>0 then 1 else 0 end),sum(case when f.act=1 and f.hit in (0,1) and f.settled_at>0 then 1 else 0 end) FROM r27_live_frozen f JOIN r27_live_shadow s ON s.policy_hash=f.policy_hash GROUP BY 1,2,3 ORDER BY 1,2,3 LIMIT 128")
        count_group("r27_policy","SELECT birth_generation,count(*),count(distinct idea_family) FROM r27_policy GROUP BY birth_generation ORDER BY birth_generation DESC LIMIT 40")
        count_group("r30_frozen_confirm","SELECT state,registration_state,verified,count(*) FROM r30_frozen_confirm GROUP BY state,registration_state,verified")
        count_group("r30r1_analysis_run","SELECT status,count(*) FROM r30r1_analysis_run GROUP BY status")
        count_group("r31_improvement_operator_attempt","SELECT operation,attempt_state,count(*),max(slice_start) FROM r31_improvement_operator_attempt GROUP BY operation,attempt_state")
        count_group("r27_atom_score","SELECT state,derived,count(*),max(n_select),max(n_holdout) FROM r27_atom_score GROUP BY state,derived")
        count_group("r27_atomnet_epoch","SELECT split,count(*),max(epoch) FROM r27_atomnet_epoch GROUP BY split")
        count_group("r24_atom_predraw","SELECT kind,window_id,count(*),min(depth),max(depth),count(DISTINCT chosen_position) FROM r24_atom_predraw GROUP BY kind,window_id ORDER BY kind,window_id LIMIT 16")
        count_group("r24_atom_feedback","SELECT role,count(*),sum(selected),max(calibration_n) FROM r24_atom_feedback GROUP BY role")
        count_group("r31_mainline_choice","SELECT status,count(*),max(effective_from_ordinal) FROM r31_mainline_choice GROUP BY status")
        count_group("r27_certificate","SELECT status,count(*) FROM r27_certificate GROUP BY status")
        count_group("r24_resource_grant","SELECT g.task,sum(p.n),count(*) FROM r24_resource_grant g JOIN r24_grant_packet p ON p.grant_id=g.id GROUP BY g.task ORDER BY g.task")
        count_group("r24_resource_execution","SELECT g.task,e.outcome,count(*),sum(e.cpu_ns),sum(e.units) FROM r24_resource_grant g JOIN r24_resource_execution e ON e.grant_id=g.id GROUP BY g.task,e.outcome ORDER BY g.task,e.outcome")
        count_group("r24_grant_packet","SELECT count(*),sum(n) FROM r24_grant_packet")
        count_group("r34_atomnet_optimizer_step","SELECT role,count(*),max(adam_step),sum(sample_count) FROM r34_atomnet_optimizer_step GROUP BY role")
        count_group("r31_atomnet_publication","SELECT status,count(*),max(materialized_samples),count(model_hash) FROM r31_atomnet_publication GROUP BY status")
        count_group("r24_atom_input_plan","SELECT train_rows,select_rows,short_or_late FROM r24_atom_input_plan ORDER BY as_of DESC LIMIT 2")
        count_group("r33_atomnet_progress_head","SELECT effective_phase,materialized_samples,materialization_required_samples,pretrain_samples,online_position_updates,epoch,phase_offset,next_position,published_at FROM r33_atomnet_progress_head WHERE owner='ATOMNET_TEN_R24_PIT1'")
        count_group("r324_atomnet_sample_archive","SELECT count(*),sum(row_count),min(row_count),max(row_count) FROM r324_atomnet_sample_archive")
        count_group("r24_atom_input","SELECT role,count(*),min(depth),max(depth) FROM r24_atom_input GROUP BY role")
        if 'r27_policy' in names:
            census['byState']=allrows("SELECT birth_generation,state,CASE WHEN state_reason LIKE 'R_:%' THEN substr(state_reason,1,78) ELSE 'OTHER' END why,count(*) FROM r27_policy GROUP BY birth_generation,state,why ORDER BY birth_generation DESC,count(*) DESC LIMIT 128")
        out["countsByRole"]=census
        if 'r27_task_error' in names:
            # Only this synthetic case. No SQL, free-form messages, paths,
            # credentials, bind values or application database are exported.
            def scope(msg,stack):
                codes=re.findall(r"\b(?:R[0-9][A-Z0-9_]{2,90}|[A-Z][A-Z0-9]+_[A-Z0-9_]{3,90}|[A-Za-z]+(?:Error|Exception)|[rR][0-9]{2,4}_[a-z][a-z0-9_]{2,78})\b",msg+' '+stack)
                frames=re.findall(r"(?:com\.ethk3\.novaonepro\.(?:strategyv2\.)?)?([A-Za-z0-9_$]+\.[a-zA-Z<>0-9_$]+\([A-Za-z0-9_]+\.java:\d+\))",stack)
                flat=re.findall(r"\b\w{1,62}\.java:\d{1,6}\b",stack)
                # Restrict diagnostic tags to declared writer enums, never row contents.
                known=set('LOCK_BUSY TEMP_TIMEOUT CANCELLED STALE_OWNER DEPENDENCY RESOURCE_MEMORY RESOURCE_QUEUE MISSING_SOURCE DISK_FULL DB_CORRUPT INTEGRITY BUG BEGIN BODY END ADMISSION BEFORE_SQL WAIT PREPARE POOL_PREPARE READBACK ROLLED_BACK COMMITTED COMMITTED_DIAGNOSTIC_FAILED UNKNOWN'.split())
                tags=[k+'='+v for k,v in re.findall(r'(category|phase|commitOutcome)=([A-Z][A-Z0-9_]{1,34})',msg+' '+stack) if v in known]
                return [list(dict.fromkeys(tags+codes))[:23],(frames or flat)[:38]]
            out['faults']=[]
            tasks=('r27-observatory-r1','r27-study-r1','r27-evolution','r27-live','r27-confirm','r27-atoms','r27-atomnet','r27-atomnet-archive')
            for task,kind,msg,stack in allrows("SELECT task_id,error_class,message,stack FROM r27_task_error ORDER BY error_id DESC LIMIT 100"):
                if task not in tasks and not re.fullmatch(r"r27-[a-z0-9-]{1,55}",task):continue
                info=[task,kind.rsplit('.',1)[-1],*scope(msg,stack)]
                if info not in out['faults']:out['faults'].append(info)
            if 'r31_runtime_fault' in names:
                # Preserve event counts for rejected operations separately
                # from the number of failed tasks. The writer phase can
                # include an unconditional END after a rejected statement.
                checks=[]
                for op,phase,kind,outcome,repeats,cause,last,stack in allrows("SELECT operation,phase,category,commit_outcome,occurrences,cause_chain_json,last_cause_chain_json,last_stack FROM r31_runtime_fault WHERE task_id IN ('r27-observatory-r1','r27-live','r27-abi','r27-evolution') AND last_wall_ms>="+str(int(APK_BOUNDARY))+" ORDER BY last_wall_ms DESC LIMIT 96"):
                    if not re.fullmatch(r'[A-Za-z][A-Za-z0-9_]{1,86}',op or ''):continue
                    causes=(cause or '')+' '+(last or '')
                    codes,where=scope(causes,stack or '')
                    columns=sorted(set(re.findall(r'\b(?:r[23]\w{0,3}_|v57_|cp12_)[a-z0-9_]{1,58}\.[a-z][a-z0-9_]{1,59}\b',causes)))
                    tokens=[k for k in ('UNIQUE constraint failed','FOREIGN KEY constraint failed','NOT NULL constraint failed','CHECK constraint failed','SQLiteConstraintException','R27_WRITE_PRECONDITION','R31_RECEIPT_PAYLOAD','R31_FENCE','R31_DEPENDENCY','R31_CHUNK','SQLiteBusyException','SQLiteFullException') if k in causes]
                    if not all(re.fullmatch(r'[A-Z][A-Z0-9_]{0,43}',s or '') for s in (phase,kind,outcome)):continue
                    checks.append([op,phase,kind,outcome,repeats,codes,tokens,columns[:10],where[-5:]])
                out['writeDiagnosis']=checks
                if 'r30r1_research_measure' in names:
                    out['modelPairBreakdown']=allrows("SELECT kind,count(*),count(distinct from_ordinal) FROM r30r1_research_measure WHERE kind IN ('MODEL_PAIR_FROZEN','MODEL_PAIR_SETTLED') GROUP BY kind")
                out['guardDefinitions']=allrows("SELECT count(*) FROM sqlite_master WHERE type='trigger' AND tbl_name='r26_feedback' AND name GLOB 'r24_source_r26_feedback_[123]'")
                for task,category,phase,cause,stack in allrows("SELECT task_id,category,phase,cause_chain_json,stack FROM r31_runtime_fault ORDER BY last_wall_ms DESC LIMIT 120"):
                    if task not in tasks:continue
                    info=[task,category,*scope(cause,stack)]
                    if info not in out['faults']:out['faults'].append(info)
            if "r31_runtime_fault" in names:
                recent=[]
                for task,category,cause,stack in allrows("SELECT task_id,category,cause_chain_json,stack FROM r31_runtime_fault WHERE task_id='r27-evolution' AND (instr(cause_chain_json,'UNSLICED')>0 OR instr(stack,'R24_STALLED')>0 OR instr(stack,'UNSLICED')>0) ORDER BY last_wall_ms DESC LIMIT 8"):
                    trace=re.findall(r"(?:[a-zA-Z0-9_$.]+\.)?([A-Za-z0-9_$]+\.[a-zA-Z<>0-9_$]+\([A-Za-z0-9_]+\.java:\d+\))",stack.split("R24_STALLED_COMPUTATION_DEPTH_")[-1])
                    recent.append([task,category,re.findall(r"R24_STALLED_COMPUTATION_DEPTH_[0-9]{1,6}",stack)[:1],trace[:24]])
                census['stalled']=recent
            if out['faults']:print('WORKER_FRAMES',index,out['faults'][:4],flush=True)
        if closing:
            out['check']=allrows('PRAGMA quick_check')
            save('clock-verification',verify_ticks(db))
    if not closing:out['renderAndMemory']=render_info()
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
        stacks=[];extra=[]
        for part in re.split('(?m)^"',dump):
            keys=re.findall(r'at com\.ethk3\.novaonepro\.(?:strategyv2\.)?([A-Za-z0-9_.$]+)\([\w.]+:(\d+)\)',part)
            if keys and re.search(r'EvolutionLoopR27|RuntimeR27.Evolution|EvolutionEvaluationR24|ReplayEvaluatorR27|RuntimeR27.Evo|EvolutionPublicationStoreR31|R27.*(?:Evo|evo)',part):
                stacks.append(['%s:%s'%t for t in keys[:22]])
            elif keys and re.search(r'PinSnapshotProofR31|ResearchInputPinR30R1|ColdPinR24|BoardFieldR24|BoardAlignmentR24|BoardAtomsR24|ResearchContextR30R1|AtomWorldR27|AtomNetRuntimeR30|AtomReplayR27|AtomSampleIndexR24|LiveShadowsR27|StudyRuntime|StudyScheduler|StudyPipeline|AtomNetTrainer|AtomResearch|GrantPacketR24',part):
                extra.append(['%s:%s'%t for t in keys[:18]])
        print('OTHER_STACK',len(extra),extra[:7],flush=True)
        print('EVO_STACK',len(dump),stacks[:3],flush=True)
    except (subprocess.SubprocessError,RuntimeError,ValueError):
        print('TRACE_UNAVAILABLE',flush=True)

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
def menu(prefix):
    for node in visual_state():
        if node.get('enabled')!='true' or node.get('clickable')!='true':continue
        if not (node.get('text','').startswith(prefix) or node.get('content-desc','').startswith(prefix)):continue
        x,y,a,b=map(int,re.findall(r'\d+',node.get('bounds')))
        if a>x and b>y:
            shell('input','tap',str((x+a)//2),str((y+b)//2))
            return True
    return False
def capture(tag):
    # Only our chart activities on the isolated offline fixture. Never capture setup,
    # external apps, personal notifications, account or device settings.
    time.sleep(6)
    nodes=visual_state()
    where=shell('dumpsys','window','windows')
    active=[line for line in where.splitlines() if 'mCurrentFocus=' in line]
    if not active:active=[line for line in shell('dumpsys','window').splitlines() if 'mCurrentFocus=' in line]
    names=('ChartsActivityR83','FormulaStatisticsActivityR24','ResearchWorkbenchActivityR30R1')
    activity=next((z for z in names if any(PACKAGE+'/' in line and z in line for line in active)),None)
    if activity is None:
        print('SCREEN_SKIP',tag,flush=True);return
    words='\n'.join(n.get('text','')[:720]for n in nodes)
    flags={part:part in words for part in ('逐期明细','收起逐期明细','按时冻结','超时','未确认','出号已结','候选草稿','思路族','策略族','公式标识','表达式','本批候选','行为重复','查看公式草稿','提案 ','通过校验','待校验','创造','训练','已结算','待结','暂无','失败','统计','公式','冻结','运行','逐期','筛选','专家','已读','进化','命中率','出手','研究','十位反馈图','跨位关联','选位反馈','停更放弃','核对失败','错期','传递','创造与融合','净值','阶段选位图','训练选位图','收起选位图','筛选第','全段','十位排序','收起排序','领先次高','按最终评分','三号概率和','上期及时到达','连续可用期数','断期','上期迟到','位置图','冻结前反馈','每列一条','权重','映射间隔','实际更新','本页最近原件','十位明细','十位首选','十位初创','查看十位首选对照','共同首选记录','行看父公式','十位平均误差对照','等待十位预测','十位神经网络','校准段','核对段','反馈','反馈不一致','训练补录','收起明细','三码概率和','冻结凭证','逐笔明细','十位联选','相邻记录换位','收起位置图','已结信号','核对十位开奖','隐藏开奖标记','历史','已登记','计划','使用','生成','分子','冗余','R07','R08','R09','展开公式','收起公式','已核出号','百分点','SOURCE_ERROR','OBSERVED_EMPTY','校验失败','连续','提交','当前是验证构建','观察名单','对照检验','历史分窗','最近','净额','回算')}
    save('layout-'+tag,dict(activity=activity,source=SOURCE,keywords=flags,nodes=len(nodes)))
    shot='/data/local/tmp/starcore-offline-'+tag+'.png'
    shell('screencap','-p',shot)
    target=BOOK/('offline-'+tag+'.png')
    ui.adb('pull',shot,str(target),timeout=60)
    require(target.is_file()and target.read_bytes()[:8]==b'\x89PNG\r\n\x1a\n','SCREENSHOT')
    print('SCREEN',tag,activity,sorted([k for k,v in flags.items() if v]),flush=True)
def draft_review():
    require(tap('btn_open_charts'),'CHART_LINK')
    try:
        time.sleep(5)
        require(menu('公式统计'),'FORMULA_LINK')
        try:
            time.sleep(7)
            require(menu('历史筛选'),'HISTORY_LINK')
            time.sleep(6)
            for i in range(8):
                if menu('查看公式草稿'):
                    capture('saved-proposals')
                    for j in range(5):
                        if menu('提案 '):
                            shell('input','swipe','356','1100','356','575','420')
                            capture('saved-method')
                            return 'OPENED_RECIPE'
                        shell('input','swipe','341','1160','341','712','360')
                    return 'OPENED_LIST'
                shell('input','swipe','340','1290','340','733','390')
            return 'NOT_SEEN'
        finally:
            shell('input','keyevent','KEYCODE_BACK')
            time.sleep(3)
    finally:
        shell('input','keyevent','KEYCODE_BACK')
        time.sleep(2)

def stage_review():
    require(tap('btn_open_charts'),'CHART_LINK')
    try:
        time.sleep(5)
        require(menu('公式统计'),'FORMULA_LINK')
        try:
            time.sleep(6)
            require(menu('历史筛选'),'SELECT_LINK')
            time.sleep(5)
            require(menu('十位联选'),'BOARD_LINK')
            capture('during-overview')
            for step in range(9):
                if menu('查看阶段选位图') or menu('查看训练选位图'):
                    shell('input','swipe','395','1190','395','830','450')
                    capture('during-trajectory')
                    for j in range(3):
                        if menu('较早一页'):
                            capture('during-older')
                            break
                        shell('input','swipe','395','1160','395','900','370')
                        time.sleep(1.5)
                    shell('input','swipe','395','1190','395','720','455')
                    capture('during-sites')
                    return
                if not any('公式统计' in n.get('text','') for n in visual_state()):break
                shell('input','swipe','395','1210','395','768','520')
                time.sleep(1.5)
            print('STAGE_NO_JOINT_RECEIPT',flush=True)
        finally:
            shell('input','keyevent','KEYCODE_BACK')
            time.sleep(3)
    finally:
        shell('input','keyevent','KEYCODE_BACK')
        time.sleep(2)

def examine(tag):
    require(tap('btn_open_charts'),'CHART_LINK')
    capture(tag+'-home')
    require(menu('公式统计'),'FORMULA_LINK')
    capture(tag+'-initial')
    if menu('历史筛选'):capture(tag+'-history')
    if menu('逐期观察'):
        capture(tag+'-observe')
        if tag=='late' and menu('逐期明细'):
            time.sleep(1)
            capture(tag+'-trail')
            menu('收起逐期明细')
        if tag=='late' and menu('上期及时到达'):
            time.sleep(1)
            capture(tag+'-arrival')
            menu('上期及时到达')
        if tag!='early' and menu('十位联选'):
            capture(tag+'-joint')
            def seek(prefix,attempts):
                for step in range(attempts):
                    if menu(prefix):return True
                    if not any('公式统计' in n.get('text','') for n in visual_state()):return False
                    shell('input','swipe','395','1220','395','716','530')
                    time.sleep(1.7)
                return False
            direct=menu('位置图')
            if direct or seek('逐笔明细',4):
                time.sleep(4)
                capture(tag+'-formula')
                if direct or seek('各位置命中率',5):
                    time.sleep(2)
                    if not direct:shell('input','swipe','395','1200','395','745','555')
                    capture(tag+'-positions')
                    if tag=='late' and direct:
                        # Back up to the same policy's original pre-reveal position trail.
                        for trial in range(3):
                            shell('input','swipe','615','455','615','845','740')
                            time.sleep(2)
                            options=[n for n in visual_state() if n.get('clickable')=='true' and '冻结前反馈' in n.get('content-desc','')]
                            if not options:continue
                            el=options[0]
                            x,y,r,b=map(int,re.findall(r'\d+',el.get('bounds')))
                            if b-y<317 or r-x<330:continue
                            capture(tag+'-horizons')
                            shell('input','tap',str(x+(r-x)//3),str(y+(b-y)*3//4))
                            time.sleep(2)
                            new=[n.get('content-desc')for n in visual_state() if n.get('clickable')=='true' and '冻结前反馈' in n.get('content-desc','')]
                            print('HORIZON_SELECTION',bool(new and el.get('content-desc')!=new[0]),flush=True)
                            capture(tag+'-horizon-detail')
                            break
                    if tag=='late' and seek('十位排序',6):
                        time.sleep(1)
                        capture(tag+'-order')
                        if not menu('收起排序'):
                            shell('input','swipe','395','660','395','960','330')
                            time.sleep(1)
                            menu('收起排序')
                        time.sleep(1)
                    if seek('核对十位开奖',4):
                        time.sleep(2)
                        shell('input','swipe','395','1250','395','810','570')
                        capture(tag+'-matrix')
                if any('公式统计' in n.get('text','') for n in visual_state()):
                    shell('input','keyevent','KEYCODE_BACK')
                    time.sleep(3)
    if menu('模型观察'):
        capture(tag+'-model')
        if tag=='late':
            for j in range(4):
                if menu('十位明细'):
                    time.sleep(2)
                    shell('input','swipe','395','1240','395','610','470')
                    capture(tag+'-network-detail')
                    break
                if not any('十位神经网络' in n.get('text','') or '校准段' in n.get('text','') or '点列查看原选位' in n.get('text','') or '原选第' in n.get('text','') for n in visual_state()):break
                shell('input','swipe','395','1160','395','832','465')
                time.sleep(2)
    if menu('正式出手'):capture(tag+'-formal')
    shell('input','keyevent','KEYCODE_BACK')
    time.sleep(4)
    require(menu('研究工作台'),'STUDY_LINK')
    capture(tag+'-study')
    if tag=='late' and menu('十位反馈图'):
        try:
            time.sleep(3)
            capture(tag+'-feedback')
            if menu('跨位关联'):
                capture(tag+'-transfer')
                if menu('10'):
                    capture(tag+'-relation')
        finally:
            shell('input','keyevent','KEYCODE_BACK')
            time.sleep(2)
    if menu('创造与融合'):
        capture(tag+'-create')
        if tag!='early':
            for j in range(3):
                shell('input','swipe','510','1280','510','460','500')
                time.sleep(1)
                capture(tag+'-create-'+str(j+1))
                if any('R09 ' in n.get('text','') for n in visual_state()):break
            if tag=='late':
                for j in range(4):
                    if menu('查看十位首选对照'):
                        try:capture(tag+'-expert-map')
                        finally:
                            shell('input','keyevent','KEYCODE_BACK')
                            time.sleep(2)
                        break
                    if any('R10 ' in n.get('text','') for n in visual_state()):break
                    shell('input','swipe','510','1190','510','715','455')
                    time.sleep(2)
    shell('input','keyevent','KEYCODE_BACK')
    time.sleep(2)
    shell('input','keyevent','KEYCODE_BACK')

def run():
    require(ui.DEVICE=='emulator-5554' and shell('getprop','ro.kernel.qemu')=='1' and shell('getprop','ro.build.version.sdk')=='34','DISPOSABLE_ONLY')
    ui.adb('root');ui.adb('wait-for-device')
    shell('cmd','connectivity','airplane-mode','enable');shell('svc','wifi','disable');shell('svc','data','disable')
    shell('wm','size','720x1580');shell('wm','density','250')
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
    require('Success' in ui.adb('install','-r',str(current),timeout=180),'UPGRADE')
    require(identity(577311414,APK)['uid']==uid,'COVER_IDENTITY')
    shell('pm','grant',PACKAGE,'android.permission.POST_NOTIFICATIONS')
    shell('logcat','-c')
    global APK_BOUNDARY
    APK_BOUNDARY=ms()
    require('Status: ok'in shell('am','start','-W','-n',ui.ACTIVITY),'NEW_LAUNCH')
    time.sleep(18)
    require(tap('btn_start'),'NO_START_BUTTON')
    mark=time.monotonic()
    for unused in range(10):
        if sql_on_fixture("SELECT count(*) FROM sqlite_master WHERE type='table' AND name='r27_live_frozen'")==['1']:break
        time.sleep(4)
    errors=[]
    ticker=threading.Thread(target=feed,args=(expected[-1][1],errors),daemon=True)
    ticker.start()
    print('CLICKED_START', flush=True)
    capture_late=False
    finish_at=None
    draft_state=None
    for i,t in enumerate((40,115,190,254,315,382,455,535,615,708,825,1035,1290,1510,1740,1990,2290,2590,2870,3140,3430,3740,4080,4460,4850,5240,5650,6060,6250,6600,7020,7440,7860,8280,8700,9120,9540,9900)):
        if finish_at is not None and t>finish_at:break
        time.sleep(max(0,mark+t-time.monotonic()))
        require(identity(577311414,APK)['uid']==uid,'COVER_IDENTITY')
        require(not errors,'CLOCK_FAILED')
        print('LIVE',t,shell('pidof',PACKAGE) if PACKAGE in shell('ps','-A') else 'EXIT',flush=True)
        log=ui.adb('logcat','-d','-v','brief',timeout=60)
        # Keep only app stack locations and fixed exception/status codes.
        stack=sorted(set(re.findall(r'(?:[a-zA-Z0-9_.$]+(?:Error|Exception)\b|\b\w+\.java:\d+|\b(?:R2[467]|R3[014])_[A-Z][A-Z0-9_]{4,90})',log)))
        save('stack-'+str(i),stack[:350])
        print('STACK_CODES',stack[:38],flush=True)
        if t>=115:trace()
        observed={}
        try:observed=snapshot(i)
        except (sqlite3.DatabaseError,subprocess.SubprocessError) as busy:print('BUSY_CAPTURE',type(busy).__name__,flush=True)
        if draft_state is None and t not in (190,708,1035) and any(r[1] in (3,4) for r in observed.get('generationBase',[])):
            try:draft_state=draft_review()
            except Exception as err:draft_state='UNAVAILABLE_'+type(err).__name__
            save('saved-review',dict(phase=observed['generationBase'],state=draft_state))
        if t==708:
            try:stage_review()
            except Exception as err:print('STAGE_NOT_READ',type(err).__name__,flush=True)
        ready=sum(u[2] for u in observed.get("countsByRole",{}).get("callsByKind",[]) if u[0]=="FIRST_FREEZE")
        if t>=6060 and (ready>=50 or t>=9540) and not capture_late:
            capture_late=True
            finish_at=t+350
            print("CLOCK_MODEL_WINDOW",t,ready,flush=True)
        if t in (190,1035) or finish_at==t+350:
            try:examine('early' if t==190 else 'mid' if t==1035 else 'late')
            except Exception as userview:
                print('VISUAL_INCOMPLETE',type(userview).__name__,str(userview)[:36] if isinstance(userview,RuntimeError) else '',flush=True)
    END.set();ticker.join(30)
    require(not ticker.is_alive() and not errors and len(TICKS)>=95,'UNCLOSED_TICKER')
    after=snapshot(99,True)
    require(5000<=after['draws']<=5000+len(TICKS) and after['check']==[('ok',)],'HISTORY')
    abi=after.get('operatorReceipt',[])
    proof=bool(len(abi)==1 and re.fullmatch('[a-f0-9]{64}',abi[0][0]) and abi[0][1]>=APK_BOUNDARY)
    known=sum(n for build,n in after.get('witnessErrors',[]) if build=='current')
    control=next((r for r in after.get('ownerReentry',[]) if r[0]=='r27-abi'),None)
    save('operator-acceptance',dict(start=APK_BOUNDARY,proof=proof,knownErrors=known,receipt=abi,control=control,drafts=draft_state,source=SOURCE,apk=APK))
    require(proof,'NEW_OPERATOR_RECEIPT_MISSING')
    require(known==0,'OPERATOR_WITNESS_REGRESSION')
    save('summary',dict(source=SOURCE,code=577311414,original=OLD,installed=APK,trigger='btn_start',database='SYNTHETIC_5000_PLUS_OFFLINE_MINUTES',issues=len(TICKS),offline=True,handset=False,independent=False,formal=False))
if __name__=='__main__':
    BOOK.mkdir()
    run()
