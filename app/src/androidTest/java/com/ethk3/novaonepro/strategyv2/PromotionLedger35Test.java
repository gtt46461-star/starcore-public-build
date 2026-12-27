package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.RollingFixtureR24;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.tx;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.ExpertOriginR24AndroidTest.base;

public final class PromotionLedger35Test {
    static void prepare(SQLiteDatabase db){
        schema(db);
        RollingFixtureR24.save(db,sample(-1,new int[]{1,2,3,4,5,6,7,8,9,10}));
    }
    static void add(SQLiteDatabase db,PolicySpecR27 p,double t,String abi,String id){
        tx(db,()->StoreR27.insertShadow(db,p,t,"CONTROLLED_EXPERIMENT",abi,id,p.policyHash(),()->OPEN-50000));
    }
    static void reject(String reason,Runnable op) {
        try{op.run();fail("silently accepted "+reason);}
        catch(IllegalStateException e){assertTrue(e.toString(),e.getMessage().contains(reason));}
    }
    @Test public void idempotenceRequiresTheSameFrozenExperiment(){
        try(var db=SQLiteDatabase.create(null)){
            prepare(db);var p=base(2);String id=p.policyHash();
            add(db,p,1,ABI,id);
            tx(db,()->db.execSQL("UPDATE r27_eprocess SET n=18,acts=15,hits=5 WHERE policy_hash=?",new Object[]{id}));
            add(db,p,1,ABI,id);
            reject("IDENTITY",()->add(db,p,.95,ABI,id));
            reject("IDENTITY",()->add(db,base(3),1,ABI,id));
            reject("IDENTITY",()->add(db,p,1,StatsR27.sha256("new engine"),id));
            assertEquals(18,StoreR27.readEprocess(db,id).n);
            assertEquals(1,value(db,"SELECT count(*) FROM r29_qual_calendar"));
        }
    }
    @Test public void orphanedWinningProcessCannotBeAdoptedByNewModel(){
        try(var db=SQLiteDatabase.create(null)){
            prepare(db);var p=base(2);String id=p.policyHash();
            db.execSQL("INSERT INTO r27_eprocess(policy_hash,global_index,alpha,log_e_up,log_e_down,n,acts,hits,sum_u,sum_u2,last_ordinal,state,target_rate,updated_at) VALUES(?,4,?,10,0,720,720,340,124,326,?, ?,1,?)",
                    new Object[]{id,SequentialQualificationR27.alpha(4),FIRST-1,SequentialQualificationR27.QUALIFIED,OPEN-60000});
            reject("OCCUPIED",()->add(db,p,1,ABI,id));
            assertEquals(0,value(db,"SELECT count(*) FROM r27_live_shadow"));
            assertEquals(0,value(db,"SELECT count(*) FROM r29_qual_calendar"));
            assertEquals(720,StoreR27.readEprocess(db,id).n);
        }
    }
    @Test public void calendarAndExperimentNumbersAreNeverReusedAfterLostRuntimeRows()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            var p=base(2);String id=p.policyHash();
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                prepare(db);add(db,p,1,ABI,id);
                assertEquals(1,StoreR27.readEprocess(db,id).globalIndex);
                tx(db,()->{
                    db.execSQL("DELETE FROM r27_live_shadow");
                    db.execSQL("DELETE FROM r27_eprocess");
                    db.execSQL("DELETE FROM r29_qual_calendar");
                });
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertTrue(RegistrationProofR24.occupied(db,id));
                var other=base(3);add(db,other,1,ABI,other.policyHash());
                assertEquals(2,StoreR27.readEprocess(db,other.policyHash()).globalIndex);
                reject("OCCUPIED",()->add(db,p,1,ABI,id));
                assertEquals(1,value(db,"SELECT count(*) FROM r27_live_shadow"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
