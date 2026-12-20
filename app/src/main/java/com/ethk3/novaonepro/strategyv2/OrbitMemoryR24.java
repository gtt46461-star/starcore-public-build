package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Conditional density over complete assignments, not ten independent
 * digit picks. Full historical permutations are atoms. The prior is a
 * uniform mixture of K cyclic assignments. Reweighting a complete atom
 * preserves every row and column sum, exactly, without reconstruction.
 *
 * orbit_memory asks if two movement contexts have related outcomes.
 * orbit_frame learns a transfer law in moving coordinates and converts
 * the same law back through the newly observed permutation. These can
 * disagree even if pairwise context similarities are all equal.
 *
 * The loss is the mean negative log marginal for one revealed draw,
 * never ten artificial tickets. Save the derivatives for all outcomes
 * at issue time; a future observation cannot alter the neighbourhood,
 * weights or normalizer used in a delayed gradient.
 */
final class OrbitMemoryR24 {
    static final int WIDTH=K*K,DIM=CHANNELS+2,WAIT=128,BYTES=4000*1024;
    static final int LEVELS=8,BUCKET=10,CAP=LEVELS*BUCKET;
    enum Cut { FULL, NO_FRAME, NO_KERNEL, ORDER_TWO, RECENT, STATIC_TIME, NO_DELAY,
        NO_FEEDBACK, TARGET_ONLY, FROZEN, LEGACY_BANK, NO_SEGMENT, NO_AXES, NO_ORBITS }
    static final class Audit {
        final ExchangeMemoryR24.Log exact=new ExchangeMemoryR24.Log();
        int opened,issued,received,settled,delayed,expired,missing,resets,reduced,oldest;
        final int[] lags=new int[MAX_LAG];
        final double[] changes=new double[DIM];
        Map<String,Object> example;
        Map<String,Object> report(){
            var m=new LinkedHashMap<String,Object>();
            m.put("offered",opened);m.put("issued",issued);m.put("updateRows",received);
            m.put("settled",settled);m.put("delayed",delayed);m.put("expired",expired);
            m.put("wait",missing);m.put("gaps",resets);m.put("lags",lags);m.put("compacted",reduced);
            m.put("maxIssueDistance",oldest);m.put("observation",example);
            m.put("moments",exact.report());
            m.put("totalWeightMovement",changes);m.put("formal",false);return m;
        }
    }
    static final class Receipt {
        final int[] context=new int[K],toReal=new int[K];
        final double[] p=new double[WIDTH];
        final double[] gradient=new double[WIDTH*DIM];
        final ExchangeMemoryR24.Stamp exact;
        Receipt(){this(true);}
        final byte[] issuedMap;
        int n;
        double normalizer;
        boolean deferred;
        Receipt(boolean enriched){
            exact=enriched?new ExchangeMemoryR24.Stamp():null;
            issuedMap=enriched?new byte[CAP*K]:null;
        }
        boolean framed,issued;
        int row,source,lag;
        void start(Clock c,Frame f,int word,boolean transport){
            f.apply(word,context);
            row=c.t;source=c.source;lag=row-source-1;
            framed=transport;
            if(framed)invert(context,toReal);
            else for(int s=0;s<K;s++)toReal[s]=s;
        }
    }
    static final class Atom {
        int row;
        final int[] context=new int[K],answer=new int[K];
        void copy(Atom a){
            row=a.row;
            System.arraycopy(a.context,0,context,0,K);
            System.arraycopy(a.answer,0,answer,0,K);
        }
        void encode(Receipt r,int[] y){
            row=r.row;System.arraycopy(r.context,0,context,0,K);
            if(r.framed)act(answer,context,y);
            else System.arraycopy(y,0,answer,0,K);
        }
    }
    /**
     * Dyadic compaction by receipt order. Promote one of each pair of
     * evicted observations with twice its previous mass, alternating
     * which side is represented. No target label, similarity, win, or
     * forecast value influences retention. Decay uses actual issue age,
     * and a delayed result cannot enter before it is known. This is a
     * bounded approximation of the old tail, not extra outcome evidence.
     */
    static final class Bank {
        final Atom[] atoms=new Atom[CAP];
        final int[] begin=new int[LEVELS],count=new int[LEVELS],flips=new int[LEVELS];
        private int at(int level,int pos){return level*BUCKET+(begin[level]+pos)%BUCKET;}
        private Atom allocate(int level,Audit log){
            if(count[level]==BUCKET){
                if(level+1<LEVELS){
                    Atom keep=atoms[at(level,flips[level]++&1)];
                    allocate(level+1,log).copy(keep);
                    if(log!=null)log.reduced++;
                    count[level]-=2;begin[level]=(begin[level]+2)%BUCKET;
                }else{
                    count[level]--;begin[level]=(begin[level]+1)%BUCKET;
                }
            }
            int n=at(level,count[level]++);
            if(atoms[n]==null)atoms[n]=new Atom();
            return atoms[n];
        }
        void add(Receipt x,int[] y,Audit log){allocate(0,log).encode(x,y);}
        int mass(){
            int n=0;for(int h=0;h<LEVELS;h++)n+=count[h]<<h;return n;
        }
    }

    // Use the exact set of nonzero derivative channels. A full feature
    // adds one accumulator read and one add per cell per retained
    // assignment, plus a quotient and subtraction at normalization.
    // Skip the whole vector for a fixed, untrained counterfactual. This
    // does not skip any outcome or mask, and never discounts a full pass.
    private static int[] directions(Cut c){
        int[] result=new int[DIM];int n=0;
        for(int i=0;i<DIM;i++){
            if(c==Cut.NO_FEEDBACK||c==Cut.FROZEN)continue;
            if(c==Cut.NO_KERNEL&&i<CHANNELS||c==Cut.STATIC_TIME&&i>=CHANNELS
                    ||c==Cut.ORDER_TWO&&i>=3&&i<CHANNELS)continue;
            result[n++]=i;
        }
        return Arrays.copyOf(result,n);
    }
    static int bytes(Node n){return enriched(n.op)?BYTES:1536*1024;}
    static final int BASE_WORK=28672,CYCLIC_WORK=6144,COUNT_WORK=8448;
    static final int WORK=(int)work(Cut.FULL);
    static long work(Cut c){
        int atoms=c==Cut.RECENT?ExchangeMemoryR24.SHORT:CAP;
        int rows=c==Cut.TARGET_ONLY?1:K;
        int dim=directions(c).length;
        int removed=2*((CAP+K)*K*DIM-(atoms+K)*rows*dim);
        // Recent records contain at most one original ticket per issue.
        // Do not discount bank iteration, projections, or label clocks.
        boolean none=c==Cut.RECENT||c==Cut.NO_ORBITS||c==Cut.NO_AXES;
        if(c==Cut.LEGACY_BANK)return BASE_WORK;
        int updates=2*(atoms+K)*rows*dim;
        if(dim>0&&rows==K){
            // Copy d(weight)/d(theta), then contract once per atom,
            // matching each cell and subtracting the held normalizer.
            int compact=3*atoms*dim+2*atoms*rows+2*rows*dim+120;
            removed+=updates-compact;
        }
        return BASE_WORK-removed+COUNT_WORK+(none?0:CYCLIC_WORK);
    }
    static long panelWork(){
        // The two new readouts share one kernel, one set of
        // archived sufficient statistics and one pass through the clock.
        // Charge an additional full posterior over the three global axes
        // along with the extra output vectors and their scoring below.
        return BASE_WORK+work(Cut.NO_AXES)+CYCLIC_WORK+3072;
    }
    static final class Law {
        final Bank bank=new Bank();
        final double[] theta=new double[DIM],square=new double[DIM];
        private final double[] f=new double[DIM],mean=new double[DIM],step=new double[DIM];
        private final OrbitSpectrumR24.Character signature=new OrbitSpectrumR24.Character();
        private int updated;
        private void features(Atom a,int delta,Cut cut){
            int[] dots=cut==Cut.NO_KERNEL?null:signature.compare(a.context);
            for(int j=0;j<CHANNELS;j++)f[j]=(cut==Cut.NO_KERNEL||cut==Cut.ORDER_TWO&&j>=3)?0:dots[j];
            f[CHANNELS]=cut==Cut.STATIC_TIME?0:24./(24.+delta);
            f[CHANNELS+1]=cut==Cut.STATIC_TIME?0:240./(240.+delta);
        }
        // The on-line loss needs the derivative only along the observed
        // matching. Keep each pre-draw derivative once, together with
        // the assignment and its normalizer, until its result is known.
        // This avoids building 100 Jacobian rows for unanswered tickets.
        private final double[] inverse=new double[K];
        private void contract(Receipt x,int[] y){
            for(int i=0;i<K;i++)inverse[i]=1./(x.normalizer*x.p[i*K+y[i]]);
            for(int i=0;i<x.n;i++){
                double scale=0;
                int start=i*K;
                for(int j=0;j<K;j++)if(x.issuedMap[start+j]==y[j])scale+=inverse[j];
                if(scale==0)continue;
                int first=i*DIM;
                for(int k:indices)step[k]+=scale*x.gradient[first+k];
            }
            for(int k:indices)step[k]-=K*x.gradient[CAP*DIM+k];
        }
        private Cut mode;
        private int[] indices;
        void predict(Receipt x,Cut cut,Audit audit){predict(x,cut,audit,-1);}
        void predict(Receipt x,Cut cut,Audit audit,int target){
            if(mode!=cut){indices=directions(cut);mode=cut;}
            boolean only=target>=0&&cut==Cut.TARGET_ONLY;
            // Legacy operators and their exact ablation use the same
            // floating point order as the previous installation.
            x.deferred=x.issuedMap!=null&&target>=0&&!only&&indices.length!=0;
            x.n=0;
            double[] p=x.p,g=x.gradient;
            Arrays.fill(p,1.);Arrays.fill(g,0.);Arrays.fill(mean,0.);
            double z=K;
            if(indices.length!=0&&cut!=Cut.NO_KERNEL)signature.reference(x.context);
            for(int layer=0;layer<LEVELS;layer++){
                if(bank.count[layer]==0)break;
                for(int i=0;i<bank.count[layer];i++){
                    Atom a=bank.atoms[bank.at(layer,i)];
                    int delta=x.row-a.row;require(delta>0);
                    if(cut==Cut.RECENT&&delta>24)continue;
                    if(audit!=null)audit.oldest=Math.max(audit.oldest,delta);
                    if(indices.length!=0)features(a,delta,cut);
                    double projection=0;
                    for(int k:indices)projection+=theta[k]*f[k];
                    // Smooth bounded log tilt. Keep the derivative of
                    // this saturation, including for extreme matches.
                    double gain=1./StrictMath.sqrt(1+projection*projection/64.);
                    double weight=(1<<layer)*StrictMath.exp(projection*gain)/(1+delta/720.);
                    double jac=weight*gain*gain*gain;
                    z+=weight;
                    for(int k:indices)mean[k]+=f[k]*=jac;
                    int at=x.n;
                    if(x.deferred){
                        for(int k:indices)g[DIM*at+k]=f[k];
                        x.n++;
                    }
                    for(int r=0;r<K;r++){
                        int cell=x.toReal[r]*K+x.toReal[a.answer[r]];
                        p[cell]+=weight;
                        if(x.deferred){
                            x.issuedMap[at*K+x.toReal[r]]=(byte)x.toReal[a.answer[r]];
                            continue;
                        }
                        if(only&&x.toReal[r]!=target)continue;
                        int start=cell*DIM;
                        for(int k:indices)g[start+k]+=f[k];
                    }
                }
            }
            x.normalizer=z;
            for(int k:indices){
                mean[k]/=z;
                if(x.deferred)g[CAP*DIM+k]=mean[k];
            }
            x.issued=false;
            for(int i=0;i<WIDTH;i++){
                int offset=i*DIM;
                if(!x.deferred&&(!only||i/K==target))for(int k:indices)g[offset+k]=g[offset+k]/p[i]-mean[k];
                p[i]/=z;
                require(p[i]>0&&p[i]<1);
                if(Math.abs(p[i]-.1)>1.e-12)x.issued=true;
            }
        }
        void learn(Receipt x,int[] y,int target,int now,Cut cut,Audit audit){
            require(now>x.row&&now>=updated);
            if(cut!=Cut.NO_FEEDBACK&&x.issued){
                Arrays.fill(step,0.);
                if(x.deferred)contract(x,y);
                else for(int r=0;r<K;r++){
                    if(cut==Cut.TARGET_ONLY&&r!=target)continue;
                    int cell=(r*K+y[r])*DIM;
                    for(int k=0;k<DIM;k++)step[k]+=x.gradient[cell+k];
                }
                double scale=(cut==Cut.TARGET_ONLY?1.:1./K)*128./(127.+now-x.row);
                double decay=StrictMath.exp((updated-now)/512.);
                for(int j=0;j<DIM;j++){
                    double v=step[j]*scale;
                    square[j]=square[j]*decay+v*v;
                    double prev=theta[j];
                    theta[j]=Math.max(-3,Math.min(3,prev*decay+.35*v/StrictMath.sqrt(1+square[j])));
                    require(Double.isFinite(theta[j]));
                    if(audit!=null)audit.changes[j]+=Math.abs(theta[j]-prev);
                }
                updated=now;
            }
            bank.add(x,y,audit);
        }
    }

    private final int target,clocks,word;
    private final boolean transport;
    private final Cut cut;
    private final Audit audit;
    private final int[][] labels;
    private final Clock clock;
    private final Frame frame=new Frame();
    private final Receipt[] receipts=new Receipt[WAIT];
    private final Law[] laws=new Law[MAX_LAG];
    private final ExchangeMemoryR24[] learners=new ExchangeMemoryR24[MAX_LAG];
    private final boolean useExact;
    private final int[] pending=new int[WAIT],answer=new int[K],inverse=new int[K];
    private int count;
    private OrbitMemoryR24(Node n,ReplayDatasetR27 d,int target,int[][] labels,Cut cut,Audit audit){
        this.target=target-1;this.labels=labels;this.cut=cut;this.audit=audit;
        transport=TRANSPORT.equals(channel(n.op))&&cut!=Cut.NO_FRAME;
        useExact=enriched(n.op)&&cut!=Cut.FROZEN&&cut!=Cut.LEGACY_BANK;
        clocks=n.ints[0];word=n.ints[1];clock=new Clock(d);
    }
    private void settle(){
        int keep=0;
        for(int i=0;i<count;i++){
            int row=pending[i];var x=receipts[row%WAIT];int delay=clock.t-row;
            require(delay>=1&&delay<=WAIT&&x.row==row&&x.source>=clock.first);
            if(!clock.visible(row)){
                if(delay<WAIT&&cut!=Cut.NO_DELAY)pending[keep++]=row;
                else {
                    if(useExact){x.exact.created=-1;x.exact.owner=null;}
                    if(audit!=null)audit.expired++;
                }
                continue;
            }
            // Only outcomes come from the counterfactual tape. The
            // source and all reference assignments are always original.
            relative(labels[row],clock.d.draws[x.source],answer,inverse);
            if(useExact)learners[x.lag].consume(x,answer,clock.t);
            laws[x.lag].learn(x,answer,target,clock.t,cut,audit);
            LearningStepsR24.observed(clock.t);
            if(audit!=null){
                audit.received++;
                if(useExact?x.exact.available:x.issued)audit.settled++;
                if(delay>1)audit.delayed++;
            }
        }
        count=keep;
    }

    private void describe(Receipt x){
        var d=clock.d;
        var m=new LinkedHashMap<String,Object>();m.put("abi",useExact?ABI:PRIOR_ABI);m.put("formal",false);
        m.put("word",word);m.put("clocks",clocks);m.put("transport",transport);
        m.put("issue",d.issues[x.row]);m.put("before",clock.before);m.put("age",x.lag+1);
        var rows=new ArrayList<Object>();
        for(int j=-1;j<3;j++){
            if(j>=0&&(frame.available&1<<j)==0)continue;
            int t=j<0?x.source:frame.rows[j];
            rows.add(Arrays.asList(d.issues[t],d.ordinals[t],d.knownAtR31[t],d.draws[t].clone()));
        }
        m.put("inputs",rows);m.put("assignment",x.context.clone());m.put("marginals",(useExact?x.exact.mix:x.p).clone());
        if(useExact)m.put("kernel",x.p.clone());
        m.put("coefficients",laws[x.lag].theta.clone());audit.example=m;
    }
    private CycleLawR24.Tape tape;
    private double[] global;
    static void panel(Node n,ReplayDatasetR27 d,int target,int[][] labels,int end,
                      double[] old,double[] whole,double[] direct){
        require(valid(n)&&enriched(n.op)&&end>=0&&end<=d.size()&&end<=10000&&target>=1&&target<=K
                &&old.length>=end*K&&whole.length>=end*K&&direct.length>=end*K
                &&old!=whole&&whole!=direct&&old!=direct);
        // Only the pre-upgrade comparator retains the old dense Jacobian.
        fill(n,d,target,labels,end,old,Cut.LEGACY_BANK,null);
        var batch=new OrbitMemoryR24(n,d,target,labels,Cut.NO_AXES,null);
        batch.global=whole;
        Arrays.fill(whole,Double.NaN);
        batch.run(end,direct);
    }
    private void run(int end,double[] out){
        Arrays.fill(out,Double.NaN);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            if(clock.advance(t)){
                if(audit!=null){audit.resets++;audit.expired+=count;}
                if(useExact)for(int i=0;i<count;i++){
                    var stamp=receipts[pending[i]%WAIT].exact;
                    stamp.created=-1;stamp.owner=null;
                }
                count=0;Arrays.fill(laws,null);Arrays.fill(learners,null);
            }
            settle();
            if(clock.source<0||cut==Cut.NO_DELAY&&clock.source!=t-1||!frame.read(clock,clocks,word)){
                if(audit!=null)audit.missing++;
                continue;
            }
            int index=t%WAIT;
            if(receipts[index]==null)receipts[index]=new Receipt(useExact);
            var x=receipts[index];x.start(clock,frame,word,transport);
            if(laws[x.lag]==null)laws[x.lag]=new Law();
            laws[x.lag].predict(x,cut,audit,target);
            if(useExact){
                if(learners[x.lag]==null){
                    learners[x.lag]=new ExchangeMemoryR24(target,cut,audit==null?null:audit.exact);
                    if(global!=null)learners[x.lag].startPanel();
                    if(tape!=null)learners[x.lag].attach(tape);
                }
                learners[x.lag].predict(x);
            }
            boolean ready=useExact?x.exact.available:x.issued;
            if(audit!=null){
                audit.opened++;
                if(ready){
                    audit.issued++;audit.lags[x.lag]++;
                    if(audit.example==null)describe(x);
                }
            }
            if(ready||cut==Cut.FROZEN)for(int s=0;s<K;s++)
                out[t*K+clock.d.draws[x.source][s]-1]=(useExact?x.exact.mix:x.p)[target*K+s];
            if(global!=null){
                var m=learners[x.lag];
                for(int s=0;s<K;s++){
                    int cell=t*K+clock.d.draws[x.source][s]-1;
                    if(m.globalAvailable)global[cell]=m.globalAt(target*K+s);
                }
            }
            if(cut!=Cut.FROZEN)pending[count++]=t;
        }
    }
    static void fill(Node n,ReplayDatasetR27 d,int target,int[][] labels,int end,double[] out,Cut cut,Audit audit){
        fill(n,d,target,labels,end,out,cut,audit,null);
    }
    static void fill(Node n,ReplayDatasetR27 d,int target,int[][] labels,int end,double[] out,
                     Cut cut,Audit audit,CycleLawR24.Tape shared){
        require(valid(n)&&end>=0&&end<=d.size()&&end<=10000&&out.length>=end*K&&target>=1&&target<=K&&cut!=null);
        var loop=new OrbitMemoryR24(n,d,target,labels,cut,audit);
        if(shared!=null){
            require(audit==null);shared.start(n,d,labels,target,end,cut);loop.tape=shared;
        }
        loop.run(end,out);
        if(shared!=null)shared.finish();
    }
    static void evaluate(Node n,FeatureCacheR27 f,int target,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var priority=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var request=f.memoryBudgetR31().tryAcquire(n.op,priority,bytes(n),()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(var lease=request.lease){fill(n,f.data,target,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);}
    }
}
