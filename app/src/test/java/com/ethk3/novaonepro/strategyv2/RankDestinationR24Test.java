package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankDestinationR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.ScopedScoresR31;

public final class RankDestinationR24Test {
    // Independent orders, with a planted non-additive slot/rank law.
    // An intervention can reverse the diagonal. The labels are complete
    // assignments. Only the current rank vector is supplied as an input.
    static final class Fixture {
        final ReplayDatasetR27 d;
        final double[] x;
        Fixture(int n,int switchAt){
            var source=ReplayDatasetR27.synthetic(n,88232,null);
            var random=new StatsR27.SplitMix(32313);
            int[][] rows=new int[n][K];
            x=new double[n*K];
            for(int t=0;t<n;t++){
                int[] order=source.draws[t];
                int[] y=rows[t];
                for(int i=0;i<K;i++){x[t*K+order[i]-1]=K-i;y[i]=i+1;}
                for(int i=K;i>1;i--){
                    int k=random.nextInt(i),z=y[i-1];y[i-1]=y[k];y[k]=z;
                }
                if(t==0)continue;
                int choose=-1,names=0;
                for(int i=0;i<K;i++){
                    int slot=t>=switchAt?K-1-i:i;
                    if(rows[t-1][slot]==order[i]&&random.nextInt(++names)==0)choose=order[i];
                }
                for(int j=1;j<K;j++)if(y[j]==choose){y[j]=y[0];y[0]=choose;break;}
            }
            d=source.withDraws(rows);
        }
    }
    static double[] run(ReplayDatasetR27 d,double[] x,int[][] y,int stop,Cut cut,Audit log){
        double[] p=new double[d.size()*K];
        try(var f=ScopedScoresR31.legacy(x)){RankDestinationR24.fill(d,1,f,y,stop,p,cut,log);}
        return p;
    }
    @Test public void learnsAnInteractionAndRecoversAfterItsDirectionChanges(){
        int n=4700,middle=2300;
        var f=new Fixture(n,middle);
        var audit=new Audit();
        var p=run(f.d,f.x,f.d.draws,n,Cut.FULL,audit);
        var proposed=run(f.d,f.x,f.d.draws,n,Cut.NO_GATE,null);
        var old=run(f.d,f.x,f.d.draws,n,Cut.FROZEN,null);
        var marginal=run(f.d,f.x,f.d.draws,n,Cut.NO_INTERACTION,null);
        for(int start:new int[]{1200,3600}){
            int protectedHits=BoundaryRankR24Test.matched(p,start,start+1000,f.d.draws);
            int hits=BoundaryRankR24Test.matched(proposed,start,start+1000,f.d.draws);
            int raw=BoundaryRankR24Test.matched(old,start,start+1000,f.d.draws);
            int lower=BoundaryRankR24Test.matched(marginal,start,start+1000,f.d.draws);
            System.out.println("PLANTED_DESTINATION "+start+" "+hits+" protected="+protectedHits+" raw="+raw+" withoutJoint="+lower);
            assertTrue(protectedHits>raw);
            assertTrue(hits+"/"+raw+"/"+lower,hits>=500&&hits>=raw+120&&hits>=lower+100);
        }
        assertEquals(n-3,audit.issued);assertEquals(audit.issued-1,audit.settled);assertEquals(1,audit.open);
        assertTrue(audit.switched>0&&audit.gate.saved>audit.gate.lost);
        assertTrue(audit.axes[0]>0&&audit.active[5]>0&&audit.active[6]==0);
        for(int t=3;t<n;t++){
            double total=0.;
            for(int j=0;j<K;j++){double a=p[t*K+j];assertTrue(a>0.&&a<1.);total+=a;}
            assertEquals(1.,total,1.e-11);
        }
    }
    @Test public void delayedReceiptsCannotChangePastTicketsOrDoubleCountWindows(){
        int n=1291;
        var d=ReceiptMatrixR24Test.mixed(n,691,-1,112);
        var x=new SwitchTreeR24Test.Fixture(n,736).a;
        var audit=new Audit();
        var p=run(d,x,d.draws,n,Cut.FULL,audit);
        assertTrue(audit.receipt().toString(),audit.delayed>0&&audit.expired>0&&audit.resets>0);
        assertEquals(audit.issued,audit.settled+audit.expired+audit.open);
        for(int j=0;j<H;j++)assertTrue(audit.active[j]>=audit.paid[j]&&audit.paid[j]<=audit.onTime);
        int from=803;
        int[][] y=d.draws.clone();Arrays.fill(y,from,n,null);
        var shorter=run(d,x,y,from,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(p,from*K),Arrays.copyOf(shorter,from*K),0.);
        for(int q=from*K;q<n*K;q++)assertTrue(Double.isNaN(shorter[q]));
    }
    @Test public void projectionUsesCompetingRowsAndFlatParentsCannotInventAnOrder(){
        double[] m=new double[K*K];Arrays.fill(m,1.);
        m[K]=400;balance(m);
        assertTrue(m[0]<m[1]/2.);
        for(int j=0;j<K;j++){
            double sum=0.;
            for(int i=0;i<K;i++)sum+=m[i*K+j];
            assertEquals(1.,sum,1.e-12);
        }
        var d=ReplayDatasetR27.synthetic(628,1102,null);
        var log=new Audit();
        for(double value:run(d,new double[K*d.size()],d.draws,d.size(),Cut.FULL,log))assertTrue(Double.isNaN(value));
        assertEquals(d.size(),log.skipped);assertEquals(0,log.issued);
        assertThrows(IllegalArgumentException.class,()->PolicyAstR27.type(PolicyAstR27.op(OP,PolicyAstR27.constant(1))));
        var p=RetiredQuestionR24Test.base(.5);var s=p.withAst(PolicyAstR27.op(OP,p.ast),p.meta);
        assertTrue(new FormulaMechanismR24(s).substantive);
        assertNotEquals(new FormulaMechanismR24(s).idea,new FormulaMechanismR24(p).idea);
        assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(s.ast));
        assertTrue(CreationBudgetR31.costUnits(s,10)>=10L*WORK+CreationBudgetR31.costUnits(p,10));
        assertEquals(s.ast,PolicySpecR27.parse(s.fullJson()).ast);
    }
}
