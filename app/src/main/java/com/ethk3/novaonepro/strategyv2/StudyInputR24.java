package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** One claim cursor can belong to many distinct component runs at one draw.
 * Keep retry identity stable for the same parent plan and predecessor only. */
final class StudyInputR24 {
    private final String planKey,planJson,scope;
    private static final String CACHE="SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=?";
    private static final String CHECKPOINT="SELECT summary_json FROM r30r1_analysis_run WHERE run_id=? "+
            "AND status IN ('REPLAY_STUDY_PREPARED','REPLAY_STUDY_COMPLETE') UNION ALL "+CACHE+" LIMIT 1";

    StudyInputR24(String dataset,long revision,int generation,String planJson){
        this.planJson=planJson;
        planKey="COMPONENT_PLAN_R31:"+dataset;
        scope=hash("COMPONENT_INPUT_R24",dataset,revision,generation,StatsR27.sha256(planJson));
    }
    private static String hash(Object... parts){return StatsR27.sha256(JsonR27.write(Arrays.asList(parts)));}
    private static String digest(String raw){return raw==null?null:StatsR27.sha256(raw);}
    String plan(String before){return hash("PLAN",scope,digest(before));}
    String checkpoint(String key,String before,int from){return hash("SLICE",scope,key,digest(before),from);}
    String offers(List<String> offered){return hash("OFFERS",scope,offered);}
    String slice(String input,List<String> offered){return hash("CHECKPOINT",input,offers(offered));}
    static String attempt(String input,String attempt){return hash("COST",input,attempt);}

    String current(SQLiteDatabase db){
        try(Cursor c=db.rawQuery(CACHE,new String[]{ResearchStudyTaskR30R1.PANEL,planKey})){
            return c.moveToFirst()?c.getString(0):null;
        }
    }
    static String saved(SQLiteDatabase db,String key){
        try(Cursor c=db.rawQuery(CHECKPOINT,new String[]{key,ResearchStudyTaskR30R1.PANEL,key})){
            return c.moveToFirst()?c.getString(0):null;
        }
    }
    void requirePlan(SQLiteDatabase db,String expected){
        if(!Objects.equals(expected,current(db)))throw new ResearchStoreR30R1.StaleResearch();
    }
    void guard(ResearchWriteQueueR27.Batch b,String key,String expected){
        b.guardBefore(db->{
            requirePlan(db,planJson);
            if(key!=null&&!Objects.equals(expected,saved(db,key)))throw new ResearchStoreR30R1.StaleResearch();
            return 0;
        });
    }
    void stage(ResearchWriteQueueR27.Batch b,String before,long measured){
        b.guardBefore(db->{requirePlan(db,before);return 0;});
        b.add("INSERT OR REPLACE INTO r27_chart_cache VALUES(?,?,?,?)",
                ResearchStudyTaskR30R1.PANEL,planKey,planJson,measured);
    }
}
