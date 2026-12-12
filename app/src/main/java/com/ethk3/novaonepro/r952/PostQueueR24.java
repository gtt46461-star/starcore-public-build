package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;

/** A scheduling ledger. Only the original owners validate predictions, attach truth and learn. */
public final class PostQueueR24 {
    private PostQueueR24(){}
    public static final String TABLE="r24_post_retry";
    private static final String KEY="source=? AND target=? AND candidate=? AND terminal=?";
    public static final String DDL="CREATE TABLE IF NOT EXISTS r24_post_retry("
        +"source TEXT NOT NULL,target TEXT NOT NULL,candidate TEXT NOT NULL,terminal TEXT NOT NULL,"
        +"state TEXT NOT NULL,owner TEXT NOT NULL DEFAULT '',generation INTEGER NOT NULL DEFAULT 0,"
        +"lease_until INTEGER NOT NULL DEFAULT 0,wake_after INTEGER NOT NULL DEFAULT 0,"
        +"attempts INTEGER NOT NULL DEFAULT 0,reason TEXT NOT NULL DEFAULT '',input_hash TEXT NOT NULL,"
        +"updated_at INTEGER NOT NULL,PRIMARY KEY(source,target,candidate,terminal))";
    public static void install(SQLiteDatabase db){
        db.execSQL(DDL);
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_post_due ON r24_post_retry(state,wake_after,target)");
        try(Cursor c=db.rawQuery("SELECT owner,generation,attempts,lease_until,input_hash,reason,updated_at "
                +"FROM r24_post_retry INDEXED BY idx_r24_post_due WHERE "+KEY+" LIMIT 0",new String[]{"","","",""})){
            c.moveToFirst();
        }
    }
    public static void register(SQLiteDatabase db,String issue,String terminal,String input,long at){
        if(!db.inTransaction()||terminal==null||!terminal.matches("[a-f0-9]{64}"))
            throw new IllegalStateException("R24_POST_TERMINAL_REQUIRED");
        // A correction has its own key. The live terminal join excludes the old generation.
        db.execSQL("INSERT OR IGNORE INTO r24_post_retry(source,target,candidate,terminal,state,input_hash,updated_at)"
                +" VALUES('TERMINAL',?,'',?,'REGISTERED',?,?)",new Object[]{issue,terminal,input,at});
    }
    static long delay(int attempts){
        return Math.min(300000L,1000L<<Math.min(9,Math.max(0,attempts-1)));
    }
    private static final String PENDING=
        "SELECT 'R952' source,target_issue target,candidate_id candidate FROM r952_candidate_predraw WHERE settled=0 AND proof_error=''"
        +" UNION ALL SELECT 'R958',target_issue,candidate_id FROM r958_frozen_predraw WHERE settled=0 AND proof_error=''"
        +" UNION ALL SELECT 'BOUND',target_issue,candidate_id FROM "+BoundAtomLifecycleR80.SOURCE+" WHERE settled=0 AND proof_error=''"
        +" UNION ALL SELECT 'PROBE',target_issue,forecast_hash FROM r80_probe_forecast f WHERE NOT EXISTS"
        +"(SELECT 1 FROM r80_probe_label l WHERE l.forecast_hash=f.forecast_hash)"
        +" UNION ALL SELECT 'MATRIX',p.target_issue,p.candidate_id FROM r952_candidate_predraw p WHERE p.settled=1"
        +" AND p.proof_error='' AND length(p.label_hash)=64 AND NOT EXISTS"
        +"(SELECT 1 FROM r952_matrix_feedback m WHERE m.target_issue=p.target_issue)";
    static final String DUE="SELECT p.source,p.target,p.candidate,t.settlement_hash,t.completed_at,t.draw_hash,"
        +"COALESCE(r.generation,0),COALESCE(r.attempts,0) FROM ("+PENDING+") p JOIN v57_settlement_task_r36 t"
        +" ON t.target_issue=p.target LEFT JOIN r24_post_retry r ON r.source=p.source AND r.target=p.target"
        +" AND r.candidate=p.candidate AND r.terminal=t.settlement_hash"
        +" WHERE t.status='COMPLETED' AND t.completed_at>0 AND length(t.settlement_hash)=64"
        +" AND (r.source IS NULL OR (r.state='RETRY' AND r.wake_after<=?) OR (r.state='RUNNING' AND r.lease_until<=?))"
        +" ORDER BY COALESCE(r.attempts,0),p.target,p.source,p.candidate LIMIT 1";
    static final class Job {
        final String source,target,candidate,terminal,input;
        final long completed,generation;
        final int attempts;
        Job(Cursor c){
            source=c.getString(0);target=c.getString(1);candidate=c.getString(2);terminal=c.getString(3);
            completed=c.getLong(4);input=c.getString(5);generation=c.getLong(6);attempts=c.getInt(7);
        }
        String[] key(){return new String[]{source,target,candidate,terminal};}
    }
    private static Job due(SQLiteDatabase db,long now) {
        String at=Long.toString(now);
        try(Cursor c=db.rawQuery(DUE,new String[]{at,at})){return c.moveToFirst()?new Job(c):null;}
    }
    public static boolean ready(SQLiteDatabase db){return due(db,System.currentTimeMillis())!=null;}
    static boolean remaining(SQLiteDatabase db,Job j){
        try(Cursor c=db.rawQuery("SELECT 1 FROM ("+PENDING+") p WHERE source=? AND target=? AND candidate=? LIMIT 1",
                new String[]{j.source,j.target,j.candidate})){return c.moveToFirst();}
    }
    private static boolean current(SQLiteDatabase db,Job j){
        try(Cursor c=db.rawQuery("SELECT 1 FROM v57_settlement_task_r36 WHERE status='COMPLETED' AND target_issue=? "
                +"AND settlement_hash=? AND draw_hash=? AND completed_at=?",new String[]{j.target,j.terminal,j.input,Long.toString(j.completed)})){
            return c.moveToFirst();
        }
    }
    private static boolean claim(SQLiteDatabase db,Job j,String owner){
        long now=System.currentTimeMillis();
        if(!current(db,j)||!remaining(db,j))return false;
        db.execSQL("INSERT OR IGNORE INTO r24_post_retry(source,target,candidate,terminal,state,input_hash,updated_at)"
                +" VALUES(?,?,?,?,'RETRY',?,?)",new Object[]{j.source,j.target,j.candidate,j.terminal,j.input,now});
        db.execSQL("UPDATE r24_post_retry SET state='RUNNING',owner=?,lease_until=?,updated_at=?,generation=generation+1,"
                +"attempts=attempts+1 WHERE "+KEY+" AND generation=? AND input_hash=? AND "
                +"((state='RETRY' AND wake_after<=?) OR (state='RUNNING' AND lease_until<=?))",
                new Object[]{owner,now+30000,now,j.source,j.target,j.candidate,j.terminal,j.generation,j.input,now,now});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){return c.moveToFirst()&&c.getLong(0)==1;}
    }
    static boolean drain(DbStore store,long end){
        Job j=due(store.readable(),System.currentTimeMillis());
        if(j==null||System.nanoTime()>=end)return false;
        String owner=java.util.UUID.randomUUID().toString();
        DatabaseCoordinator co=store.coordinatorForResearchR952();
        if(!Boolean.TRUE.equals(co.runAtomicWrite("R952_POST_R24_CLAIM",db->claim(db,j,owner),false)))return false;
        String reason="NO_PROGRESS";
        try {
            Models.Draw d=store.getDrawByIssue(j.target);
            if(d==null||d.dirty!=0||!d.isValid()||d.openTime<=0)reason="WAIT_SOURCE";
            else if(!current(store.readable(),j))reason="CONFLICT";
            else if("MATRIX".equals(j.source)) {
                co.runAtomicWrite("R952_POST_R24_FEEDBACK",db->repairMatrix(db,j,d),false);
            } else if(remaining(store.readable(),j)){
                ResearchDirectorR952.recoverR24(store,d,j.terminal,j.completed,j.source,j.candidate);
            }
        }catch(ResearchWorkBudgetR927.Yield pause){throw pause;}
        catch(RuntimeException failure){reason=failure.getClass().getSimpleName();}
        final String cause=reason;
        return Boolean.TRUE.equals(co.runAtomicWrite("R952_POST_R24_CLOSE",db->{
            long now=System.currentTimeMillis();
            String state=!current(db,j)?"CONFLICT":remaining(db,j)?"RETRY":"DONE";
            db.execSQL("UPDATE r24_post_retry SET state=?,reason=?,owner='',lease_until=0,wake_after=?,updated_at=? "
                    +"WHERE "+KEY+" AND owner=? AND generation=? AND state='RUNNING'",
                    new Object[]{state,"DONE".equals(state)?"READ_BACK":cause,now+delay(j.attempts+1),now,
                        j.source,j.target,j.candidate,j.terminal,owner,j.generation+1});
            try(Cursor c=db.rawQuery("SELECT changes()",null)){return c.moveToFirst()&&c.getLong(0)==1;}
        },false));
    }
    private static boolean repairMatrix(SQLiteDatabase db,Job j,Models.Draw draw) {
        if(!current(db,j))return false;
        try(Cursor c=db.rawQuery("SELECT p.position,p.prediction_mask,p.captured_at,p.label_hash,p.snapshot_hash,"
                +"p.actual_number,p.hit FROM r952_candidate_predraw p JOIN r952_matrix_snapshot m ON m.target_issue=p.target_issue "
                +"AND p.snapshot_hash=m.payload_hash WHERE p.target_issue=? AND p.candidate_id=? AND p.settlement_hash=?"
                +" AND p.settled=1 AND p.proof_error=''",new String[]{j.target,j.candidate,j.terminal})){
            if(!c.moveToFirst())return false;
            int position=c.getInt(0),mask=c.getInt(1),actual=draw.getNumberAtPosition(position);
            String label=V51ChecksumEngine.sha256("R958_LABEL|"+j.target+'|'+j.candidate+'|'+mask+'|'+position+'|'+actual+'|'+j.terminal+'|'+c.getString(4));
            if(c.getLong(2)<=0||c.getLong(2)>=draw.openTime||!label.equals(c.getString(3))
                    ||actual!=c.getInt(5)||AppConfig.countK3MaskNumbers(mask)!=3||c.getInt(6)!=((mask>>(actual-1))&1))return false;
        }
        FeedbackMatrixRegistryR952.postDraw(db,j.target,j.terminal);
        return true;
    }
}
