package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Conditional likelihood on the ten candidates at ONE position. The first
 * question is whether the fitted triple contains the winner. The second
 * is which member of the winning side wins. A single answer gives one
 * binary observation and one conditional observation, never ten trials.
 *
 * The original Newton coefficients are logits, not directions to be
 * re-standardised at every issue. Rank ties share both probability and
 * credit. Only a sealed forecast, not a new read of a previous formula,
 * may change either level. The final ten-way law is the only output.
 */
final class RankPartitionR24 {
    static final String OP="rank_partition";
    static final int WORK=16384;
    static final int K=10,ALL=(1<<K)-1,VIEWS=4,PARTS=6;
    private static final int[] HALF={10,100,1000,4096};
    private static final int H=HALF.length,TOP=2+H*PARTS,INNER=2+H*VIEWS;
    // Global, each axis, the three-way crossing, and set continuity.
    // 4 means a missing or tied boundary. No digit is a context.
    private static final int STATES=1+3*5+125+5;
    private static final int[] SIZE={3,7};
    /** Peak outstanding observations, independent of ranks and labels.
     * Treat every input row as scorable. Pop each receipt on the same
     * clock used by run(). Include one ticket for the issue being built.
     * The preflight reads only timestamps within the authorised prefix.
     */
    static int peak(ReplayDatasetR27 d,long first,int end){
        if(end<0||end>d.size()||ReplayEvaluatorR27.allowedRowsR24(end)!=end)
            throw new IllegalArgumentException("PARTITION_CAPACITY_PREFIX");
        if(d.legacyIdentityR31)return 1;
        int peak=1,n=0;
        long[] heap=new long[end];
        long last=-1;
        for(int t=0;t<end;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(d.ordinals[t]<first)continue;
            long cutoff=d.causal.before(t);
            if(t>0&&(!d.consecutive(t,1)||cutoff<=last||last<=0))n=0;
            last=cutoff;
            if(cutoff<=0)continue;
            while(n>0&&heap[0]<=cutoff){
                long z=heap[--n];int i=0;
                while(i*2+1<n){
                    int j=i*2+1;
                    if(j+1<n&&heap[j+1]<heap[j])j++;
                    if(heap[j]>=z)break;
                    heap[i]=heap[j];i=j;
                }
                if(n>0)heap[i]=z;
            }
            peak=Math.max(peak,n+1);
            if(t+1==end||d.causal.placeholder(t)||!d.recordedDrawKnownByR341(t,Long.MAX_VALUE))continue;
            int i=n++;long z=d.knownAtR31[t];
            while(i>0&&heap[(i-1)/2]>z){
                heap[i]=heap[(i-1)/2];i=(i-1)/2;
            }
            heap[i]=z;
        }
        return peak;
    }
    static long bytes(ReplayDatasetR27 data,Node node,int end){
        return (256L<<10)+8L*end+2176L*peak(data,SlateCreditR24.first(node),end);
    }
    enum Cut { FULL, UNGUARDED, SCALE_ONLY, MASS_ONLY, FROZEN }
    static Node make(Node[] heads,double[] w,long first){
        Node shape=SlateCreditR24.make(heads,w,first);
        return op(OP,shape.kids);
    }
    static boolean present(Node n){
        if(OP.equals(n.op))return true;
        for(Node k:n.kids)if(present(k))return true;
        return false;
    }
    static final class Audit {
        int disagreements,admitted,switches,issued,settled,abandoned,late,skipped,resets,changed,lastSettlement=-1;
        double[] top,inside,outside;
    }
    /** Multiplicative likelihood pooling with a switch prior. The
     * predictable initial distribution assigns half to the fitted law
     * and the other half to the neutral and all learned alternatives.
     * Delayed evidence competes at its own age. */
    static final class Pool {
        final double[] w;
        int observed;
        Pool(int size){w=new double[size];clear();}
        double start(int i){return i==0?.5:i==1?.25:.25/(w.length-2);}
        void clear(){observed=0;for(int i=0;i<w.length;i++)w[i]=start(i);}
        double mean(double[] p,int at){
            double s=0.;for(int i=0;i<w.length;i++)s+=p[at+i]*w[i];return s;
        }
        void update(double[] p,int at,boolean complement,double neutral,double age){
            double z=0.;
            for(int i=0;i<w.length;i++){
                double q=complement?1.-p[at+i]:p[at+i];
                if(!(q>=0.&&q<=1.+1.e-12))throw new IllegalStateException("PARTITION_PROBABILITY");
                w[i]*=1.+age*(q/neutral-1.);z+=w[i];
            }
            if(!(z>0.)||!Double.isFinite(z))throw new IllegalStateException("PARTITION_MASS");
            double share=1./(32.+observed++);
            for(int i=0;i<w.length;i++)w[i]=(1.-share)*(w[i]/z)+share*start(i);
        }
    }
    static final class Ticket implements Comparable<Ticket> {
        final int[] state=new int[PARTS];
        // Each view orders both sides separately. Store contiguous
        // tie intervals as (first rank * 10 + multiplicity - 1).
        final byte[] rank=new byte[VIEWS*K];
        final double[] event=new double[TOP],member=new double[INNER*K];
        int incumbent,proposed,mask,t;long when;
        public int compareTo(Ticket x){
            int c=Long.compare(when,x.when);return c!=0?c:Integer.compare(t,x.t);
        }
        int side(int j){return (mask&(1<<j))!=0?0:1;}
    }
    static int top(double[] z,int at){
        int m=0;
        for(int i=0;i<3;i++){
            int j=-1;
            for(int k=0;k<K;k++)if((m&(1<<k))==0&&(j<0||z[at+k]>z[at+j]))j=k;
            m|=1<<j;
        }
        double a=Double.POSITIVE_INFINITY,b=Double.NEGATIVE_INFINITY;
        for(int j=0;j<K;j++)if((m&(1<<j))!=0)a=Math.min(a,z[at+j]);else b=Math.max(b,z[at+j]);
        return a-b>1.e-12?m:0;
    }
    static final class Bank {
        final int half;
        final double[] wins=new double[STATES],seen=new double[STATES];
        final double[] roles=new double[VIEWS*K],count=new double[2];
        final double decay;
        Bank(int half){this.half=half;decay=StrictMath.pow(.5,1./half);}
        void clear(){
            Arrays.fill(wins,0.);Arrays.fill(seen,0.);Arrays.fill(roles,0.);Arrays.fill(count,0.);
        }
        void advance(){
            for(int i=0;i<STATES;i++){seen[i]*=decay;wins[i]*=decay;}
            for(int i=0;i<roles.length;i++)roles[i]*=decay;
            count[0]*=decay;count[1]*=decay;
        }
        void forecast(Ticket row,int h){
            for(int i=0;i<PARTS;i++){
                int key=row.state[i];
                row.event[2+PARTS*h+i]=(3.+wins[key])/(K+seen[key]);
            }
            for(int j=0;j<K;j++){
                int side=row.side(j);
                for(int i=0;i<VIEWS;i++){
                    int code=row.rank[i*K+j],r=code/K,n=code%K+1;
                    double mass=0.;
                    for(int a=r;a<r+n;a++)mass+=roles[i*K+a];
                    row.member[j*INNER+2+VIEWS*h+i]=(1.+mass/n)/(SIZE[side]+count[side]);
                }
            }
        }
        void learn(Ticket row,int j,int age){
            double weight=age==0?1.:StrictMath.pow(.5,age/(double)half);
            int side=row.side(j);
            for(int key:row.state){seen[key]+=weight;if(side==0)wins[key]+=weight;}
            count[side]+=weight;
            for(int i=0;i<VIEWS;i++){
                int code=row.rank[i*K+j],r=code/K,n=code%K+1;
                for(int a=r;a<r+n;a++)roles[i*K+a]+=weight/n;
            }
        }
    }
    static final class Stream {
        final double[][] x=new double[VIEWS][K];
        final double[] beta=new double[3],nativeLaw=new double[K];
        final Pool event=new Pool(TOP),inside=new Pool(INNER),outside=new Pool(INNER);
        final MembershipTrialR24 trial=new MembershipTrialR24();
        final double[] challenger=new double[K];
        final Bank[] bank=new Bank[H];
        final PriorityQueue<Ticket> pending=new PriorityQueue<>();
        final ArrayDeque<Ticket> free=new ArrayDeque<>();
        final Audit audit;
        final Cut cut;
        final int target;
        final ReplayDatasetR27 data;
        final int[][] labels;
        final long first;
        int previous=-1,prior;
        Stream(Node node,ReplayDatasetR27 d,int target,int[][] labels,Cut cut,Audit audit){
            this.target=target-1;this.data=d;this.labels=labels;this.cut=cut;this.audit=audit;
            first=SlateCreditR24.first(node);
            for(int i=0;i<3;i++)beta[i]=node.kids[3+i].param;
            for(int i=0;i<H;i++)bank[i]=new Bank(HALF[i]);
        }
        void reset(){
            if(audit!=null){audit.abandoned+=pending.size();audit.resets++;}
            previous=-1;prior=0;
            free.addAll(pending);pending.clear();
            event.clear();inside.clear();outside.clear();trial.clear(0);
            for(Bank b:bank)b.clear();
        }
        void settle(Ticket row,int t,int answer){
            int j=answer-1,age=t-row.t-1;
            if(j<0||j>=K||age<0)throw new IllegalArgumentException("PARTITION_LABEL");
            int side=row.side(j);
            trial.settle(row.t,t,row.incumbent,row.proposed,j);
            double weight=age==0?1.:StrictMath.pow(.5,age/100.);
            event.update(row.event,0,side==1,side==0?.3:.7,weight);
            (side==0?inside:outside).update(row.member,j*INNER,false,1./SIZE[side],weight);
            for(var b:bank)b.learn(row,j,age);
            LearningStepsR24.observed(t);
            if(audit!=null){
                audit.settled++;audit.lastSettlement=t;
                if(age>0)audit.late++;
            }
        }
        void release(int t,long cutoff){
            while(!pending.isEmpty()&&(data.legacyIdentityR31||pending.peek().when<=cutoff)){
                var row=pending.remove();
                if(data.legacyIdentityR31||data.recordedDrawKnownByR341(row.t,cutoff))
                    settle(row,t,labels[row.t][target]);
                else if(audit!=null)audit.abandoned++;
                free.addLast(row);
            }
        }
        boolean form(Ticket row,int t){
            double hi=Double.NEGATIVE_INFINITY;
            for(int j=0;j<K;j++){
                double z=0.;
                for(int i=0;i<3;i++){
                    double value=x[i][j];
                    if(!Double.isFinite(value))return false;
                    z+=beta[i]*value;
                }
                if(!Double.isFinite(z))return false;
                x[3][j]=z;hi=Math.max(hi,z);
            }
            int m=top(x[3],0);
            if(m==0)return false;
            row.t=t;row.mask=m;
            double a=0.,b=0.;
            for(int j=0;j<K;j++){
                double v=nativeLaw[j]=StrictMath.exp(Math.max(-32.,x[3][j]-hi));
                if(row.side(j)==0)a+=v;else b+=v;
            }
            row.event[0]=a/(a+b);row.event[1]=.3;
            for(int j=0;j<K;j++){
                int at=j*INNER,side=row.side(j);
                row.member[at]=nativeLaw[j]/(side==0?a:b);
                row.member[at+1]=1./SIZE[side];
            }
            int joint=0;
            for(int i=0;i<VIEWS;i++){
                if(i<3){
                    int k=top(x[i],0),overlap=k==0?4:Integer.bitCount(m&k);
                    joint=5*joint+overlap;
                    row.state[1+i]=1+5*i+overlap;
                }
                for(int j=0;j<K;j++){
                    int side=row.side(j),r=side==0?0:3,n=0;
                    for(int k=0;k<K;k++)if(side==row.side(k)){
                        if(x[i][k]>x[i][j])r++;
                        else if(x[i][k]==x[i][j])n++;
                    }
                    row.rank[i*K+j]=(byte)(K*r+n-1);
                }
            }
            row.state[4]=16+joint;
            row.state[5]=141+(previous>=0&&t==previous+1?Integer.bitCount(prior&m):4);
            previous=t;prior=m;
            for(int h=0;h<H;h++)bank[h].forecast(row,h);
            return true;
        }
        boolean predict(Ticket row,double[] out,int at){
            double q=cut==Cut.SCALE_ONLY?row.event[0]:event.mean(row.event,0);
            double total=0.,base=0.;
            for(int j=0;j<K;j++){
                boolean hit=row.side(j)==0;
                double weight=hit?q:1.-q;
                double p=(hit?inside:outside).mean(row.member,j*INNER);
                double v=challenger[j]=weight*p;
                double u=out[at+j]=weight*row.member[j*INNER];
                if(!(v>0.)||!(u>0.))throw new IllegalStateException("PARTITION_DENSITY");
                total+=v;base+=u;
            }
            if(Math.abs(total-1.)>1.e-9||Math.abs(base-1.)>1.e-9)
                throw new IllegalStateException("PARTITION_SUM");
            row.incumbent=top(out,at);row.proposed=top(challenger,0);
            boolean swap=row.proposed!=0&&row.incumbent!=0&&row.incumbent!=row.proposed;
            if(swap&&audit!=null)audit.disagreements++;
            if(cut==Cut.UNGUARDED||cut==Cut.FULL&&swap&&trial.active){
                System.arraycopy(challenger,0,out,at,K);
                if(swap&&audit!=null)audit.admitted++;
            }
            int mask=top(out,at);
            if(mask!=0&&mask!=row.mask&&audit!=null)audit.changed++;
            return mask!=0;
        }
        void run(ScopedScoresR31[] in,int end,double[] out){
            Arrays.fill(out,Double.NaN);
            long last=-1;
            for(int t=0;t<end;t++){
                if((t&7)==0)CooperativeContinuationR26.poll();
                if(data.ordinals[t]<first)continue;
                long cutoff=data.causal.before(t);
                if(t>0&&(!data.consecutive(t,1)||!data.legacyIdentityR31&&(cutoff<=last||last<=0)))reset();
                last=cutoff;
                if(!data.legacyIdentityR31&&cutoff<=0)continue;
                for(var b:bank)b.advance();
                release(t,cutoff);
                for(int i=0;i<3;i++)in[i].copyRow(t,x[i]);
                var row=free.isEmpty()?new Ticket():free.removeLast();
                if(!form(row,t)){
                    free.addLast(row);if(audit!=null)audit.skipped++;
                    continue;
                }
                if(!predict(row,out,t*K)){
                    Arrays.fill(out,t*K,t*K+K,Double.NaN);
                    if(audit!=null)audit.skipped++;
                }else if(audit!=null)audit.issued++;
                if(cut==Cut.FROZEN||cut==Cut.SCALE_ONLY||t+1==end||data.causal.placeholder(t)
                        ||!data.legacyIdentityR31&&!data.recordedDrawKnownByR341(t,Long.MAX_VALUE)){
                    free.addLast(row);
                }else{
                    row.when=data.legacyIdentityR31?t:data.knownAtR31[t];
                    pending.add(row);
                }
            }
            if(audit!=null){
                audit.switches=trial.changes;
                audit.top=event.w.clone();audit.inside=inside.w.clone();audit.outside=outside.w.clone();
            }
        }
    }
    static void evaluate(Node node,FeatureCacheR27 f,int target,ScopedScoresR31[] inputs,int[][] labels,
                         int end,double[] output,boolean critical,Cut cut,Audit audit){
        if(!OP.equals(node.op)||SlateCreditR24.invalid(node)!=null||target<1||target>K
                ||end<0||end>f.data.size()||labels.length<end||output.length!=K*f.data.size()
                ||ReplayEvaluatorR27.allowedRowsR24(end)!=end)
            throw new IllegalArgumentException("PARTITION_INPUT");
        var req=f.memoryBudgetR31().tryAcquire(OP,critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL,
                bytes(f.data,node,end),()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(var lease=req.lease){
            new Stream(node,f.data,target,labels,cut,audit).run(inputs,end,output);
        }
    }
}
