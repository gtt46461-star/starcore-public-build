package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ContrastBasisR24.CELLS;
import static com.ethk3.novaonepro.strategyv2.ContrastBasisR24.N;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Learn the conditional value of the nonlinear part of the same transported
 * parent pair. The unrestricted and linear programs both post before the
 * label. A separate, delayed correction is learned on their common calendar
 * only. Neither a retirement nor the profitability of a selected prefix is
 * input to the model. The deployed score order is a permutation of the
 * unrestricted vector, so a swap cannot silently retrain the score clock.
 */
final class PairedTransportR24 {
    static final String OP="set_paired_transport",ABI="R24_PAIRED_PROJECTION_1";
    static final int H=AssignmentR24.H,WORK=2*InnovationTransportR24.WORK_UNITS+57344;
    static final int SIZE=AssignmentR24.span(H-1)+1;
    static int span(int h){return AssignmentR24.span(h);}
    static int bytes(int end){
        if(end<0||end>10000)throw new IllegalArgumentException("R24_PAIRED_LENGTH");
        return 2*InnovationTransportR24.BYTES+(896<<10)+
                (8*CELLS+5)*Math.min(SIZE,end+1)+192*end;
    }
    static final class Log {
        int proposals,baseOnly,opportunities,helped,harmed,compared,active,switched,prior=-1,distinct,changed,nonlinear,linear;
        double loss,poolLoss,fullLoss,linearLoss;
        final int[] first=new int[N],window=new int[H];
        final boolean[] seen=new boolean[1<<N];
        Map<String,Object> summary(){
            var v=new LinkedHashMap<String,Object>();
            v.put("abi",ABI);v.put("matched",compared);v.put("learned",active);
            v.put("baseOnly",baseOnly);v.put("proposed",proposals);v.put("actionable",opportunities);
            v.put("exchangeGains",helped);v.put("exchangeLosses",harmed);
            v.put("switched",switched);v.put("structures",distinct);
            v.put("reordered",changed);v.put("lead",first);v.put("windows",window);
            v.put("fullOnlyHit",nonlinear);v.put("linearOnlyHit",linear);
            v.put("logLoss",loss);v.put("poolLoss",poolLoss);v.put("fullLoss",fullLoss);v.put("linearLoss",linearLoss);
            return v;
        }
    }
    static final class Ticket {
        int at=-1,full,linear,published,left,right,eligible,leading;
        int suggestion,lane;
        final int[] benefits=new int[H],costs=new int[H];
        final ContrastBasisR24.Design basis=new ContrastBasisR24.Design();
        final double[] issued=new double[K],predictions=new double[H*K],shares=new double[H];
        final int[] axes=new int[H],term=new int[H];
    }
    static final class Windows {
        final int[] stamp;
        final double[] history;
        final RankExchangeR24 exchanges;
        final ContrastBasisR24[] fit=new ContrastBasisR24[H];
        Windows(int end){
            stamp=new int[Math.min(SIZE,end+1)];
            history=new double[stamp.length*CELLS];exchanges=new RankExchangeR24(stamp.length);
            Arrays.setAll(fit,h->new ContrastBasisR24());
            clear();
        }
        void clear(){
            Arrays.fill(stamp,-1);exchanges.clear();
            for(var v:fit)v.clear();
        }
        void advance(int t){
            for(int h=0;h<H;h++){
                int out=t-span(h)-1;
                if(out<0)continue;
                int row=out%stamp.length;
                if(stamp[row]==out){
                    fit[h].move(history,row*CELLS,-1);exchanges.expire(h,row);
                }
            }
        }
        void observe(Ticket f,int t,int y){
            int age=t-f.at,slot=f.at%stamp.length;
            if(f.at<0||age<1||age>WAIT||y<0||y>=K||stamp[slot]==f.at)
                throw new IllegalStateException("R24_PAIRED_SAMPLE");
            stamp[slot]=f.at;
            exchanges.settle(slot,age,f.lane,f.full,f.suggestion,y);
            f.basis.record(history,slot*CELLS,y);
            for(int h=0;h<H;h++)if(age<=span(h)){
                fit[h].move(history,slot*CELLS,1);
                if(fit[h].samples>span(h))throw new IllegalStateException("R24_PAIRED_WINDOW");
            }
        }
    }
    private final Windows windows;
    private final Cut mode;
    private final Audit audit;
    private final Log log;
    private final ContrastBasisR24.Projection projection=new ContrastBasisR24.Projection();
    private final Ticket[] tickets=new Ticket[WAIT];
    private final int[] queue=new int[WAIT],path=new int[K],inverse=new int[K];
    private final OrbitSpectrumR24.Frame transport=new OrbitSpectrumR24.Frame();
    private final double[] full,linear,temp=new double[K],weight=new double[H];
    private int pending,settled,scored;
    private PairedTransportR24(int end,Cut mode,Audit audit){
        this.audit=audit;this.mode=mode;
        log=audit==null?null:(audit.paired=new Log());
        windows=new Windows(end);full=new double[end*K];linear=new double[end*K];
        Arrays.fill(full,Double.NaN);Arrays.fill(linear,Double.NaN);reset();
    }
    private void reset(){
        windows.clear();pending=settled=scored=0;
        Arrays.fill(weight,1./H);
        if(log!=null)log.prior=-1;
    }
    private static double loss(double[] p,int at,int y){return -StrictMath.log(Math.max(1.e-12,p[at+y]));}
    private double cost(double[] p,int at,int y){
        if(mode!=Cut.OTHER_LOSS)return loss(p,at,y);
        double v=1.-2.*p[at+y];
        for(int i=0;i<K;i++)v+=p[at+i]*p[at+i];
        return v;
    }
    private void release(OrbitSpectrumR24.Clock c,int[][] labels,int target){
        int remain=0;
        for(int j=0;j<pending;j++){
            int at=queue[j],age=c.t-at;
            Ticket f=tickets[at%WAIT];
            if(age<1||age>WAIT||f.at!=at)throw new IllegalStateException("R24_PAIRED_CLOCK");
            if(c.visible(at)){
                if(mode!=Cut.FROZEN)learn(f,c.t,labels[at],target);
            }else if(age<WAIT)queue[remain++]=at;
            else if(audit!=null)audit.expired++;
        }
        pending=remain;
    }
    private void learn(Ticket f,int now,int[] draw,int target){
        int mask=0;
        for(int k:draw)if(k>=1&&k<=K)mask|=1<<(k-1);
        if(draw.length!=K||mask!=(1<<K)-1)throw new IllegalStateException("R24_PAIRED_LABEL");
        int y=draw[target]-1,bit=1<<y;
        windows.observe(f,now,y);settled++;
        LearningStepsR24.observed(now);
        if(audit!=null){audit.learned++;if(now-f.at>1)audit.late++;}
        if(f.eligible==0)return;
        double baseline=cost(f.issued,0,y),total=0.;
        for(int h=0;h<H;h++){
            if((f.eligible&(1<<h))!=0){
                double gain=baseline-cost(f.predictions,h*K,y);
                weight[h]*=StrictMath.exp(gain/StrictMath.sqrt(now-f.at));
            }
            total+=weight[h];
        }
        double share=1./(1.+StrictMath.sqrt(++scored));
        for(int h=0;h<H;h++)weight[h]=share/H+(1.-share)*weight[h]/total;
        if(log==null||f.published==0)return;
        log.compared++;
        log.loss+=loss(f.issued,0,y);log.poolLoss+=loss(f.basis.p,0,y);
        log.fullLoss+=loss(full,f.at*K,y);log.linearLoss+=loss(linear,f.at*K,y);
        if((bit&f.full&~f.linear)!=0)log.nonlinear++;
        if((bit&f.linear&~f.full)!=0)log.linear++;
        if((bit&f.published&~f.full)!=0)log.helped++;
        if((bit&f.full&~f.published)!=0)log.harmed++;
        boolean won=(f.published&bit)!=0;
        if(won)audit.wins++;else audit.losses++;
        if(won&&((f.left|f.right)&bit)==0)audit.added++;
        if(!won&&(f.left&f.right&bit)!=0)audit.lost++;
        audit.logLoss+=loss(f.issued,0,y);audit.actionLoss+=loss(f.issued,0,y);
        double mass=0.;
        for(int j=0;j<K;j++)if(((f.published&(1<<j))!=0)==won)mass+=f.issued[j];
        audit.excess+=StrictMath.log(mass/(won?.3:.7));
    }
    private boolean allowed(int h,int age){
        int width=span(h),n=windows.fit[h].samples;
        if(mode==Cut.SHORT_ONLY&&width>100||mode==Cut.LONG_ONLY&&width<1000)return false;
        return age>=width&&n>=10&&2*n>=width;
    }
    private boolean issue(Node node,OrbitSpectrumR24.Clock c,ScoreInputR31 a,ScoreInputR31 b,double[] out){
        int t=c.t,at=t*K;
        if(mode==Cut.LINEAR||mode==Cut.QUADRATIC){
            // Compare both originals on their own calendars, including
            // rows on which only one could break a third-place tie.
            double[] raw=mode==Cut.LINEAR?linear:full;
            if(!Double.isFinite(raw[at]))return false;
            System.arraycopy(raw,at,out,at,K);return true;
        }
        if(!Double.isFinite(full[at])||mode==Cut.FROZEN)return false;
        if(!Double.isFinite(linear[at]))return original(node,t,a,b,out);
        int word=address(node,3);
        if(!transport.read(c,address(node,2),word))return false;
        transport.apply(word,path);
        Ticket f=tickets[t%WAIT];
        if(f==null)tickets[t%WAIT]=f=new Ticket();
        f.at=t;f.eligible=f.published=f.suggestion=0;f.leading=f.lane=-1;
        Arrays.fill(f.benefits,0);Arrays.fill(f.costs,0);
        if(!ReplayEvaluatorR27.logitsR24(node.kids[0],a,t,temp))return false;
        f.left=mode==Cut.NO_LEFT?0:top(temp);
        if(!ReplayEvaluatorR27.logitsR24(node.kids[1],b,t,temp))return false;
        f.right=mode==Cut.NO_RIGHT?0:top(temp);
        System.arraycopy(full,at,temp,0,K);f.full=top(temp);
        System.arraycopy(linear,at,temp,0,K);f.linear=top(temp);
        if(f.full==0||f.linear==0)throw new IllegalStateException("R24_PAIRED_AMBIGUOUS_TOP");
        f.basis.freeze(full,linear,at,f.full,f.linear,c.d.draws[c.source],mode==Cut.NO_ORBIT?null:path,inverse);
        queue[pending++]=t;
        Arrays.fill(f.shares,0.);Arrays.fill(f.issued,0.);
        double total=0.;
        for(int h=0;h<H;h++)if(allowed(h,t-c.first)){
            if(f.leading<0||weight[h]>weight[f.leading])f.leading=h;
            f.eligible|=1<<h;total+=weight[h];
        }
        if(f.eligible==0)return original(node,t,a,b,out);
        boolean changed=false;
        for(int h=0;h<H;h++)if((f.eligible&1<<h)!=0){
            if(mode==Cut.CLASS_ONLY){
                System.arraycopy(f.basis.p,0,f.predictions,h*K,K);f.axes[h]=0;f.term[h]=-1;
            }else{
                projection.fit(windows.fit[h]);
                f.axes[h]=projection.mask;f.term[h]=projection.first;
                projection.predict(f.basis,f.predictions,h*K);
                if(projection.mask!=0){
                    changed=true;
                    if(log!=null&&!log.seen[projection.mask]){
                        log.seen[projection.mask]=true;log.distinct++;
                    }
                }
            }
            f.shares[h]=weight[h]/total;
            for(int k=0;k<K;k++)f.issued[k]+=f.shares[h]*f.predictions[h*K+k];
        }
        if(!changed)System.arraycopy(f.basis.p,0,f.issued,0,K);
        if(mode==Cut.CLASS_ONLY)f.published=top(f.issued);
        else{
            int mask=top(f.issued);
            f.lane=RankExchangeR24.lane(f.full,f.linear,mask,top(f.basis.p));
            boolean apply=false;
            if(f.lane>=0&&RankExchangeR24.exchange(full,at,f.issued,temp,f.full,mask)){
                f.suggestion=mask;
                for(int h=0;h<H;h++){
                    f.benefits[h]=windows.exchanges.benefit[h][f.lane];
                    f.costs[h]=windows.exchanges.cost[h][f.lane];
                }
                apply=RankExchangeR24.admit(f.shares,f.benefits,f.costs);
                if(log!=null)log.proposals++;
            }else f.lane=-1;
            if(apply)System.arraycopy(temp,0,f.issued,0,K);
            else System.arraycopy(full,at,f.issued,0,K);
            f.published=apply?mask:f.full;
        }
        if(f.published!=0){
            System.arraycopy(f.issued,0,out,at,K);
            if(audit!=null){
                audit.issued++;log.window[f.leading]++;
                if(log.prior>=0&&log.prior!=f.leading)log.switched++;
                log.prior=f.leading;
                if(changed)log.active++;
                if(f.term[f.leading]>=0)log.first[f.term[f.leading]]++;
                if(f.published!=f.full)log.changed++;
                log.opportunities++;
                if(f.published!=f.left&&f.published!=f.right)audit.changed++;else audit.stable++;
                if(span(f.leading)<=100)audit.shortLead++;
            }
        }
        return true;
    }
    // Before the first supported comparison and during isolated gaps the
    // original ranker stays available. No invented paired training receipt.
    private boolean original(Node n,int t,ScoreInputR31 a,ScoreInputR31 b,double[] out){
        if(mode==Cut.CLASS_ONLY)return false;
        int at=t*K;
        System.arraycopy(full,at,out,at,K);
        if(audit!=null){
            System.arraycopy(full,at,temp,0,K);int actual=top(temp);
            int left=mode!=Cut.NO_LEFT&&ReplayEvaluatorR27.logitsR24(n.kids[0],a,t,temp)?top(temp):0;
            int right=mode!=Cut.NO_RIGHT&&ReplayEvaluatorR27.logitsR24(n.kids[1],b,t,temp)?top(temp):0;
            if(actual!=left&&actual!=right)audit.changed++;else audit.stable++;
            log.baseOnly++;audit.issued++;
        }
        return true;
    }
    private ForecastWindowR24.Frame decision(OrbitSpectrumR24.Clock clock){
        var f=tickets[clock.t%WAIT];
        if(f==null||f.at!=clock.t||f.published==0)return null;
        List<Object> fits=new ArrayList<>();
        for(int h=0;h<H;h++)if(f.shares[h]>0)
            fits.add(Arrays.asList(span(h),windows.fit[h].samples,f.axes[h],f.term[h]+1,f.shares[h],f.benefits[h],f.costs[h]));
        return new ForecastWindowR24.Frame(clock,fits,span(f.leading),settled,scored,f.lane,f.published!=f.full);
    }
    static final class Cursor implements ReplayCursor {
        private final Node node;
        private final InnovationTransportR24.Cursor unrestricted,restricted;
        private final PairedTransportR24 model;
        private final int target,capacity;
        private OrbitSpectrumR24.Clock clock;
        Cursor(Node n,ReplayDatasetR27 d,int tp,int end,Cut mode,Audit audit){
            bytes(end);
            node=n;target=tp-1;capacity=end;clock=new OrbitSpectrumR24.Clock(d);
            Cut withheld=mode==Cut.NO_LEFT||mode==Cut.NO_RIGHT||mode==Cut.NO_ORBIT?mode:Cut.FULL;
            model=new PairedTransportR24(end,mode,audit);
            unrestricted=new InnovationTransportR24.Cursor(n,d,tp,end,withheld,null,true);
            restricted=InnovationTransportR24.Cursor.restricted(n,d,tp,end,withheld);
        }
        @Override public void resume(ReplayDatasetR27 next,int done){
            if(next.size()!=capacity)throw new IllegalArgumentException("R24_PAIRED_SCOPE");
            clock=clock.continuePath(next,done);
            unrestricted.resume(next,done);restricted.resume(next,done);
        }
        @Override public void step(int t,int[][] labels,ScoreInputR31 left,ScoreInputR31 right,double[] out){
            if(t>=capacity)throw new IllegalArgumentException("R24_PAIRED_LENGTH");
            if(clock.advance(t)){
                model.reset();if(model.audit!=null)model.audit.resets++;
            }
            if(model.mode==Cut.FROZEN)return;
            model.windows.advance(t);
            model.release(clock,labels,target);
            unrestricted.step(t,labels,left,right,model.full);
            restricted.step(t,labels,left,right,model.linear);
            if(!model.issue(node,clock,left,right,out)&&model.audit!=null)model.audit.missing++;
        }
        @Override public ForecastWindowR24.Frame decision(){return model.decision(clock);}
    }
    static void run(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 a,ScoreInputR31 b,int[][] labels,int end,
                    double[] out,Cut mode,Audit audit,ForecastWindowR24.Capture capture){
        Cursor replay=new Cursor(n,d,tp,end,mode,audit);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            replay.step(t,labels,a,b,out);
        }
        if(capture!=null&&end>0)capture.receive(replay.decision());
    }
}
