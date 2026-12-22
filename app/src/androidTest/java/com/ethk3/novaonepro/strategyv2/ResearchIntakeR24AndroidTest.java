package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.*;

@RunWith(AndroidJUnit4.class)
public class ResearchIntakeR24AndroidTest {
    static String owner(SQLiteDatabase db,PolicySpecR27.Rule rule,Node n){
        var s=new PolicySpecR27(n,1,rule,rule==PolicySpecR27.Rule.MARGIN?.04:0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I05","GENERATE",1,82,"synthetic source"));
        assertTrue(PolicyContractR30.violations(s).toString(),PolicyContractR30.violations(s).isEmpty());
        String id=RuntimeR27.observerId(s.policyHash());
        db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,"
                        +"promoted_at,updated_at,base_policy) VALUES(?,?,1,?,0,?,'EXPLORATION_H_SELECT_G1',1,1,?)",
                new Object[]{id,s.fullJson(),new byte[80],RuntimeR27.OBSERVE,s.policyHash()});
        return id;
    }
    private static void seed(SQLiteDatabase db,String id,ReplayDatasetR27 d,int t,int act){
        // Inject a forecast with a stable, observable error at a known
        // relative slot. Its construction never looks at the current label.
        int anchor=0;
        while(d.draws[t-2][anchor]!=d.draws[t-1][3])anchor++;
        int bad=d.draws[t-2][(anchor+5)%10]-1;
        double[] p=new double[K];Arrays.fill(p,.02);p[bad]=.82;
        int[] order=new int[K];ReplayEvaluatorR27.top3(p,order);
        int[] top={order[0]+1,order[1]+1,order[2]+1};Arrays.sort(top);
        int hit=Arrays.binarySearch(top,d.draws[t][0])>=0?1:0;
        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,?,?)",
                new Object[]{id,d.ordinals[t],d.issues[t],1,ProbabilityOriginalR24.encode(p),
                        top[0],top[1],top[2],act,d.openTimeR31[t]-6000,d.openTimeR31[t],hit,d.knownAtR31[t]+1});
    }
    @Test public void acrossFamiliesOneVotePerDrawAndOneConsumptionPerPosition()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        ReplayDatasetR27 d=ObserverResidualR24AndroidTest.stream();
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            int stop=upper(c),n=100;assertTrue(stop>n+2);
            String[] ids=new String[4];
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                db.execSQL(LiveShadowsR27.PIT_DDL_R30);
                ids[0]=owner(db,PolicySpecR27.Rule.SCORE_QUANTILE,op(TrajectoryTreeR24.OFFSET,leaf("slot_word",4,25)));
                ids[1]=owner(db,PolicySpecR27.Rule.MARGIN,op("zscore",leaf("trans1")));
                ids[2]=owner(db,PolicySpecR27.Rule.QUANTILE,op(TrajectoryTreeR24.ENCOUNTER,leaf("slot_word",7,25)));
                ids[3]=owner(db,PolicySpecR27.Rule.ALWAYS,leaf("trans1"));
                db.execSQL("UPDATE r27_live_shadow SET reason='INITIAL_H_SELECT_G0' WHERE policy_hash=?",new Object[]{ids[1]});
                for(int i=0;i<n;i++){
                    int t=stop-n+i;
                    seed(db,ids[i%4],d,t,i%4==2?0:1);
                    if(i%8==0)seed(db,ids[3],d,t,1);
                }
                seed(db,ids[2],d,stop,1);seed(db,ids[2],d,c.split.selectFrom,1);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var intake=new ResearchIntakeR24(db);
                var original=intake.collect(c,1,0,null);
                assertNotNull(original);var m=object(original);
                assertEquals(n,number(m.get("n")));assertEquals(75,number(m.get("actions")));
                assertEquals(4,((List<?>)m.get("rules")).size());assertTrue(((List<?>)m.get("families")).size()>=3);
                assertEquals(4,((List<?>)m.get("sources")).size());assertEquals(false,m.get("formal"));
                assertTrue(inspect(original,c,1,0,null)>0);
                ResearchWriteQueueR27.Batch valid=new ResearchWriteQueueR27.Batch();
                intake.guard(valid);apply(db,valid);
                var b=new CreationBudgetR31(42,1L<<40,1L<<32);
                Map<String,Object> stats=new LinkedHashMap<>();
                var child=TrajectoryStudyR24.propose(c,1,6,b,stats,intake);
                assertNotNull(String.valueOf(stats.get(TrajectoryStudyR24.KEY)),child);
                assertTrue(TrajectoryStudyR24.admitted(stats,child,c,1,6,b));
                assertEquals(hash(original),object(stats.get(TrajectoryStudyR24.KEY)).get(KEY));
                consume(stats,c,1);
                var cursor=JsonR27.parse(JsonR27.write(stats.get(MEMORY)));
                assertEquals(d.ordinals[stop-1],clock(cursor)[0]);
                for(int i=1;i<K;i++)assertEquals(-1,clock(cursor)[i]);
                assertNull(new ResearchIntakeR24(db).collect(c,11,0,cursor));
                assertThrows(IllegalStateException.class,()->inspect(original,c,1,0,cursor));
                db.execSQL("INSERT INTO r27_eprocess VALUES(?,1,.01,0,0,0,0,0,0,0,-1,'PENDING',.15,1)",new Object[]{ids[2]});
                assertThrows(ResearchStoreR30R1.StaleResearch.class,()->apply(db,valid));
                assertEquals(n-25,number(object(new ResearchIntakeR24(db).collect(c,1,0,null)).get("n")));
                db.execSQL("DELETE FROM r27_eprocess");apply(db,valid);
                db.execSQL("UPDATE r27_live_frozen SET hit=1-hit WHERE target_ordinal=?",new Object[]{d.ordinals[stop-1]});
                assertNull(new ResearchIntakeR24(db).collect(c,1,0,null));
                assertThrows(ResearchStoreR30R1.StaleResearch.class,()->apply(db,valid));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
