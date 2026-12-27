package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Synthetic diagnosis of the three scheduled runs. Never registers or selects a policy. */
public final class SupportReplay35 {
    private static final int TRAIN=2520, PAID=1439;
    private static final int[] EMPTY={1,2,3,4,5,6,7,8,9,10};
    private static String issue(long ord){return TargetIssueResolver.fromSequenceOrdinalSU1(ord);}
    private static ReplayDatasetR27.Row actual(long ord,StatsR27.SplitMix rng){
        String issue=issue(ord);
        long open=StageClock.due(issue);
        return new ReplayDatasetR27.Row(issue,ord,ControlSupportR24AndroidTest.mixture35(rng,1),
                open,open+10,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN");
    }
    private static double[] predict(List<ReplayDatasetR27.Row> history,long ordinal,int cap,PolicySpecR27 policy){
        var data=ReplayDatasetR27.of(history.subList(Math.max(0,history.size()-cap),history.size()));
        assertEquals(ordinal-1,data.ordinals[data.size()-1]);
        try(var cache=new FeatureCacheR27(data.append(new ReplayDatasetR27.Row("PLACEHOLDER",ordinal,EMPTY)),64)){
            double[] p=ReplayEvaluatorR27.predictNext(policy,cache,policy.temperature);
            assertEquals(1,p[13],0);
            return p;
        }
    }
    private static CalibrationRowsR27.Row paid(double[] out,long ordinal,int label){
        int a=(int)out[10],b=(int)out[11],c=(int)out[12];
        assertTrue(a>=0&&a<b&&b<c&&c<10);
        double[] p=StoreR27.unpack(StoreR27.pack(Arrays.copyOf(out,10)));
        int y=label-1;
        long open=StageClock.due(issue(ordinal));
        return new CalibrationRowsR27.Row(issue(ordinal),"FUTURE",open-11000,open,
                p[a]+p[b]+p[c],a==y||b==y||c==y?1:0,1,true,true,ordinal);
    }
    private static int result(long first,int size,List<CalibrationRowsR27.Row> rows){
        var r=CalibrationRowsR27.fitRolling(rows);
        assertEquals(PAID,r.validationRows);assertEquals(120,r.fitRows);
        int low=0,high=0;
        for(var e:r.evaluations){
            assertTrue(e.fitThroughOrdinal<first-1);
            if(e.probability<e.supportLo)low++;
            if(e.probability>e.supportHi)high++;
        }
        var e=r.evaluations.get(0);
        System.out.println("R35_SUPPORT_SYNTHETIC first="+first+" cap="+size+" fitThrough="+e.fitThroughOrdinal+
                " n="+r.validationRows+" lo="+e.supportLo+" hi="+e.supportHi+" below="+low+" above="+high+
                " support="+r.quality.get("supportCoverage")+" brier="+r.quality.get("brier")+" q05="+r.quality.get("q05Pass"));
        assertEquals(low+high,((Number)r.quality.get("unsupportedRows")).intValue());
        return low+high;
    }

    @Test public void sameScheduleAndAllOutcomesWithBothHistories(){
        var arm=ControlSupportR24AndroidTest.singleMixture35();
        var policy=PolicySpecR27.parse((String)arm.get("spec"));
        assertEquals(((Number)arm.get("tau")).doubleValue(),policy.temperature,0);
        int matched=0;
        for(long first:new long[]{3673882,3673926,3673980}){
            var train=new StatsR27.SplitMix(351011);
            var future=new StatsR27.SplitMix(351021);
            List<ReplayDatasetR27.Row> data=new ArrayList<>();
            for(int t=-TRAIN;t<0;t++)data.add(actual(first+t,train));
            var original=ReplayDatasetR27.of(data);
            var split=SplitR27.of(original,null);
            List<CalibrationRowsR27.Row> shortRows=new ArrayList<>();
            try(var cache=new FeatureCacheR27(original)){
                var tr=ReplayEvaluatorR27.run(policy,cache,original.draws,policy.temperature,split.selectFrom,split.selectTo);
                for(int t=split.selectFrom;t<split.selectTo;t++){
                    if(tr.skipped[t]||!tr.act[t])continue;
                    shortRows.add(new CalibrationRowsR27.Row(original.issues[t],"REPLAY",0,0,tr.pHit[t],tr.hit[t],1,true,true,original.ordinals[t]));
                }
            }
            List<CalibrationRowsR27.Row> longRows=new ArrayList<>(shortRows);
            int changed=0;
            for(int i=0;i<PAID;i++){
                long ordinal=first+i;
                double[] shortPrediction=predict(data,ordinal,320,policy);
                double[] livePrediction=predict(data,ordinal,RuntimeR27.DATASET_ROWS,policy);
                var draw=actual(ordinal,future);
                int label=draw.numbers[0];
                data.add(draw);
                var a=paid(shortPrediction,ordinal,label);
                var b=paid(livePrediction,ordinal,label);
                if(a.hit!=b.hit)changed++;
                shortRows.add(a);longRows.add(b);
            }
            int unsupported=result(first,320,shortRows);
            result(first,RuntimeR27.DATASET_ROWS,longRows);
            System.out.println("R35_SUPPORT_PAIRED first="+first+" outcomeChanges="+changed+" of="+PAID);
            if(first==3673882&&unsupported==15||first==3673980&&unsupported==1312)matched++;
        }
        assertEquals("must reproduce both original paid ledgers",2,matched);
    }
}
