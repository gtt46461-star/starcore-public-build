package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/**
 * Exposure geometry for observer scheduling only. Each H_SELECT issue is
 * a separate ten-position permutation. Conditional on both *prior* K3
 * decisions, under a uniform reference the common hit probability is
 * k/10 on the same row and (9-k)/90 on different rows, k=intersection.
 * Subtract .09 and divide by .21 to obtain a Gram entry. Exposures on
 * disjoint dates are orthogonal. No realized hit is a feature here.
 */
final class BoardCoverageR24 {
    static final String ABI="K3_PERMUTATION_EXPOSURE_1";
    private BoardCoverageR24(){}

    static final class Exposure {
        private final short[] claim;
        final int n;
        Exposure(short[] decisions){
            claim=decisions.clone();
            int a=0;
            for(int x:claim){
                if(x==0||x==-1)continue;
                if(x<0||(x>>>11)<1||(x>>>11)>10||(x&1024)!=0||Integer.bitCount(x&1023)!=3)
                    throw new IllegalArgumentException("R24_EXPOSURE_DECISION");
                a++;
            }
            if(a==0)throw new IllegalArgumentException("R24_EXPOSURE_EMPTY");
            n=a;
        }
        static Exposure freeze(EvolutionLoopR27.Member m,EvalContextR27 c){
            short[] a=new short[c.split.selectSize()];
            String actual=ObserverTrajectoryR24.signature(m,c,a);
            if(actual==null||!actual.equals(m.selectActionsR24))
                throw new IllegalStateException("R24_EXPOSURE_INPUT_CHANGED");
            var out=new Exposure(a);
            if(out.n!=m.stabilityR24.acts)throw new IllegalStateException("R24_EXPOSURE_ACTIONS");
            return out;
        }
        double similarity(Exposure other,BooleanSupplier cancelled){
            if(claim.length!=other.claim.length)throw new IllegalArgumentException("R24_EXPOSURE_CALENDAR");
            long sum=0;
            for(int i=0;i<claim.length;i++){
                if((i&255)==0){
                    if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new CancellationException();
                    CooperativeContinuationR26.poll();
                }
                int a=claim[i],b=other.claim[i];
                if(a<=0||b<=0)continue;
                int overlap=Integer.bitCount(a&b&1023);
                sum+=(a>>>11)==(b>>>11)?9*(10*overlap-9):9-10*overlap;
            }
            return sum/(189.*StrictMath.sqrt((long)n*other.n));
        }
    }
    /**
     * Compute residual variance relative to the already seated directions,
     * including redundancy explained only by a combination of several.
     * The first pass admits a direction when its unexplained component
     * is at least as large as its projection. Rank, then backfill from
     * deferred members in the SAME quality band before changing bands.
     * Conditioning is bounded by the physical concurrent observer budget.
     */
    static final class Basis {
        final int limit=RuntimeR27.OBSERVE_CAP;
        final List<Exposure> set=new ArrayList<>();
        private final double[][] lower=new double[limit][limit];
        private final double[] scratch=new double[limit];
        private Exposure ready;
        double measure(Exposure e,BooleanSupplier cancelled){
            ready=null;
            int n=set.size();
            if(n>=limit)throw new IllegalStateException("R24_EXPOSURE_SLOTS");
            double remain=1.;
            for(int i=0;i<n;i++){
                double z=e.similarity(set.get(i),cancelled);
                for(int j=0;j<i;j++)z-=lower[i][j]*scratch[j];
                double a=scratch[i]=z/lower[i][i];
                remain-=a*a;
            }
            if(!(remain>=-1e-8&&remain<=1.))throw new IllegalStateException("R24_EXPOSURE_GEOMETRY");
            if(remain>=.5-1e-12){
                scratch[n]=StrictMath.sqrt(remain);ready=e;
            }
            return Math.max(0.,remain);
        }
        boolean independent(Exposure e,BooleanSupplier cancelled){
            measure(e,cancelled);return ready!=null;
        }
        // The reservation and trajectory checks can still reject a row.
        // Do not install its direction until the slot is actually taken.
        void commit(Exposure e){
            if(e==null||ready!=e)throw new IllegalStateException("R24_EXPOSURE_NOT_ACCEPTED");
            int n=set.size();System.arraycopy(scratch,0,lower[n],0,n+1);
            set.add(e);ready=null;
        }
    }
}
