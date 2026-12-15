package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public class Su2OriginalR24AndroidTest {
    static final String K=StatsR27.sha256("raw probability ABI test");
    static final long SEQ=4512L,START=8000L,DEADLINE=68000L;
    static final int[] DRAW={1,2,3,4,5,6,7,8,9,10};
    static void schema(SQLiteDatabase db){
        tx(db,()->Su2OriginalR24.ensure(db));
        for(String s:StrategySchemaSU2.DDL)if(s.contains("su2_live_decision"))db.execSQL(s);
        for(String s:RuntimeSchemaR26.DDL)if(s.contains("r26_frozen")||s.contains("r26_incumbent_frozen"))db.execSQL(s);
    }
    static ModelLiveSU2.Decision action(double p){
        return new ModelLiveSU2.Decision(10L,1,7,true,.5,p);
    }
    static int state(SQLiteDatabase db,String key,long seq)throws Exception{
        var row=EvidenceAccumulatorR26.rows(db,key,seq,seq+1).get(seq);
        return row==null?0:row.state;
    }
    @Test public void validLookingOrphanMaySettleButDoesNotEnterQualification()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            tx(db,()->{
                ModelStoreSU2.insertDecision(db,K,SEQ,action(.35),START,DEADLINE);
                assertEquals(0,ModelStoreSU2.settle(db,SEQ,DRAW,DEADLINE-1));
                assertEquals(1,ModelStoreSU2.settle(db,SEQ,DRAW,DEADLINE));
                assertEquals(0,ModelStoreSU2.settle(db,SEQ,DRAW,DEADLINE+1));
            });
            assertEquals(1,value(db,"SELECT hit FROM su2_live_decision"));
            assertEquals(0,state(db,K,SEQ));
        }
    }

    static final String CHECK=HashingSU1.text("SYNTHETIC_CHECKPOINT"),MODEL=HashingSU1.text("SYNTHETIC_STATE"),
            SOURCE=HashingSU1.text("SYNTHETIC_SOURCE");
    static byte[] uniform()throws Exception{
        float[][] p=new float[10][10];for(float[] row:p)Arrays.fill(row,.1f);
        return ForecastSnapshotR26.encodeTable(p);
    }
    static Su2OriginalR24.Prediction input(long seq,ModelLiveSU2.Decision d,byte[] bytes){
        return new Su2OriginalR24.Prediction(Su2OriginalR24.LIVE,K,seq,seq-1,CHECK,MODEL,SOURCE,1,DEADLINE,d,bytes);
    }
    public static void bindControlled(SQLiteDatabase db,String key,long seq,long at,long deadline,long generation,byte[] bytes){
        var p=new Su2OriginalR24.Prediction(Su2OriginalR24.LIVE,key,seq,seq-1,CHECK,MODEL,SOURCE,generation,deadline,action(.4),bytes);
        assertEquals(1,Su2OriginalR24.commit(db,p,at));
    }
    static CertificateSU2.Authority authority(String seal){
        return new CertificateSU2.Authority(HashingSU1.text(seal),K,MODEL,1.0,0.0,START-100,DEADLINE+991);
    }
    @Test public void bothOriginalsRollbackRepeatAndMissingOrAbstainingLabelOnlyOnce()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            var a=input(SEQ,action(.35),uniform());var absent=input(SEQ+1,action(Double.NaN),uniform());
            var hold=input(SEQ+2,new ModelLiveSU2.Decision(10,1,7,false,Double.NaN,Double.NaN),uniform());
            db.beginTransaction();
            try{assertEquals(1,Su2OriginalR24.commit(db,a,START));}finally{db.endTransaction();}
            assertNull(Su2OriginalR24.read(db,K,SEQ));
            assertEquals(0,value(db,"SELECT count(*) FROM r26_frozen"));
            tx(db,()->{
                assertEquals(1,Su2OriginalR24.commit(db,a,START));
                assertEquals(0,Su2OriginalR24.commit(db,a,START+50));
                assertEquals(0,Su2OriginalR24.commit(db,absent,START));
                assertEquals(1,Su2OriginalR24.commit(db,hold,START));
            });
            for(int i=0;i<3;i++)assertEquals(1,state(db,K,SEQ+i));
            assertEquals(0,value(db,"SELECT count(*) FROM r26_su2_conflict_r24"));
            assertEquals(3,value(db,"SELECT count(*) FROM r26_su2_original_r24"));
            assertEquals(3,value(db,"SELECT count(*) FROM r26_frozen WHERE frozen_at="+START));
            var missing=Su2OriginalR24.read(db,K,SEQ+1);
            assertEquals("MISSING_ACT_PROBABILITY",missing.reason);
            assertFalse(missing.live(START+100,1));assertNull(missing.calibration(authority("first")));
            tx(db,()->{for(int i=0;i<3;i++){
                assertEquals(0,ModelStoreSU2.settle(db,SEQ+i,DRAW,DEADLINE-1));
                assertEquals(1,ModelStoreSU2.settle(db,SEQ+i,DRAW,DEADLINE));
                assertEquals(0,ModelStoreSU2.settle(db,SEQ+i,DRAW,DEADLINE+1));
            }});
            assertEquals(3,state(db,K,SEQ));assertEquals(0,state(db,K,SEQ+1));assertEquals(2,state(db,K,SEQ+2));
            assertEquals(3,value(db,"SELECT sum(hit) FROM su2_live_decision"));
        }
    }

    @Test public void sameDisplayDoesNotAuthorizeADifferentRawOrVersion()throws Exception{
        java.io.File file=java.io.File.createTempFile("su2-r24-",".db");
        try{
            double p=.351,p2=.35101;assertEquals(EvidenceBlockR26.bin(p),EvidenceBlockR26.bin(p2));
            var a=authority("A");var p1=input(SEQ,action(p),uniform());var changed=input(SEQ,action(p2),uniform());
            String proof;double display;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                schema(db);tx(db,()->assertEquals(1,Su2OriginalR24.commit(db,p1,START)));
                var before=Su2OriginalR24.read(db,K,SEQ);
                assertTrue(before.live(START+10,1));assertFalse(before.live(START+10,2));
                assertFalse(before.live(DEADLINE,1));assertFalse(before.live(START-1,1));
                proof=before.calibration(a);assertNotNull(proof);display=before.display(a);
                assertEquals(new SelectiveCalibrationSU2.Platt(a.a,a.b).apply(EvidenceBlockR26.quantized(p2)),display,0);
                assertTrue(before.matches(a,proof,display,1,7));
                assertFalse(before.matches(authority("A2"),proof,display,1,7));
                assertFalse(before.matches(a,proof,display,2,7));assertFalse(before.matches(a,proof,display,1,11));
                assertFalse(before.matches(a,proof,Math.nextUp(display),1,7));
                assertFalse(before.matches(new CertificateSU2.Authority(a.certificate,K,MODEL,a.a,a.b,START+1,a.expires),
                        proof,display,1,7));
                assertTrue(Su2OriginalR24.replay(before,action(p),CHECK,MODEL,SEQ-1));
                assertFalse(Su2OriginalR24.replay(before,action(p2),CHECK,MODEL,SEQ-1));
                assertFalse(Su2OriginalR24.replay(before,action(p),MODEL,CHECK,SEQ-1));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var reopened=Su2OriginalR24.read(db,K,SEQ);
                assertTrue(reopened.matches(a,proof,display,1,7));
                assertNotEquals(reopened.commitment,changed.seal(START));
                tx(db,()->{
                    assertEquals(0,Su2OriginalR24.commit(db,changed,START+1));
                    assertEquals(0,Su2OriginalR24.commit(db,p1,START+2));
                });
                var rejected=Su2OriginalR24.read(db,K,SEQ);
                assertEquals(1,value(db,"SELECT count(*) FROM r26_su2_conflict_r24"));
                assertEquals("ORIGINAL_CONFLICT",rejected.reason);
                assertFalse(rejected.matches(a,proof,display,1,7));assertEquals(p,rejected.prediction.action.phat,0);
                assertEquals(reopened.commitment,rejected.commitment);
            }
        }finally{file.delete();}
    }
    @Test public void nonFiniteOutOfBoundsAndMoreThanThreeNumbersNeverGrant()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);long seq=SEQ;
            for(double bad:new double[]{Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,-.01,1.01}){
                var x=input(seq++,action(bad),uniform());
                tx(db,()->assertEquals(0,Su2OriginalR24.commit(db,x,START)));
                assertNull(Su2OriginalR24.read(db,K,x.target));
            }
            assertEquals(4,value(db,"SELECT count(*) FROM r26_su2_conflict_r24"));
            assertEquals(0,value(db,"SELECT count(*) FROM su2_live_decision"));
            var four=new ModelLiveSU2.Decision(1,1,15,true,0,.45);
            assertThrows(RuntimeException.class,()->tx(db,()->ModelStoreSU2.insertDecision(db,K,SEQ,four,START,DEADLINE)));
            for(double boundary:new double[]{0,1}){
                var p=input(seq++,action(boundary),uniform());
                tx(db,()->assertEquals(1,Su2OriginalR24.commit(db,p,START)));
                var fact=Su2OriginalR24.read(db,K,p.target);
                assertNotNull(fact.calibration(authority("ok")));
                assertNull(fact.calibration(new CertificateSU2.Authority("bad",K,MODEL,Double.NaN,0,1,DEADLINE)));
                assertNull(fact.calibration(new CertificateSU2.Authority("one",K,MODEL,0,900,1,DEADLINE)));
            }
        }
    }

    @Test public void eitherMissingOriginalAndSurfaceSubstitutionFailClosedWithoutRepair()throws Exception{
        for(int mode=0;mode<5;mode++){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                schema(db);var p=input(SEQ,action(.35),uniform());
                tx(db,()->assertEquals(1,Su2OriginalR24.commit(db,p,START)));
                var first=Su2OriginalR24.read(db,K,SEQ);assertTrue(first.live(START,1));
                if(mode==0)db.execSQL("DELETE FROM su2_live_decision");
                else if(mode==1)db.execSQL("DELETE FROM r26_frozen");
                else if(mode==2)db.execSQL("DELETE FROM r26_su2_original_r24");
                else if(mode==3){
                    db.execSQL("DELETE FROM r26_frozen");
                    float[][] p2=new float[10][10];for(int i=0;i<10;i++)p2[i][i]=1;
                    db.execSQL("INSERT INTO r26_frozen VALUES(?,?,?,?,?,?,?,?,?,?)",
                            new Object[]{K,SEQ,SEQ-1,CHECK,MODEL,SOURCE,1,START,DEADLINE,ForecastSnapshotR26.encodeTable(p2)});
                }else{
                    db.execSQL("DELETE FROM su2_live_decision");
                    tx(db,()->ModelStoreSU2.insertDecision(db,K,SEQ,action(.35),START+1,DEADLINE));
                }
                var remaining=Su2OriginalR24.read(db,K,SEQ);
                assertTrue(remaining==null||remaining.reason!=null);
                tx(db,()->assertEquals(0,Su2OriginalR24.commit(db,p,START+1)));
                assertEquals(1,value(db,"SELECT count(*) FROM r26_su2_conflict_r24"));
                assertEquals(mode==0?0:1,value(db,"SELECT count(*) FROM su2_live_decision"));
                assertEquals(mode==1?0:1,value(db,"SELECT count(*) FROM r26_frozen"));
                assertEquals(mode==2?0:1,value(db,"SELECT count(*) FROM r26_su2_original_r24"));
            }
        }
    }
    @Test public void preferenceModelsKeepTheirRowsAndCannotMasqueradeAsPermutationMarginals()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);float[][] rows=new float[10][10];
            for(float[] r:rows){r[0]=.7f;r[1]=.2f;r[2]=.1f;}
            byte[] bytes=LegacyPreferenceTableR26.encode(rows);
            var live=input(SEQ,action(.5),bytes);
            var legacy=new Su2OriginalR24.Prediction(Su2OriginalR24.LEGACY,K,SEQ+1,SEQ,CHECK,MODEL,SOURCE,
                    1,DEADLINE,action(.5),bytes);
            var xi=new Su2OriginalR24.Prediction(Su2OriginalR24.INCUMBENT,IncumbentLoopSU2.KEY,SEQ,SEQ-1,
                    com.ethk3.novaonepro.ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256,LiveStateR26.hash(bytes),
                    SOURCE,1,DEADLINE,action(.5),bytes);
            tx(db,()->{
                assertEquals(0,Su2OriginalR24.commit(db,live,START));
                assertEquals(1,Su2OriginalR24.commit(db,legacy,START));
                assertEquals(1,Su2OriginalR24.commit(db,xi,START));
                assertEquals(0,Su2OriginalR24.commit(db,xi,START+20));
            });
            for(var x:List.of(legacy,xi)){
                var fact=Su2OriginalR24.read(db,x.policy,x.target);
                assertNull(fact.reason);assertTrue(fact.live(START,1));
                assertArrayEquals(rows[4],fact.table[4],0f);
                assertEquals(x.seal(START),fact.commitment);
            }
        }
    }

    /** Committed engineering ACT and its released calibration. Never a live order. */
    public static java.util.Map<String,Object> archivedAct(SQLiteDatabase db,CertificateSU2.Authority a,
                String target,long at,long deadline)throws Exception{
        schema(db);
        long seq=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(target);
        byte[] original=uniform();
        tx(db,()->bindControlled(db,a.genome,seq,at,deadline,1,original));
        var fact=Su2OriginalR24.read(db,a.genome,seq);assertNotNull(fact);
        java.util.Map<String,Object> out=new java.util.TreeMap<>();
        out.put("forecast",LeagueOriginR24.freeze(db,a.genome,target,fact.commitment));
        out.put("calibration",fact.calibration(a));out.put("probability",Double.toHexString(fact.display(a)));
        out.put("original",fact.commitment);
        return out;
    }
}
