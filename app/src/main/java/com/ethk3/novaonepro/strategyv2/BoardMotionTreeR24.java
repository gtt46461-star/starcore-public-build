package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.at;

/**
 * Online partition of complete movements in learned coordinates. A node
 * observes three disjoint streams in order: locations for possible cuts,
 * responses to propose one cut, then paired forecasts made with that cut.
 * The responses in the last stream cannot propose or alter the question.
 * Children start without scores. Each node uses one forecast per draw.
 */
final class BoardMotionTreeR24 {
    static final String OP="field_motion_tree",ABI="R24_CAUSAL_MOTION_TREE_1",NAME="整盘迁移条件树";
    static final String DETAIL="用整盘路径和四个窗口的联动学习划分条件。提案后另用连续两段比较分组与合并的预测。"
            +"通过才建立分支，各自从零学习 100 格分配。走势再次出现可返回原分支，反馈变差时降低分支影响。";
    static final int CODE=72,FEATURES=24,WARM=2*K,GROW=6*K,BLOCK=4*K,MIN=WARM+GROW+2*BLOCK;
    static final long COST=65536L;
    static final String[] NAMES={"迁移环规模","相对路径环规模","连续同向迁移","两步返回","先后次序一致",
            "相对路径与新迁移重合","相对路径次序一致","跨期去向一致"};
    static final String[] MODES={"迁移重合","次序差","跨期联动","同期协同"};
    static final double[] RETAIN=BoardSequenceR24.RETENTION;
    static boolean kind(String op){return OP.equals(op)||BoardInteractionR24.OP.equals(op);}
    static String title(String op){return BoardInteractionR24.OP.equals(op)?BoardInteractionR24.NAME:NAME;}
    static long work(String op){return COST+(BoardInteractionR24.OP.equals(op)?BoardInteractionR24.EXTRA:0);}
    static boolean scalar(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return scalar(BoardBlendR24.arm(n,0))||scalar(BoardBlendR24.arm(n,1));
        return OP.equals(BoardPreferenceR24.base(n));
    }
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return kind(BoardPreferenceR24.base(n));
    }
    static long reserve(int end,int peak){return reserve(end,peak,false);}
    static long reserve(int end,int peak,boolean paired){
        // An accepted split consumes at least MIN distinct disclosed tickets.
        // Internal nodes release the trial and fit tables.
        return (48L<<10)+(1L+end/MIN)*(28L<<10)+(peak+3L)*(6L<<10)
                +(paired?(16L<<10)+(1L+end/MIN)*(8L<<10):0L);
    }
    static String cue(int feature){
        if(feature>=FEATURES&&feature<BoardInteractionR24.LIMIT)
            return cue(BoardInteractionR24.first(feature))+" × "+cue(BoardInteractionR24.second(feature));
        if(feature<0||feature>=FEATURES)throw new IllegalArgumentException("R24_TREE_CUE");
        return feature<8?NAMES[feature]:BoardJourneyR24.WIDTH[(feature-8)/4]+" 期"+MODES[feature%4];
    }
    static final class Stamp {
        int issued=-1,node,epoch,trial=-1,side,skipped;
        final double[] x=new double[FEATURES],base=new double[CELL],candidate=new double[SPANS.length*CELL];
        final double[] used=new double[SPANS.length];
        double mix;
        boolean forecast,changed;
    }

    // A and B are successive permutations of sites. M is the learned
    // relative transport, independent of any numeric class of the symbols.
    static int cycle(int origin,long map){
        int k=at(map,origin),n=1;
        while(k!=origin&&n<=K){k=at(map,k);n++;}
        if(n>K)throw new IllegalArgumentException("R24_TREE_CYCLE");
        return n;
    }
    static void geometry(double[] x,long a,long b,long m){
        Arrays.fill(x,0.);
        for(int i=0;i<K;i++){
            int u=at(a,i),v=at(b,i),w=at(m,i);
            x[0]+=cycle(i,b);x[1]+=cycle(i,m);
            if(u==v)x[2]++;
            if(at(b,u)==i)x[3]++;
            if(at(b,u)==at(a,v))x[4]++;
            if(w==v)x[5]++;
            if(at(m,v)==at(b,w))x[6]++;
            if(at(b,u)==w)x[7]++;
        }
    }
    // One observation is a pair of entire permutations, not 100 labels.
    // For z(A,B) = (<A,Bnow>-1)(<B,M>-1), center the product by both
    // terms. Remove the query's own (A,Bnow) from all historic moments.
    static void moments(double[] x,int base,BoardJourneyR24.Window w,long a,long b,long m){
        int n=w.count-1;
        if(n<=0){Arrays.fill(x,base,base+4,Double.NaN);return;}
        int follow=0,order=0,lead=0,now=0,same=0,following=0,aa=0,bb=0,am=0;
        for(int i=0;i<K;i++){
            int u=i*K+at(b,i),v=i*K+at(m,i);
            follow+=w.flow[u]-1;
            lead+=w.previous[u];now+=w.flow[v];order+=w.order[v];
            if(at(a,i)==at(b,i))aa++;
            if(at(b,i)==at(m,i))bb++;
            if(at(a,i)==at(m,i))am++;
            if(at(b,at(a,i))==at(m,i))order--;
            if(at(a,at(b,i))==at(m,i))order++;
            for(int j=0;j<K;j++){
                int k=u*CELL+j*K+at(m,j);
                same+=w.same[k];following+=w.next[k];
            }
        }
        int prior=0;
        for(int j=0;j<K;j++)prior+=w.previous[j*K+at(m,j)];
        lead-=aa;now-=bb;prior-=am;
        x[base]=follow/(double)n;x[base+1]=order/(double)n;
        x[base+2]=(following-aa*bb-lead-now+n)/(double)n;
        x[base+3]=(same-aa*am-lead-prior+n)/(double)n;
    }
    static int address(Ticket q,int i,int j){return q.row[i]*K+q.column[j];}
    static class Proposal {
        final int index;
        final double cut,other;
        final double[] both=new double[CELL],left=new double[CELL],right=new double[CELL];
        final int[] minority=new int[2];
        final double[] advantage=new double[2],uncertainty=new double[2];
        int settled;
        Proposal(int feature,double threshold,int count,int size,int[] totals,int[] side){
            this(feature,threshold,0.);
            for(int k=0;k<CELL;k++){
                int n=side[index*CELL+k];
                both[k]=(totals[k]+1.)/(size+K);
                left[k]=(n+1.)/(count+K);
                right[k]=(totals[k]-n+1.)/(size-count+K);
            }
        }
        Proposal(int feature,double first,double second){index=feature;cut=first;other=second;}
        double lower(){return Math.min(advantage[0],advantage[1]);}
        void verify(int branch,double[] x,int[] outcome){
            int block=settled/BLOCK;
            if(block>1||branch<0||branch>1)throw new IllegalStateException("R24_TREE_PHASE");
            if(branch==0)minority[block]++;
            compare(outcome,branch==0?left:right,both,advantage,uncertainty,block);
            settled++;
        }
        static void compare(int[] outcome,double[] selected,double[] both,double[] advantage,double[] uncertainty,int block){
            double gain=0.,norm=0.;
            for(int k=0;k<CELL;k++){
                double delta=selected[k]-both[k];
                gain+=delta*((outcome[k/K]==k%K?1.:0.)-.5*(both[k]+selected[k]));
                norm+=delta*delta;
            }
            advantage[block]+=gain;
            uncertainty[block]+=Math.max(norm/(K-1),gain*gain);
        }
        boolean wins(){
            if(settled!=2*BLOCK)return false;
            for(int i=0;i<2;i++)if(minority[i]<K/2||BLOCK-minority[i]<K/2||
                    !(advantage[i]>StrictMath.sqrt(uncertainty[i])))return false;
            return true;
        }
    }
    static final class Discovery {
        final double[] threshold=new double[FEATURES];
        final int[] count=new int[FEATURES],total=new int[CELL],side=new int[CELL*FEATURES];
        int samples;
        final BoardInteractionR24.Fit paired;
        Discovery(boolean interaction){paired=interaction?new BoardInteractionR24.Fit():null;}
        void warm(double[] x){
            for(int i=0;i<FEATURES;i++)threshold[i]+=x[i];
            if(++samples==WARM)for(int i=0;i<FEATURES;i++)threshold[i]/=WARM;
        }
        void observe(double[] x,int[] y){
            if(paired!=null){
                paired.observe(samples-WARM,threshold,x,y);samples++;
                return;
            }
            for(int i=0;i<K;i++)total[i*K+y[i]]++;
            for(int f=0;f<FEATURES;f++){
                if(!Double.isFinite(x[f])){threshold[f]=Double.NaN;continue;}
                if(x[f]>threshold[f])continue;
                count[f]++;
                for(int i=0;i<K;i++)side[f*CELL+i*K+y[i]]++;
            }
            samples++;
        }
        Proposal propose(){
            if(samples!=WARM+GROW)throw new IllegalStateException("R24_TREE_FIT");
            if(paired!=null)return paired.propose(threshold);
            int chosen=-1;
            double best=0.;
            for(int f=0;f<FEATURES;f++){
                int a=count[f],b=GROW-a;
                if(!Double.isFinite(threshold[f])||a<K||b<K)continue;
                // Gain on the entire response matrix after subtracting
                // the within-group sampling variance of each cell mean.
                double gain=0.;
                for(int k=0;k<CELL;k++){
                    int n=side[f*CELL+k];
                    double l=n/(double)a,r=(total[k]-n)/(double)b;
                    gain+=(l-r)*(l-r)-l*(1.-l)/(a-1)-r*(1.-r)/(b-1);
                }
                gain*=a*b;
                if(gain>best){best=gain;chosen=f;}
            }
            return chosen<0?null:new Proposal(chosen,threshold[chosen],count[chosen],GROW,total,side);
        }
    }
    static final class Memory {
        final double[] count=new double[CELL];
        final BoardScalePathR24.Credit credit=new BoardScalePathR24.Credit();
        double sum,drawdown;
        int last=-1;
        // One permutation is one score. A stretch of underperformance
        // against the unaltered forecast discounts this horizon only.
        // Silence cannot remove that discount. The branch keeps issuing
        // its unaltered proposal for comparison even at zero influence.
        double participation(){
            return credit.fraction()*StrictMath.exp(-drawdown);
        }
        void age(int t,int h){
            if(last>t)throw new IllegalStateException("R24_TREE_TIME");
            if(last>=0&&t!=last){
                double d=t==last+1?RETAIN[h]:StrictMath.pow(RETAIN[h],t-last);
                for(int k=0;k<CELL;k++)count[k]*=d;
                sum*=d;credit.age(d);
            }
            last=t;
        }
        void learn(int[] outcome,Stamp s,int now,int h){
            age(now,h);
            int elapsed=now-1-s.issued-s.skipped;
            if(elapsed<0)throw new IllegalStateException("R24_TREE_EARLY_CLOCK");
            double w=elapsed==0?1.:StrictMath.pow(RETAIN[h],elapsed);
            for(int i=0;i<K;i++)count[i*K+outcome[i]]+=w;
            sum+=w;
            if(!s.forecast||w==0.)return;
            double dot=0.,length=0.,loss=0.;
            for(int i=0;i<CELL;i++){
                double proposal=s.candidate[h*CELL+i],dx=proposal-s.base[i];
                boolean chosen=outcome[i/K]==i%K;
                dot+=dx*((chosen?1.:0.)-s.base[i]);
                length+=dx*dx;
                if(chosen)loss+=StrictMath.log(s.base[i]/proposal)/K;
            }
            credit.settle(dot,length,s.used[h],w);
            double retention=w==1.?RETAIN[h]:StrictMath.pow(RETAIN[h],w);
            drawdown=Math.max(0.,retention*drawdown+w*loss);
        }
    }
    static final class Node {
        final int depth;
        final boolean paired;
        int first=-1,feature=-1,epoch,serial,lastFit=-1;
        double cut,secondCut,lowerGain;
        Discovery fit;
        Proposal challenger;
        Memory[] memory;
        Node(int depth,boolean paired){
            this.depth=depth;this.paired=paired;fit=new Discovery(paired);
            if(depth>0){
                memory=new Memory[SPANS.length];
                Arrays.setAll(memory,i->new Memory());
            }
        }
        void restart(){
            epoch++;fit=new Discovery(paired);challenger=null;
        }
        void activate(int child){
            first=child;
            cut=challenger.cut;feature=challenger.index;
            secondCut=challenger.other;
            lowerGain=challenger.lower();
            memory=null;fit=null;challenger=null;epoch++;
        }
    }
    final ArrayList<Node> nodes=new ArrayList<>();
    final int[] y=new int[K];
    int issued,settled,nominated,judged,passed,maximumDepth,forecasts,graded,applied,stale;
    int lastApplied=-1,lastFeature=-1,changed;
    int skipped,interruptions,segment,carried,lateAcross;
    // Preserve only associations learned from previously disclosed
    // complete boards. The raw coordinates, bank, trajectory, and 24-row
    // warmup are rebuilt. No transition is ever inferred across a gap.
    static boolean bridge(ReplayDatasetR27 d,int t,long previous,long cutoff){
        if(t<=0||d.legacyIdentityR31||previous<=0||cutoff<=previous)return false;
        long delta=d.ordinals[t]-d.ordinals[t-1];
        return delta>1&&delta<=BoardJourneyR24.MAX&&!d.consecutive(t,1);
    }
    void resume(ReplayDatasetR27 d,int t){
        int missing=Math.toIntExact(d.ordinals[t]-d.ordinals[t-1]-1);
        if(t<=segment||missing<1||missing>=BoardJourneyR24.MAX)
            throw new IllegalArgumentException("R24_TREE_BAD_GAP");
        skipped=Math.addExact(skipped,missing);
        interruptions++;segment=t;carried=settled;
    }
    void pending(Ticket q,int[][] labels,int t){
        if(q.issued>=segment)throw new IllegalArgumentException("R24_TREE_SEGMENT");
        if(q.tree==null||q.tree.issued!=q.issued||q.masks[0]==0)return;
        int before=settled;
        reveal(q,labels[q.issued],t);
        if(settled>before){
            lateAcross++;carried++;LearningStepsR24.observed(t);
        }
    }
    double realized;
    final boolean paired;
    BoardMotionTreeR24(){this(false);}
    BoardMotionTreeR24(boolean paired){this.paired=paired;nodes.add(new Node(0,paired));}
    int route(double[] x){
        int id=0;
        while(nodes.get(id).first>=0){
            var n=nodes.get(id);
            int direction=BoardInteractionR24.branch(x,n.feature,n.cut,n.secondCut);
            if(direction<0)return -1;
            id=n.first+direction;
        }
        return id;
    }
    void issue(Stamp s,int t,double[] p,double[] alpha){
        s.skipped=skipped;s.node=route(s.x);s.issued=t;s.forecast=false;s.changed=false;s.mix=0.;s.trial=-1;s.side=-1;
        if(s.node<0)return;
        issued++;
        var leaf=nodes.get(s.node);
        s.epoch=leaf.epoch;
        if(leaf.challenger!=null){
            var ch=leaf.challenger;
            s.side=BoardInteractionR24.branch(s.x,ch.index,ch.cut,ch.other);
            if(s.side>=0)s.trial=leaf.serial;
        }
        if(leaf.memory==null)return;
        Arrays.fill(s.used,0.);
        for(int h=0;h<SPANS.length;h++){
            Memory a=leaf.memory[h];a.age(t+skipped,h);
            if(a.sum>0.)s.forecast=true;
            for(int i=0;i<CELL;i++)s.candidate[h*CELL+i]=(1.+a.count[i])/(a.sum+K);
            s.used[h]=alpha[h]*a.participation();
            s.mix+=s.used[h];
        }
        if(!s.forecast){s.mix=0.;return;}
        forecasts++;
        s.mix=Math.min(1.,Math.max(0.,s.mix));
        System.arraycopy(p,0,s.base,0,CELL);
        if(s.mix>0.){
            applied++;lastApplied=s.node;
            for(int i=0;i<CELL;i++){
                double v=(1.-s.mix)*s.base[i];
                for(int h=0;h<SPANS.length;h++)v+=s.used[h]*s.candidate[h*CELL+i];
                p[i]=v;
            }
        }
    }
    // The target and its label are never read by this method.
    final double[] transformed=new double[CELL];
    void forecast(Ticket q,ReplayDatasetR27 d,BoardJourneyR24 journey,double[] p,double[] alpha){
        int t=q.issued;
        if(journey==null||journey.history.last!=t||t<3||q.travel==null||q.travel.issued!=t)
            throw new IllegalStateException("R24_TREE_INPUT");
        var h=journey.history;
        int slot=h.slot(d,t-1);
        long a=h.first[slot],b=journey.query,m=0L;
        if(a==0||h.second[slot]!=b)return;
        if(q.tree==null)q.tree=new Stamp();
        var s=q.tree;
        for(int i=0;i<K;i++){
            m|=(long)q.column[d.draws[t-1][i]-1]<<(4*q.row[i]);
            for(int j=0;j<K;j++)transformed[address(q,i,j)]=p[i*K+j];
        }
        geometry(s.x,a,b,m);
        for(int k=0;k<SPANS.length;k++)moments(s.x,8+4*k,h.windows[k],a,b,m);
        issue(s,t,transformed,alpha);
        if(s.mix>0.)for(int i=0;i<K;i++){
            int original=top(p,i*K);
            for(int j=0;j<K;j++)p[i*K+j]=transformed[address(q,i,j)];
            if(original!=top(p,i*K))s.changed=true;
        }
    }
    void reveal(Ticket q,int[] result,int t){
        if(q.tree==null||q.tree.issued!=q.issued||q.masks[0]==0)return;
        for(int i=0;i<K;i++)y[q.row[i]]=q.column[result[i]-1];
        learn(q.tree,y,t);
    }
    void learn(Stamp s,int[] outcome,int t){
        if(s.issued<0||t<=s.issued)throw new IllegalArgumentException("R24_TREE_EARLY");
        if(s.node<0){s.issued=-1;return;}
        var n=nodes.get(s.node);
        if(n.first<0&&n.memory!=null){
            double dot=0.,square=0.;
            if(s.forecast){
                for(int i=0;i<CELL;i++){
                    double dx=0.;
                    for(int h=0;h<SPANS.length;h++)dx+=s.used[h]*(s.candidate[h*CELL+i]-s.base[i]);
                    dot+=dx*((outcome[i/K]==i%K?1.:0.)-s.base[i]);
                    square+=dx*dx;
                }
                graded++;if(s.changed)changed++;
                realized+=(2.*dot-square)/K;
            }
            for(int h=0;h<SPANS.length;h++)n.memory[h].learn(outcome,s,t+skipped,h);
        }
        // Delayed labels can still update their own live leaf. They
        // cannot be borrowed for a newer proposal or an earlier band.
        if(n.first<0&&s.epoch==n.epoch&&s.issued>n.lastFit){
            n.lastFit=s.issued;
            study(n,s,outcome);
        }else stale++;
        settled++;s.issued=-1;
    }
    private void study(Node n,Stamp s,int[] outcome){
        if(n.challenger!=null){
            if(n.serial!=s.trial||s.side<0)return;
            n.challenger.verify(s.side,s.x,outcome);
            if(n.challenger.settled<2*BLOCK)return;
            judged++;
            if(n.challenger.wins()){
                int depth=n.depth+1;
                n.activate(nodes.size());
                nodes.add(new Node(depth,paired));nodes.add(new Node(depth,paired));
                passed++;maximumDepth=Math.max(depth,maximumDepth);
            }else n.restart();
        }else if(n.fit.samples<WARM){
            n.fit.warm(s.x);
            if(n.fit.samples==WARM)n.epoch++;
        }else{
            n.fit.observe(s.x,outcome);
            if(n.fit.samples==WARM+GROW){
                n.challenger=n.fit.propose();
                if(n.challenger==null)n.restart();
                else{
                    n.epoch++;n.serial++;
                    lastFeature=n.challenger.index;nominated++;
                    n.fit=null;
                }
            }
        }
    }
}
