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

/** Observe the actual post to the background owner, never dispatch an HTTP call. */
public final class BackfillOpening35AndroidTest {
    private static final class Capture extends Handler {
        long delay=-1;
        int posts;
        Runnable callback;
        Capture(){super(Looper.getMainLooper());}
        @Override public boolean sendMessageAtTime(Message message,long at){
            delay=Math.max(0L,at-SystemClock.uptimeMillis());
            callback=message.getCallback();
            posts++;
            return true;
        }
    }
    private static void field(AutoFetchService service,String name,Object value) throws Exception {
        var f=AutoFetchService.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(service,value);
    }
    private static void reset(AutoFetchService service,long generation) throws Exception {
        var start=AutoFetchService.class.getDeclaredMethod("resetServiceLoopsR341",long.class);
        start.setAccessible(true);
        start.invoke(service,generation);
    }
    @Test public void startupForceCannotSpendTheHonestOpeningOnHistory() throws Exception {
        var work=new FutureTask<Void>(()->{
            var service=new AutoFetchService();
            var captured=new Capture();
            var app=InstrumentationRegistry.getInstrumentation().getTargetContext();
            DbStore store=new DbStore(app);
            try{
                field(service,"running",true);
                field(service,"backfillHandler",captured);
                field(service,"store",store);
                field(service,"apiClient",new ApiClient(store));
                reset(service,852L);
                var post=AutoFetchService.class.getDeclaredMethod("postBackfillCheck",boolean.class,String.class);
                post.setAccessible(true);
                long phase=StageClock.elapsedInMinute(System.currentTimeMillis());
                if(phase>=2000L&&phase<56000L) Thread.sleep(56000L-phase);
                long start=System.currentTimeMillis();
                phase=StageClock.elapsedInMinute(start);
                assertTrue("fixture outside opening: "+phase,phase<3000L||phase>=55000L);
                post.invoke(service,true,"forced page");
                long passed=System.currentTimeMillis()-start;
                assertEquals(1,captured.posts);
                assertNotNull(captured.callback);
                long due=(phase>=55000L?60000L:0L)+5000L-phase;
                System.out.println("R35_BACKFILL_OPEN phase="+phase+" due="+due+" posted="+captured.delay+" submitMs="+passed);
                assertTrue("forced history was posted into the protected opening",captured.delay+passed+25L>=due);
                assertTrue("missing retry after the opening",captured.delay<=due+1000L);
                var first=captured.callback;
                assertTrue("time remaining for rechecking the claimed ticket",due-passed>1000L);
                first.run();
                assertEquals("claimed during protected time, must requeue",2,captured.posts);
                assertTrue(captured.delay>0L);
                assertNotSame(first,captured.callback);
                first.run();
                assertEquals("duplicate invocation",2,captured.posts);
                var previous=captured.callback;
                reset(service,853L);
                field(service,"apiClient",null);
                previous.run();
                assertEquals("stale owner callback",2,captured.posts);
            }finally{field(service,"running",false);store.close();}
            return null;
        });
        new Thread(work,"r35-history-queue-test").start();
        work.get(150,TimeUnit.SECONDS);
    }
    @Test public void incidentalRowsWaitAcrossTheOpeningAndRespectOwnerRotation()throws Exception{
        var work=new FutureTask<Void>(()->{
            var service=new AutoFetchService();
            var captured=new Capture();
            var store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try{
                assertNull("isolated database only",store.getLatestDraw());
                field(service,"running",true);
                field(service,"store",store);
                field(service,"backfillHandler",captured);
                reset(service,902L);
                var post=AutoFetchService.class.getDeclaredMethod("postLatestHistoryR342",java.util.List.class,long.class);
                post.setAccessible(true);
                Models.Draw row=new Models.Draw();
                row.issue="202612250328";
                row.sourceLine=AppConfig.API_LINE_PRIMARY;
                row.openTime=StageClock.due(row.issue);
                row.fetchTime=row.openTime+215;
                for(int i=0;i<10;i++)row.numbers[i]=i+1;
                var page=java.util.Collections.singletonList(row);
                long phase=StageClock.elapsedInMinute(System.currentTimeMillis());
                if(phase<44000L)Thread.sleep(44000L-phase);
                post.invoke(service,page,902L);
                assertNotNull(captured.callback);
                var first=captured.callback;
                first.run();
                System.out.println("SYNTHETIC_INCIDENTAL posts="+captured.posts+" due="+captured.delay
                        +" persisted="+(store.getDrawByIssue(row.issue)!=null));
                assertNull("bulk write entered a reserved opening",store.getDrawByIssue(row.issue));
                assertEquals(2,captured.posts);
                assertTrue(captured.delay>0L);
                first.run();
                assertEquals("an old callback claimed the pending retry",2,captured.posts);
                var waiting=captured.callback;
                reset(service,903L);
                waiting.run();
                assertNull(store.getDrawByIssue(row.issue));
                assertEquals(2,captured.posts);
                post.invoke(service,page,903L);
                var next=captured.callback;
                assertNotSame(waiting,next);
                next.run();
                assertEquals(4,captured.posts);
                var ready=captured.callback;
                long wait=captured.delay;
                if(wait>0L)Thread.sleep(wait+20L);
                ready.run();
                Models.Draw durable=store.getDrawByIssue(row.issue);
                assertNotNull("ready history was never applied",durable);
                assertArrayEquals(row.numbers,durable.numbers);
                ready.run();
                assertEquals(4,captured.posts);
                try(var db=android.database.sqlite.SQLiteDatabase.openDatabase(store.readable().getPath(),null,
                        android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
                    for(String table:new String[]{"draws","r26_feedback",DbHelper.TABLE_R36_SETTLEMENT_TASK}){
                        try(var c=db.rawQuery("SELECT count(*) FROM "+table,null)){
                            assertTrue(c.moveToFirst());
                            assertEquals(table,1,c.getInt(0));
                        }
                    }
                }
            }finally{field(service,"running",false);store.close();}
            return null;
        });
        new Thread(work,"r35-incidental-page").start();
        work.get(240,TimeUnit.SECONDS);
    }
    @Test public void onlyTheAlreadyPersistedLatestObjectIsRemoved()throws Exception{
        String issue="202612250328";
        String body="{\"info\":\"success\",\"gameCode\":\""+AppConfig.LOTTERY_CODE
                +"\",\"data\":[{\"betNo\":\""+issue+"\",\"openTime\":"+StageClock.due(issue)
                +",\"openNumber\":[1,2,3,4,5,6,7,8,9,10]}]}";
        Models.ApiResult parsed=ApiParser.parseLatest(body,AppConfig.API_LINE_PRIMARY);
        assertTrue(parsed.errorMessage,parsed.ok);
        Models.Draw head=parsed.latestDraw;
        assertSame(head,parsed.draws.get(0));
        for(String status:new String[]{"NEW_COMMIT","DURABLE_REPLAY"}){
            assertTrue(AutoFetchService.incidentalRowsR35(parsed.draws,head,status).isEmpty());
            assertEquals(1,parsed.draws.size());
            Models.Draw anotherPoll=head.copy(),change=head.copy();
            change.numbers[3]=5;
            change.numbers[4]=4;
            var page=java.util.Arrays.asList(anotherPoll,head,change,head);
            var left=AutoFetchService.incidentalRowsR35(page,head,status);
            assertEquals(2,left.size());
            assertSame(anotherPoll,left.get(0));
            assertSame(change,left.get(1));
            assertEquals(4,page.size());
        }
        assertSame(parsed.draws,AutoFetchService.incidentalRowsR35(parsed.draws,head,"UNKNOWN_RESOLVED"));
        assertSame(parsed.draws,AutoFetchService.incidentalRowsR35(parsed.draws,head,null));
    }
}
