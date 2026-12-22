package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Causal transfer of prediction errors across ten positions. One outcome is
 * a permutation, one update. The rows of the signal matrix are positions,
 * the columns are rank, membership and transported contrasts of two distinct
 * frozen programs. The centered matrix has zero column sums, even when the
 * target forecast is far from uniform. No specific digit is a parameter.
 *
 * The transition map is trained online, including its oriented quadratic
 * and cubic terms. The evidence for a restart is computed on the probability
 * stored at issuance. It cannot rewrite a forecast made during the delay.
 */
final class InnovationTransportR24 {
    static final String OP="set_innovation",ABI="R24_INNOVATION_TRANSPORT_3";
    static final int R=K*D,EDGES=K*(K-1)/2,LINE=1+R,AREA=LINE+EDGES,STATE=AREA+R;
    static final int BYTES=880*1024,BASE_WORK=28672,TREE_WORK=6656,WORK_UNITS=BASE_WORK+TREE_WORK;
    static boolean usesTree(Cut mode){
        return mode!=Cut.FROZEN&&mode!=Cut.CLASS_ONLY&&mode!=Cut.NO_ORBIT
                &&mode!=Cut.LINEAR&&mode!=Cut.QUADRATIC&&mode!=Cut.LONG_ONLY;
    }
    private TransportTreeR24 tree;
    private ResponseFieldR24 response;
    private TransportDecisionR24 intervention;
    private final double[] forecast=new double[K],priorTilt=new double[K];
    private final Cut mode;
    private final Audit audit;
    // The restricted linear arm may independently withhold a parent or
    // orbit. Its approximation order must not change with the ablation.
    private Cut withheld=Cut.FULL;
    private final OrbitSpectrumR24.Frame frame=new OrbitSpectrumR24.Frame();
    private final int[] permutation=new int[K],inverse=new int[K],pending=new int[WAIT];
    private final double[] logits=new double[K],center=new double[D],expected=new double[D];
    private final double[] last=new double[R],previous=new double[R],scratch=new double[R];
    private final Bank permanent=new Bank(),renewal=new Bank();
    private final DirectedChangeR24 edge=new DirectedChangeR24();
    private final Receipt[] tickets=new Receipt[WAIT];
    private int size,latest=-1,second=-1,epoch;
    private double duel;

    static final class Receipt {
        int index,mask,a,b,epoch;
        boolean recent,hasPrevious,partial;
        int dominant=-1,links,beforeTilt,beforeTree;
        final double[] shift=new double[K];
        double offset;
        final double[] x=new double[R],state=new double[STATE],slow=new double[K],fast=new double[K];
        boolean edited;
        final double[] output=new double[K];
        final TransportDecisionR24.Plan edits=new TransportDecisionR24.Plan();
        double[] baseline(){return recent?fast:slow;}
        double[] issued(){return edited?output:baseline();}
    }
    InnovationTransportR24(Cut cut,Audit audit){
        this.mode=cut;this.audit=audit;
        for(int j=0;j<tickets.length;j++)tickets[j]=new Receipt();
    }

    // If the target row has forecast q, the exchangeable completion for
    // any other row is (1-q[d])/9. Both margins of the completed matrix
    // are one. E_i = (Y_i - P_i) X, with Y the observed permutation.
    static void innovation(double[] x,double[] q,int[] draw,int target,double[] out,
                           double[] mu,double[] e){
        Arrays.fill(mu,0.);
        Arrays.fill(e,0.);
        for(int d=0;d<K;d++)for(int a=0;a<D;a++){
            double v=x[d*D+a];
            mu[a]+=v;e[a]+=v*q[d];
        }
        int mask=0;
        for(int i=0;i<K;i++){
            int y=draw[i]-1;
            if(y<0||y>=K||(mask&(1<<y))!=0)throw new IllegalArgumentException("R24_INNOVATION_ASSIGNMENT");
            mask|=1<<y;
            for(int a=0;a<D;a++){
                double value=i==target?e[a]:(mu[a]-e[a])/(K-1);
                out[i*D+a]=x[y*D+a]-value;
            }
        }
    }
    static void scale(double[] v,int lo,int hi,double power){
        double sum=0;
        for(int j=lo;j<hi;j++)sum+=v[j]*v[j];
        double k=power/StrictMath.sqrt(1.+sum);
        for(int j=lo;j<hi;j++)v[j]*=k;
    }
    // U,V are the most recent and second most recent available issued
    // errors, by issue index. Their wedge W = UV' - VU' changes sign
    // if chronology is reversed. WU shuttles that signal back into the
    // slot x contrast basis. Neither term can be inferred from marginals.
    static void coordinates(double[] u,double[] v,int age,int distance,Cut mode,double[] out){
        Arrays.fill(out,0.);
        out[0]=1.;
        if(age<1||mode==Cut.CLASS_ONLY)return;
        System.arraycopy(u,0,out,1,R);
        scale(out,1,LINE,StrictMath.sqrt(K/(double)age));
        if(distance<1||mode==Cut.LINEAR)return;
        int k=LINE;
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            double w=0.;
            int p=i*D,r=j*D;
            for(int a=0;a<D;a++)w+=u[p+a]*v[r+a]-v[p+a]*u[r+a];
            out[k++]=w;
            if(mode!=Cut.QUADRATIC)for(int a=0;a<D;a++){
                out[AREA+p+a]+=w*u[r+a];out[AREA+r+a]-=w*u[p+a];
            }
        }
        double power=StrictMath.sqrt(K/(age*(double)distance));
        scale(out,LINE,AREA,power);scale(out,AREA,STATE,power);
    }
    // Never let an older, late settlement take the latest slot. It still
    // teaches the training bank using its own ticket. Last two means by
    // issuance order among known settlements, never by callback order.
    void remember(int index,double[] value){
        if(index<0||index==latest||index==second)throw new IllegalArgumentException("R24_INNOVATION_ORDER");
        if(index>latest){
            second=latest;System.arraycopy(last,0,previous,0,R);
            latest=index;System.arraycopy(value,0,last,0,R);
        }else if(index>second){
            second=index;System.arraycopy(value,0,previous,0,R);
        }
    }
    void context(int t,double[] out){
        if(t<=latest)throw new IllegalStateException("R24_INNOVATION_FUTURE");
        coordinates(last,previous,latest<0?0:t-latest,second<0?0:latest-second,mode,out);
    }

    // Conditional categorical log-likelihood of the issued forecast.
    // Solve the local damped Fisher system on the eight axes. Inverting
    // a single diagonal would count the highly correlated parent ranks,
    // K3 seats and their transports as independent directions.
    static final class Bank {
        final double[] map=new double[STATE*D];
        private final double[] axes=new double[D],mean=new double[D],step=new double[D],matrix=new double[D*D];
        int learned;
        double regret;
        void reset(){Arrays.fill(map,0.);learned=0;regret=0.;}
        int predict(double[] x,double[] state,double[] p,double[] shift,double[] untreated){
            Arrays.fill(axes,0.);
            for(int j=0;j<STATE;j++)if(state[j]!=0.){
                for(int a=0;a<D;a++)axes[a]+=map[j*D+a]*state[j];
            }
            double max=Double.NEGATIVE_INFINITY;
            for(int i=0;i<K;i++){
                double z=0.;
                for(int a=0;a<D;a++)z+=x[i*D+a]*axes[a];
                if(untreated!=null)untreated[i]=z;
                p[i]=z;
            }
            int baseline=shift==null?0:top(p);
            for(int i=0;i<K;i++){
                if(shift!=null)p[i]+=shift[i];
                max=Math.max(max,p[i]);
            }
            double sum=0.;
            for(int i=0;i<K;i++)sum+=p[i]=StrictMath.exp(Math.max(-36.,p[i]-max));
            for(int i=0;i<K;i++)p[i]/=sum;
            return baseline;
        }
        // Lower-triangular Cholesky factors overwrite the lower triangle.
        static void solve(double[] m,double[] g){
            for(int i=0;i<D;i++){
                for(int j=0;j<=i;j++){
                    double v=m[i*D+j];
                    for(int k=0;k<j;k++)v-=m[i*D+k]*m[j*D+k];
                    if(j<i)m[i*D+j]=v/m[j*D+j];
                    else{
                        if(!(v>0.))throw new IllegalStateException("R24_INNOVATION_METRIC");
                        m[i*D+i]=StrictMath.sqrt(v);
                    }
                }
                double b=g[i];
                for(int k=0;k<i;k++)b-=m[i*D+k]*g[k];
                g[i]=b/m[i*D+i];
            }
            for(int i=D-1;i>=0;i--){
                double b=g[i];
                for(int k=i+1;k<D;k++)b-=m[k*D+i]*g[k];
                g[i]=b/m[i*D+i];
            }
        }
        void gradient(double[] x,double[] p,int y,boolean brier,double[] g){
            Arrays.fill(mean,0.);Arrays.fill(matrix,0.);Arrays.fill(g,0.);
            for(int i=0;i<K;i++)for(int j=0;j<D;j++)mean[j]+=p[i]*x[i*D+j];
            for(int i=0;i<K;i++){
                double target=(i==y?1.:0.)-p[i];
                if(brier)target*=p[i];
                for(int a=0;a<D;a++){
                    double u=x[i*D+a]-mean[a];g[a]+=target*u;
                    for(int b=0;b<=a;b++)matrix[a*D+b]+=p[i]*u*(x[i*D+b]-mean[b]);
                }
            }
            for(int a=0;a<D;a++)matrix[a*D+a]+=1.;
            solve(matrix,g);
        }
        boolean accept(Receipt f,int y,int delay,boolean quick,boolean brier){
            double[] p=quick?f.fast:f.slow;
            double loss=-StrictMath.log(p[y]);
            double horizon=StrictMath.sqrt(1.+learned);
            // Negative log lift against a new uniform segment. The
            // log-length penalty pays for choosing a change point.
            // This is a restart rule only, not a significance claim.
            regret=Math.max(0.,regret+loss-StrictMath.log(K));
            boolean restart=quick&&regret>StrictMath.log(2.+learned);
            if(restart){
                reset();
                return true;
            }
            gradient(f.x,p,y,brier,step);
            double norm=0.;
            for(double v:f.state)norm+=v*v;
            double keep=quick?StrictMath.exp(-1./horizon):1.;
            double rate=quick?StrictMath.exp(-delay/horizon)/StrictMath.sqrt(horizon):1./horizon;
            rate/=norm;
            for(int i=0;i<STATE;i++){
                double w=f.state[i]*rate;
                for(int a=0;a<D;a++){
                    int k=i*D+a;
                    map[k]=keep*map[k]+w*step[a];
                }
            }
            learned++;
            return false;
        }
    }

    void reset(){
        permanent.reset();renewal.reset();edge.reset();
        if(tree!=null){tree.reset();intervention.reset();}
        latest=second=-1;size=0;duel=0.;epoch++;
        if(audit!=null)audit.resets++;
    }
    void receive(Receipt f,int[] draw,int target,int t){
        if(t<=f.index||t-f.index>WAIT)throw new IllegalArgumentException("R24_INNOVATION_LAG");
        if(mode==Cut.FROZEN)return;
        double[] q=f.issued();
        innovation(f.x,q,draw,target,scratch,center,expected);
        remember(f.index,scratch);
        if(response!=null)response.receive(f.index,scratch);
        int y=draw[target]-1,delay=t-1-f.index;
        boolean alt=mode==Cut.OTHER_LOSS;
        if(intervention!=null)intervention.receive(f.edits,f.mask,y);
        permanent.accept(f,y,delay,false,alt);
        if(f.epoch==epoch){
            boolean reversed=edge.change(f,y);
            if(reversed||renewal.accept(f,y,delay,true,alt)){
                if(reversed)renewal.reset();
                edge.reset();duel=0.;epoch++;
                if(audit!=null){audit.renewals++;if(reversed)audit.reversals++;}
            }else{
                edge.update(f,y);
                double horizon=StrictMath.sqrt(1.+renewal.learned);
                duel=StrictMath.exp(-1./horizon)*duel+
                        StrictMath.exp(-delay/horizon)*StrictMath.log(f.fast[y]/f.slow[y]);
            }
        }else if(audit!=null)audit.stale++;
        LearningStepsR24.observed(t);
        if(audit!=null){
            audit.learned++;
            if(delay>0)audit.late++;
            audit.actionLoss-=StrictMath.log(q[y]);
            if(f.mask!=0){
                boolean hit=(f.mask&(1<<y))!=0;
                if(hit)audit.wins++;else audit.losses++;
                // Immediate impact on the top three. Both alternatives
                // use the identical pre-issue bank and calendar. No
                // estimate when the untreated third place was a tie.
                if(f.recent&&f.links>0&&f.beforeTilt!=0){
                    audit.comparedLink++;
                    if(f.mask!=f.beforeTilt){
                        audit.changedLink++;
                        boolean was=(f.beforeTilt&(1<<y))!=0;
                        if(hit&&!was)audit.savedLink++;
                        if(!hit&&was)audit.lostLink++;
                    }
                }
                if(f.beforeTree!=0){
                    audit.treeCompared++;
                    if(f.mask!=f.beforeTree){
                        audit.treeChanged++;
                        boolean was=(f.beforeTree&(1<<y))!=0;
                        if(hit&&!was)audit.treeSaved++;
                        if(!hit&&was)audit.treeLost++;
                    }
                }
                audit.logLoss-=StrictMath.log(q[y]);
                double mass=0;
                for(int i=0;i<K;i++)if(((f.mask&(1<<i))!=0)==hit)mass+=q[i];
                audit.excess+=StrictMath.log(mass/(hit?.3:.7));
                if(f.a!=0&&f.b!=0){
                    if(hit&&((f.a|f.b)&(1<<y))==0)audit.added++;
                    if(!hit&&((f.a&f.b)&(1<<y))!=0)audit.lost++;
                }
            }
        }
    }

    private void settle(OrbitSpectrumR24.Clock c,int[][] labels,int target){
        int keep=0;
        for(int j=0;j<size;j++){
            int t=pending[j];Receipt f=tickets[t%WAIT];
            if(t>=c.t||f.index!=t||c.t-t>WAIT)throw new IllegalStateException("R24_INNOVATION_TICKET");
            if(c.visible(t)){
                if(f.partial){
                    // Auxiliary residuals are not full formula outcomes.
                    // Neither bank, the intervention nor the win accounting
                    // may treat them as an issued prediction.
                    innovation(f.x,f.slow,labels[t],target,scratch,center,expected);
                    response.receive(f.index,scratch);
                }else if(mode!=Cut.FROZEN)receive(f,labels[t],target,c.t);
            }else if(c.t-t<WAIT)pending[keep++]=t;
            else if(audit!=null&&!f.partial)audit.expired++;
        }
        size=keep;
    }
    private boolean issue(Node n,OrbitSpectrumR24.Clock c,ScoreInputR31 left,ScoreInputR31 right,double[] out,int target){
        int t=c.t,word=address(n,3);
        boolean partial=!frame.read(c,address(n,2),word);
        if(partial&&(response==null||c.source<0))return false;
        Receipt f=tickets[t%WAIT];f.partial=partial;
        Arrays.fill(f.x,0.);
        if(!ReplayEvaluatorR27.logitsR24(n.kids[0],left,t,logits))return false;
        f.a=mode==Cut.NO_LEFT||withheld==Cut.NO_LEFT?0:ranks(logits,f.x,0);
        if(!ReplayEvaluatorR27.logitsR24(n.kids[1],right,t,logits))return false;
        f.b=mode==Cut.NO_RIGHT||withheld==Cut.NO_RIGHT?0:ranks(logits,f.x,2);
        if(partial){
            // Both parent score streams are ready, but a permutation in
            // the path is not. Freeze the rank/membership projection only.
            // Never publish a top three, action or hit on this route.
            response.issue(f.state,true);
            permanent.predict(f.x,f.state,f.slow,null,null);
            f.index=t;pending[size++]=t;return false;
        }
        if(mode!=Cut.NO_ORBIT&&withheld!=Cut.NO_ORBIT){
            frame.apply(word,permutation);
            transport(f.x,c.d.draws[c.source],permutation,inverse);
        }
        if(response==null){
            context(t,f.state);
            f.hasPrevious=latest>=0&&mode!=Cut.CLASS_ONLY;
        }else f.hasPrevious=response.issue(f.state);
        edge.forecast(f);
        permanent.predict(f.x,f.state,f.slow,null,null);
        boolean routed=tree!=null&&tree.predict(c,target,forecast);
        f.beforeTilt=renewal.predict(f.x,f.state,f.fast,f.shift,priorTilt);
        if(audit!=null&&f.links>0){
            audit.linked++;
            audit.positions|=1<<(f.dominant/(D*D));
        }
        f.recent=mode==Cut.SHORT_ONLY||mode!=Cut.LONG_ONLY&&duel>0.;
        f.index=t;f.epoch=epoch;
        f.edited=intervention!=null&&intervention.route(c.d.ordinals[t],f.baseline(),
                routed?forecast:null,f.output,f.edits);
        f.beforeTree=f.edits.before;
        if(f.edits.order&&f.recent&&f.links>0)f.beforeTilt=intervention.untilted(priorTilt,forecast);
        double[] q=f.issued();
        f.mask=top(q);
        pending[size++]=t;
        if(f.mask==0)return true;
        System.arraycopy(q,0,out,t*K,K);
        if(audit!=null){
            audit.issued++;
            if(f.mask!=f.a&&f.mask!=f.b)audit.changed++;else audit.stable++;
            if(f.recent)audit.shortLead++;
            if(second>=0&&mode!=Cut.CLASS_ONLY&&mode!=Cut.LINEAR){
                for(int j=LINE;j<AREA;j++)if(f.state[j]!=0.){audit.oriented++;break;}
            }
        }
        return true;
    }
    // The caller owns the budget, validates the AST and clears the
    // complete output before this point, including the unused tail.
    static void run(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 left,ScoreInputR31 right,
                    int[][] labels,int end,double[] out,Cut mode,Audit audit){
        run(n,d,tp,left,right,labels,end,out,mode,audit,true);
    }
    // An isolated historical comparison may remove only the tree. The
    // live entry point and all existing operators keep their own modes.
    static void run(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 left,ScoreInputR31 right,
                    int[][] labels,int end,double[] out,Cut mode,Audit audit,boolean history){
        run(n,d,tp,left,right,labels,end,out,mode,audit,history,null);
    }
    static void run(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 left,ScoreInputR31 right,
                    int[][] labels,int end,double[] out,Cut mode,Audit audit,boolean history,
                    ForecastWindowR24.Capture capture){
        var replay=new Cursor(n,d,tp,end,mode,audit,history);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            replay.step(t,labels,left,right,out);
        }
        if(capture!=null&&end!=0)capture.receive(replay.decision());
    }
    /** Same transition on the cold route and the optional, one-use
     * prefix. Capacity reserves the new draw and prediction placeholder.
     * No label is read until it is due on the actual scoring clock. */
    static final class Cursor implements ActionSetR24.ReplayCursor {
        private final Node n;
        private final int target,capacity;
        private final InnovationTransportR24 m;
        private OrbitSpectrumR24.Clock clock;
        private boolean issued;
        Cursor(Node node,ReplayDatasetR27 d,int tp,int end,Cut mode,Audit audit,boolean history){
            n=node;target=tp-1;capacity=end;
            clock=new OrbitSpectrumR24.Clock(d);
            m=new InnovationTransportR24(mode,audit);
            if(RESPONSE.equals(n.op)&&mode!=Cut.CLASS_ONLY&&mode!=Cut.FROZEN){
                if(audit!=null)audit.response=new ResponseFieldR24.Log();
                m.response=new ResponseFieldR24(end,mode,audit==null?null:audit.response);
            }
            int pair=address(n,2),word=address(n,3);
            if(history&&usesTree(mode)&&TransportTreeR24.depth(pair,word)<=ObservedBlocksR24.MAX){
                m.tree=new TransportTreeR24(pair,word,end,audit);
                m.intervention=new TransportDecisionR24(audit);
            }
        }
        static Cursor restricted(Node n,ReplayDatasetR27 data,int position,int end,Cut withheld){
            if(withheld!=Cut.NO_LEFT&&withheld!=Cut.NO_RIGHT&&withheld!=Cut.NO_ORBIT&&withheld!=Cut.FULL)
                throw new IllegalArgumentException("R24_LINEAR_CONTROL");
            Cursor c=new Cursor(n,data,position,end,Cut.LINEAR,null,true);
            c.m.withheld=withheld;
            return c;
        }
        @Override public void resume(ReplayDatasetR27 next,int done){
            if(next.size()!=capacity)throw new IllegalArgumentException("R24_TRANSPORT_SCOPE");
            clock=clock.continuePath(next,done);
        }
        @Override public void step(int t,int[][] labels,ScoreInputR31 left,ScoreInputR31 right,double[] out){
            if(t>=capacity)throw new IllegalArgumentException("R24_TRANSPORT_LENGTH");
            boolean reset=clock.advance(t);
            if(reset)m.reset();
            if(m.response!=null)m.response.advance(t,reset);
            m.settle(clock,labels,target);
            if(m.tree!=null)m.tree.advance(clock,labels);
            boolean observed=m.issue(n,clock,left,right,out,target);
            if(!observed&&m.audit!=null)m.audit.missing++;
            // A valid update ticket may still have a third-place tie.
            issued=observed&&Double.isFinite(out[t*K]);
        }
        @Override public ForecastWindowR24.Frame decision(){
            return issued&&m.response!=null?m.response.decision(clock):null;
        }
    }
}
