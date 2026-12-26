package com.ethk3.novaonepro.research.slowstage;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class Calendar35Test {
    static final String DB="fa4ad951-30b5-4e3b-9460-db549c5c3923",GAME="Binance1-PK10.rev35.v1";
    static final String TARGET="202612251440",NEXT="202612260001";
    static final long P=StageClock.due(TARGET)-60000L;
    public static StageClock fixture(File db,java.util.function.LongSupplier time){
        return fixture(db,DB,time);
    }
    public static StageClock fixture(File db,String owner,java.util.function.LongSupplier time){
        return new StageClock(db,owner,time::getAsLong);
    }
    static final class Clock implements StageClock.Time{
        long t=P-9000;
        public long wall(){return t;}
    }
    @Test public void planRecheckAfterServiceRestartDoesNotChangeOrQuarantineTheFirstObservation()throws Exception{
        Clock t=new Clock();File file=File.createTempFile("calendar-r35",".db");
        try{
            long observed=t.t;
            try(var c=new StageClock(file,DB,t)){
                assertTrue(c.plan(GAME,TARGET,observed).inserted);
            }
            try(var c=new StageClock(file,DB,t)){
                t.t=P-11;
                var receipt=c.plan(GAME,TARGET,t.t);
                assertFalse(receipt.inserted);assertTrue(receipt.durable());
                assertEquals(observed,receipt.returned);
                assertFalse(c.quarantined(GAME));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    static void life(StageClock c,Clock t,String id,String kind){
        c.session(GAME,id,1,"process-"+id,"boot1","a".repeat(64),t.t,t.t-P+10000000L,kind);
    }
    @Test public void plansAheadRolloverAndNoColdReplayDuringEarlyInterval()throws Exception{
        Clock t=new Clock();File file=File.createTempFile("calendar-r35",".db");
        String plan;
        try{
            try(var c=new StageClock(file,DB,t)){
                life(c,t,"old","START");
                var before=c.advance(GAME,t.t,4);
                assertEquals(1,before.plans);
                assertEquals("WAIT",c.status(GAME,TARGET,StageClock.Lane.EARLY));
                t.t=P+3999;
                var live=c.advance(GAME,t.t,4);
                assertEquals(TARGET,live.target);
                assertEquals("WAIT",live.early);
                assertEquals(1,live.plans);assertEquals(0,live.expired);
                plan=live.identity;assertEquals(64,plan.length());
                t.t=P+5000;
                assertEquals("WAIT",c.advance(GAME,t.t,4).early);
                t.t++;
                var missed=c.advance(GAME,t.t,4);
                assertEquals(plan,missed.identity);
                assertEquals("MISSED",missed.early);
                assertEquals("WAIT",missed.background);
                assertEquals(0,c.advance(GAME,t.t,4).expired);
                t.t=P+60000;
                var tomorrow=c.advance(GAME,t.t,4);
                assertEquals(NEXT,tomorrow.target);assertEquals(0,tomorrow.expired);
                assertEquals("WAIT",tomorrow.early);
                t.t+=5010;
                assertEquals(2,c.advance(GAME,t.t,4).expired);
                life(c,t,"old","STOPPED");
            }
            try(var c=new StageClock(file,DB,t)){
                t.t=P+18*60000+9000;
                life(c,t,"new","START");
                int gaps=0,expired=0,turns=0;
                String now=StageClock.targetAt(t.t);
                StageClock.Turn step;
                do{
                    step=c.advance(GAME,t.t,3);
                    assertEquals("MISSED",step.early);
                    gaps+=step.gaps;expired+=step.expired;
                    assertTrue(++turns<20);
                }while(step.through<StageClock.due(now));
                assertEquals(16,gaps);assertEquals(3,expired);
                assertEquals("MISSED",c.status(GAME,NEXT,StageClock.Lane.BACKGROUND));
                assertEquals("MISSED",c.status(GAME,"202612260002",StageClock.Lane.EARLY));
                assertEquals("MISSED",c.status(GAME,"202612260002",StageClock.Lane.BACKGROUND));
                assertEquals(0,c.advance(GAME,t.t,3).gaps);
                assertTrue(step.identity.isEmpty());
                assertNull(step.pending);
                assertEquals(0,c.recover(GAME,t.t,8));
                assertFalse(c.quarantined(GAME));
                System.out.println("SYNTHETIC calendar cross-day gap="+gaps+" recovery turns="+turns+" terminal obligations="+expired);
            }
            try(var db=ShadowDatabaseR35.readOnly(file,DB)){
                assertEquals("16",Ledger35Test.text(db,"SELECT count(*) FROM s35_gap WHERE reason='USER_STOPPED'"));
                assertEquals("0",Ledger35Test.text(db,"SELECT count(*) FROM s35_selected"));
                assertEquals("0",Ledger35Test.text(db,"SELECT count(*) FROM s35_learn"));
                assertEquals("0",Ledger35Test.text(db,"SELECT count(*) FROM s35_gap JOIN s35_plan USING(game,issue)"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void wallRegressionNeverReopensARecordedPeriod()throws Exception{
        Clock t=new Clock();File file=File.createTempFile("calendar-r35",".db");
        try{
            try(var c=new StageClock(file,DB,t)){
                c.advance(GAME,t.t,2);
                t.t=P+5990;
                c.advance(GAME,t.t,2);
                t.t=P+1;
                try{
                    c.advance(GAME,t.t,2);
                    fail("backward wall time accepted");
                }catch(IllegalStateException reject){assertEquals("R35_CLOCK_REGRESSION",reject.getMessage());}
                assertEquals("MISSED",c.status(GAME,TARGET,StageClock.Lane.EARLY));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void generationRevokedInsideTheWriteRollsBack()throws Exception{
        Clock t=new Clock();File file=File.createTempFile("calendar-r35",".db");
        try{
            try(var c=new StageClock(file,DB,t)){
                java.util.concurrent.atomic.AtomicInteger grants=new java.util.concurrent.atomic.AtomicInteger(2);
                c.bindOwner(()->grants.getAndDecrement()>0);
                assertThrows(IllegalStateException.class,()->c.plan(GAME,TARGET,t.t));
                assertThrows(IllegalStateException.class,()->c.bindOwner(()->true));
                assertEquals("ABSENT",c.status(GAME,TARGET,StageClock.Lane.EARLY));
            }
            try(var c=new StageClock(file,DB,t)){
                assertFalse(c.readAck(GAME,TARGET,"PLAN").durable());
                assertTrue(c.plan(GAME,TARGET,t.t).inserted);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void calendarRequiresOriginalGameAndOriginalTime(){
        assertEquals(TARGET,StageClock.targetAt(P));assertEquals(TARGET,StageClock.targetAt(P+59999));
        assertEquals(NEXT,StageClock.targetAt(P+60000));
        assertTrue(StageClock.matchesCalendar("Binance1-PK10",TARGET,P+60000,NEXT));
        assertFalse(StageClock.matchesCalendar("Other",TARGET,P+60000,NEXT));
        assertFalse(StageClock.matchesCalendar("Binance1-PK10",TARGET,P+60000-8*3600000,NEXT));
        assertFalse(StageClock.matchesCalendar("Binance1-PK10",TARGET,P+60000,TARGET));
        assertEquals(P+65000,StageClock.effectiveDeadline(TARGET,P+60100,NEXT));
        assertEquals(P+64901,StageClock.effectiveDeadline(TARGET,P+59901,NEXT));
    }
    @Test public void v1UpgradeReopensOriginalPlanAndUnfinishedCursorRollsBack()throws Exception{
        Clock t=new Clock();File file=File.createTempFile("calendar-r35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.disableWriteAheadLogging();db.setForeignKeyConstraintsEnabled(true);
                db.execSQL("PRAGMA recursive_triggers=ON");db.execSQL("PRAGMA synchronous=FULL");
                db.beginTransaction();
                try{
                    ShadowSchemaR35.V1.installMissing(db);
                    db.execSQL("INSERT INTO s35_identity VALUES(1,?,1,?)",new Object[]{DB,ShadowSchemaR35.V1.fingerprint});
                    db.execSQL("INSERT INTO s35_plan VALUES(?,?,?,?,'SHADOW_ONLY')",
                            new Object[]{GAME,TARGET,StageClock.due(TARGET),t.t});
                    db.setVersion(1);db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                db.beginTransaction();
                try{ShadowDatabaseR35.migrate(db,DB);}
                finally{db.endTransaction();}
                assertEquals(1,db.getVersion());
                assertEquals("0",Ledger35Test.text(db,"SELECT count(*) FROM sqlite_master WHERE name='s35_upgrade'"));
            }
            try(var c=new StageClock(file,DB,t)){
                assertEquals("WAIT",c.status(GAME,TARGET,StageClock.Lane.EARLY));
                assertFalse(c.readAck(GAME,TARGET,"PLAN").durable());
                assertEquals(0,c.advance(GAME,t.t,1).plans);
            }
            try(var db=ShadowDatabaseR35.readOnly(file,DB)){
                assertEquals(ShadowSchemaR35.REVISION,db.getVersion());
                assertEquals(ShadowSchemaR35.V1.fingerprint,Ledger35Test.text(db,"SELECT fingerprint FROM s35_identity"));
                assertEquals(ShadowSchemaR35.V2.fingerprint,Ledger35Test.text(db,"SELECT fingerprint FROM s35_upgrade WHERE version=2"));
                assertEquals("1",Ledger35Test.text(db,"SELECT count(*) FROM s35_plan"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
