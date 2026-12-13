package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RuleGrammarR24.*;
import static com.ethk3.novaonepro.r952.RuleTrialR24.TRIAL;

/** Use a real 11-line materialized prefix with only one eligible directed
 * pair order on position one for a new operator. No task, cursor or priority
 * is manually advanced. Logical timestamps apply only to the retry clock. */
@RunWith(AndroidJUnit4.class)
public final class RuleBoundaryR24AndroidTest {
    static final String QUESTION=DESIGNS[0].mechanism;
    static final String FIRST=" FROM "+TRIAL+" WHERE mechanism='"+QUESTION+"'";
    static long structures(SQLiteDatabase db){
        return number(db,"SELECT count(DISTINCT structure)"+FIRST);
    }
    static void runUntil(SQLiteDatabase db,int n){
        long tries=number(db,"SELECT count(*) FROM "+RuleSearchR24.ATTEMPT);
        long known=structures(db);
        while(known<n){
            assertTrue("search did not advance",tries<4000);
            long tick=(++tries)*61000L;
            RuleSearchR24.Proposal p=RuleSearchR24.prepare(db,tick);
            assertNotNull(p);
            if(tries<=16)System.out.println("R24_GENERATED_BOUNDARY "+tries+" "+p.design.mechanism+" "
                    +p.program.id+" "+p.trial.ast.structuralHash+" "+p.trial.meaning.structure);
            tx(db,()->{
                String result=RuleSearchR24.commit(db,p,tick);
                assertNotEquals("STALE_SELECTION",result);
                if(!"OPERATOR_READY".equals(result))return;
                assertNotNull(p.trial);
                String id=enqueue(db,tick);
                Ticket t=claim(db,tick,RuleDirectorR24.mono());
                assertNotNull(t);assertEquals(id,t.work);assertEquals(1,t.position);
                assertEquals(p.program.id,t.rule);
                assertEquals(p.trial.ast.structuralHash,value(db,"SELECT ast FROM "+TRIAL+" WHERE rule='"+t.rule+"'"));
                assertEquals(p.trial.first.hash,value(db,"SELECT seed_hash FROM "+INDEX+" WHERE entry="+t.left));
                assertEquals(p.trial.second.hash,value(db,"SELECT seed_hash FROM "+INDEX+" WHERE entry="+t.right));
                release(db,t,"TEST_ONLY","COMPILE_EXPERIMENT_NO_TRAIN_CREDIT",null,tick,0);
            });
            if(p.design.mechanism.equals(QUESTION)){
                long after=structures(db);
                if(after>known){
                    assertNotNull(p.trial);
                    System.out.println("R24_STRUCTURE "+after+" "+tries+" "+p.variant+" "+p.design.mechanism+" "
                            +p.program.id+" "+p.trial.ast.structuralHash+" "+p.trial.meaning.structure+" "+p.program.program);
                }
                known=after;
            }
            if(tries==16){
                assertEquals(16,number(db,"SELECT count(DISTINCT mechanism) FROM "+TRIAL));
                assertEquals(16,number(db,"SELECT count(DISTINCT witness) FROM "+RuleSearchR24.PROGRAM));
                assertEquals(16,number(db,"SELECT count(DISTINCT structure) FROM "+TRIAL));
                System.out.println("R24_MECHANISM16 "+p.design.mechanism+" "+p.program.id+" "+p.trial.ast.structuralHash);
            }
        }
        assertEquals(n,known);
        assertEquals(1,number(db,"SELECT count(DISTINCT first_seed||':'||second_seed)"+FIRST));
        assertEquals(0,number(db,"SELECT count(*) FROM "+WORK+" WHERE action_id IS NOT NULL OR task_id IS NOT NULL"));
    }
    @Test public void sameRegisteredDesignCompilesFortyOneDifferentTopologiesOnTheSamePair()throws Exception{
        File f=file();Context app=ApplicationProvider.getApplicationContext();
        try{
            String last;
            try(SQLiteDatabase db=open(f)){
                db.beginTransaction();
                try{
                    setupDatabase(db);sourceFile(app,db,11);atoms(app,db);
                    assertEquals(11,appendPage(db,11,Long.MAX_VALUE));
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                runUntil(db,40);
                last=value(db,"SELECT ast"+FIRST+" ORDER BY variant DESC LIMIT 1");
            }
            try(SQLiteDatabase db=open(f)){
                assertTrue(RuleSearchR24.installed(db));
                assertEquals(40,structures(db));assertEquals(last,value(db,"SELECT ast"+FIRST+" ORDER BY variant DESC LIMIT 1"));
                runUntil(db,42);
                assertTrue(number(db,"SELECT count(*) FROM "+RuleSearchR24.ATTEMPT+" WHERE result='GRAMMAR_INACTIVE_INPUT'")>0);
                assertThrows(RuntimeException.class,()->db.execSQL("INSERT OR REPLACE INTO "+TRIAL+" SELECT * FROM "+TRIAL));
                assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+TRIAL+" SET nodes=nodes+1"));
                assertEquals(42,structures(db));
            }
            // Reconstruct the ordered stream from a separate database open.
            // Never look up the 16th design or the 41st topology by a hash from the producer.
            try(SQLiteDatabase read=open(f);
                android.database.Cursor rows=read.rawQuery("SELECT mechanism,rule,ast,structure,at_ms FROM "
                       +TRIAL+" ORDER BY at_ms,rule",null)){
                Set<String> designs=new LinkedHashSet<>(),graphs=new LinkedHashSet<>();
                String origin=null;long time=0;
                while(rows.moveToNext()){
                    assertTrue(rows.getLong(4)>time);time=rows.getLong(4);
                    String mechanism=rows.getString(0);
                    if(origin==null)origin=mechanism;
                    String value=mechanism+" "+rows.getString(1)+" "+rows.getString(2)+" "+rows.getString(3);
                    if(designs.add(mechanism)&&designs.size()<=16)
                        System.out.println("R24_COLD_BOUNDARY "+designs.size()+" "+value);
                    if(origin.equals(mechanism)&&graphs.add(rows.getString(3)))
                        System.out.println("R24_COLD_SHAPE "+graphs.size()+" "+value);
                }
                assertTrue(designs.size()>=16);
                assertEquals(42,graphs.size());
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
