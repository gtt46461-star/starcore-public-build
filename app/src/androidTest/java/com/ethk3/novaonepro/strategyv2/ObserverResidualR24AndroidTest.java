package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.InductionLedgerR24AndroidTest.asMap;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.*;

@RunWith(AndroidJUnit4.class)
public class ObserverResidualR24AndroidTest {
    static ReplayDatasetR27 stream(){
        List<ReplayDatasetR27.Row> list=new ArrayList<>();
        StatsR27.SplitMix rng=new StatsR27.SplitMix(621634L);
        for(int t=0;t<1200;t++){
            long open=1700000000000L+60000L*t;
            list.add(new ReplayDatasetR27.Row(String.format(Locale.ROOT,"20200101%04d",t+1),t+1,
                    ReplayDatasetR27.randomPermutation(rng),open,open+1,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(list);
    }
    static void seed(SQLiteDatabase db,ReplayDatasetR27 d,String id,int t,long settle,boolean invalid){
        // Artificial negative examples. A held-out conflicting row must
        // not be visible to this development-only consumer.
        int y=d.draws[t][0];
        int[] selected=new int[]{y%10,(y+1)%10,(y+2)%10};
        Arrays.sort(selected);double[] p=new double[10];
        Arrays.fill(p,.1/7);
        for(int j:selected)p[j]=.30;
        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,1,'FROZEN',?,?,?,?)",
                new Object[]{id,d.ordinals[t],d.issues[t],1,StoreR27.pack(p),
                        selected[0]+1,selected[1]+1,selected[2]+1,d.openTimeR31[t]-6000,d.openTimeR31[t],invalid?1:0,settle});
    }
    @Test public void onlyMatureVerifiedObservationRowsCanChangeAnotherSearch()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();ReplayDatasetR27 d=stream();
        PolicySpecR27 p=calibrated(executable(PolicyAstR27.op("zscore",PolicyAstR27.leaf("gap",1)),
                1,0,0,"negative research control"),1,.08);
        String key=p.policyHash(),id=RuntimeR27.observerId(key);
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            int[] window=sample(c);
            int end=window[window.length*2/3-1];
            long deadline=d.openTimeR31[end+1]-5000;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,"
                                +"promoted_at,updated_at,base_policy) VALUES(?,?,1,?,0,?,'EXPLORATION_H_SELECT_G1',1,1,?)",
                        new Object[]{id,p.fullJson(),StoreR27.pack(new double[10]),RuntimeR27.OBSERVE,key});
                db.execSQL("UPDATE r27_live_shadow SET reason='INITIAL_H_SELECT_G0'");
                for(int i=end-47;i<=end;i++)seed(db,d,id,i,d.knownAtR31[i]+2,false);
                seed(db,d,id,end-48,deadline,true);
                seed(db,d,id,end+1,d.knownAtR31[end+1]+2,true);
                seed(db,d,id,c.split.selectFrom,d.knownAtR31[c.split.selectFrom]+2,true);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                ObserverResidualR24 observed=ObserverResidualR24.read(db,c,key,1,null);
                assertEquals(observed.audit.toString(),"INVESTIGATE_MISSES",observed.audit.get("state"));
                assertEquals(48,observed.audit.get("misses"));assertNotNull(observed.problem());
                assertTrue(observed.recoveryLag(0)>0);
                assertEquals("ALREADY_READ",ObserverResidualR24.read(db,c,key,1,observed.input()).audit.get("state"));
                ResearchWriteQueueR27.Batch valid=new ResearchWriteQueueR27.Batch();
                observed.guard(valid);apply(db,valid);
                db.execSQL("INSERT INTO r27_eprocess VALUES(?,1,.01,0,0,0,0,0,0,0,-1,'PENDING',.15,1)",new Object[]{id});
                assertEquals("NO_RESEARCH_ONLY_OWNER",ObserverResidualR24.read(db,c,key,1,null).audit.get("state"));
                db.execSQL("DELETE FROM r27_eprocess");
                db.execSQL("INSERT INTO r27_eprocess VALUES(?,1,.01,0,0,0,0,0,0,0,-1,'PENDING',.15,1)",new Object[]{key});
                assertEquals("NO_RESEARCH_ONLY_OWNER",ObserverResidualR24.read(db,c,key,1,null).audit.get("state"));
                db.execSQL("DELETE FROM r27_eprocess");
                db.execSQL("UPDATE r27_live_frozen SET hit=1 WHERE target_ordinal=?",new Object[]{d.ordinals[end]});
                assertEquals("ROW_CONFLICT_OR_MISSING_PREFIX",ObserverResidualR24.read(db,c,key,1,null).audit.get("state"));
                assertThrows(ResearchStoreR30R1.StaleResearch.class,()->apply(db,valid));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
