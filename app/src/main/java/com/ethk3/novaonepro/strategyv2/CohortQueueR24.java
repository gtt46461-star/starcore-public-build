package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import static com.ethk3.novaonepro.strategyv2.CohortFinalR24.*;
import static com.ethk3.novaonepro.strategyv2.QualificationWindowR26.*;

/** Independent, persisted round-robin positions for folding and evaluation.
 * A wait advances only the scheduling order, never the evidence cursor. */
final class CohortQueueR24 {
    static final String FOLD="FOLD",ASSESS="ASSESS";
    static final long RETRY=60_000L;
    private static final String LAST="coalesce((SELECT f.look FROM "+FINAL+
            " f WHERE f.policy=q.genome_key AND f.protocol=q.protocol AND f.birth=q.from_sequence ORDER BY f.look DESC LIMIT 1),0)";
    private static final String THROUGH="coalesce(a.through_ordinal,q.from_sequence-1)";
    private static final String ACTIVE=" FROM r26_live_model l JOIN r26_cohort q ON q.genome_key=l.policy_hash"+
            " LEFT JOIN r26_evidence_cursor a ON a.policy_hash=q.genome_key";
    private static final String BOUND=" l.status='ACTIVE' AND q.protocol=? AND q.from_sequence BETWEEN 1 AND 42602400"+
            " AND q.to_sequence=q.from_sequence+69120 AND (a.policy_hash IS NULL OR (a.protocol=q.protocol AND a.through_ordinal>=q.from_sequence-1))";
    static final class Head {
        final String key,benchmark,chain;
        final long born,through,limit;
        final byte[] partial;
        Head(Cursor c){
            key=c.getString(0);benchmark=c.getString(1);born=c.getLong(2);through=c.getLong(3);
            partial=c.isNull(4)?null:c.getBlob(4);chain=c.isNull(5)?"":c.getString(5);limit=c.getLong(6);
        }
    }
    // Do not prune the oldest unpaid block even during a long catch-up.
    // index - 120 is the original retention boundary.
    private static final String CEILING="(q.from_sequence+("+LAST+"+121)*720)";
    static final String FOLD_NEXT="SELECT q.genome_key,q.incumbent,q.from_sequence,"+THROUGH+
            ",a.partial,a.source_chain,"+CEILING+ACTIVE+
            " LEFT JOIN "+TURN+" t ON t.phase='FOLD' AND t.policy=q.genome_key WHERE"+BOUND+
            " AND "+THROUGH+"<CAST(? AS INTEGER) AND "+THROUGH+"<"+CEILING+"-1"+
            " AND NOT EXISTS(SELECT 1 FROM "+DEBT+" d JOIN su2_live_decision s ON s.genome_key=d.dependency"+
            " AND s.sequence_ordinal=d.ordinal WHERE d.policy=q.genome_key AND d.ordinal="+THROUGH+"+1"+
            " AND d.condition='PENDING_LABEL' AND d.retry_at>CAST(? AS INTEGER) AND s.hit IS NULL)"+
            " ORDER BY coalesce(t.turn,0),"+THROUGH+",q.genome_key LIMIT 1";
    static Head next(SQLiteDatabase db,long target,long at){
        checkRange(target);
        if(!available(db))return null;
        try(Cursor c=db.rawQuery(FOLD_NEXT,new String[]{PROTOCOL,Long.toString(target-1),Long.toString(at)})){
            return c.moveToFirst()?new Head(c):null;
        }
    }
    // A checking pass may run again at the same calendar instant when folding
    // caught up, or a prior terminal receipt has uncovered a second due look.
    static final String ASSESS_NEXT="SELECT l.policy_hash FROM r26_live_model l LEFT JOIN r26_cohort q ON q.genome_key=l.policy_hash"+
            " LEFT JOIN r26_evidence_cursor a ON a.policy_hash=l.policy_hash"+
            " LEFT JOIN "+TURN+" t ON t.phase='ASSESS' AND t.policy=l.policy_hash"+
            " WHERE l.status='ACTIVE' AND (q.genome_key IS NULL OR (q.protocol=? AND q.from_sequence>=1"+
            " AND q.to_sequence=q.from_sequence+69120 AND q.from_sequence<=CAST(? AS INTEGER) AND ("+
            " coalesce(q.checked_sequence,-1)<CAST(? AS INTEGER) OR (q.to_sequence+"+LAST+"*720<=CAST(? AS INTEGER)"+
            " AND (t.turn IS NULL OR t.retry_at<=CAST(? AS INTEGER) OR t.through_ordinal<coalesce(a.through_ordinal,-1))))))"+
            " ORDER BY coalesce(t.turn,0),coalesce(q.checked_sequence,-1),l.policy_hash LIMIT 1";
    static String assessment(SQLiteDatabase db,long next,long now){
        checkRange(next);
        if(!available(db))return null;
        String seq=Long.toString(next);
        try(Cursor c=db.rawQuery(ASSESS_NEXT,new String[]{PROTOCOL,seq,seq,seq,Long.toString(now)})){
            return c.moveToFirst()?c.getString(0):null;
        }
    }
    private static void rotate(SQLiteDatabase db,String phase,String key,long target,long through,String why,long retry){
        if(!db.inTransaction())throw new IllegalStateException("R24_COHORT_TURN_WRITER");
        db.execSQL("INSERT OR REPLACE INTO "+TURN+" SELECT ?,?,coalesce(max(turn),0)+1,?,?,?,? FROM "+
                TURN+" WHERE phase=?",new Object[]{phase,key,target,through,why,retry,phase});
    }
    static void checked(SQLiteDatabase db,String key,long next,String result,long at,long observedThrough){
        RuntimeCoordinatorR26.checkThreadFence(db);
        db.execSQL("UPDATE r26_cohort SET checked_sequence=?,state=? WHERE genome_key=? AND protocol=?"+
                " AND checked_sequence<=? AND EXISTS(SELECT 1 FROM r26_live_model l WHERE l.policy_hash=? AND l.status='ACTIVE')",
                new Object[]{next,result,key,PROTOCOL,next,key});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){
            if(!c.moveToFirst()||c.getInt(0)!=1)return;
        }
        boolean completed=result.startsWith("R24_FINAL_")||result.startsWith("SU2_CERT_ISSUED")
                ||result.startsWith("R24_ALREADY_FINAL:");
        rotate(db,ASSESS,key,next,observedThrough,result,completed?0:at+RETRY);
    }
    static long progress(SQLiteDatabase db,String key){
        try(Cursor c=db.rawQuery("SELECT through_ordinal FROM r26_evidence_cursor WHERE policy_hash=?",
                new String[]{key})){return c.moveToFirst()?c.getLong(0):-1;}
    }
    static void requireHead(SQLiteDatabase db,Head expected){
        try(Cursor c=db.rawQuery("SELECT "+THROUGH+",a.source_chain,a.partial"+ACTIVE+" WHERE"+BOUND+
                " AND q.genome_key=? AND q.from_sequence=? AND q.incumbent=?",
                new String[]{PROTOCOL,expected.key,Long.toString(expected.born),expected.benchmark})){
            if(!c.moveToFirst()||c.getLong(0)!=expected.through
                    ||!expected.chain.equals(c.isNull(1)?"":c.getString(1))
                    ||!java.util.Arrays.equals(expected.partial,c.isNull(2)?null:c.getBlob(2)))
                throw new IllegalStateException("R26_EVIDENCE_FOLD_CAS");
        }
    }
    static void record(SQLiteDatabase db,Head h,long next,long completed,long now,boolean self,boolean peer){
        if(!db.inTransaction())throw new IllegalStateException("R24_COHORT_TURN_WRITER");
        db.execSQL("DELETE FROM "+DEBT+" WHERE policy=?",new Object[]{h.key});
        if(self)waitFor(db,h.key,"SELF",h.key,completed+1,now);
        if(peer)waitFor(db,h.key,"BENCHMARK",h.benchmark,completed+1,now);
        rotate(db,FOLD,h.key,next,completed,self||peer?"PENDING_LABEL":"FOLDED",self||peer?now+RETRY:0);
    }
    private static void waitFor(SQLiteDatabase db,String key,String role,String dependency,long at,long now){
        // Settlement may have committed between the read and the writer.
        db.execSQL("INSERT INTO "+DEBT+" SELECT ?,?,?,?,'PENDING_LABEL',?,? WHERE EXISTS("+
                "SELECT 1 FROM su2_live_decision WHERE genome_key=? AND sequence_ordinal=? AND hit IS NULL)",
                new Object[]{key,role,dependency,at,now,now+RETRY,dependency,at});
    }
}
