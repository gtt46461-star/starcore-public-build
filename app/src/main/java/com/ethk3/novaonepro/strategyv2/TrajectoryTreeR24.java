package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * A conditional choice model on permutation paths. A "word" names a
 * sequence of forward and inverse moves in already observed permutations.
 * Apply every prefix of the word to each source slot and to a reference
 * slot. Learn either their relative displacements or their encounters.
 *
 * Each issued ticket describes the ten competing symbols at one target.
 * Updating one winner and nine non-winners is ONE settlement. Conditioning
 * Bernoulli marginals on exactly one winner gives normalized odds. Horizon
 * weights also get only one prequential log score per revealed outcome.
 * No numeric value, rank of a digit or current row enters the context.
 */
final class TrajectoryTreeR24 {
    static final String OFFSET="trail_offset",ENCOUNTER="trail_encounter",ABI="R24_PATH_CHOICE_2";
    static final int BYTES=1536*1024,WORK=12288;
    private static final int K=10,MAX_LAG=8,WAIT=128,LEVELS=1+PermutationWordR24.LIMIT;
    private static final int[] HALF={16,128,1024,8192};
    private static final int H=HALF.length,E=2*H+1;
    enum Cut { FULL, SOURCE_ONLY, NO_DELAY, ONE_HORIZON, NO_FEEDBACK, NO_RECURSION, FROZEN }
    static final class Audit {
        final ResidualPathsR24.Audit growth=new ResidualPathsR24.Audit();
        int opened,issued,learned,settled,late,expired,gaps,predicted,withheld,evicted;
        final int[] depths=new int[LEVELS],lags=new int[MAX_LAG],leaders=new int[E];
    }
    static boolean kind(String op){return OFFSET.equals(op)||ENCOUNTER.equals(op);}
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(Node k:n.kids)if(present(k))return true;
        return false;
    }
    static String invalid(Node n){
        if(!kind(n.op)||n.kids.length!=1)return "TYPE:TRAJECTORY_ARGUMENT";
        Node word=n.kids[0];
        if(!PermutationWordR24.PATH.equals(word.op)||word.kids.length!=0||word.ints.length!=2
                ||!PermutationWordR24.valid(word.op,word.ints[0],word.ints[1]))return "TYPE:TRAJECTORY_WORD";
        return null;
    }
    private static final double[][] DECAY=new double[H][WAIT+1];
    static {
        for(int h=0;h<H;h++)for(int i=0;i<=WAIT;i++)
            DECAY[h][i]=StrictMath.pow(.5,i/(double)HALF[h]);
    }
    private static double decay(int h,int gap){
        return gap<=WAIT?DECAY[h][gap]:StrictMath.pow(.5,gap/(double)HALF[h]);
    }
    private static final int ROOTS=K*MAX_LAG,DIRECT=ROOTS*(K+1),WAYS=4,SETS=2048,CAP=DIRECT+WAYS*SETS;
    // Store exact prefix keys. A collision can evict a deeper context but
    // can never make it share evidence with another one. The first two
    // levels are permanently addressable. Reads do not evict.
    static final class Bank {
        private final int[] key=new int[CAP],touched=new int[CAP];
        private final double[] support=new double[H*CAP],wins=new double[H*CAP];
        final Audit audit;
        Bank(Audit a){audit=a;}
        void clear(){Arrays.fill(key,0);}
        private int find(int code,int depth,int t,boolean create){
            int at;
            if(depth==0)at=code-1;
            else if(depth==1)at=ROOTS+K*((code>>>4)-1)+(code&15);
            else{
                // Root codes have unequal bit lengths. Include depth to
                // distinguish 0x1|1|0|0 from 0x11|0|0.
                code|=depth<<27;
                int begin=DIRECT+WAYS*((code*0x9e3779b9)>>>21);
                at=begin;
                for(int i=begin;i<begin+WAYS;i++){
                    if(key[i]==code)return i;
                    if(key[i]==0){at=i;break;}
                    if(touched[i]<touched[at])at=i;
                }
            }
            if(key[at]==code)return at;
            if(!create)return -1;
            if(key[at]!=0){
                if(depth<=1)throw new IllegalStateException("R24_TRAIL_KEY");
                if(audit!=null)audit.evicted++;
            }
            key[at]=code;touched[at]=t;
            Arrays.fill(support,H*at,H*(at+1),0);
            Arrays.fill(wins,H*at,H*(at+1),0);
            return at;
        }
        void observe(int code,int depth,int t,int age,boolean success){
            int at=find(code,depth,t,true);
            int delta=t-touched[at];
            for(int h=0;h<H;h++){
                int p=at*H+h;
                double old=decay(h,delta),amount=decay(h,age);
                support[p]=support[p]*old+amount;
                wins[p]=wins[p]*old+(success?amount:0);
            }
            touched[at]=t;
        }
        // Dirichlet backoff to the conditional estimate one level up.
        // At the root, a symmetric half-count per possible winning slot.
        void refine(int code,int depth,int t,double[] rate){
            int at=find(code,depth,t,false);
            if(at<0)return;
            int delta=t-touched[at];
            for(int h=0;h<H;h++){
                int p=at*H+h;
                double w=decay(h,delta);
                rate[h]=(5*rate[h]+w*wins[p])/(5+w*support[p]);
            }
        }
    }
    private static final class Frozen {
        final int[] keys=new int[LEVELS*K];
        final double[] probabilities=new double[K*E];
        ResidualPathsR24.Ticket growth;
        int time,depth,lag,letters;
        boolean offered;
        boolean published;
    }
    private final ReplayDatasetR27 d;
    private final int[][] labels;
    private final Audit audit;
    private final boolean offset;
    private final int anchor,word,tp;
    private final Cut cut;
    private final Bank bank;
    private final ResidualPathsR24[] growth;
    private final Frozen[] tickets=new Frozen[WAIT];
    private final int[] queue=new int[WAIT];
    private final int[] path=new int[K],visited=new int[K];
    private final double[] rate=new double[H],weights=new double[MAX_LAG*E];
    private final int[] motion=new int[K*PermutationWordR24.ALPHABET];
    private int first,size;
    private TrajectoryTreeR24(Node n,ReplayDatasetR27 rows,int target,int[][] labels,Cut cut,Audit audit){
        this.d=rows;this.labels=labels;this.tp=target-1;this.cut=cut;this.audit=audit;
        anchor=n.kids[0].ints[0]-1;word=n.kids[0].ints[1];
        CooperativeContinuationR26.poll();
        bank=new Bank(audit);offset=OFFSET.equals(n.op);
        growth=cut==Cut.SOURCE_ONLY||cut==Cut.NO_RECURSION||cut==Cut.NO_FEEDBACK||cut==Cut.FROZEN?
                null:new ResidualPathsR24[MAX_LAG];
        if(growth!=null)for(int i=0;i<growth.length;i++){
            CooperativeContinuationR26.poll();
            growth[i]=new ResidualPathsR24(i+1,anchor,word,offset,audit==null?null:audit.growth);
        }
        CooperativeContinuationR26.poll();
        Arrays.setAll(tickets,i->new Frozen());Arrays.fill(weights,1./E);
    }
    private boolean known(int row,long at){
        return row>=first&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(row,at));
    }
    // Movements use actual adjacent permutations. If the older endpoint
    // is not visible, truncate before its first use, never close the gap.
    private int movements(int r,long before){
        int n=0;
        for(int j=0;j<PermutationWordR24.HISTORY-1;j++){
            if(!known(r-j-1,before))break;
            int[] x=d.draws[r-j],y=d.draws[r-j-1];
            for(int s=0;s<K;s++)path[y[s]-1]=s;
            for(int s=0;s<K;s++){
                int slot=path[x[s]-1];
                motion[n*K+s]=slot;motion[(n+1)*K+slot]=s;
            }
            n+=2;
        }
        return n;
    }
    static int token(boolean offset,int anchor,int s,int old,int current,int mark,int visited){
        if(offset)return (current-mark+K)%K;
        if(s==anchor)return current==s?0:1;
        if(current==anchor)return mark==s?2:3;
        if(mark==s)return 4;
        if(current==old)return 5;
        if(current==s)return 6;
        if((visited&(1<<current))!=0)return 7;
        return mark==anchor?8:9;
    }
    private void contexts(Frozen f,int t,int r,long before){
        f.time=t;f.lag=t-r-1;f.depth=0;f.published=false;
        int letters=f.letters=movements(r,before);
        for(int s=0;s<K;s++){
            path[s]=s;visited[s]=1<<s;
            int digit=d.draws[r][s]-1;
            f.keys[digit]=1+K*f.lag+s;
        }
        if(cut!=Cut.SOURCE_ONLY)for(int rest=word;rest!=0;rest>>>=3){
            int letter=rest&7;
            if(letter>letters)break;
            int start=(letter-1)*K,mark=motion[start+path[anchor]];
            for(int s=0;s<K;s++){
                int old=path[s],current=motion[start+old];
                int tag=token(offset,anchor,s,old,current,mark,visited[s]);
                int at=f.depth*K+d.draws[r][s]-1;
                f.keys[at+K]=(f.keys[at]<<4)|tag;
                path[s]=current;visited[s]|=1<<current;
            }
            f.depth++;
        }
        if(audit!=null){audit.opened++;audit.lags[f.lag]++;audit.depths[f.depth]++;}
    }
    private void predict(Frozen f,int t,int r,double[] out){
        final int w=f.lag*E;
        final int[] row=d.draws[r];
        double[] p=f.probabilities;
        // Separate experts for the source-only model and the full
        // hierarchical model at each horizon, plus a uniform comparator.
        for(int digit=0;digit<K;digit++){
            Arrays.fill(rate,.1);
            for(int depth=0;depth<=f.depth;depth++){
                bank.refine(f.keys[depth*K+digit],depth,t,rate);
                if(depth==0)for(int h=0;h<H;h++)p[h*K+digit]=rate[h]/(1-rate[h]);
            }
            for(int h=0;h<H;h++)p[(H+h)*K+digit]=rate[h]/(1-rate[h]);
            p[(E-1)*K+digit]=.1;
        }
        for(int h=0;h<E-1;h++){
            double sum=0;
            // Use slot order for an identical sum after a symbol relabelling.
            for(int i=0;i<K;i++)sum+=p[h*K+row[i]-1];
            for(int i=0;i<K;i++)p[h*K+i]/=sum;
        }
        double lo=1,hi=0;
        for(int i=0;i<K;i++){
            double q=0;
            for(int h=0;h<E;h++){
                double mix=cut==Cut.ONE_HORIZON?(h==H+1?1:0):weights[w+h];
                q+=mix*p[h*K+i];
            }
            if(!(q>0&&q<1))throw new IllegalStateException("R24_TRAIL_FORECAST");
            lo=Math.min(lo,q);hi=Math.max(hi,q);out[t*K+i]=q;
        }
        f.offered=false;
        if(cut!=Cut.FROZEN&&hi-lo<1.e-12){
            Arrays.fill(out,t*K,t*K+K,Double.NaN);
            if(audit!=null)audit.withheld++;
        }else{
            f.published=true;
            if(growth!=null&&f.depth==PermutationWordR24.length(word)){
                if(f.growth==null)f.growth=new ResidualPathsR24.Ticket();
                growth[f.lag].predict(f.growth,t,row,path,motion,f.letters,out);
                f.offered=true;
            }
            if(audit!=null){
                int top=0;
                for(int h=1;h<E;h++)if(weights[w+h]>weights[w+top])top=h;
                audit.leaders[top]++;audit.predicted++;
            }
        }
    }
    private void observe(Frozen f,int now){
        int row=f.time,age=now-row-1,w=f.lag*E;
        int actual=labels[row][tp]-1;
        if(actual<0||actual>=K)throw new IllegalArgumentException("R24_TRAIL_LABEL");
        // A hidden warm-up context may learn counts but never earns
        // forecast credit. Only a frozen issued forecast trains the mixture.
        if(f.published){
            if(cut!=Cut.NO_FEEDBACK){
                double trust=decay(1,age),sum=0;
                for(int h=0;h<E;h++){
                    double q=f.probabilities[h*K+actual];
                    weights[w+h]*=1+trust*(K*q-1);
                    sum+=weights[w+h];
                }
                for(int h=0;h<E;h++)weights[w+h]=.99*weights[w+h]/sum+.01/E;
            }
            if(audit!=null)audit.settled++;
        }
        // Slot order also determines eviction in the bounded prefix cache.
        int[] symbols=d.draws[row-1-f.lag];
        for(int s=0;s<K;s++){
            int digit=symbols[s]-1;
            if(f.offered&&digit==actual)growth[f.lag].settle(f.growth,now,s);
            for(int depth=0;depth<=f.depth;depth++)
                bank.observe(f.keys[depth*K+digit],depth,now,age,digit==actual);
        }
        LearningStepsR24.observed(now);
        if(audit!=null){audit.learned++;if(age>0)audit.late++;}
    }
    private void release(int t,long before){
        int keep=0;
        for(int j=0;j<size;j++){
            if((j&7)==7)CooperativeContinuationR26.poll();
            int r=queue[j];
            Frozen f=tickets[r%WAIT];
            if(f.time!=r||r>=t||t-r>WAIT)throw new IllegalStateException("R24_TRAIL_TICKET");
            if(known(r,before))observe(f,t);
            else if(t-r<WAIT&&cut!=Cut.NO_DELAY)queue[keep++]=r;
            else if(audit!=null)audit.expired++;
        }
        size=keep;
    }
    private void run(int end,double[] out){
        Arrays.fill(out,Double.NaN);
        long last=-1;
        for(int t=0;t<end;t++){
            if((t&1)==0)CooperativeContinuationR26.poll();
            long at=d.causal.before(t);
            if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(last<=0||at<=last))){
                if(audit!=null){audit.gaps++;audit.expired+=size;}
                if(growth!=null)for(var learner:growth)learner.reset();
                first=t;size=0;bank.clear();Arrays.fill(weights,1./E);
            }
            last=at;
            if(!d.legacyIdentityR31&&at<=0)continue;
            release(t,at);
            int r=t-1;
            while(r>=first&&t-r<=MAX_LAG&&!known(r,at))r--;
            if(r<first||t-r>MAX_LAG||cut==Cut.NO_DELAY&&r<t-1)continue;
            Frozen ticket=tickets[t%WAIT];
            contexts(ticket,t,r,at);
            predict(ticket,t,r,out);
            if(cut!=Cut.FROZEN){
                queue[size++]=t;
                if(audit!=null&&ticket.published)audit.issued++;
            }
        }
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,Cut cut,Audit audit){
        if(end<0||end>d.size()||end>10000||out.length<end*K||!pos(tp)||cut==null||invalid(n)!=null)
            throw new IllegalArgumentException("R24_TRAIL_SCOPE");
        new TrajectoryTreeR24(n,d,tp,labels,cut,audit).run(end,out);
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var priority=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var req=f.memoryBudgetR31().tryAcquire(n.op,priority,BYTES,()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(MemoryBudgetR31.Lease lease=req.lease){
            fill(n,f.data,tp,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
