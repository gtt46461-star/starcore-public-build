package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.OnlineStreamR24.*;

public final class OnlineRefit35Test {
    static final String EVAL=ResearchEvaluationRunR967.EVAL,REG=RollingFrozenPublisherR343.TABLE;
    static final String ID="candidate",OLD=sha("original"),VERSION_ID=sha("v2"),SOURCE=sha("parent-refit");
    static final String FROZEN=ResearchEvaluationRunR967.PREFIX+"02245",FIRST=issue(421);
    static OnlineStateR24.Seed setup(SQLiteDatabase db,int fault){
        TrainingEvidenceR24.install(db);OnlineStreamR24.install(db);
        db.execSQL("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,state,structural_hash)");
        db.execSQL("CREATE TABLE r952_artifact(artifact_hash TEXT PRIMARY KEY,candidate_id,payload_hash,training_kind)");
        db.execSQL("CREATE TABLE "+EVAL+"(candidate_id TEXT PRIMARY KEY,learner_id,model_hash,trained_until_issue,"
                +"created_issue,created_at,source_artifact)");
        db.execSQL("CREATE TABLE "+REG+"(version_id TEXT PRIMARY KEY,frozen_id,learner_id,first_issue,source_artifact,"
                +"ast_hash,protocol_hash,training_receipt_hash,model_hash)");
        var d=PageBytes35Test.data(sha("fresh-protocol"),sha("new-input"),61);
        var s=DevelopmentTrainerCP9.start(d);
        while(!s.complete())DevelopmentTrainerCP9.step(d,s);
        String receipt=sha("fit-receipt"),ast=sha("ast");
        var m=DevelopmentTrainerCP9.finish(d,s,receipt);
        var selected=DevelopmentTrainerCP9.selectR24(d,s,m.modern());
        assertNotNull(selected);
        var seed=OnlineStateR24.seed(m,selected,ID,d.protocolHash,ast,receipt,1);
        db.execSQL("INSERT INTO r952_candidate VALUES(?,?,?)",
                new Object[]{ID,fault==4?"QUARANTINED":"VALIDATED",ast});
        var old=CandidateCompilerR952.Model.parse(OnlineStreamR24AndroidTest.seed(false).payload);
        db.execSQL("INSERT INTO r952_artifact VALUES(?,?,?,'DEVELOPMENT_AST3')",new Object[]{OLD,ID,old.hash()});
        if(fault!=5)db.execSQL("INSERT INTO "+EVAL+" VALUES('parent',?,?,?,?,1,?)",
                new Object[]{ID,old.hash(),old.modern().trainedUntil,issue(1),OLD});
        if(fault==1){
            var prior=OnlineStateR24.seed(old,null,ID,sha("older-protocol"),ast,sha("older-validation"),1);
            assertEquals("WINDOW_ONLY",prior.mode);OnlineStreamR24.remember(db,prior,OLD);
        }
        if(fault==6){
            var prior=OnlineStateR24.seed(m,selected,ID,sha("older-protocol"),ast,sha("older-validation"),1);
            OnlineStreamR24.remember(db,prior,OLD);OnlineStreamR24.open(db,prior.stream,"parent",FIRST);
        }
        new TrainingEvidenceR24.Fit(d,s,m).commit(db,VERSION_ID,ID,TrainingEvidenceR24.ROLL,d.protocolHash,
                receipt,m.hash(),10);
        db.execSQL("INSERT INTO "+EVAL+" VALUES(?,?,?,?,?,11,?)",new Object[]{FROZEN,ID,m.hash(),seed.until,FIRST,SOURCE});
        db.execSQL("INSERT INTO "+REG+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{VERSION_ID,FROZEN,ID,FIRST,SOURCE,ast,
                d.protocolHash,fault==3?sha("wrong"):receipt,m.hash()});
        if(fault!=2)TrainingEvidenceR24.publish(db,VERSION_ID,FROZEN,m.hash(),FIRST,SOURCE);
        return seed;
    }
    static void run(int fault)throws Exception{
        File f=file();
        try{
            var a=new OnlineStateR24.Seed[1];
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                tx(db,()->{a[0]=setup(db,fault);});
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                var seed=a[0];
                var expected=fault<2;
                tx(db,()->{
                    assertEquals(expected,OnlineRestartR35.activate(db,seed,VERSION_ID,FROZEN,FIRST));
                    assertFalse(OnlineRestartR35.activate(db,seed,VERSION_ID,FROZEN,FIRST));
                });
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                var seed=a[0];
                var expected=fault<2;
                assertEquals(expected?"1":"0",value(db,"SELECT count(*) FROM "+HEAD+" WHERE frozen_id='"+FROZEN+"'"));
                if(expected){
                    var state=read(db,seed.stream,seed.stream);
                    assertEquals(seed.steps,state.selected.steps);assertTrue(seed.steps>0);
                    assertArrayEquals(seed.optimizer,state.state);
                    var frame=new OnlineStateR24.Frame(state,seed.stream,FIRST,CandidateCompilerR952.encode(new double[]{.4,1}),
                            sha("input"),sha("record"));
                    assertEquals(3,Integer.bitCount(frame.mask));
                }
                if(fault==6)assertEquals("1",value(db,"SELECT count(*) FROM "+HEAD+" WHERE frozen_id='parent'"));
                assertEquals("1",value(db,"SELECT count(*) FROM r952_artifact WHERE artifact_hash='"+OLD+"'"));
                assertEquals("0",value(db,"SELECT count(*) FROM "+RECEIPT));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void missingLegacyAnchor()throws Exception{run(0);}
    @Test public void windowOnlyRefit()throws Exception{run(1);}
    @Test public void absentPublication()throws Exception{run(2);}
    @Test public void staleReceipt()throws Exception{run(3);}
    @Test public void retired()throws Exception{run(4);}
    @Test public void unfrozenParent()throws Exception{run(5);}
    @Test public void existingVersionUntouched()throws Exception{run(6);}
}
