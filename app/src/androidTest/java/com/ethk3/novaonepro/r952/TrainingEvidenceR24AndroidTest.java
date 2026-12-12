package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.TrainingEvidenceR24.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TrainingEvidenceR24AndroidTest {
    static final String EVAL=ResearchEvaluationRunR967.EVAL,PRED=FrozenCandidateAdapterR958.PREDRAW,
            H=sha("TEST_ONLY"),D=sha("TRAIN_ONLY");
    @Test public void generationAndCheckpointMustCommitTogether()throws Exception{
        File f=file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            OnlineStreamR24AndroidTest.schema(db,OnlineStreamR24AndroidTest.seed(true));
            tx(db,()->{
                TrainingEvidenceR24.install(db);TrainingEvidenceR24.install(db);
                ResearchTaskQueueR967.enqueue(db,"TRAIN_CANDIDATE","fixture",issue(1),H,H,"action");
            });
            TrainingEvidenceR24.Slice slice=new TrainingEvidenceR24.Slice("START","TRAIN",0,1,32,12000,false);
            Lease[] old=new Lease[1];
            tx(db,()->old[0]=ResearchTaskQueueR967.claim(db,"TRAIN_CANDIDATE",System.currentTimeMillis()));
            assertNotNull(old[0]);
            db.beginTransaction();
            try{slice.insert(db,old[0],D,H,1);}finally{db.endTransaction();}
            assertEquals("0",value(db,"SELECT count(*) FROM "+PAGE));
            tx(db,()->{
                assertThrows(IllegalStateException.class,()->slice.insert(db,old[0],D,D,1));
                assertTrue(ResearchTaskQueueR967.yield(db,old[0],old[0].cursor,"CONTROL",0));
                Lease fresh=ResearchTaskQueueR967.claim(db,"TRAIN_CANDIDATE",System.currentTimeMillis()+5000);
                assertNotNull(fresh);assertTrue(fresh.generation>old[0].generation);
                assertThrows(IllegalStateException.class,()->slice.insert(db,old[0],D,H,2));
                slice.insert(db,fresh,D,H,3);
                ResearchTaskQueueR967.complete(db,fresh,H);
            });
        }
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            assertEquals("1",value(db,"SELECT count(*) FROM "+PAGE+" p JOIN "+ResearchTaskQueueR967.TABLE+
                    " t ON t.task_id=p.task AND t.generation=p.generation AND t.input_hash=p.input_hash"
                    +" WHERE t.status='COMPLETED' AND p.output=t.result_hash AND work_units=32"));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void fixedAssessmentAndVerifiedFirstUseStayDistinct()throws Exception{
        File f=file();
        List<Row> rows=new ArrayList<>();
        boolean[] visible=new boolean[10];Arrays.fill(visible,true);
        for(int i=0;i<420;i++){
            double[] values=new double[10];values[i%10]=1;
            rows.add(new Row(issue(i<300?i-420:i-419),D,values,visible,1+i%10));
        }
        Modern shape=new Modern(ModelKind.FIXED_GRAPH,CandidateAstR952.Family.RULE,10,0,0,300,61,issue(0),H,H,H,H,
                new double[0],new double[0],new double[0],new int[0],new double[0],new int[0],new int[0],
                new double[0],Collections.emptyList());
        Dataset dataset=new Dataset(shape,H,H,Collections.emptyList(),Collections.emptyList(),rows,300);
        State s=start(dataset);while(!s.complete())assertTrue(step(dataset,s));
        Model trained=finish(dataset,s,H);Fit fit=new Fit(dataset,s,trained);
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            OnlineStreamR24AndroidTest.schema(db,OnlineStreamR24AndroidTest.seed(true));
            tx(db,()->{
                TrainingEvidenceR24.install(db);
                db.execSQL("CREATE TABLE "+EVAL+"(learner_id,model_hash,trained_until_issue,candidate_id,created_issue,created_at,source_artifact)");
                db.execSQL("INSERT INTO "+EVAL+" VALUES('fixture',?,?,'frozen',?,101,?)",
                        new Object[]{trained.hash(),issue(0),issue(1),D});
                fit.commit(db,D,"fixture",DEV,H,H,trained.hash(),100);
                assertEquals("1",value(db,"SELECT count(*) FROM "+FIT+" WHERE gradient_steps=0 AND teacher_steps=0"
                        +" AND optimizer_steps=0 AND hits=120 AND weights_changed=0 AND train_n=300"));
                TrainingEvidenceR24.publish(db,D,"frozen",H,issue(1));
                TrainingEvidenceR24.publish(db,D,"frozen",trained.hash(),issue(1),H);
                assertEquals("0",value(db,"SELECT count(*) FROM "+USE));
                TrainingEvidenceR24.publish(db,D,"frozen",trained.hash(),issue(1));
                TrainingEvidenceR24.publish(db,D,"frozen",trained.hash(),issue(1));
                db.execSQL("INSERT INTO "+PRED+" VALUES(?,'frozen',?,?,1,102,'',0)",new Object[]{issue(1),D,H});
                applied(db,"frozen",H,issue(1),D);applied(db,"frozen",trained.hash(),issue(1),H);
                assertEquals("1",value(db,"SELECT count(*) FROM "+USE+" WHERE applied IS NULL"));
                applied(db,"frozen",trained.hash(),issue(1),D);
                db.execSQL("INSERT INTO "+PRED+" VALUES(?,'frozen',?,?,1,103,'',0)",new Object[]{issue(2),H,H});
                applied(db,"frozen",trained.hash(),issue(2),H);
            });
        }
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            assertEquals(issue(1)+"|102",value(db,"SELECT applied_issue||'|'||applied FROM "+USE));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
