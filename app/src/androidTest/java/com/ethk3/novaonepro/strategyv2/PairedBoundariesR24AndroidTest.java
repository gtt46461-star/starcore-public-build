package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PairedCalendarR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.tx;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.LateSegmentR24AndroidTest.target;
import static com.ethk3.novaonepro.strategyv2.PairedFenceR24.*;
import org.junit.runner.RunWith;
import org.junit.Test;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PairedBoundariesR24AndroidTest {
    static PairedSupportR27.Review through(SQLiteDatabase db,ControlRegistryR24.Scope scope,int last)throws Exception{
        int pages=0;
        for(;;){
            var b=PairedSupportR27.prepare(db,scope.id,FIRST+last);
            if(b==null)break;
            assertTrue(++pages<=last/64+2);
            apply(db,b,true);
        }
        var v=PairedSupportR27.read(db,scope.id,FIRST+last);
        if(v.reason!=null){
            System.out.println("source "+last+" "+v.reason+" pages "+pages+" disputed "+value(db,"SELECT count(*) FROM "+ControlRegistryR24.BAD));
            try(var c=db.rawQuery("SELECT s.status,e.n,e.state,e.global_index,e.target_rate,q.blocked_reason FROM r27_live_shadow s JOIN r27_eprocess e ON e.policy_hash=s.policy_hash JOIN r29_qual_cursor q ON q.experiment_id=s.policy_hash",null)){
                while(c.moveToNext())System.out.println("state "+c.getString(0)+" "+c.getInt(1)+" "+c.getString(2)+" "+c.getLong(3)+" "+c.getString(4)+" "+c.getString(5));
            }
        }
        assertNull(v.reason,v.reason);
        return v;
    }
    static void outside(SQLiteDatabase db,String id,int x){
        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,1,2,3,1,'FROZEN',1,5001,1,5002)",
                new Object[]{id,FIRST+x,target(x),1,new byte[80]});
    }
    // Multi-day, three-role, committed raw draw -> freeze/verdict ->
    // qualification -> checkpoint. All data here are deliberately synthetic.
    @Test public void realDatesTwoBlockCutsAndNoLaunderingASevenLossTail()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=historical(db);
            for(int i=0;i<=1459;i++){
                Kind k=i>=719&&i<1439?(i%4==0?Kind.WIN:Kind.LOSS):i>=1454?Kind.LOSS:i==1453?Kind.WIN:Kind.GOOD;
                add(db,scope,i,0,k);
                if(i==249||i==1459){
                    assertEquals(3L*(i==249?250:1210),close(db,i));
                    var v=through(db,scope,i);
                    var e=evidence(v);
                    assertEquals(i+1,e.acts);
                    // Sequence ordinals start at one. V1 uses floorDiv(ordinal,720).
                    assertEquals(i==249?.5:.25,e.worstBlock,0);
                    var gate=CertificateGateR27.evaluate(e);
                    assertFalse(gate.active);
                    assertEquals(i>249,gate.failing.contains("worst720Block>=0.26"));
                    if(i==249){
                        assertFalse(gate.failing.contains("futureActs>=250"));
                        db.beginTransaction();
                        try{
                            outside(db,scope.id,-1);
                            assertEquals("POLICY_SCOPE",PairedSupportR27.read(db,scope.id,FIRST+i).reason);
                        }finally{db.endTransaction();}
                    }else{
                        assertEquals(6,e.maxLosingStreak);
                        assertFalse(gate.failing.contains("losingStreak<=6"));
                    }
                }
            }
            assertEquals("202611211440",target(1439));assertEquals("202611220001",target(1440));
            add(db,scope,1460,0,Kind.LOSS);
            assertEquals(3,close(db,1460));
            var v=through(db,scope,1460);
            assertEquals(7,v.fold.longest());
            assertTrue(CertificateGateR27.evaluate(evidence(v)).failing.contains("losingStreak<=6"));
            assertEquals(22,value(db,"SELECT count(*) FROM "+PAGE));
            outside(db,scope.id,2200);
            assertEquals("POLICY_SCOPE",PairedSupportR27.read(db,scope.id,FIRST+1460).reason);
        }
    }

    @Test public void earlyNegativeCrossingRetiresEvenWhenFinalAverageIsAttractive()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=historical(db);
            for(int i=0;i<1460;i++){
                add(db,scope,i,0,i<720?(i%4==0?Kind.WIN:Kind.LOSS):Kind.GOOD);
                if(i==249)assertEquals(750,close(db,i));
            }
            close(db,1459);
            var st=StoreR27.readEprocess(db,scope.id);
            assertEquals(SequentialQualificationR27.NOT_BETTER,st.state);
            assertEquals(1,value(db,"SELECT count(*) FROM r27_live_shadow WHERE status='RETIRED_TO_ARCHIVE'"));
            assertNull(PairedSupportR27.read(db,scope.id,FIRST+1459).record);
            assertEquals(0,value(db,"SELECT count(*) FROM r27_certificate WHERE status='ACTIVE'"));
        }
    }
}
