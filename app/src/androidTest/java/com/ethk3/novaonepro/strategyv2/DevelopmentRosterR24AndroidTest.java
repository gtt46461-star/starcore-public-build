package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.AssetProgressR24;
import org.junit.Test;
import org.junit.runner.RunWith;

import static com.ethk3.novaonepro.AssetProgressR24.Stage.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DevelopmentRosterR24AndroidTest {
    private static SQLiteDatabase setup(){
        SQLiteDatabase db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE r27_policy(policy_hash TEXT PRIMARY KEY,spec_json,state,state_reason,dataset_hash,birth_generation)");
        FormulaCatalogR24.install(db);
        return db;
    }
    static PolicySpecR27 spec(double temperature){
        return new PolicySpecR27(PolicyAstR27.op("add",PolicyAstR27.leaf("trans1"),PolicyAstR27.op("zscore",
                PolicyAstR27.leaf("family",12))),3,PolicySpecR27.Rule.QUANTILE,0,.2,temperature,true,.02,.01,null);
    }
    static AssetProgressR24 progress(SQLiteDatabase db){
        var out=new AssetProgressR24();
        new DevelopmentRosterR24(out,db,null).read(System.currentTimeMillis());return out;
    }
    static FormulaExecutionR24.Record put(SQLiteDatabase db,EvalContextR27 ctx,double temperature,boolean run){
        var p=spec(temperature);
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,'RETIRED','R1',?,7)",
                new Object[]{p.policyHash(),p.fullJson(),ctx.data.datasetHash});
        var sink=new StoreR27.EvolutionSink("TEST_ONLY","");
        sink.catalog(new FormulaCatalogR24.Entry(p,new FormulaMechanismR24(p),ctx.data.datasetHash,new int[]{234,2234}));
        FormulaExecutionR24.Record row=null;
        if(run){
            var tr=FormulaExecutionR24.evaluate(ctx,p).trace;
            sink.development(ctx,p,7,tr);
            row=FormulaExecutionR24.measure(ctx,p,7,tr);
        }
        db.beginTransaction();
        try{
            for(var op:sink.batch.ops)db.execSQL(op.sql,op.args);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return row;
    }
    @Test public void identicalShapeAndBehaviorDoNotMintAnotherFamilyEvenWhenBothAreEvaluated(){
        var d=ReplayDatasetR27.synthetic(2600,40420,null);
        try(var db=setup();var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            put(db,ctx,1,true);put(db,ctx,1.2,true);put(db,ctx,1.4,false);
            var out=progress(db);
            assertEquals(1,out.stage(structure).count());assertEquals(3,out.stage(structure).actors());
            assertEquals(1,out.stage(behavior).count());assertEquals(2,out.stage(trained).count());
            assertEquals(2,out.stage(used).count());assertEquals(0,out.stage(independent).count());
            assertEquals(1,out.only(behavior,trained).size());assertEquals(0,out.only(trained,used).size());
            assertEquals(out.report(),progress(db).report());
            db.execSQL("UPDATE r27_policy SET dataset_hash='swapped'");
            assertEquals(0,progress(db).stage(trained).count());
            db.execSQL("UPDATE r24_formula_catalog SET proof='rebound'");
            assertThrows(IllegalStateException.class,()->progress(db));
        }
    }
    @Test public void originalExecutionSurvivesAnExactRetryAndBlocksAChangedReplay(){
        var d=ReplayDatasetR27.synthetic(2600,96220,null);
        try(var db=setup();var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var r=put(db,ctx,1,true);
            String before=progress(db).stage(trained).digest();
            db.execSQL("INSERT OR IGNORE INTO r24_formula_execution SELECT * FROM r24_formula_execution");
            assertThrows(RuntimeException.class,()->db.execSQL("UPDATE r24_formula_execution SET fit_n=99"));
            var b=new ResearchWriteQueueR27.Batch();r.append(b);
            var op=b.ops.get(0);
            op.args[15]="different";
            assertThrows(RuntimeException.class,()->db.execSQL(op.sql,op.args));
            assertEquals(before,progress(db).stage(trained).digest());
            db.execSQL("DELETE FROM r24_formula_execution");
            assertThrows(IllegalStateException.class,()->{db.execSQL(op.sql,op.args);progress(db);});
        }
    }
}
