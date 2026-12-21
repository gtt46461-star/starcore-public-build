package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.*;
import static com.ethk3.novaonepro.strategyv2.PathMarketR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

public final class OrthogonalPathR24Test {
    static void shuffle(Random r,int[] x){
        identity(x);
        for(int j=9;j>0;j--){int k=r.nextInt(j+1),temp=x[j];x[j]=x[k];x[k]=temp;}
    }
    @Test public void fourNuisanceDirectionsCarryExactlyZeroCredit(){
        var r=new Random(4421);
        var field=new Field();var f=new Frame();int[] p=new int[K];identity(p);
        for(String op:TYPES){
            int used=0;
            for(int i=0;i<300;i++){
                shuffle(r,f.a);shuffle(r,f.b);f.complete();
                if(!field.form(op,f))continue;
                used++;
                for(int[] map:new int[][]{p,f.a,f.b})assertEquals(0.,field.response(map),1.e-9);
                for(int j=0;j<K;j++){
                    double row=0.,col=0.;
                    for(int k=0;k<K;k++){
                        row+=field.value[j*K+k];col+=field.value[k*K+j];
                        assertTrue(Math.abs(field.value[j*K+k])<=1.);
                    }
                    assertEquals(0.,row,1.e-9);assertEquals(0.,col,1.e-9);
                }
                double variance=0.;
                for(int j=0;j<CELLS;j++)for(int k=0;k<CELLS;k++){
                    double prob=j==k?.1:j/K==k/K||j%K==k%K?0.:1./90;
                    variance+=prob*field.value[j]*field.value[k];
                }
                assertEquals(variance,field.variance(),1.e-9);
            }
            assertTrue(used>200);
            identity(f.a);identity(f.b);f.complete();assertFalse(field.form(op,f));
        }
    }
    static ReplayDatasetR27 regime(int n,boolean change){
        var source=ReplayDatasetR27.synthetic(n,419,new int[]{});
        int[][] draws=source.draws;
        int[] x=new int[K],z=new int[K],q=new int[K];Random random=new Random(907);
        for(int t=3;t<n;t++){
            if(t%4==0)continue;
            move(draws[t-1],draws[t-2],x,q);move(draws[t-2],draws[t-3],z,q);
            for(int j=0;j<K;j++)
                draws[t][j]=draws[t-1][change&&t>=n/2?x[z[j]]:z[x[j]]];
        }
        return source.withDraws(draws);
    }
    static double[] run(ReplayDatasetR27 d,int[][] labels,String law,Cut cut,Log log){
        double[] output=new double[K*d.size()];
        fill(leaf(law,1,2),d,4,labels,d.size(),output,cut,log);
        return output;
    }
    static double evidence(ReplayDatasetR27 d,double[] p,int from,int to){
        double s=0.;int n=0;
        for(int t=from;t<to;t++){
            if(!Double.isFinite(p[K*t]))continue;
            double row=0.;
            for(int i=0;i<K;i++){row+=p[K*t+i];assertTrue(p[K*t+i]>0.);}
            assertEquals(1.,row,1.e-10);
            n++;s+=StrictMath.log(K*p[K*t+d.draws[t][3]-1]);
        }
        assertTrue(n>(to-from)/2);
        return s/n;
    }
    @Test public void currentLabelsNeverAlterFrozenForecastAndChangingStructureIsLearnable(){
        var d=regime(3000,true);
        var audit=new Log();double[] full=run(d,d.draws,ORDER,Cut.FULL,audit);
        assertTrue(audit.trained>2700);assertTrue(audit.ready>2600);assertTrue(audit.switches>0);
        double early=evidence(d,full,500,1300),later=evidence(d,full,2050,2980);
        System.out.println("ORTHO fixture only: "+early+" "+later+" "+audit.row());
        assertTrue(early>0.);assertTrue(later>0.);
        int[][] alternate=d.draws.clone();
        for(int t=1000;t<d.size();t++)alternate[t]=d.draws[t-900];
        var other=run(d,alternate,ORDER,Cut.FULL,new Log());
        assertArrayEquals(Arrays.copyOf(full,10010),Arrays.copyOf(other,10010),0.);
        assertFalse(Arrays.equals(full,other));
        var newSource=d.withDraws(alternate);
        var newFull=run(newSource,alternate,ORDER,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(full,10010),Arrays.copyOf(newFull,10010),0.);
        assertFalse(Arrays.equals(full,run(d,d.draws,ORDER,Cut.NO_COMPETITION,null)));
        for(double x:run(d,d.draws,ORDER,Cut.FROZEN,null))assertTrue(Double.isNaN(x));
        for(int t=0;t<10;t++)assertTrue(Double.isNaN(full[t*K]));
    }
    static PolicySpecR27 policy(String law,int a,int b){
        return new PolicySpecR27(leaf(law,a,b),4,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,
                1,false,0,0,IdeaFamilyR27.meta("I05","R24_CONTRAST_TEST",1,982,"ordered interaction"));
    }
    @Test public void topologyNotLagChoiceDefinesFamilyAndLiveUsesTheReplayInterpreter(){
        var ids=new HashSet<String>();var programs=new HashSet<String>();
        var raw=regime(1600,false);
        var d=StateMatchR24Test.data(1600,0,false,-1,-1).withDraws(raw.draws);
        for(String law:Arrays.asList(ORDER,REWIRE,ORBIT,ROW_ORDER,ROW_REWIRE,ROW_ORBIT)){
            var spec=policy(law,1,2);var copied=PolicySpecR27.parse(spec.fullJson());
            assertTrue(BirthGateR27.candidateContract(copied).ok);assertEquals(spec.policyHash(),copied.policyHash());
            assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(spec.ast));
            assertTrue(CreationBudgetR31.costUnits(spec,1)>WORK);
            var id=new FormulaMechanismR24(spec);
            assertTrue(id.substantive);
            if(routed(law))assertTrue(ids.contains(id.idea));else assertTrue(ids.add(id.idea));
            assertTrue(programs.add(id.strategy));
            assertEquals(id.strategy,new FormulaMechanismR24(policy(law,3,9)).strategy);
            assertNotEquals(id.strategy,new FormulaMechanismR24(policy(law,3,push(1,3))).strategy);
            assertFalse(legal(leaf(law,1,1)));assertFalse(legal(leaf(law,1,65)));
            assertFalse(legal(leaf(law,1,push(1,1))));assertFalse(legal(leaf(law,2,1)));
            assertNotNull(PolicyAstR27.rangeAndCausality(leaf(law,2,1)));
            var p=run(d,d.draws,law,Cut.FULL,new Log());
            int end=d.size()-1;
            while(end>1000&&!Double.isFinite(p[end*K]))end--;
            assertTrue(end>1000);
            var prefix=new ArrayList<ReplayDatasetR27.Row>();
            for(int i=0;i<end;i++)prefix.add(d.rowR31(i));
            var live=new ArrayList<>(prefix);
            prefix.add(d.rowR31(end));
            live.add(new ReplayDatasetR27.Row("PLACEHOLDER",d.ordinals[end],d.draws[3]));
            var historical=ReplayDatasetR27.of(prefix);
            var pending=ReplayDatasetR27.of(live);
            try(var f=new FeatureCacheR27(historical);var g=new FeatureCacheR27(pending)){
                var replay=ReplayEvaluatorR27.run(copied,f,historical.draws,1,0,end+1);
                double[] issued=ReplayEvaluatorR27.predictNext(spec,g,1);
                assertFalse(replay.skipped[end]);assertNotNull(issued);
                for(int j=0;j<K;j++)assertEquals(replay.lastProbs[j],issued[j],0.);
                for(int j=0;j<3;j++)assertEquals(replay.k3[end*3+j],issued[K+j],0.);
                assertEquals(replay.act[end]?1.:0.,issued[13],0.);
                var verdict=new BirthGateR27(f,end+1).checkCandidate(copied);
                assertTrue(String.valueOf(verdict),verdict.ok);
            }
        }
    }
    @Test public void lateResponsesReachOnlyTheirOwnTicketsAndGapsCannotSupplyAPredecessor(){
        for(String model:new String[]{ORDER,ROW_ORDER}){
        var base=StateMatchR24Test.data(1600,0,false,-1,-1).withDraws(regime(1600,true).draws);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<base.size();i++){
            if(i==999)continue;
            var r=base.rowR31(i);
            rows.add(i==701?new ReplayDatasetR27.Row(r.issue,r.ordinal,r.numbers,r.openTime,
                    r.openTime+143000,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"):r);
        }
        var d=ReplayDatasetR27.of(rows);
        var a=new Log();var b=new Log();var x=run(d,d.draws,model,Cut.FULL,a);var y=run(d,d.draws,model,Cut.ON_TIME,b);
        assertArrayEquals(Arrays.copyOf(x,7040),Arrays.copyOf(y,7040),0.);
        assertTrue(a.delayed>0);assertEquals(0,b.delayed);assertTrue(b.expired>a.expired);
        for(int t:new int[]{702,703,999,1000,1001})assertTrue(Double.isNaN(x[t*K]));
        assertTrue(a.trained>b.trained);assertTrue(a.active[2]>0);assertEquals(0,a.active[4]);
        }
    }
}
