package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GenerationEvidenceR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class CohortWindowR24AndroidTest {
    @Test public void inventoryNeverBackfillsOrErasesBirthSurvival() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            List<EvolutionLoopR27.Pending> pending=new ArrayList<>();
            List<String> ids=new ArrayList<>();
            List<Map<String,Object>> probes=new ArrayList<>();
            SuccessiveHalvingR27.Result kept=new SuccessiveHalvingR27.Result();
            for(int i=0;i<3;i++){
                EvolutionLoopR27.Pending p=new EvolutionLoopR27.Pending();
                p.spec=new PolicySpecR27(PolicyAstR27.leaf("trans1"),1,PolicySpecR27.Rule.MARGIN,
                    .1+.01*i,0,1,false,0,0,IdeaFamilyR27.meta("I09","TEST",1,0,"controlled cohort"));
                p.state=i==2?"DEFERRED_CREATION_BUDGET":"BORN";pending.add(p);
                Map<String,Object> probe=map("policy",p.spec.policyHash(),"generatorR24","I09");
                new FormulaMechanismR24(p.spec).describe(probe);
                ids.add(p.spec.policyHash());probes.add(probe);
                db.execSQL("INSERT INTO r27_policy VALUES(?,?,'I09',1,'t','data',?,'reason',0,0)",
                        new Object[]{p.spec.policyHash(),p.spec.draftJsonR24(),i==0?"RETIRED":"ACTIVE"});
                SuccessiveHalvingR27.Candidate c=new SuccessiveHalvingR27.Candidate(p.spec,null,1);
                if(i==0)kept.survivors.add(c);
                if(i==1){c.retiredRound="R0";c.retiredReason="BELOW_HALF_BY_PAIRED_U";kept.retired.add(c);}
            }
            String build=BuildConfig.SOURCE_COMMIT_R26;
            Map<String,Object> stats=map("generation",1,"birthBuildR24",build,"birthPolicyHashes",ids,
                    "formulaBirthProbe",probes,"datasetHash","data","publishedBirths",3,"creationDeferred",1,
                    "developmentReplayCompleted",2,"survivors",1,"funnel",Arrays.asList(2,1,1,1));
            BirthCohortR24.record(stats,build,1,640,pending,kept);
            generation(db,1,RuntimeR27.LOOP,"data",ids.get(0));
            db.execSQL("UPDATE r27_generation SET detail_json=?,survivors=1",new Object[]{JsonR27.write(stats)});
            GenerationWindowR24.Page read=CohortWindowR24.page(db,false,"I09",0,null,null);
            assertTrue(read.body,read.body.contains("出生 3 · 已回放 2 · 开发存活 1 · 存活率 50.00% · 回放成本 1280"));
            assertTrue(read.body.contains("预算延期"));assertTrue(read.body.contains("缺独立配对下界 3"));
            assertTrue(JsonR27.write(ChartFactsR24.funnel(db)).contains("BELOW_HALF_BY_PAIRED_U"));
            db.execSQL("UPDATE r27_policy SET state='RETIRED'");
            assertEquals(read.body,CohortWindowR24.page(db,false,"I09",0,read.anchor,null).body);
            db.execSQL("UPDATE r27_policy SET spec_json=(SELECT spec_json FROM r27_policy WHERE policy_hash=?) WHERE policy_hash=?",
                    new Object[]{ids.get(1),ids.get(0)});
            String bad=CohortWindowR24.page(db,false,"G1",0,null,null).body;
            assertTrue(bad,bad.contains("未能核对原件 1"));assertFalse(bad.contains("存活率 50"));
            db.execSQL("UPDATE r27_generation SET survivors=0");
            assertTrue(CohortWindowR24.page(db,false,"",0,null,null).body.contains("未找到可复核"));
        }
    }
}
