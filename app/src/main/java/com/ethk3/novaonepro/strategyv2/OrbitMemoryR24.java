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
    static final int WIDTH=K*K,DIM=CHANNELS+2,WAIT=128,WORK=28672,BYTES=1536*1024;
    static final int LEVELS=8,BUCKET=10,CAP=LEVELS*BUCKET;
    enum Cut { FULL, NO_FRAME, NO_KERNEL, ORDER_TWO, RECENT, STATIC_TIME, NO_DELAY,
        NO_FEEDBACK, TARGET_ONLY, FROZEN }
    static final class Audit {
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
            m.put("totalWeightMovement",changes);m.put("formal",false);return m;
        }
    }
    static final class Receipt {
        final int[] context=new int[K],toReal=new int[K];
        final double[] p=new double[WIDTH];
        final double[] gradient=new double[WIDTH*DIM];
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

    static final class Law {
        final Bank bank=new Bank();
        final double[] theta=new double[DIM],square=new double[DIM];
        private final double[] f=new double[DIM],mean=new double[DIM],step=new double[DIM];
        private final OrbitSpectrumR24.Character signature=new OrbitSpectrumR24.Character();
        private int updated;
        private void features(Atom a,int delta,Cut cut){
            int[] dots=signature.compare(a.context);
            for(int j=0;j<CHANNELS;j++)f[j]=(cut==Cut.NO_KERNEL||cut==Cut.ORDER_TWO&&j>=3)?0:dots[j];
            f[CHANNELS]=cut==Cut.STATIC_TIME?0:24./(24.+delta);
            f[CHANNELS+1]=cut==Cut.STATIC_TIME?0:240./(240.+delta);
        }
        void predict(Receipt x,Cut cut,Audit audit){
            double[] p=x.p,g=x.gradient;
            Arrays.fill(p,1.);Arrays.fill(g,0.);Arrays.fill(mean,0.);
            double z=K;
            signature.reference(x.context);
            for(int layer=0;layer<LEVELS;layer++){
                if(bank.count[layer]==0)break;
                for(int i=0;i<bank.count[layer];i++){
                    Atom a=bank.atoms[bank.at(layer,i)];
                    int delta=x.row-a.row;require(delta>0);
                    if(cut==Cut.RECENT&&delta>24)continue;
                    if(audit!=null)audit.oldest=Math.max(audit.oldest,delta);
                    features(a,delta,cut);
                    double projection=0;
                    for(int k=0;k<DIM;k++)projection+=theta[k]*f[k];
                    // Smooth bounded log tilt. Keep the derivative of
                    // this saturation, including for extreme matches.
                    double gain=1./StrictMath.sqrt(1+projection*projection/64.);
                    double weight=(1<<layer)*StrictMath.exp(projection*gain)/(1+delta/720.);
                    double jac=weight*gain*gain*gain;
                    z+=weight;
                    for(int k=0;k<DIM;k++)mean[k]+=f[k]*=jac;
                    for(int r=0;r<K;r++){
                        int cell=x.toReal[r]*K+x.toReal[a.answer[r]];
                        p[cell]+=weight;
                        int start=cell*DIM;
                        for(int k=0;k<DIM;k++)g[start+k]+=f[k];
                    }
                }
            }
            for(int k=0;k<DIM;k++)mean[k]/=z;
            x.issued=false;
            for(int i=0;i<WIDTH;i++){
                int offset=i*DIM;
                for(int k=0;k<DIM;k++)g[offset+k]=g[offset+k]/p[i]-mean[k];
                p[i]/=z;
                require(p[i]>0&&p[i]<1);
                if(Math.abs(p[i]-.1)>1.e-12)x.issued=true;
            }
        }
        void learn(Receipt x,int[] y,int target,int now,Cut cut,Audit audit){
            require(now>x.row&&now>=updated);
            if(cut!=Cut.NO_FEEDBACK&&x.issued){
                Arrays.fill(step,0.);
                for(int r=0;r<K;r++){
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
    private final int[] pending=new int[WAIT],answer=new int[K],inverse=new int[K];
    private int count;
    private OrbitMemoryR24(Node n,ReplayDatasetR27 d,int target,int[][] labels,Cut cut,Audit audit){
        this.target=target-1;this.labels=labels;this.cut=cut;this.audit=audit;
        transport=TRANSPORT.equals(n.op)&&cut!=Cut.NO_FRAME;
        clocks=n.ints[0];word=n.ints[1];clock=new Clock(d);
    }
    private void settle(){
        int keep=0;
        for(int i=0;i<count;i++){
            int row=pending[i];var x=receipts[row%WAIT];int delay=clock.t-row;
            require(delay>=1&&delay<=WAIT&&x.row==row&&x.source>=clock.first);
            if(!clock.visible(row)){
                if(delay<WAIT&&cut!=Cut.NO_DELAY)pending[keep++]=row;
                else if(audit!=null)audit.expired++;
                continue;
            }
            // Only outcomes come from the counterfactual tape. The
            // source and all reference assignments are always original.
            relative(labels[row],clock.d.draws[x.source],answer,inverse);
            laws[x.lag].learn(x,answer,target,clock.t,cut,audit);
            LearningStepsR24.observed(clock.t);
            if(audit!=null){
                audit.received++;
                if(x.issued)audit.settled++;
                if(delay>1)audit.delayed++;
            }
        }
        count=keep;
    }

    private void describe(Receipt x){
        var d=clock.d;
        var m=new LinkedHashMap<String,Object>();m.put("abi",ABI);m.put("formal",false);
        m.put("word",word);m.put("clocks",clocks);m.put("transport",transport);
        m.put("issue",d.issues[x.row]);m.put("before",clock.before);m.put("age",x.lag+1);
        var rows=new ArrayList<Object>();
        for(int j=-1;j<3;j++){
            if(j>=0&&(frame.available&1<<j)==0)continue;
            int t=j<0?x.source:frame.rows[j];
            rows.add(Arrays.asList(d.issues[t],d.ordinals[t],d.knownAtR31[t],d.draws[t].clone()));
        }
        m.put("inputs",rows);m.put("assignment",x.context.clone());m.put("marginals",x.p.clone());
        m.put("coefficients",laws[x.lag].theta.clone());audit.example=m;
    }
    private void run(int end,double[] out){
        Arrays.fill(out,Double.NaN);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            if(clock.advance(t)){
                if(audit!=null){audit.resets++;audit.expired+=count;}
                count=0;Arrays.fill(laws,null);
            }
            settle();
            if(clock.source<0||cut==Cut.NO_DELAY&&clock.source!=t-1||!frame.read(clock,clocks,word)){
                if(audit!=null)audit.missing++;
                continue;
            }
            int index=t%WAIT;
            if(receipts[index]==null)receipts[index]=new Receipt();
            var x=receipts[index];x.start(clock,frame,word,transport);
            if(laws[x.lag]==null)laws[x.lag]=new Law();
            laws[x.lag].predict(x,cut,audit);
            if(audit!=null){
                audit.opened++;
                if(x.issued){
                    audit.issued++;audit.lags[x.lag]++;
                    if(audit.example==null)describe(x);
                }
            }
            if(x.issued||cut==Cut.FROZEN)for(int s=0;s<K;s++)
                out[t*K+clock.d.draws[x.source][s]-1]=x.p[target*K+s];
            if(cut!=Cut.FROZEN)pending[count++]=t;
        }
    }
    static void fill(Node n,ReplayDatasetR27 d,int target,int[][] labels,int end,double[] out,Cut cut,Audit audit){
        require(valid(n)&&end>=0&&end<=d.size()&&end<=10000&&out.length>=end*K&&target>=1&&target<=K&&cut!=null);
        new OrbitMemoryR24(n,d,target,labels,cut,audit).run(end,out);
    }
    static void evaluate(Node n,FeatureCacheR27 f,int target,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var priority=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var request=f.memoryBudgetR31().tryAcquire(n.op,priority,BYTES,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(var lease=request.lease){fill(n,f.data,target,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);}
    }
}
