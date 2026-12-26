package com.ethk3.novaonepro;

import java.io.File;
import java.util.*;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ResearchAdaptiveLearnerStoreR811.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.*;
import static com.ethk3.novaonepro.SettlementDispute35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.sha;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.FtrlReplayR35.STEP;

public final class FtrlReplay35Test {
    static String issue(int index){return TargetIssueResolver.fromSequenceOrdinalSU1(TargetIssueResolver.sequenceOrdinalSU1(BASE)+index);}
    static SQLiteDatabase open(File f){return SQLiteDatabase.openOrCreateDatabase(f,null);}
    static double[] features(int index){return new double[]{.3,.02*index,.01,.12,.41,.6,.33};}
    static Models.Draw draw(int index){var d=rows(issue(index),1).get(0);d.id=index+1;return d;}
    static void observation(SQLiteDatabase db,int index){
        var d=draw(index);
        used(db,d,false);
        db.execSQL("INSERT INTO "+DbHelper.TABLE_R906_SELECTED_EVIDENCE+"(target_issue,action_ordinal,action_hash,"
              +"raw_action_p_value,raw_action_p_status,raw_action_p_source,rank_score_value,rank_status,"
              +"third_margin_value,third_margin_status,entropy_risk_value,entropy_risk_status,entropy_risk_source,"
              +"stability_value,stability_status,stability_source,window_consensus_value,window_consensus_status,"
              +"assignment_support_status,metric_schema_hash,frozen_at,record_hash)"
              +" VALUES(?,0,?,0.3,'AVAILABLE','original',?,'AVAILABLE',0.01,'AVAILABLE',0.12,'AVAILABLE','original',"
              +"0.41,'AVAILABLE','original',0.6,'AVAILABLE','UNKNOWN',?,?,?)",new Object[]{d.issue,sha("action"+index),
              .02*index,sha("metric"),d.openTime-50000,sha("evidence"+index)});
    }
    static void setup(SQLiteDatabase db,int number){
        SettlementDispute35Test.create(db);FtrlReplayR35.DOMAIN.ensure(db);
        db.execSQL("CREATE TABLE v57_research_artifact_r811(artifact_id TEXT PRIMARY KEY,artifact_type TEXT NOT NULL,"
                +"trained_until_issue TEXT NOT NULL,feature_schema_hash TEXT NOT NULL,artifact_blob BLOB NOT NULL,"
                +"artifact_hash TEXT NOT NULL UNIQUE,status TEXT NOT NULL,created_at INTEGER NOT NULL)");
        var learner=new AdaptiveShadowLearnerEngine();
        for(int i=0;i<number;i++){
            int index=i;
            tx(db,()->observation(db,index));
            var d=draw(i);
            var row=readInput(db,d.issue);assertNotNull(row);assertArrayEquals(features(index),row.features,0);
            String pre=index==0?GENESIS_HASH:ResearchArtifactCodecR811.hash(learner.snapshotResearchArtifact());
            assertTrue(learner.updateAfterSettlement(new AdaptiveShadowLearnerEngine.OosRow(d.issue,row.frozenAt,
                    row.drawOpenTime,true,row.label,row.features)).updated);
            var artifact=learner.snapshotResearchArtifact();
            String after=ResearchArtifactCodecR811.hash(artifact);
            String key=Batch2ContractCoreR926.learningKey(V51Repository.GAME_CODE,d.issue,UPDATE_CONTRACT,LABEL_VERSION,
                    inputHash(d.issue,row));
            tx(db,()->{
                db.execSQL("INSERT INTO v57_research_artifact_r811 VALUES(?,'FTRL_SHADOW',?,?,?,?,'SYNTHETIC',?)",
                        new Object[]{"test"+index,d.issue,FEATURE_SCHEMA_HASH,ResearchArtifactCodecR811.encode(artifact),after,d.fetchTime+300});
                RuntimeEventHooksR926.learnedWithinTransaction(db,d.issue,LEARNER,key,pre,after,d.issue,"SYNTHETIC");
            });
        }
    }
    static void withdraw(SQLiteDatabase db,int i){
        var d=draw(i);d.numbers[0]=10;d.numbers[9]=1;d.fetchTime+=10000;d.rawJson="correction"+i;
        tx(db,()->assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,d).conflict));
    }
    static byte[] control(int... included){
        var learner=new AdaptiveShadowLearnerEngine();
        for(int i:included){
            var d=draw(i);
            assertTrue(learner.updateAfterSettlement(new AdaptiveShadowLearnerEngine.OosRow(d.issue,d.openTime-50000,
                    d.openTime,true,1,features(i))).updated);
        }
        return ResearchArtifactCodecR811.encode(learner.snapshotResearchArtifact());
    }
    static void verify(SQLiteDatabase db,int next,int... included){
        byte[] expected=control(included);
        var a=FtrlReplayR35.load(db,issue(next));assertNotNull(a);
        assertArrayEquals(expected,ResearchArtifactCodecR811.encode(a));
        int at=included[included.length-1];
        assertEquals(issue(at),a.trainedUntilIssue);
        assertEquals((long)included.length,(long)a.fields.get("meta")[0]);
        double p=AdaptiveShadowLearnerEngine.restore(a).predictResearch(features(next));
        double independent=AdaptiveShadowLearnerEngine.restore(ResearchArtifactCodecR811.decode(expected)).predictResearch(features(next));
        assertEquals(independent,p,0d);
        System.out.println("SYNTHETIC FTRL next="+issue(next)+" surviving="+Arrays.toString(included)
                +" checkpoint="+ResearchArtifactCodecR811.hash(a)+" p="+p);
    }
    static void replay(File file,int start,int count){
        for(int i=start;i<count;i++)try(var db=open(file)){
            String due=FtrlReplayR35.next(db);assertEquals(issue(i),due);
            var first=new FtrlReplayR35.Prepared(db,due);
            var stale=new FtrlReplayR35.Prepared(db,due);
            db.beginTransaction();
            try{assertTrue(first.commit(db));}finally{db.endTransaction();}
            assertEquals(due,FtrlReplayR35.next(db));
            tx(db,()->assertTrue(first.commit(db)));
            tx(db,()->assertFalse(stale.commit(db)));
            if(i+1<count)assertNull(FtrlReplayR35.load(db,issue(count)));
        }
    }
    @Test public void twoCorrectionsRollbackRestartAndLaterActualUseMatchCleanTrainingExactly()throws Exception{
        File file=File.createTempFile("ftrl-replay",".db");
        try{
            try(var db=open(file)){
                setup(db,4);withdraw(db,1);assertNull(FtrlReplayR35.load(db,issue(4)));
                assertThrows(IllegalStateException.class,()->new FtrlReplayR35.Prepared(db,issue(3)));
            }
            replay(file,1,4);
            try(var db=open(file)){
                verify(db,4,0,2,3);
                assertEquals("4",text(db,"SELECT count(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT+" WHERE event_type='LEARNED'"));
                assertEquals("3",text(db,"SELECT count(*) FROM "+STEP));
                assertEquals("",FtrlReplayR35.next(db));
                tx(db,()->observation(db,4));
            }
            replay(file,4,5);
            try(var db=open(file)){
                verify(db,5,0,2,3,4);withdraw(db,0);
                assertNull(FtrlReplayR35.load(db,issue(5)));
            }
            replay(file,0,5);
            try(var db=open(file)){
                verify(db,5,2,3,4);
                assertEquals("5",text(db,"SELECT count(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT+" WHERE event_type='LEARNED'"));
                assertEquals("4",text(db,"SELECT count(*) FROM v57_research_artifact_r811"));
                assertEquals("9",text(db,"SELECT count(*) FROM "+STEP));
                assertEquals("1",text(db,"SELECT count(*) FROM "+STEP+" WHERE kind='NEW'"));
                assertEquals("ok",text(db,"PRAGMA integrity_check"));
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("DELETE FROM "+STEP));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void missingParentOrChangedInputRejectsInsteadOfStartingFromZero(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db,3);withdraw(db,1);
            db.beginTransaction();
            try{
                db.execSQL("UPDATE v57_research_artifact_r811 SET artifact_blob=x'00'");
                assertThrows(IllegalStateException.class,()->new FtrlReplayR35.Prepared(db,issue(1)));
            }finally{db.endTransaction();}
            var begin=new FtrlReplayR35.Prepared(db,issue(1));
            tx(db,()->assertTrue(begin.commit(db)));
            var apply=new FtrlReplayR35.Prepared(db,issue(2));
            db.execSQL("UPDATE "+SettlementDisputeR35.TASK+" SET settlement_hash=? WHERE target_issue=?",
                    new Object[]{sha("unauthorized"),issue(2)});
            assertThrows(IllegalStateException.class,()->tx(db,()->apply.commit(db)));
            assertEquals("1",text(db,"SELECT count(*) FROM "+STEP));
            assertNull(FtrlReplayR35.load(db,issue(3)));
        }
    }
}
