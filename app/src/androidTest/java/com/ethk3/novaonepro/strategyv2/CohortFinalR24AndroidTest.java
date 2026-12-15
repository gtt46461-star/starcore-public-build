package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.QualificationWindowR26.*;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.scalar;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.tx;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.count;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

@RunWith(AndroidJUnit4.class)
public class CohortFinalR24AndroidTest {
    static final long END=BIRTH+LENGTH;
    static void create(SQLiteDatabase db){
        db.execSQL(com.ethk3.novaonepro.CertificateOriginR24.DDL);
        db.execSQL(com.ethk3.novaonepro.CertificateOriginR24.LOCK);
        db.execSQL(com.ethk3.novaonepro.CertificateOriginR24.UNIQUE);
        for(String sql:RuntimeSchemaR26.DDL)
            if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_"))db.execSQL(sql);
        for(String sql:StrategySchemaSU2.DDL)
            if(sql.startsWith("CREATE TABLE IF NOT EXISTS su2_"))db.execSQL(sql);
        for(String sql:SqlStatementsSU1.SQL)
            if(sql.startsWith("CREATE TABLE IF NOT EXISTS su1_family_budget")||sql.startsWith("CREATE TABLE IF NOT EXISTS su1_alpha_reservation"))db.execSQL(sql);
        QualificationCaseR24.install(db);
    }
    static String sibling(SQLiteDatabase db){
        String base=sha256("existing base");
        db.execSQL("INSERT INTO r26_live_model(policy_hash,canonical_text,state,state_hash,checkpoint_hash,"
                +"parent_hash,through_ordinal,genesis_ordinal,born_ordinal,status,updated_at,family_id)"
                +" VALUES(?,'body',X'01','controlled','','',?,?,?,'ACTIVE',1,'F01')",new Object[]{base,BIRTH-1,BIRTH-1,BIRTH});
        return base;
    }
    static void readyForCheck(SQLiteDatabase db,String challenger){
        String base=sibling(db);
        db.execSQL("UPDATE r26_live_model SET family_id='F01' WHERE policy_hash=?",new Object[]{challenger});
        tx(db,()->ShadowAdmissionR26.register(db,challenger,"F01",BIRTH,base));
        db.execSQL("UPDATE r26_cohort SET checked_sequence=?,state='R26_CERT_AGGREGATES_NOT_COMPLETE' WHERE genome_key=?",
                new Object[]{END,challenger});
    }
    static long retire(SQLiteDatabase db,long at){
        long[] retired={-1};
        tx(db,()->retired[0]=ShadowAdmissionR26.retireOne(db,at,AT+10));
        return retired[0];
    }
    @Test public void firstCheckWithoutJudgementNeverAuthorizesEviction()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);Fixture fx=new Fixture(db,"PENDING");readyForCheck(db,fx.policy);
            assertEquals(0,count(db,"r26_qualification_result"));
            assertEquals(0,retire(db,END));
            assertEquals(0,retire(db,END+STRIDE));
            assertEquals(2,ShadowAdmissionR26.count(db,"F01"));
        }
    }

    static QualificationCaseR24.Look registered(Fixture f,int look)throws Exception{
        SQLiteDatabase db=f.db;
        double[] family={0};
        tx(db,()->{
            family[0]=AlphaLedgerSU1.family(db,HashingSU1.fields("SU2_LIFETIME_FAMILY",f.policy));
            db.execSQL("UPDATE r26_cohort SET family_alpha=? WHERE genome_key=?",new Object[]{family[0],f.policy});
        });
        var w=completed(BIRTH,END+STRIDE*(look-1));
        return new QualificationCaseR24.Look(db,f.policy,f.g.text(),BIRTH,BENCH,family[0],true,w,
                EvidenceAccumulatorR26.read(db,f.policy,w,true),AT);
    }
    static String finish(SQLiteDatabase db,QualificationCaseR24.Look candidate,long next)throws Exception{
        db.beginTransaction();
        try{
            String result=CohortFinalR24.finish(db,candidate,next,AT+2);
            db.setTransactionSuccessful();return result;
        }finally{db.endTransaction();}
    }
    @Test public void terminalRefusalOnlyOnceAcrossRollbackRestartAndRechecking()throws Exception{
        File file=File.createTempFile("ad04-",".db");
        try{
            QualificationCaseR24.Look look;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                create(db);Fixture f=new Fixture(db,QualificationCaseR24.LOW);readyForCheck(db,f.policy);
                look=registered(f,1);
                assertEquals("SOURCE_COMPLETE",look.health);
                assertEquals(QualificationCaseR24.LOW,look.reason);
                assertNull(CohortFinalR24.due(db,f.policy,BIRTH,END-1));
                assertEquals(1,CohortFinalR24.due(db,f.policy,BIRTH,END+STRIDE).look);
                db.beginTransaction();
                try{
                    assertTrue(CohortFinalR24.finish(db,look,END,AT+1).startsWith("R24_FINAL_REFUSED"));
                    assertEquals(1,count(db,CohortFinalR24.FINAL));
                }finally{db.endTransaction();}
                for(String table:List.of(CohortFinalR24.FINAL,"r26_look","su1_alpha_reservation",
                        "r26_qualification_result",QualificationCaseR24.CASES))assertEquals(table,0,count(db,table));
                assertEquals(0,retire(db,END));
                assertTrue(finish(db,look,END).startsWith("R24_FINAL_REFUSED"));
                assertEquals(0,count(db,"su2_certificate"));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                create(db);
                assertEquals("R24_ALREADY_FINAL:REFUSED",finish(db,look,END));
                for(String table:List.of(CohortFinalR24.FINAL,"r26_look","su1_alpha_reservation",
                        "r26_qualification_result",QualificationCaseR24.CASES))assertEquals(table,1,count(db,table));
                assertNull(CohortFinalR24.due(db,look.policy,BIRTH,END+STRIDE-1));
                assertEquals(2,CohortFinalR24.due(db,look.policy,BIRTH,END+STRIDE).look);
                assertEquals(0,retire(db,END+STRIDE));
                assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM "+CohortFinalR24.FINAL));
                db.execSQL("INSERT INTO su2_mainline_choice VALUES(?, ?,0,NULL,'CONTROL',1,1)",
                        new Object[]{BIRTH,"SU2:"+look.policy});
                assertEquals(0,retire(db,END));
                db.execSQL("INSERT INTO su2_mainline_choice VALUES(?, ?,0,NULL,'CONTROL',1,1)",new Object[]{END,"BASE"});
                db.execSQL("UPDATE r26_live_model SET status='INACTIVE' WHERE policy_hash<>?",new Object[]{look.policy});
                assertEquals(0,retire(db,END));
                db.execSQL("UPDATE r26_live_model SET status='ACTIVE'");
                assertEquals(1,retire(db,END));assertEquals(0,retire(db,END));
                assertEquals(1,ShadowAdmissionR26.count(db,"F01"));
                assertEquals(1,count(db,"su1_alpha_reservation"));
                assertEquals("01",scalar(db,"SELECT hex(state) FROM r26_live_model WHERE status LIKE 'RETIRED%'"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void delayedLookReclaimsOnlyItsOriginalWindowAndNeverCherryPicksTheSecond()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);var f=new Fixture(db,"AD04_40_30");readyForCheck(db,f.policy);
            var first=registered(f,1);assertEquals("PASS",first.reason);
            f.block(96,QualificationCaseR24.LOW);var later=registered(f,2);
            assertEquals("R24_FIRST_WINDOW_OR_FAMILY_MISMATCH",finish(db,later,END+STRIDE));
            assertEquals(0,count(db,"r26_look"));
            assertTrue(finish(db,first,END+STRIDE).startsWith("R24_FINAL_SUPERSEDED"));
            assertEquals(first.original.digest,scalar(db,"SELECT evidence FROM "+CohortFinalR24.FINAL));
            assertEquals(0,count(db,"su2_certificate"));
            assertEquals(0,retire(db,END+STRIDE));
            String result=finish(db,later,END+STRIDE);
            assertTrue(result,result.startsWith("SU2_CERT_ISSUED"));
            assertEquals(2,count(db,CohortFinalR24.FINAL));
            assertEquals(2,count(db,"su1_alpha_reservation"));
            assertEquals(1,count(db,"su2_certificate"));
            assertEquals("2",scalar(db,"SELECT look FROM su2_certificate"));
            assertEquals(0,retire(db,END+STRIDE));
            var active=CertificateSU2.read(db,f.policy,AT+3);assertNotNull(active);
            db.execSQL("INSERT INTO r26_certificate_revocation VALUES(?,'ISOLATED_REVOCATION',?)",new Object[]{active.certificate,AT+4});
            assertNull(CertificateSU2.read(db,f.policy,AT+5));
            assertEquals("R24_ALREADY_FINAL:ISSUED",finish(db,later,END+STRIDE));
            assertEquals(1,count(db,"su2_certificate"));assertEquals(2,count(db,"r26_look"));
            assertEquals(1,retire(db,END+STRIDE));
        }
    }

    @Test public void equalFortyPercentIsNotEvidenceOfOutperformance()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);var fx=new Fixture(db,"EQUAL");readyForCheck(db,fx.policy);
            var l=registered(fx,1);
            assertEquals(QualificationCaseR24.PAIR,l.reason);
            assertTrue(finish(db,l,END).startsWith("R24_FINAL_REFUSED"));
            assertEquals(0,count(db,"su2_certificate"));
        }
    }

    static void mini(SQLiteDatabase db,String policy,String benchmark){
        db.execSQL("INSERT INTO r26_live_model(policy_hash,canonical_text,state,state_hash,checkpoint_hash,"
                +"parent_hash,through_ordinal,genesis_ordinal,born_ordinal,status,updated_at,family_id)"
                +" VALUES(?,'body',X'01','controlled','','',?,?,?,'ACTIVE',1,'F02')",new Object[]{policy,BIRTH-1,BIRTH-1,BIRTH});
        db.execSQL("INSERT INTO r26_cohort(genome_key,from_sequence,to_sequence,incumbent,protocol,family_alpha)"
                +" VALUES(?,?,?,?,?,?)",new Object[]{policy,BIRTH,END,benchmark,PROTOCOL,.01});
    }
    static void pending(SQLiteDatabase db,String key){
        db.execSQL("INSERT INTO su2_live_decision VALUES(?,?,1,7,1,.1,.4,100,200,NULL,NULL)",new Object[]{key,BIRTH});
    }
    @Test public void pendingPairDoesNotBlockTheSecondCohortAndBothEventsAreRequired()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);mini(db,"a","baseA");mini(db,"b","baseB");pending(db,"a");pending(db,"baseA");
            assertNull(CohortQueueR24.next(db,BIRTH,AT));
            var a=CohortQueueR24.next(db,BIRTH+1,AT);assertEquals("a",a.key);
            tx(db,()->{
                CohortQueueR24.requireHead(db,a);
                CohortQueueR24.record(db,a,BIRTH+1,BIRTH-1,AT,true,true);
            });
            assertEquals(2,count(db,CohortFinalR24.DEBT));
            assertEquals(0,count(db,"r26_evidence_cursor"));
            assertEquals("b",CohortQueueR24.next(db,BIRTH+1,AT+1).key);
            db.execSQL("INSERT INTO r26_evidence_cursor VALUES('b',?,?,X'00','chain')",new Object[]{PROTOCOL,BIRTH});
            assertNull(CohortQueueR24.next(db,BIRTH+1,AT+2));
            assertEquals("a",CohortQueueR24.next(db,BIRTH+1,AT+60000).key);
            db.execSQL("UPDATE su2_live_decision SET hit=0,settled_at=250 WHERE genome_key='a'");
            assertNull(CohortQueueR24.next(db,BIRTH+1,AT+3));
            db.execSQL("UPDATE su2_live_decision SET hit=1,settled_at=260 WHERE genome_key='baseA'");
            var retry=CohortQueueR24.next(db,BIRTH+1,AT+4);
            assertEquals("a",retry.key);assertEquals(BIRTH-1,retry.through);
            db.execSQL("INSERT INTO r26_evidence_cursor VALUES('a',?,?,X'00','replacement')",new Object[]{PROTOCOL,BIRTH-1});
            assertThrows(IllegalStateException.class,()->tx(db,()->CohortQueueR24.requireHead(db,retry)));
            db.execSQL("UPDATE r26_evidence_cursor SET through_ordinal=?",new Object[]{BIRTH+121L*720-1});
            assertNull(CohortQueueR24.next(db,BIRTH+122L*720,AT+10)); // preserves the earliest unpaid window
            assertThrows(IllegalArgumentException.class,()->CohortQueueR24.next(db,0,AT+10));
            assertThrows(IllegalArgumentException.class,()->CohortQueueR24.assessment(db,42602402,AT+10));
        }
    }

    @Test public void qualificationFirstKeepsTheUnpaidEndpointWhileOtherStrategiesMakeProgress(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);mini(db,"a","baseA");mini(db,"b","baseB");
            assertEquals("a",CohortQueueR24.assessment(db,END,AT));
            tx(db,()->CohortQueueR24.checked(db,"a",END,"R26_CERT_AGGREGATES_NOT_COMPLETE",AT,-1));
            assertEquals("b",CohortQueueR24.assessment(db,END,AT+1));
            tx(db,()->CohortQueueR24.checked(db,"b",END,"R26_CERT_AGGREGATES_NOT_COMPLETE",AT+1,-1));
            assertNull(CohortQueueR24.assessment(db,END,AT+2));
            assertEquals("a",CohortQueueR24.assessment(db,END,AT+60000));
            assertEquals(1,CohortFinalR24.due(db,"a",BIRTH,END+STRIDE).look);
            db.execSQL("INSERT INTO r26_evidence_cursor VALUES('b',?,?,X'00','chain')",new Object[]{PROTOCOL,END-1});
            assertEquals("b",CohortQueueR24.assessment(db,END,AT+3));
            assertEquals(0,count(db,CohortFinalR24.FINAL));
            db.execSQL("UPDATE r26_cohort SET checked_sequence=?",new Object[]{END-1});
            assertNull(CohortQueueR24.assessment(db,END-1,AT+4));
        }
    }
    @Test public void waitAndGapNeverConflateCorruptionWithACompletedRefusal()throws Exception{
        for(String type:List.of("PENDING","LEGACY","FUTURE","GAP")){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                create(db);var f=new Fixture(db,type);readyForCheck(db,f.policy);
                var look=registered(f,1);String status=finish(db,look,END);
                if(type.equals("GAP")){
                    assertTrue(status,status.startsWith("R24_FINAL_INVALID"));
                    assertEquals(1,count(db,CohortFinalR24.FINAL));
                    assertEquals("1",scalar(db,"SELECT missing FROM "+QualificationCaseR24.CASES));
                    assertEquals(1,count(db,"su1_alpha_reservation"));
                }else{
                    assertTrue(status,status.startsWith("R26_CERT_WAIT"));
                    assertEquals(0,count(db,CohortFinalR24.FINAL));assertEquals(0,retire(db,END));
                    assertEquals(0,count(db,"su1_alpha_reservation"));
                }
                assertEquals(type,0,count(db,"su2_certificate"));
            }
        }
    }
    @Test public void failureAtIssueOrConflictingProofLeavesNoTerminalRecord()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);var f=new Fixture(db,"AD04_40_30");readyForCheck(db,f.policy);
            var l=registered(f,1);
            db.execSQL("CREATE TRIGGER deny_issue BEFORE INSERT ON su2_certificate BEGIN SELECT RAISE(ABORT,'INTERRUPTED'); END");
            assertThrows(RuntimeException.class,()->finish(db,l,END));
            for(String table:List.of(CohortFinalR24.FINAL,"r26_look","su1_alpha_reservation",
                    "r26_qualification_result",QualificationCaseR24.CASES,"su2_certificate"))assertEquals(table,0,count(db,table));
            assertEquals(0,retire(db,END));
            db.execSQL("DROP TRIGGER deny_issue");
            db.execSQL("UPDATE r26_evidence_block SET block_hash=? WHERE block_index=35",new Object[]{sha256("changed")});
            assertThrows(IllegalStateException.class,()->finish(db,l,END));
            assertEquals(0,count(db,CohortFinalR24.FINAL));
            assertEquals(0,retire(db,END));
        }
    }

    // Use the exact original budget, benchmark and birth in the older
    // admission test. A checked_sequence alone no longer unlocks its assertion.
    static void adjudicateOriginalChallenger(SQLiteDatabase db,ModelGenomeSU2 child,long birth)throws Exception{
        QualificationCaseR24.install(db);
        String policy=child.key(),benchmark;
        double alpha;
        try(Cursor c=db.rawQuery("SELECT incumbent,family_alpha FROM r26_cohort WHERE genome_key=?",new String[]{policy})){
            assertTrue(c.moveToFirst());benchmark=c.getString(0);alpha=c.getDouble(1);
        }
        for(int i=0;i<96;i++){
            long from=birth+i*720;
            EvidenceBlockR26 stats=new EvidenceBlockR26();
            SettlementSourceR24 timing=new SettlementSourceR24();
            for(int j=0;j<720;j++){
                stats.add(3,j%10<3,.3,3,j%10<4);
                timing.observe(3,10,20,21,900);timing.observe(3,10,20,21,900);
            }
            String hash=LiveStateR26.hash(stats.bytes()),chain=sha256("controlled prior admission"+i);
            db.execSQL("INSERT INTO r26_evidence_block VALUES(?,?,?,?,?,?)",new Object[]{policy,i,from,from+720,
                    stats.bytes(),HashingSU1.fields("R26_BLOCK_COMMIT_V1",hash,chain)});
            timing.append(db,policy,i,birth,benchmark,from-1,from+719,"",chain,hash,true);
        }
        var w=completed(birth,birth+LENGTH);
        var l=new QualificationCaseR24.Look(db,policy,child.text(),birth,benchmark,alpha,true,w,
                EvidenceAccumulatorR26.read(db,policy,w,true),990);
        assertTrue(CohortFinalR24.finish(db,l,w.to,999).startsWith("R24_FINAL_REFUSED"));
    }

    @Test public void anOldCheckedPointerOrARecentlyMissingBlockIsNotEvidenceOfPruning()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);var f=new Fixture(db,"PASS");var look=registered(f,1);readyForCheck(db,f.policy);
            db.execSQL("DELETE FROM r26_evidence_block WHERE block_index=0");
            db.execSQL("INSERT INTO r26_evidence_cursor VALUES(?,?,?,X'01',?)",
                    new Object[]{f.policy,PROTOCOL,BIRTH+122L*STRIDE-1,sha256("old source chain")});
            db.execSQL("UPDATE r26_cohort SET checked_sequence=999000");
            tx(db,()->{
                CohortFinalR24.install(db);
                assertFalse(CohortFinalR24.expired(db,f.policy,BIRTH,look.window,f.g.text(),BENCH,look.alpha,AT));
            });
            assertEquals(0,retire(db,END));
            assertEquals(0,count(db,CohortFinalR24.FINAL));
            // Simulate an in-place upgrade from a schema without this migration.
            db.execSQL("DROP TABLE "+CohortFinalR24.MIGRATION);
            tx(db,()->{
                CohortFinalR24.install(db);
                assertTrue(CohortFinalR24.expired(db,f.policy,BIRTH,look.window,f.g.text(),BENCH,look.alpha,AT));
                assertFalse(CohortFinalR24.expired(db,f.policy,BIRTH,look.window,f.g.text(),BENCH,look.alpha,AT+1));
            });
            assertEquals("PRUNED_BEFORE_UPGRADE",scalar(db,"SELECT reason FROM "+CohortFinalR24.FINAL));
            assertEquals("INVALID",scalar(db,"SELECT decision FROM "+CohortFinalR24.FINAL));
            assertEquals(0,count(db,"su2_certificate"));assertEquals(1,count(db,"su1_alpha_reservation"));
            assertEquals(2,CohortFinalR24.due(db,f.policy,BIRTH,BIRTH+122L*STRIDE).look);
            assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM "+CohortFinalR24.MIGRATION));
        }
    }
    @Test public void oldAggregateWithoutTimingCannotCertifyOrRecycleItsBudget()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);var f=new Fixture(db,"LEGACY");var look=registered(f,1);readyForCheck(db,f.policy);
            db.execSQL("INSERT INTO r26_evidence_cursor VALUES(?,?,?,X'01',?)",
                    new Object[]{f.policy,PROTOCOL,END-1,sha256("unwitnessed")});
            db.execSQL("DROP TABLE "+CohortFinalR24.MIGRATION);
            tx(db,()->CohortFinalR24.install(db));
            assertTrue(CohortFinalR24.oldUnverifiable(db,look));
            assertTrue(finish(db,look,END).startsWith("R24_FINAL_INVALID"));
            assertEquals("R24_ALREADY_FINAL:INVALID",finish(db,look,END));
            assertEquals(1,count(db,"su1_alpha_reservation"));
            assertEquals(0,count(db,"su2_certificate"));
        }
    }

    /** Create the signed-off, synthetic selective certificate through the
     * production aggregate/alpha owner. Never write the user switch here. */
    public static CertificateSU2.Authority directoryFixture(SQLiteDatabase db,int preceding,long now)throws Exception{
        create(db);
        var f=new Fixture(db,"AD04_40_30");
        readyForCheck(db,f.policy);
        var first=registered(f,1);
        assertEquals("PASS",first.reason);
        db.beginTransaction();
        try{
            String answer=CohortFinalR24.finish(db,first,END,now);
            assertTrue(answer,answer.startsWith("SU2_CERT_ISSUED"));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        assertTrue(f.policy.compareTo(String.format(Locale.ROOT,"%064x",preceding+1))>0);
        for(int i=0;i<preceding;i++){
            db.execSQL("INSERT INTO su2_model_genome SELECT ?,canonical_text,formula,tier,origin_op,parent_key,"+
                    "repair_note,born_campaign,born_sequence,dev_fitness,val_fitness,state,created_at"+
                    " FROM su2_model_genome WHERE genome_key=?",new Object[]{String.format(Locale.ROOT,"%064x",i+1),f.policy});
        }
        var issued=CertificateSU2.read(db,f.policy,now+1);
        assertNotNull(issued);
        return issued;
    }

    /** Uses the installed trigger set. Alpha is paid at birth, before the first block. */
    public static CertificateSU2.Authority originalGateFixture(SQLiteDatabase db,long now)throws Exception{
        assertTrue(db.inTransaction());
        var f=new Fixture(db,"AD04_40_30",FamilyRegistryR26.genome("F01"),true);
        readyForCheck(db,f.policy);
        double family=AlphaLedgerSU1.family(db,HashingSU1.fields("SU2_LIFETIME_FAMILY",f.policy));
        var w=completed(BIRTH,END);
        var first=new QualificationCaseR24.Look(db,f.policy,f.g.text(),BIRTH,BENCH,family,true,w,
                EvidenceAccumulatorR26.read(db,f.policy,w,true),AT);
        assertEquals("PASS",first.reason);
        String answer=CohortFinalR24.finish(db,first,END,now);
        assertTrue(answer,answer.startsWith("SU2_CERT_ISSUED"));
        return Objects.requireNonNull(CertificateSU2.read(db,f.policy,now+1));
    }}
