package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.CardLedgerR35;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardChain35Test.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;

/** Close the actual database and numerical context at every phase.
 * Exercise the ordinary gate and replay including rejection and rollback. */
public final class CardOwner35Test {
    private static final String CURSOR="SELECT snapshot FROM r27_evolution_cursor WHERE loop='"+RuntimeR27.LOOP+"'";
    static void install(SQLiteDatabase db,ReplayDatasetR27 d)throws Exception{
        PinColdR24AndroidTest.schema(db);
        db.beginTransaction();
        try{
            for(int t=0;t<d.size();t++)PinColdR24AndroidTest.insert(db,d.rowR31(t));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        long rev=SchemaR27.liveSourceRevision(db),now=System.currentTimeMillis();
        assertEquals(d.size(),rev);
        var batch=new ResearchWriteQueueR27.Batch();
        ResearchInputPinR30R1.append(batch,d,rev,now);
        ReplayKnowledgeStoreR31.appendR31(batch,d,rev,"NEW_INPUT_PINNED",now);
        batch.add("INSERT INTO r27_replay_dataset VALUES(?,?,?,?,?,?,?,?)",d.datasetHash,d.issues[0],
                d.issues[d.size()-1],d.size(),d.segments(),SplitR27.of(d,null).describe(),now,1);
        apply(db,batch,true);
        FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String s:RuntimeSchemaR26.DDL)if(s.startsWith("CREATE TABLE IF NOT EXISTS r26_session("))db.execSQL(s);
        db.execSQL("INSERT INTO r26_session VALUES(?,1,'test','RUNNING',1,1)",new Object[]{GrantR24AndroidTest.SESSION});
        GrantR24.install(db);
        com.ethk3.novaonepro.GenerationLedgerR35.ensure(db);
        CreationLoad35Test.finishSeed(db,d);
        CardLedgerR35.ensure(db);
    }
    static Map<?,?> generation(String state){
        var stats=(Map<?,?>)((Map<?,?>)JsonR27.parse(state)).get("genStats");
        return (Map<?,?>)((List<?>)stats.get(CardStudyR35.KEY)).get(0);
    }
    @Test public void threeRecordedStudiesTwoRestartsAndRealGateConsumption()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        var cfg=MechanismR24AndroidTest.config();
        cfg.minPerFamily=0;cfg.nullControl=false;
        var d=data(true);
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){install(db,d);}
            int routed=0,judged=0,trained=0;
            String receipt="",next="",draft=null;
            for(int i=0;i<22;i++){
                int phase=1+i%9;
                var sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                try(var db=SQLiteDatabase.openOrCreateDatabase(file,null);
                    var cache=new FeatureCacheR27(d);
                    var loop=i==0?new EvolutionLoopR27(cfg,cache,sink,System::currentTimeMillis):
                            EvolutionLoopR27.restore(value(db,CURSOR),cfg,cache,sink,System::currentTimeMillis)){
                    assertEquals(phase,loop.step);int gen=loop.generation;
                    loop.sourceCommit=BuildConfig.SOURCE_COMMIT_R26;
                    if(phase==2){
                        loop.stageObserverLearningR24(db);
                        loop.researchContext=ResearchContextR30R1.read(db,loop.context());
                    }
                    if(phase==3){loop.revalidateResearchAdmissions(db);loop.bindCatalogR24(db,sink.batch);}
                    loop.step();
                    if(phase==2)loop.stageResearchHypotheses(sink.batch,System.currentTimeMillis());
                    if(phase==3)loop.commitResearchAdmissions(sink.batch,System.currentTimeMillis());
                    if(phase==4)loop.commitActualTrainingR24(sink.batch,db);
                    if(phase==5)loop.registerResearchSurvivorsR24(sink.batch);
                    String state=loop.snapshot();
                    MechanismR24AndroidTest.cursor(sink.batch,loop,state);
                    var rows=sink.preparedRowsR24(db);
                    if(phase==2){
                        String prior=value(db,CURSOR);
                        apply(db,rows,false);
                        assertEquals(prior,value(db,CURSOR));
                        assertEquals(receipt,new CardPublicationR35.Tail(db).receipt);
                    }
                    apply(db,rows,true);
                    assertEquals(state,value(db,CURSOR));
                    if(phase==2){
                        var study=generation(state);
                        System.out.println("R35_OWNER_STUDY "+JsonR27.write(study));
                        assertEquals(receipt,study.get("previous"));
                        if(!next.isEmpty())assertEquals(next,study.get("read"));
                        receipt=(String)study.get("receipt");next=(String)study.get("next");
                        draft=(String)study.get("draft");
                        if(draft!=null)routed++;
                        assertEquals(receipt,new CardPublicationR35.Tail(db).receipt);
                    }
                    if(phase==3&&draft!=null){
                        String status=value(db,"SELECT state FROM r27_policy WHERE policy_hash='"+draft+"'");
                        System.out.println("R35_OWNER_GATE "+gen+" "+draft+" "+status);
                        assertNotNull(status);judged++;
                    }
                    if(phase==4&&draft!=null){
                        try(var c=db.rawQuery("SELECT "+FormulaExecutionR24.COLUMNS+" FROM "+FormulaExecutionR24.TABLE+
                                " WHERE policy=? AND generation=?",new String[]{draft,""+gen})){
                            if(c.moveToFirst()){
                                var proof=FormulaExecutionR24.Record.read(c);
                                var policy=PolicySpecR27.parse(value(db,"SELECT spec_json FROM r27_policy WHERE policy_hash='"+draft+"'"));
                                assertTrue(BoardProgramR24.root(policy));
                                assertEquals(draft,policy.policyHash());
                                assertTrue(proof.changed>0&&proof.acts>0&&proof.trained()&&proof.used());
                                try(var clean=new FeatureCacheR27(d);
                                    var ctx=new EvalContextR27(clean,SplitR27.of(d,null),null)){
                                    var replay=FormulaExecutionR24.evaluate(ctx,policy);
                                    var measured=FormulaExecutionR24.measure(ctx,policy,gen,replay.trace);
                                    assertEquals(proof.proof,measured.proof);trained++;
                                    System.out.println("R35_OWNER_FIT "+gen+" receipt="+measured.proof+" fit="+proof.fit
                                            +" updates="+proof.changed+" acts="+proof.acts+" hits="+proof.hits);
                                }
                            }
                        }
                    }
                    assertEquals("0",value(db,"SELECT count(*) FROM r27_certificate"));
                    System.out.println("R35_OWNER_PHASE "+gen+" "+phase);
                }
            }
            assertEquals(2,routed);assertEquals(routed,judged);assertTrue(trained>0);
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals("3",value(db,"SELECT count(*) FROM "+CardLedgerR35.EPOCH));
                assertEquals("48",value(db,"SELECT count(*) FROM "+CardLedgerR35.TRIAL));
                assertEquals("ok",value(db,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
