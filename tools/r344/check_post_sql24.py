"""Exercise the exact compiled Android queue projections on a temporary SQLite file."""
import sys, sqlite3, tempfile, pathlib
def run(lines):
    ddl,*queries=lines
    assert len(queries)==8
    with tempfile.TemporaryDirectory() as tmp:
        path=pathlib.Path(tmp)/'queue.db'
        c=sqlite3.connect(path)
        c.execute(ddl)
        c.execute(ddl)
        c.executescript("""
        CREATE TABLE v57_settlement_task_r36(target_issue TEXT PRIMARY KEY,settlement_hash,completed_at,draw_hash,status);
        CREATE TABLE r952_candidate_predraw(target_issue,candidate_id,settled,proof_error,label_hash,evidence_role);
        CREATE TABLE r958_frozen_predraw(target_issue,candidate_id,settled,proof_error);
        CREATE TABLE research_bound_source_r80(target_issue,candidate_id,settled,proof_error,cohort_hash);
        CREATE TABLE r80_probe_forecast(target_issue,forecast_hash);
        CREATE TABLE r80_probe_label(forecast_hash);
        CREATE TABLE r952_matrix_feedback(target_issue);
        CREATE TABLE r952_research_outbox(target_issue,candidate_id);
        CREATE TABLE r952_learning_cursor(consumer_id TEXT PRIMARY KEY,trained_until_issue TEXT NOT NULL,artifact_hash TEXT NOT NULL DEFAULT '',last_delivery_hash TEXT NOT NULL DEFAULT '',updated_at INTEGER NOT NULL);
        CREATE TABLE r952_artifact(candidate_id,target_issue);
        CREATE TABLE r974_computation_receipt(candidate_id,target_issue);
        """)
        def ready(now=1000):
            return [row for sql in queries if (row:=c.execute(sql,(str(now),str(now))).fetchone())]
        assert not ready()
        for i in range(1,9):
            c.execute("INSERT INTO v57_settlement_task_r36 VALUES(?,?,100,'draw','COMPLETED')",(str(i),'a'*64))
        c.executescript("""
        INSERT INTO r952_candidate_predraw VALUES('1','a',0,'',NULL,''),('1','late',0,'REJECTED',NULL,''),
           ('5','e',1,'',printf('%064d',1),'LABEL_ONLY'),('6','F',1,'',printf('%064d',2),'TRAIN_STREAM_V2');
        INSERT INTO r952_matrix_feedback VALUES('6');
        INSERT INTO r974_computation_receipt VALUES('F','6');
        INSERT INTO r958_frozen_predraw VALUES('2','a',0,'');
        INSERT INTO research_bound_source_r80 VALUES('3','b',0,'','cohort');
        INSERT INTO r80_probe_forecast VALUES('4','c');
        INSERT INTO r24_post_retry(source,target,candidate,terminal,state,input_hash,updated_at)
           SELECT CASE target_issue WHEN '7' THEN 'ROLLING' ELSE 'BRIDGE' END,target_issue,'',settlement_hash,'RETRY',draw_hash,100
             FROM v57_settlement_task_r36 WHERE target_issue>='7';
        """)
        rows=ready()
        assert [r[0] for r in rows]==['R952','R958','BOUND','PROBE','MATRIX','OUTBOX','ROLLING','BRIDGE'],rows
        assert rows[2][2]=='cohort:b'
        c.execute("INSERT INTO r952_learning_cursor(consumer_id,trained_until_issue,updated_at) VALUES('F','6',1),('R952:G','7',1),('R952:F','5',1)")
        assert 'OUTBOX' in {r[0] for r in ready()}
        for sql in ("UPDATE r952_learning_cursor SET trained_until_issue='6' WHERE consumer_id='R952:F'","INSERT INTO r952_artifact VALUES('F','6')",
                    "INSERT INTO r952_research_outbox VALUES('6','F')","DELETE FROM r974_computation_receipt"):
            c.execute("SAVEPOINT evidence")
            c.execute(sql)
            assert 'OUTBOX' not in {r[0] for r in ready()}
            c.execute("ROLLBACK TO evidence")
            c.execute("RELEASE evidence")
        for job in rows:
            c.execute("INSERT OR REPLACE INTO r24_post_retry(source,target,candidate,terminal,state,input_hash,updated_at,wake_after) VALUES(?,?,?,?,'RETRY','draw',1,1001)",job[:4])
        c.commit()
        c.close()
        c=sqlite3.connect(path)
        assert not ready()
        assert len(ready(1001))==8
        c.execute("UPDATE r24_post_retry SET state='RUNNING',lease_until=1000 WHERE source='BOUND'")
        assert ready()[0][0]=='BOUND'
        c.execute("UPDATE v57_settlement_task_r36 SET settlement_hash=? WHERE target_issue='1'",('b'*64,))
        assert ready()[0][3]=='b'*64
        c.execute("UPDATE v57_settlement_task_r36 SET status='WAIT_INPUT'")
        assert not ready(5000)
        c.close()
        print("PASS compiled SQL on host SQLite: 4 sources, 4 derivatives, owner expiry, same-key ACK, no stale wake, correction, absent authority")
if __name__=='__main__':
    run(sys.stdin.read().splitlines())
