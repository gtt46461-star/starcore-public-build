package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;
import java.util.*;

/**
 * A conditional law over whole sets of carriers, with a separate
 * allocation model inside the set. Coordinates are positions in the last
 * visible permutation, never arithmetic values of the draw symbols.
 * The two syntax operands are masks relative to the predicted position.
 */
final class SubsetTransportR24 {
    static final String PAIR="subset_pair",TRIPLE="subset_triple";
    static final int K=10, MASK=(1<<K)-1, WORK=131072;
    private static final int[] HALF={10,100,1000,4096};
    private static final int F=3, N=HALF.length*F;
    static boolean kind(String op){return PAIR.equals(op)||TRIPLE.equals(op);}
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(Node child:n.kids)if(present(child))return true;
        return false;
    }
    static int order(String op){return PAIR.equals(op)?2:TRIPLE.equals(op)?3:0;}
    static int turn(int bits,int p){return ((bits<<p)|(bits>>>(K-p)))&MASK;}
    static boolean valid(Node n){
        if(n==null||!kind(n.op)||n.ints.length!=2||(n.ints[0]&1)==0)return false;
        int k=order(n.op);
        for(int x:n.ints)if(x<1||x>MASK||Integer.bitCount(x)!=k)return false;
        return true;
    }
    static String shape(Node n){
        if(!valid(n))throw new IllegalArgumentException("SUBSET_SYNTAX");
        // Rotation or a new choice of equivalent partners isn't a new law.
        return (order(n.op)==2?"PAIR":"TRIPLE")+
                ((n.ints[1]&1)!=0?"_ANCHOR":"_OTHER")+"_"+Integer.bitCount(n.ints[0]&n.ints[1]);
    }
    static String positions(int mask){
        var s=new StringJoiner("、");
        for(int i=0;i<K;i++)if((mask&(1<<i))!=0)s.add(Integer.toString(i+1));
        return s.toString();
    }
    static String describe(Node n,int target){
        return (order(n.op)==2?"二阶联合迁移":"三阶联合迁移")+" · 目标组位置 "+
                positions(turn(n.ints[0],target-1))+"，条件组位置 "+positions(turn(n.ints[1],target-1));
    }
    static int preimage(int[] before,int[] after,int group){
        int symbols=0,slots=0;
        for(int i=0;i<K;i++)if((group&(1<<i))!=0)symbols|=1<<(after[i]-1);
        for(int i=0;i<K;i++)if((symbols&(1<<(before[i]-1)))!=0)slots|=1<<i;
        return slots;
    }
    // Normalized top component of the Johnson association scheme.
    // Among k-sets containing ANY fixed (k-1)-set the sum is zero.
    // Hence lower-order movement cannot explain the signed feature.
    static double kernel(int k,int overlap){
        int m=k-overlap;
        if(k<2||k>3||m<0||m>k)throw new IllegalArgumentException("SUBSET_DISTANCE");
        int d=1;for(int i=1;i<=m;i++)d=d*(K-k-i+1)/i;
        return ((m&1)==0?1.:-1.)/d;
    }
    static final class Space {
        final int k,size;
        final int[] index=new int[MASK+1],sets,slots;
        final double[] projection;
        Space(int k){
            this.k=k;size=k==2?45:120;
            Arrays.fill(index,-1);sets=new int[size];slots=new int[size*k];
            int count=0;
            for(int mask=0;mask<=MASK;mask++)if(Integer.bitCount(mask)==k){
                int id=count++;index[mask]=id;sets[id]=mask;
                int u=id*k;for(int x=mask;x!=0;x&=x-1)slots[u++]=Integer.numberOfTrailingZeros(x);
            }
            projection=new double[size*size];
            for(int i=0;i<size;i++)for(int j=0;j<size;j++)
                projection[i*size+j]=kernel(k,Integer.bitCount(sets[i]&sets[j]));
        }
    }
    private static final class Spaces {static final Space PAIRS=new Space(2),TRIPLES=new Space(3);}
    static Space space(int k){return k==2?Spaces.PAIRS:Spaces.TRIPLES;}
    static long bytes(Node n,int end){
        return (64L<<10)+8L*HALF.length*(order(n.op)==2?3100L:17000L)
                +(8L*N*K+8L*HALF.length*SubsetRoleR24.D+144L)*(end/3L+2L);
    }
    enum Cut{FULL,NO_GROUP,NO_ROLE,FROZEN}
    static final class Audit {
        int issued,delayed,updates,discarded,resets,unscored,usedRoles,uniformRoles,restarts;
        double maxShift;
        double[] finalWeights;
    }

    /** Within each scale the group likelihood and the role likelihood are
     * fitted separately. Only the role allocation distinguishes two
     * elements of the same receiving set. Every observation has mass one. */
    static final class Scale {
        final Space s;
        final int half,m;
        final double[] link,norm;
        final SubsetRoleR24 role=new SubsetRoleR24();
        private final double[] z;
        int anchor;
        double factor=1.;
        Scale(Space s,int span){
            this.s=s;half=span;m=s.size;
            link=new double[m*m];norm=new double[m];z=new double[m];
        }
        void reset(int t){
            anchor=t;factor=1.;
            Arrays.fill(link,0.);Arrays.fill(norm,0.);role.reset();
        }
        void advance(int t){
            factor=StrictMath.pow(2.,(t-anchor)/(double)half);
            if(factor<=1048576.)return;
            double scale=1./factor;
            for(int i=0;i<link.length;i++)link[i]*=scale;
            for(int i=0;i<m;i++)norm[i]*=scale;
            role.rebase(scale);
            anchor=t;factor=1.;
        }
        void learn(int t,int origin,int c,int set,int y,SubsetRoleR24.Frame frame,double[] beta,int head){
            double weight=origin+1==t?factor:factor*StrictMath.pow(.5,(t-origin-1)/(double)half);
            for(int i=0;i<m;i++){
                double h=s.projection[c*m+i];
                link[i*m+set]+=weight*h;
                norm[i]+=weight*h*h;
            }
            role.learn(frame,s,set,y,beta,head*SubsetRoleR24.D,weight,factor,origin,t);
        }
        void forecast(int c,double[] scores,int offset,Cut cut,SubsetRoleR24.Frame frame,double[] beta,int head){
            int l=head*SubsetRoleR24.D;
            role.freeze(factor,beta,l);
            boolean active=cut!=Cut.NO_ROLE&&role.weight>0.;
            // A one-step multinomial update from uniform set mass.
            // Curvature m^-1 sum h^2 shrinks rare conditional cells.
            // A term common to all logits cancels in the normalization.
            double info=factor+norm[c]/m,hi=0.,lo=0.;
            for(int b=0;b<m;b++){
                double v=cut==Cut.NO_GROUP?0.:link[c*m+b]/info;
                z[b]=v;hi=Math.max(hi,v);lo=Math.min(lo,v);
            }
            double plus=0.,minus=0.;
            Arrays.fill(scores,offset,offset+F*K,0.);
            for(int b=0;b<m;b++){
                double p=StrictMath.exp(z[b]-hi),q=StrictMath.exp(lo-z[b]);
                plus+=p;minus+=q;
                if(active){
                    frame.fields(s,b,role.field);role.predict(s.k,beta,l);
                }
                for(int j=0;j<s.k;j++){
                    int y=s.slots[b*s.k+j];
                    double r=active?role.weight*role.pdf[j]+(1.-role.weight)/s.k:1./s.k;
                    scores[offset+y]+=p*r;
                    scores[offset+K+y]+=q*r;
                    scores[offset+2*K+y]+=r;
                }
            }
            for(int j=0;j<K;j++){
                scores[offset+j]/=plus;scores[offset+K+j]/=minus;scores[offset+2*K+j]/=m;
            }
        }
    }

    static final class Ticket {
        int row,condition;
        long when;
        final double[] forecast=new double[N*K],beta=new double[HALF.length*SubsetRoleR24.D];
    }
    private final PriorityQueue<Ticket> pending=new PriorityQueue<>(Comparator
            .comparingLong((Ticket r)->r.when).thenComparingInt(r->r.row));
    private final ArrayDeque<Ticket> spare=new ArrayDeque<>();
    private final double[] mix=new double[N];
    private final SubsetRoleR24.Frame frame=new SubsetRoleR24.Frame();
    private final Scale[] bank=new Scale[HALF.length];
    private final int target,group,reference;
    private final Space s;
    private final ReplayDatasetR27 d;
    private final int[][] labels;
    private final Cut cut;
    private final Audit audit;
    private int start,observed;
    SubsetTransportR24(Node node,ReplayDatasetR27 data,int target,int[][] labels,Cut cut,Audit audit){
        if(!valid(node)||target<1||target>K)throw new IllegalArgumentException("SUBSET_MODEL");
        this.d=data;this.labels=labels;this.cut=cut;this.audit=audit;
        this.target=target-1;group=turn(node.ints[0],this.target);reference=turn(node.ints[1],this.target);
        s=space(order(node.op));for(int h=0;h<bank.length;h++)bank[h]=new Scale(s,HALF[h]);
    }
    private void reset(int t){
        if(audit!=null){audit.discarded+=pending.size();if(t>0)audit.resets++;}
        spare.addAll(pending);pending.clear();
        start=t;observed=0;Arrays.fill(mix,1./N);
        for(var scale:bank)scale.reset(t);
    }
    private void settle(Ticket ticket,int t){
        int r=ticket.row;
        int[] before=d.draws[r-1],answer=labels[r];
        AllocationLossR24.checkPermutation(answer);
        int set=s.index[preimage(before,answer,group)],slot=-1;
        for(int j=0;j<K;j++)if(before[j]==answer[target])slot=j;
        if(set<0||slot<0||(s.sets[set]&(1<<slot))==0)throw new IllegalStateException("SUBSET_CARRIER");
        // Settlement uses the forecasts actually computed at issuance.
        // A late report can affect subsequent predictions only.
        double age=StrictMath.pow(.5,(t-1-r)/100.);
        double total=0.;
        for(int i=0;i<N;i++){
            mix[i]*=1.+age*(K*ticket.forecast[i*K+slot]-1.);
            total+=mix[i];
        }
        if(!(total>0.)||!Double.isFinite(total))throw new IllegalStateException("SUBSET_WEIGHT");
        double share=1./StrictMath.sqrt(4.+observed);
        for(int i=0;i<N;i++)mix[i]=(1.-share)*mix[i]/total+share/N;
        frame.read(d.draws[r-2],before,target,group,s.sets[ticket.condition]);
        for(int h=0;h<bank.length;h++){
            int restarts=bank[h].role.quarantines;
            bank[h].learn(t,r,ticket.condition,set,slot,frame,ticket.beta,h);
            if(audit!=null)audit.restarts+=bank[h].role.quarantines-restarts;
        }
        observed++;LearningStepsR24.observed(t);
        if(audit!=null){audit.updates++;if(t>r+1)audit.delayed++;}
    }
    void run(int end,double[] out){
        if(end<0||end>d.size()||labels.length<end||out.length!=K*d.size()||
                ReplayEvaluatorR27.allowedRowsR24(end)!=end)throw new IllegalArgumentException("SUBSET_RANGE");
        Arrays.fill(out,Double.NaN);
        long previous=-1;
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            long cutoff=d.causal.before(t);
            if(t==0||!d.consecutive(t,1)||!d.legacyIdentityR31&&(previous<=0||cutoff<=previous))reset(t);
            previous=cutoff;
            if(!d.legacyIdentityR31&&cutoff<=0)continue;
            for(var b:bank)b.advance(t);
            while(!pending.isEmpty()&&(d.legacyIdentityR31||pending.peek().when<=cutoff)){
                var ticket=pending.remove();
                if(d.legacyIdentityR31||d.recordedDrawKnownByR341(ticket.row,cutoff))settle(ticket,t);
                else if(audit!=null)audit.discarded++;
                spare.addLast(ticket);
            }
            // No interpolation across an unobserved intermediate result.
            if(t<start+2||!d.legacyIdentityR31&&(!d.recordedDrawKnownByR341(t-2,cutoff)
                    ||!d.recordedDrawKnownByR341(t-1,cutoff)))continue;
            var x=spare.isEmpty()?new Ticket():spare.removeLast();
            x.condition=s.index[preimage(d.draws[t-2],d.draws[t-1],reference)];
            x.row=t;
            frame.read(d.draws[t-2],d.draws[t-1],target,group,s.sets[x.condition]);
            for(int h=0;h<bank.length;h++){
                bank[h].forecast(x.condition,x.forecast,h*F*K,cut,frame,x.beta,h);
                if(audit!=null){
                    if(bank[h].role.weight>0.&&cut!=Cut.NO_ROLE)audit.usedRoles++;
                    else audit.uniformRoles++;
                }
            }
            double hi=0.,lo=1.;
            for(int j=0;j<K;j++){
                double p=0.;
                for(int i=0;i<N;i++)p+=mix[i]*x.forecast[i*K+j];
                out[t*K+d.draws[t-1][j]-1]=p;
                hi=Math.max(hi,p);lo=Math.min(lo,p);
            }
            if(cut!=Cut.FROZEN&&(observed<2||hi-lo<1.e-12)){
                Arrays.fill(out,t*K,t*K+K,Double.NaN);
                if(audit!=null)audit.unscored++;
            }else if(audit!=null){
                audit.issued++;audit.maxShift=Math.max(audit.maxShift,hi-lo);
            }
            // At most one unresolved origin per three dates because
            // both previous draws must already be visible to issue.
            if(cut==Cut.FROZEN||d.causal.placeholder(t)||t+1==end||
                    !d.legacyIdentityR31&&!d.recordedDrawKnownByR341(t,Long.MAX_VALUE))spare.addLast(x);
            else{
                x.when=d.legacyIdentityR31?t:d.knownAtR31[t];pending.add(x);
                if(pending.size()>end/3+2)throw new IllegalStateException("SUBSET_PENDING");
            }
        }
        if(audit!=null)audit.finalWeights=mix.clone();
    }
    static void evaluate(Node n,FeatureCacheR27 f,int target,int[][] labels,int end,double[] values,
                         boolean critical,boolean freeze){
        var r=f.memoryBudgetR31().tryAcquire(n.op,critical?MemoryBudgetR31.Kind.REALTIME:
                MemoryBudgetR31.Kind.MODEL,bytes(n,end),()->Thread.currentThread().isInterrupted());
        if(!r.acquired())throw new MemoryBudgetR31.CapacityWait(r.reason);
        try(var lease=r.lease){
            new SubsetTransportR24(n,f.data,target,labels,freeze?Cut.FROZEN:Cut.FULL,null).run(end,values);
        }
    }
}
