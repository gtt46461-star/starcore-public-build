package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelModeR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.*;

/** One target, one complete matching. Keep all fitted quantities needed
 * to settle or reject a late receipt without consulting a later model. */
final class HankelIssueR24 {
    final double[] a=new double[CELLS],b=new double[CELLS];
    final double[] x=new double[DIM],previous=new double[DIM],linear=new double[2];
    final double[] enteredU=new double[DEPTH],enteredV=new double[DEPTH];
    final int[] id=new int[DEPTH];
    boolean hasU,hasV,adjacent,emitted,conditional;
    double initialU,initialV,challenge;
    int time=-1,depth,pending,epoch,mask;
    long seats;
    double seat0,seat1,seat2;
    final HankelWindowsR24.Exposure window=new HankelWindowsR24.Exposure();
    final Law full=new Law(),prior=new Law(),next=new Law();
    boolean prepare(double[] one,double[] two,boolean useFirst,boolean useSecond){
        if(useFirst)System.arraycopy(one,0,a,0,CELLS);else Arrays.fill(a,0.);
        if(useSecond)System.arraycopy(two,0,b,0,CELLS);else Arrays.fill(b,0.);
        project(a);hasU=normalize(a);
        project(b);remove(b,a);remove(b,a);hasV=normalize(b);
        return hasU||hasV;
    }
    static final double SCALE=StrictMath.sqrt(N-1.)/N,LOG_BASE=StrictMath.log(3628800.);
    static final class Law {
        final double[] p=new double[N];
        double u,v,expectedU,expectedV,logZ;
        int k3;
        void copy(Law other){
            u=other.u;v=other.v;expectedU=other.expectedU;expectedV=other.expectedV;
            logZ=other.logZ;k3=other.k3;System.arraycopy(other.p,0,p,0,N);
        }
        double log(double x,double y){return u*x+v*y-logZ;}
        boolean active(){
            double lo=1.,hi=0.;
            for(double q:p){lo=Math.min(lo,q);hi=Math.max(hi,q);}
            return hi-lo>1.e-10;
        }
        int hit(int actual){return (k3>>>actual)&1;}
    }
    static final class Solver {
        private final double[] energy=new double[CELLS],mass=new double[CELLS];
        private final AllocationMassR24 partition=new AllocationMassR24();
        private final int[] order=new int[N];
        private final int target;
        private final boolean separate;
        Solver(int position,boolean separate){
            if(position<1||position>N)throw new IllegalArgumentException("R24_HANKEL_POSITION");
            target=position-1;this.separate=separate;
        }
        // Solve the full permanent with the same pre-outcome tilt for
        // every position. The maximum log ratio of any two cells in a row
        // is bounded by 2 log(10), including all counterfactuals.
        void evaluate(HankelIssueR24 t,Law law,double u,double v){
            double high=0.;
            for(int j=0;j<CELLS;j++){
                double e=energy[j]=SCALE*(u*t.a[j]+v*t.b[j]);
                high=Math.max(high,Math.abs(e));
            }
            double weight=high>StrictMath.log(N)?StrictMath.log(N)/high:1.;
            if(weight!=1.)for(int j=0;j<CELLS;j++)energy[j]*=weight;
            law.u=u*weight;law.v=v*weight;
            law.logZ=partition.infer(energy,mass,separate);
            law.expectedU=SCALE*inner(mass,t.a);law.expectedV=SCALE*inner(mass,t.b);
            System.arraycopy(mass,target*N,law.p,0,N);
            law.k3=AllocationExchangeR24.mask(law.p,order);
        }
    }
}
