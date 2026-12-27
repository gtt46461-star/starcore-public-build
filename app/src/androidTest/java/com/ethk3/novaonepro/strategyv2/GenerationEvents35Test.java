package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.GenerationLedgerR35;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.RuntimeR27.LOOP;

public final class GenerationEvents35Test {
    private static final String CURSOR="SELECT snapshot FROM r27_evolution_cursor WHERE loop='"+LOOP+"'";
    private static final String COUNT="SELECT count(*) FROM r35_generation_event";
    private static void setupLedger(File file){
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            LineageLedgerR24AndroidTest.setup(db);GenerationLedgerR35.ensure(db);
        }
    }
    private static String query(int generation){
        return COUNT+" WHERE generation="+generation;
    }
    private static void add(EvolutionLoopR27 loop,PolicySpecR27 spec,String island){
        var m=new EvolutionLoopR27.Member();
        m.spec=spec;m.island=island;m.tau=loop.context().temperature(spec);
        loop.refreshKept(m);m.sig=new int[]{1,2,3};loop.population.add(m);
    }
    private static void run(File file,int n,int gen,boolean request,boolean fresh)throws Exception{
        var d=ReplayDatasetR27.synthetic(n,411,null);
        var config=new EvolutionLoopR27.Config();
        config.ablateEvery=1;config.migrateEvery=1;config.nullControl=false;
        String committed=null;
        for(int phase=7;phase<=9;phase++){
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);var cache=new FeatureCacheR27(d)){
                GenerationLedgerR35.ensure(db);
                if(phase>7){
                    committed=value(db,CURSOR);
                    String text=GenerationEventsR35.summary(db,d.datasetHash,gen,null);
                    assertTrue(text,text.contains("代末待执行"));
                    assertTrue(text,text.contains("岛间相似度 1.0"));
                    assertTrue(text,text.contains("开发领先变更"));
                }
                var sink=new StoreR27.EvolutionSink(LOOP,"");
                try(var loop=phase==7?new EvolutionLoopR27(config,cache,sink,System::currentTimeMillis):
                          EvolutionLoopR27.restore(committed,config,cache,sink,System::currentTimeMillis)){
                    if(phase==7){
                        loop.generation=gen;
                        add(loop,signal(2),"I02");add(loop,child("sub"),"I01");
                        loop.champion=loop.population.get(0).spec;loop.championTau=loop.population.get(0).tau;
                        loop.step();
                        loop.previousChampion=loop.champion;loop.previousTau=loop.championTau;
                        loop.champion=loop.population.get(1).spec;loop.championTau=loop.population.get(1).tau;
                        // Directly exercise the preselected comparison route. No authority or certificates are issued.
                        loop.stepHoldout();loop.step=7;
                    }
                    assertEquals(request,loop.pendingConfirmation!=null);assertEquals(phase,loop.step);
                    loop.step();
                    var batch=sink.batch;
                    if(phase==8&&request)FrozenConfirmationStoreR30.freeze(batch,loop.pendingConfirmation,d);
                    loop.stageEventsR35(batch,db,gen,phase,null,null);
                    String snapshot=loop.snapshot();
                    batch.add("INSERT OR REPLACE INTO r27_evolution_cursor(loop,generation,step,dataset_hash,rng_state,snapshot,updated_at) "
                            +"VALUES(?,?,?,?,?,?,?)",LOOP,loop.generation,loop.step,d.datasetHash,loop.rng.state,snapshot,1234L);
                    apply(db,batch,false);
                    assertEquals(Integer.toString(phase-7),value(db,query(gen)));
                    if(phase>7)assertEquals(committed,value(db,CURSOR));
                    if(phase==8&&request&&fresh)assertEquals("0",value(db,"SELECT count(*) FROM r30_frozen_confirm WHERE generation="+gen));
                    apply(db,batch,true);
                    assertEquals(snapshot,value(db,CURSOR));
                    assertEquals(Integer.toString(phase-6),value(db,query(gen)));
                    if(phase==9){
                        apply(db,batch,true);
                        assertEquals("3",value(db,query(gen)));
                    }
                }
            }
        }
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            String text=GenerationEventsR35.summary(db,d.datasetHash,gen,null);
            assertTrue(text,text.contains(request?fresh?"已落库":"保留原任务":"无请求"));
            assertTrue(text,text.contains("代末迁移 2"));
            int cuts=0;
            for(var node:PolicyAstR27.nodes(child("sub").ast))if(node.kids.length>=2)cuts+=2;
            assertEquals(6,cuts);
            assertTrue(text,text.contains("有效消融 "+cuts+"/"+cuts));
            assertEquals(Integer.toString(cuts),value(db,"SELECT count(*) FROM r27_ablation WHERE generation="+gen+
                    " AND delta_u IS NOT NULL AND delta_logloss IS NOT NULL"));
            assertEquals("1",value(db,"SELECT step FROM r27_evolution_cursor"));
            assertTrue(value(db,CURSOR).contains("generationHeadR35"));
            System.out.println("GENERATION_REOPEN G"+gen+" "+text);
        }
    }
    @Test public void recoverAfterRecordAndBeforeAndAfterClosure()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            setupLedger(file);
            run(file,1400,3,false,false);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("0",value(db,"SELECT count(*) FROM r27_lineage WHERE operator='SUCCESSION'"));
                assertEquals("0",value(db,"SELECT count(*) FROM r30_frozen_confirm"));
                try{db.execSQL("DELETE FROM r35_generation_event");fail("erased generation");}
                catch(android.database.sqlite.SQLiteException expected){assertEquals("3",value(db,COUNT));}
                assertTrue(GenerationWindowR24.page(db,false,"G3",0,null,null).body.contains("代末迁移 2"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void oneRelationshipTwoPacketsAndOneRepeatedRequest()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            setupLedger(file);
            run(file,3000,1,true,true);
            run(file,3000,2,true,false);
            run(file,3900,3,true,true);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("1",value(db,"SELECT count(*) FROM r27_lineage WHERE operator='SUCCESSION'"));
                assertEquals("2",value(db,"SELECT count(DISTINCT block_id) FROM r30_frozen_confirm"));
                assertEquals("2",value(db,"SELECT count(DISTINCT task_key) FROM r35_generation_event WHERE kind='PACKET_COMMITTED'"));
                assertEquals("1",value(db,COUNT+" WHERE kind='PRIOR_PACKET_RETAINED'"));
                assertEquals("9",value(db,COUNT));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void stagedCommitReopensTheSameEventFromItsCursor()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        var claim=new RuntimeCoordinatorR26.Claim("r27-evolution","writer",9,0);
        RuntimeCoordinatorR26.bindBackgroundClaim(claim);
        var d=ReplayDatasetR27.synthetic(3000,122,null);
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                Publication35Test.provision(db);
                for(String ddl:SchemaR27.DDL)db.execSQL(ddl);
                for(String ddl:FrozenConfirmationStoreR30.DDL)db.execSQL(ddl);
                for(String ddl:ImprovementStoreR31.DDL)db.execSQL(ddl);
                GenerationLedgerR35.ensure(db);
            }
            for(int phase=7;phase<=9;phase++){
                try(SQLiteDatabase writer=SQLiteDatabase.openOrCreateDatabase(file,null);
                    SQLiteDatabase read=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                    var cache=new FeatureCacheR27(d)){
                    var expected=EvolutionPublicationStoreR31.CursorState.capture(read,LOOP);
                    var sink=new StoreR27.EvolutionSink(LOOP,"");
                    try(var loop=phase==7?new EvolutionLoopR27(cfg,cache,sink,System::currentTimeMillis)
                            :EvolutionLoopR27.restore(EvolutionPublicationStoreR31.resolveSnapshot(read,expected.snapshot),
                                    cfg,cache,sink,System::currentTimeMillis)){
                        if(phase==7){
                            loop.generation=1;loop.champion=signal(2);loop.step();
                            loop.previousChampion=loop.champion;loop.champion=child("sub");
                            loop.stepHoldout();loop.step=7;
                        }
                        assertEquals(phase,loop.step);
                        loop.step();
                        var batch=sink.batch;
                        if(phase==8)FrozenConfirmationStoreR30.freeze(batch,loop.pendingConfirmation,d);
                        loop.stageEventsR35(batch,read,1,phase,null,null);
                        String snapshot=loop.snapshot();
                        batch.add("INSERT OR REPLACE INTO r27_evolution_cursor(loop,generation,step,dataset_hash,rng_state,snapshot,updated_at) "
                                +"VALUES(?,?,?,?,?,?,?)",LOOP,loop.generation,loop.step,d.datasetHash,loop.rng.state,snapshot,1234L);
                        try(var prepared=EvolutionPublicationStoreR31.prepare(read,LOOP,claim,"source",expected,batch,0)){
                            assertTrue(prepared.callbackWriteUpperBound>=1);
                            for(var page:prepared.stagingBatches())Publication35Test.execute(writer,page,true);
                            prepared.verifyPrepared(read);
                            var publish=prepared.publicationBatch();
                            Publication35Test.execute(writer,publish,false);
                            assertEquals(Integer.toString(phase-7),value(read,COUNT));
                            assertEquals(expected.snapshot,EvolutionPublicationStoreR31.CursorState.capture(read,LOOP).snapshot);
                            if(phase==8){
                                assertEquals("0",value(read,"SELECT count(*) FROM r30_frozen_confirm"));
                                assertEquals("0",value(read,"SELECT count(*) FROM r27_lineage"));
                            }
                            Publication35Test.execute(writer,publish,true);
                            assertEquals(Integer.toString(phase-6),value(read,COUNT));
                            assertEquals(snapshot,EvolutionPublicationStoreR31.resolveSnapshot(read,value(read,CURSOR)));
                            assertThrows(RuntimeException.class,()->Publication35Test.execute(writer,publish,true));
                            assertEquals(Integer.toString(phase-6),value(read,COUNT));
                        }
                    }
                }
            }
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals("1",value(db,"SELECT count(*) FROM r30_frozen_confirm"));
                assertEquals("1",value(db,"SELECT count(*) FROM r27_lineage"));
                assertEquals("3",value(db,"SELECT count(*) FROM r31_evolution_publication WHERE state='COMPLETE'"));
                assertTrue(GenerationEventsR35.summary(db,d.datasetHash,1,null).contains("代末迁移 0"));
            }
        }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();SQLiteDatabase.deleteDatabase(file);}
    }
}
