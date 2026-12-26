package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.FactorStudyR24.*;

/** Saturation with real compiler and registration. Terminal outcomes
 * in the first cohort are injected, never used as fitness or proof. */
@RunWith(AndroidJUnit4.class)
public final class FactorRound35Test {
    private static void addAtoms(SQLiteDatabase db)throws Exception{
        try(BufferedReader in=new BufferedReader(new InputStreamReader(ApplicationProvider
                .getApplicationContext().getAssets().open("cp4_atom_registry.jsonl"),"UTF-8"))){
            db.beginTransaction();
            try{
                for(String line;(line=in.readLine())!=null;){
                    if(!line.contains("\"family\":\"FREQUENCY\"")&&!line.contains("\"family\":\"ENTROPY\""))continue;
                    AtomSpecCP4 a=AtomSpecCP4.fromAssetLine(line);
                    db.execSQL("INSERT OR IGNORE INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?,?,?,?)",
                            new Object[]{a.atomId,a.specHash,a.canonicalSpec,a.outputType,a.minimumHistory,
                                    a.missingPolicy,a.state,a.family,a.version,a.position});
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }
    @Test public void onlyACompleteCatalogCanProveAPermanentGap()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            FactorStudyR24AndroidTest.catalog(db);pair(db,0,568);
            Pending p=next(db,1000);
            assertFalse(lostAtom(db,p,"WAIT_ATOM_REGISTRATION"));
            db.execSQL("ALTER TABLE research_atom_spec_v2 RENAME TO small_atom_fixture");
            db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,family TEXT NOT NULL,"
                    +"spec_version TEXT NOT NULL,params_json TEXT NOT NULL,position INTEGER NOT NULL,"
                    +"output_type TEXT NOT NULL,min_history INTEGER NOT NULL,spec_hash TEXT NOT NULL UNIQUE,"
                    +"missing_policy TEXT NOT NULL,state TEXT NOT NULL)");
            assertFalse(lostAtom(db,p,"WAIT_ATOM_REGISTRATION"));
            CatalogScale35Test.allAtoms(db);
            assertFalse(lostAtom(db,p,"WAIT_ATOM_REGISTRATION"));
            db.execSQL("ALTER TABLE research_atom_spec_v2 RENAME TO intact_catalog");
            db.execSQL("CREATE VIEW research_atom_spec_v2 AS SELECT * FROM intact_catalog WHERE atom_id NOT IN "
                    +"(SELECT atom_id FROM small_atom_fixture)");
            assertFalse(lostAtom(db,p,"REALTIME_PRIORITY"));
            assertFalse(lostAtom(db,p,"WAIT_HISTORY"));
            assertTrue(lostAtom(db,p,"WAIT_ATOM_REGISTRATION"));
            assertTrue(p.owns(db));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static void pair(SQLiteDatabase db,int n,int cutoff){
        Arm a=new Arm(db,n,0,issue(cutoff)),b=new Arm(db,n,1,issue(cutoff));
        assertNotEquals(a.graph.ast.structuralHash,b.graph.ast.structuralHash);
        tx(db,()->{
            a.insert(db,100+n);b.insert(db,100+n);
            FactorFrontierR24.freeze(db,a,b,100+n);
        });
    }
    static void retire(SQLiteDatabase db){
        tx(db,()->{
            Pending p=next(db,1000);assertNotNull(p);
            p.update(db,"REJECTED","SYNTHETIC_TERMINAL",0,null,null);
            db.execSQL("UPDATE research_action_v2 SET state='REJECTED' WHERE action_id=?",new Object[]{p.action});
        });
    }
    @Test public void saturationMustNotAbandonTheNextRoundOrRecycleAnOldArm()throws Exception{
        File f=file();
        try{
            try(SQLiteDatabase db=open(f)){
                FactorStudyR24AndroidTest.catalog(db);addAtoms(db);
                FactorRoundLedgerR35.ensure(db);
                for(int i=0;i<200;i++){
                    assertEquals(i,nextPair(db));assertTrue(room(db,i));
                    pair(db,i,568);retire(db);
                    if(i<199)retire(db);
                }
                assertFalse(room(db,200));
                assertEquals("400",value(db,"SELECT count(DISTINCT candidate) FROM "+TABLE));
            }
            try(SQLiteDatabase db=open(f)){
                assertEquals(199,next(db,1000).pair);
                retire(db);assertEquals(200,nextPair(db));
                System.out.println("SYNTHETIC_DECLARATIONS 200 arms=400 retired=400 next=200 room="+room(db,200));
                assertTrue("exhaustion stranded the next pair",room(db,200));
                assertFalse(roundReady(db,200,issue(687)));
                assertEquals("R35_FACTOR_REUSED_OR_INCOMPLETE_WINDOW",
                        assertThrows(IllegalStateException.class,()->pair(db,200,687)).getMessage());
                assertTrue(roundReady(db,200,issue(688)));assertFalse(roundReady(db,201,issue(688)));
                pair(db,200,688);
                Arm a=new Arm(db,200,0,issue(688)),b=new Arm(db,200,1,issue(688));
                assertNotEquals(a.graph.ast.structuralHash,new Arm(db,0,0,issue(568)).graph.ast.structuralHash);
                assertEquals(3,a.graph.ast.graphSpec.featureOutputIds.size());
                assertEquals(4,b.graph.ast.graphSpec.featureOutputIds.size());
                assertEquals(FactorSeedR35.original(db,a.candidate,a.action,a.graph.ast).graphs,
                        FactorSeedR35.original(db,b.candidate,b.action,b.graph.ast).graphs);
                pair(db,201,688);assertFalse(room(db,202));
                assertEquals("404",value(db,"SELECT count(DISTINCT candidate) FROM "+FactorStudyR24.source(db)));
                assertEquals("400",value(db,"SELECT count(*) FROM "+TABLE+" WHERE state='REJECTED'"));
                assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM r35_factor_arm"));
            }
            try(SQLiteDatabase db=open(f)){
                FactorRoundLedgerR35.ensure(db);Pending p=next(db,1000);
                assertEquals(200,p.pair);assertEquals(0,p.side);assertTrue(p.owns(db));
                assertEquals(p.ast,new Arm(db,p.pair,p.side,p.source).graph.ast.canonical);
                retire(db);assertFalse(p.owns(db));assertFalse(room(db,202));
                retire(db);assertTrue(room(db,202));assertEquals(201,next(db,1000).pair);
                assertEquals("400",value(db,"SELECT count(*) FROM "+TABLE));
                assertEquals("4",value(db,"SELECT count(*) FROM "+FactorRoundLedgerR35.ARM));
                System.out.println("SYNTHETIC_REOPEN rounds=2 legacyArms=400 laterArms=4 pending=2 nextPair=202 credit=0");
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
