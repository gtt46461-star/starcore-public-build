package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.QUANTILE_WINDOW;

/**
 * Isolate three changes: who gets the seats, adding an exposure and
 * dropping one. They have different outcomes, denominators and null laws.
 * The same ordinal and the same prior score history price both schedules.
 * Only the returned distribution moves that history. The application
 * still has exactly one selector, credential path and settlement owner.
 */
final class TransportDecisionR24 {
    /**
     * Jeffreys predictive code against a specified stationary rate.
     * Compare only on disagreements. The opposite tilt (reflection on the
     * log odds scale) detects reversals. This is a training device, not
     * a p-value, a formal qualification test or evidence of future lift.
     */
    static final class Lane {
        final double nullRate;
        int trials,wins,epoch;
        double gain,reversal;
        Lane(double rate){nullRate=rate;}
        void reset(){epoch++;trials=wins=0;gain=reversal=0.;}
        double prediction(){return (wins+.5)/(trials+1.);}
        boolean allowed(){return gain>StrictMath.log(2.*3.)&&prediction()>nullRate;}
        boolean reveal(double forecast,int version,boolean better){
            if(version!=epoch)return false;
            double a=nullRate*nullRate*(1.-forecast),b=(1.-nullRate)*(1.-nullRate)*forecast;
            double opposite=a/(a+b);
            double p=better?forecast:1.-forecast;
            gain+=StrictMath.log(p/(better?nullRate:1.-nullRate));
            reversal=Math.max(0.,reversal+StrictMath.log((better?opposite:1.-opposite)/p));
            trials++;
            if(better)wins++;
            if(reversal>StrictMath.log(2.+trials)){
                reset();
                return true;
            }
            return false;
        }
    }
    static final class Plan {
        int before,candidate,orderVersion,timeVersion,action;
        boolean order,time;
        double orderPrediction,timePrediction;
        void clear(){before=candidate=action=0;order=time=false;}
    }
    private final Lane position=new Lane(.5),add=new Lane(.3),drop=new Lane(.7);
    private final ScoreCalendarR24 calendar=new ScoreCalendarR24();
    private final double[] ring=new double[QUANTILE_WINDOW],proposal=new double[K];
    private final int[] x=new int[K],y=new int[K];
    private int count,head;
    private final Audit audit;
    TransportDecisionR24(Audit a){audit=a;}
    void reset(){
        position.reset();add.reset();drop.reset();
        calendar.clear();count=head=0;
        Arrays.fill(ring,0.);
    }

    private static int order(double[] p,int[] index){
        for(int i=0;i<K;i++){
            int j=i;
            while(j>0&&p[index[j-1]]<p[i]){index[j]=index[j-1];j--;}
            index[j]=i;
        }
        return p[index[2]]==p[index[3]]?0:(1<<index[0])|(1<<index[1])|(1<<index[2]);
    }
    private static double mass(double[] p,int[] index){
        return Math.min(1.,p[index[0]]+p[index[1]]+p[index[2]]);
    }
    private static void tilt(double[] base,double[] shift,double[] out){
        double high=Double.NEGATIVE_INFINITY,total=0.;
        for(int j=0;j<K;j++){
            out[j]=StrictMath.log(base[j])+shift[j];
            high=Math.max(high,out[j]);
        }
        for(int j=0;j<K;j++)total+=out[j]=StrictMath.exp(Math.max(-36.,out[j]-high));
        for(int j=0;j<K;j++)out[j]/=total;
    }
    // If an ordering has equal bins, assigning unequal probabilities to
    // them would leak digit order. Do not break such ties by index.
    static boolean assign(double[] out,double[] rank,int[] a,double[] scores,int[] b){
        for(int j=1;j<K;j++)if(rank[a[j]]==rank[a[j-1]]&&scores[b[j]]!=scores[b[j-1]])return false;
        for(int j=0;j<K;j++)out[a[j]]=scores[b[j]];
        return true;
    }

    private void advance(long ordinal,double mass){
        calendar.decide(ordinal,mass,ring,head,count,OpportunityClockR24.RATE);
        ring[head]=mass;head=(head+1)%ring.length;count=Math.min(ring.length,count+1);
    }

    boolean route(long ordinal,double[] base,double[] shift,double[] out,Plan plan){
        plan.clear();
        int old=order(base,x);
        if(old==0)return false;
        double initial=mass(base,x);
        if(shift==null){advance(ordinal,initial);return false;}
        tilt(base,shift,proposal);
        int proposed=order(proposal,y);
        if(proposed==0){advance(ordinal,initial);return false;}
        double alternative=mass(proposal,y);
        plan.before=old;plan.candidate=proposed;
        plan.orderPrediction=position.prediction();plan.orderVersion=position.epoch;
        boolean original=calendar.preview(ordinal,initial,ring,head,count,OpportunityClockR24.RATE);
        boolean modified=calendar.preview(ordinal,alternative,ring,head,count,OpportunityClockR24.RATE);
        if(original!=modified){
            Lane l=modified?add:drop;
            plan.action=modified?1:-1;
            plan.timePrediction=l.prediction();plan.timeVersion=l.epoch;
            plan.time=l.allowed();
        }
        plan.order=old!=proposed&&position.allowed();
        if(plan.order||plan.time){
            boolean ok=assign(out,plan.order?proposal:base,plan.order?y:x,
                    plan.time?proposal:base,plan.time?y:x);
            if(!ok)plan.order=plan.time=false;
        }
        if(audit!=null){
            if(old!=proposed)audit.treeOffers++;
            if(plan.order)audit.treeRanked++;
            if(plan.time){if(modified)audit.treeAdded++;else audit.treeDropped++;}
        }
        advance(ordinal,plan.time?alternative:initial);
        return plan.order||plan.time;
    }
    // Evaluate the rank-only counterfactual without the directed tilt
    // under the same intervention choice. No clock is advanced here.
    int untilted(double[] logits,double[] shift){
        for(int j=0;j<K;j++)proposal[j]=logits[j]+shift[j];
        return order(proposal,y);
    }
    void receive(Plan plan,int chosen,int winner){
        if(plan.candidate==0||chosen==0)return;
        int mask=1<<winner;
        boolean hit=(chosen&mask)!=0;
        int reversals=0;
        if(((plan.candidate^plan.before)&mask)!=0){
            boolean better=(plan.candidate&mask)!=0;
            if(position.reveal(plan.orderPrediction,plan.orderVersion,better))reversals++;
        }
        if(plan.action!=0){
            boolean isAdd=plan.action==1;
            if((isAdd?add:drop).reveal(plan.timePrediction,plan.timeVersion,isAdd==hit))reversals++;
            if(audit!=null&&plan.time){
                if(isAdd){audit.treeAddsSettled++;if(hit)audit.treeAddsHit++;}
                else{audit.treeDropsSettled++;if(hit)audit.treeDropsHit++;}
            }
        }
        if(audit!=null)audit.treeReversed+=reversals;
    }
}
