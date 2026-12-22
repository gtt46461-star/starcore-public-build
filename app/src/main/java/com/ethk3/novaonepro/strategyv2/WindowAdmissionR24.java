package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.PathMarketR24.H;
import static com.ethk3.novaonepro.strategyv2.PathTransferR24.LONGEST;

/**
 * Separate when to act from who belongs in the three places. A proposed
 * redistribution is tested as an exchange of the original probability
 * bins. The sorted scores, and therefore the mass calendar, are invariant.
 * When offers change, score BOTH sets even if we kept the original.
 */
final class WindowAdmissionR24 {
    static final int EXTRA=192*1024;
    static final long WORK=4096L;
    static final class Log {
        int proposed,applied,seen,plus,minus,adopted,good,bad,timed,scheduled;
        int last=-1,age=-1;
        final int[] ages=new int[H];
        List<Object> record(){
            return Arrays.asList(proposed,applied,seen,plus,minus,adopted,good,bad,timed,scheduled,ages.clone());
        }
    }
    static final class Ticket {
        final double[] offer=new double[K];
        int prior,alternative;
        boolean paid,use,changed;
        void begin(){paid=use=changed=false;prior=alternative=0;}
    }
    private static final class Band {
        int plus,minus,paidNet;
        double score,logOdds;
        // Sequential Jeffreys binary predictor vs a fair conditional
        // result on changes in hit status only. Reverse exactly the same
        // sufficient statistic when the event ages out. This is internal
        // learning credit, never an independent qualification statistic.
        void add(int event,double lift,int sign){
            if(event==0)return;
            boolean winner=event>0;
            if(sign<0){
                if(winner)plus--;else minus--;
                check(plus>=0&&minus>=0);
            }
            logOdds+=sign*StrictMath.log((2.*(winner?plus:minus)+1.)/(plus+minus+1.));
            score+=sign*lift;
            if(Math.abs(event)==2)paidNet+=sign*(winner?1:-1);
            if(sign>0){if(winner)plus++;else minus++;}
            if(plus+minus==0){logOdds=score=0.;check(paidNet==0);}
        }
        int net(){return plus-minus;}
    }
    final Log audit;
    private final int slots;
    private final byte[] sign;
    private final double[] delta;
    private final double[] p=new double[K],other=new double[K];
    private final int[] order=new int[K];
    private final Band[] bands=new Band[H];
    private final ReplayEvaluatorR27.SelectorStateR31 reference;
    WindowAdmissionR24(int n,PolicyAstR27.Node ast,int position,Log log){
        slots=Math.max(1,Math.min(n,LONGEST));
        sign=new byte[slots];delta=new double[slots];audit=log;
        for(int j=0;j<H;j++)bands[j]=new Band();
        var spec=new PolicySpecR27(ast,position,PolicySpecR27.Rule.SCORE_QUANTILE,0.,
                OpportunityClockR24.RATE,1.,false,0.,0.,null);
        reference=new ReplayEvaluatorR27.SelectorStateR31(spec);
    }
    void begin(ReplayDatasetR27 d,int row){reference.beginRow(d,row);}
    private static int best(int set,double[] v){
        int k=Integer.numberOfTrailingZeros(set);
        for(int j=k+1;j<K;j++)if((set&(1<<j))!=0&&v[j]>v[k])k=j;
        return k;
    }
    // Demand gains in two disjoint age bands, proper score as well as
    // hits. A short losing run of offers cannot be hidden by old evidence.
    // The cost of choosing a memory from H-1 rivals is paid up front.
    private int select(int t,boolean paid){
        double best=StrictMath.log(H-1.);
        int winner=-1;
        for(int h=1;h<H&&MARKS[h]<=t;h++){
            Band recent=bands[h-1],full=bands[h];
            if(recent.net()<=0||full.net()<=recent.net()||
                    recent.score<=0.||full.score<=recent.score||
                    full.paidNet<0||recent.paidNet<0||paid&&full.paidNet==0)continue;
            if(full.logOdds>best){best=full.logOdds;winner=h;}
        }
        return winner;
    }
    void post(Ticket f,double[] old,double[] proposal,long ordinal,int row,boolean unconditional){
        for(int j=0;j<K;j++){
            p[j]=(1.+old[j])/K;
            other[j]=(1.+proposal[j])/K;
        }
        ReplayEvaluatorR27.top3(p,order);
        double mass=p[order[0]]+p[order[1]]+p[order[2]];
        boolean paid=reference.step(ordinal,mass,p);
        propose(f,old,proposal,row,paid,unconditional);
    }
    private void propose(Ticket f,double[] old,double[] proposal,int t,boolean paid,boolean unconditional){
        audit.last=t;audit.age=-1;
        int prior=WindowContestR24.top(p,0),next=WindowContestR24.top(other,0);
        // A flat face of the simplex does not identify a unique exchange.
        if(prior==0||next==0||prior==next)return;
        f.changed=true;f.prior=prior;f.alternative=next;f.paid=paid;
        System.arraycopy(old,0,f.offer,0,K);
        int remove=prior&~next,add=next&~prior;
        while(remove!=0){
            int i=best(remove,old),j=best(add,proposal);
            f.offer[j]=old[i];f.offer[i]=old[j];
            remove^=1<<i;add^=1<<j;
        }
        int age=select(t,paid);
        f.use=unconditional||age>=0;
        audit.proposed++;if(paid)audit.scheduled++;
        if(f.use){
            audit.applied++;
            if(age>=0){audit.ages[age]++;audit.age=age;}
        }
    }
    void remember(int t,Ticket f,int y,double[] base){
        int slot=t%slots;sign[slot]=0;delta[slot]=0.;
        if(!f.changed)return;
        audit.seen++;if(f.use)audit.adopted++;
        int result=((f.alternative>>>y)&1)-((f.prior>>>y)&1);
        if(result==0)return;
        double gain=StrictMath.log1p(f.offer[y])-StrictMath.log1p(base[y]);
        check(gain*result>0.);
        sign[slot]=(byte)(result*(f.paid?2:1));delta[slot]=gain;
        if(result>0){audit.plus++;if(f.use)audit.good++;}
        else{audit.minus++;if(f.use)audit.bad++;}
        if(f.paid)audit.timed++;
    }
    void change(int t,int h,int step){
        int slot=t%slots;
        bands[h].add(sign[slot],delta[slot],step);
    }
}
