package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Conditional partition of a single ten-way observation. At a node the
 * null odds of A against B are |A|:|B|, not 1:1. The alternative transports
 * the odds, never the number of labels. A descendant can change the relative
 * odds inside its cell only. The parent's probability of that cell is fixed.
 * Thus splitting one common seat into many descriptions cannot multiply
 * its evidence. There is no fitting to co-occurrence counts of digit names.
 *
 * Predicates move with both programs, a fitted permutation word, and the
 * last revealed ten-position assignments of the two programs. Learn the
 * interaction and recursively graft conditional contrasts when they shorten
 * the prospective code. A new path must earn its own support. No replay
 * of a profitable prefix into a new descendant.
 */
final class ContrastPartitionR24 {
    static final String OP="set_partition",ABI="R24_CONDITIONAL_PARTITION_1";
    static final int BYTES=824*1024,WORK_UNITS=31488;
    static final int ATOMS=12,JOINT=ATOMS+ATOMS*(ATOMS-1)/2;
    static final int HARD=JOINT+2,ROOT=HARD+4,NODES=7,WIDTH=ROOT+(NODES-1)*ATOMS,ALL=1023;
    private static final double LOG_TWO=StrictMath.log(2.);
    static final class Proof {
        final double[] odds=new double[WIDTH],q=new double[K];
        final int[] version=new int[NODES],cell=new int[NODES];
        final int[] split=new int[NODES];
        int era;
        void clear(){Arrays.fill(cell,0);}
    }
    static final class Ticket {
        int index,a,b,selection;
        final int[] set=new int[ROOT];
        final Proof slow=new Proof(),fast=new Proof();
        boolean ambiguous;
        final double[] cells=new double[4*K],first=new double[4],second=new double[4];
        // Independent uniform choices only WITHIN each tied boundary of
        // the two ranking programs. This is an integration over unknown
        // seats, not a probability assigned to the winning digit.
        void resolve(double[] x,Cut mode){
            ambiguous=(a==0||b==0)&&mode!=Cut.NO_LEFT&&mode!=Cut.NO_RIGHT
                    &&mode!=Cut.LINEAR&&mode!=Cut.CLASS_ONLY;
            if(!ambiguous)return;
            Arrays.fill(first,0.);Arrays.fill(second,0.);
            for(int j=0;j<K;j++){
                double l=x[j*D+1]+.3,r=x[j*D+3]+.3;
                for(int group=0;group<4;group++){
                    double m=((group&1)==0?1-l:l)*((group&2)==0?1-r:r);
                    cells[group*K+j]=m;
                    first[group]+=m;second[group]+=m*m;
                }
            }
        }
        boolean local;
        double[] forecast(){return local?fast.q:slow.q;}
    }
    static int offset(int node){return node==0?0:ROOT+ATOMS*(node-1);}
    static int width(int node,Cut cut){
        if(node!=0||cut==Cut.LINEAR)return ATOMS;
        if(cut==Cut.CLASS_ONLY)return 4;
        return HARD;
    }
    static void products(int[] sets){
        int at=ATOMS;
        // Signed Walsh products. A pure joint contrast can have no linear
        // projection on either component. Add the two asymmetric events
        // so overlap is measured directly at its true changing exposure.
        for(int i=1;i<ATOMS;i++)for(int j=0;j<i;j++)sets[at++]=sets[i]^sets[j];
        sets[at++]=sets[0]&sets[1];
        sets[at]=sets[0]|sets[1];
    }

    static final class Tree {
        final double[] weight=new double[WIDTH],precision=new double[WIDTH],gain=new double[WIDTH];
        final int[] branch=new int[NODES],version=new int[NODES];
        final double[] scratch=new double[K];
        final Cut cut;
        final Audit audit;
        final boolean adaptive;
        int epoch,rows;
        double adverse;
        Tree(Cut c,Audit a,boolean local){
            cut=c;audit=a;adaptive=local;
            Arrays.fill(precision,1.);Arrays.fill(branch,-1);
        }
        private void detach(int node){
            if(node>=NODES)return;
            version[node]++;
            int lo=offset(node),hi=lo+(node==0?ROOT:ATOMS);
            Arrays.fill(precision,lo,hi,1.);
            Arrays.fill(weight,lo,hi,0.);
            Arrays.fill(gain,lo,hi,0.);
            if(branch[node]>=0){
                branch[node]=-1;
                if(audit!=null)audit.partPruned++;
                detach(2*node+1);detach(2*node+2);
            }
        }
        void reset(){detach(0);rows=0;adverse=0.;epoch++;}
        private void grow(int node){
            if(node*2+2>=NODES||cut==Cut.LINEAR||cut==Cut.CLASS_ONLY||cut==Cut.QUADRATIC)return;
            int n=width(node,cut),off=offset(node);
            // A direction must cover its own dictionary and path choices.
            // Replacing a living branch also pays for a change of code.
            int chosen=branch[node],best=chosen;
            double level=StrictMath.log(2.*n*(node+1.));
            if(chosen>=0){
                if(gain[off+chosen]<0)best=-1;
                else level=Math.max(level,gain[off+chosen]+LOG_TWO);
            }
            for(int j=0;j<n;j++)if(gain[off+j]>level){
                best=j;level=gain[off+j];
            }
            if(best==chosen)return;
            if(chosen>=0&&audit!=null)audit.partPruned++;
            detach(2*node+1);detach(2*node+2);
            branch[node]=best;
            if(best>=0&&audit!=null){
                audit.partGrown++;
                if(node==0&&best>=ATOMS)audit.partJoint++;
                if(node!=0)audit.partNested++;
            }
        }
        void issue(Ticket ticket,Proof proof){
            proof.era=epoch;proof.clear();
            predict(0,ALL,1.,ticket,proof);
        }
        private void predict(int node,int cell,double mass,Ticket f,Proof proof){
            int[] set=f.set;
            int count=Integer.bitCount(cell);
            if(count==1){
                proof.q[Integer.numberOfTrailingZeros(cell)]=mass;
                return;
            }
            proof.version[node]=version[node];proof.cell[node]=cell;
            int off=offset(node),n=width(node,cut),split=branch[node];
            proof.split[node]=split;
            int low=split<0?0:cell&set[split],high=cell^low;
            boolean recurse=low!=0&&high!=0;
            if(!recurse)Arrays.fill(scratch,0.);
            // Integrate over all contrasts including the null. A column
            // with a degenerate split is neutral on this issue. Bound the
            // log-sum-exp calculation without clipping the learned margin.
            double peak=0;
            for(int j=0;j<n;j++)peak=Math.max(peak,gain[off+j]);
            if(node==0&&f.ambiguous)for(int g=0;g<4;g++)
                if(count*f.second[g]-f.first[g]*f.first[g]>1.e-12)peak=Math.max(peak,gain[HARD+g]);
            double same=n*StrictMath.exp(-peak),total=same;
            int left=Integer.bitCount(low);
            double share=0.;
            for(int j=0;j<n;j++){
                int subset=cell&set[j],m=Integer.bitCount(subset),index=off+j;
                double support=StrictMath.exp(gain[index]-peak);
                total+=support;
                if(m==0||m==count){
                    same+=support;
                    continue;
                }
                double odds=StrictMath.exp(weight[index]);
                proof.odds[index]=odds;
                double other=support*count/(count-m+m*odds);
                double diff=other*(odds-1.);
                same+=other;
                if(recurse){
                    share+=diff*Integer.bitCount(subset&low);
                }else for(int bits=subset;bits!=0;bits&=bits-1)
                    scratch[Integer.numberOfTrailingZeros(bits)]+=diff;
            }
            if(node==0&&f.ambiguous){
                // P(i) is proportional to 1 + (odds - 1) * u_i. Its
                // denominator integrates all legal completions. It is
                // never rounded into an arbitrary third-place winner.
                for(int g=0;g<4;g++){
                    double m=f.first[g];
                    if(!(count*f.second[g]-m*m>1.e-12))continue;
                    int k=HARD+g;
                    double odds=StrictMath.exp(weight[k]);proof.odds[k]=odds;
                    double support=StrictMath.exp(gain[k]-peak);
                    double other=support*count/(count-m+m*odds);
                    same+=other;total+=support;
                    for(int i=0;i<K;i++){
                        double diff=other*(odds-1.)*f.cells[K*g+i];
                        if(!recurse)scratch[i]+=diff;
                        else if((low&1<<i)!=0)share+=diff;
                    }
                }
            }
            double scale=mass/(count*total);
            if(!recurse){
                for(int bits=cell;bits!=0;bits&=bits-1){
                    int d=Integer.numberOfTrailingZeros(bits);
                    proof.q[d]=scale*(same+scratch[d]);
                }
            }else{
                double p=scale*(same*left+share);
                predict(2*node+1,low,p,f,proof);
                predict(2*node+2,high,mass-p,f,proof);
            }
        }
        /** Update only the nodes visited by the settled outcome. Every
         * likelihood uses the exact odds at issue even after a delay. */
        boolean learn(Ticket f,Proof proof,int y){
            if(proof.era!=epoch)return false;
            int bit=1<<y;
            for(int node=0;node<NODES;){
                int cell=proof.cell[node];
                if(cell==0||proof.version[node]!=version[node])break;
                if((cell&bit)==0)throw new IllegalStateException("R24_PARTITION_PATH");
                int count=Integer.bitCount(cell),off=offset(node),n=width(node,cut);
                int split=proof.split[node];
                for(int j=0;j<n;j++){
                    int subset=cell&f.set[j],m=Integer.bitCount(subset);
                    if(m==0||m==count)continue;
                    int index=off+j;
                    double odds=proof.odds[index],z=count-m+m*odds;
                    double yes=(subset&bit)!=0?1.:0.;
                    double estimate=m*odds/z;
                    double var=estimate*(1.-estimate);
                    double derivative=yes-estimate;
                    if(cut==Cut.OTHER_LOSS){
                        double q=(double)m/count;
                        gain[index]+=(yes-q)*(yes-q)-derivative*derivative;
                        derivative*=2*var;var*=2*var;
                    }else gain[index]+=StrictMath.log(count*(yes==1.?odds:1.)/z);
                    precision[index]+=var;
                    double step=derivative/precision[index];
                    // Finite predictions are required for every digit,
                    // including contradictions after long perfect runs.
                    weight[index]=Math.max(-6.,Math.min(6.,weight[index]+step));
                }
                if(node==0&&f.ambiguous)for(int g=0;g<4;g++){
                    double m=f.first[g],s=f.second[g],spread=count*s-m*m;
                    if(!(spread>1.e-12))continue;
                    int k=HARD+g;
                    double odds=proof.odds[k],z=count-m+m*odds;
                    double observed=f.cells[K*g+y],num=1.-observed+observed*odds;
                    double mu=odds*m/z;
                    // Marginal log likelihood. The posterior seat weight
                    // at the observed winner differs from its prior weight.
                    double gradient=odds*observed/num-mu,curvature=mu*(1.-mu);
                    if(cut==Cut.OTHER_LOSS){
                        double prior=m/count,mean=(m+(odds-1.)*s)/z;
                        double slope=odds*spread/(z*z);
                        gradient=2.*(observed-mean)*slope;
                        curvature=2.*slope*slope;
                        gain[k]+=(observed-prior)*(observed-prior)-(observed-mean)*(observed-mean);
                    }else gain[k]+=StrictMath.log(count*num/z);
                    precision[k]+=curvature;
                    weight[k]=Math.max(-6.,Math.min(6.,weight[k]+gradient/precision[k]));
                }
                grow(node);
                if(split<0)break;
                node=2*node+((f.set[split]&bit)!=0?1:2);
            }
            rows++;
            if(adaptive){
                // Prospective excess length under the prior cell model.
                // The reference sees neither a fitted change point nor the
                // current result. Retain the long tree on local reversal.
                adverse=Math.max(0.,adverse-StrictMath.log(K*proof.q[y]));
                if(adverse>StrictMath.log(2.+rows)){
                    reset();
                    if(audit!=null)audit.partRebuild++;
                }
            }
            return true;
        }
    }
    private final Tree original,renewal;
    private final Cut cut;
    private final Audit audit;
    private final Ticket[] tickets=new Ticket[WAIT];
    private final int[] pending=new int[WAIT],forward=new int[K],backward=new int[K];
    private final OrbitSpectrumR24.Frame frame=new OrbitSpectrumR24.Frame();
    private final double[] z=new double[K],coordinates=new double[K*D];
    private int size,last=-1,leftState,rightState;
    private double duel;
    ContrastPartitionR24(Cut mode,Audit record){
        cut=mode;audit=record;
        original=new Tree(mode,audit,false);
        renewal=new Tree(mode,audit,true);
        for(int i=0;i<WAIT;i++)tickets[i]=new Ticket();
    }
    private void reset(){
        original.reset();renewal.reset();
        size=0;last=-1;duel=0.;leftState=rightState=0;
        if(audit!=null)audit.resets++;
    }
    private void receive(Ticket f,int[] draw,int target,int now){
        int y=draw[target]-1;
        if(y<0||y>=K)throw new IllegalArgumentException("R24_PARTITION_LABEL");
        if(f.index>last){
            int l=0,r=0,seen=0;
            for(int slot=0;slot<K;slot++){
                int item=draw[slot]-1;
                if(item<0||item>=K||(seen&1<<item)!=0)throw new IllegalArgumentException("R24_PARTITION_ASSIGNMENT");
                seen|=1<<item;
                if((f.a&1<<item)!=0)l|=1<<slot;
                if((f.b&1<<item)!=0)r|=1<<slot;
            }
            last=f.index;leftState=l;rightState=r;
        }
        int delay=now-f.index-1;
        original.learn(f,f.slow,y);
        if(renewal.learn(f,f.fast,y)){
            if(renewal.epoch!=f.fast.era)duel=0.;
            else{
                double horizon=StrictMath.sqrt(1.+renewal.rows);
                duel=StrictMath.exp(-1./horizon)*duel+StrictMath.exp(-delay/horizon)
                        *StrictMath.log(f.fast.q[y]/f.slow.q[y]);
            }
        }else if(audit!=null)audit.partStale++;
        LearningStepsR24.observed(now);
        if(audit==null)return;
        double[] q=f.forecast();
        audit.learned++;if(delay>0)audit.late++;
        audit.actionLoss-=StrictMath.log(q[y]);
        if(f.ambiguous){
            audit.partTied++;
            for(int g=0;g<4;g++)if(K*f.second[g]-f.first[g]*f.first[g]>1.e-12){
                audit.partResolved++;break;
            }
        }
        if(f.a!=0&&f.b!=0){
            int shared=f.a&f.b;
            int overlap=Integer.bitCount(shared);
            audit.partPaired++;audit.partOverlap[overlap]++;
            boolean a=(f.a&(1<<y))!=0,b=(f.b&(1<<y))!=0;
            int group=(a?1:0)+(b?2:0);
            audit.partWinners[group]++;
            if(group==3)audit.partCommonHits[overlap]++;
        }
        int chosen=f.selection;
        if(chosen==0)return;
        boolean hit=(chosen&(1<<y))!=0;
        if(hit)audit.wins++;else audit.losses++;
        audit.logLoss-=StrictMath.log(q[y]);
        double p=0.;
        for(int i=0;i<K;i++)if(((chosen&(1<<i))!=0)==hit)p+=q[i];
        audit.excess+=StrictMath.log(p/(hit?.3:.7));
        if(f.a!=0&&f.b!=0){
            if(hit&&((f.a|f.b)&(1<<y))==0)audit.added++;
            if(!hit&&((f.a&f.b)&(1<<y))!=0)audit.lost++;
        }
    }
    private void settle(OrbitSpectrumR24.Clock c,int[][] labels,int target){
        int kept=0;
        for(int j=0;j<size;j++){
            int t=pending[j];Ticket f=tickets[t%WAIT];
            if(f.index!=t||t>=c.t||c.t-t>WAIT)throw new IllegalStateException("R24_PARTITION_TICKET");
            if(c.visible(t)){
                if(cut!=Cut.FROZEN)receive(f,labels[t],target,c.t);
            }else if(c.t-t<WAIT)pending[kept++]=t;
            else if(audit!=null)audit.expired++;
        }
        size=kept;
    }
    private boolean issue(Node n,OrbitSpectrumR24.Clock c,ScoreInputR31 left,ScoreInputR31 right,double[] out){
        int t=c.t,word=address(n,3);
        // The controls use the same calendar and missingness as the full
        // program. Removing a block removes its entire path to prediction.
        if(!frame.read(c,address(n,2),word))return false;
        Ticket f=tickets[t%WAIT];int[] set=f.set;
        Arrays.fill(set,0);Arrays.fill(coordinates,0.);
        if(!ReplayEvaluatorR27.logitsR24(n.kids[0],left,t,z))return false;
        f.a=set[0]=cut==Cut.NO_LEFT?0:ranks(z,coordinates,0);
        if(!ReplayEvaluatorR27.logitsR24(n.kids[1],right,t,z))return false;
        f.b=set[1]=cut==Cut.NO_RIGHT?0:ranks(z,coordinates,2);
        for(int j=0;j<K;j++){
            if(coordinates[j*D]>0)set[2]|=1<<j;
            if(coordinates[j*D+2]>0)set[3]|=1<<j;
        }
        if(cut!=Cut.NO_ORBIT){
            frame.apply(word,forward);
            OrbitSpectrumR24.invert(forward,backward);
            int[] row=c.d.draws[c.source];
            for(int slot=0;slot<K;slot++){
                int bit=1<<(row[slot]-1);
                int next=1<<(row[forward[slot]]-1),prior=1<<(row[backward[slot]]-1);
                // Two directions matter. Do not collapse an oriented orbit
                // to its number of fixed points or the sum of its two moves.
                if((next&f.a)!=0)set[4]|=bit;
                if((next&f.b)!=0)set[5]|=bit;
                if((prior&f.a)!=0)set[6]|=bit;
                if((prior&f.b)!=0)set[7]|=bit;
                if((leftState&1<<forward[slot])!=0)set[8]|=bit;
                if((rightState&1<<forward[slot])!=0)set[9]|=bit;
                if((leftState&1<<backward[slot])!=0)set[10]|=bit;
                if((rightState&1<<backward[slot])!=0)set[11]|=bit;
            }
        }
        products(set);f.resolve(coordinates,cut);
        f.index=t;
        original.issue(f,f.slow);renewal.issue(f,f.fast);
        f.local=cut==Cut.SHORT_ONLY||cut!=Cut.LONG_ONLY&&duel>0.;
        pending[size++]=t;
        double[] q=f.forecast();
        f.selection=top(q);
        if(f.selection!=0){
            System.arraycopy(q,0,out,t*K,K);
            if(audit!=null){
                audit.issued++;
                if(f.selection==f.a||f.selection==f.b)audit.stable++;else audit.changed++;
                if(f.local)audit.shortLead++;
            }
        }
        return true;
    }
    static void run(Node n,ReplayDatasetR27 data,int tp,ScoreInputR31 left,ScoreInputR31 right,
                    int[][] labels,int end,double[] out,Cut mode,Audit audit){
        var clock=new OrbitSpectrumR24.Clock(data);
        var model=new ContrastPartitionR24(mode,audit);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            if(clock.advance(t))model.reset();
            model.settle(clock,labels,tp-1);
            if(!model.issue(n,clock,left,right,out)&&audit!=null)audit.missing++;
        }
    }
}
