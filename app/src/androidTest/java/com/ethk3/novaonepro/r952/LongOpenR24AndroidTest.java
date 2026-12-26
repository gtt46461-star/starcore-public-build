package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.LongCoverageR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.LongCandidateLifecycleR81.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Two real asset seeds, CP4 graph compiler and CP9 optimizer. Registration
 * tables are disposable fixtures. No claim on a production TRAIN task,
 * independent outcome or actual R81 maturity is implied. */
@RunWith(AndroidJUnit4.class)
public final class LongOpenR24AndroidTest {
    static void setupStore(SQLiteDatabase db,List<Models.Draw> draws)throws Exception{
        CreationLedgerR24AndroidTest.seed(db);
        tx(db,()->{
            TrainingEvidenceR24.install(db);
            for(String col:new String[]{"family","spec_version","position INTEGER"})
                db.execSQL("ALTER TABLE research_atom_spec_v2 ADD COLUMN "+col);
            try(android.database.Cursor c=db.rawQuery("SELECT atom_id,spec_hash,params_json,output_type,min_history,missing_policy,state FROM research_atom_spec_v2",null)){
                while(c.moveToNext()){
                    AtomSpecCP4 a=AtomSpecCP4.fromRegistry(c.getString(0),c.getString(1),c.getString(2),c.getString(3),
                            c.getInt(4),c.getString(5),c.getString(6));
                    db.execSQL("UPDATE research_atom_spec_v2 SET family=?,spec_version=?,position=? WHERE atom_id=?",
                            new Object[]{a.family,a.version,a.position,a.atomId});
                }
            }
            db.execSQL("CREATE TABLE research_action_v2(action_id TEXT PRIMARY KEY,finding_id,action_type,operator,proposal_json,"
                    +"evidence_hash,seed,parent_hashes_json,protocol_hash,planned_endpoint,alpha_identity,state,child_id,last_error)");
            db.execSQL("CREATE TABLE research_finding_v2(finding_id TEXT PRIMARY KEY,game_code,candidate_version,source_issue,"
                    +"episode_start_issue,problem_type,severity,evidence_hash,evidence_json,hypothesis,falsification_test,state,created_at,updated_at)");
            db.execSQL("CREATE TABLE research_finding_evidence_v2(finding_id,evidence_hash,source_issue)");
            db.execSQL("CREATE TABLE research_action_input_boundary_cp12(action_id TEXT PRIMARY KEY,source_issue,"
                    +"selection_boundary,evidence_hash,boundary_hash,created_at)");
            db.execSQL("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,intent_id,ast,structural_hash TEXT UNIQUE,parent_id,"
                    +"state,future_n,created_issue,may_create_real,created_at)");
            db.execSQL("CREATE TABLE r952_intent(intent_id TEXT PRIMARY KEY,problem_type,parent_candidates,evidence_deficit,"
                    +"target_metrics,allowed_operators,budget,created_issue,intent_hash,created_at)");
            db.execSQL("CREATE TABLE research_training_protocol_v2(protocol_hash TEXT PRIMARY KEY,candidate_id TEXT UNIQUE,input_hash,"
                    +"ast_hash,feature_manifest_hash,model_kind,train_first,train_last,embargo_issue,validation_first,validation_last,"
                    +"train_n,validation_n,seed,protocol_json,registered_issue,created_at)");
            db.execSQL("CREATE TABLE research_development_receipt_v2(receipt_hash TEXT PRIMARY KEY,artifact_hash TEXT UNIQUE,"
                    +"protocol_hash TEXT UNIQUE,validation_hash)");
            db.execSQL("CREATE TABLE r952_artifact(artifact_hash TEXT PRIMARY KEY,candidate_id,target_issue,payload_hash,"
                    +"training_kind,development_receipt_hash,development_sample_n,validation_sample_n,validation_pass,validation_hash)");
            db.execSQL("CREATE TABLE r958_frozen_predraw(candidate_id,record_hash,context_hash,captured_at,frozen_context,target_issue)");
            db.execSQL("CREATE TABLE "+ResearchEvaluationRunR967.ALL+"(candidate_id,ast,structural_hash,model_hash,trained_until_issue)");
            db.execSQL("CREATE TABLE "+ModernFamilyFactoryCP12.CREATION+"(family,variant INTEGER CHECK(variant BETWEEN 0 AND 39),"
                    +"candidate_id,ast,ast_hash,state,PRIMARY KEY(family,variant))");
            db.execSQL("CREATE TABLE "+ComputationReceiptR974.LINEAGE+"(child_id,parent_id,parent_role,parent_ast,"
                    +"evidence_hash,created_issue,PRIMARY KEY(child_id,parent_id))");
            db.execSQL("CREATE TABLE "+ResearchTaskQueueR967.TABLE+"(task_id TEXT PRIMARY KEY,kind,candidate_id,"
                    +"target_issue,stream_seq,input_hash,authority_ref,status)");
            timeline(db,draws);LongCandidateLifecycleR81.schema(db);
        });
    }

    static final class Run {
        final CandidateAstR952 ast;
        final String first,last,validationFirst,validationLast,embargo,input,evidence,protocol,body,trained;
        final DevelopmentScreenR24.Plan screen;
        final TrainingEvidenceR24.Fit fit;
        final CandidateCompilerR952.Model model;
        final long seed;
        final List<DevelopmentTrainerCP9.Row> data=new ArrayList<>();
        Run(SQLiteDatabase db,CandidateAstR952 graph,List<AtomSpecCP4> atoms,List<Models.Draw> calendar)throws Exception{
            ast=graph;
            CandidateCompilerR952.Program program=CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,atoms);
            boolean augmented=!program.manifest.summarySpecRefs.isEmpty();
            List<Models.Draw> tail=DevelopmentProductionCP12.selectHistoryCP12(calendar,program.manifest.requiredHistory,true);
            try(DevelopmentInputCP9.Input original=CrossTrialR24AndroidTest.input(tail);
                    DevelopmentProductionCP12.FeatureAtomHistoryR79 history=new DevelopmentProductionCP12.FeatureAtomHistoryR79(
                        original,graph.position,RuntimeMemoryGuardR811.algorithmAtomMatrixBudget(),TrainingEvidenceR24.DEV)){
                input=original.inputHash;
                DevelopmentInputCP9.Split split=original.split(program.manifest.requiredHistory);
                assertEquals(300,split.trainN);
                screen=new DevelopmentScreenR24.Plan(original,split,ast,TrainingEvidenceR24.DEV,atoms);
                first=original.issue(split.trainFirst);last=original.issue(split.trainEnd-1);
                embargo=original.issue(split.embargo);validationFirst=original.issue(split.validationFirst);
                validationLast=original.issue(split.validationEnd-1);
                DevelopmentProductionCP12.SeedPlan plan=new DevelopmentProductionCP12.SeedPlan(ast,first,last,split.trainN);
                seed=plan.seed;
                Map<String,Object> descriptor=fields("fixture","R24_UNPUBLISHED_ORDERED_PAIRED_INPUT",
                        "revision",DevelopmentProductionCP12.DEV_V2,"header",original.header.canonical,
                        "inputHash",input,"astHash",graph.structuralHash,"manifestHash",program.manifest.hash,
                        "modelKind",graph.graphSpec.modelKind.name(),"inputSelectionPolicy",augmented?"BOUND_TAIL300":"DATA_UP_TO1200",
                        "sourceIssue",validationLast,"selectionBoundary",next(validationLast),
                        "trainFirst",first,"trainLast",last,"embargoIssue",embargo,"validationFirst",validationFirst,
                        "validationLast",validationLast,"trainN",split.trainN,"seed",seed);
                screen.bind(descriptor);plan.bind(descriptor);
                body=StrictCanonicalJson.writeContext(descriptor);protocol=sha256(body);
                for(int i=split.trainFirst;i<split.validationEnd;i++){
                    if(i==split.embargo)continue;
                    DevelopmentProductionCP12.RollingFeatureR343 row=DevelopmentProductionCP12.originalRowR24(
                            db,program,original,i,protocol,history);
                    assertEquals(augmented,!row.sourceJson.isEmpty());
                    assertEquals(original.issue(i),row.row.issue);
                    data.add(row.row);
                }
                assertEquals(420,data.size());
                CandidateCompilerR952.Modern shape=DevelopmentProductionCP12.initialShapeR24(graph,split.trainN,seed,validationLast);
                DevelopmentTrainerCP9.Dataset dataset=new DevelopmentTrainerCP9.Dataset(shape,protocol,input,
                        program.manifest.orderedFeatureIds,program.manifest.missingPolicyPerFeature,data,split.trainN);
                DevelopmentTrainerCP9.State state=DevelopmentTrainerCP9.start(dataset);
                int steps=0;
                while(!state.complete()){
                    DevelopmentTrainerCP9.step(dataset,state);
                    if(++steps>200000)fail("training did not reach validation");
                }
                evidence=sha256("Controlled CP9|"+protocol+'|'+dataset.rowsHash+'|'+state.orderedPredictionHash());
                model=DevelopmentTrainerCP9.finish(dataset,state,evidence);
                trained=model.hash();
                fit=new TrainingEvidenceR24.Fit(dataset,state,model);
                assertTrue(fit.steps>0);assertNotEquals(fit.initial,fit.weights);
            }
        }
    }
    static void compare(Run a,Run b){
        assertEquals(a.first,b.first);assertEquals(a.last,b.last);assertEquals(a.embargo,b.embargo);
        assertEquals(a.validationFirst,b.validationFirst);assertEquals(a.validationLast,b.validationLast);
        assertEquals(a.screen.calendar,b.screen.calendar);
        assertNotEquals(a.trained,b.trained);
        for(int i=0;i<a.data.size();i++){
            DevelopmentTrainerCP9.Row x=a.data.get(i),y=b.data.get(i);
            assertEquals(x.issue,y.issue);assertEquals(x.actual,y.actual);
            double[] v=x.valuesCopy(),w=y.valuesCopy();
            assertEquals(v.length+6,w.length);
            assertArrayEquals(v,Arrays.copyOf(w,v.length),0);
            assertArrayEquals(x.presentCopy(),Arrays.copyOf(y.presentCopy(),v.length));
            for(int k=v.length;k<w.length;k++)assertTrue(y.presentCopy()[k]);
        }
        assertNotEquals(a.fit.score.probabilityHash,b.fit.score.probabilityHash);
        System.out.println("R24_LONG_PAIRED_CONTROLLED_NO_FUTURE aligned="+a.data.size()
                +" first="+a.first+" last="+a.validationLast+" shortCE="+a.fit.score.ce+" extendedCE="+b.fit.score.ce
                +" shortHits="+a.fit.score.hits+" extendedHits="+b.fit.score.hits+" pruned=0"
                +" shortModel="+a.trained+" longModel="+b.trained);
    }
    @Test public void unprunedControlAndExtendedModelTrainOnIdenticalDates()throws Exception{
        File f=file();List<Models.Draw> history=rows();
        try(SQLiteDatabase db=open(f)){
            setupStore(db,history);
            CandidateAstR952 l=CreationLedgerR24AndroidTest.source(db,1,1);
            CandidateAstR952 r=CreationLedgerR24AndroidTest.source(db,1,2);
            CandidateAstR952 g=CreationLedgerR24AndroidTest.lower(db,"L R SUBTRACT",l,r);
            LongRecipeR24 recipe=new LongRecipeR24(g,specs(db,g),FIXED,"L R SUBTRACT");
            Run base=new Run(db,g,specs(db,g),history);
            Run ext=new Run(db,recipe.child.ast,recipe.child.specs,history);
            compare(base,ext);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    static Run trainAndRecord(SQLiteDatabase db,List<Models.Draw> history)throws Exception{
        CandidateAstR952[] parent=new CandidateAstR952[1];
        final String rule="L R SUBTRACT";
        tx(db,()->{
            appendRule(db,new RuleProgramR24(rule),1);
            String id=enqueue(db,2);assertNotNull(id);
            Ticket t=claim(db,System.currentTimeMillis(),RuleDirectorR24.mono());
            assertEquals(id,t.work);assertEquals(1,t.position);
            ModernSeedFactoryCP12.SeedRow a=RuleDirectorR24.source(db,t.left,t.position);
            ModernSeedFactoryCP12.SeedRow b=RuleDirectorR24.source(db,t.right,t.position);
            CandidateAstR952 g=RuleDirectorR24.lower(db,t,a,b);parent[0]=g;
            assertTrue(RuleDirectorR24.propose(db,t,g,new GraphMeaningR24(g,specs(db,g)),a,b,source(history)));
        });
        Run r=new Run(db,parent[0],specs(db,parent[0]),history);
        tx(db,()->{
            long now=System.currentTimeMillis();
            Ticket t=claim(db,now,RuleDirectorR24.mono());assertNotNull(t);
            String issue=next(r.validationLast),candidate="CP12-RULE-"+r.ast.structuralHash.substring(0,24);
            String intent=ResearchIntentLedgerR952.put(db,"SCALAR_COMPOSITION",t.ast,"UNTRAINED_NO_FUTURE",
                    "DEVELOPMENT_AND_INDEPENDENT_FUTURE",t.program,1,t.selection);
            db.execSQL("INSERT INTO r952_candidate VALUES(?,?,?,?,'','NURSERY',0,?,0,?)",
                    new Object[]{candidate,intent,r.ast.canonical,r.ast.structuralHash,issue,now});
            db.execSQL("UPDATE research_action_v2 SET child_id=?,state='WAIT_FUTURE' WHERE action_id=?",
                    new Object[]{candidate,t.action});
            db.execSQL("INSERT INTO research_training_protocol_v2 VALUES(?,?,?,?,?,?,?,?,?,?,?,?,120,?,?,?,?)",
                    new Object[]{r.protocol,candidate,r.input,r.ast.structuralHash,r.ast.graphSpec.manifest.hash,
                            r.ast.graphSpec.modelKind.name(),r.first,r.last,r.embargo,r.validationFirst,r.validationLast,
                            r.fit.train,r.seed,r.body,issue,now});
            release(db,t,"REGISTERED","CONTROLLED_CP9_RECEIPT","fixture-input",now,0);
            String artifact=sha256("CP8_DEV_ARTIFACT|"+candidate+'|'+r.protocol+'|'+r.trained+'|'+r.evidence);
            db.execSQL("INSERT INTO r952_artifact VALUES(?,?,?,?,'DEVELOPMENT_AST3',?,?,120,1,?)",
                    new Object[]{artifact,candidate,r.validationLast,r.trained,r.evidence,r.fit.train,r.fit.score.digest});
            db.execSQL("INSERT INTO research_development_receipt_v2 VALUES(?,?,?,?)",
                    new Object[]{r.evidence,artifact,r.protocol,r.fit.score.digest});
            r.screen.insert(db,candidate,r.protocol,r.input);
            r.fit.commit(db,artifact,candidate,TrainingEvidenceR24.DEV,r.protocol,r.evidence,r.trained,now);
        });
        return r;
    }

    static void setRegistered(SQLiteDatabase db,Creation c){
        assertEquals("PROPOSED",c.state);
        db.execSQL("UPDATE "+(c.open?LongOpenR24.OPEN:CREATION)
                +" SET state='REGISTERED',generation=generation+1 WHERE source_hash=?",new Object[]{c.source});
        db.execSQL("INSERT INTO r952_candidate VALUES(?,?,?,?,?,'NURSERY',0,?,0,1)",
                new Object[]{c.candidate,c.intent,c.encoded,c.astHash,c.parent,next(c.sourceIssue)});
        db.execSQL("UPDATE research_action_v2 SET child_id=?,state='WAIT_FUTURE' WHERE action_id=?",
                new Object[]{c.candidate,c.action});
    }
    static void insertLegacy(SQLiteDatabase db,CandidateAstR952 ast){
        db.execSQL("INSERT INTO r952_candidate VALUES('foundation-A','controlled',?,?,'','NURSERY',0,?,0,1)",
                new Object[]{ast.canonical,ast.structuralHash,issue(1)});
        db.execSQL("INSERT INTO "+ModernFamilyFactoryCP12.CREATION+" VALUES('LINEAR',0,'foundation-A',?,?,'REGISTERED')",
                new Object[]{ast.canonical,ast.structuralHash});
    }
    static void priorTraces(SQLiteDatabase db){
        for(int i=0;i<40;i++)db.execSQL("INSERT INTO "+CreationLedgerR24.TRACE
                +" VALUES(?,?,'ROLLING_REFIT','old',1,'a','s',1,'original','CONSTANT_ACTION',?)",
                new Object[]{"archived-"+i,"prior-"+i,i});
    }
    @Test public void independentSourcesShareOneSeatReopenAndRejectTampering()throws Exception{
        File f=file();List<Models.Draw> history=rows();
        try{
            Run run;String source=source(history),childId;
            CandidateAstR952 legacy;
            ModernFamilyFactoryCP12.Proposal old;
            Coverage legacyCoverage;
            try(SQLiteDatabase db=open(f)){
                setupStore(db,history);tx(db,()->priorTraces(db));
                run=trainAndRecord(db,history);
                assertEquals(41,number(db,"SELECT COUNT(*) FROM "+CreationLedgerR24.TRACE));
                LongParentR24 registered=new LongParentR24(db,FIXED,run.protocol);
                CandidateAstR952 l=CreationLedgerR24AndroidTest.source(db,1,1),r=CreationLedgerR24AndroidTest.source(db,1,2);
                legacy=CreationLedgerR24AndroidTest.lower(db,"L R MULTIPLY",l,r);
                assertEquals(legacy.family,run.ast.family);assertNotEquals(legacy.structuralHash,run.ast.structuralHash);
                tx(db,()->insertLegacy(db,legacy));
                old=ModernFamilyFactoryCP12.longSummaryFromDataParentR81(legacy,specs(db,legacy),FIXED,0);
                legacyCoverage=coverage(db,legacy,history);
                Coverage openCoverage=coverage(db,run.ast,history);
                tx(db,()->{
                    assertNull(LongOpenR24.pick(db,FIXED,source));
                    assertEquals("",LongOpenR24.pick(db,FIXED,source));
                    assertNull(LongOpenR24.pick(db,FIXED,source));
                    assertEquals("",LongOpenR24.pick(db,FIXED,source));
                    assertNull(LongOpenR24.pick(db,FIXED,source));
                    assertEquals(run.protocol,LongOpenR24.pick(db,FIXED,source));
                    assertNull(pending(db));
                    propose(db,old,legacy,"foundation-A","LINEAR",0,legacyCoverage);
                    assertFalse(pending(db).open);
                    assertEquals("LONG_PROPOSAL_CAPACITY",assertThrows(DevelopmentProductionCP12.Wait.class,
                            ()->proposeOpen(db,registered,openCoverage)).reason);
                    setRegistered(db,pending(db));
                    assertNull(pending(db));
                });
                assertThrows(RuntimeException.class,()->tx(db,()->db.execSQL("INSERT INTO "
                        +ModernFamilyFactoryCP12.CREATION+" VALUES('LINEAR',40,'B','','','REGISTERED')")));
                tx(db,()->{
                    proposeOpen(db,registered,openCoverage);
                    assertTrue(pending(db).open);
                    assertEquals("LONG_PROPOSAL_CAPACITY",assertThrows(DevelopmentProductionCP12.Wait.class,
                            ()->propose(db,old,legacy,"foundation-A","LINEAR",0,legacyCoverage)).reason);
                });
                childId=pending(db).candidate;
                assertEquals(1,number(db,"SELECT count(*) FROM "+CREATION));
                assertEquals(1,number(db,"SELECT count(*) FROM "+LongOpenR24.OPEN));
                assertEquals(1,number(db,"SELECT count(*) FROM "+ModernFamilyFactoryCP12.CREATION));
            }
            try(SQLiteDatabase db=open(f)){
                Creation c=pending(db);assertTrue(c.open);assertEquals(childId,c.candidate);
                LongParentR24 proof=LongOpenR24.reopen(db,c);
                assertEquals(run.protocol,proof.protocol);
                assertEquals(proof.source,c.source);
                tx(db,()->LongOpenR24.guard(db,proof,c));
                assertThrows(RuntimeException.class,()->tx(db,()->db.execSQL("UPDATE "+LongOpenR24.OPEN+" SET digit=8")));
                for(String sql:new String[]{
                        "UPDATE r952_candidate SET state='QUARANTINED' WHERE candidate_id='"+proof.id+"'",
                        "UPDATE research_training_protocol_v2 SET input_hash='other'",
                        "UPDATE research_training_protocol_v2 SET seed=seed+1",
                        "UPDATE "+SOURCE+" SET state='RETIRED'",
                        "UPDATE "+WORK+" SET state='DUPLICATE'",
                        "INSERT INTO "+DevelopmentScreenR24.RETIRE+" SELECT candidate,role,mechanism,'a','b','"
                                +DevelopmentScreenR24.POLICY+"',1 FROM "+CreationLedgerR24.FORM}){
                    db.beginTransaction();
                    try{
                        db.execSQL(sql);
                        assertThrows(sql,RuntimeException.class,()->LongOpenR24.guard(db,proof,c));
                        assertThrows(sql,RuntimeException.class,()->LongOpenR24.reopen(db,c));
                    }finally{db.endTransaction();}
                }
                tx(db,()->{LongOpenR24.guard(db,proof,c);setRegistered(db,c);});
                assertNull(pending(db));
                Run longRun=new Run(db,proof.extension.child.ast,proof.extension.child.specs,history);
                compare(run,longRun);
                String task=sha256("controlled-readback|"+c.action);
                tx(db,()->{
                    String evidence=value(db,"SELECT evidence_hash FROM research_action_v2 WHERE action_id='"+c.action+"'");
                    ComputationReceiptR974.lineage(db,c.candidate,c.parent,"PRIMARY",run.ast.canonical,evidence,next(c.sourceIssue));
                    db.execSQL("INSERT INTO research_training_protocol_v2(protocol_hash,candidate_id,input_hash,ast_hash,"
                            +"protocol_json,registered_issue) VALUES(?,?,?,?,?,?)",new Object[]{longRun.protocol,c.candidate,
                                    longRun.input,c.astHash,longRun.body,next(c.sourceIssue)});
                    db.execSQL("INSERT INTO "+ResearchTaskQueueR967.TABLE
                            +" VALUES(?,'TRAIN_CANDIDATE',?,?,?,?,?,'PENDING')",new Object[]{task,c.candidate,
                                    next(c.sourceIssue),longRun.protocol,longRun.input,c.action});
                    readBirth(db,c,task,longRun.protocol,longRun.input,true);
                });
                readBirth(db,c,task,longRun.protocol,longRun.input,false);
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE r952_candidate SET future_n=1 WHERE candidate_id=?",new Object[]{c.candidate});
                    assertEquals("LONG_TRAIN_INHERITED_AUTHORITY",assertThrows(IllegalStateException.class,
                            ()->readBirth(db,c,task,longRun.protocol,longRun.input,true)).getMessage());
                    db.execSQL("UPDATE "+ResearchTaskQueueR967.TABLE+" SET input_hash='other'");
                    assertEquals("LONG_TRAIN_LINEAGE_ABSENT",assertThrows(IllegalStateException.class,
                            ()->readBirth(db,c,task,longRun.protocol,longRun.input,false)).getMessage());
                }finally{db.endTransaction();}
                ResultOriginR24.Proof origin=ResultOriginR24.validate(db,c.action);
                assertEquals(c.candidate,origin.child);
                tx(db,()->origin.guard(db));
                Coverage newCoverage=coverage(db,run.ast,history);
                assertThrows(RuntimeException.class,()->tx(db,()->proposeOpen(db,proof,newCoverage)));
                assertEquals(1,number(db,"SELECT count(*) FROM "+LongOpenR24.OPEN));
                assertEquals(1,number(db,"SELECT count(*) FROM "+CREATION));
                assertNull(pending(db));
                Map<String,Object> report=new TreeMap<>();
                LongOpenR24.report(db,report);
                assertTrue(report.toString().contains(proof.protocol));
                System.out.println("R24_LONG_OPEN_CONTROLLED parent="+proof.id+" source="+proof.source
                        +" legacy=1 open=1 seat=1 trace=41 candidatesShareAuthority=false");
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
