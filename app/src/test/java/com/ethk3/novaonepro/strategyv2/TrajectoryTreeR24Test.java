package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24.*;

public final class TrajectoryTreeR24Test {
    static final String[] TYPES={OFFSET,ENCOUNTER};
    static Node path(String kind){
        return op(kind,leaf("slot_word",4,PermutationWordR24.append(1,3)));
    }
    static PolicySpecR27 spec(Node n){
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I05","GENERATE",0,719,"exchange"));
    }
    static double[] run(ReplayDatasetR27 d,Node n,Cut mode,Audit a){
        double[] out=new double[d.size()*10];
        fill(n,d,1,d.draws,d.size(),out,mode,a);return out;
    }
    @Test public void oneRowHasOneWinnerAndOnlyOneFeedbackScore(){
        var d=ReplayDatasetR27.synthetic(450,81,null);
        for(String kind:TYPES){
            Audit a=new Audit();double[] x=run(d,path(kind),Cut.FULL,a);
            assertEquals(449,a.opened);assertEquals(448,a.learned);
            assertEquals(448,a.issued);assertEquals(447,a.settled);
            int s=0;while(d.draws[0][s]!=d.draws[1][0])s++;
            int high=d.draws[1][s]-1;
            for(int j=0;j<10;j++){
                assertTrue(Double.isNaN(x[10+j]));
                double odds=j==high?1./3:1./11;
                assertEquals((8*odds/(1./3+9./11)+.1)/9,x[20+j],1.e-15);
            }
            Audit b=new Audit();double[] y=run(d,path(kind),Cut.FROZEN,b);
            assertEquals(0,b.issued);assertEquals(0,b.learned);
            for(int i=10;i<y.length;i++)assertEquals(.1,y[i],1.e-15);
        }
    }
    @Test public void deeperKeysAreExactAndAgeAppliesToAnOutOfOrderUpdate(){
        var a=new Audit();var bank=new Bank(a);double[] rates=new double[4];
        bank.observe(0x1100,2,40,0,false);
        bank.observe(0x1100,3,40,16,true);
        Arrays.fill(rates,.1);bank.refine(0x1100,3,40,rates);
        assertEquals(1./5.5,rates[0],1.e-15);
        Arrays.fill(rates,.1);bank.refine(0x1100,2,40,rates);
        assertEquals(.5/6,rates[0],1.e-15);
        for(int i=0;i<30000;i++)bank.observe(i+1,4,100+i,1,true);
        assertTrue(a.evicted>0);
        Arrays.fill(rates,.1);bank.refine(0x1100,5,31000,rates);
        for(double v:rates)assertEquals(.1,v,0);
        bank.clear();Arrays.fill(rates,.1);bank.refine(30000,4,31000,rates);
        for(double v:rates)assertEquals(.1,v,0);
    }
    @Test public void delayedReceiptsNeverAmendEarlierForecastsOrCrossGaps(){
        var d=ReceiptMatrixR24Test.mixed(2104,892,-1,88267);
        var shifted=ReceiptMatrixR24Test.mixed(2104,892,1979,88267);
        int end=1980;
        for(String kind:TYPES){
            Audit a=new Audit();Node n=path(kind);
            double[] full=run(d,n,Cut.FULL,a);
            assertTrue(a.gaps>0&&a.expired>0&&a.late>0&&a.settled>0&&a.lags[1]>0);
            assertTrue(a.depths[0]>0&&a.depths[2]>0);
            double[] before=new double[10*end];
            fill(n,shifted,1,shifted.draws,end,before,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(full,before.length),before,0);
            int issued=0,learned=0,settled=0;
            for(int t=1;t<d.size();t++){
                boolean gap=!d.consecutive(t,1),visible=false;
                if(gap)assertTrue(Double.isNaN(full[t*10]));
                for(int j=t-1;j>=0&&j>=t-8&&d.consecutive(j+1,1);j--)
                    if(d.recordedDrawKnownByR341(j,d.causal.before(t))){visible=true;break;}
                if(!visible){assertTrue(Double.isNaN(full[t*10]));continue;}
                boolean active=Double.isFinite(full[t*10]);
                if(active){
                    issued++;double sum=0;
                    for(int j=0;j<10;j++){double v=full[t*10+j];assertTrue(v>0&&v<1);sum+=v;}
                    assertEquals(1,sum,1.e-12);
                }
                for(int j=t+1;j<d.size()&&j<=t+128&&d.consecutive(j,1);j++)
                    if(d.recordedDrawKnownByR341(t,d.causal.before(j))){
                        learned++;if(active)settled++;break;
                    }
            }
            assertEquals(issued,a.issued);assertEquals(learned,a.learned);assertEquals(settled,a.settled);
            Audit b=new Audit();assertFalse(Arrays.equals(full,run(d,n,Cut.NO_DELAY,b)));
            assertEquals(0,b.late);assertEquals(0,b.lags[1]);
        }
    }
    @Test public void equivariantUnderRelabellingIncludingDelayedAndEvictedContexts(){
        var d=ReceiptMatrixR24Test.mixed(2048,1299,-1,7182);
        int[][] mapping=new int[d.size()][10];
        for(int i=0;i<d.size();i++)for(int j=0;j<10;j++)
            mapping[i][j]=1+(7*(d.draws[i][j]-1)+3)%10;
        var other=d.withDraws(mapping);
        for(String kind:TYPES){
            double[] a=run(d,path(kind),Cut.FULL,null);double[] b=run(other,path(kind),Cut.FULL,null);
            for(int i=0;i<d.size();i++)for(int j=0;j<10;j++)
                assertEquals(a[i*10+j],b[i*10+(7*j+3)%10],0);
        }
    }
    static ReplayDatasetR27 relational(int n,int seed,boolean encounters,int switchAt){
        var base=ReplayDatasetR27.synthetic(n,seed,null);
        int[][] rows=new int[n][];
        for(int i=0;i<n;i++){
            rows[i]=base.draws[i].clone();
            if(i<2)continue;
            int anchor=3;
            int slot=0;
            while(rows[i-2][slot]!=rows[i-1][anchor])slot++;
            int desired=encounters?rows[i-1][slot]:rows[i-2][(slot+(i>=switchAt?7:3))%10];
            for(int j=0;j<10;j++)if(rows[i][j]==desired){
                rows[i][j]=rows[i][0];rows[i][0]=desired;break;
            }
        }
        return base.withDraws(rows);
    }
    @Test public void identifiesUnknownMotionsAndRecoversWhenTheirDirectionChanges(){
        int n=5000;
        for(String kind:TYPES){
            var d=relational(n,4137,kind.equals(ENCOUNTER),2600);
            var a=new Audit();
            double[] x=run(d,path(kind),Cut.FULL,a);
            double[] y=run(d,path(kind),Cut.SOURCE_ONLY,null);
            int first=BoundaryRankR24Test.matched(x,900,2600,d.draws);
            int last=BoundaryRankR24Test.matched(x,3600,n,d.draws);
            int shallow=BoundaryRankR24Test.matched(y,3600,n,d.draws);
            String summary=kind+" "+first+" "+last+" "+shallow;
            System.out.println("TRAIL_SYNTHETIC "+summary);
            assertTrue(summary,first>1470&&last>1200&&last>shallow+500);
            assertTrue(a.leaders[4]+a.leaders[5]+a.leaders[6]+a.leaders[7]>1000);
        }
    }
    @Test public void typedGraphIsRebuiltAtTheLiveBoundaryWithoutCurrentOutcome(){
        var d=CausalRowsR24Test.dataset(1076,-1,1048,1077);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int i=0;i<1075;i++)rows.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],d.draws[i],
                d.openTimeR31[i],d.knownAtR31[i],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        rows.add(new ReplayDatasetR27.Row("PLACEHOLDER",d.ordinals[1075],d.draws[9].clone()));
        var placeholder=ReplayDatasetR27.of(rows);
        try(var f=new FeatureCacheR27(d);var live=new FeatureCacheR27(placeholder)){
            for(String op:TYPES){
                Node n=path(op);
                var p=spec(n);var r=PolicySpecR27.parse(p.fullJson());
                assertEquals(p.policyHash(),r.policyHash());assertEquals(Type.PROB,type(n));
                assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(n));
                assertTrue(CreationBudgetR31.costUnits(p,1)>WORK);
                assertTrue(new BirthGateR27(f,d.size()).checkCandidate(p).ok);
                var forecast=ReplayEvaluatorR27.predictNext(r,live,1);
                var t=ReplayEvaluatorR27.run(p,f,d.draws,1,0,d.size());
                assertFalse(t.skipped[1075]);
                for(int i=0;i<10;i++)assertEquals(t.lastProbs[i],forecast[i],0);
                for(int i=0;i<3;i++)assertEquals(t.k3[3*1075+i],forecast[10+i],0);
                assertEquals(t.act[1075]?1:0,forecast[13],0);
                assertThrows(IllegalArgumentException.class,()->type(op(op,n)));
                assertThrows(IllegalArgumentException.class,()->type(op(op,leaf("trans1"))));
                assertThrows(IllegalArgumentException.class,()->type(op(op,leaf("slot_word",10,1))));
            }
        }
        assertNotEquals(new FormulaMechanismR24(spec(path(OFFSET))).idea,
                new FormulaMechanismR24(spec(path(ENCOUNTER))).idea);
        assertEquals(new FormulaMechanismR24(spec(path(OFFSET))).idea,
                new FormulaMechanismR24(spec(op(OFFSET,leaf("slot_word",2,PermutationWordR24.append(2,3))))).idea);
    }
}
