package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24Test.*;
import static com.ethk3.novaonepro.strategyv2.PathMarketR24.*;
import static com.ethk3.novaonepro.strategyv2.PathTransferR24.*;

public final class PathTransferR24Test {
    // Opaque random bijections interrupted by an assignment mechanism.
    // Neither stage is a scalar contrast at position 4. The second half
    // changes the acting side of a noncommuting permutation.
    static ReplayDatasetR27 lateral(int n){
        var d=ReplayDatasetR27.synthetic(n,231,new int[]{});
        int[][] y=d.draws;
        int[] u=new int[K],v=new int[K],slot=new int[K];
        int[] cross={4,8,3,1,7,2,9,6,0,5};
        for(int t=3;t<n;t++){
            if(t%4==0)continue;
            move(y[t-1],y[t-2],u,slot);
            move(y[t-2],y[t-3],v,slot);
            for(int j=0;j<K;j++)
                y[t][j]=y[t-1][t<n/2?v[u[cross[j]]]:cross[v[u[j]]]];
        }
        return d.withDraws(y);
    }
    @Test public void projectionDropsUniformDirectionsAndIsExactlyReversible(){
        var p=new PathTransferR24(3,10000,new PathTransferR24.Log());
        var field=new Field();var frame=new Frame();
        int[] origin=new int[K],labels=new int[K];
        identity(origin);var random=new Random(3191);
        for(int t=0;t<100;t++){
            shuffle(random,frame.a);shuffle(random,frame.b);frame.complete();field.form(ORDER,frame);
            shuffle(random,labels);for(int j=0;j<K;j++)labels[j]++;
            p.remember(t,field.value,origin,labels);
            for(int h=0;h<H;h++)p.change(t,h,1);
        }
        for(boolean side:new boolean[]{true,false}){
            int[] v=(side?p.left:p.right)[1];
            double[] m=p.fit(v,3.,side);double trace=0.,bound=0.;
            for(int r=0;r<K;r++){
                trace+=m[r*K+r];
                double row=0.,col=0.,norm=0.;
                for(int j=0;j<K;j++){
                    row+=m[r*K+j];col+=m[j*K+r];norm+=Math.abs(m[side?r*K+j:j*K+r]);
                }
                assertEquals(0.,row,1.e-10);assertEquals(0.,col,1.e-10);
                bound=Math.max(bound,norm);
            }
            assertTrue(bound>0.&&bound<=.9900000001);
            assertEquals(0.,trace,1.e-10);
        }
        for(int t=0;t<100;t++)for(int h=0;h<H;h++)p.change(t,h,-1);
        for(int h=0;h<H;h++){assertArrayEquals(new int[CELLS],p.left[h]);assertArrayEquals(new int[CELLS],p.right[h]);}
        assertThrows(IllegalArgumentException.class,()->p.change(98,H-1,-1));
    }
    @Test public void aChangeOfActingSideReordersActualDigitsInsteadOfOnlyRescaling(){
        var d=lateral(8400);var a=new PathMarketR24.Log();
        double[] x=run(d,d.draws,ROW_ORDER,Cut.FULL,a),scalar=run(d,d.draws,ROW_ORDER,Cut.SCALAR,null);
        assertArrayEquals(run(d,d.draws,ORDER,Cut.FULL,null),scalar,0.);
        assertTrue(a.active[H-1]>0);assertTrue(a.spatial.changed>0);
        double early=evidence(d,x,1300,4200)-evidence(d,scalar,1300,4200);
        double late=evidence(d,x,5800,8400)-evidence(d,scalar,5800,8400);
        System.out.println("PROBE transfer fixture only "+early+" "+late+" "+JsonR27.write(a.spatial.record())+" "+Arrays.toString(a.lead));
        assertTrue(early>0.&&late>0.);
        assertTrue(a.spatial.lead[DESTINATION]>0&&a.spatial.lead[ORIGIN]>0);
        assertEquals(a.ready,a.spatial.issued);
        assertTrue(a.spatial.settled<=a.ready&&a.spatial.settled>7000);
        assertFalse(Arrays.equals(x,run(d,d.draws,ROW_ORDER,Cut.NO_COMPETITION,null)));
    }
    @Test public void targetArrivesOnlyAfterBothRoutesHaveBeenFrozen(){
        var d=lateral(1800);int cut=925;
        var altered=d.draws.clone();
        for(int i=cut;i<d.size();i++)altered[i]=d.draws[2];
        for(String law:ROUTED){
            var a=run(d,d.draws,law,Cut.FULL,null);
            var b=run(d,altered,law,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(a,(cut+1)*K),Arrays.copyOf(b,(cut+1)*K),0.);
            assertFalse(Arrays.equals(a,b));
            var changed=d.withDraws(altered);
            var c=run(changed,changed.draws,law,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(a,(cut+1)*K),Arrays.copyOf(c,(cut+1)*K),0.);
            assertFalse(Arrays.equals(a,c));
        }
    }
    @Test public void transportedAndScalarPoliciesHaveSeparateProofs(){
        for(String law:ROUTED){
            var projected=policy(law,1,2);var original=policy(contrast(law),1,2);
            assertNotEquals(projected.policyHash(),original.policyHash());
            var a=new FormulaMechanismR24(projected);var b=new FormulaMechanismR24(original);
            assertEquals(a.idea,b.idea);assertNotEquals(a.strategy,b.strategy);
            assertEquals(a.strategy,new FormulaMechanismR24(policy(law,3,5)).strategy);
            assertTrue(CreationBudgetR31.costUnits(projected,1)>CreationBudgetR31.costUnits(original,1));
            assertTrue(storage(projected.ast)>storage(original.ast));
            assertTrue(BirthGateR27.candidateContract(projected).ok);
        }
    }
}
