package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * Counterfactual credit for a changed triple and calibration of when to
 * use the resulting triple. A common win or common miss teaches neither
 * side of an exchange. Confidence is trained on ALL eligible revealed
 * triples, including holds. No clock and no formal action is created here.
 *
 * Every node compares an unsplit predictor to a split into both child
 * contexts by sequential code length. This recursively averages over
 * prunings without fitting on the period being predicted. The tree has
 * bounded memory; the decisions, their contexts and depths depend on
 * observed data rather than fixed values of a strategy table.
 */
final class RankChoiceR24 {
    static final int DEPTH=6,LEAVES=1<<DEPTH,WORK=4096,BYTES=160*1024;
    private static final double LOG2=StrictMath.log(2.),LOG3=StrictMath.log(3.);
    private static double mix(double a,double b){
        return Math.max(a,b)+StrictMath.log1p(StrictMath.exp(-Math.abs(a-b)));
    }
    static final class Tree {
        final boolean timing;
        final double neutral;
        final int[] observations=new int[2*LEAVES],hits=new int[2*LEAVES];
        final double[] source=new double[2*LEAVES],fixed=new double[2*LEAVES],
                learned=new double[2*LEAVES],subtree=new double[2*LEAVES];
        Tree(boolean timing){this.timing=timing;neutral=timing?.30:.50;}
        void reset(){
            Arrays.fill(observations,0);Arrays.fill(hits,0);Arrays.fill(source,0.);
            Arrays.fill(fixed,0.);Arrays.fill(learned,0.);Arrays.fill(subtree,0.);
        }
        double estimate(int i){
            return timing?(hits[i]+3.)/(observations[i]+10.):(hits[i]+.5)/(observations[i]+1.);
        }
        private double local(int i){
            return timing?mix(mix(source[i],fixed[i]),learned[i])-LOG3:mix(fixed[i],learned[i])-LOG2;
        }
        void release(int path,double prior,boolean win){
            if(path<0||path>=LEAVES||!(prior>0&&prior<1))throw new IllegalArgumentException("R24_CHOICE_CLOCK");
            double base=StrictMath.log(win?prior:1.-prior),nullLaw=StrictMath.log(win?neutral:1.-neutral);
            for(int j=LEAVES+path;j>0;j>>=1){
                double mu=estimate(j);
                learned[j]+=StrictMath.log(win?mu:1.-mu);source[j]+=base;fixed[j]+=nullLaw;
                observations[j]++;if(win)hits[j]++;
                double own=local(j);
                subtree[j]=j>=LEAVES?own:mix(own,subtree[2*j]+subtree[2*j+1])-LOG2;
            }
        }
        // Compare original confidence, chance and learned context.
        // The projected response can only REDUCE the original lift
        // over 3/10. It cannot manufacture a more confident forecast.
        double predict(int path,double prior){
            if(path<0||path>=LEAVES||!(prior>0&&prior<=1))throw new IllegalArgumentException("R24_CHOICE_PATH");
            double q=neutral;
            for(int j=LEAVES+path;j>0;j>>=1){
                double own=local(j),normal=own+(timing?LOG3:LOG2);
                double z=estimate(j);
                // Centre the computation so that equal support for both
                // outcomes is exactly indifferent under roundoff.
                double delta=StrictMath.exp(learned[j]-normal)*(timing?
                        Math.max(0.,Math.min(prior,z)-neutral):z-neutral);
                if(timing)delta+=StrictMath.exp(source[j]-normal)*(prior-neutral);
                double w=j>=LEAVES?1.:Math.min(1.,StrictMath.exp(own-LOG2-subtree[j]));
                q=neutral+w*delta+(1.-w)*(q-neutral);
            }
            return Math.max(timing?neutral:0.,Math.min(timing?prior:1.,q));
        }
    }
    static final class Decision {
        int at=-1,swapContext,timeContext,original,proposal,chosen;
        double before,after;
        boolean switched;
    }
    private final Tree swap=new Tree(false),time=new Tree(true);
    private final int[] order=new int[10];
    private final double[] sum=new double[DEPTH];
    private int history;
    int disagreements,switched,exclusive,wouldGain,wouldLose,gained,lost;
    int learned,softened,withheld,cleared;
    double brier;
    private final boolean useSwap,useTime;
    RankChoiceR24(boolean useSwap,boolean useTime){this.useSwap=useSwap;this.useTime=useTime;}
    void reset(){
        swap.reset();time.reset();history=0;Arrays.fill(sum,0.);cleared++;
    }
    private int mask(double[] p){
        ReplayEvaluatorR27.top3(p,order);
        return (1<<order[0])|(1<<order[1])|(1<<order[2]);
    }
    private static double mass(int mask,double[] p){
        double s=0.;
        for(int d=0;d<10;d++)if((mask>>d&1)!=0)s+=p[d];
        return s;
    }
    private static int bit(boolean yes){return yes?1:0;}
    private int relative(double value,int i){
        boolean above=history>0&&history*value>sum[i];
        sum[i]+=value;return bit(above);
    }
    private int context(double[] p,double[] previous,boolean shift){
        // Inputs are executable distribution geometry and a past clock
        // comparison. Thresholds are estimated before adding this row.
        double v=0.,entropy=0.,move=0.,skew=0.;
        for(int j=0;j<10;j++){
            double x=p[j],a=x-.1;
            v+=a*a;skew+=a*a*a;entropy-=x*StrictMath.log(x);move+=Math.abs(x-previous[j]);
        }
        int r=relative(v,0)|relative(skew,1)<<1|relative(entropy,2)<<2|relative(move,3)<<3;
        mask(p);
        r|=relative(p[order[0]]-p[order[2]],4)<<4;
        history++;
        return r|bit(shift)<<5;
    }
    boolean choose(Decision f,int t,double[] original,boolean base,double[] proposal,boolean proposed,
                   boolean shift,boolean dominant){
        f.at=-1;f.switched=false;
        if(!base&&!proposed)return false;
        f.at=t;f.original=base?mask(original):0;f.proposal=proposed?mask(proposal):0;
        int old=f.original,alt=f.proposal;
        boolean take=proposed;
        f.swapContext=-1;
        if(base&&proposed&&old!=alt){
            disagreements++;
            int added=alt&~old,removed=old&~alt;
            double advantage=mass(added,proposal)-mass(removed,proposal);
            double cost=mass(removed,original)-mass(added,original);
            int width=Integer.bitCount(added);
            f.swapContext=bit(shift)<<5|bit(dominant)<<4|bit(advantage>cost)<<3|bit(width>1)<<2
                    |bit(width==3)<<1|bit(mass(alt,proposal)>mass(old,original));
            take=!useSwap||swap.predict(f.swapContext,.50)>.50+1.e-12;
            f.switched=take;
            if(take)switched++;
        }
        f.chosen=take?alt:old;
        f.timeContext=context(proposed?proposal:original,original,shift);
        if(!take)System.arraycopy(original,0,proposal,0,10);
        f.before=mass(f.chosen,proposal);
        if(!(f.before>.30&&f.before<1.))throw new IllegalStateException("R24_TRIPLE_MASS");
        f.after=f.before;
        if(!useTime)return true;
        double after=f.after=time.predict(f.timeContext,f.before);
        double fraction=(after-.30)/(f.before-.30);
        if(after<f.before)softened++;
        if(after<=.30+1.e-11){withheld++;return false;}
        for(int j=0;j<10;j++)proposal[j]=.1+fraction*(proposal[j]-.1);
        if(mask(proposal)!=f.chosen){withheld++;return false;}
        return true;
    }
    void release(Decision f,int t,int y){
        if(f.at<0)return;
        if(f.at>=t||y<0||y>=10)throw new IllegalStateException("R24_CHOICE_RECEIPT");
        f.at=-1;
        int bit=1<<y;
        if(f.swapContext>=0&&((f.original^f.proposal)&bit)!=0){
            boolean plus=(f.proposal&bit)!=0;
            swap.release(f.swapContext,.50,plus);exclusive++;
            if(plus)wouldGain++;else wouldLose++;
            if(f.switched){if(plus)gained++;else lost++;}
        }
        boolean win=(f.chosen&bit)!=0;
        double errorBefore=(win?1.:0.)-f.before,errorAfter=(win?1.:0.)-f.after;
        brier+=errorBefore*errorBefore-errorAfter*errorAfter;
        time.release(f.timeContext,f.before,win);learned++;
    }
    Map<String,Object> record(){
        var r=new LinkedHashMap<String,Object>();
        r.put("choices",Arrays.asList(disagreements,switched,exclusive,wouldGain,wouldLose,gained,lost));
        r.put("confidence",Arrays.asList(learned,softened,withheld,cleared));
        r.put("brierGain",brier);return r;
    }
}
