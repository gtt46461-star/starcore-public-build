package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Conditional decision losses and causal innovation transfer on S_10. A row is one receipt, regardless
 * of the number of triples or exchanges. All contrasts and comparison
 * weights are functions of the pre-draw state, never of the revealed label.
 */
final class ActionSetR24 {
    static final String COVER="set_cover",EXCHANGE="set_exchange",INNOVATION=InnovationTransportR24.OP,
            PAIRED=PairedTransportR24.OP,RELATION=RelationalKernelR24.OP,ASSIGN=AssignmentR24.OP,RESPONSE=ResponseFieldR24.OP,PARTITION=ContrastPartitionR24.OP,ABI="R24_ACTION_SET_2";
    static final int K=10,D=8,P=8+36+120,WAIT=128,WORK=24576,BYTES=384*1024;
    static boolean kind(String op){return COVER.equals(op)||EXCHANGE.equals(op)||transported(op)||PARTITION.equals(op)||ASSIGN.equals(op)||RELATION.equals(op)||PAIRED.equals(op);}
    static boolean transported(String op){return INNOVATION.equals(op)||RESPONSE.equals(op);}
    static int units(String op){return PAIRED.equals(op)?PairedTransportR24.WORK:RELATION.equals(op)?RelationalKernelR24.WORK:ASSIGN.equals(op)?AssignmentR24.WORK:transported(op)?InnovationTransportR24.WORK_UNITS+(RESPONSE.equals(op)?ResponseFieldR24.WORK:0):PARTITION.equals(op)?ContrastPartitionR24.WORK_UNITS:WORK;}
    static int bytes(String op){return bytes(op,10000);}
    static int bytes(String op,int end){return PAIRED.equals(op)?PairedTransportR24.bytes(end):RELATION.equals(op)?RelationalKernelR24.BYTES:ASSIGN.equals(op)?AssignmentR24.BYTES:transported(op)?InnovationTransportR24.BYTES+(RESPONSE.equals(op)?ResponseFieldR24.extra(end):0):PARTITION.equals(op)?ContrastPartitionR24.BYTES:BYTES;}
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(Node k:n.kids)if(present(k))return true;
        return false;
    }
    // A path is two unsigned address fields (16 and 15 bits), not
    // a fitted coefficient. Use exact binary fractions in AST literals,
    // preserving the generic constant limit and all bits on round trip.
    static int address(Node n,int j){
        if(n==null||j<2||j>3||n.kids.length!=4)return -1;
        double v=n.kids[j].param;
        double x=v*(j==2?65536:32768);
        return v>0&&v<1&&x==(int)x?(int)x:-1;
    }
    static int path(Node n){return OrbitFitR24.key(address(n,2),address(n,3));}
    static String validate(Node n){
        if(!kind(n.op)||n.ints.length!=0||n.kids.length!=4||n.param!=0)return "TYPE:ACTION_SIGNATURE";
        for(int j=0;j<2;j++){
            Node k=n.kids[j];
            if("c".equals(k.op)||present(k)||k.modelPositions!=0||BranchUpdateR24.present(k)
                    ||RankResponseR24.diagnostic(k))return "TYPE:ACTION_PARENT";
        }
        if(!diverse(n.kids[0],n.kids[1]))return "TYPE:ACTION_DUPLICATE";
        if(n.kids[0].toString().compareTo(n.kids[1].toString())>=0)return "TYPE:ACTION_ORDER";
        for(int j=2;j<4;j++){
            Node k=n.kids[j];
            if(!"c".equals(k.op)||k.kids.length!=0||k.ints.length!=0||address(n,j)<1)return "TYPE:ACTION_PATH";
        }
        return OrbitSpectrumR24.valid(OrbitSpectrumR24.TRANSPORT,address(n,2),
                address(n,3))?null:"RANGE:ACTION_PATH";
    }
    static boolean diverse(Node a,Node b){
        return FormulaMechanismR24.hasRelation(a)&&FormulaMechanismR24.hasRelation(b)
                &&!FormulaMechanismR24.describe(a,true).equals(FormulaMechanismR24.describe(b,true));
    }
    static Node compose(String kind,Node left,Node right,int path){
        if(path<=0)throw new IllegalArgumentException("RANGE:ACTION_PATH");
        Node n=op(kind,left,right,constant((path>>>15)/65536.),constant((path&32767)/32768.));
        String invalid=validate(n);
        if(invalid!=null)throw new IllegalArgumentException(invalid);
        return n;
    }
    enum Cut {FULL,NO_LEFT,NO_RIGHT,NO_ORBIT,LINEAR,QUADRATIC,CLASS_ONLY,OTHER_LOSS,LONG_ONLY,SHORT_ONLY,FROZEN}
    interface ReplayCursor {
        void resume(ReplayDatasetR27 next,int done);
        void step(int t,int[][] labels,ScoreInputR31 left,ScoreInputR31 right,double[] out);
        ForecastWindowR24.Frame decision();
    }
    static final class Audit {
        RelationalKernelR24.Log kernel;
        PairedTransportR24.Log paired;
        AssignmentR24.Log assignment;
        ResponseFieldR24.Log response;
        int issued,learned,late,expired,resets,missing,changed,stable,wins,losses,added,lost,shortLead;
        double logLoss,actionLoss,excess;
        int renewals,stale,oriented,reversals,linked,positions;
        int comparedLink,changedLink,savedLink,lostLink;
        int treeLearned,treeBulk,treeGrown,treePruned,treeDepth,treePredicted;
        int treeCompared,treeChanged,treeSaved,treeLost;
        int treeOffers,treeRanked,treeAdded,treeDropped,treeReversed;
        int partGrown,partPruned,partJoint,partNested,partRebuild,partStale,partPaired,partTied,partResolved;
        final int[] partWinners=new int[4],partOverlap=new int[4],partCommonHits=new int[4];
        int treeAddsSettled,treeAddsHit,treeDropsSettled,treeDropsHit;
    }
    private static final int[] TRIPLES=new int[120];
    static {
        int h=0;
        for(int s=0;s<1024;s++)if(Integer.bitCount(s)==3)TRIPLES[h++]=s;
        if(h!=TRIPLES.length)throw new AssertionError();
    }
    // Equal scores share any remaining places. No digit name enters the fit.
    // The deterministic issue-time tie break is used only for auditing output.
    static int ranks(double[] z,double[] x,int at){
        int strict=0;
        for(int i=0;i<K;i++){
            int above=0,same=0;
            for(int j=0;j<K;j++)if(z[j]>z[i])above++;else if(z[j]==z[i])same++;
            x[i*D+at]=(K-2*above-same)/(double)(K-1);
            double seat=Math.min(1,Math.max(0,(3.-above)/same));
            x[i*D+at+1]=seat-.3;
            if(seat==1)strict|=1<<i;
        }
        return Integer.bitCount(strict)==3?strict:0;
    }
    static void transport(double[] x,int[] source,int[] permutation,int[] inverse){
        OrbitSpectrumR24.invert(permutation,inverse);
        for(int j=0;j<K;j++){
            int u=(source[j]-1)*D;
            int v=(source[permutation[j]]-1)*D,w=(source[inverse[j]]-1)*D;
            for(int r=0;r<4;r+=2){
                x[u+4+r]=.5*(x[v+r]+x[w+r])-x[u+r];
                x[u+5+r]=.5*(x[v+r]-x[w+r]);
            }
        }
    }
    // All independent symmetric tensor coordinates, not a list of preset
    // interactions. Degree normalization keeps each block on its own scale.
    static void expand(double[] x,double[] out,int order){
        for(int d=0;d<K;d++){
            int u=d*D,h=d*P;
            for(int i=0;i<D;i++)out[h++]=x[u+i]/Math.sqrt(D);
            if(order>=2)for(int i=0;i<D;i++)for(int j=i;j<D;j++)out[h++]=x[u+i]*x[u+j]/6.;
            if(order>=3)for(int i=0;i<D;i++)for(int j=i;j<D;j++)for(int k=j;k<D;k++)
                out[h++]=x[u+i]*x[u+j]*x[u+k]/Math.sqrt(120.);
            Arrays.fill(out,h,(d+1)*P,0.);
        }
    }
    static int top(double[] p){
        int m=0;
        for(int i=0;i<K;i++){
            int above=0,same=0;
            for(int j=0;j<K;j++)if(p[j]>p[i])above++;else if(p[j]==p[i])same++;
            if(above<3&&above+same>3)return 0;
            if(above<3)m|=1<<i;
        }
        return m;
    }
    private static double weight(int s,int pivot){
        if(pivot==0)return 1./120;
        int common=Integer.bitCount(s&pivot);
        return common==3?.5:common==2?.5/21:0.;
    }
    private static double priority(int y,int j,int pivot){
        return pivot!=0&&((pivot>>>y^pivot>>>j)&1)!=0?1.:0.;
    }
    // Return the weighted loss, and the gradient of its negative with
    // respect to *logits*. Fixed masks a,b,c belong to the saved ticket.
    static double objective(boolean swap,boolean multi,double[] p,double[] reference,int a,int b,int c,int y,double[] g){
        Arrays.fill(g,0);
        if(multi){
            for(int i=0;i<K;i++)g[i]=(i==y?1:0)-p[i];
            return -Math.log(p[y]);
        }
        double loss=0;
        if(swap){
            // Pairwise conditional likelihood on the selected/excluded cut.
            // A fixed denominator is important: the opportunity must have
            // exactly the same weight whichever endpoint subsequently wins.
            for(int j=0;j<K;j++)if(j!=y){
                double edge=priority(y,j,c),f=priority(y,j,a),r=priority(y,j,b);
                double near=edge/(1+Math.abs(Math.log(reference[y]/reference[j])));
                double w=(1+f+r+Math.abs(f-r)+edge+near)/45.;
                double v=w*p[j]/(p[y]+p[j]);
                g[y]+=v;g[j]-=v;
                loss+=w*Math.log1p(p[j]/p[y]);
            }
        }else{
            double center=0;
            for(int s:TRIPLES){
                int i=Integer.numberOfTrailingZeros(s),t=s&(s-1);
                int j=Integer.numberOfTrailingZeros(t),k=Integer.numberOfTrailingZeros(t&(t-1));
                double q=p[i]+p[j]+p[k];
                double w=.25*(1./120+weight(s,a)+weight(s,b)+weight(s,c));
                boolean hit=(s&(1<<y))!=0;
                double v=hit?w/q:-w/(1-q);
                g[i]+=v;g[j]+=v;g[k]+=v;
                center+=q*v;
                loss-=w*(hit?Math.log(q):Math.log1p(-q));
            }
            for(int i=0;i<K;i++)g[i]=p[i]*(g[i]-center);
        }
        return loss;
    }
    private static final class Ticket {
        int row,a,b,issued;
        final double[] x=new double[K*D],published=new double[K];
        final double[][] link=new double[2][K];
        final double[][] expert={new double[K],new double[K]};
    }
    private static final class Fit {
        final double[] w=new double[P],square=new double[P];
        void reset(){Arrays.fill(w,0.);Arrays.fill(square,0.);}
        void predict(double[] phi,double[] p,double[] jacobian){
            // A smooth bounded link prevents a single surprise from
            // saturating the next probability vector.
            double sum=0;
            for(int i=0;i<K;i++){
                double z=0;
                for(int j=0;j<P;j++)z+=phi[i*P+j]*w[j];
                double u=Math.tanh(z/5);
                jacobian[i]=1-u*u;
                p[i]=Math.exp(5*u);
                sum+=p[i];
            }
            for(int i=0;i<K;i++)p[i]/=sum;
        }
        void update(double[] phi,double[] gradient,double decay,double remaining){
            for(int j=0;j<P;j++){
                double g=0;
                for(int i=0;i<K;i++)g+=gradient[i]*phi[i*P+j];
                g*=remaining;
                square[j]=decay*decay*square[j]+g*g;
                w[j]=decay*w[j]+g/Math.sqrt(1+square[j]);
            }
        }
    }
    private final Fit[] fit={new Fit(),new Fit()};
    private final double[] phi=new double[K*P],gradient=new double[K],z=new double[K],mix=new double[3];
    private final Ticket[] slots=new Ticket[WAIT];
    private final int[] pending=new int[WAIT],permutation=new int[K],inverse=new int[K],order=new int[K];
    private final OrbitSpectrumR24.Frame frame=new OrbitSpectrumR24.Frame();
    private final Cut mode;
    private final boolean swap;
    private final Audit audit;
    private final int degree;
    private int size,learned;
    private ActionSetR24(String kind,Cut cut,Audit evidence){
        mode=cut;swap=EXCHANGE.equals(kind)^(cut==Cut.OTHER_LOSS);
        degree=cut==Cut.LINEAR?1:cut==Cut.QUADRATIC?2:3;
        audit=evidence;
        for(int i=0;i<WAIT;i++)slots[i]=new Ticket();
        reset();
    }
    private void reset(){
        size=0;learned=0;
        for(Fit f:fit)f.reset();
        Arrays.fill(mix,1./3);
    }
    private int issued(double[] p){
        ReplayEvaluatorR27.top3(p,order);
        return 1<<order[0]|1<<order[1]|1<<order[2];
    }
    private static double mass(double[] p,int mask){
        double q=0;
        for(int i=0;i<K;i++)if((mask&(1<<i))!=0)q+=p[i];
        return q;
    }
    private void receive(Ticket f,int y,int now){
        if(y<0||y>=K)throw new IllegalArgumentException("R24_ACTION_LABEL");
        if(mode==Cut.FROZEN)return;
        expand(f.x,phi,degree);
        int lag=now-1-f.row;
        double horizon=Math.sqrt(1.+learned),total=0;
        for(int h=0;h<fit.length;h++){
            double[] p=f.expert[h];
            int pivot=top(p);
            double loss=objective(swap,mode==Cut.CLASS_ONLY,p,p,f.a,f.b,pivot,y,gradient);
            double decay=h==0?1.:Math.exp(-1./horizon);
            // The gradient is evaluated at its own receipt, even for a
            // delayed label. No feature or boundary is regenerated here.
            for(int i=0;i<K;i++)gradient[i]*=f.link[h][i];
            fit[h].update(phi,gradient,decay,h==0?1.:Math.exp(-lag/horizon));
            // Predict a proper distribution on all ten outcomes by
            // partitioning at the predeclared K3. Under a tie there is
            // no comparison. The null expert always assigns 1/10.
            double q=mass(p,pivot);
            double ratio=pivot==0?1:(pivot&(1<<y))!=0?q/.3:(1-q)/.7;
            mix[h]*=ratio;total+=mix[h];
            if(audit!=null)audit.actionLoss+=.5*loss;
        }
        total+=mix[2];
        double share=1./(2+(++learned));
        for(int h=0;h<mix.length;h++)mix[h]=(1-share)*mix[h]/total+share/mix.length;
        LearningStepsR24.observed(now);
        if(audit!=null){
            audit.learned++;if(lag!=0)audit.late++;
            boolean win=(f.issued&(1<<y))!=0;
            if(f.issued!=0){
                if(win)audit.wins++;else audit.losses++;
                audit.logLoss-=Math.log(f.published[y]);
                double q=mass(f.published,f.issued);
                audit.excess+=Math.log(win?q/.3:(1-q)/.7);
                if(f.a!=0&&f.b!=0){
                    if(win&&((f.a|f.b)&(1<<y))==0)audit.added++;
                    if(!win&&((f.a&f.b)&(1<<y))!=0)audit.lost++;
                }
            }
        }
    }
    private void settle(OrbitSpectrumR24.Clock clock,int[][] labels,int position){
        int keep=0;
        for(int i=0;i<size;i++){
            int row=pending[i];
            Ticket f=slots[row%WAIT];
            if(f.row!=row||row>=clock.t||clock.t-row>WAIT)throw new IllegalStateException("R24_ACTION_TICKET");
            if(clock.visible(row)){
                if(mode!=Cut.FROZEN)receive(f,labels[row][position]-1,clock.t);
            }
            else if(clock.t-row<WAIT)pending[keep++]=row;
            else if(audit!=null)audit.expired++;
        }
        size=keep;
    }
    private boolean issue(Node n,OrbitSpectrumR24.Clock c,ScoreInputR31 left,ScoreInputR31 right,double[] out){
        int t=c.t,path=address(n,3);
        if(!frame.read(c,address(n,2),path))return false;
        Ticket f=slots[t%WAIT];
        Arrays.fill(f.x,0);
        if(!ReplayEvaluatorR27.logitsR24(n.kids[0],left,t,z))return false;
        f.a=mode==Cut.NO_LEFT?0:ranks(z,f.x,0);
        if(!ReplayEvaluatorR27.logitsR24(n.kids[1],right,t,z))return false;
        f.b=mode==Cut.NO_RIGHT?0:ranks(z,f.x,2);
        if(mode!=Cut.NO_ORBIT){
            frame.apply(path,permutation);
            transport(f.x,c.d.draws[c.source],permutation,inverse);
        }
        expand(f.x,phi,degree);
        for(int h=0;h<fit.length;h++)fit[h].predict(phi,f.expert[h],f.link[h]);
        for(int i=0;i<K;i++){
            double a=f.expert[0][i],b=f.expert[1][i];
            f.published[i]=mode==Cut.LONG_ONLY?a:mode==Cut.SHORT_ONLY?b:mix[0]*a+mix[1]*b+.1*mix[2];
        }
        f.row=t;
        pending[size++]=t;
        // Uniform cold start has no decision. Still retain the sealed
        // training example; do not count digits 1,2,3 as a real forecast.
        f.issued=top(f.published)==0?0:issued(f.published);
        if(f.issued!=0){
            System.arraycopy(f.published,0,out,t*K,K);
            if(audit!=null){
                audit.issued++;
                if(f.issued!=f.a&&f.issued!=f.b)audit.changed++;else audit.stable++;
                if(mix[1]>mix[0]&&mix[1]>mix[2])audit.shortLead++;
            }
        }
        return true;
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 a,ScoreInputR31 b,int[][] labels,int end,
                     double[] out,Cut cut,Audit audit){
        fill(n,d,tp,a,b,labels,end,out,cut,audit,null);
    }
    private static void fill(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 a,ScoreInputR31 b,int[][] labels,int end,
                     double[] out,Cut cut,Audit audit,ForecastWindowR24.Capture capture){
        String error=validate(n);
        if(error!=null)throw new IllegalArgumentException(error);
        if(end<0||end>d.size()||!pos(tp)||out.length<K*end)throw new IllegalArgumentException("R24_ACTION_SCOPE");
        Arrays.fill(out,Double.NaN);
        if(PAIRED.equals(n.op)){
            PairedTransportR24.run(n,d,tp,a,b,labels,end,out,cut,audit,capture);
            return;
        }
        if(RELATION.equals(n.op)){
            RelationalKernelR24.run(n,d,tp,a,b,labels,end,out,cut,audit,capture);
            return;
        }
        if(ASSIGN.equals(n.op)){
            AssignmentR24.run(n,d,tp,a,b,labels,end,out,cut,audit,capture);
            return;
        }
        if(PARTITION.equals(n.op)){
            ContrastPartitionR24.run(n,d,tp,a,b,labels,end,out,cut,audit);
            return;
        }
        if(transported(n.op)){
            InnovationTransportR24.run(n,d,tp,a,b,labels,end,out,cut,audit,true,capture);
            return;
        }
        ActionSetR24 m=new ActionSetR24(n.op,cut,audit);
        OrbitSpectrumR24.Clock clock=new OrbitSpectrumR24.Clock(d);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            if(clock.advance(t)){m.reset();if(audit!=null)audit.resets++;}
            m.settle(clock,labels,tp-1);
            if(!m.issue(n,clock,a,b,out)&&audit!=null)audit.missing++;
        }
    }
    static ForecastWindowR24.Frame evaluate(Node n,FeatureCacheR27 f,int tp,ScoreInputR31 a,ScoreInputR31 b,int[][] labels,int end,
                         double[] out,boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(n.op,kind,bytes(n.op,end)+(transported(n.op)?12L*end:0L),()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            var capture=critical&&!freeze&&(RESPONSE.equals(n.op)||ASSIGN.equals(n.op)||RELATION.equals(n.op)||PAIRED.equals(n.op))?new ForecastWindowR24.Capture():null;
            fill(n,f.data,tp,a,b,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null,capture);
            return capture==null?null:capture.frame;
        }
    }
}
