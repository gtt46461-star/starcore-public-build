package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.system.ErrnoException;
import android.system.Os;
import android.system.StructStat;
import java.io.File;
import static com.ethk3.novaonepro.DeferredEvidenceSnapshotR36.*;

/** Prove the original numbers and all 10×120 immutable actions. Labels
 * and settlement flags are deliberately not inputs to this comparison. */
final class SurfaceReplayR35 implements AutoCloseable {
    static final String WAIT="R35_DEFERRED_RECHECK_REQUIRED";
    private static void need(boolean ok,String code){
        if(!ok)throw new IllegalStateException("R35_DEFERRED_INTEGRITY_"+code);
    }
    private static String hash(String text){return V51ChecksumEngine.sha256(text);}
    private static String two(int n){return n==10?"10":"0"+n;}
    private static boolean common(Cursor c,int i,Snapshot s,String record){
        return V51Repository.GAME_CODE.equals(c.getString(i))&&s.bundleHash.equals(c.getString(i+1))
                &&s.contractHash.equals(c.getString(i+2))&&record.equals(c.getString(i+3));
    }
    private static final String COMMON="game_code,bundle_hash,contract_hash,record_hash";
    private static final String NUMBERS="raw_score,number_p,number_rank,state_id,domain_id,expert_hash,"+COMMON;
    private static boolean number(Cursor c,Snapshot s,NumberRow n){
        return !c.isNull(0)&&!c.isNull(1)&&c.getDouble(0)==n.rawScore&&c.getDouble(1)==n.probability
                &&c.getInt(2)==n.rank&&n.stateId.equals(c.getString(3))&&n.domainId.equals(c.getString(4))
                &&n.expertHash.equals(c.getString(5))&&common(c,6,s,hash(s.recordHash+"|N|"+n.position+'|'+n.number));
    }
    static boolean sameNumber(SQLiteDatabase db,Snapshot s,NumberRow n){
        try(Cursor c=db.rawQuery("SELECT "+NUMBERS+" FROM "+V51Repository.NUMBER
                +" WHERE target_issue=? AND position=? AND number=?",
                new String[]{s.targetIssue,""+n.position,""+n.number})){
            return c.moveToFirst()&&number(c,s,n)&&!c.moveToNext();
        }
    }
    static boolean permutation(SQLiteDatabase db,Snapshot s){
        try(Cursor c=db.rawQuery("SELECT matrix_blob,row_error,column_error,iterations,converged,used_fallback,"
                +"map_blob,matrix_hash,"+COMMON+" FROM "+V51Repository.PERMUTATION+" WHERE target_issue=?",new String[]{s.targetIssue})){
            return c.moveToFirst()&&s.permutationBlob.equals(c.getString(0))&&!c.isNull(1)&&!c.isNull(2)
                    &&c.getDouble(1)==s.permutationRowError&&c.getDouble(2)==s.permutationColumnError
                    &&c.getInt(3)==s.permutationIterations&&c.getInt(4)==(s.permutationConverged?1:0)
                    &&c.getInt(5)==(s.permutationUsedFallback?1:0)&&s.permutationMapBlob.equals(c.getString(6))
                    &&s.permutationHash.equals(c.getString(7))&&common(c,8,s,s.recordHash)&&!c.moveToNext();
        }
    }
    static boolean summary(SQLiteDatabase db,Snapshot s,ActionRow a){
        try(Cursor c=db.rawQuery("SELECT n1,n2,n3,n4,raw_action_p,rank_score,selected_hit_p,rank_no,fingerprint,meta_blob,"
                +"action_hash,"+COMMON+" FROM "+V51Repository.ACTION+" WHERE target_issue=? AND position=?",
                new String[]{s.targetIssue,""+a.position})){
            return c.moveToFirst()&&a.n1==c.getInt(0)&&a.n2==c.getInt(1)&&a.n3==c.getInt(2)&&a.n4==c.getInt(3)
                    &&a.rawActionP==c.getDouble(4)&&a.rankScore==c.getDouble(5)&&a.selectedHitP==c.getDouble(6)
                    &&a.rank==c.getInt(7)&&a.fingerprint.equals(c.getString(8))&&a.metaBlob.equals(c.getString(9))
                    &&a.actionHash.equals(c.getString(10))&&common(c,11,s,hash(s.recordHash+"|SUMMARY|"+a.position))
                    &&!c.moveToNext();
        }
    }
    static boolean funnel(SQLiteDatabase db,Snapshot s,int position,String order,String triple){
        try(Cursor c=db.rawQuery("SELECT trace_blob,final3,matrix_hash,game_code,bundle_hash,record_hash FROM "
                +V51Repository.FUNNEL+" WHERE target_issue=? AND position=?",new String[]{s.targetIssue,""+position})){
            return c.moveToFirst()&&order.equals(c.getString(0))&&triple.equals(c.getString(1))
                    &&s.permutationHash.equals(c.getString(2))&&V51Repository.GAME_CODE.equals(c.getString(3))
                    &&s.bundleHash.equals(c.getString(4))&&hash(s.recordHash+"|FUNNEL|"+position).equals(c.getString(5))
                    &&!c.moveToNext();
        }
    }

    static void verifyRows(SQLiteDatabase db,Snapshot s){
        NumberRow[] grid=new NumberRow[100];
        int[][] ranks=new int[10][10];
        for(NumberRow n:s.numbers){
            int i=(n.position-1)*10+n.number-1;
            need(grid[i]==null&&ranks[n.position-1][n.rank-1]==0,"DUPLICATE");
            grid[i]=n;ranks[n.position-1][n.rank-1]=n.number;
        }
        ActionRow[] best=new ActionRow[10];
        for(ActionRow a:s.actions)if(best[a.position-1]==null||best[a.position-1].rank>a.rank)best[a.position-1]=a;
        need(permutation(db,s),"MATRIX");
        for(int p=0;p<10;p++){
            StringBuilder trace=new StringBuilder(),top=new StringBuilder();
            for(int n=0;n<10;n++){
                if(n!=0)trace.append('>');
                trace.append(two(ranks[p][n]));
                if(n<3){if(n!=0)top.append(',');top.append(two(ranks[p][n]));}
            }
            need(summary(db,s,best[p]),"SUMMARY_"+p);
            need(funnel(db,s,p+1,trace.toString(),top.toString()),"FUNNEL_"+p);
        }
        try(Cursor c=db.rawQuery("SELECT "+NUMBERS+",position,number FROM "+V51Repository.NUMBER
                +" WHERE target_issue=?",new String[]{s.targetIssue})){
            int count=0;
            while(c.moveToNext()){
                int p=c.getInt(10)-1,n=c.getInt(11)-1,i=p*10+n;
                need(p>=0&&p<10&&n>=0&&n<10&&grid[i]!=null&&number(c,s,grid[i]),"NUMBER_"+i);
                grid[i]=null;count++;
            }
            need(count==100,"NUMBER_COUNT");
        }
        if(!DeferredEvidenceWriterR36.replayMatches(db,s,true))need(false,"ACTION");
    }

    /** Confirm a live job belongs to the exact frozen decision before writing
     * even the first deferred slice. Legacy jobs preserve their v36 wire. */
    static void checkOwner(SQLiteDatabase db,Snapshot s,String digest){
        try(Cursor c=db.rawQuery("SELECT b.envelope_hash,i.canonical,i.snapshot,i.authorization,i.decision,i.bundle,"
                +"o.base_issue,o.record_hash,o.history_hash,o.snapshot_hash,o.action_space_hash,o.authorization_hash,"
                +"o.decision_action,o.position,o.n1,o.n2,o.n3,o.pre_draw_frozen,h.action_hash,b.history_hash,"
                +"j.snapshot_hash,j.bundle_hash,j.job_type,j.snapshot_schema,j.record_hash FROM main."+AnalysisSealR35.TABLE+" b"
                +" LEFT JOIN main."+CanonicalAckR35.INTENT+" i ON i.target=b.target"
                +" LEFT JOIN main."+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" o ON o.target_issue=b.target"
                +" LEFT JOIN main."+V51Repository.CHAMPION+" h ON h.target_issue=b.target"
                +" LEFT JOIN main."+DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB+" j ON j.target_issue=b.target"
                +" WHERE b.target=?",new String[]{s.targetIssue})){
            if(!c.moveToFirst())return;
            need(!c.isNull(1)&&!c.isNull(3)&&!c.isNull(4)&&c.getString(1).equals(c.getString(7))
                    &&digest.equals(c.getString(2))&&s.bundleHash.equals(c.getString(5))
                    &&s.baseIssue.equals(c.getString(6))&&s.historyHash.equals(c.getString(8))
                    &&digest.equals(c.getString(9))&&s.actionSpaceHash.equals(c.getString(10))
                    &&c.getString(3).equals(c.getString(11))&&c.getString(4).equals(c.getString(12))
                    &&c.getInt(17)==1&&s.historyHash.equals(c.getString(19))&&digest.equals(c.getString(20))
                    &&s.bundleHash.equals(c.getString(21))&&"V51_FULL_EVIDENCE_R36".equals(c.getString(22))
                    &&c.getInt(23)==AppConfig.R36_SNAPSHOT_SCHEMA
                    &&hash("R36_DEFERRED|"+s.targetIssue+'|'+digest).equals(c.getString(24)),"OWNER");
            boolean found=false;
            for(ActionRow a:s.actions)if(a.position==c.getInt(13)&&a.n1==c.getInt(14)&&a.n2==c.getInt(15)&&a.n3==c.getInt(16)){
                need(a.actionHash.equals(c.getString(18)),"SELECTED");
                found=true;break;
            }
            need(found&&!c.moveToNext(),"SELECTED_OWNER");
        }
    }

    /** A count of 1200 also occurs between the final action page and the FULL receipt.
     * Never write, repair or label rows while diagnosing a live or pinned database. */
    static void verifyReported(SQLiteDatabase db, String target, Runnable checkpoint) {
        if (db.inTransaction()) throw new IllegalStateException(WAIT);
        yieldForLiveOwner();
        checkpoint.run();
        long rowid;
        int length;
        String digest, bundle;
        try (Cursor c=db.rawQuery("SELECT rowid,snapshot_hash,length(snapshot_blob),bundle_hash,"
                +"job_type,snapshot_schema,record_hash FROM "+DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB
                +" WHERE target_issue=? AND status='COMPLETED'", new String[]{target})) {
            need(c.moveToFirst(),"JOB");
            rowid=c.getLong(0);
            digest=c.getString(1);
            length=c.getInt(2);
            bundle=c.getString(3);
            need(digest!=null && digest.matches("[a-f0-9]{64}")
                    && "V51_FULL_EVIDENCE_R36".equals(c.getString(4))
                    && c.getInt(5)==AppConfig.R36_SNAPSHOT_SCHEMA
                    && hash("R36_DEFERRED|"+target+'|'+digest).equals(c.getString(6))
                    && !c.moveToNext(), "JOB_BINDING");
        }
        byte[] body=DeferredEvidenceWriterR36.originalForReadbackR35(
                db,rowid,digest,length,()->{checkpoint.run();yieldForLiveOwner();});
        yieldForLiveOwner();
        need(body!=null,"ORIGINAL");
        Snapshot snapshot=DeferredEvidenceSnapshotR36.decode(body);
        need(target.equals(snapshot.targetIssue) && snapshot.bundleHash.equals(bundle),"SCOPE");
        checkpoint.run();
        yieldForLiveOwner();
        checkOwner(db,snapshot,digest);
        verifyRows(db,snapshot);
        checkpoint.run();
        need(DeferredEvidenceWriterR36.confirmedActionReceiptR344(db,rowid,snapshot.actionSpaceHash),
                "FULL_RECEIPT");
        // Availability and completion may have changed while a live reader was streaming.
        try (Cursor c=db.rawQuery("SELECT snapshot_hash,bundle_hash FROM "
                +DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB+" WHERE rowid=? AND target_issue=?"
                +" AND status='COMPLETED'",new String[]{Long.toString(rowid),target})) {
            need(c.moveToFirst() && digest.equals(c.getString(0)) && bundle.equals(c.getString(1))
                    && !c.moveToNext(),"JOB_CHANGED");
        }
    }

    private static void yieldForLiveOwner() {
        if(Thread.currentThread().isInterrupted() || RealtimePressureGateR811.hasActiveCriticalWork())
            throw new IllegalStateException(WAIT);
    }

    // This pool is read only and has no local writes. Other connections,
    // including the sole writer, invalidate data_version. A busy slot is
    // retried before marking completion and never replays the business body.
    private final String file;
    private final StructStat original;
    private final SQLiteDatabase independent;
    private final long version;
    private static long version(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("PRAGMA main.data_version",null)){
            if(!c.moveToFirst())throw new IllegalStateException(WAIT);
            return c.getLong(0);
        }
    }
    private static StructStat stat(String path){
        try{return Os.stat(path);}catch(ErrnoException e){throw new IllegalStateException(WAIT,e);}
    }
    SurfaceReplayR35(File path,Snapshot s){
        file=path.getAbsolutePath();original=stat(file);
        independent=SQLiteDatabase.openDatabase(file,null,
                SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                damaged->{throw new IllegalStateException("R35_DEFERRED_INTEGRITY_CORRUPT");});
        try{
            if(!independent.isReadOnly()||independent.inTransaction())throw new IllegalStateException(WAIT);
            version=version(independent);
            verifyRows(independent,s);
            unchanged();
        }catch(RuntimeException|Error e){close();throw e;}
    }
    private void unchanged(){
        StructStat current=stat(file);
        if(original.st_dev!=current.st_dev||original.st_ino!=current.st_ino||version(independent)!=version)
            throw new IllegalStateException(WAIT);
    }
    void require(SQLiteDatabase db){
        if(!db.inTransaction()||!file.equals(db.getPath())||independent==db)throw new IllegalStateException(WAIT);
        unchanged();
    }
    public void close(){independent.close();}
}
