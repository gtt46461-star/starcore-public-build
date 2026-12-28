package com.ethk3.novaonepro;

import android.os.Handler;
import android.database.Cursor;
import java.util.*;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** The bound response and its request ID must survive a real quiet period.
 * Runs in its own disposable scope, without changing the wall clock. */
public final class HistoryResponse35Test {
    private static final class Capture extends Handler {
        volatile long due;
        volatile Runnable callback;
        Capture(){super(Looper.getMainLooper());}
        @Override public boolean sendMessageAtTime(Message m,long at){
            due=at;callback=m.getCallback();return true;
        }
    }
    private static void field(AutoFetchService service,String name,Object value)throws Exception{
        var f=AutoFetchService.class.getDeclaredField(name);
        f.setAccessible(true);f.set(service,value);
    }
    static Models.Draw row(String issue){
        var d=new Models.Draw();
        d.issue=issue;d.openTime=StageClock.due(issue);d.fetchTime=d.openTime+215;
        d.sourceLine=AppConfig.API_LINE_PRIMARY;
        for(int n=0;n<10;n++)d.numbers[n]=n+1;
        return d;
    }
    private static void exercise() throws Exception {
        var service=new AutoFetchService();
        var handler=new Capture();
        var store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
        try{
            field(service,"running",true);field(service,"store",store);field(service,"backfillHandler",handler);
            var reset=AutoFetchService.class.getDeclaredMethod("resetServiceLoopsR341",long.class);
            reset.setAccessible(true);reset.invoke(service,961L);
            var save=AutoFetchService.class.getDeclaredMethod("saveFetchedHistoryR35",
                    List.class,long.class,Handler.class,boolean.class,String.class);
            save.setAccessible(true);
            List<Models.Draw> input=new ArrayList<>();
            for(int i=0;i<17;i++)input.add(row("202612230"+(710+i)));
            int lo=0,end=input.size();
            assertNull(store.getLatestDraw());
            StringBuilder sb=new StringBuilder("{\"info\":\"success\",\"testSource\":\"R35_SYNTHETIC\",\"gameCode\":\"")
                    .append(AppConfig.LOTTERY_CODE).append("\",\"data\":[");
            for(int i=lo;i<end;i++){
                Models.Draw d=input.get(i);
                if(i>lo)sb.append(',');
                sb.append("{\"betNo\":\"").append(d.issue).append("\",\"openTime\":").append(d.openTime)
                        .append(",\"openNumber\":").append(Arrays.toString(d.numbers)).append('}');
            }
            String source=AppConfig.API_LINE_PRIMARY;
            String request=FetchLedgerR925.begin(store,"GET",BinanceGameContract.primary().endpoint());
            ApiClient.RawHttpResult r=new ApiClient.RawHttpResult();
            r.requestStartWallMs=r.headersWallMs=r.firstByteWallMs=r.bodyCompleteWallMs=r.finishedWallMs=System.currentTimeMillis();
            r.requestStartMonoMs=r.headersMonoMs=r.firstByteMonoMs=r.bodyCompleteMonoMs=r.finishedMonoMs=SystemClock.elapsedRealtime();
            r.bootId=IssueTimelineWriterR30.bootId();r.httpCode=200;r.ok=true;r.body=sb.append("]}").toString();
            FetchLedgerR925.complete(store,request,0,r);
            Models.ApiResult raw=new Models.ApiResult();
            raw.rawJson=r.body;raw.sourceLine=source;
            FetchLedgerR925.bindRawResultR82(raw,request);
            var parsed=ApiParser.parseHistory(raw.rawJson,source);
            assertTrue(parsed.errorMessage,parsed.success);
            FetchLedgerR925.bindParsedResultR82(raw,parsed);
            assertEquals(end-lo,parsed.history.size());
            for(int i=0;i<end-lo;i++){
                var a=input.get(lo+i);var b=parsed.history.get(i);
                assertEquals(a.issue,b.issue);assertEquals(a.openTime,b.openTime);
                assertArrayEquals(a.numbers,b.numbers);assertTrue(FetchLedgerR925.hasDrawBindingR82(b));
            }
            FetchLedgerR925.payload(store,request,source,parsed.latestDraw.issue,true,"R35_SYNTHETIC_NO_NETWORK");
            assertThrows(IllegalArgumentException.class,()->store.saveBackgroundPageR35(parsed.history,()->true));
            // Admission can change inside the fair writer. Do not manufacture a
            // partial binding or infer that a failed transaction is safe to replay.
            int[] probes={0};
            List<Models.Draw> first=parsed.history.subList(0,8);
            assertEquals(DbStore.HISTORY_DEFERRED_R35,
                    store.saveBackgroundPageR35(first,()->++probes[0]==1));
            assertEquals(2,probes[0]);assertNull(store.getLatestDraw());
            long phase=StageClock.elapsedInMinute(System.currentTimeMillis());
            Thread.sleep((58000L-phase+60000L)%60000L);
            assertTrue(AutoFetchService.historyDelayR35(System.currentTimeMillis())>0);
            List<Models.Draw> transientList=new ArrayList<>(parsed.history);
            assertEquals(DbStore.HISTORY_DEFERRED_R35,
                    ((Integer)save.invoke(service,transientList,961L,handler,true,"originals")).intValue());
            transientList.clear();
            assertNull(store.getLatestDraw());
            var resume=handler.callback;
            assertNotNull(resume);
            assertTrue(handler.due>SystemClock.uptimeMillis());
            Thread.sleep(Math.max(0L,handler.due-SystemClock.uptimeMillis())+40L);
            resume.run();resume.run();
            assertNotSame("the gap scan did not get a new ticket",resume,handler.callback);
            assertEquals(17,store.getRecentDraws(24).size());
            try(var db=android.database.sqlite.SQLiteDatabase.openDatabase(store.readable().getPath(),null,
                    android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
                for(Models.Draw d:parsed.history){
                    var truth=SettlementTruthR35.read(db,d.issue);
                    assertArrayEquals(d.numbers,truth.draw.numbers);
                    assertEquals(r.finishedWallMs,VisibleHistoryR35.received(db,truth,System.currentTimeMillis()));
                    try(Cursor c=db.rawQuery("SELECT attempt_id FROM "+RuntimeEventLedgerR926.TABLE_EVENT
                            +" WHERE target_issue=? AND event_type='FETCH_CANONICAL_BINDING_R82'"
                            +" AND stage='DRAW_COMMIT_LINKED'",new String[]{d.issue})){
                        assertTrue(c.moveToFirst());assertEquals(request,c.getString(0));assertFalse(c.moveToNext());
                    }
                }
                for(String table:new String[]{"draws","r26_feedback",DbHelper.TABLE_R36_SETTLEMENT_TASK}){
                    try(var c=db.rawQuery("SELECT count(*) FROM "+table,null)){
                        assertTrue(c.moveToFirst());assertEquals(table,17,c.getInt(0));
                    }
                }
                System.out.println("R35_DELAYED_RESPONSE originalRequests=1 drawBindings=17 pages=3");
            }
        }finally{field(service,"running",false);store.close();}
    }
    @Test public void queuedResponseRetainsTheOriginalRequestAndEveryBoundDraw()throws Exception{
        FutureTask<Void> work=new FutureTask<>(()->{exercise();return null;});
        new Thread(work,"delayed-response-35").start();
        work.get(185,TimeUnit.SECONDS);
    }
}
