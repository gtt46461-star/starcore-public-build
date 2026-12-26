package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.LongCoverageR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.LongOpenR24AndroidTest.*;
import static com.ethk3.novaonepro.AtomPathLedgerR35.*;

/** Publication and calendar are synthetic. Training, PIT, scorer and joins are original. */
@RunWith(AndroidJUnit4.class)
public final class AtomPath35Test {
    private static final String ALL=ResearchEvaluationRunR967.ALL;
    static String publishFixture(SQLiteDatabase db,Run r,String target){
        String structure=FrozenCandidateAdapterR958.structure(r.ast,r.model);
        String id=FrozenCandidateAdapterR958.PREFIX+structure.substring(0,24);
        tx(db,()->{
            for(String col:new String[]{"learner_id","model_payload","created_issue","run_hash","rule_hash",
                    "integrity_epoch","update_endpoint","created_at","source_artifact"})
                db.execSQL("ALTER TABLE "+ALL+" ADD COLUMN "+col);
            db.execSQL("ALTER TABLE r958_frozen_predraw ADD COLUMN settled INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE r958_frozen_predraw ADD COLUMN proof_error TEXT DEFAULT ''");
            db.execSQL("CREATE VIEW "+ResearchEvaluationRunR967.EVAL+" AS SELECT * FROM "+ALL);
            db.execSQL("INSERT INTO "+ALL+" SELECT ?,?,?,model,trained_until,candidate,?,?,'','','',0,committed,artifact FROM "
                    +TrainingEvidenceR24.FIT,new Object[]{id,r.ast.canonical,structure,r.model.payload(),target});
            String artifact=value(db,"SELECT artifact FROM "+FIT);
            TrainingEvidenceR24.publish(db,artifact,id,r.trained,target);
        });
        return id;
    }
    @Test public void onlyReachableScoredInputsWithMatchingPublicationSurviveReopen()throws Exception{
        File f=file();List<Models.Draw> history=rows();
        String target=next(source(history)),id,record,encoded;int n;
        try{
            StringBuilder b=new StringBuilder("R958_PIT_V2|").append(target);
            for(int i=history.size()-1;i>=0;i--)b.append('|').append(history.get(i).issue).append(':').append(history.get(i).numbersText());
            PITSnapshotContractR952 pit=PITSnapshotContractR952.fromFrozenHistory(target,history,sha(b.toString()));
            try(SQLiteDatabase db=open(f)){
                setupStore(db,history);ensure(db);
                Run r=trainAndRecord(db,history);
                n=r.screen.factors.paths.size();assertTrue(n>=2);
                assertEquals(Integer.toString(n),value(db,"SELECT count(*) FROM "+INPUT+" i JOIN "+FIT
                        +" x USING(protocol) WHERE (i.outputs&x.train_seen&x.validation_seen)<>0"));
                assertEquals(r.fit.rowsHash,value(db,"SELECT rows_hash FROM "+FIT));
                id=publishFixture(db,r,target);
                assertEquals(id,value(db,"SELECT frozen FROM "+TrainingEvidenceR24.USE));
                assertEquals("0",value(db,"SELECT count(*) FROM "+SCORE));
                FrozenCandidateAdapterR958.Frozen owner=FrozenCandidateAdapterR958.load(db,id);
                try(FrozenGraphContextCP4 ctx=FrozenCandidateAdapterR958.prepareContextCP8(db,owner,pit,System.currentTimeMillis())){
                    FrozenPath35Probe probe=new FrozenPath35Probe(owner,pit,ctx);
                    record=probe.prediction;encoded=probe.features;
                    tx(db,()->{
                        db.execSQL("INSERT INTO r958_frozen_predraw VALUES(?,?,?,?,?,?,0,'')",
                                new Object[]{id,record,sha("foreign"),ctx.frozenAt,ctx.canonicalJson(),target});
                        TrainingEvidenceR24.applied(db,id,r.trained,target,record);
                        probe.use.commit(db,id,r.trained,target,record);
                        assertEquals("0",value(db,"SELECT count(*) FROM "+SCORE));
                        db.execSQL("UPDATE r958_frozen_predraw SET context_hash=?",new Object[]{ctx.contextHash});
                        probe.use.commit(db,id,r.trained,target,sha("other"));
                        assertEquals("0",value(db,"SELECT count(*) FROM "+SCORE));
                        probe.use.commit(db,id,r.trained,target,record);
                        probe.use.commit(db,id,r.trained,target,record);
                        try{probe.use.commit(db,id,r.trained,next(target),record);fail();}
                        catch(IllegalArgumentException expected){assertEquals("R35_ATOM_USE_CHANGED",expected.getMessage());}
                    });
                }
            }
            try(SQLiteDatabase db=open(f)){
                ensure(db);assertEquals(Integer.toString(n),value(db,"SELECT count(*) FROM "+SCORE));
                assertEquals(sha(encoded),value(db,"SELECT DISTINCT features FROM "+SCORE));
                FrozenCandidateAdapterR958.Frozen owner=FrozenCandidateAdapterR958.load(db,id);
                try(FrozenGraphContextCP4 ctx=FrozenCandidateAdapterR958.prepareContextCP8(db,owner,pit,System.currentTimeMillis())){
                    FrozenPath35Probe again=new FrozenPath35Probe(owner,pit,ctx);
                    assertEquals(encoded,again.features);assertEquals(record,again.prediction);
                }
                Map<String,Object> map=new HashMap<>();AtomPathR35.report(db,map);
                assertTrue(map.containsKey("atomPathsR35"));
                System.out.println("SYNTHETIC_INPUTS "+map+" nodes="+n+" score1200="+record);
                try{db.execSQL("DELETE FROM "+SCORE);fail();}catch(RuntimeException expected){}
                assertEquals(Integer.toString(n),value(db,"SELECT count(*) FROM "+SCORE));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
