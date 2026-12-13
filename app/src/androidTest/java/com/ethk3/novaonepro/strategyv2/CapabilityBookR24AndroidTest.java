package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class CapabilityBookR24AndroidTest {
    @Test public void realCountersUseTheOriginalTablesAndRejectOtherBuilds(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_policy(policy_hash TEXT PRIMARY KEY,idea_family TEXT)");
            db.execSQL("CREATE TABLE r27_replay_score(policy_hash TEXT)");
            db.execSQL("CREATE TABLE r27_live_frozen(policy_hash TEXT)");
            db.execSQL("INSERT INTO r27_policy VALUES('p','I01'),('q','I02')");
            db.execSQL("INSERT INTO r27_replay_score VALUES('p'),('p'),('not-born')");
            db.execSQL("INSERT INTO r27_live_frozen VALUES('q')");
            db.execSQL("CREATE TABLE r31_atomnet_publication(model_hash TEXT,status TEXT)");
            db.execSQL("INSERT INTO r31_atomnet_publication VALUES('x','PUBLISHED'),('y','PUBLISHED'),('z','STAGED')");
            db.execSQL("CREATE TABLE r30_atomnet_forecast(model_hash TEXT)");
            db.execSQL("INSERT INTO r30_atomnet_forecast VALUES('x'),('x'),('z')");
            db.execSQL("CREATE TABLE r30r1_analysis_run(run_id TEXT PRIMARY KEY,contract_hash TEXT,source_commit TEXT,status TEXT,policy_hash TEXT)");
            db.execSQL("CREATE TABLE r30r1_research_measure(run_id TEXT,kind TEXT,parent_hash TEXT,block_id TEXT,measure_key TEXT)");
            db.execSQL("CREATE TABLE research_matrix_snapshot_r930(matrix_hash TEXT PRIMARY KEY,input_hash TEXT,kind TEXT,graph_hash TEXT,snapshot_hash TEXT,input_stage TEXT)");
            String key=StatsR27.sha256("matrix");
            db.execSQL("INSERT INTO research_matrix_snapshot_r930 VALUES(?,?,'FEEDBACK','p',?,'TYPED_RESEARCH')",
                    new Object[]{key,StatsR27.sha256("input"),key});
            db.execSQL("INSERT INTO r30r1_analysis_run VALUES('a',?,?,'COMMITTED','p'),('b',?,'old','COMMITTED','p')",
                    new Object[]{key,BuildConfig.SOURCE_COMMIT_R26,key});
            for(String run:new String[]{"a","b"})db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,'MATRIX_FEEDBACK','p','TYPED_MATRIX_ORIGINAL_SOURCE','MATRIX:FEEDBACK')",new Object[]{run});
            String text=CapabilityBookR24.read(db,new CancellationSignal());
            assertTrue(text,text.contains("I01　策略 1 · 回放评分 2 · 预测冻结 0"));
            assertTrue(text.contains("I02　策略 1 · 回放评分 0 · 预测冻结 1"));
            assertTrue(text.contains("发布模型 2 · 用于预测的已发布模型 1"));
            assertTrue(text.contains("MATRIX:R930:FEEDBACK　输入摘要 1 · 提交运行 1 · 各版本留存 1 · 子代采用 缺证"));
            assertTrue(text.contains("F23　候选 缺证"));
            db.execSQL("UPDATE r30r1_research_measure SET parent_hash='bad'");
            db.execSQL("DROP TABLE r27_live_frozen");
            text=CapabilityBookR24.read(db,new CancellationSignal());
            assertTrue(text.contains("I02　策略 1 · 回放评分 0 · 预测冻结 缺证"));
            assertTrue(text.contains("MATRIX:R930:FEEDBACK　输入摘要 0 · 提交运行 0 · 各版本留存 1"));
            assertFalse(db.inTransaction());
            CancellationSignal closed=new CancellationSignal();closed.cancel();
            assertThrows(android.os.OperationCanceledException.class,()->CapabilityBookR24.read(db,closed));
        }
    }
}
