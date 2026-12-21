package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24.Cut;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.N;
import static com.ethk3.novaonepro.strategyv2.HankelIssueR24.SCALE;

public final class HankelConditionalR24Test {
    private static double minor(double[] e,int omit,int row,int used){
        if(row==omit)return minor(e,omit,row+1,used);
        if(row==N)return 1.;
        double mass=0.;
        for(int j=0;j<N;j++)if((used&(1<<j))==0)
            mass+=StrictMath.exp(e[N*row+j])*minor(e,omit,row+1,used|(1<<j));
        return mass;
    }
    private static HankelIssueR24 random(Random r){
        var f=new HankelIssueR24();double[] one=new double[N*N],two=new double[N*N];
        for(int j=0;j<N*N;j++){one[j]=r.nextGaussian();two[j]=r.nextGaussian();}
        assertTrue(f.prepare(one,two,true,true));return f;
    }
    @Test public void exactNineRowMinorAndConditionalLiftAgreeWithBruteForce(){
        int target=6;
        var f=random(new Random(132424));
        var head=new HankelConditionalR24(target,Cut.FULL);
        var origin=f.window.initial;
        new HankelIssueR24.Solver(target+1,false).evaluate(f,origin,2.1,-.9);
        assertEquals(2,head.prepare(f));
        var p=origin.p.clone();var e=new double[N*N];
        for(int j=0;j<e.length;j++)e[j]=SCALE*(origin.u*f.a[j]+origin.v*f.b[j]);
        double[] raw=new double[N],cost=new double[N];double sum=0.;
        for(int y=0;y<N;y++){
            double h=minor(e,target,0,1<<y);
            cost[y]=StrictMath.log(h);sum+=raw[y]=StrictMath.exp(e[N*target+y])*h;
        }
        double mean=0.,slope=0.,width=0.;
        for(int j=0;j<N;j++){
            assertEquals(raw[j]/sum,p[j],2.e-12);
            mean+=p[j]*cost[j];slope+=p[j]*head.direct[j]*cost[j];
            width+=p[j]*head.direct[j]*head.direct[j];
        }
        double scale=0.;
        for(int j=0;j<N;j++){
            cost[j]-=mean+slope/width*head.direct[j];
            scale+=cost[j]*cost[j]*p[j];
        }
        for(int j=0;j<N;j++)assertEquals(cost[j]/StrictMath.sqrt(scale),head.other[j],2.e-10);
        assertEquals(0.,HankelConditionalR24.dot(head.direct,head.other,p),1.e-10);
        head.evaluate(f,f.full,0.,0.);assertArrayEquals(p,f.full.p,0.);
        head.evaluate(f,f.full,3.75,-2.5);
        double total=0.;
        for(int j=0;j<N;j++){
            total+=f.full.p[j];
            assertEquals(f.full.p[j]/p[j],StrictMath.exp(f.full.log(head.direct[j],head.other[j])),1.e-12);
        }
        assertEquals(1.,total,1.e-14);
        assertArrayEquals(p,origin.p,0.);
        assertThrows(IllegalArgumentException.class,()->head.evaluate(f,origin,1.,0.));
        for(Cut cut:new Cut[]{Cut.NO_SITE,Cut.NO_MINOR,Cut.NO_ASSIGNMENT}){
            var reduced=new HankelConditionalR24(target,cut);
            assertEquals(1,reduced.prepare(f));
            assertArrayEquals(new double[N],cut==Cut.NO_SITE?reduced.direct:reduced.other,0.);
        }
    }
    @Test public void nullProposalChangesObjectiveWithoutBackdatingOrInheritingEvidence(){
        int count=992;
        var data=ReplayDatasetR27.synthetic(count,61,null);
        var clock=new OrbitSpectrumR24.Clock(data);
        var a=new HankelProgramR24(true,6,count,Cut.FULL);
        var b=new HankelProgramR24(true,6,count,Cut.NO_CONDITIONAL);
        var noise=new Random(878531);
        int[][] labels=new int[count][N];
        var x=new double[N];var y=new double[N];
        for(int t=0;t<count;t++){
            boolean reset=clock.advance(t);a.receive(clock,labels,reset);b.receive(clock,labels,reset);
            var f=random(noise);
            a.issue(t,f.a,f.b,x,0);b.issue(t,f.a,f.b,y,0);
            if(a.head.switches==0)assertArrayEquals(x,y,0.);
            if(a.conditional){
                assertTrue(a.rejected+a.parked+a.unresolved>0);
                assertTrue(a.head.exams==0||a.head.proposals>0);
            }
            for(int j=0;j<N;j++){
                int k=noise.nextInt(j+1);
                labels[t][j]=labels[t][k];labels[t][k]=j+1;
            }
        }
        a.verify();b.verify();
        var h=a.head;
        assertTrue(h.summary().toString(),h.switches>1&&h.rankTwo>70&&h.proposals>0&&h.exams>0&&h.declined+a.localExpired>0);
        assertEquals(0,b.head.inputs);assertEquals(0,b.head.switches);
        assertTrue(a.unresolved>0&&a.parked>0&&a.additional>0&&a.continued==0);
        assertEquals(0,h.selected);assertEquals(0,h.applied);
    }
}
