package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Predictions from the same permutation mechanism on two real clocks.
 * Full state consumes the contiguous prefix in issue order once its
 * inputs have arrived. The short state follows the uninterrupted on-time
 * suffix, and can learn afresh when its predictions deteriorate.
 * An unavailable prefix never emits stale probabilities. A backfill can
 * improve the next forecast, never change an issued one. There is just
 * one output column per digit and one downstream selector.
 */
final class ReceiptStreamR24 {
    static final String ROUTE="receipt_route",NET="receipt_network",
            MATCH="receipt_match",PATH="receipt_path";
    static final int WORK=16384, BYTES=192*1024, K=10;
    static boolean kind(String op){
        return ROUTE.equals(op)||NET.equals(op)||MATCH.equals(op)||PATH.equals(op);
    }
    static String underlying(String op){
        switch(op){
            case ROUTE:return PermutationLearnerR24.ROUTE;
            case NET:return PermutationLearnerR24.NET;
            case MATCH:return TemporalMatrixR24.MATCH;
            case PATH:return TemporalMatrixR24.PATH;
            default:return op;
        }
    }
    static String timed(String op){
        switch(op){
            case PermutationLearnerR24.ROUTE:return ROUTE;
            case PermutationLearnerR24.NET:return NET;
            case TemporalMatrixR24.MATCH:return MATCH;
            case TemporalMatrixR24.PATH:return PATH;
            default:return op;
        }
    }
    static boolean present(PolicyAstR27.Node n){
        if(kind(n.op))return true;
        for(var k:n.kids)if(present(k))return true;
        return false;
    }
    enum Cut {FULL, NO_LEARNING, PREFIX_ONLY, TIMELY_ONLY, NO_RESTART}
    static final class Audit {
        int trainingRows,lateTraining,paired,delayedPairs,restarted,gaps,held,warm,joined,onlyShort,onlyPrefix,blended;
        double totalMotion;
    }
    /** The three averaging rates represent the same mechanism. Likelihood
     * is scored using exactly the forecast and weights at issuance. */
    static final class Mix {
        private static final int[] SPAN={10,100,1000};
        final double[] shortWeight=new double[SPAN.length],belief=new double[SPAN.length];
        int streak,losses;
        double regret;
        Mix(){reset();}
        void reset(){
            Arrays.fill(shortWeight,.5);Arrays.fill(belief,1./SPAN.length);
            streak=losses=0;regret=0.;
        }
        double weight(){
            double p=0.;
            for(int j=0;j<SPAN.length;j++)p+=belief[j]*shortWeight[j];
            return Math.min(1.,Math.max(0.,p));
        }
        boolean observe(double base,double recent){
            if(!Double.isFinite(base)||!Double.isFinite(recent)||base<0.||recent<0.||base>1.||recent>1.)
                throw new IllegalArgumentException("R24_STREAM_PROBABILITY");
            double a=Math.max(1.e-12,base),b=Math.max(1.e-12,recent);
            double sum=0.;
            for(int j=0;j<SPAN.length;j++){
                double q=shortWeight[j],p=(1.-q)*a+q*b;
                double w=q*b/p;
                double share=1./SPAN[j];
                shortWeight[j]=w*(1.-share)+share*.5;
                belief[j]*=p;sum+=belief[j];
            }
            for(int j=0;j<SPAN.length;j++)belief[j]=.99*belief[j]/sum+.01/SPAN.length;
            // Sequential loss of the short predictor to a fixed uniform
            // reference. This is a restart rule, not a significance test,
            // eligibility decision or licence to bet after a loss.
            streak++;
            regret=Math.max(0.,regret+StrictMath.log(.1/b));
            losses=regret==0.?0:losses+1;
            return losses>=PermutationLearnerR24.WARM&&regret>StrictMath.log(1.+streak);
        }
    }
    private final ReplayDatasetR27 d;
    private final int[][] labels;
    private final String op;
    private final int target,source;
    private final Cut cut;
    private final Audit audit;
    private final Mix mix=new Mix();
    private final double[] prefix=new double[K],suffix=new double[K];
    private PermutationLearnerR24 full,quick;
    private int next,issued=-1;
    private ReceiptStreamR24(ReplayDatasetR27 d,int[][] labels,String op,int target,int source,Cut cut,Audit audit){
        this.d=d;this.labels=labels;this.op=underlying(op);this.target=target;this.source=source;
        this.cut=cut;this.audit=audit;
        full=quick=model();
    }
    private PermutationLearnerR24 model(){
        return new PermutationLearnerR24(op,target,source,cut==Cut.NO_LEARNING?
                PermutationLearnerR24.Cut.NO_UPDATE:PermutationLearnerR24.Cut.FULL);
    }
    private boolean visible(int row,long at){
        return !d.causal.placeholder(row)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(row,at));
    }
    private void restartShort(){
        if(quick==full)quick=model();else quick.clear();
    }
    private void reset(int i){
        full.clear();quick=full;next=i;issued=-1;mix.reset();
        if(audit!=null)audit.gaps++;
    }
    private void feedback(int i,long at){
        if(issued<0||!visible(issued,at))return;
        int y=labels[issued][target-1]-1;
        double weight=mix.weight();
        boolean restart=mix.observe(prefix[y],suffix[y]);
        if(audit!=null){
            audit.paired++;if(i>issued+1)audit.delayedPairs++;
            audit.totalMotion+=Math.abs(weight-mix.weight());
        }
        issued=-1;
        if(restart&&cut==Cut.FULL){
            // Change only the short learner. Preserve every settled
            // coefficient of the ordered prefix for the next comparison.
            restartShort();mix.reset();
            if(audit!=null)audit.restarted++;
        }
        LearningStepsR24.observed(i);
    }
    private void step(int i,long at,double[] out){
        int offset=K*i;
        feedback(i,at);
        boolean onTime=i>next&&visible(i-1,at);
        if(!onTime&&i>next&&cut!=Cut.PREFIX_ONLY){
            // Detach before touching the suffix. Neither branch may
            // connect nonconsecutive records across an unresolved hole.
            restartShort();
        }
        if(quick!=full&&onTime)quick.reveal(d.draws[i-1],labels[i-1][target-1]);
        while(next<i&&visible(next,at)){
            CooperativeContinuationR26.poll();
            full.reveal(d.draws[next],labels[next][target-1]);
            if(cut!=Cut.NO_LEARNING&&full.adaptations()>0)LearningStepsR24.observed(i);
            if(audit!=null){
                audit.trainingRows++;
                if(next<i-1)audit.lateTraining++;
            }
            next++;
        }
        boolean ready=next==i;
        if(!ready){
            // While an earlier pair awaits settlement, do not overwrite
            // either submitted vector. Only an independently warmed suffix
            // can forecast. The prefix can never skip the unresolved row.
            if(quick!=full&&cut!=Cut.PREFIX_ONLY)quick.copy(out,offset);
            if(audit!=null){
                if(Double.isFinite(out[offset]))audit.onlyShort++;else audit.held++;
            }
            return;
        }
        if(issued>=0)throw new IllegalStateException("R24_STREAM_DOUBLE_ISSUE");
        full.copy(prefix,0);
        if(!Double.isFinite(prefix[0])){if(audit!=null)audit.warm++;return;}
        System.arraycopy(prefix,0,out,offset,K);
        if(cut==Cut.PREFIX_ONLY||cut==Cut.NO_LEARNING)return;
        if(quick==full)System.arraycopy(prefix,0,suffix,0,K);else quick.copy(suffix,0);
        if(!Double.isFinite(suffix[0])){if(audit!=null)audit.onlyPrefix++;return;}
        if(quick!=full){
            double alpha=mix.weight();
            for(int j=0;j<K;j++)out[offset+j]=(1.-alpha)*prefix[j]+alpha*suffix[j];
            if(audit!=null)audit.blended++;
        }
        // The next paired prediction requires next==i again, so at
        // most one unresolved pair can exist, regardless of delay.
        issued=i;
        if(audit!=null)audit.joined++;
    }

    static void fill(ReplayDatasetR27 d,String op,int target,int source,int[][] labels,int end,
                     double[] out,Cut cut,Audit a){
        if(!kind(op)||target<1||target>K||source<1||source>K||out.length!=d.size()*K||cut==null||
                end<0||end>d.size()||labels==null||labels.length<end||ReplayEvaluatorR27.allowedRowsR24(end)!=end)
            throw new IllegalArgumentException("R24_STREAM_SHAPE");
        if(cut==Cut.TIMELY_ONLY){
            PermutationLearnerR24.fill(d,underlying(op),target,source,PermutationLearnerR24.Cut.FULL,out,labels,end);
            return;
        }
        var learner=new ReceiptStreamR24(d,labels,op,target,source,cut,a);
        Arrays.fill(out,Double.NaN);
        long previous=-1;
        for(int i=0;i<end;i++){
            CooperativeContinuationR26.poll();
            long at=d.causal.before(i);
            if(i!=0&&(!d.consecutive(i,1)||!d.legacyIdentityR31&&(previous<=0||at<=previous)))
                learner.reset(i);
            previous=at;
            if(at>0||d.legacyIdentityR31)learner.step(i,at,out);
        }
    }
}
