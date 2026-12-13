package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static org.junit.Assert.*;

/** Use the actual builders and the exact write statements, only on a private fixture. */
public final class ChartPublicationFixtureR24 {
    public static final String ISSUE="202611270001";
    public static void submit(SQLiteDatabase db,String id,Map<String,Object> frame){
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        ChartPagesR24.add(batch,id,frame,ISSUE,System.currentTimeMillis());
        db.beginTransaction();
        try{
            for(ResearchWriteQueueR27.Op op:batch.ops)db.execSQL(op.sql,op.args);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public static void build(SQLiteDatabase db,String id){
        Map<String,Object> m;
        switch(id){
            case "p06_idea_survival":m=ChartCacheR27.ideaSurvival(db);break;
            case "p10_train_holdout_loss":m=ChartCacheR27.trainHoldout(db);break;
            case "p05_lineage":m=ChartCacheR27.lineage(db);break;
            case "p08_bss":m=ChartCacheR27.bss(db);break;
            case "p09_rolling200":m=ChartCacheR27.rolling(db);break;
            case "p04_seven_counters":m=ChartCacheR27.sevenCounters(db);break;
            case "p07_funnel":m=ChartCacheR27.funnel(db);break;
            case "p12_mainline_weight":m=ChartCacheR27.mainline(db);break;
            case "p13_runtime_health":m=ChartCacheR27.health(db,null);break;
            case "p01_three_scores":m=ChartCacheR27.threeScores(db);break;
            default:throw new AssertionError(id);
        }
        submit(db,id,m);
    }
    public static void fixture(SQLiteDatabase db){
        db.execSQL("CREATE TABLE draws(issue,dirty)");
        db.execSQL("INSERT INTO draws VALUES('"+ISSUE+"',0)");
        db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
        db.execSQL("CREATE TABLE r27_policy(policy_hash TEXT,idea_family TEXT,state TEXT,spec_json,state_reason)");
        db.execSQL("CREATE TABLE r27_lineage(child_hash,parent_hash,role,operator,generation,created_at)");
        db.execSQL("CREATE TABLE r27_live_shadow(base_policy,policy_hash,status)");
        db.execSQL("CREATE TABLE r27_live_frozen(policy_hash,status,act,hit)");
        db.execSQL("CREATE TABLE r27_replay_score(policy_hash,split,hits,n_act)");
        db.execSQL("CREATE TABLE r27_brier_pair(target_issue TEXT,source,model,p_model REAL,p_base REAL,hit INTEGER,d REAL,recorded_at)");
        db.execSQL("CREATE TABLE r27_atomnet_epoch(run_id TEXT,epoch INTEGER,split TEXT,logloss REAL,recorded_at INTEGER)");
    }
}
