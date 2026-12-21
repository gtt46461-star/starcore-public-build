package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankTransportR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.K;
import static com.ethk3.novaonepro.strategyv2.PolicySpecR27.Rule;

public final class RankTransportR24Test {
    static final PolicySpecR27.Meta META=new PolicySpecR27.Meta("geometry","F_ORDER",
            Arrays.asList("timing","ranking"),1,311,"two independent paths");
    static PolicySpecR27 policy(Node n,Rule rule,double arg,double lr){
        boolean margin=rule==Rule.MARGIN;
        var typed=rule==Rule.CONDITIONAL?
                new RuleProgramR24(RuleProgramR24.compare(0,2,16,0),-2,-1):null;
        return new PolicySpecR27(n,2,rule,typed,margin?arg:0.,margin?0.:arg,1.,
                false,lr,lr==0.?0.:.01,META);
    }
    static PolicySpecR27 cross(String law,PolicySpecR27 a,PolicySpecR27 b){
        return new PolicySpecR27(graph(law,a,a.temperature,b,b.temperature),a.position,a.rule,a.program,
                a.threshold,a.rate,1.,false,0.,0.,META);
    }
    static PolicySpecR27 plain(String law){
        return cross(law,policy(leaf("trans2"),Rule.MARGIN,.2,0.),
                policy(leaf("gap",2),Rule.SCORE_QUANTILE,.3,0.));
    }
    static int[] shuffle(Random rng){
        int[] a={0,1,2,3,4,5,6,7,8,9};
        for(int k=K-1;k>0;k--){
            int j=rng.nextInt(k+1),v=a[j];a[j]=a[k];a[k]=v;
        }
        return a;
    }
    // Synthetic discriminator. Labels are constructed independently of
    // production code, using two permutations with independent rank
    // marginals. Only a crossed contrast or a directed two-hop path
    // identifies the answer. On non-issued rows the relation reverses.
    static final class Example {
        final ReplayDatasetR27 d;
        final double[] left,right;
        final boolean[] paid;
        Example(int n,int seed,int change,int gap,int delay,boolean walk,int turn){
            var clock=CausalRowsR24Test.dataset(n,gap,-1,n);
            var rows=new ArrayList<ReplayDatasetR27.Row>();
            left=new double[n*K];right=new double[n*K];paid=new boolean[n];
            var r=new Random(seed);
            for(int t=0;t<n;t++){
                var a=shuffle(r);var b=shuffle(r);var v=shuffle(r);
                paid[t]=r.nextInt(4)==0;
                for(int i=0;i<K;i++){
                    left[K*t+i]=-a[i]*.01+(paid[t]?(a[i]<3?4.:0.):a[i]==9?-4.:0.);
                    right[K*t+i]=-b[i];
                }
                int[] next=new int[K];
                for(int i=0;i<K;i++)next[a[i]]=b[i];
                int best=Integer.MIN_VALUE,y=-1;
                for(int i:v){
                    int x=walk?-next[next[a[i]]]:(2*a[i]-9)*(2*b[i]-9);
                    if(paid[t]==(t>=turn))x=-x;
                    if(x>best){best=x;y=i;}
                }
                if(t>=change)y=(y+3)%K;
                int[] out=new int[K];int at=0;
                out[1]=y+1;
                for(int i:v)if(i!=y){
                    if(at==1)at++;
                    out[at++]=i+1;
                }
                long open=clock.openTimeR31[t],known=open+50000;
                if(delay>0&&t%delay==0)known+=60000L*(1+t%4);
                if(delay<0&&t==-delay)known+=60000L*WAIT;
                rows.add(new ReplayDatasetR27.Row(clock.issues[t],clock.ordinals[t],out,open,known,
                        ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            }
            d=ReplayDatasetR27.of(rows);
        }
        double[] run(String law,Cut cut,int to,Audit q){
            double[] out=new double[to*K];
            try(var a=ScopedScoresR31.legacy(left);var b=ScopedScoresR31.legacy(right)){
                fill(plain(law).ast,d,2,a,b,d.draws,to,out,cut,q);
            }
            return out;
        }
        int[] wins(double[] p,int from,int end){
            int ok=0,total=0;
            for(int t=from;t<end;t++)if(paid[t]){
                int y=d.draws[t][1]-1,above=0;
                double value=p[K*t+y];assertTrue(value>0.);
                for(int i=0;i<K;i++)if(p[K*t+i]>value||p[K*t+i]==value&&i<y)above++;
                total++;
                if(above<3)ok++;
            }
            return new int[]{ok,total};
        }
    }
    @Test public void actualClockConditionsTheLearnedInteractionInBothMechanisms(){
        int n=1300;
        for(String law:Arrays.asList(TENSOR,WALK)){
            var z=new Example(n,7821,n,-1,13,WALK.equals(law),n);
            var q=new Audit();
            var p=z.run(law,Cut.FULL,n,q);
            int actual=0;
            for(boolean pay:z.paid)if(pay)actual++;
            assertEquals(actual,q.active);
            assertEquals(q.credited,q.localFits);assertEquals(q.credited,q.decided);
            assertTrue(q.credited>200&&q.trained>1000&&q.late>70&&q.swapped>140);
            var counts=new ArrayList<Integer>();
            for(var cut:Arrays.asList(Cut.FULL,Cut.IDENTITY,Cut.TRANSFER,Cut.FIELD,Cut.LOCAL_ONLY,
                    Cut.ADDITIVE,Cut.NO_LOCAL,Cut.OTHER_GRAPH)){
                var path=cut==Cut.FULL?p:z.run(law,cut,n,null);
                int[] w=z.wins(path,550,n);
                counts.add(w[0]);
            }
            int total=z.wins(p,550,n)[1];
            System.out.println("R24_ORDER_SYNTHETIC "+law+" n="+total+" counts="+counts);
            assertTrue(counts.toString(),counts.get(0)>total*.70);
            for(int j:new int[]{1,2,3,5,6})assertTrue(counts.toString(),counts.get(0)>counts.get(j)+total*.2);
        }
    }
    @Test public void delayedSettlementNeverLooksAheadBackfillsGapsOrReusesAnExpiredDecision(){
        int n=465;
        var z=new Example(n,211,n,200,9,false,233);
        var changed=new Example(n,211,307,200,9,false,233);
        var q=new Audit();
        var p=z.run(TENSOR,Cut.FULL,n,q);
        assertTrue(q.restarts==1&&q.voided>0&&q.late>20&&q.open>0&&q.expired==0);
        var without=new Audit();z.run(TENSOR,Cut.NO_DELAY,n,without);
        assertTrue(without.late>0&&without.discarded>0);
        var prefix=changed.run(TENSOR,Cut.FULL,308,null);
        assertArrayEquals(Arrays.copyOf(p,prefix.length),prefix,0.);
        var missing=new Example(n,211,n,-1,-20,true,233);
        var a=new Audit();missing.run(WALK,Cut.FULL,n,a);
        assertEquals(1,a.expired);
        var only=new Audit();missing.run(WALK,Cut.FROZEN,n,only);
        assertEquals(0,only.trained);assertEquals(0,only.decided);
        assertEquals(only.paired,only.discarded+only.open+only.expired);
        Arrays.fill(z.right,7*K,8*K,Double.NaN);
        Arrays.fill(z.left,2*K,3*K,Double.NaN);
        var b=new Audit();p=z.run(TENSOR,Cut.FULL,n,b);
        assertEquals(1,b.alone);assertEquals(1,b.missed);
        assertTrue(Double.isNaN(p[2*K])&&p[7*K]>0.);
    }
    @Test public void compoundPoliciesKeepEveryAvailableIssueAndForecastMassIncludingLive(){
        int n=510;
        var d=CausalRowsR24Test.dataset(n,144,220,n);
        var split=SplitR27.of(d,null);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<split.selectTo-1;i++)rows.add(d.rowR31(i));
        int last=rows.size();
        rows.add(new ReplayDatasetR27.Row("PLACEHOLDER",d.ordinals[last],d.draws[0].clone()));
        var next=ReplayDatasetR27.of(rows);
        try(var saved=new FeatureCacheR27(d);var ctx=new EvalContextR27(saved,split,null);
            var cache=new FeatureCacheR27(next)){
            for(Rule rule:new Rule[]{Rule.SCORE_QUANTILE,Rule.CONDITIONAL,Rule.MARGIN,Rule.QUANTILE}){
                var a=policy(leaf("gap",2),rule,.3,.05);
                var b=policy(leaf("gaprank",4),Rule.MARGIN,.1,.03);
                var z=cross(TENSOR,a,b);
                assertTrue(PolicyContractR30.violations(z).toString(),PolicyContractR30.violations(z).isEmpty());
                assertEquals(z.policyHash(),PolicySpecR27.parse(z.fullJson()).policyHash());
                assertEquals(z.ast.toString(),PolicyAstR27.parse(z.ast.toString()).toString());
                var left=ctx.selectTrace(a,1.);
                var full=ctx.selectTrace(z,1.);
                assertFalse(full.skipped[last]);
                assertArrayEquals(left.skipped,full.skipped);
                assertArrayEquals(left.act,full.act);
                assertArrayEquals(left.pHit,full.pHit,0.);
                var pred=ReplayEvaluatorR27.predictNext(z,cache,1.);
                assertArrayEquals(full.lastProbs,Arrays.copyOf(pred,K),0.);
                assertEquals(full.act[last]?1.:0.,pred[13],0.);
                for(int j=0;j<3;j++)assertEquals(full.k3[3*last+j],pred[10+j],0.);
                var altered=z.withSelector(2,rule,.23,.14,META);
                assertFalse(complete(altered));
                assertTrue(PolicyContractR30.violations(altered).contains("R24_UNBOUND_ORDER_CLOCK"));
                assertFalse(complete(z.withUpdater(.01,0.,META)));
            }
        }
    }
    @Test public void invalidSelectorsIdenticalSourcesAndSelfReferencesAreNotExecutable(){
        var a=policy(leaf("gap",2),Rule.SCORE_QUANTILE,.34,0.);
        var b=policy(leaf("gaprank",3),Rule.MARGIN,.1,0.);
        var z=cross(WALK,a,b);
        assertThrows(IllegalArgumentException.class,()->cross(TENSOR,a,a));
        assertThrows(IllegalArgumentException.class,()->cross(TENSOR,z,a));
        assertThrows(IllegalArgumentException.class,()->cross(TENSOR,a.withSelector(2,Rule.ALWAYS,0.,1.,META),b));
        var circular=a.withProgram(new RuleProgramR24(RuleProgramR24.compare(0,1,ChoiceGeometryR24.FIRST,0),-2,-1),.34,META);
        assertThrows(IllegalArgumentException.class,()->cross(TENSOR,circular,b));
        for(int[] broken:new int[][]{{},{-1},{1,2},{4,-1},{4,1234,-2,-2},{2,0,7}}){
            Node bad=new Node(z.ast.op,broken,0.,z.ast.kids);
            assertThrows(IllegalArgumentException.class,()->PolicyAstR27.type(bad));
            assertFalse(complete(z.withAst(bad,META)));
        }
        var dangling=z.ast.kids.clone();
        dangling[8]=leaf("gap",3);
        assertThrows(IllegalArgumentException.class,()->PolicyAstR27.type(new Node(TENSOR,new int[]{1},0.,dangling)));
        var duplicate=cross(WALK,a,b);
        assertFalse(complete(duplicate.withAst(op("min",z.ast,b.ast),META)));
    }
}
