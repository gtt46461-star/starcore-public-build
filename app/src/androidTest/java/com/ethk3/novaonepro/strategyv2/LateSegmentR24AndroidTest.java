package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.*;
import static org.junit.Assert.*;

/** D12-6. Controlled clocks and labels, never credited as field trials. */
@RunWith(AndroidJUnit4.class)
public class LateSegmentR24AndroidTest {
    static final String ACTIVE="('ACTIVE','ACTIVE_REPAIR1')";
    static final int CAP=new EvolutionLoopR27.Config().liveCap;
    static String target(int i){return TargetIssueResolver.fromSequenceOrdinalSU1(FIRST+i);}
    static long end(int i){return OPEN+60000L*i;}
    static void save(SQLiteDatabase db,int i){
        RollingFixtureR24.save(db,sample(i,new int[]{1,2,3,4,5,6,7,8,9,10}));
    }
    static long seats(SQLiteDatabase db){return value(db,"SELECT count(*) FROM r27_live_shadow WHERE status IN "+ACTIVE);}
    static void setupLive(SQLiteDatabase db){
        schema(db);
        tx(db,()->QualificationInboxR29.ensureLegacyReceiptGuardsR31(db));
        save(db,-1);
    }
    static String add(SQLiteDatabase db,int freq,int order,int first){
        var t=RegistrationQueueR24AndroidTest.pending(db,false,freq,order,"live prefix"+order);
        String id=t.champion.policyHash;
        long at=end(first)-50000;
        tx(db,()->{
            StoreR27.insertShadow(db,t.champion.spec(),1,"INDEPENDENT_CONFIRMATION:"+t.key,ABI,id,id,()->at);
            assertNotNull(RegistrationProofR24.verify(db,t,ABI,id,RuntimeR27.latestIssue(db),end(first-1),at,true));
            db.execSQL("UPDATE r30_frozen_confirm SET registered_at=?,registration_state='REGISTERED',registration_experiment_id=? WHERE task_key=?",
                    new Object[]{at,id,t.key});
            assertNotNull(RegistrationProofR24.reopen(db,t,ABI));
        });
        return id;
    }
    static void record(SQLiteDatabase db,String id,int i,long delay,String boot)throws Exception{
        long at=end(i)-9000;
        var start=new ResearchWriteQueueR27.Batch();
        var stamp=new FreezeReturnR24.Attempt(start,List.of(new FreezeReturnR24.Key(id,FIRST+i)),
                new FreezeReturnR24.Edge("boot",at-50,50));
        start.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,-1,0)",
                id,FIRST+i,target(i),1,StoreR27.pack(new double[]{.2,.1,.21,.07,.07,.07,.07,.07,.07,.07}),
                1,2,3,1,at,end(i));
        apply(db,start,true);
        for(var batch:stamp.returned(new FreezeReturnR24.Edge(boot,at+delay,100+delay)))apply(db,batch,true);
    }
    static void missed(SQLiteDatabase db,String id,int i){
        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,0,0,0,0,'DEADLINE_MISSED',?,?,-1,0)",
                new Object[]{id,FIRST+i,target(i),1,new byte[80],end(i)-3000,end(i)});
    }
    static QualificationInboxR29.Pass process(SQLiteDatabase db,int last)throws Exception{
        for(var b:LiveShadowsR27.settleOutcomeChunksR31(db,FIRST+last,new long[1],12))apply(db,b,true);
        return QualificationInboxR29.consume(db,(op,b)->{apply(db,b,true);return true;},ACTIVE,FIRST+last);
    }
    static long repair(SQLiteDatabase db)throws Exception{
        return QualificationGapRepairR30R1.step(db,(op,b)->{apply(db,b,true);return true;});
    }
    @Test public void releaseOnlyPermanentMissInFullPoolAndLateDrawStillCloses()throws Exception{
        assertEquals(32,CAP);
        File f=File.createTempFile("sealed-","r29.db");
        String id,waiting;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                setupLive(db);
                id=add(db,32,1,0);
                for(int i=0;i<3;i++){record(db,id,i,50,"boot");save(db,i);}
                assertEquals(3,process(db,2).consumed);
                waiting=add(db,64,2,3);
                missed(db,id,3);record(db,waiting,3,50,"boot");
                record(db,id,4,50,"boot");save(db,4);
                for(int i=0;i<3;i++){
                    var p=process(db,4);
                    assertEquals(0,p.consumed);
                    assertEquals("FROZEN_LATE",p.blocked.get(id));
                    assertEquals("ACT_PENDING_DRAW",p.blocked.get(waiting));
                }
                for(int i=2;i<CAP;i++){
                    String extra=StatsR27.sha256("busy"+i);
                    db.execSQL("INSERT INTO r27_live_shadow SELECT ?,spec_json,temperature,bias,?,status,reason,promoted_at,updated_at,"+
                            "through_ordinal,base_policy,semantic_abi FROM r27_live_shadow WHERE policy_hash=?",new Object[]{extra,i+1,waiting});
                }
                db.execSQL("INSERT INTO r27_certificate VALUES(?,'ACTIVE','{}','legacy',1,9999999999999,'legacy')",new Object[]{id});
                assertEquals(CAP,seats(db));
                repair(db);
                assertEquals(CAP-1,seats(db));
                assertEquals(0,value(db,"SELECT count(*) FROM r27_certificate WHERE status='ACTIVE'"));
                assertEquals(3,value(db,"SELECT count(*) FROM r29_qual_receipt"));
                assertTrue(QualificationInboxR29.blockedForCertificate(db,id));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                for(int n=0;n<2;n++)repair(db);
                assertEquals(CAP-1,seats(db));
                assertEquals(1,value(db,"SELECT count(*) FROM r27_live_frozen WHERE status='DEADLINE_MISSED'"));
                assertEquals(1,value(db,"SELECT global_index FROM r27_eprocess WHERE policy_hash='"+id+"'"));
                save(db,3);
                assertEquals(1,process(db,4).consumed);
                assertEquals(3,ClosedSegmentR24.read(db,id).n);
                assertEquals(1,ClosedSegmentR24.read(db,waiting).n);
                assertEquals(4,value(db,"SELECT count(*) FROM r29_qual_receipt"));
                assertEquals(CAP+1,ClosedSegmentR24.read(db,add(db,16,3,5)).globalIndex);
                assertEquals(CAP,seats(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void uncertainClocksMissingReturnAndMalformedOriginalAreQuarantined()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setupLive(db);
            String a=add(db,32,1,0),b=add(db,64,2,0),c=add(db,16,3,0);
            record(db,a,0,50,"new-boot");
            db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,0,0,0,0,'DEADLINE_MISSED',?,?,-1,0)",
                    new Object[]{b,FIRST,target(1),1,new byte[80],OPEN-2000,OPEN});
            db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,1,2,3,1,'FROZEN',?,?,-1,0)",
                    new Object[]{c,FIRST,target(0),1,new byte[80],OPEN-7500,OPEN});
            save(db,0);
            assertEquals(0,process(db,0).consumed);
            for(int n=0;n<5;n++)assertEquals(0,repair(db));
            assertEquals(3,seats(db));
            assertEquals(3,value(db,"SELECT count(*) FROM r29_gap_review_r24"));
            assertEquals(0,value(db,"SELECT count(*) FROM r29_terminal_gap_r24"));
        }
    }
    @Test public void scheduledAndActualMarginsHaveSeparateSources()throws Exception{
        for(boolean scheduled:new boolean[]{true,false}){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                setupLive(db);
                String a=add(db,32,1,0);
                record(db,a,0,scheduled?4000:50,"boot");
                var d=sample(0,new int[]{1,2,3,4,5,6,7,8,9,10});
                d.openTime=OPEN-(scheduled?0:5500);RollingFixtureR24.save(db,d);
                assertEquals(0,process(db,0).consumed);
                assertEquals(1,repair(db));
                assertEquals(1,value(db,"SELECT count(*) FROM r29_terminal_gap_r24 WHERE cause='"+
                        (scheduled?"SCHEDULED":"ACTUAL")+"_MARGIN_MISSED'"));
                assertEquals(0,value(db,"SELECT n FROM r27_eprocess"));
                assertEquals(0,value(db,"SELECT count(*) FROM r29_qual_receipt"));
                assertEquals(0,seats(db));
            }
        }
    }
    static ResearchWriteQueueR27.Batch planned(SQLiteDatabase db)throws Exception{
        var all=new ArrayList<ResearchWriteQueueR27.Batch>();
        QualificationGapRepairR30R1.step(db,(op,b)->{all.add(b);return true;});
        assertEquals(1,all.size());return all.get(0);
    }
    @Test public void twoConnectionsRecheckPrefixCursorOriginalAndSeatInsideTheWriter()throws Exception{
        File f=File.createTempFile("seal-cas-","r29.db");
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            setupLive(db);
            String id=add(db,32,1,0);missed(db,id,0);save(db,0);
            assertEquals(0,process(db,0).consumed);
            var stale=planned(db);
            try(SQLiteDatabase other=SQLiteDatabase.openOrCreateDatabase(f,null)){
                for(String update:new String[]{"UPDATE r27_live_shadow SET global_index=global_index+1",
                        "UPDATE r29_qual_cursor SET blocked_ordinal=blocked_ordinal+1",
                        "UPDATE r29_qual_cursor SET cas_retries=cas_retries+1",
                        "UPDATE r27_eprocess SET log_e_up=log_e_up+1",
                        "UPDATE r27_live_frozen SET target_issue='bad'",
                        "UPDATE r27_live_frozen SET status='FROZEN'"}){
                    other.beginTransaction();
                    try{other.execSQL(update);assertEquals(update,Integer.valueOf(-1),stale.before.call(other));}
                    finally{other.endTransaction();}
                }
                apply(other,planned(other),false);
                assertEquals(1,seats(db));
                assertEquals(0,value(db,"SELECT count(*) FROM r29_terminal_gap_r24"));
                assertEquals(1,repair(other));
                db.beginTransaction();
                try{assertEquals(Integer.valueOf(-1),stale.before.call(db));}
                finally{db.endTransaction();}
                assertEquals(0,repair(db));
                assertEquals(1,value(db,"SELECT count(*) FROM r29_terminal_gap_r24"));
                assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM r29_terminal_gap_r24"));
                assertThrows(RuntimeException.class,()->db.execSQL("UPDATE r29_terminal_gap_r24 SET ordinal=0"));
                assertThrows(RuntimeException.class,()->db.execSQL("INSERT OR REPLACE INTO r29_terminal_gap_r24 SELECT * FROM r29_terminal_gap_r24"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void legalAbstentionWaitsForTheSameLabelThenContributesExactlyZero()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setupLive(db);
            String id=add(db,32,1,0);
            var b=new ResearchWriteQueueR27.Batch();
            var stamp=new FreezeReturnR24.Attempt(b,List.of(new FreezeReturnR24.Key(id,FIRST)),
                    new FreezeReturnR24.Edge("origin",OPEN-9200,50));
            b.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,0,0,0,0,'ABSTAIN_SET_SUPPORT',?,?,-1,0)",
                    id,FIRST,target(0),1,new byte[80],OPEN-9100,OPEN);
            apply(db,b,true);
            for(var ack:stamp.returned(new FreezeReturnR24.Edge("origin",OPEN-9000,250)))apply(db,ack,true);
            save(db,1);
            assertEquals("NO_ACT_PENDING_DRAW",process(db,1).blocked.get(id));
            assertEquals(0,repair(db));assertEquals(1,seats(db));
            save(db,0);
            var pass=QualificationInboxR29.consume(db,(op,w)->{apply(db,w,true);return true;},ACTIVE,FIRST+1);
            assertEquals("NO_ACT_PENDING_SETTLE",pass.blocked.get(id));
            assertEquals(0,pass.consumed);
            assertEquals(1,process(db,1).consumed);
            assertEquals(1,value(db,"SELECT count(*) FROM r29_qual_receipt WHERE u=0 AND act=0 AND hit=-1"));
            assertEquals(0,value(db,"SELECT acts FROM r27_eprocess"));
        }
    }

    private static void freshDraw(SQLiteDatabase db,int i,long open){
        var d=sample(i,new int[]{1,2,3,4,5,6,7,8,9,10});
        d.openTime=open;d.fetchTime=open+10;RollingFixtureR24.save(db,d);
    }
    static void register(SQLiteDatabase db,FrozenConfirmationR30.Task t)throws Exception{
        ChampionPairR24AndroidTest.execute(db,"CONFIRMED_FUTURE_REGISTRATION",
                FrozenConfirmationStoreR30.register(t,ABI,CAP));
    }
    static FrozenConfirmationR30.Task successor(SQLiteDatabase db,int generation,long at,long block){
        return RegistrationQueueR24AndroidTest.packetAt(db,false,32,generation,"independent"+generation,at,block);
    }
    @Test public void secondAndThirdSegmentsRequireFreshIndependentResultsAndRecheckParentWhenSelected()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setupLive(db);
            String original=add(db,32,1,0);
            missed(db,original,0);freshDraw(db,0,System.currentTimeMillis()-2000);
            assertEquals(0,process(db,0).consumed);
            assertEquals(1,repair(db));
            long at=value(db,"SELECT sealed_at FROM r29_terminal_gap_r24");
            Thread.sleep(5); // new confirmation after the durable disposition
            register(db,successor(db,2,at,5));
            register(db,successor(db,3,at+1,4));
            assertEquals(1,value(db,"SELECT count(*) FROM r30_frozen_confirm WHERE registration_state='BLOCKED_BEFORE_SEALED_SEGMENT'"));
            assertEquals(1,value(db,"SELECT count(*) FROM r30_frozen_confirm WHERE registration_state='BLOCKED_SEAL_OR_HOLDOUT_UNPROVEN'"));
            var next=successor(db,4,at+1,5);
            register(db,next);register(db,next);
            String id=SuccessorR24.child(next);
            assertEquals(1,seats(db));assertEquals(2,ClosedSegmentR24.read(db,id).globalIndex);
            assertEquals(FIRST+1,ClosedSegmentR24.read(db,id).first);
            assertEquals(0,ClosedSegmentR24.read(db,id).n);
            var binding=MainlineModelBindingR31.capture(db,id,next.champion.spec(),1,ABI,null);
            assertEquals("BOUND",binding.get("state"));
            assertEquals(original,binding.get("sealedParent"));
            assertEquals(LateSegmentR24.SEALED,binding.get("sealedStatus"));
            assertTrue(MainlineModelBindingR31.stillCommitted(db,binding));
            for(String sql:new String[]{"UPDATE r27_live_shadow SET reason='other' WHERE global_index=1",
                    "UPDATE r27_live_shadow SET status='ACTIVE' WHERE global_index=1",
                    "UPDATE r29_qual_cursor SET blocked_ordinal=blocked_ordinal+1",
                    "UPDATE r30_frozen_confirm SET result_json='{}' WHERE registration_experiment_id='"+id+"'" }){
                db.beginTransaction();
                try{db.execSQL(sql);assertFalse(sql,MainlineModelBindingR31.stillCommitted(db,binding));}
                finally{db.endTransaction();}
            }
            // Deliberately earlier than scheduled, inside the real five-second margin.
            long reg=ClosedSegmentR24.read(db,id).registered;
            var b=new ResearchWriteQueueR27.Batch();
            var stamp=new FreezeReturnR24.Attempt(b,List.of(new FreezeReturnR24.Key(id,FIRST+1)),
                    new FreezeReturnR24.Edge("clock",reg+1,50));
            double[] raw={.2,.1,.21,.07,.07,.07,.07,.07,.07,.07};
            b.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,-1,0)",
                    id,FIRST+1,target(1),1,StoreR27.pack(raw),1,2,3,1,reg+2,RuntimeR27.latestOpen(db)+60_000L);
            apply(db,b,true);
            for(var ack:stamp.returned(new FreezeReturnR24.Edge("clock",reg+3,52)))apply(db,ack,true);
            freshDraw(db,1,reg+4);Thread.sleep(20);
            assertEquals(0,process(db,1).consumed);
            assertEquals(1,repair(db));
            assertFalse(MainlineModelBindingR31.stillCommitted(db,binding));
            long second=value(db,"SELECT sealed_at FROM r29_terminal_gap_r24 WHERE global_index=2");
            Thread.sleep(5);
            var third=successor(db,5,second+1,6);
            register(db,third);register(db,third);
            String latest=SuccessorR24.child(third);
            assertEquals(1,seats(db));assertEquals(3,ClosedSegmentR24.read(db,latest).globalIndex);
            assertEquals(2,value(db,"SELECT count(*) FROM r29_successor_r24"));
            assertEquals(3,value(db,"SELECT count(*) FROM r27_eprocess WHERE n=0 AND acts=0 AND hits=0"));
            assertEquals(3,value(db,"SELECT count(DISTINCT alpha) FROM r27_eprocess"));
            var identity=MainlineModelBindingR31.capture(db,latest,third.champion.spec(),1,ABI,null);
            assertEquals(id,identity.get("sealedParent"));
            assertTrue(MainlineModelBindingR31.stillCommitted(db,identity));
            assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM r29_successor_r24"));
            assertThrows(RuntimeException.class,()->db.execSQL("UPDATE r29_successor_r24 SET parent='old'"));
        }
    }
}
