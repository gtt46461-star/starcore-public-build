package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;

/** Conditional contrasts of two observed movement words. For the relative
 * permutation q, f fixed points and c two-cycles, the character on unordered
 * pairs is choose(f,2)+c. Removing the trivial and standard components gives
 * choose(f,2)+c-f. The oriented edge action has trace choose(f,2)-c. Removing
 * its gradient space gives choose(f,2)-c-(f-1). These are different
 * irreducible representations of S10 (35 and 36 dimensions).
 *
 * Even orthogonal characters need not be orthogonal on actual history.
 * Eliminate the sample intercept, global one-position alignment and focal
 * alignment from BOTH pair probes before they can drive a forecast.
 * No occurrence is multiplied into 45 independent targets. */
final class LagProjectionR24 {
    static final int TERMS=5;
    final int[] q=new int[K],list=new int[TERMS];
    final double[] cross=new double[TERMS*TERMS],counts=new double[TERMS*K];
    final double[] gram=new double[TERMS*TERMS],votes=new double[TERMS*K];
    int samples;
    void clear(){
        samples=0;Arrays.fill(cross,0.);Arrays.fill(counts,0.);
    }
    static int pair(int fixed,int cycles,boolean oriented){
        return fixed*(fixed-1)/2-fixed+(oriented?1-cycles:cycles);
    }
    void features(int at,boolean oriented){
        int fixed=0,cycles=0;
        for(int k=0;k<K;k++){
            int j=q[k];
            if(k==j)fixed++;
            else if(k<j&&q[j]==k)cycles++;
        }
        boolean same=q[at]==at,swap=!same&&q[q[at]]==at;
        list[0]=1;list[1]=fixed-1;list[2]=same?K-1:-1;
        list[3]=pair(fixed,cycles,oriented);
        list[4]=same?fixed-1:swap?(oriented?-1:1):0;
    }
    void add(int at,int index,boolean oriented){
        features(at,oriented);
        for(int j=0;j<TERMS;j++){
            int x=list[j];
            if(x==0)continue;
            counts[j*K+index]+=x;
            for(int i=0;i<=j;i++)cross[j*TERMS+i]+=x*list[i];
        }
        samples++;
    }
    // The row coordinate for the oriented law is pulled through the
    // donor's word and returned through the inverse of today's word.
    // The incidence law uses the physical slot of the anchor.
    void consume(LagWordR24.Coordinates c,int at,int a,int j,int label,boolean oriented){
        int now=a*K,old=j*K;
        for(int k=0;k<K;k++)q[k]=c.back[old+c.permutation[now+k]];
        int v=c.inverse[old+label];
        if(oriented)v=c.back[now+c.permutation[old+v]];
        add(at,v,oriented);
    }
    /** LDL elimination on the sufficient statistics for the donor set.
     * Center the ten output components and normalize by the actual length
     * of each residualized feature. A singular column gives exactly zero.
     * This is a signed design, never an independently calibrated posterior. */
    int project(double[] dst,int offset){
        require(samples>0&&dst.length>=offset+K*TERMS);
        System.arraycopy(cross,0,gram,0,cross.length);
        System.arraycopy(counts,0,votes,0,counts.length);
        int rank=0;
        for(int i=0;i<TERMS;i++){
            double square=gram[i*TERMS+i];
            int first=i*K;
            if(square<=1e-10*Math.max(1.,cross[i*TERMS+i])){
                Arrays.fill(dst,offset+first,offset+first+K,0.);
                continue;
            }
            rank|=1<<i;
            double mean=0.;for(int j=first;j<first+K;j++)mean+=votes[j];
            mean/=K;
            double scale=StrictMath.sqrt(K/square);
            for(int j=first;j<first+K;j++)dst[offset+j]=(votes[j]-mean)*scale;
            for(int k=i+1;k<TERMS;k++){
                double b=gram[k*TERMS+i]/square;
                for(int h=i+1;h<=k;h++)gram[k*TERMS+h]-=b*gram[h*TERMS+i];
                for(int j=0;j<K;j++)votes[k*K+j]-=b*votes[first+j];
            }
        }
        return rank;
    }
}
