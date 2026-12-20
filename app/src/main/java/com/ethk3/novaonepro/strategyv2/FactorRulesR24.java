package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.FactorAxesR24.WIDTH;

/**
 * An executable, growing decision tree over subsets of the ten competing
 * marks. A production hypothesis is not "make digit n more likely".
 * Within its parent's set it proposes transferring conditional mass
 * across an observed factor boundary, preserving both conditional laws
 * inside the two children. Separate descendants can then discover
 * different axes and directions, using only their own fresh receipts.
 *
 * The evidence here prices the online search, never live qualification.
 * There are no hand-coded winning thresholds or forced predictions.
 */
final class FactorRulesR24 {
    static final int ROOT=(1<<K)-1,NODES=K-1,TRIALS=WIDTH*(K-1);
    // Sum(m-1) for an arbitrary binary partition of ten marks is at
    // most 9+8+...+1. Singleton leaves require no comparisons.
    static final int BOUND=WIDTH*K*(K-1)/2;
    static final int BYTES=1584*1024,WORK=32768;
    enum Variant {TREE,STUMP,RAW,STATIONARY}
    static final class Ticket {
        final double[][] issuedX=new double[DIM][K];
        final double[] start=new double[K],finish=new double[K];
        final int[] node=new int[NODES],membership=new int[NODES],offset=new int[NODES];
        final short[] mask=new short[BOUND];
        final double[] expected=new double[BOUND],offered=new double[BOUND];
        int time=-1,visits,charges,epoch;
        boolean used,available,changed,issued;
        int baseMask,newMask;
    }
    static final class Test {
        double expected,evidence,reversal;
        int n,wins,since;
        void reset(int now){n=wins=0;expected=evidence=reversal=0.;since=now;}
        double quote(double q){
            // Conditional odds correction, with a half-observation on
            // both sides of both tables. No estimate can give unit or
            // zero probability to an outcome with nonzero base support.
            if(n==0)return q;
            double yes=(wins+.5)*(n-expected+.5)*q;
            double no=(n-wins+.5)*(expected+.5)*(1.-q);
            return yes/(yes+no);
        }
        void learn(double before,double booked,boolean left){
            double change=left?StrictMath.log(booked/before):StrictMath.log((1.-booked)/(1.-before));
            if(!Double.isFinite(change))throw new IllegalStateException("R24_FACTOR_BOOKING");
            evidence+=change;reversal=Math.max(0.,reversal-change);
            n++;if(left)wins++;expected+=before;
        }
    }
    static final class Node {
        int count,depth,created=-1,selected=-1,left=-1,right=-1;
        double price;
        final Test[] tests=new Test[TRIALS];
        Node(){for(int j=0;j<TRIALS;j++)tests[j]=new Test();}
        void start(int size,int level,int time){
            depth=level;count=size;created=time;selected=left=right=-1;
            // Prefix code for a path and the address of one split
            // amongst every eligible axis, order and direction.
            price=StrictMath.log(2.*WIDTH*(size-1))+level*StrictMath.log(2.);
            for(int j=0;j<WIDTH*(size-1);j++)tests[j].reset(time);
        }
    }
    private final FactorAxesR24 axes=new FactorAxesR24();
    private final Node[] slots=new Node[NODES];
    private final double[][] fields=new double[WIDTH][K];
    private final int[] sorted=new int[K];
    private final Variant variant;
    private int cursor=-1,era;
    int trials,restarts,axesChosen;
    int observations,comparisons,generated,removed,stale,voted,corrected,damaged;
    int recovered,changed,unsupported,shifts,topDepth,open,decisions,used,changedSettled;
    double gain;
    FactorRulesR24(Variant variant){
        this.variant=Objects.requireNonNull(variant);
        for(int i=0;i<NODES;i++)slots[i]=new Node();
        reset();
    }
    void reset(){
        era++;cursor=-1;removed+=open;open=0;axes.reset();
        for(Node n:slots)n.created=-1;
        trials+=(variant==Variant.RAW?DIM:WIDTH)*(K-1);
        slots[0].start(K,0,0);
    }
    private int allocate(int count,int depth,int now){
        if(count<2||variant==Variant.STUMP)return -1;
        for(int i=1;i<NODES;i++)if(slots[i].created<0){
            trials+=(variant==Variant.RAW?DIM:WIDTH)*(count-1);
            slots[i].start(count,depth,now);return i;
        }
        throw new IllegalStateException("R24_FACTOR_TREE_BOUNDS");
    }
    private void prune(int index,boolean release){
        if(index<0)return;
        var n=slots[index];
        if(n.selected>=0){
            prune(n.left,true);prune(n.right,true);
            n.left=n.right=n.selected=-1;open--;removed++;
        }
        if(release)n.created=-1;
    }
    static double mass(double[] p,int set){
        double s=0.;
        for(int d=0;d<K;d++)if((set>>d&1)!=0)s+=p[d];
        return s;
    }
    private int leading(double[] p){
        ReplayEvaluatorR27.top3(p,sorted);
        return (1<<sorted[0])|(1<<sorted[1])|(1<<sorted[2]);
    }
    private void expose(Ticket f,double[] p,int index,int membership){
        if(index<0)return;
        var node=slots[index];
        int m=node.count,stride=m-1,start=f.charges;
        int width=variant==Variant.RAW?DIM:WIDTH;
        if(node.created<0||Integer.bitCount(membership)!=m||f.visits>=NODES||start+width*stride>BOUND)
            throw new IllegalStateException("R24_FACTOR_NODE");
        int v=f.visits++;
        f.node[v]=index;f.membership[v]=membership;f.offset[v]=start;f.charges+=width*stride;
        double parent=mass(f.start,membership);
        int at=start;
        for(int k=0;k<width;k++){
            var x=fields[k];
            FactorAxesR24.ordered(x,membership,sorted);
            int left=0;
            for(int j=0;j<stride;j++,at++){
                int d=sorted[j];left|=1<<d;f.mask[at]=0;
                if(!FactorAxesR24.separated(x[d],x[sorted[j+1]]))continue;
                double before=mass(f.start,left)/parent;
                // A vanishing branch has insufficient numerical support
                // to make a reliable conditional comparison on this row.
                if(!(before>1.e-10&&before<1.-1.e-10))continue;
                double proposal=node.tests[at-start].quote(before);
                if(!(proposal>0.&&proposal<1.))continue;
                f.mask[at]=(short)left;
                f.expected[at]=before;f.offered[at]=proposal;
            }
        }
        if(node.selected<0)return;
        int j=start+node.selected,group=f.mask[j];
        if(group==0){unsupported++;return;}
        int complement=membership^group;
        double before=f.expected[j],after=f.offered[j];
        double a=after/before,b=(1.-after)/(1.-before);
        for(int d=0;d<K;d++)if((membership>>d&1)!=0)p[d]*=(group>>d&1)!=0?a:b;
        f.used=true;voted++;
        expose(f,p,node.left,group);expose(f,p,node.right,complement);
    }
    // Record the snapshot before the label is known. If the upstream model
    // abstains, only an already established split may create a forecast.
    boolean quote(Ticket f,int t,double[][] x,double[] p,boolean available){
        if(t<=cursor||f.time>=0&&f.epoch==era&&t-f.time<RankSurfaceR24.WAIT)
            throw new IllegalStateException("R24_FACTOR_ISSUE_CLOCK");
        cursor=t;f.time=t;f.epoch=era;f.visits=f.charges=0;f.used=false;f.available=available;
        f.baseMask=f.newMask=0;f.issued=false;f.changed=false;
        if(available){
            double sum=0;
            for(int d=0;d<K;d++){
                if(!(p[d]>0&&p[d]<1.))throw new IllegalArgumentException("R24_FACTOR_PRIOR");
                sum+=p[d];
            }
            if(Math.abs(sum-1.)>1.e-8)throw new IllegalArgumentException("R24_FACTOR_MASS");
            f.baseMask=leading(p);
        }else Arrays.fill(p,1./K);
        System.arraycopy(p,0,f.start,0,K);
        for(int k=0;k<DIM;k++){System.arraycopy(x[k],0,f.issuedX[k],0,K);fields[k]=f.issuedX[k];}
        if(variant!=Variant.RAW)axes.project(f.issuedX,p,fields);
        expose(f,p,0,ROOT);
        decisions++;
        if(!f.used){f.issued=available;return available;}
        used++;
        double sum=0.,movement=0.,min=1.,max=0.;
        for(int d=0;d<K;d++){
            if(!(p[d]>0&&p[d]<1.))throw new IllegalStateException("R24_FACTOR_SUPPORT");
            movement+=Math.abs(p[d]-f.start[d]);sum+=p[d];min=Math.min(min,p[d]);max=Math.max(max,p[d]);
        }
        if(Math.abs(sum-1.)>1.e-8)throw new IllegalStateException("R24_FACTOR_NORMALIZATION");
        if(max-min<=1.e-10||movement<=1.e-10){
            System.arraycopy(f.start,0,p,0,K);f.issued=available;return available;
        }
        for(int d=0;d<K;d++)p[d]/=sum;
        f.newMask=leading(p);f.issued=true;
        System.arraycopy(p,0,f.finish,0,K);
        if(!available)recovered++;
        else if(f.baseMask!=f.newMask){changed++;f.changed=true;}
        return true;
    }
    private void learn(Node n,int slot,Ticket f,int offset,int mark,int now){
        int stride=n.count-1;
        int trials=stride*(variant==Variant.RAW?DIM:WIDTH);
        int incumbent=n.selected;
        for(int k=0;k<trials;k++){
            int i=offset+k;
            if(f.mask[i]==0)continue;
            var test=n.tests[k];
            if(test.since>f.time){stale++;continue;}
            test.learn(f.expected[i],f.offered[i],(f.mask[i]&mark)!=0);comparisons++;
            if(variant!=Variant.STATIONARY&&test.reversal>n.price){
                restarts++;this.trials++;
                if(k==incumbent)shifts++;
                test.reset(now);
            }
        }
        // Activity must pay the code for both children and choice of
        // partition before the FIRST action. An existing branch cannot
        // choose its successor just because the last outcome was a miss.
        if(incumbent>=0&&n.tests[incumbent].evidence<=0.)prune(slot,false);
        int best=n.selected;
        double hurdle=best<0?n.price:n.tests[best].evidence+n.price;
        for(int k=0;k<trials;k++){
            double score=n.tests[k].evidence;
            if(score>hurdle){best=k;hurdle=score;}
        }
        if(best==n.selected)return;
        if(n.selected>=0)prune(slot,false);
        int left=best%stride+1;
        n.selected=best;
        if(best/stride>=DIM)axesChosen++;
        n.left=allocate(left,n.depth+1,now);
        n.right=allocate(n.count-left,n.depth+1,now);
        open++;generated++;topDepth=Math.max(topDepth,n.depth+1);
    }
    void settle(Ticket f,int now,int y){
        if(f.time<0||f.time>=now||now-f.time>RankSurfaceR24.WAIT||y<0||y>=K)
            throw new IllegalStateException("R24_FACTOR_SETTLEMENT_CLOCK");
        if(f.epoch!=era){stale++;f.time=-1;return;}
        int mark=1<<y;
        if(f.newMask!=0){
            gain+=StrictMath.log(f.finish[y]/f.start[y]);
            if(f.changed){
                changedSettled++;
                boolean before=(f.baseMask&mark)!=0,after=(f.newMask&mark)!=0;
                if(before&&!after)damaged++;
                if(after&&!before)corrected++;
            }
        }
        if(variant!=Variant.RAW)axes.observe(f.issuedX,f.start,y);
        observations++;
        // A new split invalidates every outstanding exposure in the
        // subtree it replaces. A mark outside the old parent cannot
        // count as a negative receipt for a child of that parent.
        for(int j=0;j<f.visits;j++){
            if((f.membership[j]&mark)==0)continue;
            int slot=f.node[j];var n=slots[slot];
            if(n.created<0||n.created>f.time){stale++;continue;}
            learn(n,slot,f,f.offset[j],mark,now);
        }
        f.time=-1;
    }
    String structure(){
        StringBuilder out=new StringBuilder();
        describe(out,0);
        return out.toString();
    }
    private void describe(StringBuilder out,int k){
        if(k<0||slots[k].selected<0){out.append('.');return;}
        Node n=slots[k];
        int width=n.count-1;
        int feature=n.selected/width,size=1+n.selected%width;
        out.append('(').append(feature).append('/').append(size).append(n.tests[n.selected].quote(.5)>.5?'+':'-');
        describe(out,n.left);describe(out,n.right);out.append(')');
    }
    Map<String,Object> record(){
        if(used>decisions||observations>decisions||recovered+changed>used||changedSettled>changed
                ||corrected+damaged>changedSettled||generated-removed!=open||open>NODES||topDepth>NODES)
            throw new IllegalStateException("R24_FACTOR_ACCOUNT");
        var m=new LinkedHashMap<String,Object>();
        m.put("issued",Arrays.asList(decisions,used,voted,unsupported,recovered,changed));
        m.put("training",Arrays.asList(observations,comparisons,stale,shifts));
        m.put("branches",Arrays.asList(generated,removed,open,topDepth));
        m.put("search",Arrays.asList(trials,restarts,axesChosen,era));
        m.put("paired",Arrays.asList(changedSettled,corrected,damaged));
        m.put("logGain",gain);m.put("program",structure());return m;
    }
}
