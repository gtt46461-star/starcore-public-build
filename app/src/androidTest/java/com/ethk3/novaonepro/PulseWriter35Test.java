package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.IdentityBatch35AndroidTest.count;

public final class PulseWriter35Test {
    static final String VALUE="r903_ready_predraw_last_drained",AT="r903_ready_predraw_last_at";
    static final String SINGLE="R914_TELEMETRY_STATE",BATCH=SINGLE+"_BATCH";
    static Map<String,String> read(String path){return read(path,VALUE,AT);}
    static Map<String,String> read(String path,String value,String at){
        var out=new LinkedHashMap<String,String>();
        try(var db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY);
            var c=db.rawQuery("SELECT state_key,state_value,updated_at FROM app_state WHERE state_key IN(?,?)",new String[]{value,at})){
            while(c.moveToNext())out.put(c.getString(0),c.getString(1)+"|"+c.getLong(2));
        }
        assertEquals(2,out.size());
        return out;
    }
    static void sql(DbStore store,String sql){
        store.coordinatorR36().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION,"R35_ISOLATED_SETTLEMENT_WRITER"),db->{db.execSQL(sql);return 0;});
    }
    private static void verify(DbStore store){
        SQLiteDatabase db=store.readable();String path=db.getPath();
        sql(store,"CREATE TABLE IF NOT EXISTS "+DrawDependencyInputCP12.SOURCE+"(issue TEXT PRIMARY KEY,dirty INTEGER)");
        // Require a valid, empty joined queue. A missing dependency cannot pass as no work.
        try(var c=db.rawQuery("SELECT t.target_issue,t.draw_hash,t.lease_generation,t.task_class,t.status,t.priority,"
                +"t.next_attempt_at,t.lease_until,t.created_at FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t JOIN "
                +DbHelper.TABLE_R35_SHADOW_OBSERVATION+" o ON o.target_issue=t.target_issue JOIN "+DrawDependencyInputCP12.SOURCE
                +" d ON d.issue=t.target_issue WHERE o.pre_draw_frozen=1 AND o.settled=0 AND d.dirty=0",null)){
            assertFalse(c.moveToFirst());
        }
        store.setStates(Map.of(VALUE,"7",AT,"123456"));
        Map<String,String> previous=read(path);
        sql(store,"CREATE TRIGGER pulse35_fail BEFORE INSERT ON app_state WHEN NEW.state_key='"+AT+"' BEGIN SELECT RAISE(IGNORE); END");
        try{
            long single=count(SINGLE),batch=count(BATCH);
            assertEquals(0,SettlementCoordinatorR815.drainReadyPredraw(store,4,1000));
            Map<String,String> after=read(path);
            System.out.println("R35_PULSE_PROBE mismatch="+!after.equals(previous)+" single="+(count(SINGLE)-single)
                    +" batch="+(count(BATCH)-batch)+" prior="+previous+" read="+after);
            assertEquals("partial settlement observation after a rejected timestamp",previous,after);
            assertEquals(single,count(SINGLE));assertEquals(batch+1,count(BATCH));
        }finally{sql(store,"DROP TRIGGER pulse35_fail");}
        long single=count(SINGLE),batch=count(BATCH),now=System.currentTimeMillis();
        assertEquals(0,SettlementCoordinatorR815.drainReadyPredraw(store,4,1000));
        assertEquals(single,count(SINGLE));assertEquals(batch+1,count(BATCH));
        String[] value=read(path).get(VALUE).split("[|]"),at=read(path).get(AT).split("[|]");
        assertEquals("0",value[0]);assertEquals(value[1],at[1]);
        assertTrue(Long.parseLong(at[0])>=now);
        assertEquals("0",store.getState(VALUE,"none"));assertEquals(at[0],store.getState(AT,"absent"));
        System.out.println("R35_PULSE_COMPLETE single=0 batch=1 sameTxn=true drained=0");
    }
    @Test public void failedTimeCannotChangeTheLastCount()throws Exception{
        var work=new FutureTask<Void>(()->{
            var store=DeferredFlow35AndroidTest.store("pulse"+UUID.randomUUID().toString().replace("-","").substring(0,15));
            try{verify(store);servicePulseStatusAndTimeSurviveRejectionAsAPair(store);}finally{store.close();}
            return null;
        });
        new Thread(work,"pulse-isolated").start();
        work.get(90,TimeUnit.SECONDS);
    }

    private static void servicePulseStatusAndTimeSurviveRejectionAsAPair(DbStore store)throws Exception{
        String state="r908_settlement_loop_status",clock="r908_settlement_loop_at";
        var service=new AutoFetchService();
        var attach=android.content.ContextWrapper.class.getDeclaredMethod("attachBaseContext",android.content.Context.class);
        attach.setAccessible(true);attach.invoke(service,store.contextForR26());
        var field=AutoFetchService.class.getDeclaredField("store");
        field.setAccessible(true);field.set(service,store);
        var send=AutoFetchService.class.getDeclaredMethod("publishSettlementPulseR35",String.class);
        send.setAccessible(true);
        String path=store.readable().getPath();
        store.setStates(Map.of(state,"old",clock,"13"));
        for(String next:new String[]{"PULSE_DONE","ERROR:test","CURRENT_EXACT_PRIORITY_AND_BACKLOG_SLICE:test"}){
            Map<String,String> initial=read(path,state,clock);
            for(String failure:new String[]{"BEFORE INSERT ON app_state WHEN NEW.state_key='"+state+"' BEGIN SELECT RAISE(IGNORE); END",
                    "AFTER INSERT ON app_state WHEN NEW.state_key='"+clock+"' BEGIN UPDATE app_state SET state_value='91' WHERE state_key='"+clock+"'; END"}){
                sql(store,"CREATE TRIGGER loop35_fail "+failure);
                try{
                    long single=count(SINGLE),batch=count(BATCH);
                    send.invoke(service,next);
                    var again=read(path,state,clock);
                    System.out.println("R35_SERVICE_PROBE kind="+failure.split(" ")[0]+" next="+next+" retained="+initial.equals(again));
                    assertEquals("must preserve both previous values on ignored or rewritten row",initial,again);
                    assertEquals(single,count(SINGLE));assertEquals(batch+1,count(BATCH));
                }finally{sql(store,"DROP TRIGGER loop35_fail");}
            }
            long single=count(SINGLE),batch=count(BATCH),now=System.currentTimeMillis();
            send.invoke(service,next);
            assertEquals(single,count(SINGLE));assertEquals(batch+1,count(BATCH));
            var update=read(path,state,clock);
            String[] value=update.get(state).split("[|]"),at=update.get(clock).split("[|]");
            assertEquals(next,value[0]);assertEquals(value[1],at[1]);assertTrue(Long.parseLong(at[0])>=now);
            assertEquals(next,store.getState(state,""));
            assertEquals(at[0],store.getState(clock,""));
        }
    }
}
