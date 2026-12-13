package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSourceRouterCP12.PreparedInput;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.CheckpointCP4;

/** Order belongs to the projection owner. A pending source or a staged witness is never an observation. */
final class MatrixPairQueueR24 {
    private MatrixPairQueueR24(){}
    static final String STEP="R24_MATRIX_PAIR_SCAN_1";
    static final String CURSOR="r24_matrix_pair_cursor",HOLD="r24_matrix_pair_stage";
    static final int AHEAD=16;
    static void install(SQLiteDatabase db){
        MatrixRevisionR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CURSOR+"(matrix_id TEXT PRIMARY KEY,through_issue TEXT NOT NULL,"
                +"scan_issue TEXT NOT NULL,first_missing TEXT NOT NULL,reason TEXT NOT NULL,retry_at INTEGER NOT NULL,"
                +"revision INTEGER NOT NULL,updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+HOLD+"(matrix_id TEXT NOT NULL,issue TEXT NOT NULL,status TEXT NOT NULL,"
                +"reason TEXT NOT NULL,receipt TEXT,proof TEXT,sample BLOB,updated_at INTEGER NOT NULL,PRIMARY KEY(matrix_id,issue),"
                +"CHECK(status IN('WAIT','STAGED')),CHECK((status='STAGED')=(receipt IS NOT NULL AND proof IS NOT NULL AND sample IS NOT NULL)))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_pair_wake ON "+CURSOR+"(first_missing,retry_at)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_pair_issue ON "+HOLD+"(issue,matrix_id)");
    }
    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE (type='table' AND name IN ('"+CURSOR+"','"+HOLD+"'))"
                +" OR (type='index' AND name IN ('idx_r24_pair_wake','idx_r24_pair_issue'))",null)){
            return c.moveToFirst()&&c.getInt(0)==4&&MatrixRevisionR24.installed(db);
        }
    }
    static boolean paired(Type type){
        switch(type){
            case CoOccurrenceMatrix:case CandidateSimilarityMatrix:case CandidateDiversityMatrix:
            case ParentChildMatrix:case TeacherMatrix:return true;
            default:return false;
        }
    }
    static final class Missing extends IllegalStateException {
        Missing(String reason){super(reason);}
    }
    static void check(boolean ok,String reason){if(!ok)throw new Missing(reason);}
    static String[] pair(Spec s){
        String[] p=s.partition.split("\\|",-1);
        check(paired(s.type)&&p.length==2&&p[0].matches("[0-9a-f]{64}")&&p[1].matches("[0-9a-f]{64}")
                &&!p[0].equals(p[1]),"MATRIX_PAIR_IDENTITY");
        if(s.type!=Type.ParentChildMatrix&&s.type!=Type.TeacherMatrix)
            check(p[0].compareTo(p[1])<0,"MATRIX_PAIR_CANONICAL_ORDER");
        return p;
    }
    static String through(SQLiteDatabase db,Spec s){
        try(Cursor c=db.rawQuery("SELECT through_issue FROM research_matrix_checkpoint_v2 WHERE matrix_id=?",
                new String[]{s.matrixId})){return c.moveToFirst()?c.getString(0):"";}
    }
    /** Include a pending side. An inner join on the terminal, binding or draw would hide the gap.
     * Retain staged issues as barriers even if a source was pruned after preparation. */
    static String next(SQLiteDatabase db,Spec s,String after){
        String[] p=pair(s);
        String sql="SELECT a.target_issue FROM research_fixed_window_r932 wa "
                +"JOIN research_fixed_pair_r932 a ON a.window_id=wa.window_id "
                +"JOIN research_fixed_pair_r932 b ON b.target_issue=a.target_issue "
                +"JOIN research_fixed_window_r932 wb ON wb.window_id=b.window_id "
                +"WHERE wa.structural_hash=? AND wb.structural_hash=? AND a.target_issue>? "
                +"AND wa.formal_plan_revision='R967_FORMAL_PLAN_V1' AND wb.formal_plan_revision=wa.formal_plan_revision "
                +"AND a.target_issue BETWEEN wa.first_issue AND wa.last_issue AND a.target_issue BETWEEN wb.first_issue AND wb.last_issue "
                +"ORDER BY a.target_issue LIMIT 1";
        String raw=null;
        try(Cursor c=db.rawQuery(sql,new String[]{p[0],p[1],after})){if(c.moveToFirst())raw=c.getString(0);}
        try(Cursor c=db.rawQuery("SELECT issue FROM "+HOLD+" WHERE matrix_id=? AND issue>? ORDER BY issue LIMIT 1",
                new String[]{s.matrixId,after})){
            if(c.moveToFirst()&&(raw==null||raw.compareTo(c.getString(0))>0))return c.getString(0);
        }
        return raw;
    }
    static String pending(SQLiteDatabase db,Spec s,String issue){
        try(Cursor c=db.rawQuery("SELECT state FROM research_matrix_input_cp12 WHERE matrix_id=? AND source_issue=? LIMIT 1",
                new String[]{s.matrixId,issue})){return c.moveToFirst()?c.getString(0):null;}
    }
    private static final class Row {
        final String issue,reason;
        final PreparedInput value;
        Row(String issue,String reason,PreparedInput value){this.issue=issue;this.reason=reason;this.value=value;}
    }
    private static Row inspect(SQLiteDatabase db,Spec spec,String issue){
        String state=pending(db,spec,issue);
        if(state!=null)return new Row(issue,"WAIT_PROJECTION_"+state,null);
        try{
            PreparedInput p=MatrixSourceRouterCP12.pairedAtR24(db,spec,issue);
            return new Row(issue,"",p);
        }catch(Missing unavailable){
            return new Row(issue,unavailable.getMessage(),null);
        }catch(IllegalStateException invalid){
            String reason=invalid.getMessage();
            if(reason==null||!reason.matches("(MATRIX|RESEARCH_DRAW|REGIME5)_[A-Z0-9_]{1,120}"))throw invalid;
            return new Row(issue,reason,null);
        }
    }
    static final class Plan {
        final Spec spec;
        final String through;
        final Row head,lookahead;
        final long revision;
        Plan(Spec spec,String through,Row head,Row lookahead,long revision){
            this.spec=spec;this.through=through;this.head=head;this.lookahead=lookahead;this.revision=revision;
        }
        boolean write(SQLiteDatabase db,long at){
            if(!db.inTransaction())throw new IllegalStateException("MATRIX_PAIR_PLAN_TRANSACTION");
            if(!through.equals(through(db,spec))||!head.issue.equals(next(db,spec,through)))return false;
            Progress p=progress(db,spec);
            if(p.revision!=revision)return false;
            // A preparation is only a witness. The original is always reopened at the head.
            if(head.value!=null){
                MatrixSourceRouterCP12.commitPrepared(db,head.value,at);
                return true;
            }
            boolean unchanged=p.first.equals(head.issue)&&p.reason.equals(head.reason);
            if(lookahead==null&&unchanged&&at<p.retry)return false;
            stage(db,spec,head,at);
            String scan=p.scan.compareTo(head.issue)>0?p.scan:head.issue;
            if(lookahead!=null){stage(db,spec,lookahead,at);scan=lookahead.issue;}
            db.execSQL("INSERT OR REPLACE INTO "+CURSOR+" VALUES(?,?,?,?,?,?,?,?)",new Object[]{
                    spec.matrixId,through,scan,head.issue,head.reason,at+30000,revision+1,at});
            return true;
        }
    }
    private static void stage(SQLiteDatabase db,Spec spec,Row r,long at){
        PreparedInput p=r.value;
        db.execSQL("INSERT OR REPLACE INTO "+HOLD+" VALUES(?,?,?,?,?,?,?,?)",new Object[]{spec.matrixId,r.issue,
                p==null?"WAIT":"STAGED",r.reason,p==null?null:p.receipt,p==null?null:p.proof,
                p==null?null:sampleBytes(p.sample,null),at});
    }
    private static final class Progress {
        long revision,retry;String scan="",first="",reason="";
    }
    private static Progress progress(SQLiteDatabase db,Spec s){
        Progress p=new Progress();
        try(Cursor c=db.rawQuery("SELECT scan_issue,first_missing,reason,retry_at,revision FROM "+CURSOR+
                " WHERE matrix_id=?",new String[]{s.matrixId})){
            if(c.moveToFirst()){
                p.scan=c.getString(0);p.first=c.getString(1);p.reason=c.getString(2);
                p.retry=c.getLong(3);p.revision=c.getLong(4);
            }
        }
        return p;
    }
    static Plan prepare(SQLiteDatabase db,Spec s,long deadline){
        if(db.inTransaction())throw new IllegalStateException("MATRIX_PAIR_PREPARE_IN_WRITER");
        String published=through(db,s),issue=next(db,s,published);
        if(issue==null)return null;
        Progress p=progress(db,s);
        Row owner=inspect(db,s,issue),later=null;
        if(owner.value==null&&System.nanoTime()+60_000_000L<deadline){
            int staged;
            try(Cursor c=db.rawQuery("SELECT count(*) FROM "+HOLD+" WHERE matrix_id=?",new String[]{s.matrixId})){
                c.moveToFirst();staged=c.getInt(0);
            }
            if(staged<AHEAD){
                String scan=p.scan.compareTo(issue)>0?p.scan:issue;
                String candidate=next(db,s,scan);
                if(candidate!=null)later=inspect(db,s,candidate);
            }
        }
        return new Plan(s,published,owner,later,p.revision);
    }
    static PreparedInput prepareNext(DbStore store,Spec s,long deadline){
        Plan plan=prepare(store.readable(),s,deadline);
        if(plan==null||System.nanoTime()+50_000_000L>=deadline)return null;
        if(plan.head.value!=null)return plan.head.value;
        // Same owner and transaction discipline as the existing inbox. Never hold a write
        // while preparing a teacher graph or reading a second period.
        if(plan.lookahead==null){
            Progress prior=progress(store.readable(),s);
            if(prior.first.equals(plan.head.issue)&&prior.reason.equals(plan.head.reason)
                    &&System.currentTimeMillis()<prior.retry)return null;
        }
        store.coordinatorForResearchR952().runAtomicWrite("R24_MATRIX_PAIR_HOLD",
                db->plan.write(db,System.currentTimeMillis()),false);
        return null;
    }
    static void fence(SQLiteDatabase db,Spec spec,String issue,String proof){
        check(issue.equals(next(db,spec,through(db,spec))),"MATRIX_PAIR_SOURCE_MOVED");
        // Check bounded originals again, including retirement. Expert graphs and model loading
        // are excluded from this writer. The identity of either parent must not change.
        MatrixSourceRouterCP12.requirePairFenceR24(db,spec,issue,proof);
    }
    static void published(SQLiteDatabase db,CheckpointCP4 cp,long at){
        if(cp==null||!paired(Type.valueOf(cp.matrixType)))return;
        String id=cp.matrixId,issue=cp.throughIssue;
        db.execSQL("DELETE FROM "+HOLD+" WHERE matrix_id=? AND issue=?",new Object[]{id,issue});
        db.execSQL("INSERT OR IGNORE INTO "+CURSOR+" VALUES(?,?,?,'','',0,0,?)",new Object[]{id,issue,issue,at});
        db.execSQL("UPDATE "+CURSOR+" SET through_issue=?,scan_issue=max(scan_issue,?),"
                +"first_missing=coalesce((SELECT min(issue) FROM "+HOLD+" WHERE matrix_id=? AND status='WAIT'),''),"
                +"reason=coalesce((SELECT reason FROM "+HOLD+" WHERE matrix_id=? AND status='WAIT' ORDER BY issue LIMIT 1),''),"
                +"retry_at=0,revision=revision+1,updated_at=? WHERE matrix_id=?",new Object[]{issue,issue,id,id,at,id});
    }
}
