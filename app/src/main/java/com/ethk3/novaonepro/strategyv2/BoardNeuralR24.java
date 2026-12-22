package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * Fit one neural assignment per draw. A row-normalised AtomNet head
 * on its own makes ten independent suggestions that can compete for
 * the same digit. Infer ten marginals under the single-use constraint.
 * Score a proposal from its own publication and causal history only.
 */
final class BoardNeuralR24 extends BoardAssignmentR24 {
    static final String OP="field_atomnet",ABI="ATOMNET_COMPLETE_MATCHING_1";
    // The original pure-history law indices remain immutable. A model
    // consumer has its own wire code, including inside a blend or readout.
    static final int CODE=32,ALL=(1<<K)-1;
    static boolean encoded(String op,int[] v){
        if(OP.equals(op))return true;
        if(BoardPreferenceR24.OP.equals(op))return v.length==3&&BoardPreferenceR24.law(v[2])==CODE;
        return BoardBlendR24.OP.equals(op)&&v.length==BoardBlendR24.WIDTH&&(v[1]==CODE||v[5]==CODE);
    }
    static boolean member(PolicyAstR27.Node n){return encoded(n.op,n.ints);}
    static boolean read(FeatureCacheR27 f,int t,double[] target){
        if(f==null||t<=0||t>=f.data.size()||!f.data.consecutive(t,1))return false;
        long version=f.modelSourceVersion();
        ModelSurfaceProviderR30.Surface ref=null;
        for(int i=0;i<K;i++){
            var s=f.boardSurfaceR24(t,i+1);
            if(s==null||s.featureThroughOrdinal!=f.data.ordinals[t-1])return false;
            if(ref==null)ref=s;
            else if(!same(ref,s))return false;
            // Row preparations may differ by milliseconds. Each original
            // separately passes its own feature, publication and PIT checks.
            if(target!=null)s.copyProbabilities(target,i*K);
        }
        return version==f.modelSourceVersion();
    }
    static boolean same(ModelSurfaceProviderR30.Surface a,ModelSurfaceProviderR30.Surface b){
        return a.modelHash.equals(b.modelHash)&&a.historyHash.equals(b.historyHash)&&
                a.targetOrdinal==b.targetOrdinal&&a.trainedThroughOrdinal==b.trainedThroughOrdinal&&
                a.modelAvailableAt==b.modelAvailableAt&&a.featureThroughOrdinal==b.featureThroughOrdinal&&
                a.featureAvailableAt==b.featureAvailableAt&&a.deadlineAt==b.deadlineAt;
    }
    static boolean available(IdeaFamilyR27.Context ctx){
        if(ctx==null||ctx.evaluation==null)return false;
        var c=ctx.evaluation;
        // Availability is a training input. Never peek at the tail of
        // SELECT to decide whether to generate a neural candidate.
        long version=c.cache.modelSourceVersion();
        for(int t=c.split.trainTo-1;t>=Math.max(1,c.split.trainFrom);t--){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(read(c.cache,t,null))return version==c.cache.modelSourceVersion();
        }
        return false;
    }

    static final int D=1+3*4,DERIV=D*CELL;
    static final class Evidence {
        final float[] features=new float[DERIV+CELL];
        int clock=-1;
    }
    final double[] source=new double[CELL],delta=new double[CELL],corr=new double[CELL];
    final double[] sum=new double[D],squares=new double[D],gradient=new double[D],weights=new double[D];
    final double[] keep=new double[D];
    int last=-1,loaded=-1;
    BoardNeuralR24(){
        for(int x=0;x<D;x++)keep[x]=StrictMath.log(.5)/SPANS[x==0?SPANS.length-1:(x-1)/3];
    }
    boolean load(FeatureCacheR27 f,int t){
        loaded=read(f,t,source)?t:-1;
        return loaded==t;
    }
    void age(int t){
        if(t<last)throw new IllegalStateException("ATOMNET_BOARD_TIME");
        if(last>=0&&t>last)for(int x=0;x<D;x++){
            double factor=StrictMath.exp((t-last)*keep[x]);
            sum[x]*=factor;squares[x]*=factor;
        }
        last=t;
    }
    /** Signed length-three paths M H' M. Row and column biases do not
     * count as interactions. The two end points are the frozen neural
     * field, the central edge is one of four past transport kernels. */
    void path(double[] history,int off){
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double v=0.;
            for(int k=0;k<K;k++)v+=delta[i*K+k]*(history[off+j*K+k]-.1);
            corr[i*K+j]=v;
        }
    }
    @Override void score(Ticket q,double[] p){
        if(loaded!=q.issued||q.issued<0)throw new IllegalStateException("ATOMNET_BOARD_SOURCE");
        if(q.order==null)q.order=new BoardOrderR24.Receipt();
        if(q.neural==null)q.neural=new Evidence();
        var a=q.order;
        a.issued=q.neural.clock=q.issued;loaded=-1;
        age(q.issued);
        var x=q.neural.features;
        for(int edge=0;edge<CELL;edge++){
            // The log head supplies an initial generative model. Its
            // effective temperature can subsequently shrink or reverse.
            x[edge]=(float)StrictMath.log(Math.max(1.e-9,K*source[edge]));
            delta[edge]=source[edge]-.1;
        }
        for(int h=0;h<SPANS.length;h++){
            int off=h*CELL,base=(1+3*h)*CELL;
            path(q.predictions,off);
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int e=i*K+j;double walk=0.;
                for(int k=0;k<K;k++)walk+=corr[i*K+k]*delta[k*K+j];
                double z=StrictMath.log(Math.max(1.e-9,K*q.predictions[off+e]));
                x[base+e]=(float)z;
                x[base+CELL+e]=(float)(z*StrictMath.tanh(x[e]));
                x[base+2*CELL+e]=(float)StrictMath.tanh(K*K*walk);
            }
        }
        for(int j=0;j<D;j++)weights[j]=sum[j]/StrictMath.sqrt(1.+squares[j])/(j==0?1.:SPANS.length);
        for(int e=0;e<CELL;e++){
            double eta=x[e];
            for(int j=0;j<D;j++)eta+=x[j*CELL+e]*weights[j];
            double h=StrictMath.tanh(eta/4.);
            potential[e]=StrictMath.exp(4.*h);
            x[DERIV+e]=(float)(1.-h*h);
        }
        project(a,p);
    }
    @Override void reveal(Ticket q,int[] y,int t){
        if(q.masks[0]==0)return;
        if(q.neural==null||q.neural.clock!=q.issued)throw new IllegalStateException("ATOMNET_BOARD_RECEIPT");
        var a=q.order;
        accept(q,a,y,t);
        age(t);
        float[] x=q.neural.features;
        Arrays.fill(gradient,0.);
        for(int e=0;e<CELL;e++){
            double innovation=((y[e/K]==1+e%K?1.:0.)-a.forecast[e])*x[DERIV+e];
            for(int j=0;j<D;j++)gradient[j]+=innovation*x[j*CELL+e];
        }
        // One whole-draw derivative per feature, even on abstentions.
        // Delayed labels update the old issued forecast, never a refit.
        for(int j=0;j<D;j++){
            double g=gradient[j];
            if(Math.abs(g)<1.e-12)continue;
            if(squares[j]==0)learned++;
            double w=StrictMath.exp((t-q.issued-1)*keep[j]);
            sum[j]+=w*g;squares[j]+=w*g*g;
        }
        updates++;a.issued=q.neural.clock=-1;
    }
}
