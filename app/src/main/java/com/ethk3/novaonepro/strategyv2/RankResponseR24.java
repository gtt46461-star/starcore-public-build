package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Predict the conditional distribution of the winning rank in a frozen
 * parent's own coordinates. A change of slope, a U-shaped confidence
 * response and a reversal of two ranks are different fitted effects.
 * All rank outcomes are observed, including holds. Predictions are saved
 * before waiting for their result. Neither exposure nor profit is an input.
 */
final class RankResponseR24 {
    static final String OP="rank_response",TIME="response_time",ORDER="response_order",
            ABI="R24_CONDITIONAL_RANK_RESPONSE_1";
    static final int WORK=8192,BYTES=320*1024,WAIT=128;
    private static final int K=10,P=12;
    private static final int[] HALF={32,224,1568};
    private static final int H=HALF.length,E=H+2;
    static boolean kind(String s){return OP.equals(s)||TIME.equals(s)||ORDER.equals(s);}
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(Node x:n.kids)if(present(x))return true;
        return false;
    }
    static boolean diagnostic(Node n){
        if(n==null)return false;
        if(ORDER.equals(n.op)||TIME.equals(n.op))return true;
        for(Node k:n.kids)if(diagnostic(k))return true;
        return false;
    }
    // ORDER changes only the assignment of the original probability bins.
    // Rescore *that* readout, with the live digit tie breaker. An unprojected
    // regression vector may suggest impossible top-three masks across ties.
    static int pureOrder(double[] base,int[] original,int[] desired,double[] forecast,int[] top){
        for(int i=0;i<K;i++)forecast[original[desired[i]]]=base[original[i]];
        ReplayEvaluatorR27.top3(forecast,top);
        int digits=mask(top),ranks=0;
        for(int i=0;i<K;i++)if((digits&(1<<original[i]))!=0)ranks|=1<<i;
        return ranks;
    }
    static String validate(Node n){
        String invalid=BranchUpdateR24.validate(n);
        if(invalid!=null)return invalid;
        if(present(n.kids[0])||n.kids[0].modelPositions!=0)return "TYPE:RESPONSE_RECURSIVE_SOURCE";
        return null;
    }
    static Node wrap(PolicySpecR27 baseline,double tau,String arm){
        if(!kind(arm))throw new IllegalArgumentException("R24_RESPONSE_ARM");
        Node n=op(arm,baseline.ast,constant(tau),constant(baseline.lr),constant(baseline.lr==0?0:baseline.forget));
        String failure=validate(n);
        if(failure!=null)throw new IllegalArgumentException(failure);
        return n;
    }
    enum Cut {FULL, ORDER, TIME, BASE, NO_SHAPE, NO_STREAM, NO_CREDIT, NO_PROOF, NO_TIMING_GUARD, SINGLE_LOSS, FROZEN}
    static final class Audit {
        int valid,issued,learned,late,expired,restarts,reranked,swaps,unavailable;
        int[] leads=new int[E];
        int revised,withheld,retimed,retained;
        double logGain,logScore,baseLogScore;
    }
    private static final class Ticket {
        final double[] x=new double[P],base=new double[K],scores=new double[E*K],forecast=new double[K],published=new double[K];
        final int[] order=new int[K];
        int t,proposed;
        double baseMass,newMass,oldArea,difference;
    }

    /**
     * Weighted ridge regression on centered category indicators. Solve one
     * positive definite system for all ten possible labels. Decay moments
     * in issue time, including gaps between scored rows. A late draw buys
     * only its remaining weight. No target-dependent feature is recomputed.
     */
    private static final class Model {
        final int half;
        final double[] gram=new double[P*P],xy=new double[P*K],l=new double[P*P],v=new double[P];
        int last=-1;
        Model(int h){half=h;}
        void clear(){last=-1;Arrays.fill(gram,0);Arrays.fill(xy,0);}
        double decay(int gap){return gap==0?1:StrictMath.pow(.5,gap/(double)half);}
        void advance(int now){
            if(last==now)return;
            if(now<last)throw new IllegalStateException("R24_RESPONSE_TIME");
            if(last>=0){
                double w=decay(now-last);
                for(int j=0;j<gram.length;j++)gram[j]*=w;
                for(int j=0;j<xy.length;j++)xy[j]*=w;
            }
            last=now;
        }
        void observe(double[] x,double[] y,double w){
            for(int j=0;j<P;j++){
                double a=w*x[j];
                for(int k=0;k<=j;k++)gram[j*P+k]+=a*x[k];
                for(int k=0;k<K;k++)xy[j*K+k]+=a*y[k];
            }
        }
        void predict(double[] x,double[] output,int base){
            for(int j=0;j<P;j++){
                double z=x[j];
                for(int k=0;k<=j;k++){
                    double a=gram[j*P+k];
                    // The intercept shrinks to a uniform rank. Put stronger
                    // regularization on shape and stream interactions.
                    if(j==k)a+=j==0?32:96;
                    for(int m=0;m<k;m++)a-=l[j*P+m]*l[k*P+m];
                    l[j*P+k]=j==k?StrictMath.sqrt(a):a/l[k*P+k];
                    if(k<j)z-=l[j*P+k]*v[k];
                }
                v[j]=z/l[j*P+j];
            }
            for(int j=P-1;j>=0;j--){
                double a=v[j];
                for(int k=j+1;k<P;k++)a-=l[k*P+j]*v[k];
                v[j]=a/l[j*P+j];
            }
            double total=0;
            for(int k=0;k<K;k++){
                double p=.1;
                for(int j=0;j<P;j++)p+=v[j]*xy[j*K+k];
                output[base+k]=Math.max(1.e-4,p);
                total+=output[base+k];
            }
            if(!Double.isFinite(total)||!(total>0))throw new IllegalStateException("R24_RESPONSE_FIT");
            for(int k=0;k<K;k++)output[base+k]/=total;
        }
    }

    private final Model[] models=new Model[H];
    private final Ticket[] slots=new Ticket[WAIT];
    private final int[] pending=new int[WAIT],reranked=new int[K],projected=new int[K];
    private final double[] memory=new double[ReplayEvaluatorR27.QUANTILE_WINDOW],
            logits=new double[K],bias=new double[K],centered=new double[K],pRank=new double[K],weights=new double[E],membership=new double[E];
    private final ResponseCreditR24 credit=new ResponseCreditR24();
    private final long[] at=new long[memory.length];
    private final int position;
    private final Cut cut;
    private final Audit audit;
    private int size,count,last=-1,touched=-1,previousMask;
    private double errors,observed;
    private RankResponseR24(int tp,Cut mode,Audit records){
        position=tp-1;cut=mode;audit=records;
        Arrays.setAll(models,h->new Model(HALF[h]));
        Arrays.setAll(slots,i->new Ticket());
        reset();
    }
    private void reset(){
        if(audit!=null)audit.expired+=size;
        size=count=previousMask=0;
        last=touched=-1;
        errors=observed=0;
        Arrays.fill(bias,0);Arrays.fill(weights,1./E);
        Arrays.fill(membership,1./E);credit.clear();
        for(Model m:models)m.clear();
    }
    private void advance(int t){
        if(touched>=0){
            double f=StrictMath.pow(.5,(t-touched)/32.);
            errors*=f;observed*=f;
        }
        for(Model m:models)m.advance(t);
        credit.advance(t);
        touched=t;
    }

    private static void sort(double[] v,int[] order){
        for(int i=0;i<K;i++){
            int j=i;
            while(j>0&&v[order[j-1]]<v[i]){order[j]=order[j-1];j--;}
            order[j]=i;
        }
    }
    private static int mask(int[] order){return (1<<order[0])|(1<<order[1])|(1<<order[2]);}
    private static double clamp(double x){return x/(1+Math.abs(x));}
    private void features(Ticket f,ReplayDatasetR27 d,int t){
        final int[] r=f.order;
        final double[] p=f.base,x=f.x;
        int selected=mask(r);
        double mass=p[r[0]]+p[r[1]]+p[r[2]];
        // Only earlier forecasts, even on a tape with long feedback delays.
        long ordinal=d.ordinals[t];
        int below=0,strict=0,valid=0;
        for(int i=0;i<Math.min(count,memory.length);i++){
            if(ordinal-at[i]>memory.length)continue;
            if(memory[i]<mass)strict++;
            below+=memory[i]<mass?2:memory[i]==mass?1:0;
            valid++;
        }
        f.baseMass=mass;
        f.oldArea=valid<ScoreCalendarR24.MIN?0:Math.max(0,Math.min(1,(strict/(double)valid-.5)/.35));
        int put=count++%memory.length;
        memory[put]=mass;at[put]=ordinal;
        double percentile=(below-valid)/(8.+valid);
        double boundary=clamp(40*(p[r[2]]-p[r[3]]));
        double tip=clamp(24*(p[r[0]]-p[r[2]]));
        double balance=clamp(12*(mass-.30));
        double overlap=last!=t-1||last<0?0:(Integer.bitCount(selected&previousMask)-.9)/1.5;
        double availability=clamp((d.causal.depth(t)-18)/18.);
        double residual=clamp(8*errors/(observed+12));
        Arrays.fill(x,0);x[0]=1;
        if(cut!=Cut.NO_SHAPE){
            x[1]=percentile;x[2]=1.5*percentile*percentile-.5;x[3]=balance;
            x[4]=tip-boundary;x[5]=boundary;x[6]=percentile*boundary;
        }
        if(cut!=Cut.NO_STREAM){
            x[7]=availability;x[8]=overlap;x[9]=residual;
            if(cut!=Cut.NO_SHAPE){x[10]=percentile*availability;x[11]=residual*percentile;}
        }
        last=t;previousMask=selected;
    }
    private static void tie(Ticket f,double[] values,int base){
        for(int i=0,j;i<K;i=j){
            j=i+1;
            while(j<K&&f.base[f.order[j]]==f.base[f.order[i]])j++;
            if(j==i+1)continue;
            double a=0;
            for(int k=i;k<j;k++)a+=values[base+k];
            Arrays.fill(values,base+i,base+j,a/(j-i));
        }
    }
    // Project onto decreasing rank probabilities by pooled adjacent violators.
    // TIME estimates the probability of the *original* choice. Sorting the
    // fitted probabilities first would give that choice the benefit of a
    // different, re-ranked choice. Break only newly created ties. Retain
    // original equal ranks and their existing lowest-digit tie breaker.
    private final int[] width=new int[K];
    private final double[] block=new double[K];
    private void monotone(Ticket f){
        int n=0;
        for(int i=0,j;i<K;i=j){
            j=i+1;
            while(j<K&&f.base[f.order[j]]==f.base[f.order[i]])j++;
            block[n]=pRank[i];width[n++]=j-i;
            while(n>1&&block[n-2]<=block[n-1]){
                int left=n-2,right=n-1;
                block[left]=(width[left]*block[left]+width[right]*block[right])/(width[left]+width[right]);
                width[left]+=width[right];n--;
            }
        }
        for(int i=0,k=0;i<n;i++)for(int j=0;j<width[i];j++,k++)
            pRank[k]=block[i]+(K-1-2*k)*1.e-12;
        tie(f,pRank,0);
    }
    // A log / exp round-trip on an exact identity readout changes the
    // quantile clock even if no number changed. Share this rule with the
    // live evaluator, validation, fingerprinting and paired ablations.
    static boolean unit(Node n,double tau,double[] b){
        if(tau!=1||(!BoardProgramR24.kind(n.op)&&!ClockExchangeR24.kind(n.op)&&!RankTransportR24.kind(n.op)&&!MatrixProgramR24.head(n.op)&&!TripleRuleR24.kind(n.op)&&!LagWordR24.kind(n.op)&&!RelationCircuitR24.kind(n.op)&&!OrthogonalPathR24.accepts(n.op)&&!MotionWordR24.kind(n.op)&&!FlowPolicyR24.kind(n.op)&&!kind(n.op)&&!ActionSetR24.kind(n.op)&&!RankSurfaceR24.kind(n.op)))return false;
        if(b!=null)for(double value:b)if(value!=0)return false;
        return true;
    }
    private void predict(Ticket f,ReplayDatasetR27 d,int t,double[] out){
        f.t=t;sort(f.base,f.order);
        features(f,d,t);
        // Two different questions need two likelihoods. Ten-way accuracy
        // can be gained entirely within an unchanged top three. It must not
        // earn the right to exaggerate that set's chance of containing y.
        // Include a uniform expert for both questions.
        for(int i=0;i<K;i++){
            f.scores[K*H+i]=f.base[f.order[i]];
            f.scores[K*(H+1)+i]=.1;
        }
        for(int h=0;h<H;h++){
            models[h].predict(f.x,f.scores,K*h);
            tie(f,f.scores,K*h);
        }
        int lead=0;
        double fitted=0,joint=0;
        for(int h=0;h<E;h++){
            if(weights[h]>weights[lead])lead=h;
            int offset=h*K;
            fitted+=membership[h]*(f.scores[offset]+f.scores[offset+1]+f.scores[offset+2]);
        }
        for(int k=0;k<K;k++){
            double p=0;
            for(int h=0;h<E;h++)p+=weights[h]*f.scores[K*h+k];
            pRank[k]=p;
            if(k<3)joint+=p;
        }
        if(cut!=Cut.SINGLE_LOSS){
            for(int k=0;k<K;k++)pRank[k]*=k<3?fitted/joint:(1-fitted)/(1-joint);
            // An original tie can straddle rank three.
            tie(f,pRank,0);
        }
        sort(pRank,reranked);
        f.proposed=pureOrder(f.base,f.order,reranked,f.forecast,projected);
        // A timing improvement must be earned on the unchanged masks.
        // A rank improvement must be earned on disagreements. Neither
        // intervention can borrow the other's score to cross its gate.
        monotone(f);
        f.newMass=pRank[0]+pRank[1]+pRank[2];
        f.difference=credit.timing.area(d.ordinals[t],f.newMass)-f.oldArea;
        boolean unchanged=cut==Cut.BASE||cut==Cut.FROZEN;
        boolean unrestricted=cut==Cut.NO_PROOF||cut==Cut.SINGLE_LOSS;
        boolean useOrder=cut!=Cut.TIME&&!unchanged&&(cut==Cut.ORDER||unrestricted||credit.supported());
        boolean useTime=cut!=Cut.ORDER&&!unchanged&&(cut==Cut.TIME||unrestricted||
                cut==Cut.NO_TIMING_GUARD||credit.timing.supported());
        // The active timing distribution is always in rank order. When
        // both changes are supported reassign its bins to revised ranks.
        // Thus a change of ordering alone cannot move the clock.
        for(int k=0;k<K;k++){
            int digit=f.order[useOrder?reranked[k]:k];
            double value=useTime?pRank[k]:f.base[f.order[k]];
            out[t*K+digit]=f.published[digit]=value;
        }
        if(audit!=null){
            if(useTime)audit.retimed++;
            if(f.proposed!=7){if(useOrder)audit.revised++;else audit.withheld++;}
            if(!useTime&&!useOrder)audit.retained++;
        }
        if(audit!=null){
            audit.leads[lead]++;audit.valid++;
            if(reranked[0]!=0||reranked[1]!=1||reranked[2]!=2)audit.reranked++;
            if(reranked[0]>=3||reranked[1]>=3||reranked[2]>=3)audit.swaps++;
        }
        if(cut!=Cut.FROZEN&&cut!=Cut.BASE){
            pending[size++]=t;
            if(audit!=null)audit.issued++;
        }
    }
    private void learn(Ticket f,int label,int now){
        int j=0;
        while(j<K&&f.order[j]!=label)j++;
        if(j==K)throw new IllegalArgumentException("R24_RESPONSE_LABEL");
        Arrays.fill(centered,-.1);
        centered[j]=.9;
        // No return to arbitrary digit order for equal-score ranks.
        tie(f,centered,0);
        int lag=now-f.t-1;
        for(Model m:models)m.observe(f.x,centered,m.decay(lag));
        double w=StrictMath.pow(.5,lag/32.);
        errors+=w*((j<3?1:0)-f.base[f.order[0]]-f.base[f.order[1]]-f.base[f.order[2]]);
        observed+=w;
        credit.post(f.t,f.proposed,j,f.forecast[label],f.base[label],f.baseMass,f.newMass,f.difference);
        if(cut!=Cut.NO_CREDIT){
            double total=0,top=0;
            for(int h=0;h<E;h++){
                // Delayed proper log score of the actual frozen prediction.
                double value=f.scores[h*K+j];
                weights[h]*=StrictMath.pow(Math.max(value,1.e-90),.5*w);
                total+=weights[h];
                double set=f.scores[h*K]+f.scores[h*K+1]+f.scores[h*K+2];
                membership[h]*=StrictMath.pow(Math.max(j<3?set:1-set,1.e-90),.5*w);
                top+=membership[h];
            }
            // Fixed-share preserves recovery after a change in the best horizon.
            for(int h=0;h<E;h++){
                weights[h]=.995*weights[h]/total+.005/E;
                membership[h]=.995*membership[h]/top+.005/E;
            }
        }
        if(audit!=null){
            audit.learned++;if(lag>0)audit.late++;
            audit.logScore+=StrictMath.log(f.published[label]);
            audit.baseLogScore+=StrictMath.log(f.base[label]);
            audit.logGain=audit.logScore-audit.baseLogScore;
        }
    }
    private void settle(ReplayDatasetR27 d,int[][] labels,int t,long before){
        int keep=0;
        for(int i=0;i<size;i++){
            int r=pending[i];
            Ticket f=slots[r%WAIT];
            if(r>=t||t-r>WAIT||f.t!=r)throw new IllegalStateException("R24_RESPONSE_TICKET");
            if(d.legacyIdentityR31||d.recordedDrawKnownByR341(r,before)){
                learn(f,labels[r][position]-1,t);
                LearningStepsR24.observed(t);
            }else if(t-r<WAIT)pending[keep++]=r;
            else if(audit!=null)audit.expired++;
        }
        size=keep;
    }

    static void fill(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 input,int[][] labels,int end,
                     double[] out,Cut cut,Audit audit){
        String fault=validate(n);
        if(fault!=null)throw new IllegalArgumentException(fault);
        if(end<0||end>d.size()||!pos(tp)||out.length<K*end)throw new IllegalArgumentException("R24_RESPONSE_SCOPE");
        Arrays.fill(out,Double.NaN);
        final RankResponseR24 m=new RankResponseR24(tp,cut,audit);
        final double tau=n.kids[1].param,lr=n.kids[2].param,forget=n.kids[3].param;
        long lastBefore=-1;
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            long before=d.causal.before(t);
            if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(before<=lastBefore||lastBefore<=0))){
                m.reset();if(audit!=null)audit.restarts++;
            }
            lastBefore=before;
            if(!d.legacyIdentityR31&&before<=0){if(audit!=null)audit.unavailable++;continue;}
            m.advance(t);
            m.settle(d,labels,t,before);
            // Reconstruct the original readout. Its per-number optimizer
            // forgets on delay; the separate response fit can still receive
            // an outstanding ticket once the actual result becomes available.
            if(d.causal.reset(t))Arrays.fill(m.bias,0);
            else if(t>0&&m.last==t-1&&lr>0&&cut!=Cut.FROZEN&&d.causal.label(t-1)
                    &&(d.legacyIdentityR31||d.recordedDrawKnownByR341(t-1,before))){
                int y=labels[t-1][tp-1]-1;
                if(y<0||y>=K)throw new IllegalArgumentException("R24_RESPONSE_PARENT_LABEL");
                ReplayEvaluatorR27.updateR24(m.bias,lr,forget,y,m.slots[(t-1)%WAIT].base);
            }
            if(!ReplayEvaluatorR27.logitsR24(n.kids[0],input,t,m.logits)){
                if(audit!=null)audit.unavailable++;
                continue;
            }
            Ticket f=m.slots[t%WAIT];
            ReplayEvaluatorR27.softmax(m.logits,tau,m.bias,f.base);
            boolean valid=true;for(double p:f.base)if(!(p>0&&p<=1))valid=false;
            if(!valid){if(audit!=null)audit.unavailable++;continue;}
            m.predict(f,d,t,out);
        }
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,ScoreInputR31 input,int[][] labels,int end,
                         double[] out,boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(n.op,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            fill(n,f.data,tp,input,labels,end,out,freeze?Cut.FROZEN:
                    ORDER.equals(n.op)?Cut.ORDER:TIME.equals(n.op)?Cut.TIME:Cut.FULL,null);
        }
    }
}
