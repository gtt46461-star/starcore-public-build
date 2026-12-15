package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.FactorArm;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.newFamilyFromParentCP12;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.*;
import static com.ethk3.novaonepro.r952.MatrixPairQueueR24.*;
import static com.ethk3.novaonepro.r952.MatrixSourceR24AndroidTest.project;

/** Isolated source transactions. No authority to place actions or issue certificates. */
@RunWith(AndroidJUnit4.class)
public final class MatrixPairR24AndroidTest {
    static final Type[] PAIRS={Type.CoOccurrenceMatrix,Type.CandidateSimilarityMatrix,Type.CandidateDiversityMatrix,
            Type.ParentChildMatrix,Type.TeacherMatrix};
    static Spec spec(Type kind){return MatrixRegistrationR75.spec(kind,sha("A")+"|"+sha("B"));}
    static void bind(SQLiteDatabase db,String key){
        db.execSQL("INSERT INTO research_cp4_window_binding VALUES(?,?,?,?,1,?)",
                new Object[]{key,key,issue(10),issue(19),sha("plan"+key)});
    }
    static void pair(SQLiteDatabase db,int n,String key){
        Models.Draw d=row(n);int a=key.equals("A")?1:7;
        int hit=d.numbers[0]>=a&&d.numbers[0]<=a+2?1:0;
        db.execSQL("INSERT INTO research_fixed_pair_r932 VALUES(?,?,?,1,?,?,?,?,?,?,?,?,1)",
                new Object[]{key,d.issue,sha("pred"+key+n),a,a+1,a+2,.325,sha("cal"+key),d.openTime-500,hit,d.openTime+300});
    }
    static void setupPairs(SQLiteDatabase db){
        MatrixSourceR24AndroidTest.schema(db,true);
        tx(db,()->{
            db.execSQL("CREATE TABLE "+ResearchTaskQueueR967.TABLE+"(kind,status,task_id)");
            db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,draw_issue TEXT,draw_hash TEXT,"
                    +"status TEXT,settlement_hash TEXT,completed_at INTEGER)");
            db.execSQL("CREATE TABLE research_cp4_window_binding(window_id TEXT PRIMARY KEY,lifetime_id,first_issue,last_issue,stage,plan_hash)");
            db.execSQL("CREATE TABLE research_cp4_frozen_lifetime(lifetime_id TEXT PRIMARY KEY,candidate_key,first_issue,last_issue,identity_hash)");
            db.execSQL("CREATE TABLE research_lifecycle_r932(candidate_key TEXT PRIMARY KEY,state TEXT)");
            db.execSQL("CREATE TABLE r27_lineage(origin,parent_hash,child_hash,created_issue)");
            db.execSQL("CREATE TABLE r974_model_lineage(parent_id,child_id,created_issue)");
            db.execSQL("CREATE TABLE r967_frozen_evaluation_v2(learner_id,structural_hash,created_issue)");
            db.execSQL("CREATE TABLE research_cp4_candidate_resource(candidate_key,target_issue,prediction_hash,execution_proof_hash,"
                    +"position,regime_id,regime_policy_hash,drift_js,elapsed_ns,heap_increment_bytes,heap_samples,measured,"
                    +"history_n,created_at,record_hash)");
            db.execSQL("CREATE TABLE research_candidate_execution_r932(candidate_key,target_issue,proof_hash)");
            db.execSQL("CREATE TABLE r958_frozen_predraw(target_issue,record_hash,captured_at,position,n1,n2,n3,settled)");
            db.execSQL("CREATE TABLE r967_frozen_candidate_all(candidate_id,learner_id,ast,model_payload,"
                    +"structural_hash,model_hash,trained_until_issue,created_issue,run_hash,rule_hash,integrity_epoch,update_endpoint INTEGER,created_at INTEGER,source_artifact TEXT)");
            for(String key:new String[]{"A","B"}){
                db.execSQL("INSERT INTO research_fixed_window_r932 VALUES(?,?,?,?,?,?,'OPEN','R967_FORMAL_PLAN_V1')",
                        new Object[]{key,key,sha(key),issue(10),issue(19),row(9).openTime});
                db.execSQL("INSERT INTO research_cp4_frozen_lifetime VALUES(?,?,?,?,?)",
                        new Object[]{key,key,issue(10),issue(19),sha("identity"+key)});
                db.execSQL("INSERT INTO research_lifecycle_r932 VALUES(?,'OBSERVING')",new Object[]{key});
                db.execSQL("INSERT INTO r967_frozen_evaluation_v2 VALUES(?,?,?)",new Object[]{key,sha(key),issue(5)});
                bind(db,key);pair(db,10,key);pair(db,11,key);
            }
            for(int n=10;n<=11;n++){
                Models.Draw d=row(n);
                db.execSQL("INSERT INTO "+TASK+" VALUES(?,?,?,'COMPLETED',?,?)",
                        new Object[]{d.issue,d.issue,DrawHashR36.sha256V2(d),sha("settlement"+n),d.openTime+600});
            }
            db.execSQL("INSERT INTO r27_lineage VALUES('R974','A','B',?)",new Object[]{issue(6)});
            RollingFixtureR24.save(db,row(11));
        });
    }
    static boolean step(SQLiteDatabase db,Spec spec,long now){
        Plan p=prepare(db,spec,System.nanoTime()+30_000_000_000L);
        if(p==null)return false;
        boolean[] accepted={false};tx(db,()->accepted[0]=p.write(db,now));
        return accepted[0];
    }
    @Test public void archiveRecoveryNeverJumpsAWaitingSlotOrDoubleCountsAcrossRestart()throws Exception{
        File f=file();
        try{
            try(SQLiteDatabase db=open(f)){
                setupPairs(db);
                for(Type kind:PAIRS)assertTrue(step(db,spec(kind),1001));
                assertEquals("5",value(db,"SELECT count(*) FROM "+CURSOR+" WHERE through_issue='' AND first_missing='"
                        +issue(10)+"' AND reason='WAIT_DRAW_OR_AUTHENTICATED_ARCHIVE' AND scan_issue='"+issue(11)+"'"));
                assertEquals("4",value(db,"SELECT count(*) FROM "+HOLD+" WHERE status='STAGED'"));
                assertEquals("1",value(db,"SELECT count(*) FROM "+HOLD+" WHERE reason='MATRIX_TEACHER_RELATION_PROOF'"));
                assertEquals("0",value(db,"SELECT count(*) FROM research_matrix_input_cp12"));
                tx(db,()->{
                    RollingFixtureR24.save(db,row(10));
                    RollingFixtureR24.evict(db,issue(10));
                    RollingFixtureR24.evict(db,issue(11));
                });
                assertEquals("0",value(db,"SELECT count(*) FROM draws"));
                assertEquals("2",value(db,"SELECT count(*) FROM draw_dependency_input_cp12"));
            }
            try(SQLiteDatabase db=open(f)){
                for(int i=0;i<4;i++){
                    Spec s=spec(PAIRS[i]);
                    assertTrue(step(db,s,1002));
                    assertEquals("",through(db,s));
                    CheckpointCP4 first=project(db);
                    assertEquals(issue(10),first.throughIssue);assertEquals(1,first.sampleCount);
                    assertTrue(step(db,s,1003));
                    CheckpointCP4 next=project(db);
                    assertEquals(issue(11),next.throughIssue);assertEquals(2,next.sampleCount);
                    assertFalse(step(db,s,1004));
                    assertSame(next,MatrixReceiptReplayR24.verified(db,s,issue(11),next));
                }
                assertTrue(step(db,spec(Type.TeacherMatrix),1005));
                assertEquals("8",value(db,"SELECT count(*) FROM research_projection_ack_v2"));
                assertEquals("4",value(db,"SELECT count(*) FROM "+CURSOR+" WHERE through_issue='"+issue(11)+"'"));
                assertEquals("0",value(db,"SELECT count(*) FROM research_matrix_checkpoint_v2 WHERE matrix_type='TeacherMatrix'"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void pendingRetiredStaleOrMismatchedParentsAndTeachersCannotPass()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            setupPairs(db);RollingFixtureR24.save(db,row(10));
            db.execSQL("DELETE FROM research_cp4_window_binding WHERE window_id='B'");
            for(Type t:PAIRS)assertTrue(step(db,spec(t),100));
            assertEquals("5",value(db,"SELECT count(*) FROM "+CURSOR+" WHERE reason='WAIT_RIGHT_BINDING'"));
            bind(db,"B");
            db.execSQL("UPDATE research_fixed_pair_r932 SET candidate_hit=-1 WHERE window_id='A' AND target_issue=?",new Object[]{issue(10)});
            for(Type t:PAIRS)assertTrue(step(db,spec(t),101));
            assertEquals("5",value(db,"SELECT count(*) FROM "+CURSOR+" WHERE reason='WAIT_LEFT_SETTLEMENT'"));
            db.execSQL("UPDATE research_fixed_pair_r932 SET candidate_hit=1 WHERE candidate_hit=-1");
            db.execSQL("UPDATE r27_lineage SET parent_hash='B',child_hash='A'");
            assertTrue(step(db,spec(Type.ParentChildMatrix),102));
            assertTrue(step(db,spec(Type.TeacherMatrix),102));
            assertEquals("1",value(db,"SELECT count(*) FROM "+CURSOR+" WHERE reason='MATRIX_PARENT_CHILD_LINEAGE_PROOF'"));
            Spec s=spec(Type.CandidateSimilarityMatrix);
            Plan p=prepare(db,s,System.nanoTime()+30_000_000_000L);
            db.execSQL("UPDATE research_lifecycle_r932 SET state='RESOURCE_RETIRED' WHERE candidate_key='A'");
            assertThrows(Missing.class,()->tx(db,()->p.write(db,103)));
            assertTrue(step(db,s,104));
            assertEquals("MATRIX_LEFT_RETIRED",value(db,"SELECT reason FROM "+CURSOR+" WHERE matrix_id='"+s.matrixId+"'"));
            db.execSQL("UPDATE research_lifecycle_r932 SET state='OBSERVING' WHERE candidate_key='A'");
            assertTrue(step(db,s,105));
            PreparedProjectionCP12 ready=prepareProjectionCP11(db,System.nanoTime()+30_000_000_000L);
            db.execSQL("UPDATE research_fixed_pair_r932 SET candidate_hit=0 WHERE window_id='A'");
            assertThrows(IllegalStateException.class,()->tx(db,()->commitProjectionCP12(db,ready,106)));
            assertEquals("0",value(db,"SELECT count(*) FROM research_projection_ack_v2"));
            assertEquals("0",value(db,"SELECT count(*) FROM research_matrix_checkpoint_v2"));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    /** Wire fixtures exercise original manifest checks, storage and teacher identity only. */
    static ExpertRef frozen(SQLiteDatabase db,CandidateAstR952 ast,int born){
        FeatureManifestR952 m=ast.graphSpec.manifest;
        int d=m.inputDimension,f=m.orderedFeatureIds.size(),n=ast.graphSpec.experts.size();
        double[] mean=new double[f],sigma=new double[f];Arrays.fill(sigma,1);
        ModelKind kind=ast.graphSpec.modelKind;
        double[] weights=new double[Modern.expectedWeights(kind,d,f,n)];Arrays.fill(weights,1.0/weights.length);
        if(kind==ModelKind.SOFTMAX_LINEAR)for(int i=0;i<d;i++)weights[2*d+i]+=.18;
        Modern fixture=new Modern(kind,ast.family,d,f,n,120,42,issue(1),m.hash,
                Modern.normalizerHash(m.orderedFeatureIds,mean,sigma),m.graphHash,sha("fixture"),mean,sigma,
                weights,new int[0],new double[0],new int[0],new int[0],new double[0],ast.graphSpec.experts);
        Model model=Model.fromModern(fixture);
        String structure=FrozenCandidateAdapterR958.structure(ast,model);
        String id=FrozenCandidateAdapterR958.PREFIX+structure.substring(0,24);
        db.execSQL("INSERT INTO r967_frozen_candidate_all VALUES(?,?,?,?,?,?,?,?,'','','',0,?,?)",
                new Object[]{id,id,ast.canonical,model.payload(),structure,model.hash(),issue(1),issue(born),row(born).openTime,sha("fixture|"+id)});
        return new ExpertRef(structure,model.hash(),m.hash,ast.position);
    }
    @Test public void genuineFrozenExpertReferencesAreDirectionalAndPositionScoped()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            setupPairs(db);FactorStudyR24AndroidTest.registryAtoms(db);RollingFixtureR24.save(db,row(10));
            Program p=FactorStudyR24AndroidTest.compile(db,FactorArm.OWN_LAG);
            ExpertRef first=frozen(db,p.ast,2);
            ExpertRef second=frozen(db,FactorStudyR24AndroidTest.compile(db,FactorArm.CROSS_LAG).ast,3);
            CandidateAstR952 child=newFamilyFromParentCP12(p.ast,CandidateAstR952.Family.EXPERT,p.specs,Arrays.asList(first,second),0);
            ExpertRef student=frozen(db,child,4);
            assertTrue(MatrixRegistrationR75.teacherPair(db,first.freezeHash,student.freezeHash,issue(10),3));
            assertFalse(MatrixRegistrationR75.teacherPair(db,student.freezeHash,first.freezeHash,issue(10),3));
            assertFalse(MatrixRegistrationR75.teacherPair(db,first.freezeHash,student.freezeHash,issue(10),1));
            db.execSQL("UPDATE research_fixed_window_r932 SET structural_hash=CASE WHEN window_id='A' THEN ? ELSE ? END",
                    new Object[]{first.freezeHash,student.freezeHash});
            db.execSQL("UPDATE research_fixed_pair_r932 SET position=3");
            Spec s=MatrixRegistrationR75.spec(Type.TeacherMatrix,first.freezeHash+"|"+student.freezeHash);
            assertTrue(step(db,s,100));
            CheckpointCP4 cp=project(db);
            assertEquals(1,cp.sampleCount);
            assertEquals(1,metrics(decode(s,cp.payload())).get("support")[0],0);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
