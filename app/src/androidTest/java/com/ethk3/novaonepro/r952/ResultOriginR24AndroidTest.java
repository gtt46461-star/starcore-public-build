package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.CrossTrialR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.BoundAtomLifecycleR80.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/** Disposable registration fixtures. These cases do not grant evaluation credit. */
@RunWith(AndroidJUnit4.class)
public class ResultOriginR24AndroidTest {
    private static final String BASE="202612010001",SOURCE="202612010422",NEXT="202612010423";
    private static final String RAW="{\"atomId\":\"ATOM2-6944d5adb987f93fdfe2ec3d\",\"minimumHistory\":1,\"missingPolicy\":\"WAIT_CANDIDATE_SET; NEVER_DEFAULT_ZERO\",\"outputType\":\"SCALAR\",\"spec\":{\"context\":\"candidate_set\",\"family\":\"STRATEGY_DISAGREEMENT_TEMPLATE\",\"params\":{\"binding\":\"candidate_set\",\"window\":1},\"position\":1,\"regime\":\"ALL\",\"transform\":\"IDENTITY\",\"version\":\"CP2\"},\"specHash\":\"6944d5adb987f93fdfe2ec3d888bf2ba5bcdfd9d7cffb5073e27d758eaaedcfb\",\"state\":\"REQUIRES_BINDING\"}";
    static void setup(SQLiteDatabase db){
        db.beginTransaction();
        try{
            db.execSQL("CREATE TABLE research_atom_binding_v2(binding_hash TEXT PRIMARY KEY,atom_id TEXT,"
                    +"candidate_version TEXT,model_hash TEXT,cohort_hash TEXT,created_issue TEXT)");
            db.execSQL("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,intent_id TEXT,ast TEXT,structural_hash TEXT UNIQUE,"
                    +"parent_id TEXT,state TEXT,future_n INTEGER,created_issue TEXT,may_create_real INTEGER,created_at INTEGER)");
            db.execSQL("CREATE TABLE research_action_v2(action_id TEXT PRIMARY KEY,finding_id TEXT,action_type TEXT,"
                    +"operator TEXT,proposal_json TEXT,evidence_hash TEXT,seed INTEGER,parent_hashes_json TEXT,"
                    +"protocol_hash TEXT,planned_endpoint INTEGER,alpha_identity TEXT,state TEXT,child_id TEXT,last_error TEXT)");
            db.execSQL("CREATE TABLE research_finding_v2(finding_id TEXT PRIMARY KEY,candidate_version TEXT,problem_type TEXT,"
                    +"evidence_hash TEXT,evidence_json TEXT)");
            db.execSQL("CREATE TABLE research_finding_evidence_v2(finding_id TEXT,evidence_hash TEXT,source_issue TEXT)");
            db.execSQL("CREATE TABLE research_action_input_boundary_cp12(action_id TEXT PRIMARY KEY,source_issue TEXT,"
                    +"selection_boundary TEXT,evidence_hash TEXT,boundary_hash TEXT,created_at INTEGER)");
            ComputationReceiptR974.schema(db);ResultOriginR24.install(db);schemaR80(db);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static Map<String,Object> map(Object... a){
        Map<String,Object> m=new TreeMap<>();
        for(int i=0;i<a.length;i+=2)m.put((String)a[i],a[i+1]);return m;
    }
    static void candidate(SQLiteDatabase db,String id,String parent,CandidateAstR952 a){
        db.execSQL("INSERT INTO r952_candidate VALUES(?,'id',?,?,?,'NURSERY',0,?,0,1)",
              new Object[]{id,a.canonical,a.structuralHash,parent,NEXT});
    }
    static void action(SQLiteDatabase db,String id,String find,String wire,String ev,String parents,
                       String protocol,String problem,String child,String origin){
        db.execSQL("INSERT INTO research_finding_v2 VALUES(?,?,?,?,?)",new Object[]{find,child,problem,ev,origin});
        db.execSQL("INSERT INTO research_action_v2 VALUES(?,?,'NEW_FAMILY','CREATE',?,?,0,?,?,360,'','WAIT_FUTURE',?,'')",
                new Object[]{id,find,wire,ev,parents,protocol,child});
        db.execSQL("INSERT INTO research_action_input_boundary_cp12 VALUES(?,?,?,?,?,1)",new Object[]{id,SOURCE,NEXT,ev,
                sha256("CP12_ACTION_BOUNDARY|"+id+'|'+SOURCE+'|'+NEXT+'|'+ev)});
    }
    static final class Fixture {
        final String action,cohort,child,legacy,wire;
        Fixture(SQLiteDatabase db,boolean prior){
            AtomSpecCP4 atom=AtomSpecCP4.fromAssetLine(RAW);
            List<AtomSpecCP4> bank=registry();
            CandidateAstR952[] parents={graph(bank.get(0),bank,true,false),graph(bank.get(1),bank,true,false)};
            List<Object> refs=new ArrayList<>();Set<String> hashes=new TreeSet<>();
            for(int i=0;i<2;i++){
                hashes.add(parents[i].structuralHash);
                refs.add(map("candidate","freeze-"+i,"freeze",sha256("freeze"+i),"model",sha256("model"+i),
                         "learner","learner-"+i,"learnerAst",parents[i].structuralHash,"position",1));
            }
            String selection=StrictCanonicalJson.writeContext(map("revision",REVISION,"role",ROLE,"sourceIssue",BASE,
                    "position",1,"parents",refs,"specs",Collections.singletonList(map("spec",atom.specHash,"atom",atom.atomId)),
                    "selectionPolicy","POSITION_FAIR_FITTED_NOT_QUALIFIED_DISTINCT_LEARNERS_R81",
                    "featurePolicy","FIRST_COMPLETE_CONSECUTIVE_421_300_TRAIN_1_EMBARGO_120_VALIDATION"));
            cohort=sha256(selection);
            List<String> bindings=new ArrayList<>();
            for(int i=0;i<2;i++)bindings.add(bindingHashR80(atom.atomId,"freeze-"+i,sha256("model"+i),cohort));
            CandidateAstR952 ast=ModernFamilyFactoryCP12.boundFeatureGraphR80(Collections.singletonList(atom),bindings,1);
            legacy=ast.canonical;
            String ev=sha256("R80_FRESH_BOUND_ACTION|"+cohort+'|'+ast.structuralHash+'|'+SOURCE);
            action=sha256("R80_ACTION|"+ev);child="R80-BOUND-"+ast.structuralHash.substring(0,24);
            db.beginTransaction();
            try{
                db.execSQL("INSERT INTO "+COHORT+" VALUES(?,?,?,?,?,?,?,1,'PROPOSED',?,421,?,?,?,'id',10,'')",
                        new Object[]{cohort,selection,legacy,ast.structuralHash,ast.graphSpec.manifest.hash,BASE,
                                TargetIssueResolver.next(BASE).targetIssue,NEXT,SOURCE,action,child});
                for(int i=0;i<2;i++){
                    candidate(db,"learner-"+i,"",parents[i]);
                    db.execSQL("INSERT INTO "+PARENT+" VALUES(?,?,?,?,?,?,?,1)",new Object[]{cohort,i,"freeze-"+i,
                            sha256("freeze"+i),sha256("model"+i),"learner-"+i,parents[i].structuralHash});
                    db.execSQL("INSERT INTO research_atom_binding_v2 VALUES(?,?,?,?,?,?)",new Object[]{
                            bindings.get(i),atom.atomId,"freeze-"+i,sha256("model"+i),cohort,BASE});
                }
                candidate(db,child,"learner-0",ast);
                for(int i=0;i<2;i++)ComputationReceiptR974.lineage(db,child,"learner-"+i,
                        i==0?"PRIMARY":"FUSION_SECONDARY",parents[i].canonical,ev,NEXT);
                wire=ResultOriginR24.boundWire(readR80(db,cohort));
                action(db,action,sha256("R80_FINDING|"+ev),prior?legacy:wire,ev,
                        StrictCanonicalJson.writeContext(new ArrayList<>(hashes)),sha256("R80_EXPERIMENT|"+ev),
                        "BOUND_FEATURE_COHORT",child,selection);
                db.execSQL("UPDATE research_action_v2 SET state='PROPOSED',child_id=NULL");
                ResearchDirectorR952.PreparedEvolution request=new ResearchDirectorR952.PreparedEvolution(
                        child,action,"learner-0","id",parents[0].structuralHash,ev,"learner-1",parents[1].structuralHash);
                assertTrue(ResultOriginR24.pendingBound(db,request,ast,prior?legacy:wire));
                try{ResultOriginR24.pendingBound(db,request,ast,"AST3:{}");fail("invalid pending");}
                catch(ResultOriginR24.Invalid expected){assertEquals("R80_PENDING_WIRE",expected.getMessage());}
                db.execSQL("UPDATE research_action_v2 SET state='WAIT_FUTURE',child_id=?",new Object[]{child});
                db.execSQL("UPDATE "+COHORT+" SET state='REGISTERED',generation=generation+1");
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }
    @Test public void dualRegistryReadsTheOriginalGraphAndItsNewReference(){
        for(boolean prior:new boolean[]{true,false})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db);Fixture f=new Fixture(db,prior);
            ResultOriginR24.Proof proof=ResultOriginR24.validate(db,f.action);
            assertEquals(prior?"R80_VERIFIED_AST3":"R24_BOUND_ACTION_1",proof.protocol);
            assertNull(proof.parentLife);
            assertEquals(f.child,proof.parent);assertEquals(SOURCE,proof.source);
            db.beginTransaction();
            try{proof.guard(db);db.setTransactionSuccessful();}finally{db.endTransaction();}
            System.out.println("R24_RESULT_BOUND protocol="+proof.protocol+" receipt="+proof.original+" child="+proof.child);
        }
    }
    static String rejects(SQLiteDatabase db,String action){
        try{ResultOriginR24.validate(db,action);fail("incorrect origin was accepted");}
        catch(ResultOriginR24.Invalid bad){return bad.getMessage();}
        return "";
    }
    @Test public void alienWireIsolatedWithBoundedRetryAndTheOtherActionStillRuns(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db);Fixture f=new Fixture(db,false);
            String damaged="000",ev=sha256("test");
            action(db,damaged,"elsewhere",f.legacy,ev,"[]",ev,"NEW_FAMILY_FOUNDATION",f.child,"unrelated");
            assertEquals(damaged,ResultOriginR24.next(db,"",1L));
            String reason=rejects(db,damaged);
            assertEquals("RESULT_UNREGISTERED_BOUND_PREFIX",reason);
            db.beginTransaction();
            try{assertTrue(ResultOriginR24.reject(db,damaged,reason,1L));db.setTransactionSuccessful();}
            finally{db.endTransaction();}
            assertEquals(f.action,ResultOriginR24.next(db,"",2L));
            assertEquals("R24_BOUND_ACTION_1",ResultOriginR24.validate(db,f.action).protocol);
            assertEquals(damaged,ResultOriginR24.next(db,"",60001L));
        }
    }
    @Test public void corruptGraphLineageBoundaryAndOriginalsRejectedBeforeEvaluation(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db);Fixture f=new Fixture(db,true);
            for(String bad:new String[]{"AST3:{}","{}",f.wire.replace(f.cohort,sha256("other")),
                    f.legacy.replace("SOFTMAX_LINEAR","FIXED"),f.wire.replace("bindings","alternate")}){
                db.execSQL("UPDATE research_action_v2 SET proposal_json=?",new Object[]{bad});
                assertFalse(rejects(db,f.action).isEmpty());
            }
            db.execSQL("UPDATE research_action_v2 SET proposal_json=?",new Object[]{f.legacy});
            ResultOriginR24.Proof original=ResultOriginR24.validate(db,f.action);
            String[] corrupt={
                "UPDATE research_action_input_boundary_cp12 SET selection_boundary='202612010424'",
                "UPDATE research_finding_v2 SET evidence_hash='wrong'",
                "UPDATE research_finding_v2 SET evidence_json='{}'",
                "UPDATE r952_candidate SET structural_hash='wrong' WHERE candidate_id='learner-1'",
                "UPDATE r952_candidate SET ast='AST3:{}' WHERE candidate_id='learner-0'",
                "DELETE FROM r952_candidate WHERE candidate_id='learner-1'",
                "UPDATE research_action_v2 SET parent_hashes_json='[]'",
                "UPDATE research_action_v2 SET child_id='elsewhere'",
                "UPDATE r952_candidate SET structural_hash='wrong' WHERE candidate_id='"+f.child+"'"
            };
            for(String sql:corrupt){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    assertFalse(rejects(db,f.action).isEmpty());
                }finally{db.endTransaction();}
                assertEquals(original.original,ResultOriginR24.validate(db,f.action).original);
            }
            db.beginTransaction();
            try{
                db.execSQL("UPDATE research_action_v2 SET proposal_json='{}'");
                try{original.guard(db);fail("changed CAS");}catch(ResultOriginR24.Invalid expected){}
            }finally{db.endTransaction();}
            // Simulate an external damaged copy, leaving production triggers unchanged.
            db.execSQL("DROP TRIGGER r974_lineage_no_delete");
            db.execSQL("DELETE FROM r974_model_lineage WHERE parent_role='FUSION_SECONDARY'");
            assertEquals("R80_PARENT_LINEAGE_MISSING",rejects(db,f.action));
        }
    }
}
