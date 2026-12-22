package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static org.junit.Assert.*;

/** Synthetic permutations enter the same evaluator and atomic sink as an
 * admitted candidate. These records never enter the app database. */
public final class CurveSourceR24 {
    public final ReplayDatasetR27 data;
    public final SplitR27 split;
    public final PolicySpecR27 policy;
    public final ReplayEvaluatorR27.Trace trace;
    public final ReplayScoreR27 aggregate;
    private final StoreR27.EvolutionSink writer;
    public CurveSourceR24(SQLiteDatabase db,boolean score)throws Exception{
        this(db,score,1,.35);
    }
    public CurveSourceR24(SQLiteDatabase db,boolean score,int position,double rate)throws Exception{
        FormulaCatalogR24.install(db);
        data=ReplayDatasetR27.synthetic(4200,75112,new int[]{2451,2582,2790,2828});
        split=SplitR27.of(data,null);
        var source=SymbolicInductionR24.executable(op("add",op("zscore",leaf("slot_word",1,11)),
                op("zscore",leaf("slot_cycle",1,9))),position,3,42,"TEST_ONLY");
        policy=position==0?BoardProgramR24.policy(
                leaf(BoardPreferenceR24.OP,1,5,BoardPreferenceR24.code(2,1,5,3)),
                IdeaFamilyR27.meta("I04","GENERATE",3,42,"TEST_ONLY")):
                source.withSelector(position,PolicySpecR27.Rule.QUANTILE,0,rate,source.meta);
        writer=new StoreR27.EvolutionSink("TEST_ONLY","");
        try(var cache=new FeatureCacheR27(data);var context=new EvalContextR27(cache,split,null)){
            trace=FormulaExecutionR24.evaluate(context,policy).trace;
            aggregate=ReplayScoreR27.of(SplitR27.SELECT,trace,split.selectFrom,split.selectTo);
            assertTrue(aggregate.nAct>0);
            assertTrue(aggregate.skippedGap>0);
            writer.development(context,policy,3,trace);
            if(score)writer.score(policy.policyHash(),data.datasetHash,aggregate);
        }
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{policy.policyHash(),policy.fullJson(),policy.meta.idea,3,"",data.datasetHash,"RETIRED","R0",1,1});
        var plan=new EvolutionPublicationSqlR31.Plan(db,writer.batch.ops);
        plan.requireCurrentTriggers(db);
        assertEquals((score?4:3)+(position==0?1:0),plan.shapes.size());
        publish(db);
    }
    public void publish(SQLiteDatabase db)throws Exception{apply(db,writer.batch);}
    public void failInsideTransaction(SQLiteDatabase db)throws Exception{
        var b=new ResearchWriteQueueR27.Batch();
        b.ops.addAll(writer.batch.ops);
        b.add("UPDATE r24_formula_curve SET n=n+1");
        assertThrows(android.database.sqlite.SQLiteException.class,()->apply(db,b));
    }
}
