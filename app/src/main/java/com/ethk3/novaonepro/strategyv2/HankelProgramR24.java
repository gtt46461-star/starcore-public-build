package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelModeR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.WAIT;

/** Online cascade of conditional moment operators. All slots are
 * reusable. The depth cap bounds resident work, not lifetime births.
 * No external decisions, labels, or formal grades are produced here. */
final class HankelProgramR24 {
    enum Cut {FULL,FIRST_ORDER,NO_LEFT,NO_RIGHT,LINEAR,RAW_LINEAR,NO_LINEAR,ONE_LEVEL,
        NO_ASSIGNMENT,OTHER,RECENT,NO_PRUNE,NO_REUSE,NO_REFIT,ON_TIME,FROZEN,POOLED,NO_RANGE,NO_RENEWAL,NO_LONG,NO_RETRACT,NO_BOUNDARY,NO_SUBSET,NO_CHANGE,NO_CONDITIONAL,NO_SITE,NO_MINOR,NO_EXTENSION}
    static final class Layer {
        final Mode mode;
        final int identity,after,limit;
        final double price;
        double alignment,energy,evidence,targetGain,forward,backward,changes=Double.NEGATIVE_INFINITY;
        int paired,exposures;
        double opposite=Double.NEGATIVE_INFINITY;
        boolean reversal,refit,compared;
        Layer(Mode m,int after,int number,int limit,int search){
            mode=m;identity=number;this.after=after;this.limit=limit;
            price=StrictMath.log(2.*(search+1.));
        }
        double scale(){return Math.max(0.,alignment)/(1.+energy);}
        private static double suffix(double priorStat,int n,double step){
            double prior=-StrictMath.log((double)n*(n+1.));
            double high=Math.max(prior,priorStat);
            return high+StrictMath.log1p(StrictMath.exp(Math.min(prior,priorStat)-high))+step;
        }
        void update(HankelIssueR24 issue,int k,double u,double v){
            if(issue.time<after||issue.id[k]!=identity)
                throw new IllegalStateException("R24_HANKEL_ANCESTRY");
            update(issue.x[TERMS+k],u-issue.enteredU[k],v-issue.enteredV[k]);
        }
        void update(double z,double u,double v){
            energy+=z*z;
            double direction=z*(u*mode.first+v*mode.second);
            alignment+=direction;
            // An upstream branch can turn against its residual even
            // when the fitted nonnegative scale has fallen to zero.
            opposite=suffix(opposite,++exposures,StrictMath.log1p(-.5*squash(direction)));
        }
        double compare(HankelIssueR24.Law old,HankelIssueR24.Law fresh,double u,double v,int actual){
            double delta=fresh.log(u,v)-old.log(u,v);
            targetGain+=StrictMath.log(fresh.p[actual]/old.p[actual]);
            paired++;evidence+=delta;
            // One permutation gives ONE bounded contrast. A single gross
            // log error can neither promote a term nor erase an earned
            // relationship. Retain the exact paired loss above as well.
            double vote=.5*StrictMath.tanh(delta*.5);
            forward+=StrictMath.log1p(vote);
            double reverse=StrictMath.log1p(-vote);
            backward+=reverse;
            // Mixture over every possible first adverse issue. The
            // prior mass 1/(i(i+1)) sums to one over an unbounded run.
            changes=suffix(changes,paired,reverse);
            if(!Double.isFinite(targetGain+evidence))throw new IllegalStateException("R24_HANKEL_DENSITY");
            return delta;
        }
        boolean reject(){return backward>price||changes>price;}
        boolean ready(){return paired>=2&&forward>price&&evidence>price&&targetGain>0.;}
        void accept(){
            evidence=targetGain=forward=backward=0.;
            opposite=changes=Double.NEGATIVE_INFINITY;paired=exposures=0;
        }
        Layer challenge(int now,int number,int search){
            Mode m=new Mode(mode.n,mode.oriented);
            System.arraycopy(mode.a,0,m.a,0,m.n);System.arraycopy(mode.b,0,m.b,0,m.n);
            m.first=-mode.first;m.second=-mode.second;m.mean=mode.mean;
            var fresh=new Layer(m,now,number,limit,search);
            fresh.reversal=true;return fresh;
        }
    }
    final HankelRegressionR24 base=new HankelRegressionR24();
    final HankelModeR24 learner;
    final HankelTraceR24 tape;
    final HankelWindowsR24 windows;
    final HankelBoundaryR24 boundary;
    final HankelIssueR24.Solver solver;
    final Layer[] stack=new Layer[DEPTH];
    private final HankelIssueR24[] queue=new HankelIssueR24[WAIT];
    private final int[] slots=new int[WAIT];
    private final double[] last=new double[DIM],gain=new double[2];
    private final int target;
    private final Cut cut;
    private int count,epoch,lastAt=-2,searches;
    Layer trial,extended;
    private boolean extendedHead;
    private int turn,horizon;
    int unresolved,parked,allocated,additional,continued,adverse,exhausted,invalidated,longest;
    int activeTrials(){return (trial==null?0:1)+(extended==null?0:1);}
    boolean inspect,conditional;
    final HankelConditionalR24 head;
    private int lastRecorded=-1;
    java.util.List<Object> exposed=java.util.Collections.emptyList();
    int inputs,unavailable,issued,emitted,settled,judged,expired,delayed,cleared,overdue;
    int segments,started,rows,paid,pruned,offered,rejected,abandoned,depth,maxDepth;
    int attempts,empty,stale,capacity,terms,paired,edits,won,lost,renewed,levels;
    int rejectedReversals,unresolvedReversals,localExpired;
    int inversions,recovered,dependent,rebuilt,redrawn,refitRows;
    double total,focused,added,restrictedGain,selectedGain;
    HankelProgramR24(boolean directed,int position,int end,Cut cut){
        this.cut=cut;target=position-1;
        boundary=new HankelBoundaryR24(target,cut);
        head=new HankelConditionalR24(target,cut);
        learner=new HankelModeR24(directed^(cut==Cut.OTHER));
        windows=new HankelWindowsR24(learner.alternating,cut);
        tape=new HankelTraceR24(end);solver=new HankelIssueR24.Solver(position,cut==Cut.NO_ASSIGNMENT);
        for(int i=0;i<WAIT;i++)queue[i]=new HankelIssueR24();
    }
    private void restart(){
        epoch++;learner.begin(TERMS+depth-(refit()?1:0));
    }
    private boolean refit(){
        return cut!=Cut.NO_REFIT&&depth>0&&stack[depth-1].reversal&&!stack[depth-1].compared;
    }
    private void clear(){
        conditional=false;
        leave();turn=0;
        segments++;cleared+=count;lastAt=-2;searches=0;
        for(int j=0;j<count;j++)queue[slots[j]].time=-1;
        count=0;pruned+=depth;
        if(trial!=null)abandoned++;
        trial=null;depth=0;Arrays.fill(stack,null);base.clear();windows.reset();boundary.clear();restart();
    }
    private void compare(HankelIssueR24 f,double u,double v,int actual){
        if(!f.emitted)return;
        judged++;
        double original=0.;
        if(f.conditional){
            original=HankelConditionalR24.original(f).log(u,v);
            u=head.direct[actual];v=head.other[actual];
        }
        if(cut!=Cut.NO_ASSIGNMENT)total+=original+f.full.log(u,v)+HankelIssueR24.LOG_BASE;
        focused+=StrictMath.log(N*f.full.p[actual]);
        if(f.depth==0)return;
        added+=f.full.log(u,v)-f.prior.log(u,v);
        restrictedGain+=StrictMath.log(f.full.p[actual]/f.prior.p[actual]);
        if(!f.prior.active())return;
        paired++;
        if(f.full.k3!=f.prior.k3){
            edits++;int y=f.full.hit(actual)-f.prior.hit(actual);
            if(y>0)won++;if(y<0)lost++;
        }
    }
    // One unresolved empty-stack proposal can continue on disjoint
    // future tickets. The horizon follows a dyadic calendar fixed at
    // retirement. No ranking by a partial win rate, reset of prices,
    // second trial credit or second challenger solve on a ticket.
    private void leave(){
        if(extended!=null){abandoned++;invalidated++;extended=null;}
    }
    private void postpone(){
        if(cut==Cut.NO_EXTENSION||depth!=0||extended!=null||trial.reversal||trial.refit){
            if(trial.reversal)unresolvedReversals++;
            if(conditional)localExpired++;
            unresolved++;return;
        }
        extended=trial;extendedHead=conditional;
        int level=Integer.numberOfTrailingZeros(++turn);
        horizon=(int)Math.min(CAP,((long)trial.limit)<<(level+1));
        longest=Math.max(longest,horizon);
        parked++;
    }
    private void accept(Layer branch,boolean extra){
        if(extra){
            // The outcome identifies the older branch by its original
            // ticket. A later, unproven trial cannot become its child.
            conditional=extendedHead;extended=null;continued++;
            if(trial!=null)abandoned++;
        }else leave();
        if(conditional)head.selected++;
        selectedGain+=branch.evidence;
        if(branch.reversal)recovered++;
        if(branch.refit){
            redrawn++;pruned++;stack[--depth]=null;
        }
        branch.accept();
        stack[depth++]=branch;paid++;maxDepth=Math.max(maxDepth,depth);
        trial=null;restart();
    }
    private void test(HankelIssueR24 f,double u,double v,int actual){
        boolean extra=f.pending<0;
        var branch=extra?extended:trial;
        if(branch==null||Math.abs(f.pending)!=branch.identity||f.time<branch.after
                ||extra&&(depth!=0||extendedHead&&!f.conditional))
            throw new IllegalStateException("R24_HANKEL_PENDING");
        boolean local=extra?extendedHead:conditional;
        started++;if(local)head.exams++;
        if(extra)additional++;
        branch.update(f.challenge,u-f.initialU,v-f.initialV);
        var prior=f.conditional&&!local?HankelConditionalR24.original(f):f.full;
        branch.compare(prior,f.next,u,v,actual);
        if(!branch.reject()&&branch.ready()){
            accept(branch,extra);return;
        }
        if(!branch.reject()&&branch.paired<(extra?horizon:branch.limit))return;
        if(branch.reject()){
            if(branch.reversal)rejectedReversals++;
            if(local)head.declined++;
            rejected++;
            if(extra)adverse++;
        }else if(extra){
            if(local)localExpired++;
            unresolved++;exhausted++;
        }else postpone();
        if(extra){extended=null;return;}
        if(depth==0&&cut!=Cut.NO_CONDITIONAL){
            conditional=!conditional;head.switches++;
        }
        trial=null;restart();
    }
    private void study(HankelIssueR24 f,int now,double u,double v){
        if(!f.adjacent&&learner.alternating||f.mask==0){empty++;return;}
        boolean alternate=refit();
        var origin=alternate?f.prior:f.conditional&&!conditional?HankelConditionalR24.original(f):f.full;
        learner.observe(f.x,f.previous,u-origin.expectedU,v-origin.expectedV);rows++;
        if(alternate)refitRows++;
        if(learner.observed()<TERMS+depth-(alternate?1:0))return;
        int exposure=learner.observed();attempts++;searches++;
        Mode m=learner.propose();
        if(alternate)stack[depth-1].compared=true;
        if(m!=null){
            if(conditional)head.proposals++;
            trial=new Layer(m,now,++offered,exposure,searches);
            if(alternate){trial.refit=true;rebuilt++;}
        }
        restart();
    }
    private void settle(HankelIssueR24 f,int[] label,int now){
        if(f.time<0||now<=f.time||now-f.time>WAIT)throw new IllegalStateException("R24_HANKEL_SETTLE");
        AllocationLossR24.checkPermutation(label);
        int actual=label[target]-1;
        double u=matched(f.a,label),v=matched(f.b,label);
        if(now>f.time+1)delayed++;
        if(f.conditional){head.prepare(f);head.observe(f,actual);}
        settled++;compare(f,u,v,actual);
        tape.record(f.time,u,v,f.hasU,f.hasV);
        boundary.settle(f,actual);
        windows.settle(f,now,u,v,actual);
        if(cut!=Cut.NO_LINEAR)base.learn(f.x,f.linear,u,v);
        // The observable point can still inform later raw histories.
        // It cannot train a new layer in an old expression's slot.
        // Only the issue's unique prospective experiment may receive
        // evaluation credit. The foreground can use the realized outcome
        // for fitting, never to judge a term trained on the same ticket.
        if(f.pending<0&&extended!=null&&f.pending==-extended.identity){
            test(f,extendedHead?head.direct[actual]:u,extendedHead?head.other[actual]:v,actual);
            if(depth>0){f.time=-1;return;}
        }
        if(f.epoch!=epoch){stale++;f.time=-1;return;}
        if(f.conditional!=conditional&&!(f.pending<0&&f.conditional&&!conditional&&depth==0&&trial==null))
            throw new IllegalStateException("R24_HEAD_EPOCH");
        if(conditional){u=head.direct[actual];v=head.other[actual];}
        for(int k=0;k<depth;k++){
            var layer=stack[k];
            layer.update(f,k,u,v);
            boolean top=k==depth-1;
            if(top)layer.compare(f.prior,f.full,u,v,actual);
            if(cut!=Cut.NO_PRUNE&&(top&&layer.reject()||layer.opposite>layer.price)){
                if(trial!=null)abandoned++;
                pruned+=depth-k;dependent+=depth-k-1;
                Arrays.fill(stack,k,depth,null);
                depth=k;renewed++;restart();
                // A reversal reuses geometry, not a score, a fitted
                // coefficient or an identity. It is explicitly counted
                // as a variant and must earn its place on new receipts.
                trial=null;
                if(cut!=Cut.NO_REUSE){
                    if(conditional)head.proposals++;
                    inversions++;
                    trial=layer.challenge(now,++offered,++searches);
                }
                f.time=-1;return;
            }
        }
        if(trial!=null)test(f,u,v,actual);
        else if(!refit()&&(cut==Cut.LINEAR||cut==Cut.RAW_LINEAR||depth==DEPTH||cut==Cut.ONE_LEVEL&&depth==1))capacity++;
        else study(f,now,u,v);
        f.time=-1;
    }
    void receive(OrbitSpectrumR24.Clock clock,int[][] labels,boolean reset){
        int now=clock.t;
        tape.advance(now,reset);
        if(reset||now==0)clear();
        int left=0;
        for(int j=0;j<count;j++){
            int slot=slots[j];var f=queue[slot];
            if(clock.visible(f.time))settle(f,labels[f.time],now);
            else if(cut==Cut.ON_TIME){f.time=-1;overdue++;}
            else if(now-f.time>=WAIT){f.time=-1;expired++;}
            else slots[left++]=slot;
        }
        count=left;
    }
    private static double enter(HankelIssueR24 f,Layer layer,int k,double u,double v){
        double value=layer.mode.value(f.x,f.previous);
        f.id[k]=layer.identity;f.x[TERMS+k]=value;
        f.enteredU[k]=u;f.enteredV[k]=v;
        return layer.scale()*value;
    }
    void issue(int at,double[] one,double[] two,double[] out,int offset){
        if(at!=tape.now||at<=lastAt||count>=WAIT)throw new IllegalStateException("R24_HANKEL_ISSUE");
        int slot=at%WAIT;var f=queue[slot];inputs++;
        if(f.time!=-1)throw new IllegalStateException("R24_HANKEL_FULL");
        if(!f.prepare(one,two,cut!=Cut.NO_LEFT,cut!=Cut.NO_RIGHT)){unavailable++;return;}
        slots[count++]=slot;issued++;f.time=at;f.depth=depth;f.epoch=epoch;
        f.mask=tape.read(f.x);
        if(cut==Cut.RECENT){
            Arrays.fill(f.x,2*WIDTH,TERMS,0.);f.mask&=3;
        }
        if(cut==Cut.FIRST_ORDER){
            for(int i=0;i<TERMS;i+=WIDTH)Arrays.fill(f.x,i+2,i+WIDTH,0.);
        }
        f.adjacent=lastAt==at-1;
        if(f.adjacent)System.arraycopy(last,0,f.previous,0,DIM);else Arrays.fill(f.previous,0.);
        levels|=f.mask;
        double u=0.,v=0.;
        if(cut!=Cut.NO_LINEAR){
            base.read(f.x,f.linear);
            if(cut==Cut.RAW_LINEAR){u=f.linear[0];v=f.linear[1];}
            else if(cut==Cut.POOLED){u=base.weight()*f.linear[0];v=base.weight()*f.linear[1];}
            else{
                base.transfer(f.linear,gain);
                u=gain[0];v=gain[1];
            }
        }
        windows.issue(f,solver,u,v);
        var prior=f.window.used>0?f.window.applied:f.window.initial;
        u+=f.window.u;v+=f.window.v;
        // Extend only on the learning worker's fitting dates. An
        // unresolved proposal cannot take away that worker's labels.
        boolean extra=extended!=null&&trial==null;
        double rawU=u,rawV=v;
        Layer pending=extra?extended:trial;
        if(extra)allocated++;
        f.conditional=conditional||extra&&extendedHead;
        if(f.conditional){
            if(f.window.active==0)solver.evaluate(f,f.window.initial,u,v);
            if(head.prepare(f)==2)head.rankTwo++;
            head.inputs++;
            u=v=0.;
        }
        for(int k=0;k<depth;k++){
            if(f.conditional)head.evaluate(f,f.prior,u,v);
            else if(k==depth-1){
                if(k==0&&f.window.active>0)f.prior.copy(prior);
                else solver.evaluate(f,f.prior,u,v);
            }
            var layer=stack[k];
            double size=f.conditional?enter(f,layer,k,f.prior.expectedU,f.prior.expectedV):enter(f,layer,k,u,v);
            u+=size*layer.mode.first;v+=size*layer.mode.second;
        }
        if(f.conditional)head.evaluate(f,f.full,u,v);
        else if(depth==0&&f.window.active>0)f.full.copy(prior);
        else solver.evaluate(f,f.full,u,v);
        f.pending=pending==null?0:extra?-pending.identity:pending.identity;
        if(pending!=null){
            f.challenge=pending.mode.value(f.x,f.previous);
            double size=f.challenge*pending.scale();
            if(extra?extendedHead:conditional){
                var source=pending.refit?f.prior:f.full;
                f.initialU=source.expectedU;f.initialV=source.expectedV;
                head.evaluate(f,f.next,source.u+size*pending.mode.first,source.v+size*pending.mode.second);
            }else{
                f.initialU=pending.refit?f.enteredU[depth-1]:extra?rawU:u;
                f.initialV=pending.refit?f.enteredV[depth-1]:extra?rawV:v;
                solver.evaluate(f,f.next,f.initialU+size*pending.mode.first,f.initialV+size*pending.mode.second);
            }
        }
        System.arraycopy(f.x,0,last,0,TERMS+depth);
        Arrays.fill(last,TERMS+depth,DIM,0.);
        lastAt=at;
        f.emitted=f.full.active();
        double[] selection=boundary.issue(f,head);
        if(f.emitted){
            emitted++;if(depth>0)terms++;
            if(inspect&&depth>0&&stack[depth-1].identity!=lastRecorded){
                lastRecorded=stack[depth-1].identity;
                exposed=HankelBookR24.describe(this);
            }
            System.arraycopy(selection,0,out,offset,N);
        }
    }
    int waiting(){return count;}
    void verify(){
        windows.check();boundary.check();
        if(inputs!=issued+unavailable||issued!=settled+expired+cleared+overdue+count||judged>emitted
                ||emitted>issued||delayed>settled||paid!=pruned+depth
                ||offered!=paid+rejected+abandoned+unresolved+activeTrials()||offered>attempts+inversions
                ||rejectedReversals>rejected||recovered+rejectedReversals+unresolvedReversals>inversions||unresolvedReversals>unresolved||localExpired>unresolved||head.selected+head.declined+localExpired>head.proposals||boundary.exposed>emitted
                ||recovered>inversions||inversions>renewed||pruned<renewed+dependent+redrawn||redrawn>rebuilt||refitRows>rows
                ||rows+started+capacity+empty+stale+renewed!=settled+additional-continued||started>settled||won+lost>edits||edits>paired
                ||parked!=continued+adverse+exhausted+invalidated+(extended==null?0:1)
                ||extended!=null&&(depth!=0||extended==trial)||parked>attempts||continued>paid
                ||adverse>rejected||invalidated>abandoned||exhausted>unresolved||allocated>issued
                ||additional>Math.min(started,allocated)||continued+adverse+exhausted>additional
                ||head.switches>rejected+unresolved+parked||head.inputs>issued||head.rankTwo>head.inputs||head.answered>head.inputs
                ||head.proposals>offered||head.exams>started||head.selected>paid||head.declined>rejected
                ||head.applied>terms||head.up+head.down>head.applied
                ||paired>terms||terms>emitted||depth<0||depth>DEPTH||count<0||count>WAIT)
            throw new IllegalStateException("R24_HANKEL_COUNTS");
    }
}
