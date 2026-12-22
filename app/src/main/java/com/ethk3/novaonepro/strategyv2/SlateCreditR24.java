package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Online competition on two sets of three proposed numbers. Both use
 * the same three causal input columns. A fixed fit competes with equal
 * contributions and a conditional estimate on their disagreement.
 *
 * The learner starts AFTER coefficients freeze, including on cold reads.
 * Each pending row stores two set probabilities and a complete third
 * distribution. Neither scores nor group membership can be recomputed
 * against an answer at settlement. Only the final distribution is exposed
 * to the original selector, observer and application gates.
 */
final class SlateCreditR24 {
    static final String OP="slate_credit";
    static final int K=10,WORK=12288;
    static long bytes(int end){return (352L<<10)+160L*end;}
    static boolean present(Node n){
        if(OP.equals(n.op))return true;
        for(var k:n.kids)if(present(k))return true;
        return false;
    }
    static Node make(Node[] heads,double[] w,long first){
        if(first<0||first>=1_000_000_000L)throw new IllegalArgumentException("R24_SLATE_DATE");
        return op(OP,heads[0],heads[1],heads[2],constant(w[0]),constant(w[1]),constant(w[2]),
                constant(first/1_000_000L),constant(first/1000L%1000L),constant(first%1000L));
    }
    static long first(Node n){return (long)n.kids[6].param*1_000_000L+(long)n.kids[7].param*1000L+(long)n.kids[8].param;}
    static String invalid(Node n){
        if(n.kids.length!=9)return "SLATE_ARITY";
        int state=0;boolean active=false;
        for(int i=0;i<3;i++){
            var k=n.kids[i];
            if(!"zscore".equals(k.op)||k.kids.length!=1||!k.kids[0].leaf()
                    ||k.kids[0].ints.length!=1)return "SLATE_SOURCE";
            String atom=k.kids[0].op;
            if(i==0&&!ReceiptMatrixR24.TRANSITION.equals(atom)&&!ReceiptStreamR24.NET.equals(atom)
                    &&!ReceiptStreamR24.ROUTE.equals(atom))return "SLATE_FIRST";
            if(i==1&&!ReceiptMatrixR24.ORBIT.equals(atom))return "SLATE_CYCLE";
            if(i==2&&!RegimeSwitchR24.OP.equals(atom)&&!ReceiptStreamR24.MATCH.equals(atom)
                    &&!ReceiptStreamR24.PATH.equals(atom))return "SLATE_FLOW";
            int source=k.kids[0].ints[0];
            if(source<1||source>K||(state&(1<<source))!=0)return "SLATE_REPEATED_SOURCE";
            state|=1<<source;
            var beta=n.kids[3+i];var time=n.kids[6+i];
            if(!"c".equals(beta.op)||!Double.isFinite(beta.param)||Math.abs(beta.param)>1000.)return "SLATE_WEIGHT";
            active|=beta.param!=0.;
            if(!"c".equals(time.op)||time.param!=(int)time.param||time.param<0.||time.param>=1000.)return "SLATE_TIME";
        }
        return active?null:"SLATE_FLAT";
    }
    static final class Audit {
        int issued,settled,late,disagree,helped,harmed,contexts,shifted,held,abandoned;
        double motion;
    }
    private static final int[] SPAN={10,100,1000};
    static final class Counts {
        final double[] byOrder=new double[2*K];
        long at=-1;
        double total;
        void advance(long ordinal,int span){
            if(at==ordinal)return;
            if(at>=0){
                if(ordinal<at)throw new IllegalStateException("R24_SLATE_ORDER");
                double factor=StrictMath.pow(.5,(ordinal-at)/(double)span);
                total*=factor;
                for(int j=0;j<byOrder.length;j++)byOrder[j]*=factor;
            }
            at=ordinal;
        }
        void learn(int order,double mass){
            byOrder[order/K]+=mass;byOrder[K+order%K]+=mass;total+=mass;
        }
        double evidence(int order){
            return .5*(byOrder[order/K]+byOrder[K+order%K]);
        }
    }

    // position in a partition is layout [both, fitted only, equal only,
    // neither]. Sizes are k, 3-k, 3-k, 4+k. Each ordering is a bijection
    // onto these ten slots, so shrinkage preserves the sum exactly.
    static final class Partition {
        final int[] a=new int[K],b=new int[K],code=new int[K],part=new int[K];
        final double[] fit=new double[K],equal=new double[K];
        int left,right,common,align,turn;
        private static int rank(double[] x,int j){
            int count=0;
            for(int i=0;i<K;i++)if(x[i]>x[j]||x[i]==x[j]&&i<j)count++;
            return count;
        }
        static boolean supported(double[] x){
            double lo=x[0],hi=x[0];
            for(double v:x){lo=Math.min(lo,v);hi=Math.max(hi,v);}
            return Double.isFinite(lo)&&Double.isFinite(hi)&&hi-lo>1.e-12;
        }
        boolean form(double[][] x,double[] weights,int priorLeft,int priorRight){
            for(int j=0;j<K;j++){
                fit[j]=x[0][j]*weights[0]+x[1][j]*weights[1]+x[2][j]*weights[2];
                equal[j]=x[0][j]+x[1][j]+x[2][j];
            }
            if(!supported(fit)||!supported(equal))return false;
            left=right=0;
            for(int j=0;j<K;j++){
                a[j]=rank(fit,j);b[j]=rank(equal,j);
                if(a[j]<3)left|=1<<j;
                if(b[j]<3)right|=1<<j;
                part[j]=(a[j]<3?0:2)+(b[j]<3?0:1);
            }
            common=Integer.bitCount(left&right);
            for(int j=0;j<K;j++){
                int f=0,e=0;
                for(int i=0;i<K;i++){
                    if(part[i]<part[j]){f++;e++;}
                    else if(part[i]==part[j]){if(a[i]<a[j])f++;if(b[i]<b[j])e++;}
                }
                code[j]=K*f+e;
            }
            align=0;
            for(int i=0;i<3;i++){
                double sum=0.;
                for(int j=0;j<K;j++)if(part[j]==1)sum+=x[i][j];else if(part[j]==2)sum-=x[i][j];
                if(sum>0.)align|=1<<i;
            }
            turn=1+Integer.compare(Integer.bitCount(priorLeft&left),Integer.bitCount(priorRight&right));
            return true;
        }
        int path(){return (8*common+align)*3+turn;}
    }

    enum Cut {FULL, FROZEN, NO_CONTEXT, FIT_ONLY, EQUAL_ONLY, SHARED_ONLY}
    static final class Stream {
        final Partition p=new Partition();
        final double[] w;
        final double[][] x=new double[3][K];
        final double[] mixture=new double[4],a=new double[SPAN.length],b=new double[SPAN.length],
                seen=new double[SPAN.length];
        final double[] forecast;
        final int[] pending,left,right;
        final byte[] rank,path;
        final Counts[] cells=new Counts[(4+32+96)*SPAN.length];
        final ReplayDatasetR27 d;
        final int[][] labels;
        final int target;
        final Cut cut;
        final Audit audit;
        final long start;
        int size,priorLeft,priorRight,last=-2;
        long time=-1;
        Stream(Node n,ReplayDatasetR27 d,int target,int[][] labels,int end,Cut cut,Audit audit){
            this.d=d;this.labels=labels;this.target=target-1;this.cut=cut;this.audit=audit;
            w=new double[]{n.kids[3].param,n.kids[4].param,n.kids[5].param};
            start=first(n);
            pending=new int[end];left=new int[end];right=new int[end];
            rank=new byte[K*end];path=new byte[end];forecast=new double[(K+2)*end];
            reset();
        }
        void reset(){
            if(audit!=null)audit.abandoned+=size;
            size=0;last=-2;time=-1;
            Arrays.fill(mixture,.25);
            Arrays.fill(a,0.);Arrays.fill(b,0.);Arrays.fill(seen,0.);
            Arrays.fill(cells,null);
        }
        // A row enters the min-heap no earlier than the next prediction.
        // Do not read the winner until its recorded receipt is due.
        private boolean earlier(int i,int j){
            if(d.legacyIdentityR31)return i<j;
            long a=d.knownAtR31[i],b=d.knownAtR31[j];
            return a<b||a==b&&i<j;
        }
        private void enqueue(int i){
            int row=size++;
            while(row>0&&earlier(i,pending[(row-1)/2])){
                pending[row]=pending[(row-1)/2];row=(row-1)/2;
            }
            pending[row]=i;
        }
        private int pop(){
            int head=pending[0],v=pending[--size],k=0;
            while(2*k+1<size){
                int j=2*k+1;
                if(j+1<size&&earlier(pending[j+1],pending[j]))j++;
                if(!earlier(pending[j],v))break;
                pending[k]=pending[j];k=j;
            }
            if(size>0)pending[k]=v;
            return head;
        }
        private void stepTime(long ordinal){
            if(time>=0){
                for(int h=0;h<SPAN.length;h++){
                    double s=StrictMath.pow(.5,(ordinal-time)/(double)SPAN[h]);
                    a[h]*=s;b[h]*=s;seen[h]*=s;
                }
            }
            time=ordinal;
        }
        private static double probability(int set,int j,double top){
            return (set&(1<<j))!=0?top/3.:(1.-top)/7.;
        }
        private int at(int id,int level,int h){
            int r=level==0?id/24:level==1?4+id/3:4+32+id;
            return r*SPAN.length+h;
        }
        private int levels(){return cut==Cut.NO_CONTEXT?1:3;}
        private void settle(int issued,int t){
            int j=labels[issued][target]-1;
            if(j<0||j>=K)throw new IllegalArgumentException("R24_SLATE_LABEL");
            int off=issued*(K+2),id=path[issued];
            boolean fit=(left[issued]&(1<<j))!=0,ref=(right[issued]&(1<<j))!=0;
            long age=time-d.ordinals[issued];
            double mass=0.,old=mixture[3];
            for(int k=0;k<mixture.length;k++){
                double pr=k==0?.1:k==1?probability(left[issued],j,forecast[off]):
                        k==2?probability(right[issued],j,forecast[off+1]):forecast[off+2+j];
                mass+=mixture[k]*=pr;
            }
            if(!(mass>0.))throw new IllegalStateException("R24_SLATE_LIKELIHOOD");
            for(int k=0;k<mixture.length;k++){
                double after=.99*mixture[k]/mass+.01/mixture.length;
                mixture[k]=after;
            }
            if(audit!=null)audit.motion+=Math.abs(mixture[3]-old);
            int order=rank[issued*K+j];
            for(int h=0;h<SPAN.length;h++){
                double amount=StrictMath.pow(.5,age/(double)SPAN[h]);
                seen[h]+=amount;
                if(fit)a[h]+=amount;if(ref)b[h]+=amount;
                for(int l=0;l<levels();l++){
                    int slot=at(id,l,h);
                    if(cells[slot]==null){
                        cells[slot]=new Counts();
                        if(audit!=null&&h==0)audit.contexts++;
                    }
                    var c=cells[slot];c.advance(time,SPAN[h]);c.learn(order,amount);
                }
            }
            LearningStepsR24.observed(t);
            if(audit!=null){
                audit.settled++;if(t>issued+1)audit.late++;
                if(fit&&!ref)audit.helped++;
                if(!fit&&ref)audit.harmed++;
            }
        }
        private void release(int t,long cutoff){
            if(last==t-1)enqueue(last);
            while(size>0&&(d.legacyIdentityR31||d.knownAtR31[pending[0]]<=cutoff)){
                CooperativeContinuationR26.poll();
                int r=pop();
                if(d.legacyIdentityR31||d.recordedDrawKnownByR341(r,cutoff))settle(r,t);
                else if(audit!=null)audit.abandoned++;
            }
        }
        private double top(double[] hits){
            double p=.3;
            // Long to short, shrinking each small window to its parent.
            for(int h=SPAN.length-1;h>=0;h--)p=(hits[h]+10.*p)/(seen[h]+10.);
            return p;
        }
        private void estimate(int t,int off){
            for(int j=0;j<K;j++)forecast[off+2+j]=.1;
            int id=path[t];
            for(int l=0;l<levels();l++)for(int h=SPAN.length-1;h>=0;h--){
                var c=cells[at(id,l,h)];
                if(c==null)continue;
                c.advance(time,SPAN[h]);
                for(int j=0;j<K;j++){
                    int ptr=off+2+j;
                    forecast[ptr]=(c.evidence(p.code[j])+10.*forecast[ptr])/(c.total+10.);
                }
            }
        }

        void run(ScopedScoresR31[] in,int end,double[] out){
            Arrays.fill(out,Double.NaN);
            long prev=-1;
            for(int t=0;t<end;t++){
                CooperativeContinuationR26.poll();
                if(d.ordinals[t]<start)continue;
                long cutoff=d.causal.before(t);
                if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(cutoff<=prev||prev<=0)))reset();
                prev=cutoff;
                if(cutoff<=0&&!d.legacyIdentityR31)continue;
                stepTime(d.ordinals[t]);
                if(cut!=Cut.FROZEN)release(t,cutoff);
                for(int i=0;i<3;i++)in[i].copyRow(t,x[i]);
                boolean linked=last==t-1;
                if(!p.form(x,w,linked?priorLeft:0,linked?priorRight:0))continue;
                priorLeft=left[t]=p.left;priorRight=right[t]=p.right;
                last=t;path[t]=(byte)p.path();
                for(int j=0;j<K;j++)rank[t*K+j]=(byte)p.code[j];
                int offset=t*(K+2);
                double l=forecast[offset]=top(a),r=forecast[offset+1]=top(b);
                estimate(t,offset);
                if(audit!=null){audit.issued++;if(p.left!=p.right)audit.disagree++;}
                double hi=0.,lo=1.;
                for(int j=0;j<K;j++){
                    double p1=probability(p.left,j,l),p2=probability(p.right,j,r),p3=forecast[offset+2+j];
                    double z=cut==Cut.FIT_ONLY?p1:cut==Cut.EQUAL_ONLY?p2:cut==Cut.SHARED_ONLY?p3:
                            mixture[0]*.1+mixture[1]*p1+mixture[2]*p2+mixture[3]*p3;
                    hi=Math.max(hi,z);lo=Math.min(lo,z);out[t*K+j]=z;
                }
                if(cut!=Cut.FROZEN&&hi-lo<1.e-12){
                    Arrays.fill(out,t*K,t*K+K,Double.NaN);
                    if(audit!=null)audit.held++;
                }else if(audit!=null){
                    int k=0;
                    for(int j=1;j<K;j++)if(out[t*K+j]>out[t*K+k])k=j;
                    if((p.left&(1<<k))==0)audit.shifted++;
                }
            }
        }
    }
    static void evaluate(Node n,FeatureCacheR27 f,int target,ScopedScoresR31[] inputs,
                         int[][] labels,int end,double[] output,boolean critical,Cut cut,Audit audit){
        if(invalid(n)!=null||target<1||target>K||end<0||end>f.data.size()||labels.length<end
                ||output.length!=f.data.size()*K||ReplayEvaluatorR27.allowedRowsR24(end)!=end)
            throw new IllegalArgumentException("R24_SLATE_SHAPE");
        var req=f.memoryBudgetR31().tryAcquire(OP,
                critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL,
                bytes(end),()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(var lease=req.lease){
            new Stream(n,f.data,target,labels,end,cut,audit).run(inputs,end,output);
        }
    }
}
