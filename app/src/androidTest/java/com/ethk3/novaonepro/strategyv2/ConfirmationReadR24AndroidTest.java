package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.strategyv2.FrozenConfirmationStoreR30.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ConfirmationReadR24AndroidTest {
    public static FrozenConfirmationR30.Task evaluate(SQLiteDatabase db){
        for(String ddl:DDL)db.execSQL(ddl);
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;
        ReplayDatasetR27 data=ReplayDatasetR27.synthetic(3000,4141,new int[0]);
        EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,new FeatureCacheR27(data),null,()->1L);
        try(EvalContextR27 ctx=loop.context()){
            loop.sourceCommit=com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26;
            PolicySpecR27 seed=NullPipelineSimulationR30.neutralSeed();
            loop.previousChampion=seed;loop.champion=seed.withSelector(2,seed.rule,seed.threshold,seed.rate,seed.meta);
            loop.i00Champion=seed;
            FrozenConfirmationR30.Task task=FrozenConfirmationR30.freeze(loop,1000);assertNotNull(task);
            FrozenConfirmationR30.Result result=FrozenConfirmationR30.evaluate(task,ctx,new HoldoutLedgerR27(),new FrozenConfirmationR30.Evidence(){
                public ReplayEvaluatorR27.Trace load(FrozenConfirmationR30.Task key,FrozenConfirmationR30.Policy p){return null;}
                public void save(FrozenConfirmationR30.Task key,FrozenConfirmationR30.Policy p,ReplayEvaluatorR27.Trace trace){
                    String text=encode(key,trace);
                    db.execSQL("INSERT INTO r30_confirm_trace VALUES(?,?,?,?,?,?,?,1111)",new Object[]{p.experimentId,p.policyHash,
                            key.datasetHash,key.block,p.temperature,text,StatsR27.sha256(text)});
                }
            });
            assertEquals("COMPLETED",result.report.get("status"));
            byte[] bytes=datasetBytes(data);
            db.execSQL("INSERT INTO r30_confirm_dataset VALUES(?,?,?,1000)",new Object[]{data.datasetHash,bytes,hexHash(bytes)});
            db.execSQL("INSERT INTO r30_frozen_confirm(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,"
                    +"state,result_json,verified,created_at,completed_at) VALUES(?,?,?,?,?,?,'DONE',?,?,1000,1300)",
                    new Object[]{task.key,task.champion.policyHash,data.datasetHash,task.block,task.generation,task.json(),
                    JsonR27.write(result.report),Boolean.TRUE.equals(result.report.get("verified"))?1:0});
            return task;
        }
    }
    static Map<String,Object> page(SQLiteDatabase db,String key){
        return new OriginalResearchR24.Reader(db,"R11",key,10).read(0);
    }
    @Test public void bothOriginalTracesReachTheLastPageAndWrongIdentityIsBlocked(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            FrozenConfirmationR30.Task t=evaluate(db);
            long start=ExactGraphR24AndroidTest.count(db);db.execSQL("PRAGMA query_only=ON");
            Map<String,Object> frame=page(db,t.key);
            Map<?,?> row=(Map<?,?>)((List<?>)frame.get("points")).get(0);
            assertEquals("BOUND_PAIR_OPEN_TASK_TO_RECOMPUTE",row.get("originalScope"));
            OriginalResearchR24.Reader pair=new OriginalResearchR24.Reader(db,"R11","task/"+t.key,10);
            Map<String,Object> first=pair.read(0);
            int n=t.to-t.from;
            assertEquals((long)n,first.get("totalRows"));assertEquals("HISTORICAL_CONFIRM_ONLY",first.get("scope"));
            assertEquals(n,(Integer)first.get("ties")+(Integer)first.get("positive")+(Integer)first.get("negative"));
            assertTrue((Integer)first.get("negative")>0);assertTrue((Integer)first.get("bothAbstained")>0);
            assertEquals(row.get("value"),((Map<?,?>)first.get("recomputed")).get("meanDifference"));
            assertEquals(row.get("lower"),((Map<?,?>)first.get("recomputed")).get("lowerBound"));
            Map<String,Object> last=pair.read((Long)first.get("pageCount")-1);
            assertEquals(false,last.get("moreOriginals"));
            assertEquals((n-1)%10+1,((List<?>)last.get("points")).size());
            assertEquals("EMPTY",page(db,"absent").get("status"));
            assertEquals(start,ExactGraphR24AndroidTest.count(db));db.execSQL("PRAGMA query_only=OFF");
            db.execSQL("UPDATE r30_confirm_trace SET trace_json='{}' WHERE experiment_id=?",new Object[]{t.previous.experimentId});
            assertThrows(IllegalArgumentException.class,()->page(db,"task/"+t.key));
            db.execSQL("DELETE FROM r30_confirm_trace");
            Map<?,?> invalid=(Map<?,?>)((List<?>)page(db,t.key).get("points")).get(0);
            assertEquals("UNVERIFIED_ORIGINAL_LINK",invalid.get("pairStatus"));assertNull(invalid.get("value"));
        }
    }
}
