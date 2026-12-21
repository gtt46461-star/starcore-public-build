package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Harmonics on the set of all 120 three-slot selections. At overlap r
 * with a reference triple there are C(3,r)*C(7,3-r) possible triples.
 * Orthogonalize 1, r, C(r,2), C(r,3) in that measure. Normalize the new
 * component at r=3 to one. Dimensions 9,35,75: a triple measurement
 * cannot reproduce a marginal or pair measurement under this reference.
 * This is an exact algebraic reference, not an assumed win distribution.
 */
final class ChoiceGeometryR24 {
    static final int FIRST=DrawAlgebraR24.END,BANDS=FIRST+15,END=BANDS+12;
    static final int[] WINDOWS={24,72,240,720};
    static final int PRIOR_WORK=9216,MAX_WORK=PRIOR_WORK+SetMotionR24.WORK;
    private SetMotionR24 motion;
    private static final double[][] AXES={
        {-3./7,1./21,11./21,1},
        {1./7,-1./7,1./7,1},
        {-1./35,1./21,-1./7,1}
    };
    private static final int[][] STEPS={{0},{0,2},{2,0},{0,2,4},{0,2,1,3}};
    private final int[] order=new int[10],slots=new int[3];
    private final int[] histogram=new int[4];
    static double axis(int degree,int overlap){return AXES[degree-1][overlap];}
    private static void emit(double[] dst,int base,int r){
        for(int j=0;j<3;j++)dst[base+j]=(1+AXES[j][r])/10;
    }
    private void aggregate(double[] dst,int base,int n){
        for(int j=0;j<3;j++){
            double total=0;
            for(int r=0;r<=3;r++)total+=histogram[r]*AXES[j][r];
            dst[base+j]=(1+total/n)/10;
        }
    }
    /**
     * The current three numbers are determined by the current forecast.
     * For each fully observed older assignment, inspect the SAME set of
     * three source slots. No choice of a winning slot after the outcome.
     * Each horizon ends at the source and counts actual issue distances,
     * including missing observations. Sparse windows remain unavailable.
     */
    void read(ReplayDatasetR27 d,DrawAlgebraR24.Frame frame,double[] p,double[] x,int end){
        Arrays.fill(x,FIRST,end>END?SetMotionR24.END:END,Double.NaN);
        ReplayEvaluatorR27.top3(p,order);
        for(int i=3;i<10;i++)if(p[order[i]]>=p[order[2]])return;
        int symbols=(1<<order[0])|(1<<order[1])|(1<<order[2]);
        int source=frame.source,selection=0,count=0;
        for(int j=0;j<10;j++)if((symbols&1<<(d.draws[source][j]-1))!=0){
            selection|=1<<j;slots[count++]=j;
        }
        if(count!=3)throw new IllegalStateException("R24_K3_SELECTION");
        for(int j=0;j<STEPS.length;j++){
            int next=0;
            for(int slot:slots){
                int s=slot;for(int step:STEPS[j])s=frame.maps[step][s];
                next|=1<<s;
            }
            emit(x,FIRST+3*j,Integer.bitCount(next&selection));
        }
        if(end>END){
            if(motion==null)motion=new SetMotionR24();
            motion.read(d,source,frame.before,slots,x,end);
        }
        if(end<=BANDS)return;
        Arrays.fill(histogram,0);
        int n=0,k=0;
        long later=d.causal.before(source);
        for(int distance=1;distance<=WINDOWS[WINDOWS.length-1];distance++){
            int t=source-distance;
            if(t<0||!d.consecutive(source,distance))break;
            boolean visible=true;
            if(!d.legacyIdentityR31){
                long at=d.causal.before(t);
                if(at<=0||at>=later)break;
                later=at;
                visible=d.recordedDrawKnownByR341(t,frame.before);
            }
            if(visible){
                int[] row=d.draws[t];
                int r=((symbols>>>(row[slots[0]]-1))&1)+((symbols>>>(row[slots[1]]-1))&1)+
                        ((symbols>>>(row[slots[2]]-1))&1);
                histogram[r]++;n++;
            }
            if(distance==WINDOWS[k]){
                if(n*2>=distance)aggregate(x,BANDS+3*k,n);
                if(BANDS+3*++k>=end||k==WINDOWS.length)break;
            }
        }
    }
}
