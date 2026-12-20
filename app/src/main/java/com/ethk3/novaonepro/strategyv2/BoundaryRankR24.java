package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.ScoreInputR31;

/**
 * An online pairwise learner for the actual K=3 boundary. The negative
 * example is the lowest picked slot on a miss and the best omitted slot
 * on a hit. It competes with categorical log-loss fits on the identical
 * design matrix. The model may learn to reverse or suppress either input.
 * Neither a digit value nor its identity is an explanatory feature.
 */
final class BoundaryRankR24 {
    static final String OP="boundary_rank",ABI="R24_TARGET_SWAP_1";
    static final int WORK=8192, BYTES=448*1024;
    static final int WAIT=128;
    enum Cut { FULL, NO_CREDIT, NO_OPPORTUNITY, NO_SWAP, NO_INTERACTION, FIXED_MIX, FROZEN }
    static final class Audit {
        int issued,settled,expired,late,skipped,cleared,defend,challenge;
        int onlyLeft,onlyRight,joint;
        double movement,largestSwapShare;
        final double[] share=new double[9];
    }
    static boolean present(PolicyAstR27.Node n){
        if(kind(n.op))return true;
        for(var k:n.kids)if(present(k))return true;
        return false;
    }
    static boolean kind(String op){return OP.equals(op)||PairedClockR24.OP.equals(op)||OpportunityClockR24.OP.equals(op);}
    private static final int[] HALF={12,72,432,2592};
    private static final int H=HALF.length,MODELS=H*2,N=MODELS+1,K=10;
    // Two one-way effects, their joint cell and a conditional cell
    // stratified by overlap. Category 4 represents a missing arm.
    private static final int TERMS=4,SIZE=10+25+4*25;
    private static final double[][] KEEP=new double[H][WAIT+1];
    static{
        for(int h=0;h<H;h++)for(int t=0;t<=WAIT;t++)
            KEEP[h][t]=StrictMath.pow(.5,(double)t/HALF[h]);
    }
    private static final class Ticket {
        final PairedClockR24.Stamp receipt;
        final OpportunityClockR24.Prediction offer;
        Ticket(boolean paired,boolean gate){
            receipt=paired?new PairedClockR24.Stamp():null;
            offer=gate?new OpportunityClockR24.Prediction():null;
        }
        int issue;
        final int[] features=new int[K*TERMS];
        final double[] forecast=new double[K*N];
        final int[] first=new int[4*N];
    }
    private final PairedClockR24 credit;
    private final OpportunityClockR24 filter;
    private final double[] original=new double[K];
    private final Cut cut;
    private final Audit audit;
    private final int target,terms;
    private final Ticket[] saved=new Ticket[WAIT];
    private final int[] pending=new int[WAIT],clock=new int[SIZE];
    private final double[] a=new double[K],b=new double[K];
    private final double[] precision=new double[SIZE*MODELS],natural=new double[SIZE*MODELS];
    private final double[] w=new double[SIZE*MODELS],mixture=new double[N];
    private int count;
    private BoundaryRankR24(int tp,Cut mode,Audit stats,boolean paired,PairedClockR24.Audit accounting,
                            boolean filterActive,OpportunityClockR24.Audit exposure){
        credit=paired&&mode!=Cut.NO_CREDIT&&mode!=Cut.FROZEN?new PairedClockR24(accounting):null;
        filter=credit!=null&&mode!=Cut.NO_OPPORTUNITY&&filterActive?new OpportunityClockR24(exposure):null;
        cut=mode;audit=stats;target=tp-1;terms=mode==Cut.NO_INTERACTION?2:4;
        Arrays.setAll(saved,i->new Ticket(credit!=null,filter!=null));reset();
    }
    private void reset(){
        if(credit!=null)credit.clear();
        if(filter!=null)filter.clear();
        if(audit!=null)audit.expired+=count;
        Arrays.fill(clock,-1);Arrays.fill(w,0);Arrays.fill(precision,0);Arrays.fill(natural,0);
        Arrays.fill(mixture,.75/MODELS);mixture[MODELS]=.25;count=0;
    }
    private static boolean available(double[] x){
        double min=x[0],max=x[0];
        for(double v:x){
            if(!Double.isFinite(v))return false;
            min=Math.min(v,min);max=Math.max(v,max);
        }
        return max-min>1e-12;
    }
    private static double ridge(int id){
        return id<10?6:id<35?12:24;
    }
    private void advance(int id,int t){
        int last=clock[id];
        if(last==t)return;
        clock[id]=t;
        if(last<0)return;
        if(t<last)throw new IllegalStateException("R24_BOUNDARY_ORDER");
        int dt=t-last;
        for(int k=0;k<MODELS;k++){
            int h=k%H,at=id*MODELS+k;
            double q=dt<=WAIT?KEEP[h][dt]:StrictMath.pow(.5,(double)dt/HALF[h]);
            precision[at]*=q;natural[at]*=q;
            w[at]=natural[at]/(precision[at]+ridge(id));
        }
    }
    private void design(Ticket r,int t,boolean left,boolean right){
        int overlap=0;
        for(int j=0;j<K;j++){
            int x=left?RankTableR24.bucket(a,j):4;
            int y=right?RankTableR24.bucket(b,j):4;
            if(x<2&&y<2)overlap++;
            int i=j*TERMS;
            r.features[i]=x;r.features[i+1]=5+y;r.features[i+2]=10+x*5+y;
        }
        for(int j=0;j<K;j++){
            int i=j*TERMS;
            r.features[i+3]=25+25*Math.min(overlap,3)+r.features[i+2];
            for(int k=0;k<terms;k++)advance(r.features[i+k],t);
        }
    }
    private static void rank(Ticket r,int k){
        int begin=k*4,base=k*K;
        // Four stable order statistics. No hindsight tie correction.
        for(int j=0;j<K;j++){
            int u=Math.min(4,j);
            while(u>0&&r.forecast[base+j]>r.forecast[base+r.first[begin+u-1]]){
                if(u!=4)r.first[begin+u]=r.first[begin+u-1];
                u--;
            }
            if(u<4)r.first[begin+u]=j;
        }
    }
    private void predict(ReplayDatasetR27 d,int t,double[] out,boolean left,boolean right){
        Ticket r=saved[t%WAIT];r.issue=t;
        design(r,t,left,right);
        int row=t*K;
        Arrays.fill(out,row,row+K,0);
        for(int k=0;k<N;k++){
            int base=k*K;
            double sum=0;
            for(int j=0;j<K;j++){
                double z=0;
                if(k!=MODELS)for(int q=0;q<terms;q++)z+=w[MODELS*r.features[TERMS*j+q]+k];
                r.forecast[base+j]=StrictMath.exp(Math.max(-12,Math.min(12,z)));
                sum+=r.forecast[base+j];
            }
            for(int j=0;j<K;j++){
                r.forecast[base+j]/=sum;
                out[row+j]+=mixture[k]*r.forecast[base+j];
            }
            rank(r,k);
        }
        if(filter!=null)System.arraycopy(out,row,original,0,K);
        if(credit!=null)credit.decide(r.receipt,d,t,r.forecast,mixture,H,out);
        if(filter!=null)filter.decide(r.offer,d,t,r.receipt.path[1]-1,original,out);
        if(cut!=Cut.FROZEN)pending[count++]=t;
        if(audit!=null){
            if(left&&right)audit.joint++;else if(left)audit.onlyLeft++;else audit.onlyRight++;
            audit.issued++;
            double u=0;for(int k=H;k<MODELS;k++)u+=mixture[k];
            audit.largestSwapShare=Math.max(u,audit.largestSwapShare);
            System.arraycopy(mixture,0,audit.share,0,N);
        }
    }
    private void update(int feature,int model,double g,double h,double age){
        int m=feature*MODELS+model;
        double old=w[m];
        // Discounted cumulative gradients with a diagonal curvature
        // penalty. Both are evaluated using the ORIGINAL forecast.
        natural[m]+=age*g;precision[m]+=age*h;
        w[m]=natural[m]/(ridge(feature)+precision[m]);
        if(audit!=null)audit.movement+=Math.abs(old-w[m]);
    }
    private void settle(Ticket r,int label,int t){
        int elapsed=t-1-r.issue;
        if(credit!=null)credit.settle(r.receipt,label,r.issue,t);
        if(filter!=null)filter.settle(r.offer,label,r.issue,t);
        if(audit!=null){audit.settled++;if(elapsed>0)audit.late++;}
        for(int j=0;j<K;j++)for(int u=0;u<terms;u++)advance(r.features[j*TERMS+u],t);
        double total=0;
        for(int k=0;k<N;k++){
            int base=k*K,q=k*4;
            double predicted=r.forecast[base+label];
            boolean included=label==r.first[q]||label==r.first[q+1]||label==r.first[q+2];
            if(cut!=Cut.FIXED_MIX){
                // All experts report normalized distributions. Keep a
                // uniform reference and use a proper scoring rule here.
                mixture[k]*=1+KEEP[1][elapsed]*(K*predicted-1);
                total+=mixture[k];
            }
            if(k==MODELS)continue;
            double age=KEEP[k%H][elapsed];
            if(k>=H&&cut!=Cut.NO_SWAP){
                int rival=r.first[q+(included?3:2)];
                if(k==H&&audit!=null){if(included)audit.defend++;else audit.challenge++;}
                double other=r.forecast[base+rival],g=other/(other+predicted),h=g*(1-g);
                for(int u=0;u<terms;u++){
                    int good=r.features[label*TERMS+u],bad=r.features[rival*TERMS+u];
                    if(good==bad)continue;
                    update(good,k,g,h,age);update(bad,k,-g,h,age);
                }
            }else{
                for(int j=0;j<K;j++){
                    double p=r.forecast[base+j],g=(j==label?1:0)-p,h=p*(1-p);
                    for(int u=0;u<terms;u++)update(r.features[j*TERMS+u],k,g,h,age);
                }
            }
        }
        if(cut!=Cut.FIXED_MIX)for(int k=0;k<N;k++)
            mixture[k]=.985*mixture[k]/total+.015*(k==MODELS?.25:.75/MODELS);
    }
    private void mature(ReplayDatasetR27 d,int[][] labels,int t,long cutoff){
        int keep=0;
        for(int i=0;i<count;i++){
            int old=pending[i],delay=t-old;
            Ticket r=saved[old%WAIT];
            if(delay<1||delay>WAIT||r.issue!=old)throw new IllegalStateException("R24_BOUNDARY_TICKET");
            if(d.legacyIdentityR31||d.recordedDrawKnownByR341(old,cutoff)){
                int y=labels[old][target]-1;
                if(y<0||y>=K)throw new IllegalArgumentException("R24_BOUNDARY_LABEL");
                settle(r,y,t);
                LearningStepsR24.observed(t);
            }else if(delay<WAIT)pending[keep++]=old;
            else if(audit!=null)audit.expired++;
        }
        count=keep;
    }
    static void fill(ReplayDatasetR27 d,int tp,ScoreInputR31 left,ScoreInputR31 right,int[][] labels,
                     int end,double[] out,Cut mode,Audit audit){
        fill(d,tp,left,right,labels,end,out,mode,audit,false,null);
    }
    static void fill(ReplayDatasetR27 d,int tp,ScoreInputR31 left,ScoreInputR31 right,int[][] labels,
                     int end,double[] out,Cut mode,Audit audit,boolean paired,PairedClockR24.Audit accounting){
        fill(d,tp,left,right,labels,end,out,mode,audit,paired,accounting,false,null);
    }
    static void fill(ReplayDatasetR27 d,int tp,ScoreInputR31 left,ScoreInputR31 right,int[][] labels,
                     int end,double[] out,Cut mode,Audit audit,boolean paired,PairedClockR24.Audit accounting,
                     boolean filterActive,OpportunityClockR24.Audit exposure){
        if(tp<1||tp>K||end<0||end>d.size()||labels.length<end||out.length<end*K||mode==null)
            throw new IllegalArgumentException("R24_BOUNDARY_DOMAIN");
        Arrays.fill(out,Double.NaN);
        var m=new BoundaryRankR24(tp,mode,audit,paired,accounting,filterActive,exposure);long last=-1;
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            long cutoff=d.causal.before(t);
            if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(cutoff<=last||last<=0))){
                m.reset();if(audit!=null)audit.cleared++;
            }
            last=cutoff;
            if(!d.legacyIdentityR31&&cutoff<=0){if(audit!=null)audit.skipped++;continue;}
            m.mature(d,labels,t,cutoff);
            left.copyRow(t,m.a);right.copyRow(t,m.b);
            boolean l=available(m.a),r=available(m.b);
            if(!l&&!r){if(audit!=null)audit.skipped++;continue;}
            m.predict(d,t,out,l,r);
        }
    }
    static void evaluate(FeatureCacheR27 f,int tp,ScoreInputR31 a,ScoreInputR31 b,int[][] labels,int end,
                         double[] out,boolean critical,boolean frozen,String op){
        boolean guarded=OpportunityClockR24.OP.equals(op),paired=guarded||PairedClockR24.OP.equals(op);
        var state=f.memoryBudgetR31().tryAcquire(op,
                critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL,
                BYTES+(paired?PairedClockR24.BYTES:0)+(guarded?OpportunityClockR24.BYTES:0),()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            fill(f.data,tp,a,b,labels,end,out,frozen?Cut.FROZEN:Cut.FULL,null,paired,null,guarded,null);
        }
    }
}
