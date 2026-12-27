package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class FailureWindow35Test {
    static final long FIRST=200000,END=FIRST+QualificationWindowR26.LENGTH;
    static final String SNAP=StatsR27.sha256("R35_FAILED_RESEARCH_ONLY");
    static void setup(SQLiteDatabase db,boolean withCases){
        for(var sql:RuntimeSchemaR26.DDL)for(String t:List.of("live_model","cohort","candidate","evolution","qualification_result","failure_research_cursor"))
            if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_"+t+"("))db.execSQL(sql);
        tx(db,()->HypothesisStoreR31.installWithinMigrationR31(db));
        if(withCases)QualificationCaseR24.install(db);
    }
    static String parent(SQLiteDatabase db,int i,String reason)throws Exception{
        var p=FamilyRegistryR26.genome("F01").bindBirth(StatsR27.sha256("FAILING_PARENT_"+i),FIRST-1);
        var state=new LiveStateR26(p).encode();
        db.execSQL("INSERT INTO r26_live_model(policy_hash,canonical_text,state,state_hash,checkpoint_hash,parent_hash,"+
                "through_ordinal,genesis_ordinal,born_ordinal,updated_at,family_id) VALUES(?,?,?,?,?,'',?,?,?,1,'F01')",
                new Object[]{p.key(),p.text(),state,LiveStateR26.hash(state),"FIXTURE",END,FIRST,FIRST});
        db.execSQL("INSERT INTO r26_cohort(genome_key,from_sequence,to_sequence,incumbent,protocol,family_alpha) VALUES(?,?,?,'FIXTURE',?,0.01)",
                new Object[]{p.key(),FIRST,END,QualificationWindowR26.PROTOCOL});
        db.execSQL("INSERT INTO r26_qualification_result VALUES(?,?,?,1,?,6912,2304,?,.25,.10,.3,-.02,4000,2912,.08,?,?)",
                new Object[]{p.key(),FIRST,END,StatsR27.sha256("FIRST_"+i),2304./6912,reason,i+1});
        return p.key();
    }
    @Test public void protectedRowsAtQueueHeadCannotStarveADifferentEligibleFailure()throws Exception{
        var file=file();
        try{
            String allowed;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db,true);
                for(int i=0;i<16;i++)parent(db,i,QualificationCaseR24.CAL);
                allowed=parent(db,17,QualificationCaseR24.COVERAGE);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertTrue(FailureDirectedResearchR26.select(db,SNAP,END-2).isEmpty());
                var selected=FailureDirectedResearchR26.select(db,SNAP,END);
                assertEquals("first 16 protected projections cannot own all future capacity",1,selected.size());
                var trial=selected.get(0);
                assertEquals(allowed,trial.parent);assertEquals(2,trial.proposals.size());
                assertEquals("NO_OP",trial.proposals.get(0).category);
                assertNotEquals(allowed,trial.proposals.get(1).genome.key());
                assertEquals("0",value(db,"SELECT count(*) FROM r26_failure_research_cursor"));
                assertEquals("17",value(db,"SELECT count(*) FROM r26_qualification_result"));
                System.out.println("R35_FAILED_WINDOW protected=16 next=1 edits=1 fixed=1");
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void inconsistentOriginalCannotMintAnIntervention()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setup(db,false);parent(db,1,QualificationCaseR24.COVERAGE);
            assertEquals(1,FailureDirectedResearchR26.select(db,SNAP,END).size());
            db.execSQL("UPDATE r26_qualification_result SET coverage=.91");
            assertTrue("coverage is inconsistent with actual opportunities",FailureDirectedResearchR26.select(db,SNAP,END).isEmpty());
            db.execSQL("UPDATE r26_qualification_result SET coverage=.10,rate='unavailable',hits=0");
            assertTrue(FailureDirectedResearchR26.select(db,SNAP,END).isEmpty());
            db.execSQL("UPDATE r26_qualification_result SET rate=0,acts=6912.5");
            assertTrue(FailureDirectedResearchR26.select(db,SNAP,END).isEmpty());
        }
    }
    @Test public void spendingAndProtocolGuardsStillExcludeIneligibleFailures()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setup(db,false);String p=parent(db,2,QualificationCaseR24.COVERAGE);
            assertTrue(FailureDirectedResearchR26.select(db,SNAP,END,63).isEmpty());
            db.execSQL("UPDATE r26_cohort SET protocol='UNKNOWN'");
            assertTrue(FailureDirectedResearchR26.select(db,SNAP,END).isEmpty());
            db.execSQL("UPDATE r26_cohort SET protocol=?",new Object[]{QualificationWindowR26.PROTOCOL});
            db.execSQL("INSERT INTO r26_failure_research_cursor VALUES(?,? ,?,'previous','{}')",
                    new Object[]{p,StatsR27.sha256("FIRST_2"),END});
            assertTrue(FailureDirectedResearchR26.select(db,SNAP,END).isEmpty());
        }
    }
    private static void enroll(SQLiteDatabase db,FailureDirectedResearchR26.Batch b){
        for(var p:b.proposals){
            var key=p.genome.key();
            db.execSQL("INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,parent,operation) VALUES('run',?,?,?,?)",
                    new Object[]{key,p.genome.text(),b.parent,p.operation});
            db.execSQL("INSERT INTO r26_evolution(attempt_id,campaign_id,policy_hash,parent,operation,category,structure_hash) "+
                    "VALUES(?,'run',?,?,?,?,?)",new Object[]{"attempt"+key,key,b.parent,p.operation,p.category,StructuralProposalR26.structure(p.genome)});
        }
    }
    static void publish(SQLiteDatabase db,FailureDirectedResearchR26.Batch b){
        tx(db,()->FailureDirectedResearchR26.recordWithin(db,"run",List.of(b)));
    }
    @Test public void abortRetryAndColdConsumptionCheckAllOriginals()throws Exception{
        var file=file();FailureDirectedResearchR26.Batch b;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db,false);parent(db,1,QualificationCaseR24.COVERAGE);
                b=FailureDirectedResearchR26.select(db,SNAP,END).get(0);
                assertEquals(2,b.proposals.size());
                assertEquals("R26_FAILURE_CHILD_NOT_REGISTERED",assertThrows(IllegalStateException.class,
                        ()->publish(db,b)).getMessage());
                enroll(db,b);
                db.execSQL("UPDATE r26_qualification_result SET hits=2061,rate=2061.0/acts");
                assertEquals("R26_FAILURE_EVIDENCE_CHANGED",assertThrows(IllegalStateException.class,
                        ()->publish(db,b)).getMessage());
                db.execSQL("UPDATE r26_qualification_result SET hits=2304,rate=2304.0/acts");
                db.execSQL("UPDATE r26_cohort SET protocol='superseded'");
                assertThrows(IllegalStateException.class,()->publish(db,b));
                db.execSQL("UPDATE r26_cohort SET protocol=?",new Object[]{QualificationWindowR26.PROTOCOL});
                db.execSQL("CREATE TRIGGER reject_once BEFORE UPDATE ON r26_failure_research_cursor BEGIN SELECT RAISE(ABORT,'test'); END");
                assertThrows(RuntimeException.class,()->publish(db,b));
                assertEquals("0",value(db,"SELECT count(*) FROM r26_failure_research_cursor"));
                db.execSQL("DROP TRIGGER reject_once");
                publish(db,b);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertTrue(FailureDirectedResearchR26.select(db,SNAP,END).isEmpty());
                assertEquals(b.payload,value(db,"SELECT proposal_json FROM r26_failure_research_cursor"));
                assertThrows(IllegalStateException.class,()->publish(db,b));
                assertEquals("1",value(db,"SELECT count(*) FROM r26_failure_research_cursor"));
                assertEquals("2",value(db,"SELECT count(*) FROM r26_evolution WHERE prospective_qualified=0 AND verified_improvement=0"));
                assertEquals("ok",value(db,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void aLaterCalendarOwnerClosesTheEarlierSource()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setup(db,false);parent(db,1,QualificationCaseR24.CAL);
            var old=FailureDirectedResearchR26.select(db,SNAP,END).get(0);
            enroll(db,old);QualificationCaseR24.install(db);
            assertTrue(FailureDirectedResearchR26.select(db,SNAP,END).isEmpty());
            assertEquals("R26_FAILURE_EVIDENCE_CHANGED",assertThrows(IllegalStateException.class,()->publish(db,old)).getMessage());
            assertEquals("0",value(db,"SELECT count(*) FROM r26_failure_research_cursor"));
        }
    }
}
