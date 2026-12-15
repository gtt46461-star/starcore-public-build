package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24.*;
import static com.ethk3.novaonepro.strategyv2.QualificationWindowR26.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256;

/** Full-length synthetic controls. These do not register a live cohort in the app DB. */
@RunWith(AndroidJUnit4.class)
public final class QualificationCaseR24AndroidTest {
    static final long BIRTH=18000,AT=2000000000L;
    static final String BENCH=sha256("CONTROL");
    static final double ALPHA=.01;
    static final class Fixture {
        final SQLiteDatabase db;
        final ModelGenomeSU2 g;
        final String policy;
        Fixture(SQLiteDatabase db,String kind)throws Exception{
            this(db,kind,FamilyRegistryR26.genome("F01"));
        }
        Fixture(SQLiteDatabase db,String kind,ModelGenomeSU2 genome)throws Exception{
            this(db,kind,genome,false);
        }
        Fixture(SQLiteDatabase db,String kind,ModelGenomeSU2 genome,boolean allocate)throws Exception{
            this.db=db;install(db);install(db);
            for(String sql:RuntimeSchemaR26.DDL)
                for(String t:Arrays.asList("evidence_block","cohort","qualification_result","live_model"))
                    if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_"+t+"("))db.execSQL(sql);
            for(String sql:StrategySchemaSU2.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS su2_model_genome("))db.execSQL(sql);
            g=genome.bindBirth(sha256("controlled history"),BIRTH-1);
            policy=g.key();
            db.execSQL("INSERT INTO su2_model_genome(genome_key,canonical_text,formula,tier,origin_op,"
                    +"born_campaign,born_sequence,state,created_at) VALUES(?,?,'formula','F15','CONTROL','CONTROL',?,"
                    +"'LEAGUE',1)",new Object[]{policy,g.text(),BIRTH});
            db.execSQL("INSERT INTO r26_cohort(genome_key,from_sequence,to_sequence,incumbent,protocol,"
                    +"family_alpha) VALUES(?,?,?,?,?,?)",new Object[]{policy,BIRTH,BIRTH+LENGTH,BENCH,PROTOCOL,
                    allocate?AlphaLedgerSU1.family(db,HashingSU1.fields("SU2_LIFETIME_FAMILY",policy)):ALPHA});
            db.execSQL("INSERT INTO r26_live_model(policy_hash,canonical_text,state,state_hash,checkpoint_hash,"
                    +"parent_hash,through_ordinal,genesis_ordinal,born_ordinal,status,updated_at)"
                    +" VALUES(?,?,X'01','controlled','','',?,?,?,'ACTIVE',1)",new Object[]{policy,g.text(),BIRTH-1,BIRTH-1,BIRTH});
            db.beginTransaction();
            try{for(int i=0;i<96;i++)block(i,kind);db.setTransactionSuccessful();}
            finally{db.endTransaction();}
        }
        void block(int i,String kind)throws Exception{
            long from=BIRTH+i*720;
            EvidenceBlockR26 b=new EvidenceBlockR26();
            SettlementSourceR24 t=new SettlementSourceR24();
            for(int j=0;j<720;j++){
                int state=3,compared=3,ratio=4;
                boolean hit=j%10<4;
                if(kind.equals(LOW))hit=j%10<3;
                if(kind.equals(PAIR))ratio=6;
                if(kind.equals("AD04_40_30"))ratio=3;
                if(kind.equals(CAL))hit=j%10<(i<72?8:4);
                if(kind.equals("GAP")){
                    hit=j%10<(i<72?5:1);
                    if(i==0&&j==0)state=0;
                }
                if(kind.equals(COVERAGE)){state=j%10==0?3:2;hit=(j/10)%10<4;}
                if(kind.equals("PENDING")&&i+j==0)state=1;
                if(kind.equals("BENCH")&&i+j==0)compared=0;
                b.add(state,hit,.4,compared,j%10<ratio);
                long open=(from+j)*100;
                long settled=kind.equals("FUTURE")&&i+j==0?AT+1:open+1;
                t.observe(state,open-1,open,settled,AT);
                t.observe(compared,open-1,open,open+1,AT);
            }
            String state=LiveStateR26.hash(b.bytes()),chain=sha256("controlled chain "+i);
            db.execSQL("INSERT INTO r26_evidence_block VALUES(?,?,?,?,?,?)",new Object[]{policy,i,from,from+720,b.bytes(),
                    HashingSU1.fields("R26_BLOCK_COMMIT_V1",state,chain)});
            if(!kind.equals("LEGACY"))
                t.append(db,policy,i,BIRTH,BENCH,from-1,from+719,"",chain,state,true);
        }
        Look look(int offset,long when)throws Exception{
            QualificationWindowR26.Window w=completed(BIRTH,BIRTH+LENGTH+offset*720);
            return new Look(db,policy,g.text(),BIRTH,BENCH,ALPHA,true,w,
                    EvidenceAccumulatorR26.read(db,policy,w,true),when);
        }
        boolean publishLook(Look l)throws Exception{
            db.beginTransaction();
            try{boolean ok=metricsWithin(db,l);db.setTransactionSuccessful();return ok;}
            finally{db.endTransaction();}
        }
    }

    @Test public void fullLengthReasonPrecedenceAndNoMissingSourceRouting()throws Exception{
        for(String[] example:new String[][]{{PAIR,PAIR,"WAIT_ABLATION"},{LOW,LOW,"WAIT_I14"},
                {"GAP","CALENDAR_INCOMPLETE","REPAIR_SOURCE"},{"BENCH","BENCHMARK_CALENDAR_INCOMPLETE","REPAIR_SOURCE"},
                {"FUTURE","INVALID_OR_UNREVEALED_SOURCE","REPAIR_SOURCE"},{"PENDING","PENDING_LABELS","WAIT_SETTLEMENT"},
                {"LEGACY","ORIGINAL_TIMING_UNVERIFIED","REPAIR_SOURCE"},
                {CAL,CAL,"WAIT_R26"},{COVERAGE,COVERAGE,"WAIT_R26"}}){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                Fixture f=new Fixture(db,example[0]);
                Look l=f.look(0,AT);assertTrue(f.publishLook(l));
                assertEquals(example[0],example[1],value(db,"SELECT reason FROM r26_qualification_result"));
                assertEquals(example[0],example[2],value(db,"SELECT status FROM "+WORK));
                assertEquals(example[1],value(db,"SELECT reason FROM "+CASES));
                if("GAP".equals(example[0])){
                    assertEquals("CALENDAR_INCOMPLETE",l.metrics.verdict.reason);
                    assertEquals(CAL,l.metrics.calibration);
                    assertEquals(1,l.metrics.total.missing);
                    assertTrue(l.metrics.ece>.39&&l.metrics.ece<.41);
                }
                if(example[0].equals(PAIR)){
                    assertEquals(27648,l.metrics.verdict.hits);
                    Original o=next(db,"WAIT_ABLATION",l.window.to,AT+1);
                    assertEquals("COMPONENT_NOT_IDENTIFIED",o.hypothesis("").unsupportedReason);
                }
                if(example[0].equals(LOW)){
                    assertEquals(20736,l.metrics.verdict.hits);
                    assertEquals("CROSS_POSITION_STRICT_INTERSECTION_K3",next(db,"WAIT_I14",l.window.to,AT+1).hypothesis("").action);
                }
                if(example[2].startsWith("REPAIR")||"PENDING".equals(example[0]))
                    for(String state:Arrays.asList("WAIT_I14","WAIT_R26","WAIT_ABLATION"))
                        assertNull(next(db,state,l.window.to,AT+1));
                assertEquals(1,((List<?>)report(db).get("cases")).size());
                System.out.println("R24_CONTROL_LOOK n="+l.metrics.total.calendar+" hits="+l.metrics.total.hits
                        +" verdict="+l.metrics.verdict.reason+" calibration="+l.metrics.calibration+" ece="+l.metrics.ece
                        +" health="+l.health+" routed="+example[2]);
            }
        }
    }
    @Test public void twoLooksRetireReopenAndKeepFirstRevealTime()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            String first,proof;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                Fixture f=new Fixture(db,LOW);
                Look old=f.look(0,AT);first=old.id;proof=old.proof;
                assertTrue(f.publishLook(old));assertTrue(f.publishLook(f.look(0,AT+500)));
                assertEquals(Long.toString(AT),value(db,"SELECT revealed FROM "+CASES));
                f.block(96,LOW);
                assertTrue(f.publishLook(f.look(1,AT+1000)));
                assertTrue(f.publishLook(old));
                assertEquals("2",value(db,"SELECT look FROM r26_qualification_result"));
                db.execSQL("UPDATE r26_live_model SET status='RETIRED_PREREGISTERED_CHALLENGER'");
                db.execSQL("UPDATE su2_model_genome SET state='RETIRED'");
                db.execSQL("DELETE FROM r26_evidence_block");
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                install(db);
                assertEquals("2",value(db,"SELECT count(*) FROM "+WORK));
                assertNull(next(db,"WAIT_I14",BIRTH+LENGTH-1,AT+100));
                assertNull(next(db,"WAIT_I14",BIRTH+LENGTH,AT));
                Original archived=next(db,"WAIT_I14",BIRTH+LENGTH,AT+1);
                assertEquals(first,archived.id);assertEquals(proof,archived.proof);
                assertEquals(20736,archived.a.verdict.hits);
                assertEquals("RETIRED",value(db,"SELECT state FROM su2_model_genome"));
                ResearchDutyR24AndroidTest.reject("IMMUTABLE",()->db.execSQL("DELETE FROM "+CASES));
                ResearchDutyR24AndroidTest.reject("DUPLICATE_ORIGINAL",()->db.execSQL("INSERT OR REPLACE INTO "
                        +CASES+" SELECT * FROM "+CASES));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void staleWindowRollbackAndImmutableConflict()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            Fixture f=new Fixture(db,LOW);
            Look first=f.look(0,AT);
            db.beginTransaction();
            try{assertTrue(metricsWithin(db,first));}finally{db.endTransaction();}
            for(String table:new String[]{CASES,WORK,"r26_qualification_result"})
                assertEquals("0",value(db,"SELECT count(*) FROM "+table));
            assertTrue(f.publishLook(first));
            db.execSQL("DELETE FROM r26_evidence_block WHERE block_index=0");
            db.execSQL("DELETE FROM "+SettlementSourceR24.TABLE+" WHERE idx=0");
            f.block(0,PAIR);
            try{f.publishLook(first);fail("changed between reads");}
            catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("WINDOW_CHANGED"));}
            Look changed=f.look(0,AT+300);assertNotEquals(first.proof,changed.proof);
            assertFalse(f.publishLook(changed));assertFalse(f.publishLook(changed));
            assertEquals(first.proof,value(db,"SELECT proof FROM "+CASES));
            assertEquals("CONFLICT",value(db,"SELECT status FROM "+WORK));
            assertEquals("1",value(db,"SELECT count(*) FROM "+CONFLICT));
            assertNull(next(db,"WAIT_I14",BIRTH+LENGTH,AT+3000));
        }
    }
}
