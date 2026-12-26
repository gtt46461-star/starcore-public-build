package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import com.ethk3.novaonepro.strategyv2.MainlineFreezeProofR31;
import java.util.Locale;

/** The original consumer owns this one-shot cut. Never an authority, ranking
 * input, way to reselect or substitute for a reader of the original proof. */
final class SelectionReceiptR24 {
    static final String TABLE="research_opening_r24";
    static final String COLUMNS="target_issue,bundle_hash,candidate_id,certificate_hash,roster_hash,frozen_at,"+
            "game,base_issue,generation,request_hash,deadline_at,boot,handed_at,handed_elapsed,limit_elapsed,"+
            "reserve_ms,live_fence,dispatch,reason,proof_hash,returned_at,returned_elapsed,request_at,first_check_at,receipt";
    static final String VALID="TYPED_RETURN_BEFORE_FIRST_CHOICE";
    private static final ThreadLocal<SelectionDispatchR24.Cut> CURRENT=new ThreadLocal<>();
    static void enter(SelectionDispatchR24.Cut cut){CURRENT.set(cut);}
    static void exit(){CURRENT.remove();}
    static void ensure(SQLiteDatabase db){
        ArbitrationR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(target_issue TEXT PRIMARY KEY,bundle_hash TEXT NOT NULL,"+
                "candidate_id TEXT NOT NULL,certificate_hash TEXT NOT NULL,roster_hash TEXT NOT NULL,frozen_at INTEGER NOT NULL,"+
                "game TEXT NOT NULL,base_issue TEXT NOT NULL,generation INTEGER NOT NULL,request_hash TEXT NOT NULL,"+
                "deadline_at INTEGER NOT NULL,boot TEXT NOT NULL,handed_at INTEGER NOT NULL,handed_elapsed INTEGER NOT NULL,"+
                "limit_elapsed INTEGER NOT NULL,reserve_ms INTEGER NOT NULL,live_fence INTEGER NOT NULL,dispatch TEXT NOT NULL,"+
                "reason TEXT NOT NULL,proof_hash TEXT NOT NULL,returned_at INTEGER NOT NULL,returned_elapsed INTEGER NOT NULL,request_at INTEGER NOT NULL,first_check_at INTEGER NOT NULL,receipt TEXT NOT NULL)");
        for(String op:new String[]{"UPDATE","DELETE","INSERT"}){
            String collision="INSERT".equals(op)?" WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE target_issue=NEW.target_issue)":"";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_opening_no_"+op.toLowerCase(Locale.ROOT)+" BEFORE "+op+
                    " ON "+TABLE+collision+" BEGIN SELECT RAISE(ABORT,'R24_ORIGINAL_HANDOFF_IMMUTABLE'); END");
        }
    }

    private final SelectionDispatchR24.Cut cut;
    final String target,bundle;
    // The bundle is pinned at the original request. GD2 admits a newly
    // returned proof only before the FIRST CONSUMER CHECK, which is later.
    // Neither instant is recomputed on an already committed choice.
    private final long captured,firstCheck;
    String reason="HIGHER_PRIORITY_SELECTED",proof="";
    private long returned,elapsed,deadline;
    SelectionReceiptR24(String target,String bundle,long captured){
        this.target=target;this.bundle=bundle;this.captured=captured;cut=CURRENT.get();
        this.firstCheck=System.currentTimeMillis();
        deadline=cut==null?0:cut.deadline;
    }
    static String timing(long at,long mono,long limit,long deadline,long receiptWall,long receiptMono,long capture){
        if(at<=0||mono<=0||limit<=0||limit>mono||at>capture||receiptWall<=0||receiptMono<=0
                ||receiptWall>=capture||receiptWall>at||receiptMono>=limit)return "NO_TIMELY_RETURN";
        if(receiptWall>=deadline-55000||receiptWall<deadline-60000)return "OUTSIDE_ORIGINAL_FIVE_SECONDS";
        if(Math.abs((at-receiptWall)-(mono-receiptMono))>1000)return "RETURN_CLOCK_CHANGED";
        return VALID;
    }
    private static boolean request(SQLiteDatabase db,SelectionWindowR24.Key key,long deadline,long requestAt) {
        if(!AppConfig.LOTTERY_CODE.equals(key.game)||!TargetIssueResolver.exact(key.base,key.target).valid)return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+DbHelper.TABLE_R36_ANALYSIS_REQUEST+
                " WHERE base_issue=? AND target_issue=? AND generation=? AND request_hash=? AND deadline_at=? AND request_at=?",
                new String[]{key.base,key.target,String.valueOf(key.generation),key.hash,String.valueOf(deadline),String.valueOf(requestAt)})){
            return c.moveToFirst();
        }
    }
    boolean accept(SQLiteDatabase db, MainlineFreezeProofR31.Authority typed){
        reason="NO_EFFECTIVE_R27_PROOF";
        if(typed==null)return false;
        if(cut==null||typed.deadlineAt!=deadline||cut.requestAt!=captured||captured>cut.wall
                ||!target.equals(typed.target)||!target.equals(cut.key.target)
                ||!cut.boot.equals(IssueTimelineWriterR30.bootId())||!request(db,cut.key,deadline,captured)){
            reason="REQUEST_OR_BOOT_UNVERIFIED";return false;
        }
        if(cut.liveFence>0&&cut.liveFence!=typed.selectionFence){
            reason="WRONG_LIVE_LEASE";return false;
        }
        try(Cursor c=db.rawQuery("SELECT returned_at,end_elapsed,end_boot FROM r29_freeze_return_r24 "+
                "WHERE policy_hash=? AND target_ordinal=? AND target_issue=? AND on_time=1",
                new String[]{typed.policy,String.valueOf(typed.targetOrdinal),target})){
            if(!c.moveToFirst()||!cut.boot.equals(c.getString(2))){
                reason="RETURN_BOOT_UNVERIFIED";return false;
            }
            returned=c.getLong(0);elapsed=c.getLong(1);
        }
        try(Cursor binding=db.rawQuery("SELECT frozen_at FROM main."+AnalysisSealR35.TABLE
                +" WHERE target=? AND generation=? AND request_hash=? AND boot=?",
                new String[]{target,Long.toString(cut.key.generation),cut.key.hash,cut.boot})){
            if(!binding.moveToFirst()||returned>=binding.getLong(0)
                    ||returned>=LiveWindowR35.end(cut.key.base,target,deadline)-1000L){
                reason="R35_AFTER_INPUT_CUTOFF";return false;
            }
        }
        reason=timing(cut.wall,cut.mono,cut.limit,deadline,returned,elapsed,firstCheck);
        if(!VALID.equals(reason))return false;
        proof=typed.proofHash;return true;
    }
    void freeze(SQLiteDatabase db,String candidate,String certificate,String roster,long frozen){
        if(!db.inTransaction())throw new IllegalStateException("R24_OPENING_REQUIRES_CHOOSER");
        if(candidate.startsWith(MainlineFreezeProofR31.PREFIX)&&(!MainlineFreezeProofR31.candidate(candidate)
                ||!VALID.equals(reason)||cut==null||firstCheck>frozen||frozen>=deadline||
                !request(db,cut.key,deadline,captured)||!cut.boot.equals(IssueTimelineWriterR30.bootId())))
            throw new IllegalStateException("R24_UNBOUND_FIRST_SELECTION");
        SelectionWindowR24.Key k=cut==null?null:cut.key;
        Object[] row={target,bundle,candidate,certificate,roster,frozen,
                k==null?AppConfig.LOTTERY_CODE:k.game,k==null?"":k.base,k==null?0:k.generation,k==null?"":k.hash,
                deadline,cut==null?"":cut.boot,cut==null?0:cut.wall,cut==null?0:cut.mono,cut==null?0:cut.limit,
                cut==null?0:cut.reserve,cut==null?0:cut.liveFence,cut==null?"NO_SERVICE_CUT":cut.reason,
                reason,proof,returned,elapsed,captured,firstCheck,""};
        row[row.length-1]=seal(row);
        db.execSQL("INSERT INTO "+TABLE+"("+COLUMNS+") VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",row);
    }
    static boolean sealedRow(Cursor c){
        if(c.getColumnCount()<25)return false;
        Object[] fields=new Object[25];
        for(int i=0;i<fields.length;i++)fields[i]=c.getString(i);
        return seal(fields).equals(c.getString(24));
    }
    private static String seal(Object[] row){
        String[] parts=new String[row.length];parts[0]=TABLE;
        for(int i=1;i<parts.length;i++)parts[i]=String.valueOf(row[i-1]);
        return HashingSU1.fields(parts);
    }
    static boolean original(SQLiteDatabase db,String target,String bundle,String candidate,String certificate,
            String roster,long frozen,long capture,boolean requireCurrentRequest){
        try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+" WHERE target_issue=? AND bundle_hash=? "+
                "AND candidate_id=? AND certificate_hash=? AND roster_hash=? AND frozen_at=?",
                new String[]{target,bundle,candidate,certificate,roster,String.valueOf(frozen)})){
            if(!c.moveToFirst()||c.getColumnCount()!=25||!VALID.equals(c.getString(18))||c.getString(19).length()!=64)return false;
            if(!sealedRow(c)||c.getLong(22)!=capture||capture>c.getLong(12)
                    ||c.getLong(23)>frozen||frozen>=c.getLong(10)||!VALID.equals(timing(c.getLong(12),c.getLong(13),c.getLong(14),
                    c.getLong(10),c.getLong(20),c.getLong(21),c.getLong(23))))return false;
            SelectionWindowR24.Key k=new SelectionWindowR24.Key(c.getString(6),c.getString(7),target,c.getLong(8),c.getString(9));
            if(requireCurrentRequest&&(!request(db,k,c.getLong(10),capture)||!IssueTimelineWriterR30.bootId().equals(c.getString(11))))return false;
            try(Cursor proof=db.rawQuery("SELECT p.proof_json,p.selection_fence FROM r31_mainline_freeze p JOIN r29_freeze_return_r24 t "+
                    "ON p.policy_hash=t.policy_hash AND p.target_ordinal=t.target_ordinal AND p.target_issue=t.target_issue "+
                    "WHERE p.target_issue=? AND p.policy_hash=? AND p.certificate_digest=? AND p.proof_hash=? "+
                    "AND t.returned_at=? AND t.end_elapsed=? AND t.end_boot=? AND t.on_time=1 AND length(CAST(p.proof_json AS BLOB))<=16384",
                    new String[]{target,candidate.substring(MainlineFreezeProofR31.PREFIX.length()),certificate,c.getString(19),
                            c.getString(20),c.getString(21),c.getString(11)})){
                return proof.moveToFirst()&&c.getString(19).equals(V51ChecksumEngine.sha256(proof.getString(0)))
                        &&(c.getLong(16)==0||c.getLong(16)==proof.getLong(1))&&!proof.moveToNext();
            }
        }catch(RuntimeException unavailable){return false;}
    }
}
