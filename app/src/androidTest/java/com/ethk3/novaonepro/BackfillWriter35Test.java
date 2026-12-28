package com.ethk3.novaonepro;

import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** A real idle-time request can queue behind an earlier commit until the
 * opening. No clock replacement, direct SQLite injection or real network. */
public final class BackfillWriter35Test {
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
            var draw=row("202612230901");
            assertNull(store.getDrawByIssue(draw.issue));
            field(service,"running",true);field(service,"store",store);field(service,"backfillHandler",handler);
            var reset=AutoFetchService.class.getDeclaredMethod("resetServiceLoopsR341",long.class);
            reset.setAccessible(true);reset.invoke(service,951L);
            var post=AutoFetchService.class.getDeclaredMethod("postLatestHistoryR342",java.util.List.class,long.class);
            post.setAccessible(true);
            long phase=StageClock.elapsedInMinute(System.currentTimeMillis());
            long start=60000L-AppConfig.REALTIME_PRIORITY_HOLD_MS-160L;
            Thread.sleep((start-phase+60000L)%60000L);
            assertEquals(0L,AutoFetchService.historyDelayR35(System.currentTimeMillis()));
            post.invoke(service,java.util.Collections.singletonList(draw),951L);
            Runnable first=handler.callback;
            assertNotNull(first);
            FutureTask<Void> call=new FutureTask<>(first,null);
            Thread blocked=new Thread(call,"history-on-existing-writer");
            try(var owner=DatabaseCoordinator.acquireWriterGuardCP3()){
                blocked.start();
                boolean entered=false;
                while(AutoFetchService.historyDelayR35(System.currentTimeMillis())==0L){
                    if(!entered)for(StackTraceElement frame:blocked.getStackTrace()){
                        if(frame.getClassName().equals(DbStore.class.getName())
                                && frame.getMethodName().equals("saveHistoryPageR32"))entered=true;
                    }
                    Thread.sleep(3L);
                }
                assertTrue("page must be inside the history writer path",entered);
                assertFalse("writer timed out before the protected edge",call.isDone());
            }
            call.get(12,TimeUnit.SECONDS);
            long deferred=AutoFetchService.historyDelayR35(System.currentTimeMillis());
            assertTrue("protection still active",deferred>0);
            System.out.println("R35_WRITER_CROSSING deferredMs="+deferred+" transferred="+(first!=handler.callback));
            assertNull("queued history occupied the new opening",store.getDrawByIssue(draw.issue));
            assertNotSame(first,handler.callback);
            Runnable second=handler.callback;
            first.run();assertSame(second,handler.callback);
            Thread.sleep(Math.max(0L,handler.due-SystemClock.uptimeMillis())+30L);
            second.run();second.run();
            assertArrayEquals(draw.numbers,store.getDrawByIssue(draw.issue).numbers);
            try(var db=android.database.sqlite.SQLiteDatabase.openDatabase(store.readable().getPath(),null,
                    android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
                for(String table:new String[]{"draws","r26_feedback",DbHelper.TABLE_R36_SETTLEMENT_TASK}){
                    try(var c=db.rawQuery("SELECT count(*) FROM "+table,null)){
                        assertTrue(c.moveToFirst());assertEquals(table,1,c.getInt(0));
                    }
                }
            }
        }finally{field(service,"running",false);store.close();}
    }
    @Test public void queuedHistoryLosesAdmissionAtTheActualWriter()throws Exception{
        FutureTask<Void> work=new FutureTask<>(()->{exercise();return null;});
        new Thread(work,"writer-clock-35").start();
        work.get(170,TimeUnit.SECONDS);
    }
}
