package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.*;
import java.util.*;

public final class Coverage35Test {
    @Test public void overSixtyIsMeasuredAndRemainsRetired()throws Exception{
        var data=BranchTrialR24Test.data(true);var small=new Config();small.nullControl=false;
        try(var f=new FeatureCacheR27(data);var loop=new EvolutionLoopR27(small,f,new R27BirthGateTest.Recorder(),()->0L)){
            loop.generation=1;loop.step();var m=AllAttempts35Test.add(loop,1);
            var p=new Pending();p.state="BORN";p.spec=AllAttempts35Test.child(1,m.hash());
            AllAttempts35Test.drafts(loop).add(p);
            loop.stepReplay();
            var split=loop.context().split;
            var t=p.trace;var actions=t.act.clone();var utilities=t.u.clone();
            loop.stepHalving();loop.stepRecord();
            assertTrue(loop.population.stream().noneMatch(c->c.hash().equals(p.spec.policyHash())));
            assertArrayEquals(actions,t.act);assertArrayEquals(utilities,t.u,0.);
            var record=loop.lastRecord;
            var audit=(Map<?,?>)record.get("coverageExperimentR35");
            assertNotNull("retired schedules have no high coverage comparison",audit);
            assertEquals(false,audit.get("authorization"));
            assertEquals(false,audit.get("independent"));
            assertEquals(split.selectSize(),((Number)audit.get("calendar")).intValue());
            var raw=(List<?>)record.get("developmentPairsR35");
            var rows=(List<?>)((Map<?,?>)raw.get(0)).get("trials");
            var bars=(List<?>)((Map<?,?>)rows.get(0)).get("coverage");
            assertEquals(3,bars.size());
            var full=(List<?>)bars.get(2);
            assertEquals(split.selectSize(),((Number)full.get(0)).intValue());
            assertEquals(full.get(0),full.get(1));
            assertEquals(full.get(1),full.get(3));
            assertEquals("ACT_RATE_GT_60PCT",((List<?>)((List<?>)audit.get("excluded")).get(0)).get(2));
            assertEquals(0,((Number)audit.get("nominated")).intValue());
            var copy=(Map<String,Object>)JsonR27.parse(JsonR27.write(record));
            String text=ResearchSheetR24.read(copy,1,data.datasetHash);
            assertTrue(text,text.contains("覆盖率开发对照")&&text.contains("出手率超限 1 条"));
            ((Map<String,Object>)copy.get("coverageExperimentR35")).put("authorization",true);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(copy,1,data.datasetHash));
        }
    }

    private static ReplayEvaluatorR27.Trace fixture(ReplayDatasetR27 d,int n,int count,boolean uneven){
        var r=new ReplayEvaluatorR27.Trace(n,0,n,2,1.);
        for(int i=0;i<n;i++){
            r.skipped[i]=false;
            int accepted=(i+1)*count/n;
            r.act[i]=accepted>i*count/n;
            r.pHit[i]=uneven?.30+.02*(i%17)/17.:.30;
            r.pActual[i]=.1;
            r.hit[i]=(byte)(d.draws[i][1]<=3?1:0);
            r.k3[i*3]=0;r.k3[i*3+1]=1;r.k3[i*3+2]=2;
            r.u[i]=r.act[i]?r.hit[i]-.30:0.;
        }
        return r;
    }
    @Test public void denominatorAndStrictBoundariesNeverGrantAnotherAttempt(){
        var d=ReplayDatasetR27.synthetic(1100,985,null);
        var spec=StableSelectionR24Test.tape(1100,1000,55,55,3).spec;
        int[] counts={149,150,249,250,300,600,601,1000};
        String[] expected={"LT15","15_LT30","15_LT30","15_LT30","30_TO60","30_TO60","GT60","FULL"};
        for(int k=0;k<counts.length;k++){
            int count=counts[k];
            var t=fixture(d,1000,count,true);
            var arms=CoverageStudyR35.measure(spec,t,d,0,1000);
            var orig=(List<?>)arms.get(0);var wide=(List<?>)arms.get(1);var full=(List<?>)arms.get(2);
            assertEquals(1000,orig.get(0));assertEquals(count,orig.get(1));assertEquals(count,orig.get(3));
            assertEquals(expected[k],orig.get(5));assertEquals(count,full.get(3));assertEquals(1000,full.get(1));
            assertTrue((int)wide.get(1)>600&&(int)wide.get(1)<1000);
            assertEquals(0,wide.get(9));assertEquals(0,full.get(9));
            assertEquals(count<250,"NEED_250_VERIFIED_ACTS".equals(orig.get(7)));
            if(count>600||count<150)assertEquals(0,orig.get(9));
            assertEquals(0.,(double)orig.get(12),0.);
        }
    }
    @Test public void noFutureRowsNoDuplicateNumbersNoPostHocChangeOfSite(){
        var d=ReplayDatasetR27.synthetic(1200,985,null);
        var spec=StableSelectionR24Test.tape(1200,1100,55,55,3).spec;
        var t=fixture(d,1100,1000,false);
        t.skipped[499]=true;
        var before=CoverageStudyR35.measure(spec,t,d,0,1000);
        assertEquals(0,((List<?>)before.get(1)).get(1));
        assertEquals(999,((List<?>)before.get(2)).get(1));
        t.k3[3*1000+1]=0;
        assertEquals(before,CoverageStudyR35.measure(spec,t,d,0,1000));
        assertThrows(IllegalStateException.class,()->CoverageStudyR35.measure(spec,t,d,0,1001));
        t.hit[11]^=1;
        assertThrows(IllegalStateException.class,()->CoverageStudyR35.measure(spec,t,d,0,1000));
    }
    @Test public void wholeBoardUsesTheRecordedPhysicalSiteForAllSchedules(){
        var d=ReplayDatasetR27.synthetic(3200,1937,null);
        var s=SplitR27.of(d,null);
        try(var features=new FeatureCacheR27(d);var ctx=new EvalContextR27(features,s,d.draws)){
            var spec=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
            var t=ctx.selectTrace(spec,1);
            var before=t.physical.clone();
            var all=(List<?>)CoverageStudyR35.measure(spec,t,d,s.selectFrom,s.selectTo).get(2);
            int hits=0,n=0;
            for(int i=s.selectFrom;i<s.selectTo;i++)if(!t.skipped[i]){
                n++;
                int target=d.draws[i][before[i]-1]-1;
                for(int k=0;k<3;k++)if(t.k3[3*i+k]==target)hits++;
            }
            assertTrue(n>0&&hits>0);assertEquals(n,all.get(1));assertEquals(hits,all.get(2));
            assertArrayEquals(before,t.physical);
        }
    }
}
