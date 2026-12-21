package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * An event-time interpretation of a fitted atom. Distinct from resuming the
 * original streaming counters. A previously late observation is allowed to
 * affect a new forecast. It cannot change an earlier vector, a selector or a
 * settlement. Real segment boundaries stop both contributions and forecasts.
 *
 * PATH integrates over an unobserved source state by sum-product over a
 * fitted source transition matrix followed by the fitted target channel.
 * Only known endpoints train either matrix. The marginal is never an input
 * event. WINDOW indexes observables by issue age, including late arrivals.
 */
final class ArrivalPathR24 {
    static final String PATH="arrival_path",WINDOW="arrival_window",ABI="R24_ARRIVAL_PATH_1";
    static final int WORK=1536,BYTES=104*1024;
    private static final int K=10,MAX_HIDDEN=4;
    enum Cut {FULL,NO_PATH,ON_TIME_ONLY,FROZEN}
    static final class Audit {
        int released,late,pairs,reopened,propagated,withheld,restarts,settled,expired;
    }
    static boolean kind(String op){return PATH.equals(op)||WINDOW.equals(op);}
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(Node k:n.kids)if(present(k))return true;
        return false;
    }
    static String transform(String raw){
        switch(raw){
            case "trans1":case "trans2":case "crosscond":return PATH;
            case "freq":case "meangap":case "gap":case "gaprank":case "regime":case "fdecay":
            case "freqnb":return WINDOW;
            default:return null;
        }
    }
    static String invalid(Node n){
        return n.kids.length!=1||!kind(n.op)||!n.op.equals(transform(n.kids[0].op))||!n.kids[0].leaf()
                ?"TYPE:ARRIVAL_ATOM":null;
    }
    private static final class Matrix {
        final int[] counts=new int[K*K],total=new int[K];
        void clear(){Arrays.fill(counts,0);Arrays.fill(total,0);}
        void add(int a,int b){
            if(a<0||a>=K||b<0||b>=K)throw new IllegalArgumentException("R24_MATRIX_CATEGORY");
            counts[a*K+b]++;total[a]++;
        }
        void multiply(double[] from,double[] to){
            Arrays.fill(to,0);
            for(int a=0;a<K;a++)if(from[a]>0){
                double w=from[a]/(total[a]+10.);
                for(int b=0;b<K;b++)to[b]+=w*(counts[a*K+b]+1.);
            }
        }
    }
    private final ReplayDatasetR27 d;
    private final int[][] labels;
    private final Cut cut;
    private final Audit audit;
    private final String atom;
    private final boolean path,decay,age,regime,neighbors;
    private final int target,source,lag,w;
    private final double discount;
    private final Clock clock;
    private final int[] latest=new int[K];
    private final boolean[] seen;
    private final Matrix self=new Matrix(),terminal=new Matrix();
    private final double[] state=new double[K],next=new double[K],count=new double[K];
    private int first,repeat,pairs;
    private double support;

    private ArrivalPathR24(Node n,int tp,Audit a,Clock owner){
        if(!pos(tp)||invalid(n)!=null)throw new IllegalArgumentException("R24_ARRIVAL_SCOPE");
        clock=owner;d=owner.d;cut=owner.cut;labels=owner.labels;seen=owner.seen;
        type(n);
        if(rangeAndCausality(n)!=null)throw new IllegalArgumentException("R24_ARRIVAL_INPUT");
        Node x=n.kids[0];atom=x.op;audit=a;target=tp-1;
        path=PATH.equals(n.op);regime="regime".equals(atom);age="gap".equals(atom)||"gaprank".equals(atom);
        decay="fdecay".equals(atom);neighbors="freqnb".equals(atom);
        source=x.ints.length==0||regime?target:x.ints[0]-1;lag="trans2".equals(atom)?2:1;
        w=regime?x.ints[0]:x.ints.length<2?0:x.ints[1];
        discount=decay?Math.pow(.5,1./w):0;
        reset(0,0);
    }
    private void reset(int at,int size){
        if(audit!=null&&at>0){audit.restarts++;audit.expired+=size;}
        first=at;repeat=pairs=0;support=0;
        Arrays.fill(count,0);Arrays.fill(latest,-1);self.clear();terminal.clear();
    }
    private boolean visible(int i){return i>=first&&seen[i];}
    private void window(int r,double weight){
        if(neighbors){
            count[d.draws[r][(source+K-1)%K]-1]+=.5*weight;
            count[d.draws[r][(source+1)%K]-1]+=.5*weight;
        }else count[d.draws[r][source]-1]+=weight;
        support+=weight;
    }
    private void repetitions(int r,int sign){
        if(!visible(r-1)||!visible(r))return;
        for(int k=0;k<K;k++)if(d.draws[r-1][k]==d.draws[r][k])repeat+=sign;
        pairs+=sign;
    }
    private void advance(int t){
        if(decay){
            for(int k=0;k<K;k++)count[k]*=discount;
            support*=discount;
        }else if(!path&&!age){
            int expired=t-w-1;
            if(visible(expired)){
                if(regime)repetitions(expired,-1);
                else window(expired,-1);
            }
        }
    }
    private void connect(int r,int t){
        if(r>=t||!visible(r-lag)||!visible(r)||cut==Cut.FROZEN)return;
        int a=d.draws[r-lag][source]-1;
        self.add(a,d.draws[r][source]-1);
        terminal.add(a,labels[r][target]-1);
        LearningStepsR24.observed(t);
        if(audit!=null){audit.pairs++;if(r+1<t)audit.reopened++;}
    }
    private void released(int r,int t){
        if(audit!=null){audit.released++;if(t>r+1)audit.late++;}
        // The endpoint that arrives second closes an edge exactly once.
        if(path){
            connect(r,t);connect(r+lag,t);
        }else if(regime){
            if(t-r<=w)repetitions(r,1);
            if(r+1<t&&t-r-1<=w)repetitions(r+1,1);
        }else if(age){
            int k=d.draws[r][source]-1;latest[k]=Math.max(latest[k],r);
        }else if(decay)window(r,StrictMath.pow(discount,t-1-r));
        else if(t-r<=w)window(r,1);
    }
    private boolean forward(int t,double[] output,int offset){
        int r=t-lag,hidden=0;
        while(!visible(r)){
            if(cut==Cut.NO_PATH||r<first||hidden>=MAX_HIDDEN)return false;
            hidden++;r-=lag;
        }
        Arrays.fill(state,0);state[d.draws[r][source]-1]=1;
        for(int h=0;h<hidden;h++){
            self.multiply(state,next);System.arraycopy(next,0,state,0,K);
        }
        terminal.multiply(state,next);
        if(hidden>0){
            double hi=0,lo=1;
            for(double x:next){hi=Math.max(hi,x);lo=Math.min(lo,x);}
            // No invented lower-digit ranking when every path is indifferent.
            if(hi-lo<1.e-10)return false;
            if(audit!=null)audit.propagated++;
        }
        System.arraycopy(next,0,output,offset,K);
        return true;
    }
    private boolean score(int t,double[] output,int o){
        if(path)return forward(t,output,o);
        if(regime){
            if(pairs==0)return false;
            Arrays.fill(output,o,o+K,repeat/(10.*pairs));return true;
        }
        if(age){
            int have=0;
            for(int k=0;k<K;k++){
                if(latest[k]>=first)have++;
                state[k]=latest[k]<first?1:Math.min(1,(t-latest[k])/100.);
            }
            if(have==0)return false;
            if("gaprank".equals(atom))for(int k=0;k<K;k++){
                int v=0;
                for(int j=0;j<K;j++)if(state[j]<state[k]||state[j]==state[k]&&j<k)v++;
                output[o+k]=v/9.;
            }else System.arraycopy(state,0,output,o,K);
            return true;
        }
        if(!(support>0))return false;
        for(int k=0;k<K;k++){
            double share=count[k]/support;
            output[o+k]="meangap".equals(atom)?Math.min(1.,support/(share*support+1)/30.):share;
        }
        return true;
    }
    /**
     * One visibility heap per formula invocation, shared only by
     * operands on the same immutable dataset, label plane, deadline
     * and treatment of late draws. Every disclosure is delivered to
     * each position before the next one becomes visible. The fitted
     * matrices, targets, missing paths and scores remain independent.
     */
    static final class Clock {
        private final ReplayDatasetR27 d;
        private final int[][] labels;
        private final Cut cut;
        private final ArrivalPathR24[] channels;
        private final boolean[] seen;
        private final int[] pending;
        private int first,size,cursor,bound;
        private long last=-1;
        private boolean ready;
        Clock(ReplayDatasetR27 data,int[][] labels,int end,Cut mode,int streams){
            if(end<0||end>data.size()||end>10000||mode==null||streams<1||streams>2*K)
                throw new IllegalArgumentException("R24_ARRIVAL_SCOPE");
            this.labels=labels;cut=mode;d=data;
            seen=new boolean[end];pending=new int[end];channels=new ArrivalPathR24[streams];
        }
        ArrivalPathR24 attach(Node source,int position,Audit audit){
            if(bound==channels.length||cursor!=0)throw new IllegalStateException("R24_ARRIVAL_BIND");
            ArrivalPathR24 channel=new ArrivalPathR24(source,position,audit,this);
            channels[bound++]=channel;return channel;
        }
        private boolean earlier(int a,int b){
            long x=d.knownAtR31[a],y=d.knownAtR31[b];
            return x<y||x==y&&a<b;
        }
        private void enqueue(int i){
            int j=size++;
            while(j>0){
                int k=(j-1)/2;
                if(earlier(pending[k],i))break;
                pending[j]=pending[k];j=k;
            }
            pending[j]=i;
        }
        private int pop(){
            int i=pending[0],v=pending[--size],k=0;
            while(2*k+1<size){
                int j=2*k+1;
                if(j+1<size&&earlier(pending[j+1],pending[j]))j++;
                if(earlier(v,pending[j]))break;
                pending[k]=pending[j];k=j;
            }
            if(size>0)pending[k]=v;
            return i;
        }
        private void release(int r,int t){
            if(r<first||r>=t||seen[r])throw new IllegalStateException("R24_ARRIVAL_DUPLICATE");
            seen[r]=true;
            for(var stream:channels)stream.released(r,t);
        }
        void step(int t){
            if(t!=cursor||t>=seen.length||bound!=channels.length)
                throw new IllegalArgumentException("R24_ARRIVAL_CLOCK");
            cursor++;ready=false;
            long before=d.causal.before(t);
            if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(last<=0||before<=last))){
                for(var stream:channels)stream.reset(t,size);
                first=t;size=0;
            }
            last=before;
            if(!d.legacyIdentityR31&&before<=0)return;
            for(var stream:channels)stream.advance(t);
            if(t>first){
                int r=t-1;
                if(d.legacyIdentityR31||d.recordedDrawKnownByR341(r,before))release(r,t);
                else if(cut!=Cut.ON_TIME_ONLY&&d.recordedDrawKnownByR341(r,Long.MAX_VALUE))enqueue(r);
            }
            while(size>0&&d.knownAtR31[pending[0]]<=before){
                if((size&31)==0)CooperativeContinuationR26.poll();
                release(pop(),t);
            }
            ready=true;
        }
    }
    static ArrivalPathR24 cursor(Node n,ReplayDatasetR27 data,int tp,int[][] labels,int end,Cut mode,Audit a){
        if(mode==null)throw new IllegalArgumentException("R24_ARRIVAL_CURSOR");
        return new Clock(data,labels,end,mode,1).attach(n,tp,a);
    }
    boolean read(int t,double[] out,int offset){
        if(clock.channels.length!=1||offset<0||offset>out.length-K)
            throw new IllegalArgumentException("R24_ARRIVAL_CLOCK");
        clock.step(t);
        return output(t,out,offset);
    }
    private int nextOutput;
    boolean output(int t,double[] out,int offset){
        if(t!=nextOutput||clock.cursor!=t+1||offset<0||offset>out.length-K)
            throw new IllegalArgumentException("R24_ARRIVAL_SNAPSHOT");
        Arrays.fill(out,offset,offset+K,Double.NaN);
        nextOutput++;
        if(!clock.ready)return false;
        boolean offered=score(t,out,offset);
        if(!offered&&audit!=null)audit.withheld++;
        return offered;
    }
    private void run(int end,double[] out){
        Arrays.fill(out,Double.NaN);
        for(int t=0;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            read(t,out,K*t);
        }
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,Cut cut,Audit audit){
        if(out.length<10*end||cut==null)throw new IllegalArgumentException("R24_ARRIVAL_OUTPUT");
        cursor(n,d,tp,labels,end,cut,audit).run(end,out);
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
