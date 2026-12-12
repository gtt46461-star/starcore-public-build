#!/usr/bin/env python3
"""Reproduce GS01 and GS02 on 296. JDK 21 + Python 3.11 stdlib. Only temporary fixtures."""
import hashlib,json,sqlite3,subprocess,sys,tempfile
from pathlib import Path
root=Path(sys.argv[1])/'app/src/main/java/com/ethk3/novaonepro'
pins="""
db409c51da5184736da64b4652bf502bcea16bcf00c8269f81a86fb22386efee  FetchLedgerR925.java
bb841d476bf37e7d141b9c2969415423fbe4ffb7c2b7f7e4ea7869834332af4f  SchemaDomainCoordinatorR926.java
17fdf19109669ccf76ff01d69fc8e2488ce42496725c9c610e6346469b583aff  ReportPublicationCP12.java
986ba9238de568184d34b4078b044ea42fd788f074ee1f795058889b6e9eef35  ReportTaskControlR69.java
e487855da715e89945a853f7a3b9dc617c2e73cf4bd21030a1fa9de8282b51fb  ReportExportServiceCP4.java
be8d9ae4b27fb2d17effa8f84cc75dbd1c0e5867f96331e97ef8e662aea6f4ed  ReportRequestQueueCP12.java
a34d3153b260259890256f74012796c8819f41017bee292e211a9917e79cf4bb  ReportResourceWaitR335.java
139a6b4e2be3cf6faf23f8d02e2ed2402e220343adc14a8e9c5935a57183e6ff  RetentionRevisionSchemaCP12.java
4828da9429472671bea890c156a5caccc889a3697e6a166c26e2a9da21607227  DatabaseCoordinator.java
d811405537dab386b6d574b737c54382f894aa3c313cbdf0eabe6ba24835cf49  DataRetentionGovernorR900.java
c0917c0cf2af25a1e65265bf5d6dbb2a24c5378a41578bcf86115bb45a0f6152  RetentionTableRegistryCP12.java
c6e163d8b470ea5f0cf568b6d4af177228f7f21e05154df69581732665c0cc11  ReportJobJournalCP12.java
"""
def test(ok,msg):
    if not ok: raise ValueError(msg)
lines={}
for line in pins.strip().splitlines():
    sha,f=line.split()
    b=(root/f).read_bytes()
    test(hashlib.sha256(b).hexdigest()==sha,f)
    lines[f[:-5]]=b.decode('utf8').splitlines()
def excerpt(k,a,b=None):return '\n'.join(lines[k][a-1:b or a])
r='ReportExportServiceCP4'
s='SchemaDomainCoordinatorR926'
m='RetentionRevisionSchemaCP12'
test('job.mode.equals("RETENTION_PAGE")' in excerpt(r,367) and 'if(job!=null&&isActive(job))' in excerpt(r,372)
    and 'nextId' in excerpt(r,374) and 'resourceDelayR335>0L' in excerpt(r,389),'dispatch')
test('if (stepComplete(db, contract, stepId)) return' in excerpt(s,1710)
     and 'DbHelper.TABLE_APP_STATE' in excerpt(s,1346) and 'DbHelper.TABLE_R36_ANALYSIS_REQUEST' in excerpt(s,1352),'schema')
test('MAX_LOCAL_HISTORY_SAVE = 5000;' in (root/'AppConfig.java').read_text(encoding='utf8'),'budget')
# Real 296 source fragments. Test uses only app_state and the same default 5000 limit.
src='''import java.util.*;
class ContractProbe {
    static class ReportJobJournalCP12 { static class Job { String stage="PAUSED"; } }
    static class RetentionTableRegistryCP12 {
        static final List<String> GROWTH_TABLES=List.of("app_state");
        static long growthRowBudget(String name){return 5000L;}
    }
    static class Cursor implements AutoCloseable {
        boolean moveToFirst(){return false;}
        public String getString(int index){throw new IllegalStateException();}
        public void close(){}
    }
    static class SQLiteDatabase {
        Cursor rawQuery(String sql,String[] args){System.out.println(sql);return new Cursor();}
    }
''' +excerpt(r,874)+excerpt('ReportResourceWaitR335',4,47)+excerpt(m,102,119)+excerpt(m,161,168).replace('android.database.Cursor','Cursor')+'''
    public static void main(String[] args) {
        System.out.println(isActive(new ReportJobJournalCP12.Job()));
        var w=ReportResourceWaitR335.State.empty();
        long time=1000L;
        for(int i=0;i<6;i++){
            w=ReportResourceWaitR335.rejected(w,"REPORT_INPUT_LEASE_BUSY","scope","boot",time,time);
            System.out.println(ReportResourceWaitR335.remaining(w,"boot",time+1));
            time=w.nextElapsedMs;
        }
        System.out.println(ReportResourceWaitR335.remaining(w,"boot",time));
        System.out.println(ReportResourceWaitR335.remaining(w,"new",time-1));
        System.out.println(GROWTH_SCHEMA);
        System.out.println(meterSql("app_state",true,true));
        System.out.println(meterSql("app_state",true,false));
        System.out.println(meterSql("app_state",false,false));
        nextGrowthMeter(new SQLiteDatabase());
    }
}'''
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'ContractProbe.java'
    f.write_text(src,encoding='utf8')
    output=subprocess.check_output(['java',str(f)],text=True).splitlines()
test(output[0]=='true','PAUSED')
remaining=list(map(int,output[1:7]))
test(remaining==[4999,9999,19999,39999,59999,59999] and output[7:9]==['0','0'],'wait')
# Only the routing is modeled. B is an independent transfer of a previously sealed report.
def choose(ms,cancelled=False,ready_transfer=True,guard=True):
    if cancelled:return 'cancel_A'
    if ms<=0:return 'recheck_A'
    return 'transfer_B' if ready_transfer and guard else 'wait_A'
schedule=[choose(t) for t in remaining[:1]]+[choose(0),choose(400,True),choose(400,False,True,False),choose(400,False,False)]
test(schedule==['transfer_B','recheck_A','cancel_A','wait_A','wait_A'],'dispatch positive/negative')
out={'GS01':{'paused_is_active':True,'remaining_ms':remaining,'original_model_fifo_visits_during_wait':sum(1 for ms in remaining if ms>0 and output[0]!='true'),
             'after_deadline_and_changed_boot_ms':list(map(int,output[7:9])),'reference_routes':schedule}}
schema,old,legacy,deletion,select_due=output[9:]
# A synthetic V2 changes only the wake-up condition. It is NOT a proposed production trigger.
candidate=old.replace('inserted_rows%5000=0','inserted_rows%6000=0')
test(candidate!=old and 'r979_retention_due_at' in candidate,'sentinel')
fixture=tempfile.TemporaryDirectory()
path=Path(fixture.name)/'gate-test.sqlite'
db=sqlite3.connect(path,isolation_level=None)
db.execute('CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER DEFAULT 0)')
db.execute(schema)
db.execute("INSERT INTO r344_retention_growth VALUES('app_state',1,5330,0)")
db.execute(old);db.execute(deletion)
def ddl(name):
    row=db.execute('SELECT sql FROM sqlite_master WHERE name=?',(name,)).fetchone()
    return row[0] if row else None
def queued():
    row=db.execute(select_due).fetchone()
    return row[0] if row else None
insert='r344_meter_INSERT_app_state'
delete='r344_meter_DELETE_app_state'
def replace_meter(ddl_text):
    db.execute('DROP TRIGGER '+insert)
    db.execute(ddl_text)
def receipt():
    return db.execute("SELECT * FROM r344_retention_growth WHERE source_table='app_state'").fetchone()
def scope():
    # Exact fixture catalogue for comparing unrelated DDL. This is not an Android domain stamp.
    return tuple(db.execute("SELECT type,name,tbl_name,sql FROM sqlite_master WHERE tbl_name='app_state' ORDER BY type,name"))
def digest():
    return hashlib.sha256(json.dumps(scope(),separators=(',',':')).encode()).hexdigest()
initial=scope()
initial_receipt=receipt()
test(queued() is None and ddl(insert)==old and ddl(delete)==deletion,'old selection')
naive=ddl(insert) in (candidate,legacy)
test(not naive,'old DDL accepted unexpectedly')
db.execute('BEGIN')
replace_meter(legacy)
test(queued()=='app_state','counter-only variant')
db.execute('ROLLBACK')
db.execute("CREATE TABLE receipt_test(id INTEGER PRIMARY KEY,stamp TEXT)")
db.execute('INSERT INTO receipt_test VALUES(1,?)',(digest(),))
def migrate(crash=False):
    db.execute('BEGIN IMMEDIATE')
    try:
        if db.execute('SELECT stamp FROM receipt_test').fetchone()[0]!=digest():raise RuntimeError('old_seal_mismatch')
        if ddl(insert) not in (legacy,old,candidate) or ddl(delete)!=deletion or not receipt():raise RuntimeError('pair_mismatch')
        if ddl(insert)==candidate:
            db.execute('COMMIT')
            return 'already_current'
        before=[r for r in scope() if r[1]!=insert]
        replace_meter(candidate)
        if crash:raise RuntimeError('interrupt')
        test(ddl(insert)==candidate and before==[r for r in scope() if r[1]!=insert],'catalogue delta')
        db.execute('UPDATE receipt_test SET stamp=? WHERE id=1',(digest(),))
        db.execute('COMMIT')
        return 'committed'
    except RuntimeError as ex:
        db.execute('ROLLBACK')
        return str(ex)
results=[migrate(True)]
test(initial==scope(),'DDL rolled back')
db.execute('CREATE INDEX drift_test ON app_state(updated_at)')
results.append(migrate())
db.execute('DROP INDEX drift_test')
results.append(migrate())
db.close()
db=sqlite3.connect(path,isolation_level=None)
results.append(migrate())
test(results==['interrupt','old_seal_mismatch','committed','already_current'],'migration control')
test(receipt()==initial_receipt and queued() is None and initial!=scope(),'data and schema')
out['GS02']={'old_selected_by_existing_query':False,'old_accepted_if_only_generator_changed':naive,
             'counter_only_selected':True,'reference_migration':results,'receipt_unchanged':True}
# Simulate an extension of F01 tracing, not a change to 296. Run the original 21-column DDL+writes.
f='FetchLedgerR925'
create=json.loads(excerpt(f,29).strip().rstrip(','))
insert_sql=excerpt(f,97).split('execSQL("')[1].split('",args')[0]
expected=['request_id','boot_id','payload_hash','request_wall_ms','request_mono_ms','headers_wall_ms',
          'headers_mono_ms','first_byte_wall_ms','first_byte_mono_ms','body_complete_wall_ms','body_complete_mono_ms',
          'parse_wall_ms','parse_mono_ms','validated_wall_ms','validated_mono_ms','finished_wall_ms','finished_mono_ms',
          'issue','accepted','body_truncated','observation_contract']
def values(request):
    return [request,'one-boot','b'*64,*range(100,114),'202611010001',1,0,'fixture']
db.execute(create)
test(expected==[x[1] for x in db.execute('PRAGMA table_info(r31_fetch_timing)')],'column list')
db.execute(insert_sql,values('existing'))
db.execute('ALTER TABLE r31_fetch_timing ADD COLUMN write_submitted_mono INTEGER')
failed=False
try:db.execute(insert_sql,values('new'))
except sqlite3.OperationalError as error:
    test('22 columns' in str(error) and '21 values' in str(error),'unexpected SQL failure')
    failed=True
test(failed,'old insert should fail after extension')
new_insert='INSERT INTO r31_fetch_timing('+','.join(expected)+',write_submitted_mono) VALUES('+','.join(['?']*22)+')'
db.execute(new_insert,values('new')+[115])
rows=list(db.execute('SELECT request_id,write_submitted_mono FROM r31_fetch_timing ORDER BY request_id'))
test(rows==[('existing',None),('new',115)],'timing migration')
out['GS02']['timing_extension']={'old_insert_rejected':failed,'explicit_column_control':rows}
# Redo the reader's exact lookup with a completed V2 step, then a distinct new ID.
db.execute('CREATE TABLE v57_schema_migration_journal_r926(domain TEXT, revision INTEGER, step_id TEXT, status TEXT)')
db.execute("INSERT INTO v57_schema_migration_journal_r926 VALUES('REALTIME_R31_TIMING',2,'R341_TRANSPORT_TIMING_ARCHIVE_V2','COMPLETED')")
lookup=excerpt(s,1683,1684).split('rawQuery("')[1].split('",')[0].replace('" + TABLE_JOURNAL\n                            + "','v57_schema_migration_journal_r926')
def completed(key):
    row=db.execute(lookup,('REALTIME_R31_TIMING','2',key)).fetchone()
    return bool(row and row[0]=='COMPLETED')
test(completed('R341_TRANSPORT_TIMING_ARCHIVE_V2') and not completed('W02_TIMING_EXT_TEST'),'step')
out['GS02']['reused_step_skipped']=True
db.close()
fixture.cleanup()
print(json.dumps(out,ensure_ascii=False,sort_keys=True,indent=2))
