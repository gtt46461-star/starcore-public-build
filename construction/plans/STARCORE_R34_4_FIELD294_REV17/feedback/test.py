"""W04 OW02. Run the Java consumer against in-memory SQLite, without Android or a network."""
import argparse,base64,hashlib,json,re,sqlite3,subprocess,tempfile
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('--source',type=Path,required=True)
a=p.parse_args()
root=a.source/'app/src/main/java/com/ethk3/novaonepro'
def java(name):return (root/(name+'.java')).read_text(encoding='utf8')
def check(x,reason):
    if not x:raise AssertionError(reason)
def digest(s):return hashlib.sha256(s.encode()).hexdigest()
h=java('DbHelper')
names=dict(re.findall(r'public static final String (TABLE_\w+)\s*=\s*"([^"]+)"',h))
out=names['TABLE_R906_SETTLEMENT_OUTBOX']
job=names['TABLE_R35_DEFERRED_EVIDENCE_JOB']
def ddl(table):
    return re.search('"([^"]*CREATE TABLE IF NOT EXISTS '+table+' [^"]*)"',h).group(1)
deferred='DEFERRED_ACTION_EVIDENCE'
compact='RESEARCH_COMPACT_LABEL'
orch=java('ResearchOrchestratorR906')
if 'ResearchOutboxDrainR906.drain(' not in orch:
    # Exercise the original statement rather than only flagging absence of the repair class.
    line=next(x for x in orch.splitlines() if 'db.execSQL("UPDATE "+DbHelper.TABLE_R906_SETTLEMENT_OUTBOX' in x)
    sql=''.join(re.findall('"([^"]*)"',line.split('db.execSQL(')[1].replace('+DbHelper.TABLE_R906_SETTLEMENT_OUTBOX+', '+"'+out+'"+').replace('+DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB+','+"'+job+'"+').replace('+Math.max(1,Math.min(64,max))+','+"8"+')))
    db=sqlite3.connect(':memory:');db.execute(ddl(out))
    db.execute(f'CREATE TABLE {job}(target_issue text,status text,action_rows int)')
    for k in range(17):
        t=str(202612120001+k);db.execute(f"INSERT INTO {job} VALUES(?,'COMPLETED',1200)",(t,))
        db.execute(f"INSERT INTO {out}(event_id,event_type,target_issue,status,payload_hash,priority,created_at,updated_at) VALUES(?,?,?,'PENDING','x',1,1,1)",(t,deferred,t))
    result=[db.execute(sql,(1,1,1)).rowcount for _ in range(3)]
    print(json.dumps(dict(oldAck=result,unconfirmed=17-sum(result))))
    raise SystemExit('W04 original consumer failed')
check('new Result(complete,status' in orch and 'PARTIAL_RETRY' in orch,'partial success not surfaced')
check('DeferredEvidenceWriterR36.archivedActionSpaceR344(' in java('ResearchOutboxDrainR906'),'missing replay')
def compile_probe(tmp):
    source=Path(__file__).with_name('Host17.java.in').read_text(encoding='utf8')
    writer=java('DeferredEvidenceWriterR36')
    source=source.replace('// CONFIRM_METHOD',writer[writer.index('static boolean confirmedActionReceiptR344('):writer.index('    private static boolean simpleHashMatches(')])
    for cls,regex in [('DbHelper',r'TABLE_R(?:906|35|36)_\w+'),('Batch34SchemaR930','TABLE_EVIDENCE_LINK'),('ReleaseManifestR926','GAME_CODE'),('AppConfig','R36_SNAPSHOT_SCHEMA|R906_COMPACT_FEATURE_SCHEMA')]:
        defs=re.findall(r'public static final (?:String|int) (?:'+regex+r')\s*=\s*(?:"[^"]+"|\d+);',java(cls))
        source+='\nclass '+cls+'{\n'+'\n'.join(defs)+'\n}'
    for cls in ['ResearchOutboxDrainR906','ResearchCompactLabelR906','SettlementOutboxR906','V51ChecksumEngine']:
        source+='\n'+re.sub('^(?:package|import) .*?;$','',java(cls),flags=re.M).replace('public final class','final class')
    (tmp/'Host17.java').write_text(source,encoding='utf8')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','Host17.java'],cwd=tmp,check=True)
def encode(v):
    if v is None:return 'n'
    if isinstance(v,bytes):return 'b'+base64.b64encode(v).decode()
    return 's'+base64.b64encode(str(v).encode()).decode()
def decode(v):
    binary=base64.b64decode(v[1:])
    return binary if v.startswith('b') else binary.decode()
def run(db,*args,inject=None):
    results=[]
    proc=subprocess.Popen(['java','-cp',str(work),'Host17',*map(str,args)],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True)
    try:
        for line in proc.stdout:
            if line.startswith('!'):
                results.append(line.strip()[1:]);continue
            sql,*values=map(decode,line.split())
            if sql=='BEGIN' and inject:
                db.execute(inject);inject=None
            cursor=db.execute(sql,values)
            rows=cursor if cursor.description else [(cursor.rowcount,)]
            for row in rows:proc.stdin.write(' '.join(map(encode,row))+'\n')
            proc.stdin.write('.\n');proc.stdin.flush()
        check(proc.wait(timeout=5)==0,'Java child failed')
        return results
    finally:
        if proc.poll() is None:proc.kill();proc.wait()
        proc.stdout.close();proc.stdin.close()
def key(i):return str(202612120001+i)
def setup(n):
    db=sqlite3.connect(':memory:',isolation_level=None)
    for table in (out,'v57_issue_closure_r906','v57_selected_evidence_r906','v57_research_compact_label_r906'):db.execute(ddl(table))
    db.executescript(f"""
        CREATE TABLE {job}(target_issue TEXT PRIMARY KEY,status TEXT,job_type TEXT,snapshot_hash TEXT,snapshot_schema INTEGER,core_materialized INTEGER,number_rows INTEGER,action_rows INTEGER,cursor_version INTEGER,next_action_ordinal INTEGER);
        CREATE TABLE fixture_keys(t TEXT,ord INTEGER);
        CREATE INDEX fk ON fixture_keys(t);
        CREATE TABLE v57_settlement_task_r36(target_issue TEXT PRIMARY KEY,status TEXT,settlement_hash TEXT,draw_hash TEXT);
        CREATE TABLE v57_oos_label_r35(target_issue TEXT PRIMARY KEY,strict_oos INTEGER,record_hash TEXT,actual_number INTEGER,hit_label INTEGER,pre_draw_frozen INTEGER,selected_hit_p REAL,prediction_created_at INTEGER,settled_at INTEGER);
        CREATE TABLE v57_shadow_observation_r35(target_issue TEXT PRIMARY KEY,settled INTEGER,pre_draw_frozen INTEGER,actual_number INTEGER,hit_label INTEGER,record_hash TEXT,snapshot_hash TEXT,action_space_hash TEXT);
        CREATE TABLE v57_batch34_evidence_link_r930(target_issue TEXT PRIMARY KEY,evidence_id TEXT,evidence_type TEXT,payload_hash TEXT,detail TEXT);
    """)
    db.execute('BEGIN')
    for i in range(n):
        t=key(i)
        snapshot,action,settle,draw,pred,oos=[digest(x+t) for x in ('snap','act','settle','draw','pred','oos')]
        db.execute(f"INSERT INTO {job} VALUES(?,'COMPLETED','V51_FULL_EVIDENCE_R36',?,1,1,100,1200,1,1200)",(t,snapshot))
        db.executemany('INSERT INTO fixture_keys VALUES(?,?)',((t,k) for k in range(1200)))
        db.execute("INSERT INTO v57_issue_closure_r906(target_issue,draw_hash,predraw_record_hash,eligibility,core_status,actual_number,hit_label,oos_record_hash,settlement_hash,classified_at,record_hash) VALUES(?,?,?,'ELIGIBLE_PREDRAW','COMPLETED',3,1,?,?,1,?)",(t,draw,pred,oos,settle,digest('closure'+t)))
        db.execute("INSERT INTO v57_settlement_task_r36 VALUES(?,'COMPLETED',?,?)",(t,settle,draw))
        db.execute("INSERT INTO v57_oos_label_r35 VALUES(?,1,?,3,1,1,0.25,1,2)",(t,oos))
        db.execute("INSERT INTO v57_shadow_observation_r35 VALUES(?,1,1,3,1,?,?,?)",(t,pred,snapshot,action))
        receipt='FULL_1200_ACTION_EVIDENCE'
        payload=digest(f'R930_FULL|{t}|{snapshot}|{action}')
        evidence=digest(f'R930_EVIDENCE|Binance1-PK10|{t}|{receipt}|{payload}')
        db.execute('INSERT INTO v57_batch34_evidence_link_r930 VALUES(?,?,?,?,?)',(t,evidence,receipt,payload,f'snapshot_hash={snapshot}|action_space_hash={action}'))
        event=digest(f'R906_OUTBOX|{deferred}|{t}|1200_ACTION_SPACE|{settle}')
        db.execute(f"INSERT INTO {out}(event_id,event_type,target_issue,subject_id,payload_hash,status,priority,created_at,updated_at) VALUES(?,?,?,'1200_ACTION_SPACE',?,'PENDING',10,1,1)",(event,deferred,t,settle))
    db.execute('COMMIT')
    return db
def label(db,t):
    event=digest(f'R906_OUTBOX|{compact}|{t}|PRODUCTION|'+digest('oos'+t))
    db.execute(f"INSERT INTO {out}(event_id,event_type,target_issue,subject_id,payload_hash,status,priority,created_at,updated_at) VALUES(?,?,?,'PRODUCTION',?,'PENDING',80,1,1)",(event,compact,t,digest('oos'+t)))
    db.execute("""INSERT INTO v57_selected_evidence_r906 VALUES(?,1,'hash',0.1,'AVAILABLE','ok','',1,0.2,'AVAILABLE',0.3,'AVAILABLE',0.4,'AVAILABLE','ok',0.5,'AVAILABLE','ok','',0.6,'AVAILABLE',0.7,'AVAILABLE','x',1,?)""",(t,digest('selected'+t)))
with tempfile.TemporaryDirectory() as folder:
    work=Path(folder)
    compile_probe(work)
    ack={}
    for n in (7,8,9,17):
        db=setup(n)
        rounds=run(db,4)
        ack[n]=[int(r.split(',')[0]) for r in rounds]
        check(ack[n]==[max(0,min(8,n-8*i)) for i in range(4)],rounds)
        check(db.execute(f"SELECT COUNT(*) FROM {out} WHERE status='DONE' AND attempts=1").fetchone()[0]==n,'wrong completion')
        db.close()
    t=key(0);db=setup(1)
    check(run(db,'enqueue',t,digest('settle'+t))==['OK'],'redelivery')
    check(run(db,'enqueue',t,digest('replacement'))==['R906_OUTBOX_IDENTITY_CONFLICT'],'identity')
    check(run(db,1,inject=f'UPDATE {out} SET lease_generation=lease_generation+1')==['0,0,0,1,false'],'lease competition')
    db.close()
    db=setup(9)
    db.execute("UPDATE fixture_keys SET ord=0 WHERE t=? AND ord=1199",(t,))
    check(run(db,2)==['7,0,1,0,false','1,0,0,0,true'],'bad head prevented later progress')
    db.close()
    db=setup(7)
    db.execute(f"UPDATE {job} SET job_type='wrong' WHERE target_issue=?",(key(0),))
    db.execute(f"UPDATE {out} SET subject_id='other' WHERE target_issue=?",(key(1),))
    db.execute(f"UPDATE {out} SET status='RUNNING' WHERE target_issue=?",(key(2),))
    db.execute("DELETE FROM v57_batch34_evidence_link_r930 WHERE target_issue=?",(key(3),))
    db.execute(f"UPDATE {out} SET next_attempt_at=8000000000000 WHERE target_issue=?",(key(4),))
    db.execute("UPDATE v57_settlement_task_r36 SET settlement_hash='changed' WHERE target_issue=?",(key(5),))
    db.execute(f"UPDATE {out} SET payload_hash='changed' WHERE target_issue=?",(key(6),))
    check(run(db,1)==['0,0,4,0,false'],'wrong acceptance of unqualified job')
    db.close()
    db=setup(2)
    label(db,key(0));label(db,key(1))
    db.execute("UPDATE v57_selected_evidence_r906 SET rank_status='UNAVAILABLE' WHERE target_issue=?",(key(0),))
    check(run(db,1)==['2,1,1,0,false'],'compact partial')
    db.execute(f"UPDATE {out} SET status='PENDING',next_attempt_at=0 WHERE event_type=?",(compact,))
    db.execute("UPDATE v57_research_compact_label_r906 SET feature_hash='bad'")
    check(run(db,1)==['0,0,2,0,false'],'bad duplicate label')
    db.close()
    db=setup(1)
    label(db,t)
    db.execute(f"""CREATE TRIGGER reject_receipt BEFORE UPDATE ON {out} WHEN OLD.event_type='{compact}' BEGIN SELECT RAISE(IGNORE); END""")
    check(run(db,1)==['1,0,0,1,false'],'CAS failure')
    check(db.execute('SELECT count(*) FROM v57_research_compact_label_r906').fetchone()[0]==0,'rolled-back ack leaked label')
    db.close()
    print(json.dumps(dict(ack=ack,retryAndOtherEvidence='PASS',compactRollback='PASS',leaseCAS='PASS',duplicateAndReplacement='PASS',scope='host SQLite + Java consumer, synthetic K3 rows, no Android'),sort_keys=True))
