package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Conditional distribution over a moving source position, using a learned
 * positive kernel. Never compare digit magnitudes. Every pair of positions
 * has three signed coordinates: agreement of two parent rankings, order
 * transported through a fitted permutation word, and their tensor product.
 *
 * Split each historical interval into two non-overlapping halves. For
 * coordinate j and half h store signed sums S_hjy by outcome y. Let
 * C_hjy = S_hjy - mean_h(x_j) * n_hy. Fit a diagonal metric with
 * w_j = max(0, dot(C_old,j, C_recent,j))^2. A reversal cannot use its
 * earlier success as support for the opposite effect. The fit is rebuilt
 * as feedback crosses each half boundary, without looking at this label.
 *
 * K(x,z)=1+sum(w_j*x_j*z_j)/sum(w_j) is PSD and nonnegative, including
 * ties (zero). The kernel sum by outcome is available exactly from S.
 * A symmetric half-count prior keeps every probability positive. If no
 * effect replicates, use the pooled conditional law over source positions.
 * No current model or chart can rewrite an already issued distribution.
 */
final class RelationalKernelR24 {
    static final String OP="set_relation_kernel",ABI="R24_CROSS_INTERVAL_KERNEL_1";
    static final int PAIRS=K*(K-1)/2,FEATURES=3*PAIRS,WORK=196608;
    static final int H=AssignmentR24.H;
    // Up to 8001 x 135 signed entries, 12 interval tables, metadata and
    // at most 128 frozen distributions. No dense issue-by-issue Gram matrix.
    static final int BYTES=1728*1024;
    static final int SIZE=AssignmentR24.span(H-1)+1;
    static int width(int h){return AssignmentR24.span(h);}
    static String axis(int k){
        if(k<0||k>2)throw new IllegalArgumentException("R24_KERNEL_AXIS");
        return k==0?"双父排序一致性":k==1?"位置路径保序":"排序与位置路径交互";
    }
    static final class Log {
        int scored,prior=-1,changed,pooled,conditional,switches,transfers,expired;
        final int[] windows=new int[H],principal=new int[3];
        double loss,reference,conditioning;
        Map<String,Object> summary(){
            var r=new LinkedHashMap<String,Object>();
            r.put("abi",ABI);r.put("windows",windows);r.put("axes",principal);
            r.put("scored",scored);r.put("reordered",changed);r.put("pooled",pooled);
            r.put("conditional",conditional);r.put("switches",switches);
            r.put("moved",transfers);r.put("expired",expired);
            r.put("loss",loss);r.put("marginalLoss",reference);r.put("crossMass",conditioning);
            return r;
        }
    }
    static final class Half {
        int size;
        final int[] outcomes=new int[K],sum=new int[FEATURES],signed=new int[FEATURES*K];
        void clear(){
            size=0;Arrays.fill(outcomes,0);Arrays.fill(sum,0);Arrays.fill(signed,0);
        }
        void put(byte[] data,int off,int y,int delta){
            size+=delta;outcomes[y]+=delta;
            if(outcomes[y]<0||outcomes[y]>size)throw new IllegalStateException("R24_KERNEL_COUNT");
            for(int j=0;j<FEATURES;j++){
                int x=delta*data[off+j];
                sum[j]+=x;signed[j*K+y]+=x;
            }
        }
    }
    static final class Interval {
        final Half older=new Half(),recent=new Half();
        final double[] delta=new double[K],mass=new double[3];
        int terms;
        void clear(){older.clear();recent.clear();}
        int size(){return older.size+recent.size;}
        int count(int y){return older.outcomes[y]+recent.outcomes[y];}

        // Use integer centering. All intervals <=8000, so all products,
        // differences and ten-term sums fit signed 64-bit arithmetic.
        void predict(byte[] z,double[] out,int at,boolean pooled){
            Arrays.fill(delta,0.);Arrays.fill(mass,0.);terms=0;
            int a=older.size,b=recent.size;
            double total=0.;
            if(!pooled&&a>1&&b>1)for(int j=0;j<FEATURES;j++){
                int pos=j*K,sa=older.sum[j],sb=recent.sum[j];
                if(Math.abs(sa)==a||Math.abs(sb)==b)continue;
                long match=0L;
                for(int y=0;y<K;y++){
                    int u=a*older.signed[pos+y]-sa*older.outcomes[y];
                    int v=b*recent.signed[pos+y]-sb*recent.outcomes[y];
                    match+=(long)u*v;
                }
                if(match<=0)continue;
                double w=match*(double)match;
                total+=w;
                if(z[j]!=0){mass[j/PAIRS]+=w;terms++;}
                double contribution=z[j]*w;
                for(int y=0;y<K;y++)delta[y]+=contribution*(older.signed[pos+y]+recent.signed[pos+y]);
            }
            double norm=0.;
            for(int y=0;y<K;y++){
                double cell=count(y)+(total==0.?0.:delta[y]/total);
                if(!(cell>=-1.e-7&&cell<=2*count(y)+1.e-7))throw new IllegalStateException("R24_KERNEL_MASS");
                norm+=out[at+y]=.5+Math.max(0.,cell);
            }
            for(int y=0;y<K;y++)out[at+y]/=norm;
            if(total>0.)for(int j=0;j<3;j++)mass[j]/=total;
        }
    }

    static final class Ticket {
        int index,left,right,mask,best,principal,terms,active;
        double conditional;
        final byte[] z=new byte[FEATURES];
        final int[] sourceSlot=new int[K];
        final double[] forecast=new double[H*K],posted=new double[K],pooled=new double[K],weight=new double[H];
    }

    final Interval[] window=new Interval[H];
    private final byte[] zHistory=new byte[SIZE*FEATURES],winner=new byte[SIZE];
    private final int[] stamp=new int[SIZE],queue=new int[WAIT];
    private final Ticket[] tickets=new Ticket[WAIT];
    private final double[] weight=new double[H],axisShare=new double[3];
    private final double[] left=new double[K],right=new double[K];
    private final int[] path=new int[K];
    private final OrbitSpectrumR24.Frame moving=new OrbitSpectrumR24.Frame();
    final Audit audit;
    final Log log;
    final Cut mode;
    int pending,updates,scored;
    RelationalKernelR24(Cut mode,Audit audit){
        this.mode=mode;this.audit=audit;
        log=audit==null?null:(audit.kernel=new Log());
        for(int i=0;i<H;i++)window[i]=new Interval();
        reset();
    }
    private void reset(){
        Arrays.fill(stamp,-1);
        Arrays.fill(weight,1./H);
        for(Interval row:window)row.clear();
        pending=updates=scored=0;
        if(log!=null)log.prior=-1;
    }
    private void move(int h,int origin,boolean leaving){
        if(origin<0)return;
        int k=origin%SIZE;
        if(stamp[k]!=origin)return;
        var w=window[h];int at=k*FEATURES,y=winner[k];
        if(leaving)w.older.put(zHistory,at,y,-1);
        else{
            w.recent.put(zHistory,at,y,-1);
            w.older.put(zHistory,at,y,1);
            if(log!=null)log.transfers++;
        }
    }
    void advance(int t){
        for(int h=0;h<H;h++){
            int n=width(h);
            move(h,t-1-n,true);
            move(h,t-1-n/2,false);
        }
    }
    void store(int origin,int t,byte[] z,int y){
        int lag=t-origin,slot=origin%SIZE;
        if(lag<1||lag>WAIT||stamp[slot]==origin||y<0||y>=K)throw new IllegalStateException("R24_KERNEL_SCHEDULE");
        stamp[slot]=origin;winner[slot]=(byte)y;
        System.arraycopy(z,0,zHistory,slot*FEATURES,FEATURES);
        for(int h=0;h<H;h++){
            int span=width(h);
            if(lag>span)continue;
            Interval w=window[h];
            (lag<=span/2?w.recent:w.older).put(z,0,y,1);
            if(w.older.size>span/2||w.recent.size>span/2)throw new IllegalStateException("R24_KERNEL_AGE");
        }
    }

    private static double brier(double[] x,int offset,int actual){
        double cost=1.-2.*x[offset+actual];
        for(int j=0;j<K;j++)cost+=x[offset+j]*x[offset+j];
        return cost;
    }
    private void settle(Ticket f,int[] draw,int target,int now){
        int mask=0;
        for(int k:draw)if(k>=1&&k<=K)mask|=1<<(k-1);
        if(mask!=(1<<K)-1||draw.length!=K)throw new IllegalStateException("R24_KERNEL_LABEL");
        int winnerDigit=draw[target]-1,y=f.sourceSlot[winnerDigit];
        int lag=now-f.index;
        if(f.active!=0){
            double paid=-StrictMath.log(f.posted[winnerDigit]);
            double reference=-StrictMath.log(f.pooled[winnerDigit]);
            double loss=mode==Cut.OTHER_LOSS?brier(f.posted,0,winnerDigit):paid;
            double sum=0.;
            for(int h=0;h<H;h++){
                if((f.active&1<<h)!=0){
                    double cost=mode==Cut.OTHER_LOSS?brier(f.forecast,h*K,y):-StrictMath.log(f.forecast[h*K+y]);
                    // A sleeping horizon receives the same loss as the
                    // issued mixture. Delayed labels have smaller influence.
                    weight[h]*=StrictMath.exp((loss-cost)/StrictMath.sqrt(lag));
                }
                sum+=weight[h];
            }
            double share=1./(1.+StrictMath.sqrt(++scored));
            for(int h=0;h<H;h++)weight[h]=share/H+(1.-share)*weight[h]/sum;
            if(log!=null){
                log.scored++;log.loss+=paid;log.reference+=reference;
                audit.actionLoss+=paid;
                if(f.mask!=0){
                    int bit=1<<winnerDigit;
                    boolean hit=(bit&f.mask)!=0;
                    if(hit)audit.wins++;else audit.losses++;
                    audit.logLoss+=paid;
                    double mass=0.;
                    for(int j=0;j<K;j++)if(((f.mask&(1<<j))!=0)==hit)mass+=f.posted[j];
                    audit.excess+=StrictMath.log(mass/(hit?.3:.7));
                    if(f.left!=0&&f.right!=0){
                        if(hit&&((f.left|f.right)&bit)==0)audit.added++;
                        if(!hit&&(f.left&f.right&bit)!=0)audit.lost++;
                    }
                }
            }
        }
        store(f.index,now,f.z,y);
        updates++;LearningStepsR24.observed(now);
        if(audit!=null){audit.learned++;if(lag>1)audit.late++;}
    }
    private void release(OrbitSpectrumR24.Clock c,int[][] labels,int target){
        int remain=0;
        for(int i=0;i<pending;i++){
            int t=queue[i],lag=c.t-t;
            var f=tickets[t%WAIT];
            if(lag<1||lag>WAIT||f.index!=t)throw new IllegalStateException("R24_KERNEL_QUEUE");
            if(c.visible(t)){
                if(mode!=Cut.FROZEN)settle(f,labels[t],target,c.t);
            }else if(lag<WAIT)queue[remain++]=t;
            else if(audit!=null){audit.expired++;log.expired++;}
        }
        pending=remain;
    }
    private static int order(double u,double v){return u==v?0:u<v?-1:1;}
    // Axis 0 can distinguish joint agreement from a one-parent explanation.
    // Axis 1 has no parent scores. Axis 2 learns reversal on a specific path.
    static void features(double[] left,double[] right,int[] source,int[] path,byte[] z,Cut cut){
        int key=0;
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            int a=source[i]-1,b=source[j]-1;
            int l=cut==Cut.NO_LEFT?1:order(left[a],left[b]);
            int r=cut==Cut.NO_RIGHT?1:order(right[a],right[b]);
            int transported=cut==Cut.NO_ORBIT?0:path[i]<path[j]?1:-1;
            int agreement=l*r;
            z[key]=(byte)(cut==Cut.LINEAR?0:agreement);
            z[PAIRS+key]=(byte)transported;
            z[2*PAIRS+key]=(byte)(cut==Cut.LINEAR||cut==Cut.QUADRATIC?0:agreement*transported);
            key++;
        }
    }
    private boolean eligible(int h,int age){
        int span=width(h);
        if(mode==Cut.SHORT_ONLY&&span>100||mode==Cut.LONG_ONLY&&span<1000)return false;
        var v=window[h];
        return age>=span&&v.size()>=10&&4*v.older.size>=span&&4*v.recent.size>=span;
    }
    private boolean issue(Node node,OrbitSpectrumR24.Clock c,ScoreInputR31 a,ScoreInputR31 b,double[] out){
        int t=c.t,word=address(node,3);
        if(!moving.read(c,address(node,2),word)
                ||!ReplayEvaluatorR27.logitsR24(node.kids[0],a,t,left)
                ||!ReplayEvaluatorR27.logitsR24(node.kids[1],b,t,right))return false;
        moving.apply(word,path);
        int[] source=c.d.draws[c.source];
        int slot=t%WAIT;
        Ticket f=tickets[slot];
        if(f==null)tickets[slot]=f=new Ticket();
        f.index=t;f.left=mode==Cut.NO_LEFT?0:top(left);f.right=mode==Cut.NO_RIGHT?0:top(right);
        f.active=f.mask=f.terms=0;f.best=f.principal=-1;
        f.conditional=0.;
        queue[pending++]=t;
        for(int j=0;j<K;j++)f.sourceSlot[source[j]-1]=j;
        features(left,right,source,path,f.z,mode);
        Arrays.fill(f.weight,0.);
        double total=0.;
        for(int h=0;h<H;h++)if(eligible(h,t-c.first)){
            if(f.best<0||weight[h]>weight[f.best])f.best=h;
            f.active|=1<<h;total+=weight[h];
        }
        if(f.best<0)return true;
        Arrays.fill(f.posted,0.);Arrays.fill(f.pooled,0.);Arrays.fill(axisShare,0.);
        for(int h=0;h<H;h++)if((f.active&(1<<h))!=0){
            var v=window[h];v.predict(f.z,f.forecast,h*K,mode==Cut.CLASS_ONLY);
            f.terms+=v.terms;
            double alpha=f.weight[h]=weight[h]/total;
            for(int j=0;j<K;j++){
                int digit=source[j]-1;
                f.posted[digit]+=alpha*f.forecast[h*K+j];
                f.pooled[digit]+=alpha*(.5+v.count(j))/(v.size()+.5*K);
            }
            for(int j=0;j<3;j++)axisShare[j]+=alpha*v.mass[j];
        }
        for(int j=0;j<3;j++)if(axisShare[j]>f.conditional){
            f.principal=j;f.conditional=axisShare[j];
        }
        f.mask=top(f.posted);
        if(f.mask!=0){
            System.arraycopy(f.posted,0,out,t*K,K);
            if(audit!=null){
                audit.issued++;log.windows[f.best]++;
                if(log.prior>=0&&f.best!=log.prior)log.switches++;
                log.prior=f.best;
                if(f.principal>=0){log.principal[f.principal]++;log.conditional++;}else log.pooled++;
                log.conditioning+=axisShare[2];
                if(top(f.pooled)!=f.mask)log.changed++;
                if(f.mask!=f.left&&f.mask!=f.right)audit.changed++;else audit.stable++;
                if(width(f.best)<=100)audit.shortLead++;
            }
        }
        return true;
    }

    private ForecastWindowR24.Frame decision(OrbitSpectrumR24.Clock c){
        var f=tickets[c.t%WAIT];
        if(f==null||f.index!=c.t||f.mask==0)return null;
        List<Object> fits=new ArrayList<>();
        for(int h=0;h<H;h++)if(f.weight[h]>0){
            Interval v=window[h];
            fits.add(Arrays.asList(width(h),v.older.size,v.recent.size,f.weight[h]));
        }
        return new ForecastWindowR24.Frame(c,fits,width(f.best),f.principal,f.conditional,
                updates,scored,f.terms);
    }
    static final class Cursor implements ActionSetR24.ReplayCursor {
        private final RelationalKernelR24 model;
        private final Node node;
        private final int target,capacity;
        private OrbitSpectrumR24.Clock clock;
        Cursor(Node n,ReplayDatasetR27 data,int position,int capacity,Cut mode,Audit audit){
            this.target=position-1;this.node=n;this.capacity=capacity;
            clock=new OrbitSpectrumR24.Clock(data);
            model=new RelationalKernelR24(mode,audit);
        }
        @Override public void resume(ReplayDatasetR27 next,int done){
            if(next.size()!=capacity)throw new IllegalArgumentException("R24_KERNEL_SCOPE");
            clock=clock.continuePath(next,done);
        }
        @Override public void step(int t,int[][] labels,ScoreInputR31 left,ScoreInputR31 right,double[] out){
            if(t>=capacity)throw new IllegalArgumentException("R24_KERNEL_LENGTH");
            if(clock.advance(t)){
                model.reset();
                if(model.audit!=null)model.audit.resets++;
            }
            model.advance(t);
            model.release(clock,labels,target);
            boolean eligible=model.issue(node,clock,left,right,out);
            if(!eligible&&model.audit!=null)model.audit.missing++;
        }
        @Override public ForecastWindowR24.Frame decision(){return model.decision(clock);}
    }
    static void run(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 left,ScoreInputR31 right,
                    int[][] labels,int end,double[] out,Cut mode,Audit audit,ForecastWindowR24.Capture capture){
        var cursor=new Cursor(n,d,tp,end,mode,audit);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            cursor.step(t,labels,left,right,out);
        }
        if(capture!=null&&end>0)capture.receive(cursor.decision());
    }
}
