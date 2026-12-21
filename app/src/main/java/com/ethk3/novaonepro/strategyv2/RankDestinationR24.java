package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.ScoreInputR31;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/**
 * Coordinate-free ranking repair. At issue time freeze the parent's
 * rank of every digit and three coordinates in the assignment process.
 * A settlement supplies one bijection (ten mutually exclusive destinations),
 * never ten independent wins. Learn P(destination | coordinate, rank)
 * on each complete physical window. Balance the columns jointly, then
 * score the requested row with prior disclosed labels only.
 */
final class RankDestinationR24 {
    static final String OP="rank_destination",ABI="R24_RANK_ASSIGNMENT_1";
    static final int K=10,R=19,A=3,H=MARKS.length,EXPERTS=A*H,WAIT=128;
    static final int RING=MARKS[H-1]+1,WORK=196608,BYTES=1280<<10;
    static final int FIRST=K+R,COLUMNS=FIRST+K*R,STEP=K+1;
    enum Cut {FULL,NO_INTERACTION,NO_BALANCE,SHORT_ONLY,NO_GATE,FROZEN}
    static final class Audit {
        int issued,settled,delayed,expired,open,skipped,resets,eligible,switched,onTime;
        final int[] active=new int[H],paid=new int[H],votes=new int[H];
        final int[] axes=new int[A];
        final OpportunityClockR24.Audit gate=new OpportunityClockR24.Audit();
        List<Object> receipt(){
            List<Object> scales=new ArrayList<>(),paths=new ArrayList<>();
            for(int h=0;h<H;h++)scales.add(Arrays.asList(MARKS[h],active[h],paid[h],votes[h]));
            for(int v:axes)paths.add(v);
            return Arrays.asList(ABI,issued,settled,delayed,expired,open,skipped,resets,eligible,
                    switched,onTime,scales,paths,gate.gated,gate.saved,gate.lost);
        }
    }
    private static void check(boolean ok){if(!ok)throw new IllegalStateException("R24_RANK_DESTINATION");}
    static final class Counts {
        final int[] count=new int[COLUMNS*STEP];
        int rows;
        static int joint(int slot,int rank){return FIRST+slot*R+rank;}
        void change(int group,int position,int direction){
            int at=group*STEP;
            count[at+K]+=direction;count[at+position]+=direction;
            check(count[at+position]>=0);
        }
        void observe(int slot,int rank,int position,int direction){
            change(slot,position,direction);
            change(K+rank,position,direction);
            change(joint(slot,rank),position,direction);
        }
        // The marginal predictor is the normalized product of the two
        // KT estimates. The joint predictor keeps that distribution as
        // its prior. Sparsely seen pairs have little power to override it.
        void column(int slot,int rank,int digit,double[] matrix,boolean interaction){
            int s=slot*STEP,r=(K+rank)*STEP,p=joint(slot,rank)*STEP;
            double sum=0.;
            for(int i=0;i<K;i++){
                double independent=(count[s+i]+.5)*(count[r+i]+.5);
                matrix[i*K+digit]=independent;sum+=independent;
            }
            if(interaction){
                double prior=.5*K,divisor=count[p+K]+prior;
                for(int i=0;i<K;i++)matrix[i*K+digit]=(count[p+i]+matrix[i*K+digit]*(prior/sum))/divisor;
            }else{
                for(int i=0;i<K;i++)matrix[i*K+digit]/=sum;
            }
        }
        void clear(){if(rows>0)Arrays.fill(count,0);rows=0;}
    }
    // Each column assigns a digit. Each row fills a slot. A single row
    // rescaling cannot account for competition from the remaining slots.
    // Use a fixed number of alternating projections, then normalize the
    // requested row exactly. Do not claim convergence to an exact marginal.
    static void balance(double[] m){
        for(int iteration=0;iteration<4;iteration++){
            for(int i=0;i<K*K;i+=K){
                double s=0.;for(int j=0;j<K;j++)s+=m[i+j];
                for(int j=0;j<K;j++)m[i+j]/=s;
            }
            for(int j=0;j<K;j++){
                double s=0.;for(int i=0;i<K*K;i+=K)s+=m[i+j];
                for(int i=0;i<K*K;i+=K)m[i+j]/=s;
            }
        }
    }
    static final class Ticket {
        int at,eligible;
        final int[] frozen=new int[K];
        final double[] base=new double[K],rows=new double[EXPERTS*K];
        final OpportunityClockR24.Prediction offered=new OpportunityClockR24.Prediction();
    }
    private final int target;
    private final Cut cut;
    private final Audit audit;
    private final OpportunityClockR24 gate;
    private final Ticket[] pending=new Ticket[WAIT];
    private final int[] queue=new int[WAIT],history=new int[RING*K];
    private final int[] slots=new int[K],older=new int[K],first=new int[K],second=new int[K],where=new int[K];
    private final int[] support=new int[H];
    private final Counts[] bank=new Counts[EXPERTS];
    private final MatrixProductsR24.Evidence[] credit=new MatrixProductsR24.Evidence[EXPERTS];
    private final double[] input=new double[K],matrix=new double[K*K],scores=new double[K];
    private int begin,size;
    RankDestinationR24(int position,Cut mode,Audit receipt){
        target=position-1;cut=mode;audit=receipt;
        gate=mode==Cut.NO_GATE||mode==Cut.FROZEN?null:new OpportunityClockR24(receipt==null?null:receipt.gate);
        Arrays.setAll(pending,i->new Ticket());Arrays.setAll(bank,i->new Counts());
        Arrays.setAll(credit,i->new MatrixProductsR24.Evidence());
    }
    private void reset(int t){
        if(audit!=null){audit.expired+=size;audit.resets++;}
        size=0;begin=t;
        Arrays.fill(support,0);
        for(var b:bank)b.clear();
        for(var e:credit)e.clear();
        if(gate!=null)gate.clear();
        // A physical row preceding begin cannot expire into this epoch.
    }
    // Three coordinates packed alongside the midrank (double the zero
    // based rank). Every word is attached to this exact forecast origin.
    static int coordinate(int word,int axis){
        return (axis==0?word:axis==1?word/10:word/100)%K;
    }
    private boolean prepare(ReplayDatasetR27 d,Ticket ticket,int t,long before){
        if(t-begin<3||!d.consecutive(t,3))return false;
        for(int i=1;i<=3;i++)if(!d.legacyIdentityR31&&
                (!d.recordedDrawKnownByR341(t-i,before)||d.causal.placeholder(t-i)))return false;
        int[] a=d.draws[t-1],b=d.draws[t-2],c=d.draws[t-3];
        for(int i=0;i<K;i++){
            slots[a[i]-1]=i;
            older[b[i]-1]=i;
            where[c[i]-1]=i;
        }
        double mean=0.,scale=0.;
        for(int j=0;j<K;j++){
            first[j]=older[a[j]-1];
            second[j]=where[b[j]-1];
            if(!Double.isFinite(input[j]))return false;
            mean+=input[j]/K;
        }
        for(int j=0;j<K;j++){
            double centered=scores[j]=input[j]-mean;scale+=centered*centered/K;
            int rank=0;
            for(int k=0;k<K;k++)if(k!=j)rank+=input[k]>input[j]?2:input[k]==input[j]?1:0;
            int slot=slots[j],path=second[first[slot]],reverse=first[second[slot]];
            ticket.frozen[j]=slot+10*path+100*reverse+1000*rank;
        }
        if(!(scale>1.e-24&&Double.isFinite(scale)))return false;
        for(int j=0;j<K;j++)scores[j]/=StrictMath.sqrt(scale);
        ReplayEvaluatorR27.softmax(scores,.25,null,ticket.base);
        ticket.at=t;ticket.eligible=0;
        return true;
    }
    private void update(int h,int start,int sign){
        for(int j=0;j<K;j++){
            int data=history[start+j]-1;
            int position=data%K,word=data/K;
            for(int k=0;k<A;k++)bank[A*h+k].observe(coordinate(word,k),word/1000,position,sign);
        }
        support[h]+=sign;
        for(int k=0;k<A;k++)bank[A*h+k].rows=support[h];
    }
    private void expire(int t){
        // Before t, the h-window consists of [t-h,t). Expire by issue
        // date even when the disclosure arrived later. Remove the oldest
        // row before its ring address can be reused.
        for(int h=0;h<H;h++){
            int old=t-MARKS[h]-1;
            if(old<begin)break;
            int row=old%RING*K;
            if(history[row]!=0)update(h,row,-1);
        }
        history[t%RING*K]=0;
    }
    private void learn(Ticket ticket,int[] settled,int now){
        int known=0;
        for(int i=0;i<K;i++){
            int j=settled[i]-1;
            check(0<=j&&j<K&&(known&(1<<j))==0);
            known|=1<<j;where[j]=i;
        }
        int at=ticket.at,start=at%RING*K,label=settled[target]-1;
        check(now>at&&now-at<=WAIT&&history[start]==0);
        for(int j=0;j<K;j++)history[start+j]=1+ticket.frozen[j]*K+where[j];
        boolean prompt=now==at+1;
        if(gate!=null)gate.settle(ticket.offered,label,at,now);
        if(audit!=null){
            audit.settled++;
            if(prompt)audit.onTime++;else audit.delayed++;
        }
        for(int h=0;h<H;h++){
            if(now-at<=MARKS[h])update(h,start,1);
            // A delayed label can train the table but may not buy
            // model selection weight retroactively.
            if(!prompt||(ticket.eligible&(1<<h))==0)continue;
            if(audit!=null)audit.paid[h]++;
            for(int a=0;a<A;a++){
                int id=h*A+a;
                credit[id].pay(ticket.rows[id*K+label]/ticket.base[label]);
            }
        }
        LearningStepsR24.observed(now);
    }
    private void settle(ReplayDatasetR27 data,int[][] labels,int t,long before){
        int kept=0;
        for(int i=0;i<size;i++){
            int issued=queue[i];Ticket f=pending[issued%WAIT];
            check(f.at==issued&&issued<t&&t-issued<=WAIT);
            if(data.legacyIdentityR31||!data.causal.placeholder(issued)&&data.recordedDrawKnownByR341(issued,before))
                learn(f,labels[issued],t);
            else if(t-issued<WAIT)queue[kept++]=issued;
            else if(audit!=null)audit.expired++;
        }
        size=kept;
    }
    private void issue(ReplayDatasetR27 d,Ticket f,double[] out){
        int t=f.at,start=t*K;
        double norm=1.;
        System.arraycopy(f.base,0,out,start,K);
        for(int h=0;h<H;h++){
            if(t-begin<MARKS[h]||cut==Cut.SHORT_ONLY&&MARKS[h]>100)break;
            if(2*support[h]<MARKS[h])continue;
            f.eligible|=1<<h;
            if(audit!=null)audit.active[h]++;
            for(int a=0;a<A;a++){
                int id=h*A+a;
                Counts counts=bank[id];
                for(int j=0;j<K;j++){
                    int word=f.frozen[j];
                    counts.column(coordinate(word,a),word/1000,j,matrix,cut!=Cut.NO_INTERACTION);
                }
                if(cut!=Cut.NO_BALANCE)balance(matrix);
                double total=0.;
                for(int j=0;j<K;j++)total+=matrix[target*K+j];
                double w=Math.max(credit[id].odds-1.,0.)/EXPERTS;
                if(credit[id].paid<10||w<1.e-10)w=0.;
                if(w>0&&audit!=null){audit.axes[a]++;audit.votes[h]++;}
                for(int j=0;j<K;j++){
                    double p=f.rows[id*K+j]=matrix[target*K+j]/total;
                    out[start+j]+=w*p;
                }
                norm+=w;
            }
        }
        for(int j=0;j<K;j++)out[start+j]/=norm;
        if(gate!=null){
            int context=(f.eligible&~3)!=0?0:f.eligible!=0?1:2;
            gate.decide(f.offered,d,t,context,f.base,out);
        }
        if(audit!=null){
            audit.issued++;if(f.eligible!=0)audit.eligible++;
            if(norm>1.)audit.switched++;
        }
        if(cut!=Cut.FROZEN){check(size<WAIT);queue[size++]=t;}
    }
    // A stage ends between rows. Keep the last physical visibility cut,
    // queue and expiring history together across exactly one live extension.
    private long lastBefore=-1;
    private int nextRow;
    void step(ReplayDatasetR27 d,ScoreInputR31 x,int[][] labels,int t,double[] out){
        check(t==nextRow++);
        if((t&7)==0)CooperativeContinuationR26.poll();
        long before=d.causal.before(t);
        if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(lastBefore<=0||before<=lastBefore)))reset(t);
        lastBefore=before;expire(t);
        if(!d.legacyIdentityR31&&before<=0){if(audit!=null)audit.skipped++;return;}
        settle(d,labels,t,before);
        x.copyRow(t,input);
        Ticket f=pending[t%WAIT];
        if(prepare(d,f,t,before))issue(d,f,out);
        else if(audit!=null)audit.skipped++;
    }
    static void fill(ReplayDatasetR27 d,int position,ScoreInputR31 x,int[][] labels,
                     int end,double[] out,Cut mode,Audit audit){
        check(position>=1&&position<=K&&end>=0&&end<=d.size()&&labels.length>=end&&out.length>=K*end&&mode!=null);
        var m=new RankDestinationR24(position,mode,audit);
        Arrays.fill(out,Double.NaN);
        for(int t=0;t<end;t++)m.step(d,x,labels,t,out);
        if(audit!=null){
            audit.open=m.size;
            check(audit.issued+audit.skipped==end&&audit.settled+audit.expired+audit.open==
                    (mode==Cut.FROZEN?0:audit.issued));
        }
    }
    static void evaluate(FeatureCacheR27 f,int tp,ScoreInputR31 x,int[][] labels,int end,
                         double[] out,boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var request=f.memoryBudgetR31().tryAcquire(OP,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(var ignored=request.lease){
            fill(f.data,tp,x,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
