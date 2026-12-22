package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Causal predictors. A state predicts a single position for the next
 * permutation. Only a visible successor can settle that prediction. Rebuilds
 * start at the pinned left boundary or the most recent discontinuity.
 *
 * For transport, the class of a new number is its slot in the preceding
 * permutation. For hazards, classes are numbers. All public scores are in
 * number order, before the ordinary policy calibration and K3 selection.
 */
final class PermutationLearnerR24 {
    static final String ROUTE="perm_route", RISK="renewal_odds", SHARE="expert_share", NET="route_mlp";
    static final String ABI="R24_PERMUTATION_STREAM_1";
    static final int WARM=12;
    enum Cut { FULL, NO_UPDATE, NO_ROUTE, NO_RISK, NO_SHARE, NO_NEURAL, NO_CONTEXT, NO_ASSIGNMENT, NO_SPAN_ADAPT }
    private final int target,source;
    private final boolean useRoute,useRisk,useShare;
    private final String law;
    private final Cut cut;
    private final Network network;
    private final TemporalMatrixR24 matrix;
    private int n;
    private int context;
    private final int[] last=new int[10],inverse=new int[10],distance=new int[10],bins=new int[10];
    private final int[] marginal=new int[10],traffic=new int[10],pairs=new int[100],frequency=new int[10];
    private final int[] exposed=new int[12],arrivals=new int[12];
    private final double[] weights=new double[4],route=new double[10],risk=new double[10],base=new double[10];
    private final double[] forecast=new double[10];
    private int adaptations;
    private double movement;
    static boolean supports(String kind){
        return ROUTE.equals(kind)||RISK.equals(kind)||SHARE.equals(kind)||NET.equals(kind)||TemporalMatrixR24.supports(kind);
    }
    // Clock-aware kernels share scoped evaluation and replay, but cannot
    // be simulated by reveal(row, label) without an arrival clock.
    static boolean scoped(String op){return supports(op)||RegimeSwitchR24.OP.equals(op)||ReceiptMatrixR24.supports(op)||ReceiptStreamR24.kind(op);}
    static boolean present(PolicyAstR27.Node node){
        if(BoardProgramR24.kind(node.op)||RankPartitionR24.OP.equals(node.op)||SlateCreditR24.OP.equals(node.op)||RankSurfaceR24.kind(node.op)||ActionSetR24.kind(node.op)||scoped(node.op)||RankTableR24.OP.equals(node.op)||SwitchTreeR24.OP.equals(node.op)||BoundaryRankR24.kind(node.op)||TrajectoryTreeR24.kind(node.op)||SubsetTransportR24.kind(node.op)||OrbitSpectrumR24.kind(node.op)||DrawAlgebraR24.kind(node.op)||ArrivalPathR24.kind(node.op)||RankTransportR24.kind(node.op)||MatrixProgramR24.head(node.op)||TripleRuleR24.kind(node.op)||LagWordR24.kind(node.op)||RelationCircuitR24.kind(node.op)||OrthogonalPathR24.accepts(node.op)||MotionWordR24.kind(node.op)||FlowPolicyR24.kind(node.op)||RankResponseR24.kind(node.op)||EpisodeRankR24.kind(node.op))return true;
        for(PolicyAstR27.Node child:node.kids)if(present(child))return true;
        return false;
    }
    PermutationLearnerR24(String law,int target,int source,Cut cut){
        if(!supports(law)||target<1||target>10||source<1||source>10||cut==null)
            throw new IllegalArgumentException("R24_PERMUTATION_DOMAIN");
        this.target=target-1;this.source=source-1;this.law=law;this.cut=cut;
        useShare=SHARE.equals(law);
        matrix=TemporalMatrixR24.supports(law)?new TemporalMatrixR24(law,this.target,this.source,cut):null;
        useRoute=matrix==null&&!RISK.equals(law);
        useRisk=RISK.equals(law)||useShare;
        network=NET.equals(law)&&cut!=Cut.NO_NEURAL?new Network():null;
        clear();
    }
    void clear(){
        n=0;adaptations=0;movement=0;context=-1;
        Arrays.fill(last,-1);Arrays.fill(inverse,-1);Arrays.fill(distance,0);
        Arrays.fill(marginal,0);Arrays.fill(traffic,0);Arrays.fill(pairs,0);Arrays.fill(frequency,0);
        Arrays.fill(exposed,0);Arrays.fill(arrivals,0);
        Arrays.fill(weights,.25);Arrays.fill(forecast,.1);
        if(network!=null)network.clear();
        if(matrix!=null)matrix.clear();
    }
    private int riskBin(int k){
        // log2(age+1), with a separate stratum for last seen at source.
        int band=Math.min(5,31-Integer.numberOfLeadingZeros(distance[k]+1));
        return band+(last[source]==k?6:0);
    }
    /** Prepare P(y[t] | revealed rows strictly before t). */
    private void predict(){
        if(matrix!=null){matrix.copy(last,forecast);return;}
        if(useRoute){
            // KT smoothing for unconditional slot mass. A short row of the
            // conditional table backs off to that learned mass, not a hard K3.
            double support=context<0?0:traffic[context];
            double prior=StrictMath.sqrt(support+1);
            for(int slot=0;slot<10;slot++){
                double p=(marginal[slot]+.5)/(Math.max(0,n-1)+5.0);
                route[last[slot]]=cut==Cut.NO_ROUTE?p:
                        ((context<0?0:pairs[10*context+slot])+prior*p)/(support+prior);
            }
        }
        if(useRisk){
            double norm=0;
            for(int y=0;y<10;y++){
                int b=bins[y]=riskBin(y);
                // Independent beta-binomial hazards conditioned on exactly
                // one arrival yield normalized odds, not normalized hazards.
                risk[y]=cut==Cut.NO_RISK?1:(arrivals[b]+1.0)/(exposed[b]-arrivals[b]+9.0);
                norm+=risk[y];
            }
            for(int y=0;y<10;y++)risk[y]/=norm;
        }
        if(useShare){
            for(int y=0;y<10;y++){
                base[y]=(frequency[y]+.5)/(n+5.0);
                forecast[y]=weights[0]*base[y]+weights[1]*route[y]+weights[2]*risk[y]+weights[3]*.1;
            }
        }else if(network!=null){
            network.forward(last[target],last[source],context,route,last,forecast);
        }else System.arraycopy(useRoute?route:risk,0,forecast,0,10);
    }
    private double evidence(int i,int y){
        return i==0?base[y]:i==1?route[y]:i==2?risk[y]:.1;
    }
    private void settle(int y){
        if(useShare&&cut!=Cut.NO_SHARE){
            // Fixed-share Bayesian tracking under log loss, with a switching
            // prior. The update is made with the distribution used to predict.
            double sum=0;
            for(int i=0;i<4;i++){
                double w=.98*weights[i]*evidence(i,y)/forecast[y]+.02/4;
                movement+=Math.abs(w-weights[i]);weights[i]=w;sum+=w;
            }
            for(int i=0;i<4;i++)weights[i]/=sum;
        }
        if(network!=null&&context>=0)network.learn(inverse[y],forecast,last);
        if(useRoute){
            int slot=inverse[y];
            marginal[slot]++;
            if(context>=0){pairs[10*context+slot]++;traffic[context]++;}
        }
        if(useRisk){
            for(int k=0;k<10;k++)exposed[bins[k]]++;
            arrivals[bins[y]]++;
        }
        adaptations++;
    }
    /** Draws use external digits 1..10. The internal slot and digit are zero-based. */
    void reveal(int[] draw){
        if(draw==null||draw.length!=10)throw new IllegalArgumentException("R24_PERMUTATION_WIDTH");
        reveal(draw,draw[target]);
    }
    void reveal(int[] draw,int label){
        int used=0;
        if(draw==null||draw.length!=10)throw new IllegalArgumentException("R24_PERMUTATION_WIDTH");
        for(int value:draw){
            if(value<1||value>10||(used&(1<<value))!=0)throw new IllegalArgumentException("R24_PERMUTATION_LABEL");
            used|=1<<value;
        }
        if(label<1||label>10)throw new IllegalArgumentException("R24_TRAINING_LABEL");
        int y=label-1;
        if(cut!=Cut.NO_UPDATE){
            if(matrix!=null)matrix.reveal(draw,inverse,y);
            if(n>0)settle(y);
        }
        context=n==0?-1:inverse[draw[source]-1];
        for(int k=0;k<10;k++){
            distance[k]=k==draw[target]-1?0:distance[k]+1;
            last[k]=draw[k]-1;inverse[last[k]]=k;
        }
        n++;
        if(cut!=Cut.NO_UPDATE){frequency[y]++;predict();}
    }
    void copy(double[] output,int from){
        if(n<WARM)Arrays.fill(output,from,from+10,Double.NaN);
        else System.arraycopy(forecast,0,output,from,10);
    }
    int adaptations(){return adaptations;}
    double weightMotion(){return movement;}
    double layerChange(int layer){return network==null?0:network.change[layer];}
    static void fill(ReplayDatasetR27 data,String kind,int target,int source,Cut cut,double[] output){
        fill(data,kind,target,source,cut,output,data.draws,data.size());
    }
    static void fill(ReplayDatasetR27 data,String kind,int target,int source,Cut cut,double[] output,
                     int[][] labels,int to){
        if(output.length!=data.size()*10||to<0||to>data.size()||labels.length<to)
            throw new IllegalArgumentException("R24_PERMUTATION_SHAPE");
        Arrays.fill(output,to*10,output.length,Double.NaN);
        PermutationLearnerR24 model=new PermutationLearnerR24(kind,target,source,cut);
        for(int i=0;i<to;i++){
            // A single assignment step includes up to 128 Sinkhorn passes.
            // Poll at each reveal without altering the label or reset boundary.
            CooperativeContinuationR26.poll();
            if(data.causal.reset(i))model.clear();
            model.copy(output,i*10);
            if(i+1<to&&data.causal.feedsNext(i))model.reveal(data.draws[i],labels[i][target-1]);
        }
    }

    /**
     * Two-hidden-layer residual classifier. A sparse three-block one-hot
     * input selects rows from E. All layers learn by backpropagating the
     * categorical log loss. Zero output weights start the residual at zero.
     * Feature indices and activations remain fixed until the label arrives.
     */
    static final class Network {
        static final int H=12,K=6;
        final double[] input=new double[30*H], hidden=new double[H*K], output=new double[K*10];
        final double[] a=new double[H],b=new double[K],da=new double[H],db=new double[K],error=new double[10];
        final double[] change=new double[3];
        private int first,second,third,updates;
        void clear(){
            StatsR27.SplitMix r=new StatsR27.SplitMix(0x3bf6edc245213ae7L);
            for(int i=0;i<input.length;i++)input[i]=.64*((r.nextLong()>>>11)*0x1.0p-53-.5);
            for(int i=0;i<hidden.length;i++)hidden[i]=.8*((r.nextLong()>>>11)*0x1.0p-53-.5);
            Arrays.fill(output,0);
            Arrays.fill(change,0);updates=0;
        }
        static double f(double x){return x/(1+Math.abs(x));}
        static double derivative(double value){double d=1-Math.abs(value);return d*d;}
        void forward(int targetDigit,int sourceDigit,int context,double[] prior,int[] last,double[] result){
            if(context<0){System.arraycopy(prior,0,result,0,10);return;}
            first=targetDigit*H;second=(10+sourceDigit)*H;third=(20+context)*H;
            for(int i=0;i<H;i++)a[i]=f(input[first+i]+input[second+i]+input[third+i]);
            for(int j=0;j<K;j++){
                double v=0;
                for(int i=0;i<H;i++)v+=a[i]*hidden[j*H+i];
                b[j]=f(v);
            }
            // softmax(log(prior)+residual) evaluated without a log of a
            // small probability. Projected weights bound |residual| by 12.
            double total=0;
            for(int slot=0;slot<10;slot++){
                double v=0;
                for(int j=0;j<K;j++)v+=b[j]*output[slot*K+j];
                int digit=last[slot];
                total+=result[digit]=prior[digit]*StrictMath.exp(v);
            }
            for(int k=0;k<10;k++)result[k]/=total;
        }
        void gradient(int trueSlot,double[] prediction,int[] last){
            Arrays.fill(db,0);Arrays.fill(da,0);
            for(int slot=0;slot<10;slot++){
                double e=prediction[last[slot]]-(slot==trueSlot?1:0);
                error[slot]=e;
                for(int j=0;j<K;j++)db[j]+=e*output[slot*K+j];
            }
            for(int j=0;j<K;j++){
                db[j]*=derivative(b[j]);
                for(int i=0;i<H;i++)da[i]+=db[j]*hidden[j*H+i];
            }
            for(int i=0;i<H;i++)da[i]*=derivative(a[i]);
        }
        private void adjust(double[] w,int index,double delta,int layer){
            double v=w[index];
            w[index]=Math.max(-2,Math.min(2,v-delta));
            change[layer]+=Math.abs(w[index]-v);
        }
        void learn(int trueSlot,double[] prediction,int[] last){
            // Gradients for earlier layers must be formed before *any* weight changes.
            gradient(trueSlot,prediction,last);
            double rate=.16/StrictMath.sqrt(1+updates++/320.0);
            for(int slot=0;slot<10;slot++)for(int j=0;j<K;j++)
                adjust(output,slot*K+j,rate*error[slot]*b[j],2);
            for(int j=0;j<K;j++)for(int i=0;i<H;i++)
                adjust(hidden,j*H+i,rate*db[j]*a[i],1);
            for(int i=0;i<H;i++){
                double delta=rate*da[i];
                adjust(input,first+i,delta,0);adjust(input,second+i,delta,0);adjust(input,third+i,delta,0);
            }
        }
    }
}
