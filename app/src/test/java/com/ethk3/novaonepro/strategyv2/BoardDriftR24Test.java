package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionDriftLedgerR24.*;

@SuppressWarnings("unchecked")
public final class BoardDriftR24Test {
    static ReplayEvaluatorR27.Trace trace(EvalContextR27 c){
        var fixed=ActionDriftR24Test.trace(c,57,37,true);
        var t=new ReplayEvaluatorR27.Trace(c.data.size(),fixed.from,fixed.to,0,1.);
        t.fittedSamplesR24=0;t.changedTrainingStepsR24=0;
        for(int i=fixed.from;i<fixed.to;i++)if(!fixed.skipped[i]){
            int pos=(i/2)%10+1;t.bind(i,pos);
            t.skipped[i]=false;t.act[i]=fixed.act[i];t.hit[i]=fixed.hit[i];
            t.pHit[i]=.31;t.pActual[i]=.1;
            int label=c.labels[i][pos-1]-1;
            for(int k=0;k<3;k++)t.k3[3*i+k]=(label+1+k-t.hit[i])%10;
            Arrays.sort(t.k3,3*i,3*i+3);
        }
        return t;
    }
    @Test public void jointDriftSurvivesJsonAndReopenedStudyWithoutGivingPositionZeroCredit(){
        var d=ReplayDatasetR27.synthetic(5000,624,null);
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var t=trace(c);var stats=new LinkedHashMap<String,Object>();
            offer(stats,c,0,p,t);offer(stats,c,0,p,t);ResearchSheetR24.seal(stats);
            var copy=PruneLinkR24.decode(JsonR27.write(stats));
            String text=ResearchSheetR24.read(copy,0,d.datasetHash);
            assertTrue(text,text.contains("十位联选 · 涉及 10 位，换位 249 次"));
            assertTrue(text.contains("94/250")&&text.contains("10 位 ")&&!text.contains("第 0 位"));
            var records=PruneLinkR24.map(copy.get(KEY));
            var fresh=(List<Object>)records.get(p.policyHash());
            assertEquals(8,fresh.size());
            // No joint receipt may become a single-position solver question.
            assertThrows(IllegalStateException.class,()->decode(fresh,0,d.datasetHash));
            var previous=new ArrayList<>(fresh.subList(0,7));
            records.put(p.policyHash(),previous);ResearchSheetR24.seal(copy);
            assertTrue(ResearchSheetR24.read(copy,0,d.datasetHash).contains("旧记录未保存各位次数"));
            offer(copy,c,0,p,t);assertEquals(JsonR27.write(stats.get(KEY)),JsonR27.write(copy.get(KEY)));
            var typed=(List<Object>)fresh.get(7);
            ((List<Object>)typed.get(0)).set(2,0);
            PruneLinkR24.map(copy.get(KEY)).put(p.policyHash(),fresh);
            ResearchSheetR24.seal(copy);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(copy,0,d.datasetHash));
        }
    }
    @Test public void aDifferentNumberSetDoesNotGetCreditFromTheOriginalOutcome(){
        var d=ReplayDatasetR27.synthetic(5000,346,null);
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var t=trace(c);var stats=new LinkedHashMap<String,Object>();
            int i=t.to-500;assertTrue(t.act[i]&&t.hit[i]==1);
            for(int k=0;k<3;k++)t.k3[3*i+k]=(c.labels[i][t.at(i)-1]+k)%10;
            assertThrows(IllegalStateException.class,()->offer(stats,c,0,p,t));
            assertFalse(stats.containsKey(KEY));
        }
    }
    @Test public void steadyActivityHasAnActionStudyEvenWithoutASecondSeat(){
        var d=ReplayDatasetR27.synthetic(2600,357,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var m=BoardParentsR24Test.path(c,BoardProgramR24.TRANSPORT,1,0);
            var stats=new LinkedHashMap<String,Object>();
            var study=new BoardParentsR24(new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats),List.of(m));
            assertTrue(study.supports("I13"));assertSame(m.spec,study.selector);
            assertEquals(true,study.entry.get("I13Steady"));
            study.propose("I13",new StatsR27.SplitMix(224));
            assertTrue(stats.containsKey(BoardTimingR24.KEY));
            var text=new StringBuilder();
            BoardParentsR24.append(text,PruneLinkR24.decode(JsonR27.write(stats)),1,d.datasetHash);
            assertTrue(text.toString().contains("信号频率持平"));
        }
    }
}
