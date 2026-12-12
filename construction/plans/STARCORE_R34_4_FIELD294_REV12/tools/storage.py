#!/usr/bin/env python3
"""296 source, JDK 21 source mode and host SQLite. Optional pinned 294 ZIP. No phone I/O."""
import argparse,hashlib,io,json,re,sqlite3,subprocess,tempfile,zipfile
from pathlib import Path

def check(ok, label):
    if not ok: raise ValueError(label)

p=argparse.ArgumentParser()
p.add_argument('source', type=Path)
p.add_argument('--report',type=Path)
args=p.parse_args()
j=args.source/'app/src/main/java/com/ethk3/novaonepro'
pins="""
3d9b97fd2fedae1c25b7053230479a9ee02ada0236d051f7e5af26ef1a412056  AutoFetchService.java
bb2f1db7760d53189d5cfd058fe6bf0041dc7d0b68769a0c2fa391ee6949408d  DbStore.java
4828da9429472671bea890c156a5caccc889a3697e6a166c26e2a9da21607227  DatabaseCoordinator.java
d811405537dab386b6d574b737c54382f894aa3c313cbdf0eabe6ba24835cf49  DataRetentionGovernorR900.java
c0917c0cf2af25a1e65265bf5d6dbb2a24c5378a41578bcf86115bb45a0f6152  RetentionTableRegistryCP12.java
139a6b4e2be3cf6faf23f8d02e2ed2402e220343adc14a8e9c5935a57183e6ff  RetentionRevisionSchemaCP12.java
a62d846cffd9cd3b2b17e6805105b7f1a58c84164cacbb28127d54491db13b0b  CompleteReportFileR927.java
c6e163d8b470ea5f0cf568b6d4af177228f7f21e05154df69581732665c0cc11  ReportJobJournalCP12.java
e487855da715e89945a853f7a3b9dc617c2e73cf4bd21030a1fa9de8282b51fb  ReportExportServiceCP4.java
be8d9ae4b27fb2d17effa8f84cc75dbd1c0e5867f96331e97ef8e662aea6f4ed  ReportRequestQueueCP12.java
15e109a6f25f6b405acdfc4f085b3cf8314ad25d2f761cea3c1f2b4e0ae8e175  DeferredEvidenceWriterR36.java
a34d3153b260259890256f74012796c8819f41017bee292e211a9917e79cf4bb  ReportResourceWaitR335.java
"""
sources={}
for item in pins.strip().splitlines():
    sha,name=item.split()
    b=(j/name).read_bytes()
    check(hashlib.sha256(b).hexdigest()==sha,name)
    sources[name[:-5]]=b.decode('utf8').splitlines()
def clip(name,a,b=None):
    return '\n'.join(sources[name][a-1:b or a])
gov='DataRetentionGovernorR900'
meter='RetentionRevisionSchemaCP12'
out={}
# S01. Static path witnesses plus a small state model. These are NOT Android service executions.
check('if(!current.exists())return null' in clip('ReportJobJournalCP12',171),'pointer')
check('findRequestR31(root,id)!=null)continue' in clip('ReportRequestQueueCP12',40),'job')
check('.ack.json").exists())continue' in clip('ReportRequestQueueCP12',37),'ack')
check('return job.requestId' in clip('ReportJobJournalCP12',406),'ui')
check('nextId' in clip('ReportExportServiceCP4',374) and 'selected==null)return' in clip('ReportExportServiceCP4',375),'dispatch')
def route(pointer,queued,job,ack):
    if not (job or ack): queued=True
    if pointer and job: return 'active'
    return 'fifo' if queued else 'idle'
out['S01']={'model':{label:route(*args_) for label,args_ in {
    'valid':(True,False,True,True),'missing_pointer':(False,False,True,True),
    'missing_pointer_and_ack':(False,False,True,False),'intent_only':(False,False,False,False)}.items()}}
# S02/S03. Execute original selection SQL against only the columns read by the predicates.
db=sqlite3.connect(':memory:')
db.executescript("""
CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER DEFAULT 0);
CREATE TABLE research_evidence_archive_v2(archive_id TEXT PRIMARY KEY,archive_hash TEXT,source_table TEXT,first_issue TEXT,last_issue TEXT,row_count INTEGER,verified_at INTEGER,state TEXT,expires_at INTEGER,summary_json TEXT,summary_hash TEXT);
CREATE TABLE research_task_input_binding_v2(archive_id TEXT);
CREATE TABLE research_evidence_locator_v2(archive_id TEXT);
CREATE TABLE research_row_revision_v2(source_table TEXT,source_rowid INTEGER,generation INTEGER);
CREATE TABLE v57_research_input_pin_r967(source_table TEXT,source_issue TEXT,task_id TEXT);
CREATE TABLE v57_research_task_r967(task_id TEXT,status TEXT);
CREATE TABLE r952_candidate_predraw(target_issue TEXT,settled INTEGER);
CREATE TABLE r958_frozen_predraw(target_issue TEXT,settled INTEGER);
CREATE TABLE r952_research_outbox(target_issue TEXT,state TEXT);
CREATE TABLE v57_k3_action_space_1200(target_issue TEXT);
""")
expire=clip(gov,516).split('rawQuery("')[1].split('",new String')[0]
guard=clip(gov,500,501).split('rawQuery("')[1].split('",')[0]
guard=re.sub(r'"\+V51Repository.ACTION_SPACE\s*\+"','v57_k3_action_space_1200',guard)
def candidate():
    r=db.execute(expire,('300',)).fetchone()
    return r[0] if r else None
db.execute("INSERT INTO research_evidence_archive_v2(archive_id,archive_hash,source_table,state,expires_at) VALUES('draw','d','draws','VERIFIED',100)")
before=candidate()
db.execute("UPDATE research_evidence_archive_v2 SET state='PRUNED'")
after=candidate()
check((before,after)==(None,'draw'),'expiry')
out['S02']={'verified_candidate':before,'pruned_control':after}
db.execute('DELETE FROM research_evidence_archive_v2')
a,b='202611010001','202611010002'
for h,issue,exp in [('A',a,100),('B',b,101)]:
    db.execute("INSERT INTO research_evidence_archive_v2 VALUES(?,?,'v57_deferred_evidence_job',?,?,1,1,'PRUNED',?,'{}','')",(h,h,issue,issue,exp))
db.executemany("INSERT INTO v57_k3_action_space_1200 VALUES(?)",[(a,)]*128+[(b,)])
deferral=[candidate() for _ in range(3)]
check(deferral==['A']*3 and db.execute(guard,('A',)).fetchone(),'expiry_head')
table='v57_k3_action_space_1200'
rule=clip('RetentionTableRegistryCP12',343)
pred=json.loads(rule[rule.index(',"length(')+1:rule.rindex('))')])
query=clip(gov,184).split('String sql="')[1].split('";')[0].replace('"+table+"',table).replace('"+rule.eligibleSql+unarchived+"',pred).replace(r'\"','"')
params=(table,'202611020001')
def page():return [x[0] for x in db.execute(query,params)]
first=page()
reopen=''.join(re.findall('"([^"]*)"',clip('DeferredEvidenceWriterR36',928,930)))
db.execute("UPDATE research_evidence_archive_v2 SET state='VERIFIED' WHERE archive_id='A'")
def can_open(issue):return bool(db.execute(reopen,('v57_deferred_evidence_job',issue,issue)).fetchone())
check(not can_open(a) and can_open(b) and page()==first==list(range(1,129)),'page_head')
# B's metadata lookup is positive. No SCROW bytes are manufactured or accepted.
db.execute("DELETE FROM v57_k3_action_space_1200 WHERE target_issue=?",(a,))
check(page()==[129],'positive')
db.execute("DELETE FROM v57_k3_action_space_1200")
check(not db.execute(guard,('B',)).fetchone() and candidate()=='B','expiry_tail')
out['S03']={'first_page_rowids':[first[0],first[-1]],'metadata_present':[can_open(a),can_open(b)],'control_next_rowid':129,'expiry_head':deferral,'control_expiry':candidate()}
# S04. Existing SQLite statement and Java branch. No claim about the phone's scheduling interval.
app='AutoFetchService'
ins=clip('DbStore',2663).split('db.execSQL("')[1].split('",')[0]
db.execute(ins,('cp4_retention_requested','1',10))
db.execute(ins,('r979_retention_due_at','60020',20))
check('retentionRequestedCP4||retentionNow>=retentionDue' in clip(app,5921),'due')
state=dict(db.execute('SELECT state_key,state_value FROM app_state'))
out['S04']={'now':21,'due':int(state['r979_retention_due_at']),'admitted':state['cp4_retention_requested']=='1' or 21>=int(state['r979_retention_due_at']),'flag_sites':sum(t.count('cp4_retention_requested') for name in ('DbStore','DatabaseCoordinator',app) for t in sources[name])}
# S05. Produce the actual Java meter SQL. Substitute only the table whitelist and 5000 limit.
check('MAX_LOCAL_HISTORY_SAVE = 5000;' in (j/'AppConfig.java').read_text(encoding='utf8'),'MAX')
src='''class Meter {
    static class RetentionTableRegistryCP12 {
        static final java.util.List<String> GROWTH_TABLES = java.util.List.of("app_state");
        static long growthRowBudget(String name){return 5000L;}
    }
''' +clip(meter,102,119)+'''
    public static void main(String[] args) {
        System.out.println(GROWTH_SCHEMA);
        System.out.println(meterSql("app_state",true,true));
        System.out.println(meterSql("app_state",false,false));
    }
}'''
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'Meter.java'
    f.write_text(src,encoding='utf8')
    sql=subprocess.check_output(['java',str(f)],text=True).splitlines()
db.execute('PRAGMA recursive_triggers=OFF')
db.execute(ins,('r75_research_callback_turn','0',30))
for statement in sql:db.execute(statement)
db.execute("INSERT INTO r344_retention_growth(source_table,started_at) VALUES('app_state',1)")
n0=db.execute("SELECT COUNT(*) FROM app_state").fetchone()[0]
check(ins in clip(app,5873),'app_state writer')
db.executemany(ins,(('r75_research_callback_turn',str(i%4),i+31) for i in range(5000)))
n1=db.execute("SELECT COUNT(*) FROM app_state").fetchone()[0]
counts=db.execute('SELECT inserted_rows,deleted_rows FROM r344_retention_growth').fetchone()
due=db.execute("SELECT state_value FROM app_state WHERE state_key='r979_retention_due_at'").fetchone()[0]
check(n0==n1 and counts==(5000,0) and due=='0','meter')
out['S05']={'rows_delta':n1-n0,'insert_delete':counts,'due':due}
if args.report:
    raw=args.report.read_bytes()
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        if 'DIAGNOSTIC_SCOPE.json' not in z.namelist():
            raw=z.read(next(n for n in z.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')))
    check(hashlib.sha256(raw).hexdigest()=='79f7c3f7ee83bfcecc6f042b9a5db02928db4e9692ea405fe2538c933bf67190','294')
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        m=json.loads(z.read('source-manifest.json')); v=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
        check(m['snapshotSha256']==v['snapshotSha256'],'snapshot')
        count={k['table']:k['rows'] for k in v['tables']}
        rows={k['table']:k['rows'] for k in v['recentEvidence']}
        files={x['path']:x for x in map(json.loads,z.read('FILE_STATE.jsonl').splitlines()) if 'path' in x}
        for table in ['draws','research_evidence_archive_v2','research_evidence_archive_member_v2','research_evidence_locator_v2','research_task_input_binding_v2','research_retention_permit_v2']:
            check(count[table]==len(rows.get(table,[])),table)
        check(b'CREATE TABLE draws (_id INTEGER PRIMARY KEY AUTOINCREMENT' in z.read('catalog-0001.jsonl'),'rowid')
        ar=[r for r in rows['research_evidence_archive_v2'] if r['source_table']=='draws']
        ars={r['archive_id'] for r in ar}
        check(len(ars)==12 and all(r['state']=='VERIFIED' and 0<int(r['expires_at'])<m['runtimeObservedAt'] for r in ar),'draw headers')
        mids={int(k['source_rowid']) for k in rows['research_evidence_archive_member_v2'] if k['archive_id'] in ars}
        live={int(k['_id']) for k in rows['draws']}
        check(len(mids)==1536 and len(live)==5000 and not mids&live,'draw ids')
        check(not any(r['archive_id'] in ars for r in rows['research_evidence_locator_v2']) and count['research_task_input_binding_v2']==count['research_retention_permit_v2']==0,'three references')
        lengths=[files['files/'+r['relative_path']]['bytes'] for r in ar]
        check(sum(lengths)==1058460,'file length')
        out['S02']['field294']={'expired_verified_draws':len(ars),'members':len(mids),'hot_rows':len(live),'overlap':0,'file_bytes':sum(lengths),'time':m['runtimeObservedAt']}
        ddl={k['name']:k['text'] for k in map(json.loads,z.read('catalog-0003.jsonl').splitlines()) if k['kind']=='schema_sql_chunk'}
        check(sql[1]==ddl['r344_meter_INSERT_app_state'] and sql[2]==ddl['r344_meter_DELETE_app_state'],'294 DDL')
        mr=m['retentionMeasuresR344']['tables']['app_state']
        out['S05']['field294']={'rows':count['app_state'],'events':[mr['insertEvents'],mr['deleteEvents']],'triggers_matched':True}
print(json.dumps(out,ensure_ascii=False,indent=2))
