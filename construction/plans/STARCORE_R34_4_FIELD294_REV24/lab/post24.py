"""Extract existing SQLite predicates. Simulate only the R952 scheduling leg of a repair."""
import sqlite3,sys,json,re
from pathlib import Path as P
from field24 import ROOT,need
J='app/src/main/java/com/ethk3/novaonepro'
def run(src):
    src=src/J
    owner=(src/'r952/ResearchDirectorR952.java').read_text()
    live=(src/'ResearchLearningContinuityR912.java').read_text()
    sql=owner.split('private static boolean drainPostSlotCP12(')[1].split('rawQuery("',1)[1].split('",null)',1)[0]
    for k,v in {'BoundAtomLifecycleR80.SOURCE':'research_bound_source_r80','MultiHorizonProbeR80.SOURCE':'r80_probe_pending','DbHelper.TABLE_R36_SETTLEMENT_TASK':'v57_settlement_task_r36','DrawDependencyInputCP12.SOURCE':'draw_dependency_source_cp12'}.items():sql=sql.replace('"+'+k+'+"',v)
    outbox=live.split('static boolean hasUnfinishedR952(')[1].split('rawQuery("',1)[1].split('",null)',1)[0]
    tasks=live.split('static boolean hasUnfinishedR952(')[1].split('rawQuery("SELECT 1 FROM "+ResearchTaskQueueR967.TABLE',1)[1]
    task='SELECT 1 FROM v57_research_task_r967'+''.join(re.findall(r'"([^"]*)"',tasks.split('new String[]{')[0]))
    proposal=(ROOT/'patch/post24.sql').read_text()
    with sqlite3.connect(':memory:')as db:
        db.executescript("""
        CREATE TABLE r952_candidate_predraw(target_issue TEXT,candidate_id TEXT,settled INT,proof_error TEXT,captured_at INT);
        CREATE TABLE r958_frozen_predraw(target_issue,settled,proof_error);
        CREATE TABLE research_bound_source_r80(target_issue,settled,proof_error);
        CREATE TABLE r80_probe_pending(target_issue,settled,proof_error);
        CREATE TABLE v57_settlement_task_r36(target_issue TEXT PRIMARY KEY,settlement_hash TEXT,completed_at INT,status TEXT);
        CREATE TABLE draw_dependency_source_cp12(issue TEXT PRIMARY KEY,dirty INT,open_time INT);
        CREATE TABLE r952_research_outbox(state TEXT);
        CREATE TABLE v57_research_task_r967(kind TEXT,status TEXT);
        CREATE TABLE r24_post_retry(target TEXT,candidate TEXT,terminal TEXT,state TEXT,wake_after INT,
                  PRIMARY KEY(target,candidate,terminal));
        """)
        def watch():return bool(db.execute(outbox).fetchone()or db.execute(task,('rolling','publication')).fetchone())
        def first(now=10):return db.execute(proposal,dict(now=now)).fetchone()
        def original():return db.execute(sql).fetchone()
        def put(i,captured,proof=''):
            db.execute("INSERT INTO r952_candidate_predraw VALUES(?,?,0,?,?)",(i,'C'+i,proof,captured))
            db.execute("INSERT INTO v57_settlement_task_r36 VALUES(?,?,13000,'COMPLETED')",(i,i*64))
            db.execute("INSERT INTO draw_dependency_source_cp12 VALUES(?,0,12000)",(i,))
        put('1',6000)
        need(not watch() and original()[0]=='1' and first()[3]=='RECHECK_ORIGINAL_PROOF','orphan')
        db.execute("INSERT INTO v57_research_task_r967 VALUES('POST_TRAIN','PENDING')")
        need(watch(),'task control')
        put('2',10205);put('3',12824,'REJECTED')
        need([original()[0] for _ in range(16)]==['1']*16,'unchanged first')
        db.execute("INSERT INTO r24_post_retry VALUES('1','C1',?,'RETRY',30)",('1'*64,))
        need(first()[0]=='2' and first()[3]=='RESEARCH_ONLY_RECHECK' and first(30)[0]=='1','cooldown')
        db.execute("UPDATE r952_candidate_predraw SET settled=1 WHERE target_issue='2'")
        need(first()is None,'rejection excluded')
        db.execute("DELETE FROM draw_dependency_source_cp12 WHERE issue='1'")
        need(first(30)[3]=='WAIT_SOURCE','source absent')
        db.execute("UPDATE r24_post_retry SET state='CONFLICT'")
        need(first(40)is None,'conflict isolated')
        db.execute("UPDATE v57_settlement_task_r36 SET settlement_hash=? WHERE target_issue='1'",('f'*64,))
        need(first()[0]=='1','new identity must be reviewed')
        db.execute("INSERT INTO draw_dependency_source_cp12 VALUES('1',0,5800)")
        need(first()[3]=='RECHECK_REJECTION','postdraw capture')
        return dict(scope='ISOLATED_SQL_ONLY',originalUnfinishedWhenOnlyPendingPredraw=False,originalSelectsPending=True,
         unchangedSelections=16,retryDueAtBoundary=True,lateResearchSeparate=True,heldMissingSource=True,
         conflictIsolated=True,newTerminalRequiresReview=True,existingRejectionExcluded=True)
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1])),indent=2,sort_keys=True))
