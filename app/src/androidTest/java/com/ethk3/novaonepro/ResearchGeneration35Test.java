package com.ethk3.novaonepro;

import android.content.Context;
import android.content.ContextWrapper;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.IdentityBatch35AndroidTest.count;
import static com.ethk3.novaonepro.FetchGeneration35Test.*;

public final class ResearchGeneration35Test {
    // Retain the actual Android message callbacks instead of asking the scheduler to
    // reproduce a narrow stop/claim handoff race by wall time.
    private static final class Paused extends Handler {
        final ArrayDeque<Runnable> work=new ArrayDeque<>();
        boolean reject;
        Paused(){super(Looper.getMainLooper());}
        @Override public boolean sendMessageAtTime(Message next,long when){
            if (reject) return false;
            work.add(next.getCallback());return true;
        }
        Runnable take(){assertFalse(work.isEmpty());return work.removeFirst();}
    }

    private static Runnable claimed(AutoFetchService s,String name)throws Exception{
        Object ticket=get(s,name),item=get(ticket,"pending");
        assertNotNull(name,item);
        assertEquals(Boolean.TRUE,method(ticket,"claim",item.getClass()).invoke(ticket,item));
        return (Runnable)get(item,"work");
    }

    private static void exercise(DbStore db)throws Exception {
        var service=new AutoFetchService();
        var attach=ContextWrapper.class.getDeclaredMethod("attachBaseContext",Context.class);
        attach.setAccessible(true);attach.invoke(service,db.contextForR26());
        set(service,"store",db);
        set(service,"researchEvolutionR811",new AutonomousResearchEvolutionEngine());
        var research=new Paused();var watchdog=new Paused();var settlement=new Paused();
        set(service,"researchHandlerR908",research);
        set(service,"settlementRecoveryHandlerR908",settlement);
        set(service,"analysisWatchdogHandler",watchdog);
        Method reset=method(service,"resetServiceLoopsR341",long.class);
        Method submit=method(service,"postAutonomousResearchTickR908",String.class);
        reset.invoke(service,91L);
        set(service,"running",true);
        method(service,"ensureR908BackgroundLoops").invoke(service);
        method(service,"scheduleAnalysisWatchdogR341",long.class).invoke(service,1L);
        Runnable oldWatch=claimed(service,"watchdogTicketR341");
        Runnable oldSelf=claimed(service,"researchTicketR341");
        Runnable oldSettlement=claimed(service,"settlementTicketR341");
        Runnable continuation=(Runnable)get(service,"researchContinuationR70");
        research.take();settlement.take();watchdog.take();
        submit.invoke(service,"GENERATION_A");
        Runnable priorTask=research.take();

        set(service,"running",false);set(service,"userRequestedStopV5",true);
        reset.invoke(service,92L);
        ((AtomicBoolean)get(service,"researchTickPostedR908")).set(false);
        set(service,"userRequestedStopV5",false);
        reset.invoke(service,93L);
        set(service,"running",true);
        db.setStates(java.util.Map.of("r908_research_tick_at","778","r908_research_tick_cost_ms","18",
                "r75_research_callback_turn","2","r908_settlement_loop_at","140"));
        oldWatch.run();
        oldSelf.run();
        continuation.run();
        oldSettlement.run();
        boolean posted=!research.work.isEmpty()||!watchdog.work.isEmpty()||!settlement.work.isEmpty();
        var flag=(AtomicBoolean)get(service,"researchTickPostedR908");
        if(!flag.get())submit.invoke(service,"GENERATION_B");
        assertTrue("current generation failed to submit",flag.get());
        int pending=research.work.size();
        priorTask.run();
        boolean held=flag.get();
        String spent=db.getState("r908_research_tick_cost_ms","absent");
        String turn=db.getState("r75_research_callback_turn","absent");
        String pulse=db.getState("r908_settlement_loop_at","absent");
        System.out.println("R35_STALE_PROBE posted="+posted+" held="+held+" spent="+spent+" turn="+turn+" settlement="+pulse);
        assertFalse("stale callbacks must not re-arm any lane",posted);
        assertTrue("old research completed against the replacement permit",held);
        assertEquals("18",spent);assertEquals("2",turn);assertEquals("140",pulse);
        assertEquals("778",db.getState("r908_research_tick_at","absent"));
        assertEquals(1,pending);assertEquals(1,research.work.size());
        set(service,"userRequestedStopV5",true);
        research.take().run();
        assertFalse("cancelled posted work held the live permit",flag.get());
        assertEquals("778",db.getState("r908_research_tick_at","absent"));
        submit.invoke(service,"STOPPED");
        assertTrue("explicit stop rearmed research",research.work.isEmpty());
        set(service,"running",false);reset.invoke(service,94L);
        set(service,"userRequestedStopV5",false);
        reset.invoke(service,95L);set(service,"running",true);
        var fresh=(AtomicBoolean)get(service,"researchTickPostedR908");
        research.reject=true;
        submit.invoke(service,"REJECTED");
        assertFalse(fresh.get());assertTrue(research.work.isEmpty());
        research.reject=false;
        long single=count("R914_TELEMETRY_STATE"),batch=count("R914_TELEMETRY_STATE_BATCH");
        String previous=db.getState("r908_research_tick_status","absent");
        RealtimePressureGateR811.beginSettlement();
        try{
            submit.invoke(service,"CURRENT");
            submit.invoke(service,"COALESCE");
            assertTrue(fresh.get());assertEquals(1,research.work.size());
            research.take().run();
        }finally{RealtimePressureGateR811.endSettlement();}
        assertFalse(fresh.get());
        var feedback=(ServiceHeartbeatStore)get(service,"heartbeatStoreV8");
        System.out.println("R35_GEN_PREEMPT single="+(count("R914_TELEMETRY_STATE")-single)
                +" batch="+(count("R914_TELEMETRY_STATE_BATCH")-batch)+" attempt="+feedback.getLearningAttemptState()
                +" at="+db.getState("r908_research_tick_at","absent")+" delayed="+research.work.size());
        assertEquals("2",db.getState("r75_research_callback_turn","absent"));
        assertEquals("yield must not consume the live writer",single,count("R914_TELEMETRY_STATE"));
        assertEquals("a busy yield cannot publish a fresh completion",batch,count("R914_TELEMETRY_STATE_BATCH"));
        assertEquals("778",db.getState("r908_research_tick_at","absent"));
        assertEquals(previous,db.getState("r908_research_tick_status","absent"));
        assertEquals("V51_OWNER_YIELD",feedback.getLearningAttemptState());
        assertEquals("P0_PRESSURE|CURRENT",feedback.getLearningAttemptDetail());
        assertEquals("preserve one real retry on pressure",1,research.work.size());
        long started=System.currentTimeMillis();
        research.take().run();
        assertTrue(fresh.get());assertEquals(1,research.work.size());
        research.take().run();
        assertFalse(fresh.get());
        assertTrue(Long.parseLong(db.getState("r908_research_tick_at","0"))>=started);
        String path=db.readable().getPath();
        try(var reader=android.database.sqlite.SQLiteDatabase.openDatabase(path,null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY);
                var cursor=reader.rawQuery("SELECT COUNT(*),MIN(updated_at),MAX(updated_at) FROM app_state "
                        +"WHERE state_key IN('r908_research_tick_at','r908_research_tick_cost_ms')",null)){
            assertTrue(cursor.moveToNext());assertEquals(2,cursor.getInt(0));
            assertTrue(cursor.getLong(1)>=started);assertEquals(cursor.getLong(1),cursor.getLong(2));
        }
        System.out.println("R35_GEN_RESEARCH active=true issued=1 duplicate=0 turnPreserved=true yield=P0");
        set(service,"running",false);reset.invoke(service,96L);
    }
    @Test public void oldResearchCannotSpendOrReleaseTheNewSession()throws Exception{
        var task=new FutureTask<Void>(()->{
            var db=DeferredFlow35AndroidTest.store("res"+UUID.randomUUID().toString().replace("-","").substring(0,15));
            try{exercise(db);}finally{db.close();}
            return null;
        });
        new Thread(task,"r35-claimed-research").start();
        task.get(110,TimeUnit.SECONDS);
    }
}
