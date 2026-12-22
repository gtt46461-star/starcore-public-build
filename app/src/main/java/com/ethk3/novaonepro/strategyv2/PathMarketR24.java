package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/**
 * An issue owns one field and one set of forecasts. After disclosure the
 * matching against THAT field fits a bounded linear density over assignments.
 * The zero row/column sums and pointwise bound preserve both marginals.
 * Each horizon also competes on the log score it earned before disclosure.
 */
final class PathMarketR24 {
    static final int H=MARKS.length,WAIT=128,BYTES=1024*1024;
    static final long WORK=24576;
    static final int ROUTED_BYTES=3584*1024;
    static final long ROUTED_WORK=49152;
    static long storage(Node n){return OrthogonalPathR24.contested(n.op)?ROUTED_BYTES+WindowContestR24.EXTRA+WindowAdmissionR24.EXTRA:OrthogonalPathR24.routed(n.op)?ROUTED_BYTES:BYTES;}
    static long cost(Node n){return OrthogonalPathR24.contested(n.op)?ROUTED_WORK+WindowContestR24.WORK+WindowAdmissionR24.WORK:OrthogonalPathR24.routed(n.op)?ROUTED_WORK:WORK;}
    enum Cut {FULL,FROZEN,SHORT,LONG,NO_COMPETITION,ON_TIME,SCALAR,TRANSFER,UNCONDITIONAL,DIRECT,RANK_ONLY}
    static final class Log {
        int trained,delayed,expired,ready,nonzero,switches,unsupported,missing;
        int last=-1;
        ForecastWindowR24.Frame decision;
        final WindowAdmissionR24.Log adoption=new WindowAdmissionR24.Log();
        final WindowContestR24.Log contest=new WindowContestR24.Log();
        final PathTransferR24.Log spatial=new PathTransferR24.Log();
        double relative;
        final int[] lead=new int[H],active=new int[H];
        List<Object> row(){
            var v=new ArrayList<Object>();
            for(int h=0;h<H;h++)v.add(Arrays.asList(MARKS[h],active[h],lead[h]));
            return Arrays.asList(trained,delayed,expired,ready,nonzero,switches,unsupported,missing,relative,v);
        }
    }
    private static final class Ticket {
        final double[] field=new double[CELLS],stamp=new double[H];
        final int[] origin=new int[K];
        final PathTransferR24.Forecast spatial;
        final WindowContestR24.Forecast contest;
        final WindowAdmissionR24.Ticket advice;
        double[] output(){
            return advice==null?spatial.aggregate:advice.use?advice.offer:contest.base;
        }
        Ticket(boolean routed,boolean matched,boolean gated){
            advice=gated?new WindowAdmissionR24.Ticket():null;
            spatial=routed?new PathTransferR24.Forecast():null;
            contest=matched?new WindowContestR24.Forecast():null;
        }
        double mixed,information;
        int row;
    }
    private final int target;
    private final Node op;
    private final PathTransferR24 spatial;
    private final WindowContestR24 contest;
    private final WindowAdmissionR24 admission;
    private final Log audit;
    private final Cut cut;
    private final Frame path=new Frame();
    private final Scratch vectors=new Scratch();
    private final OrthogonalPathR24.Field field=new OrthogonalPathR24.Field();
    private final int[] open=new int[WAIT];
    private final Ticket[] issued=new Ticket[WAIT];
    private final int[] start=new int[H],count=new int[H];
    private final double[] gradient,info;
    private final double[] sum=new double[H],exposure=new double[H],wealth=new double[H];
    private int waiting;
    private PathMarketR24(Node n,int pos,int rows,Cut mode,Log log){
        check(OrthogonalPathR24.legal(n)&&pos>=1&&pos<=K&&rows>=0&&rows<=RemapTensorR24.LIMIT);
        op=n;target=pos-1;cut=mode;audit=log;
        gradient=new double[rows];info=new double[rows];
        spatial=OrthogonalPathR24.routed(op.op)&&mode!=Cut.SCALAR?new PathTransferR24(target,rows,log.spatial):null;
        contest=spatial!=null&&OrthogonalPathR24.contested(op.op)&&mode!=Cut.TRANSFER?
                new WindowContestR24(rows,log.contest,mode!=Cut.UNCONDITIONAL):null;
        admission=contest!=null&&mode!=Cut.DIRECT?new WindowAdmissionR24(rows,n,pos,log.adoption):null;
        for(int i=0;i<WAIT;i++)issued[i]=new Ticket(spatial!=null,contest!=null,admission!=null);
        Arrays.fill(wealth,1./H);
    }
    private void settle(Ticket f,int[] result,int now){
        if(cut==Cut.FROZEN)return;
        int t=f.row;
        check(info[t]==0.);
        double score=0.,loss=0.;
        for(int i=0;i<K;i++){
            double x=f.field[i*K+f.origin[result[i]-1]];
            score+=x;
            if(spatial==null)loss+=StrictMath.log1p(f.mixed*x);
        }
        int observed=f.origin[result[target]-1];
        double focus=f.field[target*K+observed];
        if(spatial!=null){
            spatial.remember(t,f.field,f.origin,result);
            if(contest!=null)contest.remember(t,f.contest,observed,f.spatial.aggregate);
            if(admission!=null)admission.remember(t,f.advice,observed,f.contest.base);
            spatial.account(f.spatial,observed,focus,contest==null?f.spatial.aggregate:f.contest.base);
            if(f.spatial.selected>=0)loss=K*StrictMath.log1p(f.output()[observed]);
        }
        gradient[t]=score;
        info[t]=f.information;
        double weight=0.;
        for(int h=0;h<H;h++){
            if(t>=start[h]){
                if(spatial!=null)spatial.change(t,h,1);
                if(contest!=null)contest.change(t,h,1);
                if(admission!=null)admission.change(t,h,1);
                count[h]++;
                sum[h]+=score;exposure[h]+=info[t];
            }
            double beta=f.stamp[h];
            if(Double.isFinite(beta)){
                // Half weight to the forecast position, half to the full
                // assignment. A held or unready expert earns no hindsight.
                if(spatial==null){
                    double all=0.;
                    for(int i=0;i<K;i++)all+=StrictMath.log1p(beta*f.field[i*K+f.origin[result[i]-1]]);
                    wealth[h]*=StrictMath.exp(.5*(all/K+StrictMath.log1p(beta*focus)));
                }else{
                    // Use the window's own posted distribution at the
                    // actual forecast position. The scalar benchmark is
                    // still replayed on every identical opportunity.
                    wealth[h]*=spatial.settle(f.spatial,h,observed);
                }
            }
            weight+=wealth[h];
        }
        check(Double.isFinite(weight)&&weight>0.);
        // Uniform innovations let a retired horizon return when its
        // forecasts improve. Age is measured by elapsed issue ordinal.
        double share=1./MARKS[2];
        for(int h=0;h<H;h++)wealth[h]=(1.-share)*wealth[h]/weight+share/H;
        audit.trained++;audit.relative+=loss/K;
        if(now>t+1)audit.delayed++;
        LearningStepsR24.observed(now);
    }
    private void slide(ReplayDatasetR27 d,int t){
        for(int h=0;h<H;h++){
            int low=start[h];
            while(low<t&&d.ordinals[t]-d.ordinals[low]>MARKS[h]){
                if((low&255)==0)CooperativeContinuationR26.poll();
                if(info[low]>0.){
                    if(spatial!=null)spatial.change(low,h,-1);
                    if(contest!=null)contest.change(low,h,-1);
                    if(admission!=null)admission.change(low,h,-1);
                    count[h]--;sum[h]-=gradient[low];exposure[h]-=info[low];
                }
                low++;
            }
            if(count[h]==0)sum[h]=exposure[h]=0.;
            start[h]=low;
        }
    }
    private void post(OrbitSpectrumR24.Clock clock,double[] out){
        int t=clock.t;
        if(!path.read(clock,op.ints[0],op.ints[1],vectors)){audit.missing++;return;}
        if(!field.form(op.op,path)){audit.unsupported++;return;}
        var ticket=issued[t%WAIT];
        check(waiting<WAIT);open[waiting++]=t%WAIT;ticket.row=t;
        System.arraycopy(path.prior,0,ticket.origin,0,K);
        System.arraycopy(field.value,0,ticket.field,0,CELLS);
        ticket.information=field.energy/K;
        Arrays.fill(ticket.stamp,Double.NaN);
        if(spatial!=null)ticket.spatial.begin();
        if(contest!=null)ticket.contest.begin();
        if(admission!=null)ticket.advice.begin();
        double sumWeight=0.,prediction=0.,leader=-1.;
        int selected=-1;
        for(int h=0;h<H;h++){
            if(t<MARKS[h]||count[h]*2<MARKS[h]||count[h]<MARKS[0]||
                    cut==Cut.SHORT&&h>1||cut==Cut.LONG&&h<=1)continue;
            // Under P_ij=(1+b F_ij)/K, E[sum_i F_i,Yi]=b*||F||²/K.
            // Shrink noisy estimates toward the neutral assignment.
            double beta=.99*StrictMath.tanh(sum[h]/(4.+exposure[h]));
            double w=cut==Cut.NO_COMPETITION?1.:wealth[h];
            prediction+=w*beta;sumWeight+=w;
            audit.active[h]++;
            ticket.stamp[h]=beta;
            if(spatial!=null)spatial.stage(ticket.spatial,h,beta,ticket.field,exposure[h],w,cut==Cut.NO_COMPETITION);
            if(w>leader){leader=w;selected=h;}
        }
        ticket.mixed=0.;
        if(selected<0){audit.unsupported++;return;}
        if(audit.last>=0&&selected!=audit.last)audit.switches++;
        audit.last=selected;audit.lead[selected]++;audit.ready++;
        ticket.mixed=prediction/sumWeight;
        if(spatial!=null)spatial.finish(ticket.spatial,sumWeight,ticket.mixed,ticket.field);
        if(contest!=null)contest.post(ticket.contest,ticket.spatial,ticket.stamp,t);
        if(admission!=null)admission.post(ticket.advice,ticket.contest.base,ticket.spatial.aggregate,
                clock.d.ordinals[t],t,cut==Cut.RANK_ONLY);
        boolean varied=false;
        for(int j=0;j<K;j++){
            double offset=spatial==null?ticket.mixed*ticket.field[target*K+ticket.origin[j]]:
                    ticket.output()[ticket.origin[j]];
            if(Math.abs(offset)>1.e-10)varied=true;
            out[t*K+j]=(1.+offset)/K;
        }
        if(varied&&cut==Cut.FULL&&t==clock.d.size()-1&&clock.d.causal.placeholder(t))
            audit.decision=new ForecastWindowR24.Frame(clock,count,ticket.stamp,wealth,sumWeight,
                    contest==null?null:audit.contest,admission==null?null:ticket.advice,audit.adoption.age);
        if(varied)audit.nonzero++;
        else Arrays.fill(out,t*K,t*K+K,Double.NaN);
    }
    private void next(OrbitSpectrumR24.Clock clock,boolean reset,int[][] labels,double[] out){
        int t=clock.t,keep=0;
        if(reset){audit.expired+=waiting;waiting=0;}
        slide(clock.d,t);
        if(admission!=null)admission.begin(clock.d,t);
        for(int i=0;i<waiting;i++){
            int slot=open[i];
            var f=issued[slot];check(f.row<t&&t-f.row<=WAIT);
            if(clock.visible(f.row))settle(f,labels[f.row],t);
            else if(t-f.row>=WAIT||cut==Cut.ON_TIME)audit.expired++;
            else open[keep++]=slot;
        }
        waiting=keep;
        post(clock,out);
    }
    /** Speculative state for just one target. Use every pending label,
     * age band and optimizer as-is only after exact prefix validation. */
    static final class Prefix {
        final PathMarketR24 market;
        private OrbitSpectrumR24.Clock clock;
        Prefix(Node node,int pos,ReplayDatasetR27 data){
            market=new PathMarketR24(node,pos,data.size()+2,Cut.FULL,new Log());
            clock=new OrbitSpectrumR24.Clock(data);
        }
        ForecastWindowR24.Frame forecast(){return market.audit.decision;}
        void resume(ReplayDatasetR27 live,int done){clock=clock.continuePath(live,done);}
        void advance(int t,double[] out){
            market.next(clock,clock.advance(t),clock.d.draws,out);
        }
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,Cut cut,Log log){
        check(end<=d.size()&&end<=labels.length&&end*K<=out.length);
        Arrays.fill(out,Double.NaN);
        if(cut==Cut.FROZEN)return;
        var model=new PathMarketR24(n,tp,end,cut,log==null?new Log():log);
        var clock=new OrbitSpectrumR24.Clock(d);
        for(int t=0;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            model.next(clock,clock.advance(t),labels,out);
        }
    }
    static ForecastWindowR24.Frame evaluate(Node n,FeatureCacheR27 f,int tp,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(n.op,kind,storage(n),()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            Log log=new Log();
            fill(n,f.data,tp,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,log);
            return log.decision;
        }
    }
}
