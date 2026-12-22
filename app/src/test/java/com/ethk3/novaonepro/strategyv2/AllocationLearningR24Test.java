package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationPolicyR24.*;

/** Controlled matrix laws, never candidates, production labels or future observations. */
public final class AllocationLearningR24Test {
    // A test oracle with no dependency on the learner or its expression parser.
    static int[] maximize(double[] weights){
        int n=1<<N;
        double[] score=new double[n];int[] last=new int[n];
        Arrays.fill(score,Double.NEGATIVE_INFINITY);score[0]=0.;
        for(int used=0;used<n;used++){
            int r=Integer.bitCount(used);
            for(int j=0;j<N;j++)if((used&(1<<j))==0){
                int add=used|(1<<j);
                double trial=score[used]+weights[r*N+j];
                if(trial>score[add]){last[add]=j;score[add]=trial;}
            }
        }
        int[] out=new int[N];int bits=n-1;
        for(int r=N-1;r>=0;r--){
            out[r]=last[bits]+1;bits^=1<<last[bits];
        }
        return out;
    }
    static double[] latent(double[] x,double[] y,int kind){
        double[] z=new double[CELLS];
        for(int i=0;i<N;i++)for(int j=0;j<N;j++){
            int a=i*N+j;
            if(kind==0)z[a]=x[a]*y[a];
            if(kind==1)z[a]=x[a]*x[a];
            if(kind==2||kind==3)for(int u=0;u<N;u++)for(int v=0;v<N;v++)
                z[a]+=x[i*N+u]*y[v*N+u]*(kind==2?x[v*N+j]:y[v*N+j])/CELLS;
        }
        return z;
    }
    static int top(double[] p,int mark){
        int prior=0;if(!Double.isFinite(p[0]))return 0;
        for(int d=0;d<N;d++)if(p[d]>p[mark-1])prior++;
        return prior<3?1:0;
    }
    static final class Trial {
        final int[] full=new int[3],linear=new int[3];
        final String[] start=new String[3];
        int retired,rebuilt,segment;
        @Override public String toString(){
            return Arrays.toString(full)+" linear="+Arrays.toString(linear)
                    +" branches="+Arrays.toString(start)+" retired="+retired+" resegmented="+segment;
        }
    }
    static Trial learn(String role,int kind){return learn(role,kind,false);}
    static Trial learn(String role,int kind,boolean replace){
        int n=1080;var d=ReplayDatasetR27.synthetic(n,18,null);
        int[][] answers=new int[n][N];
        var clock=new OrbitSpectrumR24.Clock(d);
        var full=new AllocationPolicyR24(role,1,Variant.FULL,new Audit());
        var linear=new AllocationPolicyR24(role,1,Variant.NO_WORD,new Audit());
        var result=new Trial();
        var rng=new Random(1075);
        for(int t=0;t<n;t++){
            boolean reset=clock.advance(t);
            full.receive(clock,answers,reset);linear.receive(clock,answers,reset);
            double[] x=AllocationInputR24Test.values(rng),y=AllocationInputR24Test.values(rng);
            project(x);normalize(x);project(y);remove(y,x);normalize(y);
            double[] p=new double[N],q=p.clone();
            Arrays.fill(p,Double.NaN);Arrays.fill(q,Double.NaN);
            full.issue(t,x,y,p,0);linear.issue(t,x,y,q,0);
            int phase=t/360;
            if(t%360==350)result.start[phase]=full.word.code();
            // This answer is computed strictly after both learners have issued.
            double[] z=latent(x,y,kind+(replace&&phase==1?1:0));
            if(!replace&&phase==1)for(int j=0;j<CELLS;j++)z[j]=-z[j];
            answers[t]=maximize(z);
            if(t%360>=120){
                result.full[phase]+=top(p,answers[t][0]);
                result.linear[phase]+=top(q,answers[t][0]);
            }
        }
        result.retired=full.word.dropped;result.rebuilt=full.word.created;
        result.segment=full.history.changes;
        return result;
    }
    @Test public void switchingTheGeneratingOperationMustInduceANewLeadingTerm(){
        for(String law:LAWS){
            int from=PAIR.equals(law)?0:2;
            var shifted=learn(law,from,true);
            System.out.println("CONTROLLED_NEW_LAW "+law+" "+shifted);
            assertTrue(shifted.toString(),shifted.retired>0);
            assertTrue(shifted.toString(),shifted.start[0].startsWith(from==0?"1":"2"));
            assertTrue(shifted.toString(),shifted.start[1].startsWith("0"));
            assertTrue(shifted.toString(),shifted.start[2].startsWith(from==0?"1":"2"));
            for(int i=0;i<3;i++)assertTrue(shifted.full[i]>shifted.linear[i]);
        }
    }
    @Test public void separateLawsLearnDifferentTermsAndReactToReversalWithoutChangingSettings(){
        for(String law:LAWS){
            int from=PAIR.equals(law)?0:2;
            var left=learn(law,from);var right=learn(law,from+1);
            System.out.println("CONTROLLED_ALGEBRA "+law+" "+left+" and "+right);
            assertNotEquals(left.start[0],right.start[0]);
            for(var a:Arrays.asList(left,right)){
                assertTrue(a.rebuilt>0&&a.segment>0);
                for(int t=0;t<3;t++){
                    assertTrue(a.toString(),a.full[t]>a.linear[t]);
                    assertTrue(a.toString(),a.full[t]>120);
                }
            }
        }
    }

    // Reference differentiation computes each edge from the mask itself,
    // independent of the packed schedule and its indexing convention.
    static double reference(double[] x,double[] p){
        int size=1<<N;
        double[] f=new double[size],a=new double[size],w=new double[CELLS];
        double shift=0.;
        for(int off=0;off<CELLS;off+=N){
            double peak=x[off];
            for(int j=0;j<N;j++)peak=Math.max(peak,x[off+j]);
            shift+=peak;
            for(int j=0;j<N;j++)w[off+j]=StrictMath.exp(x[off+j]-peak);
        }
        f[0]=1.;
        for(int m=1;m<size;m++){
            int off=N*(Integer.bitCount(m)-1);
            for(int j=0;j<N;j++)if((m&(1<<j))!=0)f[m]+=f[m^(1<<j)]*w[off+j];
        }
        a[size-1]=1./f[size-1];
        for(int m=size-1;m>0;m--){
            int off=N*(Integer.bitCount(m)-1);
            for(int j=0;j<N;j++)if((m&(1<<j))!=0){
                int prev=m^(1<<j);
                double d=a[m]*w[off+j];
                a[prev]+=d;p[off+j]+=d*f[prev];
            }
        }
        return shift+StrictMath.log(f[size-1]);
    }

    @Test public void normalizationAndAllMarginalsKeepTheirBitsAcrossTargetChanges(){
        var model=new AllocationMassR24();
        var r=new Random(3945721);
        double[] score=new double[CELLS],p=new double[CELLS],row=new double[N];
        for(int trial=0;trial<76;trial++){
            if(trial>0)for(int j=0;j<CELLS;j++)
                score[j]=trial%3==0?(j%11==0?32.:0.):(trial%2==1?32.:.001)*r.nextDouble();
            model.single(score,row,trial%N,false);
            double[] expected=new double[CELLS];
            assertEquals(Double.doubleToLongBits(reference(score,expected)),
                    Double.doubleToLongBits(model.infer(score,p,false)));
            for(int i=0;i<CELLS;i++)assertEquals(Double.doubleToLongBits(expected[i]),Double.doubleToLongBits(p[i]));
        }
    }
}
