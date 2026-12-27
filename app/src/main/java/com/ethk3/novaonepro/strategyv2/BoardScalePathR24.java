package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.*;

/**
 * Compare disjoint collections of directed movements. The older block
 * ends before the more recent block. No missing draw is manufactured.
 * Project the two matrices onto the zero-marginal space before measuring
 * a two-step passage through every possible intermediate site.
 */
final class BoardScalePathR24 {
    static final String VERSION="ORDINAL_BRIDGE_1";
    static final long COST=49152L;
    static final int DIM=F+2;
    static boolean active(PolicyAstR27.Node n){return direct(n)&&n.ints[1]>=TAG;}
    static int armsWithPath(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return armsWithPath(BoardBlendR24.arm(n,0))+armsWithPath(BoardBlendR24.arm(n,1));
        return active(n)?1:0;
    }
    static long cost(PolicyAstR27.Node n){
        return BoardJourneyR24.arms(n)*BoardJourneyR24.COST+armsWithPath(n)*(COST-BoardJourneyR24.COST);
    }
    static long extra(int peak){return 12L*1024*(peak+3L)+(16L<<10);}
    final double[] left=new double[K*K],right=new double[K*K];
    void features(Window all,Window recent,int[] latest,double[] x,int offset){
        int n=all.count-recent.count,m=recent.count;
        if(n<0)throw new IllegalStateException("R24_PATH_WINDOWS");
        if(n==0||m==0)return;
        if(BoardMathR35.AVAILABLE){
            BoardMathR35.bridge(n,m,latest,all.flow,recent.flow,x,offset);
            return;
        }
        featuresJava(all,recent,latest,x,offset);
    }
    void featuresJava(Window all,Window recent,int[] latest,double[] x,int offset){
        int n=all.count-recent.count,m=recent.count;
        double old=1./StrictMath.sqrt(n),now=1./StrictMath.sqrt(m);
        for(int i=0;i<K*K;i++){
            left[i]=(all.flow[i]-recent.flow[i]-.1*n)*old;
            right[i]=(recent.flow[i]-.1*m)*now;
        }
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double forward=0.,reverse=0.;
            for(int mid=0;mid<K;mid++){
                forward+=left[i*K+mid]*right[mid*K+j];
                reverse+=right[i*K+mid]*left[mid*K+j];
            }
            int dst=offset+DIM*(j*K+latest[i]-1)+F;
            x[dst]=(forward+reverse)*.5;
            x[dst+1]=(forward-reverse)*.5;
        }
    }

    /**
     * Fit the adjustment only from past pairs with the same issue, target
     * and horizon. Even if it is not used we retain and grade the feasible
     * full proposal after reveal. A suppressed fit can therefore recover.
     * For tangent matrix D and random permutation Y, Var(<Y,D>) is
     * ||D||^2/9. Use at least this amount of variation per whole draw.
     * The subtraction is shrinkage, not a statistical certification.
     */
    static final class Credit {
        double product,energy,variability;
        int proposed,applied;
        void age(double retention){
            product*=retention;energy*=retention;variability*=retention*retention;
        }
        double fraction(){
            if(!(energy>0.)||!(product>0.))return 0.;
            return Math.max(0.,Math.min(1.,(product-StrictMath.sqrt(variability))/energy));
        }
        void settle(double dot,double square,double used,double w){
            if(!(square>0.))return;
            proposed++;
            if(used>0.)applied++;
            product+=w*dot;energy+=w*square;
            variability+=w*w*Math.max(dot*dot,square/(K-1));
        }
    }
}
