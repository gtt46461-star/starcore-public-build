package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.lang.reflect.Field;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.WindowClockR24.*;
import static com.ethk3.novaonepro.r952.WindowAdmissionR24.*;

/** Controlled history only. No candidate, future or formal entry may be created. */
@RunWith(AndroidJUnit4.class)
public final class WindowAdmissionR24AndroidTest {
    private static final int BASE=1400;
    private static final String AST=V51ChecksumEngine.sha256("R24_TEST_ONLY");
    private static String key(int i){return TargetIssueResolver.fromSequenceOrdinalSU1(BASE+i);}
    private static long opens(int i){return 1700000000000L+60000L*i;}
    private static Models.Draw draw(int i){
        Models.Draw d=new Models.Draw();d.issue=key(i);d.openTime=opens(i);
        for(int j=0;j<10;j++)d.numbers[j]=(i+j)%10+1;
        return d;
    }
    private static void add(SQLiteDatabase db,int i,boolean complete){
        Models.Draw d=draw(i);
        String hash=DrawHashR36.sha256V2(d);
        Object[] args=new Object[13];args[0]=d.issue;args[1]=d.openTime;args[2]=hash;
        for(int j=0;j<10;j++)args[j+3]=d.numbers[j];
        db.execSQL("INSERT INTO draws VALUES(?,?,?,0,?,?,?,?,?,?,?,?,?,?)",args);
        db.execSQL("INSERT INTO "+AUTH+" VALUES(?,'CONFIRMED_CANONICAL_DRAW',?)",new Object[]{d.issue,hash});
        db.execSQL("INSERT INTO "+TASK+" VALUES(?,?)",new Object[]{d.issue,complete?"COMPLETED":"NO_PREDRAW_CANONICAL_TERMINAL"});
        db.execSQL("INSERT INTO "+PRE+" VALUES(?,'old',?,?)",new Object[]{d.issue,d.openTime-1,AST});
    }
    private static void setup(SQLiteDatabase db,int n,int suffix)throws Exception{
        db.beginTransaction();
        try{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            db.execSQL("INSERT INTO app_state VALUES('cp12_training_history_generation','0',0),('r343_rolling_canonical_epoch','0',0)");
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,draw_hash_v2 TEXT,dirty INTEGER,"
                    +"n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)");
            db.execSQL("CREATE VIEW "+DrawDependencyInputCP12.SOURCE+" AS SELECT * FROM draws");
            db.execSQL("CREATE TABLE "+AUTH+"(target_issue TEXT PRIMARY KEY,status TEXT,canonical_draw_hash TEXT)");
            db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,status TEXT)");
            db.execSQL("CREATE TABLE "+PRE+"(target_issue TEXT PRIMARY KEY,candidate_id TEXT,captured_at INTEGER,context_hash TEXT)");
            db.execSQL("CREATE TABLE "+ResearchEvaluationRunR967.ALL+"(candidate_id TEXT PRIMARY KEY,trained_until_issue TEXT)");
            db.execSQL("INSERT INTO "+ResearchEvaluationRunR967.ALL+" VALUES('old',?)",new Object[]{key(-5)});
            db.execSQL("CREATE TABLE "+REV+"(generation INTEGER PRIMARY KEY AUTOINCREMENT,source_table TEXT NOT NULL,"
                    +"source_rowid INTEGER NOT NULL,UNIQUE(source_table,source_rowid))");
            Field src=ResearchMigrationRegistryR952.class.getDeclaredField("CP8_DDL");src.setAccessible(true);
            int triggers=0;
            for(String ddl:(String[])src.get(null))for(String name:new String[]{"draws",TASK,AUTH,PRE})
                if(ddl.contains("CREATE TRIGGER IF NOT EXISTS cp8_revision_"+name+"_")){db.execSQL(ddl);triggers++;}
            assertEquals(12,triggers);
            for(String op:new String[]{"INSERT","UPDATE","DELETE"}){
                db.execSQL("CREATE TRIGGER test_draw_"+op+" AFTER "+op+" ON draws BEGIN UPDATE app_state SET state_value=state_value+1; END");
                db.execSQL("CREATE TRIGGER test_auth_"+op+" AFTER "+op+" ON "+AUTH+
                        " BEGIN UPDATE app_state SET state_value=state_value+1 WHERE state_key='r343_rolling_canonical_epoch'; END");
            }
            WindowClockR24.attach(db);WindowAdmissionR24.install(db);
            for(int i=0;i<n;i++)add(db,i,i>=n-suffix);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private static Plan check(SQLiteDatabase db,int n,int h,boolean bound){
        return inspect(db,AST,key(n-1),h,bound,Collections.emptySet(),false,false);
    }
    private static int scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }
    @Test public void preserveOriginalWaitingDetailsAndProgressAfterNext21Draws()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,520,0);
            Plan shortPeer=check(db,520,120,false);
            assertEquals("WAIT_HISTORY|required=541|actual=520|oldest="+key(0)+"|cutoff="+key(519),shortPeer.proposalWait());
            for(int i=520;i<541;i++)add(db,i,false);
            Plan ready=check(db,541,120,false);assertEquals("",ready.proposalWait());
            assertEquals(300,ready.parts[1].n);assertEquals(120,ready.parts[3].n);
            db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{key(519)});
            Plan gap=check(db,541,120,false);
            assertEquals("WAIT_HISTORY|required=541|actual=21|gap="+key(518)+"/"+key(520)+"|cutoff="+key(540),
                    gap.proposalWait());
        }
    }
    @Test public void fourPartitionsAndBothExactBoundaries()throws Exception{
        for(int h:new int[]{20,500})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            int n=h+421;
            setup(db,n-1,n-1);
            Plan shortPlan=check(db,n-1,h,true);
            assertEquals("WAIT_HISTORY",shortPlan.reason);assertEquals(key(-1),shortPlan.parts[0].firstGap);
            add(db,n-1,true);
            Plan full=check(db,n,h,true);
            assertEquals(1,full.readRows);assertEquals(n,full.rows);assertEquals("",full.reason);
            assertEquals(n,full.longestConfirmed);assertEquals(n,full.longestCompleted);
            int[] first={0,h,h+300,h+301},size={h,300,1,120};
            List<Models.Draw> loaded=new ArrayList<>();for(int i=0;i<n;i++)loaded.add(draw(i));
            List<Models.Draw> actual=DevelopmentProductionCP12.selectHistoryCP12(loaded,h,true);
            full.verifySelected(actual);DevelopmentProductionCP12.verifyDevelopmentHistoryCP12(db,actual,true);
            for(int i=0;i<4;i++){
                assertEquals(size[i],full.parts[i].n);assertEquals(size[i],full.parts[i].needSettlement);
                assertEquals((i%2==1)?size[i]:0,full.parts[i].needWitness);
                assertEquals(size[i],full.parts[i].available);
                Object[] p={key(first[i])};
                db.execSQL("UPDATE "+TASK+" SET status='PENDING' WHERE target_issue=?",p);
                Plan held=check(db,n,h,true);
                assertFalse(full.current(db));
                assertEquals("WAIT_AUTHORITATIVE_SETTLEMENT",held.reason);
                assertEquals(p[0],held.parts[i].firstGap);assertEquals(size[i]-1,held.parts[i].available);
                try{DevelopmentProductionCP12.verifyDevelopmentHistoryCP12(db,actual,true);fail();}
                catch(DevelopmentProductionCP12.Wait expected){assertEquals(held.reason,expected.reason);}
                db.execSQL("UPDATE "+TASK+" SET status='COMPLETED' WHERE target_issue=?",p);
                db.execSQL("DELETE FROM draws WHERE issue=?",p);
                Plan gap=check(db,n,h,true);
                assertEquals("WAIT_HISTORY",gap.reason);assertEquals(p[0],gap.parts[i].firstGap);
                assertEquals(size[i]-1,gap.parts[i].available);
                db.execSQL("DELETE FROM "+AUTH+" WHERE target_issue=?",p);
                db.execSQL("DELETE FROM "+TASK+" WHERE target_issue=?",p);
                db.execSQL("DELETE FROM "+PRE+" WHERE target_issue=?",p);
                add(db,first[i],true);
            }
            assertEquals("",check(db,n,h,true).reason);
            assertEquals("",inspect(db,AST,key(n-1),h,true,Collections.emptySet(),true,true).reason);
        }
    }
    @Test public void missingProofDoesNotBlockIndependentDrawsOrPromoteTerminal()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,921,153);
            for(int h:new int[]{20,500}){
                Plan held=check(db,921,h,true);
                assertEquals("WAIT_AUTHORITATIVE_SETTLEMENT",held.reason);assertEquals(153,held.longestCompleted);
                assertEquals("",check(db,921,h,false).reason);
                db.beginTransaction();
                try{held.record(db,"FAMILY:BANDIT");db.setTransactionSuccessful();}finally{db.endTransaction();}
                assertEquals(4,scalar(db,"SELECT count(*) FROM "+TABLE));
                assertEquals(h+421,scalar(db,"SELECT sum(completed_required) FROM "+TABLE));
                assertEquals(420,scalar(db,"SELECT sum(predraw_required) FROM "+TABLE));
                assertEquals(153,scalar(db,"SELECT sum(available) FROM "+TABLE));
                assertEquals(768,scalar(db,"SELECT count(*) FROM "+TASK+" WHERE status='NO_PREDRAW_CANONICAL_TERMINAL'"));
            }
            Plan state=check(db,921,500,false);
            assertEquals(921,state.rows);
            // Only the CP12 contiguous suffix sets the unbound training denominator.
            assertEquals(300,state.parts[1].n);assertEquals(120,state.parts[3].n);
            assertEquals(780,check(db,921,20,false).parts[1].n);
        }
    }
    @Test public void rejectLateWitnessStaleCommitAndAuthorityChange()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,441,441);
            Plan ready=check(db,441,20,true),plain=check(db,441,20,false);
            assertEquals("",ready.reason);
            db.execSQL("UPDATE "+PRE+" SET captured_at=? WHERE target_issue=?",new Object[]{opens(440),key(440)});
            assertFalse(ready.current(db));assertTrue(plain.current(db));
            db.beginTransaction();
            try{ready.record(db,"DEV:BANDIT");fail();}
            catch(DevelopmentProductionCP12.Wait expected){assertEquals("TRAIN_HISTORY_CHANGED",expected.reason);}
            finally{db.endTransaction();}
            assertEquals(0,scalar(db,"SELECT count(*) FROM "+TABLE));
            Plan rejected=check(db,441,20,true);
            assertEquals(119,rejected.parts[3].witness);
            assertEquals(key(440),rejected.parts[3].firstGap);assertEquals("WAIT_BOUND_FEATURE_HISTORY",rejected.reason);
            db.execSQL("UPDATE "+AUTH+" SET canonical_draw_hash='bad' WHERE target_issue=?",new Object[]{key(40)});
            Plan bad=check(db,441,20,false);assertEquals("WAIT_AUTHORITATIVE_DRAW",bad.reason);
            assertEquals("202001011440",bad.parts[1].firstGap);assertFalse(plain.current(db));
            assertEquals(400,bad.longestConfirmed);
            db.execSQL("UPDATE "+AUTH+" SET canonical_draw_hash=? WHERE target_issue=?",
                    new Object[]{DrawHashR36.sha256(draw(40)),key(40)});
            assertEquals("",check(db,441,20,false).reason);
            db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{key(41)});
            assertEquals("202001020001",check(db,441,20,false).parts[1].firstGap);
        }
    }
}
