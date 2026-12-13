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
public class OpportunityR24AndroidTest {
    static LiveShadowsR27.Shadow add(SQLiteDatabase db,String status,String name,int index){
        var s=new LiveShadowsR27.Shadow();s.id=StatsR27.sha256(name);s.status=status;
        db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"+
                " VALUES(?,'{}',1.0,?,?,?,'fixture',?,?)",new Object[]{s.id,new byte[80],index,status,AT-100000,AT-100000});
        if(index>0)db.execSQL("INSERT INTO r29_qual_calendar VALUES(?,?,?,'REGISTERED_BEFORE_FUTURE')",
                new Object[]{s.id,ORD,AT-100000});
        return s;
    }
    static ResearchWriteQueueR27.Batch registration(List<LiveShadowsR27.Shadow> members){
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        OpportunityR24.register(batch,members,ORD,ISSUE,AT-9000);
        return batch;
    }
    static void stage(SQLiteDatabase db,List<LiveShadowsR27.Shadow> members,boolean late,boolean hold)throws Exception{
        var batch=new ResearchWriteQueueR27.Batch();List<FreezeReturnR24.Key> ids=new ArrayList<>();
        double[] p={.1,.2,.05,.05,.05,.05,.35,.05,.05,.05};
        for(var s:members){
            ids.add(new FreezeReturnR24.Key(s.id,ORD));
            boolean valid=!hold&&!late;
            batch.add("INSERT INTO r27_live_frozen VALUES(?,?,?,1,?,?,?,?,?,?,?,?,-1,0)",s.id,ORD,ISSUE,
                    valid?StoreR27.pack(p):new byte[80],valid?1:0,valid?2:0,valid?7:0,valid?1:0,
                    late?"DEADLINE_MISSED":hold?"ABSTAIN_SET_SUPPORT":"FROZEN",late?AT:AT-8000,AT);
        }
        OpportunityR24.register(batch,members,ORD,ISSUE,AT-9000);
        FreezeReturnR24.Attempt proof=late?null:new FreezeReturnR24.Attempt(batch,ids,
                new FreezeReturnR24.Edge("boot",AT-8100,1000));
        apply(db,batch,true);
        if(proof!=null)for(var stamp:proof.returned(new FreezeReturnR24.Edge("boot",AT-7900,1200)))
            apply(db,stamp,true);
    }
    static void finish(SQLiteDatabase db)throws Exception{
        for(var batch:settle(db))apply(db,batch,true);
    }
    static void counts(SQLiteDatabase db,String role,long... expected){
        try(Cursor c=db.rawQuery("SELECT n_sched,n_frozen,n_act,n_settled,deadline_missed,targets FROM ("+
                ReportDataR27.query("OPPORTUNITY")+") WHERE role=?",new String[]{role})){
            assertTrue(role,c.moveToFirst());for(int i=0;i<expected.length;i++)assertEquals(role+" "+i,expected[i],c.getLong(i));
            assertFalse(c.moveToNext());
        }
        if(role.equals(OpportunityR24.LIVE)){
            try(Cursor c=db.rawQuery("SELECT scheduled,frozen,acted,settled,deadline_missed FROM r27_opportunity",null)){
                assertTrue(c.moveToFirst());for(int i=0;i<5;i++)assertEquals("summary "+i,expected[i],c.getLong(i));
                assertFalse(c.moveToNext());
            }
        }
        assertEquals(0,value(db,"SELECT count(*) FROM ("+OpportunityR24.DETAILS+")"+
                " WHERE settled>frozen OR acted>frozen OR frozen>1 OR settled<0 OR missed+frozen>1"));
    }
    @Test public void lateThirdMemberNeverReplacesEarlierTwoAndWorkerReplayIsIdempotent()throws Exception{
        java.io.File file=java.io.File.createTempFile("opportunity-","test.db");
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db,true);
                var a=add(db,"ACTIVE","a",2);var b=add(db,"ACTIVE_REPAIR1","b",3);
                var late=add(db,"ACTIVE","c",4);
                var workerA=registration(Arrays.asList(a,b));var workerB=registration(Collections.singletonList(a));
                apply(db,workerB,true);apply(db,workerA,true);
                stage(db,Arrays.asList(a,b),false,false);
                counts(db,"LIVE_SHADOW",2,2,2,0,0,1);
                draw(db,0);finish(db);counts(db,"LIVE_SHADOW",2,2,2,2,0,1);
                stage(db,Collections.singletonList(late),true,false);
                finish(db);apply(db,workerA,true);apply(db,workerB,true);
                counts(db,"LIVE_SHADOW",3,2,2,2,1,1);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                finish(db);counts(db,"LIVE_SHADOW",3,2,2,2,1,1);
                assertEquals(3,value(db,"SELECT count(*) FROM r29_opportunity_member_r24"));
            }
        }finally{file.delete();}
    }
    @Test public void observersAndBothControlGroupsRetainDistinctRolesAcrossRosterChanges()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);
            var a=add(db,"ACTIVE","a",2);
            var one=add(db,"OBSERVE","observer1",0);
            var two=add(db,"OBSERVE_REPAIR1","observer2",0);
            var i00=add(db,"CONTROL_I00","fixed",3);
            var nul=add(db,"CONTROL_NULL","shuffled",4);
            stage(db,Arrays.asList(a,one,two,i00),false,false);
            stage(db,Collections.singletonList(nul),false,true);
            db.execSQL("UPDATE r27_live_shadow SET status='RETIRED_TO_ARCHIVE'");
            counts(db,"OBSERVER",2,2,2,0,0,1);
            draw(db,0);finish(db);finish(db);
            counts(db,"LIVE_SHADOW",1,1,1,1,0,1);
            counts(db,"OBSERVER",2,2,2,2,0,1);
            counts(db,"CONTROL_I00",1,1,1,1,0,1);
            counts(db,"CONTROL_NULL",1,1,0,1,0,1);
        }
    }
    @Test public void aggregateOnlyLegacyRowIsUnknownAndCannotBeReassigned()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);
            db.execSQL("INSERT INTO r27_opportunity VALUES(?,?,5,5,3,5,0,1)",new Object[]{ORD,ISSUE});
            counts(db,"LEGACY_UNKNOWN",5,5,3,5,0,1);
            var a=add(db,"ACTIVE","a",2);stage(db,Collections.singletonList(a),false,false);
            draw(db,0);finish(db);counts(db,"LEGACY_UNKNOWN",5,5,3,5,0,1);
            assertEquals(1,value(db,"SELECT count(*) FROM r29_opportunity_unknown_r24"));
        }
    }
}
