package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.TargetIssueResolver;
import static com.ethk3.novaonepro.strategyv2.RankedResultR24AndroidTest.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;

/** A disposable forecast and a real writer batch, not a future label. */
@RunWith(AndroidJUnit4.class)
public final class ForecastWindowR24AndroidTest {
    static ReplayDatasetR27 data(long target,long now){
        var source=new ArrayList<ReplayDatasetR27.Row>();
        var random=new Random(6013);
        for(int age=511;age>=1;age--){
            int[] permutation={1,2,3,4,5,6,7,8,9,10};
            for(int i=9;i>0;i--){
                int j=random.nextInt(i+1),v=permutation[j];permutation[j]=permutation[i];permutation[i]=v;
            }
            long ordinal=target-age,open=now-age*60000L;
            source.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal),ordinal,
                    permutation,open,open+280,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(source).append(
                new ReplayDatasetR27.Row("PLACEHOLDER",target,new int[]{1,2,3,4,5,6,7,8,9,10}));
    }
    static FreezeReturnR24.Edge edge(){
        long now=System.currentTimeMillis();
        return new FreezeReturnR24.Edge("OFFLINE_WINDOW_ONLY",now,now-1);
    }
    @Test public void realPredictionOriginalSurvivesRollbackDuplicateAndCacheDamage()throws Exception{
        verifyWindow(null);
    }
    @Test public void rankResponseNeedsOriginalDeadlineAndFullProbabilityBinding()throws Exception{
        verifyWindow(ActionSetR24.RESPONSE);
    }
    @Test public void pairedProjectionWindowHasOwnCommittedForecastAndCannotReplaceItsOriginal()throws Exception{
        verifyWindow(ActionSetR24.PAIRED);
    }
    private void verifyWindow(String op)throws Exception{
        boolean paired=ActionSetR24.PAIRED.equals(op);
        String label=paired?"双轨排序":op==null?"矩阵权重":"多期误差回归";
        var file=ResearchDutyR24AndroidTest.file();
        long target=ordinal(901);String issue=issue(901);
        var s=new LiveShadowsR27.Shadow();s.id=ID;
        s.spec=op!=null?new PolicySpecR27(ActionSetR24.compose(op,
                PolicyAstR27.leaf("crosscond",3),PolicyAstR27.leaf("knn",2,5),
                OrbitFitR24.key(OrbitSpectrumR24.pair(1,2),PermutationWordR24.append(1,3))),1,
                PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I13",ActionStudyR24.operator(op),1,1,"controlled")):new PolicySpecR27(PolicyAstR27.leaf(OrthogonalPathR24.VOTE_ORDER,1,2),4,
                PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                new PolicySpecR27.Meta("I05",PathInductionR24.OP,Collections.emptyList(),0,3,"controlled"));
        var f=FormulaDescriptionR24.read(s.spec.policyHash(),s.spec.fullJson());
        assertTrue(f.pathWindow);assertEquals(ActionSetR24.RESPONSE.equals(op),f.responseWindow);
        assertEquals(paired,f.pairedWindow);
        var windows=new ForecastWindowR24.Capture();
        double[] forecast;
        try(var c=new FeatureCacheR27(data(target,System.currentTimeMillis()))){
            forecast=ReplayEvaluatorR27.predictNext(s.spec,c,1.,null,windows);
            assertTrue(Double.isFinite(forecast[0]));assertNotNull(windows.frame);
        }
        try{
            String visible;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                fixture(db);
                db.execSQL("UPDATE r27_live_shadow SET spec_json=?,base_policy=?,global_index=0,status='OBSERVE' WHERE policy_hash=?",
                        new Object[]{s.spec.fullJson(),s.spec.policyHash(),s.id});
                long end=System.currentTimeMillis()+60000;
                var b=new ResearchWriteQueueR27.Batch();
                LiveShadowsR27.addOriginalR24(b,s,target,issue,end,true,Arrays.copyOf(forecast,10),
                        (int)forecast[10]+1,(int)forecast[11]+1,(int)forecast[12]+1,(int)forecast[13],"FROZEN",windows);
                assertEquals(2,b.ops.size());
                commit(db,b,false);
                assertEquals(0,count(db,"SELECT count(*) FROM r27_live_frozen"));
                assertEquals(0,count(db,"SELECT count(*) FROM r27_chart_cache"));
                var original=new FreezeReturnR24.Attempt(b,Collections.singletonList(new FreezeReturnR24.Key(s.id,target)),edge());
                commit(db,b,true);
                var returned=original.returned(edge());assertEquals(1,returned.size());
                assertFalse(ForecastWindowR24.note(db,null,s.id,f,issue).contains(label));
                commit(db,returned.get(0),true);
                var proof=FreezeReturnR24.one(db,s.id,target);assertNull(proof.predraw(),proof.predraw());
                visible=ForecastWindowR24.note(db,null,s.id,f,issue);
                assertTrue(visible,visible.contains(label)&&visible.contains(paired?"100 期":"100期"));
                assertEquals(1,count(db,"SELECT count(*) FROM r27_chart_cache WHERE panel_id LIKE 'r24-path-window/%'"));
                assertEquals(Integer.valueOf(-1),b.before.call(db));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals(visible,ForecastWindowR24.note(db,null,s.id,f,issue));
                assertFalse(ForecastWindowR24.note(db,null,s.id,f,issue(901+ForecastWindowR24.HISTORY)).contains(label));
                db.execSQL("UPDATE r27_chart_cache SET payload_json='[]' WHERE panel_id LIKE 'r24-path-window/%'");
                assertFalse(ForecastWindowR24.note(db,null,s.id,f,issue).contains(label));
                var obj=FreezeReturnR24.one(db,s.id,target);
                assertNull(obj.predraw());assertEquals(-1,obj.f.hit);
                assertArrayEquals(Arrays.copyOf(forecast,10),ProbabilityOriginalR24.decode(obj.f.raw,null,1.e-8),0.);
                assertEquals(1,count(db,"SELECT count(*) FROM r27_live_frozen"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
