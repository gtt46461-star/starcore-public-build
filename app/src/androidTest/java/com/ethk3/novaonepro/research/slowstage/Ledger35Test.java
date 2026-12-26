package com.ethk3.novaonepro.research.slowstage;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.File;

public final class Ledger35Test {
    static final String DB="fa4ad951-30b5-4e3b-9460-db549c5c3923";
    static String text(SQLiteDatabase db,String query){
        try(Cursor c=db.rawQuery(query,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    @Test public void androidBuildCarriesClosedLedger() throws Exception{
        Class<?> type=Class.forName("com.ethk3.novaonepro.research.slowstage.StageClock");
        assertEquals("SHADOW_ONLY",type.getField("MODE").get(null));
    }
    static final String GAME="minute-v1", ISSUE="202612250528", RESULT="1-2-3-4-5-6-7-8-9-10";
    static final StageClock.Lane EARLY=StageClock.Lane.EARLY,BG=StageClock.Lane.BACKGROUND;
    static final long P=StageClock.due(ISSUE)-60000;
    static final byte[] INPUT={11,22,33},PROOF={42,43},STATE={1,4,8,16};
    static final String ID=com.ethk3.novaonepro.strategyv2.StatsR27.sha256(INPUT);
    static final class Clock implements StageClock.Time{
        long t=P-9000;
        long set(long t){return this.t=t;}
        public long wall(){return t;}
    }
    static File create() throws Exception{return File.createTempFile("r35-events",".db");}
    static StageClock.Commit frame(StageClock c,Clock t,StageClock.Lane lane,long at,int depth){
        return c.freeze(GAME,ISSUE,lane,t.set(at),P+1,at-1,0,P-100,depth,ID,"seed",INPUT);
    }
    static StageClock.Commit settle(StageClock c,Clock t,String issue,long now){
        return c.receipt(GAME,issue,t.set(now),StageClock.due(issue)+1,RESULT,"r1","draw",StageClock.due(issue)+2);
    }
    @Test public void earlyPassAndShadowWinOnceAcrossReopens() throws Exception{
        for(String ticket:new String[]{"PASS","1-1-2-10"}){
            Clock t=new Clock();File file=create();
            try{
                try(var c=new StageClock(file,DB,t)){
                    assertTrue(c.plan(GAME,ISSUE,t.t).inserted);
                    assertFalse(c.plan(GAME,ISSUE,t.t).inserted);
                    assertTrue(frame(c,t,EARLY,P+4000,24).durable());
                    assertEquals("FROZEN",c.status(GAME,ISSUE,EARLY));
                }
                try(var c=new StageClock(file,DB,t)){
                    assertTrue(c.finish(GAME,ISSUE,EARLY,t.set(P+5000),ticket,PROOF).durable());
                    frame(c,t,BG,P+54000,25);
                    c.finish(GAME,ISSUE,BG,t.set(P+55000),"2-3-5-7",PROOF);
                    assertTrue(settle(c,t,ISSUE,P+60005).inserted);
                    assertFalse(settle(c,t,ISSUE,P+60006).inserted);
                    assertNull(c.pending(GAME,ISSUE,P+60005));
                }
                try(var c=new StageClock(file,DB,t)){
                    var sample=c.pending(GAME,null,P+60006);
                    assertEquals(EARLY,sample.lane);assertEquals(ticket,sample.action);assertEquals(RESULT,sample.result);
                    assertArrayEquals(INPUT,c.original(GAME,ISSUE,EARLY,true));
                    assertArrayEquals(PROOF,c.original(GAME,ISSUE,EARLY,false));
                    assertThrows(IllegalStateException.class,()->c.consume(sample,t.t,"stale","m1","v1",ISSUE,STATE));
                    assertEquals("seed",c.version(GAME));
                    assertTrue(c.consume(sample,t.t,"seed","m1","v1",ISSUE,STATE).inserted);
                    assertFalse(c.consume(sample,t.set(P+60007),"seed","m1","v1",ISSUE,STATE).inserted);
                }
                try(var c=new StageClock(file,DB,t)){
                    assertTrue(c.learned(GAME,ISSUE));assertNull(c.pending(GAME,null,P+70000));
                    assertEquals("m1",c.version(GAME));
                    assertArrayEquals(STATE,c.model(GAME,"m1").bytes());
                    assertThrows(IllegalStateException.class,()->c.receipt(GAME,ISSUE,t.t,P+60001,
                            "2-1-3-4-5-6-7-8-9-10","r2","revised",P+60002));
                    assertTrue(c.quarantined(GAME));assertEquals(ticket,c.status(GAME,ISSUE,EARLY));
                }
                try(var read=ShadowDatabaseR35.readOnly(file,DB)){
                    assertEquals("1",text(read,"SELECT count(*) FROM s35_learn"));
                    assertEquals("0",text(read,"SELECT real_allowed FROM s35_selected"));
                    assertEquals("EARLY",text(read,"SELECT lane FROM s35_selected"));
                    assertEquals(ticket.equals("PASS")?"0":"1",text(read,"SELECT depth24_review FROM s35_selected"));
                    assertEquals("ok",text(read,"PRAGMA integrity_check"));
                    assertEquals("1",text(read,"SELECT count(*) FROM s35_conflict"));
                }
            }finally{assertTrue(SQLiteDatabase.deleteDatabase(file));}
        }
    }
    @Test public void missedEarlyReleasesOnlyBackgroundOrNothing() throws Exception{
        for(int depth:new int[]{0,12,23,24,5000}){
            Clock t=new Clock();File file=create();
            try{
                try(var c=new StageClock(file,DB,t)){
                    c.plan(GAME,ISSUE,t.t);
                    assertEquals(0,c.recover(GAME,t.set(P+5000),4));
                    assertEquals(1,c.recover(GAME,t.set(P+5001),4));
                    if(depth!=0){
                        frame(c,t,BG,P+54999,depth);
                        c.finish(GAME,ISSUE,BG,t.set(P+55000),"10-2-5-7",PROOF);
                    }
                }
                try(var c=new StageClock(file,DB,t)){
                    assertEquals(depth==0?1:0,c.recover(GAME,t.set(P+55001),4));
                    assertEquals(0,c.recover(GAME,t.t,4));
                    settle(c,t,ISSUE,P+60005);
                    var sample=c.pending(GAME,null,t.t+1);
                    if(depth==0)assertNull(sample);
                    else{assertEquals(BG,sample.lane);assertEquals(depth,sample.depth);}
                }
            }finally{assertTrue(SQLiteDatabase.deleteDatabase(file));}
        }
    }
    @Test public void refuseEqualityFutureCrossGameAndLateAck() throws Exception{
        Clock t=new Clock();File file=create();
        try{
            try(var c=new StageClock(file,DB,t)){
                c.plan(GAME,ISSUE,t.t);
                assertThrows(IllegalArgumentException.class,()->frame(c,t,EARLY,P+3999,11));
                assertThrows(IllegalArgumentException.class,()->frame(c,t,EARLY,P+3999,5001));
                assertThrows(IllegalArgumentException.class,()->c.freeze(GAME,ISSUE,EARLY,t.set(P+4000),
                        P+1,P+4000,0,P,24,ID,"seed",INPUT));
                assertThrows(IllegalArgumentException.class,()->frame(c,t,EARLY,P+4001,24));
                assertThrows(IllegalArgumentException.class,()->c.freeze(GAME,ISSUE,EARLY,t.t,
                        P+1,P+3999,0,P+4000,24,ID,"seed",INPUT));
                assertThrows(IllegalStateException.class,()->c.freeze("other",ISSUE,EARLY,P+4000,
                        P+1,P+3999,0,P,24,ID,"seed",INPUT));
                frame(c,t,EARLY,P+4000,24);
                t.set(P+5001);
                assertThrows(IllegalArgumentException.class,()->c.finish(GAME,ISSUE,EARLY,P+4999,"1-1-1-3",PROOF));
                assertEquals("LATE_ACK",c.finish(GAME,ISSUE,EARLY,P+4999,"1-1-2-3",PROOF).state);
                assertEquals("1-1-2-3",c.status(GAME,ISSUE,EARLY));
                assertFalse(c.finish(GAME,ISSUE,EARLY,P+4999,"1-1-2-3",PROOF).inserted);
                settle(c,t,ISSUE,P+60005);
                assertNull(c.pending(GAME,null,t.t+100));
            }
            try(var c=new StageClock(file,DB,t)){
                assertEquals("LATE_ACK",c.readAck(GAME,ISSUE,"END_EARLY").state);
                assertNull(c.pending(GAME,null,t.t+100));
            }
        }finally{assertTrue(SQLiteDatabase.deleteDatabase(file));}
    }
    @Test public void sealRejectsDamageAndRollsBackInterruptedInstall() throws Exception{
        for(String test:new String[]{"incomplete","trigger","owner","index","attachment","domain","interruption"}){
            File file=create();
            try{
                if(!test.equals("incomplete")&&!test.equals("interruption")){
                    try(var c=new StageClock(file,DB,new Clock())){c.plan(GAME,ISSUE,P-9000);}
                }
                try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    db.setForeignKeyConstraintsEnabled(true);
                    db.execSQL("PRAGMA recursive_triggers=ON");db.execSQL("PRAGMA synchronous=FULL");
                    switch(test){
                        case "incomplete":db.execSQL(ShadowSchemaR35.LEDGER[0]);break;
                        case "interruption":
                            db.beginTransaction();
                            try{ShadowDatabaseR35.migrate(db,DB);}
                            finally{db.endTransaction();}
                            assertEquals("0",text(db,"SELECT count(*) FROM sqlite_master WHERE name LIKE 's35_%'"));break;
                        case "trigger":
                            db.execSQL("DROP TRIGGER s35_learn_guard");
                            db.execSQL("CREATE TRIGGER s35_learn_guard BEFORE INSERT ON s35_learn BEGIN SELECT 1; END");break;
                        case "index":db.execSQL("DROP INDEX s35_ip");break;
                        case "attachment":db.execSQL("CREATE TRIGGER x AFTER INSERT ON s35_receipt BEGIN SELECT 1; END");break;
                        case "domain":db.setVersion(ShadowSchemaR35.REVISION+1);break;
                    }
                }
                if(test.equals("interruption")){
                    try(var c=new StageClock(file,DB,new Clock())){assertEquals("ABSENT",c.status(GAME,ISSUE,EARLY));}
                }else{
                    String id=test.equals("owner")?DB.replace('a','b'):DB;
                    assertThrows(IllegalStateException.class,()->ShadowDatabaseR35.open(file,id));
                    try(var check=SQLiteDatabase.openOrCreateDatabase(file,null)){
                        assertEquals(test.equals("incomplete")?"0":"1",text(check,"SELECT count(*) FROM s35_plan"));
                    }
                }
            }finally{assertTrue(SQLiteDatabase.deleteDatabase(file));}
        }
    }
    @Test public void lateOldReceiptOrderedByActualAvailabilityAndColdGapsAreImmutable() throws Exception{
        Clock t=new Clock();File file=create();
        String later="202612250529",cold="202612250527";
        try{
            try(var c=new StageClock(file,DB,t)){
                assertTrue(c.gap(GAME,cold,t.t,"COLD_PROCESS"));
                assertThrows(RuntimeException.class,()->c.plan(GAME,cold,P-61000));
                c.plan(GAME,ISSUE,t.t);c.plan(GAME,later,t.t);
                frame(c,t,EARLY,P+3999,12);c.finish(GAME,ISSUE,EARLY,t.set(P+4200),"PASS",PROOF);
                long next=P+60000;
                c.freeze(GAME,later,EARLY,t.set(next+3999),next+1,next+3,0,P-100,24,ID,"seed",INPUT);
                c.finish(GAME,later,EARLY,t.set(next+4100),"3-1-5-9",PROOF);
                settle(c,t,later,P+120010);
                settle(c,t,ISSUE,P+120020);
                t.set(t.t+1);
                var first=c.pending(GAME,null,t.t);
                var second=c.pending(GAME,ISSUE,t.t);
                assertEquals(later,first.issue);
                assertThrows(IllegalStateException.class,()->c.consume(second,t.t,"seed","bad","v1",ISSUE,STATE));
                c.consume(first,t.t,"seed","modelA","v1",later,STATE);
                assertEquals(ISSUE,c.pending(GAME,null,t.t+1).issue);
                c.consume(second,t.set(t.t+2),"modelA","modelB","v1",later,new byte[]{1,4,8,16,32});
            }
            try(var c=new StageClock(file,DB,t)){
                assertEquals("MISSED",c.status(GAME,cold,EARLY));
                assertNull(c.pending(GAME,null,t.t+1));assertEquals("modelB",c.version(GAME));
                assertEquals("modelA",c.model(GAME,"modelB").prior);
            }
        }finally{assertTrue(SQLiteDatabase.deleteDatabase(file));}
    }
    @Test public void midnightAndSqlConstraintDefense() throws Exception{
        String before="202612251440",after="202612260001";
        assertEquals(60000,StageClock.due(after)-StageClock.due(before));
        assertThrows(IllegalArgumentException.class,()->StageClock.due("202602300001"));
        File file=create();Clock t=new Clock();
        try{
            try(var c=new StageClock(file,DB,t)){c.plan(GAME,before,t.t);c.plan(GAME,after,t.t);}
            try(var db=ShadowDatabaseR35.open(file,DB)){
                assertEquals("1",text(db,"PRAGMA foreign_keys"));assertEquals("1",text(db,"PRAGMA recursive_triggers"));
                assertEquals("2",text(db,"PRAGMA synchronous"));
                assertThrows(RuntimeException.class,()->db.execSQL("INSERT INTO s35_receipt VALUES('other',?,?,?,?)",
                        new Object[]{before,StageClock.due(before),StageClock.due(before),"123456789A"}));
                assertThrows(RuntimeException.class,()->db.execSQL("INSERT OR REPLACE INTO s35_plan SELECT * FROM s35_plan"));
                assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM s35_plan"));
                assertEquals("2",text(db,"SELECT count(*) FROM s35_plan"));
                assertEquals("0",text(db,"SELECT count(*) FROM sqlite_master WHERE name LIKE 'v57_%'"));
                System.out.println("SYNTHETIC shadow ledger sqlite="+text(db,"SELECT sqlite_version()")
                        +" sealed="+ShadowSchemaR35.EXACT.fingerprint+" isolated business objects=0");
            }
        }finally{assertTrue(SQLiteDatabase.deleteDatabase(file));}
    }

    @Test public void readOnlyForeignKeyConfigurationIsObservedOnItsOwnHandle()throws Exception{
        File path=create();
        try{
            try(var writer=SQLiteDatabase.openOrCreateDatabase(path,null)){
                writer.disableWriteAheadLogging();writer.execSQL("CREATE TABLE probe(a TEXT)");
            }
            try(var reader=SQLiteDatabase.openDatabase(path.getPath(),null,
                    SQLiteDatabase.OPEN_READONLY)){
                reader.setForeignKeyConstraintsEnabled(true);
                String before=text(reader,"PRAGMA foreign_keys");
                reader.execSQL("PRAGMA foreign_keys=ON");
                String after=text(reader,"PRAGMA foreign_keys");
                System.out.println("R35_READ_ONLY_CONNECTION framework="+before+" local="+after);
                assertEquals("1",after);
                assertTrue(reader.isReadOnly());
            }
        }finally{path.delete();}
    }
}
