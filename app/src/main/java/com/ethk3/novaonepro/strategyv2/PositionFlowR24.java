package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Positions are the vertices. Each known adjacent pair is a directed
 * permutation matrix, never ten independent draws. The two context
 * tensors retain links from earlier positions to the previous draw and
 * the source position of the next winner. A query contracts these
 * tensors against the observed link, centering both marginals exactly.
 * No digit name, winning class, feature cutoff or row ID is a parameter.
 */
final class PositionFlowR24 {
    static final int K=10,W=16;
    static final String[] NAMES={"父式概率","父式名次","流入","流出","有向差",
            "输入输出协方差差值","正反向搬运","位置曲率","转移次序差","跨期路径次序差",
            "一步条件协方差","两步条件协方差","两时距差","路径与协方差外积","逆向搬运残差","目标位回路"};
    static final class Frame {
        int depth;
        final int[] source=new int[K],p=new int[K],q=new int[K],inv=new int[K];
        boolean freeze(OrbitSpectrumR24.Clock clock){
            depth=0;
            int i=clock.t;
            if(!clock.visible(i-1))return false;
            System.arraycopy(clock.d.draws[i-1],0,source,0,K);depth=1;
            if(!clock.visible(i-2))return true;
            permutation(clock.d.draws[i-2],source,p,inv);depth=2;
            if(!clock.visible(i-3))return true;
            permutation(clock.d.draws[i-3],source,q,inv);depth=3;
            return true;
        }
        static void permutation(int[] from,int[] to,int[] move,int[] scratch){
            for(int j=0;j<K;j++)scratch[to[j]-1]=j;
            for(int j=0;j<K;j++)move[j]=scratch[from[j]-1];
        }
    }
    private static final class Context {
        int n;
        final int[] frequency=new int[K*K],winner=new int[K],both=new int[K*K*K];
        void clear(){
            n=0;Arrays.fill(frequency,0);Arrays.fill(winner,0);Arrays.fill(both,0);
        }
        void add(int[] link,int origin){
            n++;winner[origin]++;
            for(int j=0;j<K;j++){
                int ix=K*j+link[j];
                frequency[ix]++;both[K*ix+origin]++;
            }
        }
        void apply(int[] link,double[] result){
            Arrays.fill(result,0.);
            if(n<2)return;
            long total=0;
            for(int j=0;j<K;j++){
                int ix=K*j+link[j];
                total+=frequency[ix];
                for(int k=0;k<K;k++)result[k]+=both[K*ix+k];
            }
            for(int j=0;j<K;j++)result[j]=n*result[j]-total*winner[j];
        }
    }
    final int pos;
    int observations,lag1,lag2;
    final int[] moves=new int[K*K];
    private final int[] shift=new int[K],inverse=new int[K];
    private final Context near=new Context(),far=new Context();
    private final double[] left=new double[K],right=new double[K],rank=new double[K];
    PositionFlowR24(int position){
        if(position<1||position>K)throw new IllegalArgumentException("R24_FLOW_TARGET");
        pos=position-1;
    }
    void clear(){
        Arrays.fill(moves,0);near.clear();far.clear();
        observations=lag1=lag2=0;
    }
    void learn(Frame f,int[] actual){
        if(f.depth==0)return;
        AllocationLossR24.checkPermutation(actual);
        Frame.permutation(f.source,actual,shift,inverse);
        observations++;
        int x=-1;
        for(int j=0;j<K;j++){
            moves[K*j+shift[j]]++;
            if(shift[j]==pos)x=j;
        }
        if(x<0)throw new IllegalStateException("R24_FLOW_LABEL");
        if(f.depth>=2){near.add(f.p,x);lag1++;}
        if(f.depth>=3){far.add(f.q,x);lag2++;}
    }
    private static double order(double[] p,int d){
        int score=0;
        for(int j=0;j<K;j++)score+=p[d]>p[j]?1:p[d]<p[j]?-1:0;
        return score;
    }
    // Center in value order, not digit order. This keeps relabelled
    // forecasts identical even in exact-tie and floating point cases.
    static boolean normalize(double[] x,int offset){
        double low=x[offset],high=low;
        for(int k=1;k<K;k++){low=Math.min(low,x[offset+k]);high=Math.max(high,x[offset+k]);}
        double span=high-low;
        if(!(span>=0.&&Double.isFinite(span)))throw new IllegalStateException("R24_FLOW_INPUT");
        if(span==0.){Arrays.fill(x,offset,offset+K,0.);return false;}
        for(int k=offset;k<offset+K;k++)x[k]=2*((x[k]-low)/span)-1.;
        return true;
    }
    int design(Frame f,double[] p,double[] x){
        Arrays.fill(x,0.);
        for(int k=0;k<K;k++){
            x[k]=p[k];x[K+k]=order(p,k);
        }
        if(f.depth>0){
            for(int i=0;i<K;i++)rank[i]=x[K+f.source[i]-1];
            if(f.depth>=2){
                near.apply(f.p,left);
                for(int i=0;i<K;i++)inverse[f.p[i]]=i;
            }
            if(f.depth>=3)far.apply(f.q,right);
            double scale1=Math.max(1.,(double)lag1*lag1),scale2=Math.max(1.,(double)lag2*lag2);
            for(int j=0;j<K;j++){
                int d=f.source[j]-1;
                x[2*K+d]=moves[K*j+pos];x[3*K+d]=moves[K*pos+j];
                x[4*K+d]=x[2*K+d]-x[3*K+d];
                long commutator=0;double response=0.;
                for(int k=0;k<K;k++){
                    commutator+=(long)moves[K*j+k]*moves[K*pos+k]-(long)moves[K*k+j]*moves[K*k+pos];
                    response+=(moves[K*k+j]-moves[K*j+k])*rank[k];
                }
                x[5*K+d]=commutator;
                x[14*K+d]=response;
                if(f.depth<2)continue;
                int u=f.p[j],v=inverse[j];
                x[6*K+d]=rank[u]-rank[v];x[7*K+d]=rank[u]+rank[v]-2*rank[j];
                x[8*K+d]=moves[K*u+pos]-moves[K*j+inverse[pos]];
                x[10*K+d]=left[j];
                x[15*K+d]=(u==pos?1:0)-(v==pos?1:0);
                if(f.depth<3)continue;
                x[9*K+d]=rank[f.q[u]]-rank[f.p[f.q[j]]];
                x[11*K+d]=right[j];
                x[12*K+d]=left[j]/scale1-right[j]/scale2;
                x[13*K+d]=left[j]*right[pos]-right[j]*left[pos];
            }
        }
        int active=0;
        for(int w=0;w<W;w++)if(normalize(x,K*w))active|=1<<w;
        return active;
    }
}
