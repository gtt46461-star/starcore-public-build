package com.ethk3.novaonepro.strategyv2;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class DecisionGapR24AndroidTest {
    static long n(SQLiteDatabase db,String sql) {
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    static void save(SQLiteDatabase db,List<DecisionGapR24.Gap> gaps,boolean rollback){
        db.beginTransaction();
        try{DecisionGapR24.flush(db,gaps);if(!rollback)db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    @Test public void unconfirmedWritesCollectionErrorsRollbackLostAcknowledgementAndOutOfOrderFlush(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL(DecisionGapR24.DDL);
            String r="SELECT "+DecisionGapR24.totalSql(DecisionGapR24.READ);
            String w="SELECT "+DecisionGapR24.totalSql(DecisionGapR24.WRITE);
            DecisionGapR24.missed(db,"T1","V51_B12",DecisionGapR24.READ,new IllegalStateException());
            var one=DecisionGapR24.pending(db);
            save(db,one,true);assertEquals(0,n(db,r));
            save(db,one,false);save(db,one,false);assertEquals(1,n(db,r));
            DecisionGapR24.missed(db,"T2","V51_B12",DecisionGapR24.WRITE,new IllegalStateException());
            DecisionGapR24.missed(db,"T3","V51_B12",DecisionGapR24.READ,new IllegalStateException());
            var two=DecisionGapR24.pending(db);
            DecisionGapR24.acknowledged(db,one);
            assertEquals(2,DecisionGapR24.pending(db).size());
            save(db,two,false);save(db,one,false);DecisionGapR24.acknowledged(db,two);
            assertTrue(DecisionGapR24.pending(db).isEmpty());assertEquals(2,n(db,r));assertEquals(1,n(db,w));
            DecisionGapR24.missed(db,"T4","V51_B12",DecisionGapR24.READ,new IllegalArgumentException());
            save(db,DecisionGapR24.pending(db),false);assertEquals(3,n(db,r));
        }
    }
    static DecisionChainR30.Facts all(boolean consent){
        var facts=new DecisionChainR30.Facts();
        facts.actRuleFired=facts.freezeComplete=facts.dataHealthy=facts.modelAvailable=facts.onePerIssue=
                facts.certificateActive=facts.selectorConfirmed=facts.stakeFixed=true;
        facts.userRealEnabled=consent;return facts;
    }
    @Test public void sameOwnerRowsSurviveRepeatedReadbackBothDirectionsAndLegacyRows()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            for(String sql:DecisionExplanationStoreR30.DDL)db.execSQL(sql);
            String[] lanes={"R31_R27","SU1","SU2","R958","LEGACY_OR_UNKNOWN"};
            db.beginTransaction();
            try{
                int i=0;
                for(String lane:lanes)for(boolean original:new boolean[]{true,false}){
                    var sources=new LinkedHashMap<String,Object>();
                    if(!lane.equals("LEGACY_OR_UNKNOWN"))sources.put("protocolR24",lane);
                    var o=DecisionExplanationStoreR30.observe("20261121010"+(i++),"V51_B12","identity",original,
                            original?"NONE":"BLOCK",all(!original),sources,111);
                    DecisionExplanationStoreR30.persistWithin(db,o);
                    DecisionExplanationStoreR30.persistWithin(db,o);
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            var report=DecisionExplanationStoreR30.report(db);
            assertEquals(10L,report.get("decisions"));assertEquals(10L,report.get("mismatches"));
            assertEquals(5L,report.get("originalMorePermissive"));assertEquals(5L,report.get("originalStricter"));
            var totals=(Map<?,?>)((Map<?,?>)report.get("explanationCoverageR24")).get("protocolDirection");
            for(String lane:lanes){
                assertEquals(1L,totals.get(lane+".ORIGINAL_MORE_PERMISSIVE"));
                assertEquals(1L,totals.get(lane+".ORIGINAL_STRICTER"));
            }
            try(Cursor c=db.rawQuery("SELECT "+DecisionGapR24.byRoute(),null)){
                assertTrue(c.moveToFirst());assertEquals(totals,DecisionGapR24.unpack(c.getString(0)));
            }
        }
    }
}
