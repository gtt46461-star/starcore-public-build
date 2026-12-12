package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.TimeSourceR811;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RuleGrammarR24.*;

@RunWith(AndroidJUnit4.class)
public final class RuleSearchR24AndroidTest {
    @Test public void durableGrammarRecoversStaleSelectionAndDefersCompilationCredit() throws Exception{
        File f=file();
        try{
            try(SQLiteDatabase db=open(f)){
                tx(db,()->{install(db);install(db);});
                assertTrue(RuleSearchR24.installed(db));
                assertEquals(DESIGNS.length,number(db,"SELECT count(*) FROM "+RuleSearchR24.DESIGN));
                RuleSearchR24.Proposal p=RuleSearchR24.prepare(db,1000);
                db.beginTransaction();
                try{
                    assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,p,1000));
                    assertEquals(10,number(db,"SELECT count(*) FROM "+STREAM));
                }finally{db.endTransaction();}
                assertEquals(0,number(db,"SELECT count(*) FROM "+STREAM));
                assertEquals(0,number(db,"SELECT count(*) FROM "+RuleSearchR24.ATTEMPT));
                for(int i=0;i<15;i++){
                    RuleSearchR24.Proposal current=RuleSearchR24.prepare(db,1000);
                    assertEquals(DESIGNS[i].mechanism,current.design.mechanism);
                    tx(db,()->{
                        assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,current,1000));
                        assertEquals("STALE_SELECTION",RuleSearchR24.commit(db,current,1000));
                    });
                }
                tx(db,()->assertEquals("STALE_SELECTION",RuleSearchR24.commit(db,p,2000)));
            }
            try(SQLiteDatabase db=open(f)){
                tx(db,()->install(db));
                for(int i=15;i<DESIGNS.length;i++){
                    RuleSearchR24.Proposal current=RuleSearchR24.prepare(db,2000);
                    assertEquals(DESIGNS[i].mechanism,current.design.mechanism);
                    tx(db,()->assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,current,2000)));
                }
                assertEquals(10*DESIGNS.length,number(db,"SELECT count(*) FROM "+STREAM));
                assertEquals(0,number(db,"SELECT count(*) FROM "+WORK));
                assertEquals(0,number(db,"SELECT count(*) FROM "+RuleSearchR24.EDGE));
                RuleSearchR24.Proposal next=RuleSearchR24.prepare(db,2000);
                assertEquals(1,next.variant);
                assertNotEquals(next.program.id,new RuleProgramR24(next.design.skeleton).id);
                assertEquals("L R ADD R SUBTRACT",next.program.program);
                tx(db,()->assertEquals("GRAMMAR_INACTIVE_INPUT",RuleSearchR24.commit(db,next,2000)));
                assertEquals(DESIGNS.length,number(db,"SELECT count(*) FROM "+RuleSearchR24.PROGRAM));
                RuleSearchR24.Proposal changed=RuleSearchR24.prepare(db,2000);
                assertNotEquals(next.design.mechanism,changed.design.mechanism);
                tx(db,()->assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,changed,2000)));
                try{db.execSQL("UPDATE "+RuleSearchR24.PROGRAM+" SET variant=variant+99");fail();}
                catch(RuntimeException denied){assertTrue(denied.toString(),denied.toString().contains("R24_IMMUTABLE_SEARCH"));}
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void registeredOperatorsReachVerifiedRawSeedsAndTheOrdinaryCompiler()throws Exception{
        File f=file();Context app=ApplicationProvider.getApplicationContext();
        try(SQLiteDatabase db=open(f)){
            db.beginTransaction();
            try{
                setupDatabase(db);sourceFile(app,db,40);atoms(app,db);assertEquals(40,appendPage(db,40,Long.MAX_VALUE));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            assertTrue(RuleSearchR24.canExpand(db,System.currentTimeMillis()));
            Set<String> structures=new HashSet<>(),operators=new HashSet<>();
            for(int step=0;step<DESIGNS.length;step++){
                RuleSearchR24.Proposal proposal=RuleSearchR24.prepare(db,100);
                tx(db,()->assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,proposal,100)));
            }
            for(int i=0;i<DESIGNS.length;i++){
                Ticket[] ticket=new Ticket[1];
                tx(db,()->{
                    assertNotNull(enqueue(db,1000));
                    ticket[0]=claim(db,1000,TimeSourceR811.monoNowMs());
                });
                Ticket t=ticket[0];assertNotNull(t);assertTrue(operators.add(t.program));
                assertEquals(1,t.position);
                ModernSeedFactoryCP12.SeedRow a=RuleDirectorR24.source(db,t.left,t.position);
                ModernSeedFactoryCP12.SeedRow b=RuleDirectorR24.source(db,t.right,t.position);
                CandidateAstR952 child=RuleDirectorR24.lower(db,t,a,b);
                assertTrue(structures.add(child.structuralHash));
                assertEquals(t.position,child.position);
                assertEquals(child.structuralHash,CandidateAstR952.parse(child.canonical).structuralHash);
                tx(db,()->{
                    RuleDirectorR24.checkSource(db,a);RuleDirectorR24.checkSource(db,b);
                    release(db,t,"TEST_ONLY","RAW_COMPILER",null,1000,0);
                });
            }
            assertEquals(DESIGNS.length,structures.size());
            assertEquals(0,number(db,"SELECT count(*) FROM "+WORK+" WHERE action_id IS NOT NULL OR task_id IS NOT NULL"));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
