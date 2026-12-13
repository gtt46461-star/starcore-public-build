package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.*;
import static com.ethk3.novaonepro.r952.MatrixSourceRouterCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSourceR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.MatrixPolicyR24AndroidTest.original;

/** Controlled provenance fixture. The production compiler, scoring, replay and matrix paths run in full.
 * The isolated tables never constitute a published run, certificate or a future observation. */
@RunWith(AndroidJUnit4.class)
public final class MatrixAtomR24AndroidTest {
    private static final int AT=150;
    private static final String TARGET=issue(AT);
    static class Capture {
        FrozenCandidateAdapterR958.Frozen owner;
        Program program;
        FrozenGraphContextCP4 graph;
        String payload,pred,input,hash,key,settlement,wire;
        long at;
        double raw;
        K3ActionSpaceEngine.ActionIdentity selected;
        Models.Draw actual;
        int hit;
        void prepare(SQLiteDatabase db)throws Exception{
            original(db);FactorStudyR24AndroidTest.registryAtoms(db);
            db.execSQL("CREATE TABLE research_capture_opportunity_r932(target_issue,candidate_key,execution_started,"
                    +"frozen,status,reason,record_hash)");
            for(String c:new String[]{"frozen_context TEXT","context_hash TEXT","label_hash TEXT",
                    "settlement_hash TEXT","hit INTEGER","proof_error TEXT"})
                db.execSQL("ALTER TABLE r958_frozen_predraw ADD COLUMN "+c);
            tx(db,()->AtomAdmissionCP12.schemaCP12(db));
            program=FactorStudyR24AndroidTest.compile(db,ModernFamilyFactoryCP12.FactorArm.OWN_LAG);
            ExpertRef ref=MatrixPairR24AndroidTest.frozen(db,program.ast,2);
            owner=FrozenCandidateAdapterR958.load(db,FrozenCandidateAdapterR958.PREFIX+ref.freezeHash.substring(0,24));
            key="algorithm:"+owner.id;
            List<Models.Draw> rows=FactorStudyR24AndroidTest.rows(-1);
            PITSnapshotContractR952 pit=MatrixPrefixR24AndroidTest.pit(rows,AT);
            try(FrozenGraphContextCP4 ctx=FrozenCandidateAdapterR958.prepareContextCP8(db,owner,pit,System.currentTimeMillis())){
                at=ctx.frozenAt;
                wire=ctx.canonicalJson();hash=ctx.contextHash;
                double[] values=program.compute(pit,ctx).values();
                double[] probs=owner.model.probabilities(values);
                double[] replay=Model.parse(owner.model.payload()).probabilities(values);
                CandidateExecutionAuditR932.Builder audit=new CandidateExecutionAuditR932.Builder();
                for(K3ActionSpaceEngine.ActionIdentity action:K3ActionSpaceEngine.enumerateIdentityUniverse()){
                    double score=sum(probs,action);
                    audit.add(action.globalOrdinal,score,sum(replay,action),action.globalOrdinal);
                    if(selected==null||score>raw){selected=action;raw=score;}
                }
                CandidateExecutionAuditR932.Proof proof=audit.finish(selected.globalOrdinal,program.codeHash,program.codeHash,
                        owner.modelHash,owner.modelHash,owner.modelHash);
                input=sha("controlled|"+pit.snapshotHash+"|"+hash);
                pred=sha("R958_FROZEN_PREDRAW|"+owner.id+'|'+TARGET+'|'+input+'|'+proof.scoreHash+'|'+selected.globalOrdinal);
                payload=new JSONObject().put("selected_score",raw).put("selected_score_hex",Double.toHexString(raw))
                        .put("candidate_key",key).put("target_issue",TARGET).put("prediction_hash",pred)
                        .put("input_hash",input).put("score_hash",proof.scoreHash).put("selected_ordinal",selected.globalOrdinal)
                        .put("may_authorize_real",false).toString();
                db.execSQL("INSERT INTO research_candidate_execution_r932 VALUES(?,?,?,?,?,?,?,?,?)",
                        new Object[]{key,TARGET,sha(payload),payload,pred,input,proof.scoreHash,1200,at});
                db.execSQL("INSERT INTO r958_frozen_predraw(target_issue,candidate_id,record_hash,input_hash,position,n1,n2,n3,"
                        +"score,captured_at,frozen_context,context_hash,settled,proof_error) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,0,'')",
                        new Object[]{TARGET,owner.id,pred,input,selected.position,selected.n1,selected.n2,selected.n3,raw,at,wire,hash});
                db.execSQL("INSERT INTO research_capture_opportunity_r932 VALUES(?,?,1,1,'FROZEN','',?)",
                        new Object[]{TARGET,key,pred});
            }
            actual=rows.get(AT);actual.openTime=at+20000;
            int label=actual.getNumberAtPosition(selected.position);
            hit=(AppConfig.buildK3Mask(selected.n1,selected.n2,selected.n3)&(1<<(label-1)))==0?0:1;
            settlement=sha("controlled-terminal-"+TARGET);
            tx(db,()->{
                RollingFixtureR24.save(db,actual);
                db.execSQL("INSERT INTO "+TASK+" VALUES(?,?,?,'COMPLETED',?,?)",
                        new Object[]{TARGET,TARGET,DrawHashR36.sha256V2(actual),settlement,actual.openTime+600});
                assertEquals(1,FrozenCandidateAdapterR958.settleOneR24(db,actual,settlement,owner.id));
                assertEquals(0,FrozenCandidateAdapterR958.settleOneR24(db,actual,settlement,owner.id));
                db.execSQL("INSERT INTO research_fixed_window_r932 VALUES('F',?,?,?,?,?,'OPEN','R967_FORMAL_PLAN_V1')",
                        new Object[]{key,owner.structure,TARGET,issue(AT+300),at-1});
                db.execSQL("INSERT INTO research_cp4_frozen_lifetime VALUES('F',?,?,?,?)",
                        new Object[]{key,TARGET,issue(AT+300),sha("identity")});
                db.execSQL("INSERT INTO research_cp4_window_binding VALUES('F','F',?,?,1,?)",
                        new Object[]{TARGET,issue(AT+300),sha("plan")});
                db.execSQL("INSERT INTO research_fixed_pair_r932 VALUES('F',?,?,?,?,?,?,?,?,?,?,?,1)",
                        new Object[]{TARGET,pred,selected.position,selected.n1,selected.n2,selected.n3,.32,sha("cal"),at,hit,actual.openTime+500});
            });
        }
        double sum(double[] p,K3ActionSpaceEngine.ActionIdentity a){
            return a.position==program.ast.position?p[a.n1-1]+p[a.n2-1]+p[a.n3-1]:0;
        }
    }
    @Test public void frozenAtomContributesOnlyWithTheOriginalObservationAndAllScores()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            Capture x=new Capture();x.prepare(db);
            TypedAtomMoleculeGraphR930.NodeSpec node=null;
            for(TypedAtomMoleculeGraphR930.NodeSpec n:consumedAtomsCP12(x.owner.ast))
                if(x.program.specById(n.source).family.equals("ENTROPY"))node=n;
            assertNotNull(node);
            AtomSpecCP4 atom=x.program.specById(node.source);
            int feature=x.owner.ast.graphSpec.featureOutputIds.indexOf(node.id);
            Spec target=MatrixRegistrationR75.atomTargetSpec(x.owner.structure,x.owner.model,x.program.manifest,
                    atom,"NONE",feature,x.actual.getNumberAtPosition(x.selected.position)-1);
            Spec study=atomStudySpecCP12(x.owner.structure,x.owner.model,x.program.manifest,atom,"NONE",node);
            db.execSQL("UPDATE r958_frozen_predraw SET label_hash=?",new Object[]{sha("other")});
            assertThrows(IllegalStateException.class,()->prepareFrozenAtomCP12(db,target));
            db.execSQL("UPDATE r958_frozen_predraw SET label_hash=?",new Object[]{
                    sha("R958_EVAL_LABEL|"+x.pred+'|'+x.settlement+'|'+x.actual.getNumberAtPosition(x.selected.position))});
            db.execSQL("UPDATE research_candidate_execution_r932 SET action_count=1199");
            assertThrows(IllegalStateException.class,()->prepareFrozenAtomCP12(db,study));
            db.execSQL("UPDATE research_candidate_execution_r932 SET action_count=1200");
            PreparedInput observed=prepareFrozenAtomCP12(db,target);
            assertNotNull(observed);
            assertTrue(observed.sample.has(HIT_A));assertTrue(observed.sample.has(PAIRED));
            assertTrue(observed.sample.z!=0);
            CheckpointCP4 cp=enqueue(db,observed);assertNull(prepareFrozenAtomCP12(db,target));
            assertEquals(observed.sample.z,metrics(decode(target,cp.payload())).get("oosContribution")[0],1e-12);
            PreparedInput other=prepareFrozenAtomCP12(db,study);
            assertNotNull(other);assertEquals(observed.sample.z,other.sample.z,0);
            CheckpointCP4 projected=enqueue(db,other);
            assertEquals(projected.payloadHash,value(db,"SELECT payload_hash FROM "+AtomAdmissionCP12.TABLE));
            assertNotEquals("VALIDATED",value(db,"SELECT state FROM "+AtomAdmissionCP12.TABLE));
            Spec conf=frozenPolicySpecCP12(Type.ConfidenceMatrix,x.owner.structure,300);
            CheckpointCP4 original=enqueue(db,prepareFormalCandidateInputCP12(db,conf));
            assertEquals(x.raw,metrics(decode(conf,original.payload())).get("raw_conf")[0],0);
            Spec health=MatrixRegistrationR75.spec(Type.RuleHealthMatrix,x.owner.structure);
            CheckpointCP4 rule=enqueue(db,prepareRuleHealthCP12(db,health));
            assertEquals(1,metrics(decode(health,rule.payload())).get("coverage")[0],0);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
