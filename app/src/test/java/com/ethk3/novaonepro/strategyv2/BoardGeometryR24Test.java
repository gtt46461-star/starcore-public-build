package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardGeometryR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;

public final class BoardGeometryR24Test {
    // Independent subset DP. Each visited subset fixes the next row.
    static double minimum(double[] t,int row,int digit,boolean force){
        double[] dp=new double[1<<K];Arrays.fill(dp,Double.POSITIVE_INFINITY);
        dp[0]=0.;
        for(int mask=0;mask<dp.length-1;mask++){
            int i=Integer.bitCount(mask);
            for(int j=0;j<K;j++){
                if((mask&(1<<j))!=0||i==row&&((j==digit)!=force))continue;
                int next=mask|(1<<j);
                dp[next]=Math.min(dp[next],dp[mask]-StrictMath.log(t[i*K+j]));
            }
        }
        return dp[dp.length-1];
    }
    @Test public void globalMatchingPricesAllOneHundredForcedAndForbiddenEdges(){
        var g=new BoardGeometryR24();
        Random random=new Random(982141);
        for(int i=0;i<CELL;i++)g.table[i]=.01+random.nextDouble();
        BoardFieldR24.balance(g.table,0);
        g.assignment(0);
        for(int k=0;k<CELL;k++){
            double forced=minimum(g.table,k/K,k%K,true),forbidden=minimum(g.table,k/K,k%K,false);
            assertEquals(forbidden-forced,g.out[k],1.e-10);
        }
        Arrays.fill(g.table,.1);g.assignment(0);
        assertArrayEquals(new double[CELL],g.out,0.);
    }
    @Test public void firstPassageHasNoDirectPathOrRepeatAndModeRecoversRankOne(){
        var g=new BoardGeometryR24();
        for(int i=0;i<K;i++)g.table[i*K+(i+1)%K]=1.;
        g.passage(0);
        for(int k=0;k<CELL;k++){
            int d=(k%K-k/K+K-1)%K+1;
            assertEquals(d==1?0.:StrictMath.pow(DISCOUNT,d),g.out[k],1.e-11);
        }
        for(int k=0;k<CELL;k++)g.table[k]=.1+(k/K-4.5)*(k%K==0?9:-1)*.001;
        g.mode(0);
        for(int k=0;k<CELL;k++)assertEquals(g.table[k]-.1,g.out[k],1.e-12);
    }
    @Test public void windowDirectionAndSiteRelabelingAreExplicit(){
        var g=new BoardGeometryR24();
        var q=new BoardFieldR24.Ticket();Random random=new Random(330408);
        for(int k=0;k<4*CELL;k++)q.predictions[k]=.02+random.nextDouble();
        for(int h=0;h<4;h++)BoardFieldR24.balance(q.predictions,h*CELL);
        for(int k=0;k<K;k++)q.row[k]=q.column[k]=k;
        double[] x=new double[4*CELL],y=x.clone();
        Set<Integer> signatures=new HashSet<>();
        for(var gen:StructureGeneratorRegistryR30.ALL){
            String op=law(gen.id());g.inputs(op,q,x);
            signatures.add(Arrays.hashCode(x));
            for(int k=0;k<K;k++)q.row[k]=q.column[k]=(k+3)%K;
            g.inputs(op,q,y);
            assertArrayEquals(op,x,y,1.e-10);
            for(int k=0;k<K;k++)q.row[k]=q.column[k]=k;
            for(int h=0;h<4;h++)for(int i=0;i<K;i++){
                double sum=0.,col=0.;
                for(int j=0;j<K;j++){
                    sum+=x[h*CELL+i*K+j];col+=x[h*CELL+j*K+i];
                }
                assertEquals(0.,sum,1.e-10);assertEquals(0.,col,1.e-10);
            }
        }
        assertEquals(6,signatures.size());
        g.rectangles(0,CELL);double[] prior=g.out.clone();g.rectangles(CELL,0);
        for(int i=0;i<CELL;i++)assertEquals(prior[i],-g.out[i],1.e-13);
        g.commutator(0,CELL);prior=g.out.clone();g.commutator(CELL,0);
        for(int i=0;i<CELL;i++)assertEquals(prior[i],-g.out[i],1.e-13);
        g.common(0,CELL);prior=g.out.clone();g.common(CELL,0);
        assertArrayEquals(prior,g.out,0.);
    }
    @Test public void realGeneratorsChangePositionAndNoTrainingGrantMeansNoFixedFallback(){
        var d=BoardFieldR24Test.moving(1220,710,1,4,3);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var ic=new IdeaFamilyR27.Context();ic.evaluation=c;
            var rng=new StatsR27.SplitMix(689);
            var driver=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
            var later=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
            var denied=new BoardGrowthR24(c,new CreationBudgetR31(1,1L,1L),0,new LinkedHashMap<>());
            var calls=new HashSet<Integer>();
            for(var gen:StructureGeneratorRegistryR30.ALL){
                String op=law(gen.id());
                ic.board=denied;assertNull(gen.propose(rng,ic));
                ic.board=driver;
                var p=gen.propose(rng,ic);
                assertNotNull(op,p);
                assertEquals(op,BoardPreferenceR24.base(p.ast));
                assertTrue(p.meta.reason,p.meta.reason.contains(describe(op)));
                assertEquals(gen.id(),p.meta.idea);
                assertEquals(0,p.position);
                assertEquals("H_TRAIN",driver.issued.get(p.ast).get("scope"));
                assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
                assertTrue(BoardProgramR24.contract(p));
                var tr=ReplayEvaluatorR27.run(p,cache,d.draws,1.,0,d.size());
                int rows=0,acts=0;int[] path=new int[d.size()];
                for(int i=0;i<d.size();i++)if(!tr.skipped[i]){
                    assertTrue(tr.at(i)>=1&&tr.at(i)<=K);
                    rows|=1<<(tr.at(i)-1);
                    path[i]=tr.signature(i);
                    if(tr.act[i])acts++;
                }
                System.out.println("STRUCTURAL_FIXTURE_ONLY "+gen.id()+" sites="+Integer.bitCount(rows)+" calls="+acts);
                assertTrue(op,Integer.bitCount(rows)>1);assertTrue(op,acts>0);
                assertTrue(op,calls.add(Arrays.hashCode(path)));
                ic.board=later;
                var child=gen.mutate(p,rng,ic);
                assertNotNull(op,child);
                assertTrue(BoardProgramR24.contract(child));assertEquals(0,child.position);
                assertEquals(List.of(p.policyHash()),child.meta.parents);
                assertNotEquals(p.policyHash(),child.policyHash());
                ic.board=null;assertNull(gen.mutate(p,rng,ic));
            }
            assertEquals(6,calls.size());
        }
    }
}
