package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.Calendar35Test;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.io.File;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import static org.junit.Assert.*;

/** The next UTC day's PLAN fsync must not occupy this draw's only early window. */
public final class ServicePlan35Test {
    private static final String TARGET="202612251440", NEXT="202612260001";
    private static final long P=StageClock.due(TARGET)-60000L;

    private static final class Loop implements ServiceLoopTicketR341.Queue, AutoCloseable {
        final ArrayList<Runnable> work=new ArrayList<>();
        final AtomicLong wall=new AtomicLong(P);
        final File file;
        final StageSessionR35 service;
        Loop() throws Exception {
            file=File.createTempFile("service-plan-r35",".db").getCanonicalFile();
            service=new StageSessionR35(this,g->g==1L,()->Calendar35Test.fixture(file,wall::get),
                    wall::get,()->wall.get()-P+500000L,()->0L,()->"synthetic",()->"boot");
            service.reset(1,false);
        }
        public boolean post(Runnable callback,long ms){work.add(callback);return true;}
        public void remove(Runnable callback){work.remove(callback);}
        void run(long offset) {
            wall.set(P+offset);
            service.signal(1);
            assertEquals(1,work.size());
            work.remove(0).run();
            assertFalse(service.snapshot().toString(),service.snapshot().containsKey("error"));
        }
        String scalar(String sql){
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                var row=db.rawQuery(sql,null)){
                assertTrue(row.moveToFirst());
                String result=row.getString(0);
                assertFalse(row.moveToNext());
                return result;
            }
        }
        void stop(){
            service.reset(2,true);
            assertEquals(1,work.size());
            work.remove(0).run();
            assertTrue(work.isEmpty());
        }
        public void close(){
            if(!work.isEmpty()) stop();
            SQLiteDatabase.deleteDatabase(file);
        }
    }

    @Test public void preplanPersistsAcrossRolloverWithoutAnotherWriteInTheEarlyWindow() throws Exception {
        try(Loop loop=new Loop()) {
            loop.run(-22000);
            loop.run(210);
            loop.run(3999);
            loop.run(5000);
            assertEquals("WAIT",loop.service.snapshot().get("early"));
            long delta=Long.parseLong(loop.scalar("SELECT at FROM s35_plan WHERE issue='"+NEXT+"'"))-P;
            System.out.println("SYNTHETIC_PLAN durableNext="+NEXT+" plannedRelativeToP="+delta);
            assertTrue("future PLAN competed with the current early window",delta<0);
            assertEquals("0",loop.scalar("SELECT COUNT(*) FROM s35_ack WHERE event='PLAN' AND committed BETWEEN "
                    +P+" AND "+(P+5000)));
            loop.run(5001);
            loop.run(60001);
            assertEquals(NEXT,loop.service.snapshot().get("target"));
            assertEquals("WAIT",loop.service.snapshot().get("early"));
            loop.stop();
            assertEquals("1",loop.scalar("SELECT count(*) FROM s35_ack WHERE issue='"+NEXT+"'"
                    +" AND event='PLAN' AND status='DURABLE' AND committed="+(P+delta)));
            assertEquals("0",loop.scalar("SELECT count(*) FROM s35_selected"));
        }
    }

    @Test public void coldEarlyStartPersistsOnlyThisOpportunityUntilItsDeadlinePasses() throws Exception {
        try(Loop loop=new Loop()) {
            loop.run(190);
            assertEquals(TARGET,loop.service.snapshot().get("target"));
            String firstPlan=(String)loop.service.snapshot().get("plan");
            assertEquals(64,firstPlan.length());
            loop.run(5000);
            String count=loop.scalar("SELECT count(*) FROM s35_plan WHERE issue='"+NEXT+"'");
            System.out.println("SYNTHETIC_PLAN coldNextAtDeadline="+count);
            assertEquals("no future fsync before current deadline", "0",count);
            assertEquals("WAIT",loop.service.snapshot().get("early"));
            loop.run(5001);
            assertEquals(firstPlan,loop.service.snapshot().get("plan"));
            assertEquals("MISSED",loop.service.snapshot().get("early"));
            loop.stop();
            assertEquals("1",loop.scalar("SELECT count(*) FROM s35_plan WHERE issue='"+NEXT+"' AND at="+(P+5001)));
            assertEquals("0",loop.scalar("SELECT count(*) FROM s35_frame"));
            assertEquals("0",loop.scalar("SELECT count(*) FROM s35_action"));
        }
    }
}
