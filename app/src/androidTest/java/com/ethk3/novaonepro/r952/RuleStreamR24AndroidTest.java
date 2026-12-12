package com.ethk3.novaonepro.r952;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.TimeSourceR811;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class RuleStreamR24AndroidTest {
    static final String SEEDS="research_molecule_seed_v2";
    static void setupDatabase(SQLiteDatabase db){
        install(db);
        db.execSQL("CREATE TABLE "+SEEDS+"(seed_hash TEXT PRIMARY KEY,source_seed_id TEXT,position INTEGER,graph_json TEXT,compiler_revision TEXT,source_hash TEXT,state TEXT)");
        db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,spec_hash,params_json,output_type,min_history,missing_policy,state)");
    }
    static void insert(SQLiteDatabase db,String text){
        Map<String,Object> row=StrictCanonicalJson.readObject(text),g=map(row.get("graph"));
        String graph=StrictCanonicalJson.write(g);
        assertEquals(row.get("graphHash"),sha(graph));
        db.execSQL("INSERT INTO "+SEEDS+" VALUES(?,?,?,?,?,?,'VALIDATED')",new Object[]{row.get("graphHash"),
                row.get("seedId"),g.get("position"),graph,REVISION,row.get("sourceSha256")});
    }
    /** Keep a separately verified 4,098th source for a late arrival. */
    static String sourceFile(Context app,SQLiteDatabase db,int n)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        int rows=0;String extra=null;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                new DigestInputStream(app.getAssets().open(ASSET),digest),StandardCharsets.UTF_8))){
            String line;
            while((line=reader.readLine())!=null){
                if(++rows<=n)insert(db,line);else if(rows==n+1)extra=line;
            }
        }
        assertEquals(TOTAL,rows);
        assertEquals(ASSET_SHA,new java.math.BigInteger(1,digest.digest()).toString(16));
        return extra;
    }
    static void atoms(Context app,SQLiteDatabase db)throws Exception{
        Set<String> needed=new HashSet<>();
        try(Cursor c=db.rawQuery("SELECT graph_json FROM "+SEEDS,null)){
            while(c.moveToNext())for(Object node:list(StrictCanonicalJson.readObject(c.getString(0)).get("nodes"))){
                if("ATOM".equals(map(node).get("op")))needed.add(str(map(node),"atomId"));
            }
        }
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                app.getAssets().open("cp4_atom_registry.jsonl"),StandardCharsets.UTF_8))){
            String line;
            while(!needed.isEmpty()&&(line=reader.readLine())!=null){
                int start=line.indexOf("ATOM2-");
                if(start<0||!needed.contains(line.substring(start,start+30)))continue;
                AtomSpecCP4 s=AtomSpecCP4.fromAssetLine(line);
                db.execSQL("INSERT INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?)",new Object[]{s.atomId,s.specHash,
                        s.canonicalSpec,s.outputType,s.minimumHistory,s.missingPolicy,s.state});
                needed.remove(s.atomId);
            }
        }
        assertTrue(needed.isEmpty());
    }
    @Test public void realSeedDirectoryOver4096Uses33Pages()throws Exception{
        Context ctx=ApplicationProvider.getApplicationContext();
        File f=file();String late;
        try(SQLiteDatabase db=open(f)){
            db.beginTransaction();
            try{setupDatabase(db);late=sourceFile(ctx,db,4097);db.setTransactionSuccessful();}
            finally{db.endTransaction();}
            for(int i=0;i<16;i++)tx(db,()->assertEquals(128,appendPage(db,4097,Long.MAX_VALUE)));
            db.beginTransaction();
            try{assertEquals(128,appendPage(db,4097,Long.MAX_VALUE));}
            finally{db.endTransaction();}
        }
        try(SQLiteDatabase db=open(f)){
            assertEquals(2048,number(db,"SELECT count(*) FROM "+INDEX));
            for(int i=16;i<32;i++)tx(db,()->assertEquals(128,appendPage(db,4097,Long.MAX_VALUE)));
            tx(db,()->{
                assertEquals(1,appendPage(db,4097,Long.MAX_VALUE));
                assertEquals(0,appendPage(db,4097,Long.MAX_VALUE));
                assertEquals(4097,number(db,"SELECT max(entry) FROM "+INDEX));
                assertEquals(4097,number(db,"SELECT count(DISTINCT i.seed_hash) FROM "+INDEX+
                        " i JOIN "+SEEDS+" s ON i.seed_hash=s.seed_hash AND i.source_hash=s.source_hash AND i.position=s.position"));
                insert(db,late);
                assertEquals(1,appendPage(db,4098,Long.MAX_VALUE));
                assertEquals(4098,number(db,"SELECT max(entry) FROM "+INDEX));
                assertThrows(android.database.SQLException.class,()->db.execSQL("DELETE FROM "+INDEX+" WHERE entry=1"));
            });
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void exhaustedFoundationStillSeesNewRulesAndExpiredSeats()throws Exception{
        File f=file();long mono=TimeSourceR811.monoNowMs(),now=System.currentTimeMillis();
        String boot=com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30.bootId();
        try(SQLiteDatabase db=open(f)){
            tx(db,()->{
                setupDatabase(db);
                db.execSQL("UPDATE "+WHEEL+" SET revision=?",new Object[]{RECIPES.length});
                assertFalse(ready(db,0,now,mono,boot));
                for(int i=1;i<=2;i++)db.execSQL("INSERT INTO "+SEEDS+" VALUES(?,?,?,?,?,?,'VALIDATED')",
                        new Object[]{sha("sched"+i),"s"+i,1,"control",REVISION,sha("source"+i)});
                assertTrue(ready(db,2,now,mono,boot));
                assertEquals(2,appendPage(db,2,Long.MAX_VALUE));
                assertFalse(ready(db,2,now,mono,boot));
                appendRule(db,new RuleProgramR24(RECIPES[1]),now);
                assertTrue(ready(db,2,now,mono,boot));
                assertNotNull(enqueue(db,now));assertNull(enqueue(db,now));
                Ticket ticket=claim(db,now,mono);assertNotNull(ticket);
                assertFalse(ready(db,2,now,mono,boot));
                assertTrue(ready(db,2,now,mono+LEASE_MS,boot));
                release(db,ticket,"WAIT","DEPENDENCY",null,now,5000);
                assertFalse(ready(db,2,now+4999,mono+10,boot));
                assertTrue(ready(db,2,now+5000,mono+20,boot));
                appendRule(db,new RuleProgramR24(RECIPES[0]),now);
                assertTrue(ready(db,2,now,mono+30,boot));
            });
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void fortiethLeaseDoesNotRemoveFortyFirstIdentity()throws Exception{
        File f=file();long mono=TimeSourceR811.monoNowMs(),now=System.currentTimeMillis();
        RuleProgramR24 p=new RuleProgramR24(RECIPES[0]),q=new RuleProgramR24(RECIPES[1]);
        Ticket[] ticket=new Ticket[40];String[] rolled=new String[1];
        try(SQLiteDatabase db=open(f)){
            tx(db,()->{
                setupDatabase(db);
                // Sparse input hashes here exercise only queue capacity and membership.
                for(int i=1;i<=110;i++)db.execSQL("INSERT INTO "+SEEDS+" VALUES(?,?,?,?,?,?,'VALIDATED')",
                        new Object[]{sha("seed"+i),"s"+i,1+(i%10),"fixture",REVISION,sha("source"+i)});
                assertEquals(110,appendPage(db,110,Long.MAX_VALUE));appendRule(db,p,now);
                for(int i=0;i<40;i++)assertNotNull(enqueue(db,now+i));
                for(int i=0;i<40;i++){ticket[i]=claim(db,now,mono+i);assertNotNull(ticket[i]);}
                assertNull(claim(db,now+99999999,mono+40));appendRule(db,q,now+40);
            });
            db.beginTransaction();
            try{rolled[0]=enqueue(db,now+41);assertNotNull(rolled[0]);}
            finally{db.endTransaction();}
        }
        try(SQLiteDatabase db=open(f)){
            tx(db,()->{
                assertEquals(40,number(db,"SELECT count(*) FROM "+WORK));
                assertEquals(rolled[0],enqueue(db,now+42));
                assertEquals(41,number(db,"SELECT count(*) FROM "+WORK));
                assertEquals(2,number(db,"SELECT sum(cursor) FROM "+STREAM+" WHERE rule='"+q.id+"'"));
                assertEquals(40,number(db,"SELECT sum(cursor) FROM "+STREAM+" WHERE rule='"+p.id+"'"));
                assertNull(claim(db,now+99999999,mono+41));
                Ticket retry=claim(db,now+99999999,mono+LEASE_MS);
                assertNotNull(retry);assertEquals(ticket[0].work,retry.work);assertEquals(2,retry.generation);
                assertFalse(owns(db,ticket[0],mono));assertTrue(owns(db,retry,mono+LEASE_MS));
                release(db,retry,"WAIT","TEST_RECOVERY",null,now,30000);
                Ticket next=claim(db,now,mono+LEASE_MS);assertNotNull(next);assertEquals(rolled[0],next.work);
            });
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void actualMoleculesAndOriginalGraphCompiler()throws Exception{
        Context ctx=ApplicationProvider.getApplicationContext();
        File f=file();
        try(SQLiteDatabase db=open(f)){
            db.beginTransaction();
            try{setupDatabase(db);sourceFile(ctx,db,40);atoms(ctx,db);
                assertEquals(40,appendPage(db,40,Long.MAX_VALUE));db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            Set<String> structures=new HashSet<>();
            for(String expression:RECIPES){
                Ticket[] t=new Ticket[1];
                tx(db,()->{
                    appendRule(db,new RuleProgramR24(expression),System.currentTimeMillis());
                    // Run a full round of this rule at all ten positions.
                    for(int i=0;i<10;i++)assertNotNull(enqueue(db,System.currentTimeMillis()));
                });
                for(int i=0;i<10;i++){
                    tx(db,()->t[0]=claim(db,System.currentTimeMillis(),TimeSourceR811.monoNowMs()));
                    Ticket work=t[0];assertNotNull(work);assertEquals(expression,work.program);
                    SeedRow a=RuleDirectorR24.source(db,work.left,work.position),b=RuleDirectorR24.source(db,work.right,work.position);
                    CandidateAstR952 graph=RuleDirectorR24.lower(db,work,a,b);
                    assertTrue(structures.add(graph.structuralHash));assertNotEquals(a.ast.structuralHash,graph.structuralHash);
                    assertNotEquals(b.ast.structuralHash,graph.structuralHash);
                    assertEquals(graph.structuralHash,CandidateAstR952.parse(graph.canonical).structuralHash);
                    assertEquals(work.position,graph.position);
                    tx(db,()->{
                        RuleDirectorR24.checkSource(db,a);RuleDirectorR24.checkSource(db,b);
                        release(db,work,"TEST_ONLY","COMPILER_EXERCISED",null,System.currentTimeMillis(),0);
                    });
                }
            }
            assertEquals(40,structures.size());
            db.execSQL("UPDATE "+SEEDS+" SET state='RETIRED'");
            assertThrows(IllegalArgumentException.class,()->RuleDirectorR24.source(db,1,1));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
