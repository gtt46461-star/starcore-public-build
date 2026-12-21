package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.K;

/**
 * Three different likelihoods. Trust in the source is measured on all
 * ten outcomes. The evidence for changing the top three is conditional
 * on an actual disagreement. Timing uses the probability of the SAME
 * proposed triple under both forecasts. Identity of issued digits,
 * masses and source prediction stay frozen until disclosure.
 */
final class FlowProofR24 {
    private static final class Evidence {
        int observations;
        double weight=.5;
        void clear(){weight=.5;observations=0;}
        void update(double alternative,double original){
            if(!(alternative>0.&&original>0.))throw new IllegalStateException("R24_FLOW_PROOF");
            double a=weight*alternative,b=(1.-weight)*original;
            double posterior=a/(a+b);
            // Marginalize a possible regime break. Future weight depends
            // on how many informative labels this contrast has received.
            weight=posterior+(.5-posterior)/(++observations+1.);
        }
    }
    static final class Frame {
        final double[] source=new double[K],base=new double[K],trial=new double[K],published=new double[K];
        int parent,proposed,issued;
        boolean neutral;
        double newMass,oldMass,before,after;
    }
    private final Evidence trust=new Evidence(),swap=new Evidence(),clock=new Evidence();
    private final int[] order=new int[K],rank=new int[K];
    private final double[] shape=new double[K],preference=new double[K];
    int contests,plus,minus,issuedChanges,won,lost;
    void clear(){trust.clear();swap.clear();clock.clear();}
    void prepare(Frame f,boolean learnTrust,boolean neutral){
        f.neutral=neutral;
        if(neutral){java.util.Arrays.fill(f.base,.1);return;}
        if(!learnTrust||trust.observations==0){
            System.arraycopy(f.source,0,f.base,0,K);return;
        }
        for(int d=0;d<K;d++)f.base[d]=trust.weight*f.source[d]+(1.-trust.weight)*.1;
    }
    static void sort(double[] p,int[] rank){
        for(int d=0;d<K;d++){
            int j=d;
            while(j>0&&p[d]>p[rank[j-1]]){rank[j]=rank[j-1];j--;}
            rank[j]=d;
        }
    }
    int mask(double[] q){
        ReplayEvaluatorR27.top3(q,order);
        return 1<<order[0]|1<<order[1]|1<<order[2];
    }
    private static double probability(double[] p,int add,int remove){
        double a=FlowTreeR24.mass(p,add),b=FlowTreeR24.mass(p,remove);
        return a/(a+b);
    }
    void publish(Frame f,boolean direct,boolean oldOrder,boolean oldTime){
        f.parent=mask(f.neutral?f.base:f.source);f.proposed=mask(f.trial);
        int add=f.proposed&~f.parent,remove=f.parent&~f.proposed;
        if(add!=0){
            f.before=probability(f.base,add,remove);
            f.after=probability(f.trial,add,remove);
        }
        f.oldMass=FlowTreeR24.mass(f.base,f.proposed);
        f.newMass=FlowTreeR24.mass(f.trial,f.proposed);
        // Timing and ordering cannot borrow one another's gains.
        if(direct)System.arraycopy(f.trial,0,f.published,0,K);
        else{
            for(int d=0;d<K;d++){
                double a=f.base[d],b=f.trial[d];
                preference[d]=oldOrder?f.source[d]:a==b?a:swap.weight*b+(1.-swap.weight)*a;
                shape[d]=oldTime?f.source[d]:a==b?a:clock.weight*b+(1.-clock.weight)*a;
            }
            sort(preference,rank);sort(shape,order);
            for(int i=0;i<K;i++)f.published[rank[i]]=shape[order[i]];
        }
        if(oldOrder){
            sort(f.published,order);
            // A tie across the K3 boundary is resolved by digit in
            // the live readout. A timing-only ablation must keep the
            // same ordered selection even when the new bins tie.
            if(order[0]!=rank[0]||order[1]!=rank[1]||order[2]!=rank[2])
                System.arraycopy(f.source,0,f.published,0,K);
        }
        f.issued=mask(f.published);
        if(f.issued!=f.parent)issuedChanges++;
    }
    // Avoid log(0) from rounding the complement of a nearly certain set.
    private static double point(double x){return Math.max(1.e-90,x);}
    void learn(Frame f,int y){
        int bit=1<<y;
        trust.update(f.source[y],.1);
        boolean took=(f.proposed&bit)!=0;
        clock.update(point(took?f.newMass:1.-f.newMass),point(took?f.oldMass:1.-f.oldMass));
        if(((f.parent^f.proposed)&bit)!=0){
            contests++;
            if(took)plus++;else minus++;
            swap.update(point(took?f.after:1.-f.after),point(took?f.before:1.-f.before));
        }
        if(((f.parent^f.issued)&bit)!=0){if((f.issued&bit)!=0)won++;else lost++;}
    }
    double conditional(){return swap.weight;}
    int feedback(){return clock.observations;}
}
