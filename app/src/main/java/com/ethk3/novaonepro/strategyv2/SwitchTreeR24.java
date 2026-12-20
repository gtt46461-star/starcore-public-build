package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import com.ethk3.novaonepro.strategyv2.PolicyAstR27.ScoreInputR31;

/**
 * A switching context tree on two executable graphs. The tree never predicts
 * from digit identities. It learns a distribution on the two ranks occupied
 * by the winner. Parent, alternate and empirical interactions compete on the
 * same issue. Each split has its own predictive evidence against pooling.
 *
 * Updating the forecasts for an old draw after its result became available
 * would leak information into the choice of expert. Store immutable forecasts
 * for both sides of each comparison instead. Replaying the identical prefix
 * recovers the entire tree, including the exact pending queue.
 */
final class SwitchTreeR24 {
    static final String OP="switch_tree",ABI="R24_PREQUENTIAL_SWITCH_1";
    static final int BYTES=512*1024,WORK=8192,WAIT=64;
    enum Cut { FULL, NO_SPLITS, STATIC_MIX, FROZEN }
    static final class Audit {
        int scored,pending,expired,cleared,missing,settled,late,partitioned,pooled;
        int changes,started,returned;
        double peakBranch,loss,rootLoss;
        final int[] modes=new int[3];
        final double[] level=new double[4];
        final double[] finalShare=new double[7];
    }
    // A base node and at most three conditional levels.
    // 1 + 4 + 16 + 64, with a fixed cap independent of the stream length.
    private static final int D=4, STATES=85, RANKS=16, K=10;
    private static final int[] HALF={8,48,288,1728};
    private static final int B=HALF.length, N=3+B;
    private static final int STRIDE=(N+2)*K;
    private static final double[][] RETAIN=new double[B][WAIT+1];
    private static final double SHARE=.026, PRIOR=.15;
    static {
        for(int b=0;b<B;b++)for(int dt=0;dt<=WAIT;dt++)
            RETAIN[b][dt]=StrictMath.pow(.5,(double)dt/HALF[b]);
    }
    static boolean present(PolicyAstR27.Node e){
        if(OP.equals(e.op))return true;
        for(var c:e.kids)if(present(c))return true;
        return false;
    }
    private static final class Node {
        // Exposure is counted separately for each of the ten alternatives.
        final double[] n=new double[B*RANKS],hits=new double[B*RANKS],mix=new double[N];
        double branch=PRIOR;
        int clock=-1;
        Node(){Arrays.fill(mix,1.0/N);}
        void advance(int t){
            int dt=clock<0?0:t-clock;
            clock=t;
            if(dt==0)return;
            if(dt<0)throw new IllegalStateException("R24_TREE_BACKWARD");
            for(int b=0;b<B;b++){
                double decay=dt<=WAIT?RETAIN[b][dt]:StrictMath.pow(.5,(double)dt/HALF[b]);
                int end=(b+1)*RANKS;
                for(int i=b*RANKS;i<end;i++){n[i]*=decay;hits[i]*=decay;}
            }
            // A dormant route must not wake up with stale certainty.
            if(dt>1){
                double w=StrictMath.pow(1-SHARE,dt-1);
                for(int i=0;i<N;i++)mix[i]=w*mix[i]+(1-w)/N;
                branch=w*branch+(1-w)*PRIOR;
            }
        }
    }
    private static final class Ticket {
        final int[] path=new int[D],cell=new int[K];
        // Per level: N expert vectors, local mixture, recursive mixture.
        final double[] p=new double[D*STRIDE];
        int levels,issued;
    }
    private final int position;
    private final Node[] paths=new Node[STATES];
    private final Ticket[] ring=new Ticket[WAIT];
    private final int[] active=new int[WAIT];
    private final double[] a=new double[K],b=new double[K],u=new double[K],v=new double[K],z=new double[K];
    private final Cut cut;
    private final Audit audit;
    private int live,last=-1,previous=-1,lastKey,previousKey,mode=-1;
    private boolean branched;
    private SwitchTreeR24(int target,Cut cut,Audit audit){
        this.cut=cut;this.audit=audit;position=target-1;
        Arrays.setAll(ring,i->new Ticket());
    }
    private void clear(){
        Arrays.fill(paths,null);
        if(audit!=null){audit.cleared++;audit.expired+=live;}
        live=0;last=previous=mode=-1;branched=false;
    }
    private static int key(int cell){
        return (cell/4<2?1:0)+(cell%4<2?2:0);
    }
    private void remember(int issue,int category){
        if(issue>last){
            previous=last;previousKey=lastKey;last=issue;lastKey=category;
        }else if(issue>previous){
            previous=issue;previousKey=category;
        }
    }
    private void route(Ticket f,int t){
        int both=0;
        for(int j=0;j<K;j++){
            int cell=4*RankTableR24.bucket(a,j)+RankTableR24.bucket(b,j);
            f.cell[j]=cell;
            if(key(cell)==3)both++;
        }
        f.path[0]=0;f.levels=1;
        if(cut==Cut.NO_SPLITS||cut==Cut.FROZEN)return;
        // The two agreement bits describe competition on past draws only.
        // A stale or missing receipt cannot silently count as a loss.
        if(last<0||last!=t-1)return;
        f.path[1]=1+lastKey;
        f.path[2]=1+4*f.path[1]+Math.min(3,both);
        f.levels=3;
        if(previous==t-2){
            f.path[3]=1+4*f.path[2]+previousKey;
            f.levels=4;
        }
    }
    private void experts(Node node,Ticket f,int level){
        int offset=level*STRIDE,flat=offset+N*K;
        double[] q=f.p;
        System.arraycopy(u,0,q,offset,K);
        System.arraycopy(v,0,q,offset+K,K);
        Arrays.fill(q,offset+2*K,offset+3*K,.1);
        for(int s=0;s<B;s++){
            int base=offset+(s+3)*K;
            double total=0;
            for(int j=0;j<K;j++){
                int i=s*RANKS+f.cell[j];
                q[base+j]=(node.hits[i]+1.2)/(node.n[i]+12);
                total+=q[base+j];
            }
            for(int j=0;j<K;j++)q[base+j]/=total;
        }
        for(int j=0;j<K;j++){
            double val=0;
            for(int k=0;k<N;k++)val+=node.mix[k]*q[offset+k*K+j];
            q[flat+j]=val;
        }
    }
    private void predict(int t,double[] out){
        Ticket f=ring[t%WAIT];f.issued=t;
        route(f,t);
        double[] q=f.p;
        for(int h=f.levels-1;h>=0;h--){
            int id=f.path[h],flat=h*STRIDE+N*K;
            if(paths[id]==null)paths[id]=new Node();
            Node node=paths[id];
            node.advance(t);
            experts(node,f,h);
            if(h+1==f.levels)System.arraycopy(q,flat,q,flat+K,K);
            else for(int j=flat;j<flat+K;j++)
                q[j+K]=(1-node.branch)*q[j]+node.branch*q[j+STRIDE+K];
        }
        System.arraycopy(q,(N+1)*K,out,t*K,K);
        if(cut!=Cut.FROZEN)active[live++]=t;
        if(audit!=null){
            audit.scored++;
            Node root=paths[0];
            audit.level[f.levels-1]++;
            double routed=f.levels>1?root.branch:0;
            audit.peakBranch=Math.max(audit.peakBranch,routed);
            if(routed>.5)audit.partitioned++;else audit.pooled++;
            if((routed>.5)!=branched){
                branched=routed>.5;
                if(branched)audit.started++;else audit.returned++;
            }
            System.arraycopy(root.mix,0,audit.finalShare,0,N);
            int winner=0;
            for(int j=1;j<N;j++)if(root.mix[j]>root.mix[winner])winner=j;
            int state=Math.min(winner,2);
            if(mode!=-1&&mode!=state)audit.changes++;
            audit.modes[state]++;mode=state;
        }
    }
    private void settle(Ticket f,int t,int label){
        double[] q=f.p;
        if(audit!=null){
            audit.settled++;
            if(t-f.issued>1)audit.late++;
            audit.loss-=StrictMath.log(q[(N+1)*K+label]);
            audit.rootLoss-=StrictMath.log(q[N*K+label]);
        }
        int lag=t-1-f.issued;
        for(int h=0;h<f.levels;h++){
            Node node=paths[f.path[h]];
            node.advance(t);
            int start=h*STRIDE+label;
            for(int b=0;b<B;b++){
                double w=RETAIN[b][lag];
                for(int j=0;j<K;j++)node.n[b*RANKS+f.cell[j]]+=w;
                node.hits[b*RANKS+f.cell[label]]+=w;
            }
            if(cut==Cut.STATIC_MIX)continue;
            // Fixed-share Bayesian update. Discount out-of-order feedback
            // without backdating it into the predictions between then and now.
            double reliability=RETAIN[1][lag],norm=0;
            for(int k=0;k<N;k++){
                double score=q[start+k*K];
                node.mix[k]*=1+reliability*(10*score-1);
                norm+=node.mix[k];
            }
            for(int k=0;k<N;k++)node.mix[k]=(1-SHARE)*node.mix[k]/norm+SHARE/N;
            if(h+1<f.levels){
                double local=q[start+N*K],split=q[start+STRIDE+(N+1)*K];
                double yes=node.branch*(1+reliability*(10*split-1));
                double no=(1-node.branch)*(1+reliability*(10*local-1));
                node.branch=(1-SHARE)*yes/(yes+no)+SHARE*PRIOR;
            }
        }
        remember(f.issued,key(f.cell[label]));
    }
    private void mature(ReplayDatasetR27 data,int[][] labels,int t){
        long cutoff=data.causal.before(t);
        int left=0;
        for(int i=0;i<live;i++){
            int old=active[i],age=t-old;
            Ticket f=ring[old%WAIT];
            if(f.issued!=old||age<1||age>WAIT)throw new IllegalStateException("R24_TREE_QUEUE");
            if(data.legacyIdentityR31||data.recordedDrawKnownByR341(old,cutoff)){
                int actual=labels[old][position]-1;
                if(actual<0||actual>=K)throw new IllegalArgumentException("R24_TREE_LABEL");
                settle(f,t,actual);
                LearningStepsR24.observed(t);
            }else if(age<WAIT)active[left++]=old;
            else if(audit!=null)audit.expired++;
        }
        live=left;
    }
    private boolean read(ScoreInputR31 graph,int t,double[] x,double[] p){
        graph.copyRow(t,x);
        if(!ReplayEvaluatorR27.standardize(x,0,z))return false;
        ReplayEvaluatorR27.softmax(z,1,null,p);
        return true;
    }
    static void fill(ReplayDatasetR27 data,int target,ScoreInputR31 left,ScoreInputR31 right,
                     int[][] labels,int to,double[] out,Cut cut,Audit audit){
        if(target<1||target>K||to<0||to>data.size()||labels.length<to||out.length<to*K||cut==null)
            throw new IllegalArgumentException("R24_TREE_DOMAIN");
        Arrays.fill(out,Double.NaN);
        var r=new SwitchTreeR24(target,cut,audit);
        for(int t=0;t<to;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            long now=data.causal.before(t);
            if(t>0&&(!data.consecutive(t,1)||!data.legacyIdentityR31&&
                    (data.causal.before(t-1)<=0||now<=data.causal.before(t-1))))r.clear();
            if(!data.legacyIdentityR31&&now<=0){
                if(audit!=null)audit.missing++;
                continue;
            }
            r.mature(data,labels,t);
            if(!r.read(left,t,r.a,r.u)||!r.read(right,t,r.b,r.v)){
                if(audit!=null)audit.missing++;
                continue;
            }
            r.predict(t,out);
        }
        if(audit!=null)audit.pending=r.live;
    }
    static void evaluate(FeatureCacheR27 cache,int target,ScoreInputR31 left,ScoreInputR31 right,
                         int[][] labels,int to,double[] out,boolean critical,boolean frozen){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=cache.memoryBudgetR31().tryAcquire(OP,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            fill(cache.data,target,left,right,labels,to,out,frozen?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
