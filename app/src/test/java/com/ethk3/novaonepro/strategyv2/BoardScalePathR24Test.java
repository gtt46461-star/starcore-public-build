package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24Test.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24Test.*;

public final class BoardScalePathR24Test {
    static final int[] I={1,2,3,4,5,6,7,8,9,10};
    @Test public void olderCompleteTriplesSurviveGapsButNeverConnectAcrossThem(){
        var d=BoardQueueR24Test.rows(4620,true,i->i==162?1500000:i%233==4?960000:900);
        var spec=contract(TRANSPORT,TAG,TAG);
        var s=new BoardFieldR24.Stream(spec.ast,d);
        for(int t=0;t<d.size();t++){
            s.advance(d.draws,t,true);
            if(Arrays.binarySearch(new int[]{178,179,180,181,182,187,190,191,192,270,887,1254,4096,4104,4273,4278,4412},t)<0)continue;
            var a=s.journey.history;
            var restored=new History(true);restored.advance(d,t);
            for(int h=0;h<H;h++){
                int[] flow=new int[100];
                int n=0;
                for(int j=2;j<t;j++){
                    if(d.ordinals[t]-d.ordinals[j]>WIDTH[h]||d.ordinals[j]-d.ordinals[j-2]!=2)continue;
                    boolean ok=true;
                    for(int k=j-2;k<=j;k++)ok&=d.recordedDrawKnownByR341(k,d.causal.before(t));
                    if(!ok)continue;
                    n++;
                    int[] move=path(d.draws[j-1],d.draws[j]);
                    for(int k=0;k<K;k++)flow[k*K+move[k]]++;
                }
                var w=a.windows[h];var r=restored.windows[h];
                assertEquals(n,w.count);assertArrayEquals(flow,w.flow);
                assertArrayEquals(w.previous,r.previous);assertArrayEquals(w.order,r.order);
                assertArrayEquals(w.same,r.same);assertArrayEquals(w.next,r.next);
            }
            if(t==179){
                assertTrue(a.windows[1].count>70);
                assertEquals(0,s.receipts);assertEquals(0,s.journey.bank[1].updates);
            }
        }
    }
    @Test public void orderedProductsUseEveryIntermediateAndCancelOverlappingWindows(){
        int[] member=swap(I,0,9);
        long a=movement(I,swap(I,1,2)),b=movement(I,swap(I,2,3));
        var total=new Window();var recent=new Window();
        total.add(a,a,1);total.add(b,b,1);recent.add(b,b,1);
        var path=new BoardScalePathR24();double[] x=new double[600];
        path.features(total,recent,member,x,0);
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double earlier=at(b,at(a,i))==j?.9:-.1,reverse=at(a,at(b,i))==j?.9:-.1;
            int u=6*(K*j+member[i]-1);
            assertEquals(earlier,x[u+4]+x[u+5],1e-12);
            assertEquals(reverse,x[u+4]-x[u+5],1e-12);
        }
        recent.add(a,a,1);
        double[] none=new double[600];path.features(total,recent,member,none,0);
        assertArrayEquals(new double[600],none,0.);
    }
    @Test public void aBadCorrectionCanBeStoppedAndCanRecoverWithoutAnAction(){
        var c=new BoardScalePathR24.Credit();
        assertEquals(0.,c.fraction(),0.);
        c.settle(.9,1.,0.,1.);
        assertEquals(0.,c.fraction(),1e-14);
        for(int i=0;i<40;i++)c.settle(.9,1.,0.,1.);
        assertTrue(c.fraction()>.5);assertEquals(0,c.applied);
        for(int i=0;i<80;i++)c.settle(-.7,1.,.1,1.);
        assertEquals(0.,c.fraction(),0.);assertEquals(80,c.applied);
        c.age(.1);
        for(int i=0;i<40;i++)c.settle(.7,1.,0.,1.);
        assertTrue(c.fraction()>.25);assertEquals(80,c.applied);
    }
    @Test public void theOldTrajectoryAndNewConditionalForecastKeepSeparateEvidence(){
        var v1=contract(TRANSPORT,TAG,0);
        var v2=contract(TRANSPORT,TAG,TAG);
        assertTrue(valid(v2.ast));assertEquals(3,need(v2.ast));
        assertNotEquals(v1.policyHash(),v2.policyHash());
        assertFalse(v1.fullJson().contains(BoardScalePathR24.VERSION));
        assertTrue(v2.fullJson().contains(BoardScalePathR24.VERSION));
        assertEquals(v2.policyHash(),PolicySpecR27.parse(v2.fullJson()).policyHash());
        assertEquals(BoardJourneyR24.COST+BoardScalePathR24.COST,
                BoardScalePathR24.cost(BoardBlendR24.contest(v1.ast,v2.ast)));
        var d=moving(1904,754,2,8,5);
        var s=new BoardFieldR24.Stream(v2.ast,d);
        int issued=0,applied=0,rejected=0;
        for(int t=0;t<d.size();t++){
            var q=s.advance(d.draws,t,true);
            if(q==null)continue;
            issued++;
            var stamp=q.travel;
            assertEquals(t,stamp.issued);
            assertEquals(6*400,stamp.basis.length);
            for(int h=0;h<H;h++){
                int offset=h*100;
                double original=0.,corrected=0.;
                for(int i=0;i<K;i++){
                    double row=0.,col=0.;
                    for(int j=0;j<K;j++){
                        int k=offset+i*K+j;
                        assertTrue(q.predictions[k]>0.);
                        row+=q.predictions[k];col+=q.predictions[offset+j*K+i];
                        original+=Math.abs(stamp.proposal[k]);
                        corrected+=Math.abs(stamp.nativeP[k]-q.predictions[k]);
                    }
                    assertEquals(1.,row,1e-9);assertEquals(1.,col,1e-9);
                }
                if(original>1e-12){
                    if(corrected>1e-12)applied++;else rejected++;
                }
            }
        }
        assertEquals(issued-1,s.journey.bank[1].updates);
        assertTrue(applied>0&&rejected>0);
        var read=new JourneyReportR24.Summary();
        var rec=JourneyReportR24.record(s);read.add(rec);
        assertEquals(1,read.pathRows);assertEquals(issued-1,read.feedback);
        var wrong=new ArrayList<>(rec);wrong.set(0,ABI);
        assertThrows(RuntimeException.class,()->new JourneyReportR24.Summary().add(wrong));
    }
    @Test public void realInputAndLabelsCanOnlyAlterPredictionsAfterPublication(){
        var d=BoardQueueR24Test.rows(850,false,i->i==715?540000:900);
        var z=d.draws.clone();z[715]=swap(z[715],0,9);
        var altered=d.withDraws(z);
        var spec=contract(TRANSPORT,TAG,TAG);
        var x=new BoardFieldR24.Stream(spec.ast,d);var y=new BoardFieldR24.Stream(spec.ast,altered);
        int comparisons=0;boolean changed=false;
        for(int t=0;t<800;t++){
            var a=x.advance(d.draws,t,true);var b=y.advance(altered.draws,t,true);
            assertEquals(a==null,b==null);
            if(a==null)continue;
            if(d.causal.before(t)<d.knownAtR31[715]){
                assertArrayEquals(a.travel.proposal,b.travel.proposal,0.);
                assertArrayEquals(a.travel.basis,b.travel.basis,0.);
                assertArrayEquals(x.p,y.p,0.);assertEquals(x.chosen,y.chosen);
                if(t>715)comparisons++;
            }else changed|=!Arrays.equals(x.p,y.p);
        }
        assertTrue(comparisons>0&&changed);
    }
    private static BoardActionPairR24.Window sample(int hits){
        var a=new BoardActionPairR24.Window();
        for(int i=0;i<100;i++)a.add(true,true,true,i<30?1:0,i<hits?1:0);
        return a;
    }
    @Test public void aNewReadoutRequiresPairedGainAndStableSupportInBothBands(){
        var a=sample(38);var b=sample(39);
        assertTrue(BoardScaleTrialR24.adopt(a,b,true,false));
        assertFalse(BoardScaleTrialR24.adopt(a,b,true,true));
        assertFalse(BoardScaleTrialR24.adopt(a,b,false,false));
        assertFalse(BoardScaleTrialR24.adopt(a,sample(41),true,false));
        assertFalse(BoardScaleTrialR24.adopt(sample(34),sample(34),true,false));
        var differentDates=sample(34);
        for(int i=0;i<12;i++)differentDates.add(false,true,true,0,1);
        assertFalse(BoardScaleTrialR24.adopt(differentDates,differentDates,true,false));
    }
    @Test public void measuredPairIsBoundToTheExactTwoPathsAndTheOriginalSplit(){
        var d=ReplayDatasetR27.synthetic(1010,400243L,null);
        var stats=new LinkedHashMap<String,Object>();
        var rng=new StatsR27.SplitMix(23318);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var ctx=new IdeaFamilyR27.Context();ctx.evaluation=c;
            var g=ctx.board=new BoardGrowthR24(c,new CreationBudgetR31(15,1L<<40,1L<<32),0,stats);
            var p=new IdeaI06RegimeSwitchR27().propose(rng,ctx);assertNotNull(p);
            g.bind(Collections.singletonList(p));
            var t=g.issued.get(p.ast);
            assertTrue(t.toString(),t.containsKey(BoardScaleTrialR24.KEY));
            assertEquals("CONTIGUOUS",t.get("trajectoryStart"));
            assertEquals("CONTIGUOUS",t.get("ordinalControlState"));
            int n=0;
            for(Object arm:(List<?>)t.get("laws")){
                var q=PolicyAstR27.parse((String)((List<?>)arm).get(0));
                assertTrue(BoardJourneyR24.direct(q));assertFalse(BoardScalePathR24.active(q));n++;
            }
            assertTrue(n>1);
            var incumbent=new BoardGrowthR24.Proposal(BoardProgramR24.underlying(p.ast));
            assertFalse(BoardScalePathR24.active(incumbent.n));
            var refused=new BoardGrowthR24(c,new CreationBudgetR31(15,500,500),0,new HashMap<>());
            var wait=new HashMap<String,Object>();
            assertSame(incumbent,BoardScaleTrialR24.challenge(refused,wait,"I06",incumbent,
                    0,140,360,450,c.split.trainTo,32,114688L));
            assertEquals("WAIT_BUDGET",wait.get("ordinalControlState"));
            assertFalse(wait.containsKey(BoardScaleTrialR24.PRICE));
            assertEquals(0L,refused.budget.spentThisGeneration());
            var note=new LinkedHashMap<String,Object>();
            BoardScaleTrialR24.publish(note,g.trials);
            var out=new StringBuilder();
            BoardScaleTrialR24.append(out,note);
            assertTrue(out.toString().contains("共同信号")&&out.toString().contains("若全用"));
            var rows=new ArrayList<Object>((List<?>)t.get(BoardScaleTrialR24.KEY));
            rows.set(7,!(Boolean)rows.get(7));
            t.put(BoardScaleTrialR24.KEY,rows);
            assertThrows(RuntimeException.class,()->BoardScaleTrialR24.publish(new LinkedHashMap<>(),g.trials));
        }
    }
}
