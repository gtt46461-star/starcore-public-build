package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Explicit positive control. The synthetic opening depends on the previous
 * score surface. Its rule is fixed before the first simulation tick. */
public final class WaitStudy35Test {
    private static ReplayDatasetR27 source(PolicySpecR27 p,int n,int reversal,boolean transition){
        var d=ReplayDatasetR27.synthetic(n,295731,null);
        var stream=new BoardFieldR24.Stream(p.ast,d);
        var tape=new BoardFieldR24.Tape(n);
        var selector=new ReplayEvaluatorR27.SelectorStateR31(p);
        var values=new double[10*n];
        int selected=0,low=0;
        for(int t=0;t<n;t++){
            stream.emit(tape,d.draws,t,values,t+1<n,false);
            selector.beginRow(d,t);
            int site=tape.at(t)-1;
            if(site<0)continue;
            int mask=tape.rows.members(t,site),features=tape.rows.coordinates(t,site);
            double sum=0.;
            for(int k=0;k<10;k++)if((mask&(1<<k))!=0)sum+=values[t*10+k];
            boolean action=selector.step(d.ordinals[t],sum);
            // In the control, waiting is useful only in a particular context.
            // Keep a deterministic, distinct reversal for the veto test.
            int state=BoardComplementR35.context(tape,t,site);
            boolean niche=transition?state>=0&&((state>>>4^state>>>5)&1)==1:((features>>>2^features>>>4)&1)==1;
            boolean hit=action?(selected++%2==0):(t<reversal&&(niche||low++%2==0));
            int[] row=d.draws[t];
            int swap=0;
            while(((mask&(1<<(row[swap]-1)))!=0)!=hit)swap++;
            int temp=row[swap];row[swap]=row[site];row[site]=temp;
        }
        // Publish an independent immutable dataset and recompute its identity.
        return ReplayDatasetR27.synthetic(n,295731,null).withDraws(d.draws);
    }

    @Test public void sparseMarginalControlCannotGrantAJointRule(){
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        var d=source(p,5000,5000,false);
        var raw=InductionReadbackR24.row(BoardActionStudyR24Test.input(d,p).get(BoardTimingR24.KEY));
        System.out.println("SYNTHETIC_MARGINAL "+JsonR27.write(raw.get("code"))+" "+JsonR27.write(raw.get(WaitStudyR35.KEY)));
        assertEquals("VETO",raw.get("state"));
        assertNotEquals(BoardComplementR35.KIND,RuleProgramR24.parse(raw.get("code")).joint.kind);
        assertFalse(raw.containsKey("policy"));
    }

    @Test public void lateCollapseVetoesButCannotChangeTheInitialQuestion(){
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        var initial=source(p,5000,5000,true);
        var split=SplitR27.of(initial,null);
        int reversal;
        try(var f=new FeatureCacheR27(initial);var c=new EvalContextR27(f,split,null)){
            reversal=new BoardCalendarR24(c,split.trainFrom,split.trainTo,BoardProgramR24.MAX_LAG+1,24).cut(1,2);
        }
        var bad=source(p,5000,reversal,true);
        var a=InductionReadbackR24.row(BoardActionStudyR24Test.input(initial,p).get(BoardTimingR24.KEY));
        var b=InductionReadbackR24.row(BoardActionStudyR24Test.input(bad,p).get(BoardTimingR24.KEY));
        assertEquals(JsonR27.write(a.get("code")),JsonR27.write(b.get("code")));
        assertEquals(JsonR27.write(a.get(WaitStudyR35.KEY)),JsonR27.write(b.get(WaitStudyR35.KEY)));
        assertEquals("PROPOSED",a.get("state"));
        assertEquals("VETO",b.get("state"));
        assertFalse(b.containsKey("policy"));
    }

    @Test public void developmentComparisonFeedsAnActualSelectorAndASealedReadback(){
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        int n=5000;
        var d=source(p,n,n,true);
        var split=SplitR27.of(d,null);
        var receipt=new LinkedHashMap<String,Object>();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null)){
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,receipt);
            var q=BoardActionStudyR24.train(g,p);
            var row=InductionReadbackR24.row(receipt.get(BoardTimingR24.KEY));
            System.out.println("SYNTHETIC_WAIT_SCREEN "+JsonR27.write(row.get(WaitStudyR35.KEY)));
            System.out.println("SYNTHETIC_WAIT_TRAIN "+row.get("state")+" "+JsonR27.write(row.get("code"))+" "+JsonR27.write(row.get("blocks")));
            assertNotNull(q);
            assertEquals(BoardComplementR35.KIND,q.program.joint.kind);
            assertEquals(List.of(p.policyHash()),q.meta.parents);
            assertTrue(BirthGateR27.candidateContract(q).ok);
            assertEquals(q.policyHash(),row.get("policy"));
            var next=new LinkedHashMap<String,Object>();
            next.put(BoardTrialHistoryR35.KEY,JsonR27.parse(JsonR27.write(BoardTrialHistoryR35.carry(receipt,c))));
            var follow=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),2,next);
            assertNull(BoardActionStudyR24.train(follow,p));
            assertEquals(0L,follow.budget.spentThisGeneration());
            assertFalse(next.containsKey(BoardTimingR24.KEY));
            assertFalse((Boolean)row.get("formal"));
            var original=c.selectTrace(p,1.);
            var applied=c.selectTrace(PolicySpecR27.parse(q.fullJson()),1.);
            assertArrayEquals(original.physical,applied.physical);
            assertArrayEquals(original.k3,applied.k3);
            assertArrayEquals(original.pHit,applied.pHit,0.);
            int added=0;
            for(int t=split.selectFrom;t<split.selectTo;t++){
                if(original.act[t])assertTrue(applied.act[t]);
                else if(applied.act[t])added++;
            }
            assertTrue(added>0);
            receipt.put("generation",1L);receipt.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(receipt);
            String report=DiscoverySummaryR24.describe(1,d.datasetHash,JsonR27.write(receipt));
            assertTrue(report.contains("原规则未选期"));
            var range=(List<?>)row.get(BoardTrialHistoryR35.RANGE);
            assertTrue(report.contains("训练内复核区间（期序） "+range.get(0)+" 至 "+range.get(1)));
            assertTrue(report.contains("后两段仍需分别验证"));
            var tamper=new LinkedHashMap<>(row);
            tamper.put(BoardTrialHistoryR35.RANGE,List.of(range.get(0),range.get(0)));
            receipt.put(BoardTimingR24.KEY,tamper);
            assertThrows(IllegalStateException.class,()->BoardActionNoteR24.append(new StringBuilder(),
                    receipt,1,d.datasetHash));
            tamper.put(BoardTrialHistoryR35.RANGE,range);
            tamper.remove(WaitStudyR35.KEY);
            receipt.put(BoardTimingR24.KEY,tamper);
            assertThrows(IllegalStateException.class,()->BoardActionNoteR24.append(new StringBuilder(),
                    InductionReadbackR24.row(JsonR27.parse(JsonR27.write(receipt))),1,d.datasetHash));
            System.out.println("SYNTHETIC_WAIT_SELECT added="+added+" calendar="+split.selectSize());
        }
    }
}
