package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.StableSelectionR24.*;
import static com.ethk3.novaonepro.strategyv2.SuccessiveHalvingR27.Candidate;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

@SuppressWarnings("unchecked")
public final class StableSelectionR24Test {
    // Engineering tapes. A and B are independently specified numbers
    // of successes in the older and newer 125-action intervals.
    static Candidate tape(int rows,int end,int a,int b,int tag){
        var spec=new PolicySpecR27(leaf("crosscond",tag),2,
                PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I03","TEST",0,3,"paired"));
        var t=new Trace(rows,0,end,2,1.);
        for(int i=0;i<end;i++){
            t.skipped[i]=false;t.pHit[i]=.30;t.pActual[i]=.1;
            int step=i-(end-500);
            if(step<0||(step&1)==1)continue;
            int j=step/2;
            int r=j<125?a:b;
            t.act[i]=true;t.hit[i]=(byte)(((j+1)*r/125-j*r/125));
            t.u[i]=t.hit[i]-.30;
        }
        return new Candidate(spec,t,1.);
    }
    static Profile grade(Candidate c,int from,int to){
        var s=ReplayScoreR27.of(SplitR27.SELECT,c.trace,from,to);
        return assess(c.spec,c.trace,from,to,s,ReplayScoreR27.constantBrier(c.trace,from,to));
    }
    static EvolutionLoopR27.Member member(Candidate c,int from,int to){
        var m=new EvolutionLoopR27.Member();m.spec=c.spec;m.tau=c.temperature;m.trace=c.trace;
        m.stabilityR24=grade(c,from,to);m.u=m.stabilityR24.u;return m;
    }
    @Test public void equalExposureAndUnderThreePointsWinOverHigherButUnstableUtility(){
        var d=ReplayDatasetR27.synthetic(5000,999,null);
        var split=SplitR27.of(d,null);
        int n=d.size(),end=split.selectTo;
        assertTrue(split.selectSize()>=500);
        var unstable=tape(n,end,71,36,2);var stable=tape(n,end,45,46,3);
        var x=member(unstable,split.selectFrom,end);var y=member(stable,split.selectFrom,end);
        assertTrue(x.u>y.u);assertEquals(2,level(y.stabilityR24));
        assertTrue(order(y,x)<0);
        for(int i=0;i<2;i++){
            var result=SuccessiveHalvingR27.run(i==0?Arrays.asList(unstable,stable):Arrays.asList(stable,unstable),split);
            assertEquals(1,result.survivors.size());assertSame(stable,result.survivors.get(0));
            assertEquals(BELOW,unstable.retiredReason);
            assertEquals(1,result.selectionR24.shifted());
            assertEquals(1,result.selectionR24.rounds[0].stable);
            assertEquals(3,result.roundIn.length);
        }
        // No opportunity in the confirmation or current open blocks
        // can affect a development ordering.
        Arrays.fill(unstable.trace.act,end,n,true);
        Arrays.fill(unstable.trace.skipped,end,n,false);
        Arrays.fill(unstable.trace.hit,end,n,(byte)1);
        Arrays.fill(unstable.trace.u,end,n,.7);
        assertSame(stable,SuccessiveHalvingR27.run(Arrays.asList(unstable,stable),split).survivors.get(0));
    }
    @Test public void exactIntegerThresholdsAndCalibrationGuardHaveDifferentJobs(){
        assertEquals(2,level(grade(tape(500,500,44,47,3),0,500)));
        assertTrue(level(grade(tape(500,500,44,48,3),0,500))<2);
        assertTrue(level(grade(tape(500,500,43,46,3),0,500))<2);
        var c=tape(500,500,62,62,2);
        Arrays.fill(c.trace.pHit,.99);
        var lost=grade(c,0,500);
        assertEquals(40,lost.tier);assertEquals(0,lost.level);
        Arrays.fill(c.trace.pHit,.30);c.trace.skipped[0]=true;
        var fewer=grade(c,0,500);
        assertEquals(249,fewer.acts);assertTrue(fewer.level<2);
        Arrays.fill(c.trace.skipped,true);
        assertNull(grade(c,0,500));
    }
    @Test public void allFourEligiblePairsAndClocksMatchTheOperationalDefinition(){
        int end=5400;
        var c=tape(end,end,50,60,2);
        var r=c.trace;
        for(int w=0;w<4;w++){
            Arrays.fill(r.act,false);Arrays.fill(r.hit,(byte)0);Arrays.fill(r.u,0.);
            int n=250<<w;
            var envelope=new WinEnvelopeR24();
            for(int j=0;j<n;j++){
                int t=end-2*n+2*j;
                r.act[t]=true;
                boolean hit=(j%5)<2;
                r.hit[t]=(byte)(hit?1:0);r.u[t]=r.hit[t]-.30;envelope.add(hit);
            }
            var s=grade(c,end-2*n,end);assertEquals(2,s.level);
            var q=envelope.review(n,2L*n/5L);
            assertTrue(q.passed());
            assertEquals(((Number)q.facts.get("sustainedTier")).intValue(),s.tier);
            assertEquals(2*(w+1),((List<?>)s.values().get(8)).size());
            for(int j=0;j<n/2;j++){
                int t=end-2*n+2*j;
                r.hit[t]=(byte)(j%2);r.u[t]=r.hit[t]-.30;
            }
            // The most recent small pairs can be identical even while
            // the oldest available pair fails by ten percentage points.
            var broken=grade(c,end-2*n,end);
            assertTrue(broken.level<2);assertTrue(broken.spread>900);
        }
    }
    @Test public void actualObserverFreezeHonoursTheProfileAndExistingReservations(){
        var d=ReplayDatasetR27.synthetic(5000,3211,null);
        var s=SplitR27.of(d,null);
        int end=s.selectTo;
        var raw=member(tape(d.size(),end,76,38,2),s.selectFrom,end);
        var leader=member(tape(d.size(),end,46,47,3),s.selectFrom,end);
        var confirmation=new LinkedHashMap<String,String>();
        for(int i=0;i<23;i++)confirmation.put("keep"+i,"base"+i);
        raw.selectActionsR24="raw";leader.selectActionsR24="second";
        try(var f=new FeatureCacheR27(d);
            var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),f,null,()->1L)){
            loop.population.add(raw);loop.population.add(leader);
            var claim=new RuntimeCoordinatorR26.Claim("r27-evolution","unit",11,0);
            try(var frozen=ObserverPublicationStoreR31.freeze(loop,claim,()->false)){
                // The previous immutable inputs, not the new generation,
                // must determine the decision on the prepared page.
                leader.stabilityR24=null;raw.u=2.;Collections.reverse(loop.population);
                assertEquals(List.of(RuntimeR27.observerId(leader.hash())),
                        frozen.allocate(confirmation,0,0,()->false).ids);
                assertTrue(frozen.allocate(confirmation,1,0,()->false).ids.isEmpty());
                confirmation.put("keep0",leader.hash());
                assertEquals(List.of(RuntimeR27.observerId(raw.hash())),
                        frozen.allocate(confirmation,0,0,()->false).ids);
            }
        }
    }
    @Test public void aPositiveLowerBoundWithOnly249ActionsDoesNotUnseatTheStrongerForecast(){
        var strong=tape(500,500,77,75,1);var young=tape(500,500,59,58,2);
        young.trace.act[0]=false;young.trace.u[0]=0.;
        var parent=member(strong,0,500);var early=member(young,0,500);
        assertEquals(249,early.stabilityR24.acts);
        assertTrue(early.stabilityR24.lower>0.&&early.stabilityR24.guarded>0.);
        assertEquals(0,level(early.stabilityR24));
        assertTrue(order(parent,early)<0);
        var volatilePeer=member(tape(500,500,99,52,3),0,500);
        assertEquals(0,level(volatilePeer.stabilityR24));
        assertTrue(volatilePeer.u>early.u&&order(volatilePeer,early)<0);
        // A larger positive total does not buy priority if the adjacent
        // blocks are too far apart, even when both happen to clear 35%.
        var variable=member(tape(500,500,100,62,4),0,500);
        assertTrue(variable.u>parent.u&&order(parent,variable)<0);
    }
    private static Candidate calendar(ReplayDatasetR27 d,SplitR27 split,int early,int oldWins,int recent,int newWins,int tag){
        int end=split.selectTo,cut=end-500;
        Candidate c=tape(d.size(),end,0,0,tag);
        var t=c.trace;
        Arrays.fill(t.act,false);Arrays.fill(t.u,0.);
        for(int half=0;half<2;half++){
            int from=half==0?split.selectFrom:cut;
            int width=half==0?cut-from:500;
            int n=half==0?early:recent,wins=half==0?oldWins:newWins;
            for(int k=0;k<n;k++){
                int i=from+width*k/n;
                t.act[i]=true;t.hit[i]=(byte)((k+1)*wins/n-k*wins/n);t.u[i]=t.hit[i]-.30;
            }
        }
        return c;
    }
    private static Profile cross(Candidate c,SplitR27 s,ReplayDatasetR27 d){
        int from=s.selectTo-500;
        return continuity(c,grade(c,from,s.selectTo),s,from,d);
    }
    @Test public void completeCalendarRescuesOnlyAConsistentDevelopmentTrack(){
        var d=ReplayDatasetR27.synthetic(5000,71314,null);
        var s=SplitR27.of(d,null);
        var sound=calendar(d,s,200,72,100,36,2);
        var burst=calendar(d,s,200,54,100,48,3);
        var pair=tape(d.size(),s.selectTo,46,45,4);
        assertEquals(0,level(grade(sound,s.selectTo-500,s.selectTo)));
        assertEquals(2,level(cross(sound,s,d)));
        assertNull(cross(burst,s,d));
        assertNull(cross(pair,s,d));
        for(int reverse=0;reverse<2;reverse++){
            var result=SuccessiveHalvingR27.run(reverse==1?List.of(sound,burst):List.of(burst,sound),s,d);
            assertEquals(1,result.survivors.size());assertSame(sound,result.survivors.get(0));
            Round r=result.selectionR24.rounds[0];
            assertEquals(1,r.changed);assertEquals(1,r.consistent);assertEquals(1,r.consistentKept);
            assertEquals(0,r.stable);
            var facts=new LinkedHashMap<String,Object>();
            StableSelectionR24.record(facts,List.of(member(sound,s.selectFrom,s.selectTo)),result,0,d.datasetHash);
            var text=new StringBuilder();append(text,facts,0,d.datasetHash);
            assertTrue(text.toString().contains("前后段一致 1，保留 1"));
            var report=(Map<String,Object>)facts.get(KEY);
            var rounds=(List<List<Integer>>)report.get("rounds");
            rounds.get(0).set(6,0);
            assertThrows(IllegalStateException.class,()->append(new StringBuilder(),facts,0,d.datasetHash));
            for(int i=s.selectTo;i<d.size();i++){
                sound.trace.hit[i]=1;sound.trace.act[i]=true;sound.trace.u[i]=10.;
                burst.trace.hit[i]=0;burst.trace.u[i]=-5.;
            }
        }
        var result=SuccessiveHalvingR27.run(List.of(sound,pair),s,d);
        assertSame(pair,result.survivors.get(0));assertEquals(0,result.selectionR24.rounds[0].consistentKept);
    }
    @Test public void crossWindowRequiresBothSegmentsAndStrictSpreadAndStructuralMechanism(){
        var d=ReplayDatasetR27.synthetic(5000,74437,null);
        var s=SplitR27.of(d,null);
        assertNull(cross(calendar(d,s,149,54,100,36,2),s,d));
        assertNull(cross(calendar(d,s,200,72,100,39,2),s,d));
        assertNotNull(cross(calendar(d,s,200,72,100,38,2),s,d));
        assertNull(cross(calendar(d,s,200,69,100,36,2),s,d));
        assertNull(cross(calendar(d,s,200,72,100,34,2),s,d));
        assertNull(cross(calendar(d,s,200,72,50,18,2),s,d));
        var ok=calendar(d,s,200,72,100,36,2);
        var gap=new PolicySpecR27(leaf("gap",2),2,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I02","TEST",0,3,"gap"));
        assertNull(cross(new Candidate(gap,ok.trace,1.),s,d));
        Arrays.fill(ok.trace.pHit,s.selectFrom,s.selectTo-500,.95);
        assertNull(cross(ok,s,d));
    }
    @Test public void controlsRemainAuditableButCannotCollectStructuralCredit(){
        var d=ReplayDatasetR27.synthetic(5000,99671,null);
        var s=SplitR27.of(d,null);
        int end=s.selectTo,n=d.size();
        var u=tape(n,end,65,64,2);var v=tape(n,end,47,45,3);
        var gap=new PolicySpecR27(leaf("gap",2),2,
                PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I02","TEST",0,3,"paired"));
        var c=new Candidate(gap,u.trace,1.);
        var base=member(c,s.selectFrom,end);var relation=member(v,s.selectFrom,end);
        assertFalse(base.stabilityR24.structural);assertEquals(50,base.stabilityR24.tier);
        assertEquals(0,base.stabilityR24.level);assertTrue(base.u>relation.u);
        var result=SuccessiveHalvingR27.run(Arrays.asList(c,v),s);
        assertEquals(1,result.selectionR24.rounds[0].stable);
        assertSame(v,result.survivors.get(0));
        var r=new LinkedHashMap<String,Object>();
        record(r,Arrays.asList(base,relation),result,2,d.datasetHash);
        var text=new StringBuilder();append(text,r,2,d.datasetHash);
        assertTrue(text.toString(),text.toString().contains("描述或对照 1 条，其中分段胜率达标 1"));
        var weaker=member(tape(n,end,29,28,3),s.selectFrom,end);
        assertTrue(order(base,weaker)<0);
        // Formula identity and results are unchanged. The distinction
        // affects preference in SELECT. Application also checks the actual graph.
        assertFalse(FormulaMechanismR24.applicationInput(gap));
        assertEquals(129,grade(c,s.selectFrom,end).hits);
        assertFalse(new FormulaMechanismR24(gap).substantive);
    }
    @Test public void durableComparisonSurvivesReadbackButNotAnAlteredOutcome(){
        var d=ReplayDatasetR27.synthetic(5000,4421,null);
        var s=SplitR27.of(d,null);
        int end=s.selectTo;
        var u=tape(d.size(),end,76,38,2);var v=tape(d.size(),end,47,46,3);
        var result=SuccessiveHalvingR27.run(Arrays.asList(u,v),s);
        var a=member(u,s.selectFrom,end);var b=member(v,s.selectFrom,end);
        var r=new LinkedHashMap<String,Object>();
        r.put("generation",0);r.put("datasetHash",d.datasetHash);
        record(r,Arrays.asList(a,b),result,0,d.datasetHash);
        ResearchSheetR24.seal(r);
        var copy=(Map<String,Object>)JsonR27.parse(JsonR27.write(r));
        var report=ResearchSheetR24.read(copy,0,d.datasetHash);
        assertTrue(report,report.contains("47 → 46")&&report.contains("按平均收益首位"));
        var m=(Map<String,Object>)copy.get(KEY);
        var item=(List<?>)m.get("selected");
        var grade=(List<Object>)item.get(1);
        var counts=(List<Object>)grade.get(8);
        counts.set(0,1L);
        ResearchSheetR24.seal(copy);
        assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(copy,0,d.datasetHash));
    }
    @Test public void twoRepeatedSwingsRemoveTheStabilityPreferenceBeforeHalving(){
        var d=ReplayDatasetR27.synthetic(5000,4116,null);var s=SplitR27.of(d,null);
        int to=s.selectTo,from=to-500;
        var volatileRank=tape(d.size(),to,50,50,2);
        var measured=tape(d.size(),to,46,46,3);
        var t=volatileRank.trace;
        for(int k=0;k<250;k++){
            int j=k%125,row=from+2*k;
            int count=j<63?63:62,hit=j<63?18:32,inside=j<63?j:j-63;
            t.hit[row]=(byte)(((inside+1)*hit/count)-(inside*hit/count));
            t.u[row]=t.hit[row]-.30;
        }
        var legacy=grade(volatileRank,from,to);
        assertEquals(2,legacy.level);assertEquals(0,legacy.spread);assertEquals(100,legacy.hits);
        var sa=ReplayScoreR27.of(SplitR27.SELECT,t,from,to);
        var p=assess(volatileRank.spec,t,from,to,sa,ReplayScoreR27.constantBrier(t,from,to),d);
        assertNotNull(p.elapsed);assertEquals(0,p.level);
        assertEquals(100,p.hits);assertEquals(250,p.acts);
        var preferred=member(measured,from,to);
        var naive=member(volatileRank,from,to);naive.stabilityR24=p;
        assertTrue(preferred.u<naive.u);assertTrue(order(preferred,naive)<0);
        for(int i=0;i<=1;i++){
            var rows=i==0?List.of(volatileRank,measured):List.of(measured,volatileRank);
            var result=SuccessiveHalvingR27.run(rows,s,d);
            assertSame(measured,result.survivors.get(0));
            assertEquals(1,result.selectionR24.shifted());assertEquals(1,result.selectionR24.rounds[0].stable);
            var report=new LinkedHashMap<String,Object>();record(report,List.of(naive,preferred),result,1,d.datasetHash);
            var text=new StringBuilder();append(text,report,1,d.datasetHash);
            assertTrue(text.toString().contains("取消稳定优先级"));
            assertTrue(text.toString().contains("波动过大 1"));
        }
        // The same exposed prefix remains unchanged if later outcomes are overwritten.
        Arrays.fill(t.hit,to,d.size(),(byte)1);
        assertSame(measured,SuccessiveHalvingR27.run(List.of(volatileRank,measured),s,d).survivors.get(0));
    }
}
