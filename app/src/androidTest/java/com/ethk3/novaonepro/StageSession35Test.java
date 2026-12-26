package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.Calendar35Test;
import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class StageSession35Test {
    private static final long P=StageClock.due("202612250528")-60000L;
    private static final class Queue implements ServiceLoopTicketR341.Queue{
        final List<Runnable> tasks=new ArrayList<>();
        long delay;
        boolean reject;
        public boolean post(Runnable task,long wait){
            if(reject)return false;
            tasks.add(task);delay=wait;return true;
        }
        public void remove(Runnable task){tasks.remove(task);}
        void fire(){tasks.remove(0).run();}
    }
    static String scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    @Test public void generationsWakeAndRecoverOnTheirOwnQueue()throws Exception{
        File file=File.createTempFile("session-r35",".db");
        Queue queue=new Queue();
        AtomicLong wall=new AtomicLong(P-2000),active=new AtomicLong(1),skew=new AtomicLong(0);
        AtomicInteger opens=new AtomicInteger();
        try{
            StageSessionR35 worker=new StageSessionR35(queue,g->g==active.get(),()->{
                opens.incrementAndGet();return Calendar35Test.fixture(file,wall::get);
            },wall::get,()->wall.get()-P+50000,skew::get,()->"process",()->"boot");
            worker.reset(1,false);
            for(int j=0;j<500;j++)worker.signal(1);
            assertEquals(1,queue.tasks.size());assertEquals(0,opens.get());
            queue.fire();assertEquals(1,opens.get());assertEquals(2000,queue.delay);
            Runnable obsolete=queue.tasks.get(0);
            wall.set(P+510);worker.signal(1);
            assertEquals(1,queue.tasks.size());assertEquals(0,queue.delay);queue.fire();
            assertEquals("WAIT",worker.snapshot().get("early"));
            assertEquals("202612250528",worker.snapshot().get("target"));
            assertEquals(64,worker.snapshot().get("plan").toString().length());
            assertEquals(250,queue.delay);
            assertEquals(1,opens.get());
            skew.set(251);queue.fire();assertEquals("R35_CLOCK_SKEW",worker.snapshot().get("error"));
            skew.set(0);active.set(0);worker.reset(2,true);
            obsolete.run();
            for(int j=0;j<200;j++)worker.signal(1);
            assertEquals(1,queue.tasks.size());queue.fire();assertTrue(queue.tasks.isEmpty());
            wall.set(P+4*60000+6000);active.set(3);worker.reset(3,false);
            worker.signal(3);
            while(queue.tasks.size()>1)queue.fire();
            queue.fire();
            assertEquals("MISSED",worker.snapshot().get("early"));
            assertEquals(2,opens.get());
            worker.reset(4,false);
            queue.fire();assertTrue(queue.tasks.isEmpty());
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals("2",scalar(db,"SELECT count(*) FROM s35_session WHERE kind='START'"));
                assertEquals("1",scalar(db,"SELECT count(*) FROM s35_session WHERE kind='STOPPED' AND generation=1"));
                assertEquals("1",scalar(db,"SELECT count(*) FROM s35_session WHERE kind='DESTROYED' AND generation=3"));
                assertEquals("3",scalar(db,"SELECT count(*) FROM s35_gap WHERE reason='USER_STOPPED'"));
                assertEquals("4",scalar(db,"SELECT count(*) FROM s35_end WHERE state='MISSED'"));
                assertEquals("0",scalar(db,"SELECT count(*) FROM s35_selected"));
                System.out.println("SYNTHETIC 202612250528 sessions="+scalar(db,"SELECT count(distinct session) FROM s35_session")
                        +" userStops="+scalar(db,"SELECT count(*) FROM s35_session WHERE kind='STOPPED'")
                        +" expired="+scalar(db,"SELECT count(*) FROM s35_end WHERE state='MISSED'"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void lostCallbackIsReportedAndCannotRearmAfterUserStop(){
        Queue q=new Queue();
        q.reject=true;
        StageSessionR35 service=new StageSessionR35(q,g->g==1L,()->{throw new AssertionError();},
                ()->P,()->0,()->0,()->"p",()->"b");
        service.reset(1,false);service.signal(1);
        assertEquals("R35_CALENDAR_POST_REJECTED",service.snapshot().get("error"));
        q.reject=false;service.signal(1);
        Runnable stale=q.tasks.get(0);
        service.reset(2,true);stale.run();
        q.fire();assertTrue(q.tasks.isEmpty());
    }
}
