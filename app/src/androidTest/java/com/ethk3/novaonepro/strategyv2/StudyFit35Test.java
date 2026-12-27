package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

public final class StudyFit35Test {
    private static void write(SQLiteDatabase db,StoreR27.EvolutionSink sink)throws Exception{
        var rows=sink.preparedRowsR24(db);
        db.beginTransaction();
        try{ResearchWriteQueueR27.execute(db,rows,"R35_STUDY_FIT");db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    @SuppressWarnings("unchecked")
    private static void fixture(int fault)throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        String proposal,policy;ReplayDatasetR27 d;int generation;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=CreationLoad35Test.seed(db,true);
                var sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                try(var cache=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(FlowBinding35Test.config(),cache,sink,()->0L)){
                    loop.step();generation=loop.generation;var ctx=loop.context();
                    FlowBinding35Test.publish(db,ctx);
                    var research=MechanismR24AndroidTest.read(db,ctx);
                    var child=research.directedFlowR35(ctx,generation,8,loop.creation);
                    assertNotNull(child);policy=child.policyHash();
                    var b=new ResearchWriteQueueR27.Batch();
                    proposal=research.stageBoundR31(b,child,ctx,1<<20,System.currentTimeMillis());
                    apply(db,b);
                    loop.directedResearch=Collections.singletonList(new ResearchStoreR30R1.Ready(proposal,child));
                    loop.step();assertEquals(3,loop.step);
                    loop.revalidateResearchAdmissions(db);loop.bindCatalogR24(db,sink.batch);
                    loop.step();assertEquals("BORN",loop.pendingState(policy));
                    loop.commitResearchAdmissions(sink.batch,System.currentTimeMillis());
                    if(fault==6||fault==7){
                        String wire=single(db,"SELECT payload_json FROM r30r1_proposal WHERE proposal_id=?",proposal);
                        Map<String,Object> afterGate=(Map<String,Object>)JsonR27.parse(wire);
                        if(fault==7)afterGate.put("consumer","I10");
                        else afterGate.put("candidate",MechanismR24AndroidTest.a.fullJson());
                        String raw=JsonR27.write(afterGate);
                        db.execSQL("UPDATE r30r1_proposal SET payload_json=?,payload_hash=? WHERE proposal_id=?",
                                new Object[]{raw,StatsR27.sha256(raw),proposal});
                        try{write(db,sink);fail("substitution in the writer queue");}
                        catch(ResearchStoreR30R1.StaleResearch stale){
                            assertNull(single(db,"SELECT state FROM r27_policy WHERE policy_hash=?",policy));
                            assertNull(single(db,"SELECT receipt_hash FROM r30r1_consume WHERE proposal_id=?",proposal));
                            assertEquals("READY",single(db,"SELECT state FROM r30r1_proposal WHERE proposal_id=?",proposal));
                            return;
                        }
                    }
                    write(db,sink);
                    assertNull(StudyOutcomeR24.read(db,proposal,policy,d.datasetHash,generation));
                    sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");loop.setSink(sink);
                    loop.step();loop.commitActualTrainingR24(sink.batch,db);
                    write(db,sink);
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                String wire=single(db,"SELECT detail FROM r24_study_development WHERE proposal=?",proposal);
                Map<String,Object> development=(Map<String,Object>)JsonR27.parse(wire);
                if(fault==8){
                    Map<String,Object> paired=(Map<String,Object>)development.get(DevelopmentPairsR35.KEY);
                    assertNotNull(paired);paired.put("mean",.2);paired.put("lower",.1);
                    String raw=JsonR27.write(development);
                    db.execSQL("UPDATE r24_study_development SET detail=?,checksum=? WHERE proposal=?",
                            new Object[]{raw,StatsR27.sha256(raw),proposal});
                }
                if(fault==1){
                    development.put("hits",0);development.put("actions",0);
                    String raw=JsonR27.write(development);
                    db.execSQL("UPDATE r24_study_development SET detail=?,checksum=? WHERE proposal=?",
                            new Object[]{raw,StatsR27.sha256(raw),proposal});
                }
                if(fault==2){
                    try{
                        db.execSQL("UPDATE r30r1_consume SET receipt_hash=? WHERE proposal_id=?",
                                new Object[]{StatsR27.sha256("wrong"),proposal});
                        fail("consumer must be immutable");
                    }catch(android.database.sqlite.SQLiteConstraintException expected){
                        assertTrue(expected.getMessage().contains("RESEARCH_CONSUMPTION_IMMUTABLE"));
                    }
                }
                if(fault==3)db.execSQL("UPDATE r30r1_proposal SET state='REJECTED' WHERE proposal_id=?",new Object[]{proposal});
                if(fault==4)db.execSQL("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",
                        new Object[]{MechanismR24AndroidTest.a.fullJson(),policy});
                if(fault==5)db.execSQL("DELETE FROM r24_formula_execution WHERE policy=?",new Object[]{policy});
                if(fault==0)db.execSQL("UPDATE r27_policy SET state='LIVE' WHERE policy_hash=?",new Object[]{policy});
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                if(fault!=0&&fault!=2){
                    try{
                        StudyOutcomeR24.read(db,proposal,policy,d.datasetHash,generation);
                        fail("unverified study accepted fault="+fault);
                    }catch(IllegalArgumentException invalid){
                        assertTrue(invalid.toString(),invalid.getMessage().contains("STUDY_"));
                    }
                }else{
                    var detail=StudyOutcomeR24.read(db,proposal,policy,d.datasetHash,generation);
                    assertEquals(Boolean.FALSE,detail.get("independentFuture"));
                    assertTrue(((Number)detail.get("actions")).longValue()>200);
                    assertTrue(CreationLoad35Test.number(db,"SELECT sum(fit_n) FROM r24_formula_execution")>200);
                    assertTrue(detail.get("executionR35") instanceof Map);
                    var pairing=(Map<?,?>)detail.get(DevelopmentPairsR35.KEY);
                    assertNotNull(pairing);
                    assertEquals(detail.get("observed"),pairing.get("opportunities"));
                    assertEquals(detail.get("actions"),pairing.get("actions"));
                    assertEquals(detail.get("hits"),pairing.get("hits"));
                    var receipt=(Map<?,?>)detail.get("executionR35");
                    assertEquals(single(db,"SELECT proof FROM r24_formula_execution WHERE policy=?",policy),receipt.get("proof"));
                    assertEquals(Boolean.TRUE,receipt.get("trainedAndUsed"));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void rehashedPairCannotClaimImprovement()throws Exception{fixture(8);}
    @Test public void afterGateBeforeTransaction()throws Exception{fixture(6);}
    @Test public void switchedFamilyInQueue()throws Exception{fixture(7);}
    @Test public void afterStateChange()throws Exception{fixture(0);}
    @Test public void rehashedHits()throws Exception{fixture(1);}
    @Test public void switchedConsumer()throws Exception{fixture(2);}
    @Test public void rejectedProposal()throws Exception{fixture(3);}
    @Test public void switchedPolicy()throws Exception{fixture(4);}
    @Test public void missingExecution()throws Exception{fixture(5);}
}
