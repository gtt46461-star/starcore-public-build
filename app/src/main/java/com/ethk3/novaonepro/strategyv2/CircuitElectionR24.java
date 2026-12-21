package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;

/** Local competition between a jointly learned two-input law, a
 * composed linear readout and a composed nonlinear readout. Each race
 * sees only the previously issued distribution and the later result.
 * No average, self-granted action or carry-forward of qualifications. */
final class CircuitElectionR24 {
    static final int BASE=0,LINEAR=1,NETWORK=2,ARMS=3,LEVELS=11;
    static final double COST=StrictMath.log(2.*(LEVELS+1));
    static final class Race {
        int n,win,loss,ca,cb,ma,mb;
        double rank,likelihood,proper,classes,peak,fall;
        void clear(){n=win=loss=ca=cb=ma=mb=0;rank=likelihood=proper=classes=peak=fall=0.;}
        void update(Receipt a,Receipt b,int y){
            if(a.mask==0||b.mask==0)return;
            int x=(a.mask>>>y)&1,z=(b.mask>>>y)&1;
            ca=x==1?0:ca+1;cb=z==1?0:cb+1;
            ma=Math.max(ma,ca);mb=Math.max(mb,cb);
            if(x!=z){
                // One symmetric KT code for decisive exchanges. Held
                // periods, identical choices and shared hits do not vote.
                rank+=StrictMath.log((1.+2.*(z>x?win:loss))/(1.+win+loss));
                if(z>x)win++;else loss++;
            }
            double u=-x,v=-z;
            for(int k=0;k<K;k++){
                double p=a.p[k]-(y==k?1.:0.),q=b.p[k]-(y==k?1.:0.);
                classes+=p*p-q*q;
                if((a.mask&(1<<k))!=0)u+=a.p[k];
                if((b.mask&(1<<k))!=0)v+=b.p[k];
            }
            n++;proper+=u*u-v*v;
            likelihood+=StrictMath.log(b.p[y])-StrictMath.log(a.p[y]);
            peak=Math.max(peak,likelihood);fall=peak-likelihood;
        }
        double value(){
            if(win<=loss||n<K||proper<=0.||classes<=0.||likelihood<=0.||mb>ma||fall>=COST)return 0.;
            return Math.max(0.,Math.min(likelihood,rank-COST));
        }
    }
    static final class Windows {
        final Race[][] evidence=new Race[2][LEVELS+1];
        int count;
        Windows(){
            for(var series:evidence)Arrays.setAll(series,j->new Race());
        }
        void clear(){
            count=0;
            for(var series:evidence)for(var a:series)a.clear();
        }
        void retireNetwork(){
            for(var r:evidence[NETWORK-1])r.clear();
        }
        void observe(Receipt a,Receipt b,Receipt c,int y,boolean allow){
            int horizon=K;
            for(int j=0;j<=LEVELS;j++){
                if(j>0){
                    if(count%horizon==0){evidence[0][j].clear();evidence[1][j].clear();}
                    horizon*=2;
                }
                evidence[0][j].update(a,b,y);
                if(allow)evidence[1][j].update(a,c,y);
            }
            count++;
        }
        double grade(int behalf,boolean lifetime){
            double best=0.;
            for(int j=0;j<=(lifetime?0:LEVELS);j++){
                var r=evidence[behalf-1][j];
                best=Math.max(best,r.value());
            }
            return best;
        }
    }
    final CircuitResponseR24[] context={new CircuitResponseR24(),new CircuitResponseR24()};
    int routed;
    final Windows common=new Windows(),instant=new Windows(),delayed=new Windows();
    final int[] chosen=new int[ARMS],scored=new int[ARMS],wins=new int[ARMS],losses=new int[ARMS];
    int owner,entries,exits,replacements,vetoed;
    void clear(){
        common.clear();instant.clear();delayed.clear();
        for(var m:context)m.reset();
        if(owner!=BASE)exits++;
        owner=BASE;
    }
    void retireNetwork(){
        // A replacement has not yet earned a single comparison. A late
        // receipt from the retired fit may settle the original selection
        // but it cannot vote on behalf of the replacement.
        common.retireNetwork();instant.retireNetwork();delayed.retireNetwork();context[NETWORK-1].reset();
        if(owner==NETWORK){owner=BASE;exits++;}
    }
    int select(boolean late,boolean pooled,boolean lifetime){
        return select(late,pooled,lifetime,null);
    }
    int select(boolean late,boolean pooled,boolean lifetime,CircuitResponseR24.Note[] scores){
        double grade=0.;int selected=BASE;routed=BASE;
        var local=late?delayed:instant;
        for(int arm=1;arm<ARMS;arm++){
            double overall=common.grade(arm,lifetime),specific=local.grade(arm,lifetime);
            // An adverse local record can block a positive aggregate;
            // the same label is never added to itself as extra support.
            var witness=local.evidence[arm-1][0];
            if(!pooled&&witness.n>=K&&witness.win<witness.loss&&witness.likelihood<0.&&specific<=0.){
                if(overall>0.)vetoed++;
                continue;
            }
            double value=pooled?overall:Math.max(overall,specific);
            if(value>grade){grade=value;selected=arm;routed=BASE;}
            if(scores!=null){
                double conditional=context[arm-1].grade(scores[arm-1],late);
                if(conditional>grade){grade=conditional;selected=arm;routed=arm;}
            }
        }
        if(owner!=selected){
            if(owner==BASE)entries++;
            else if(selected==BASE)exits++;
            else replacements++;
            owner=selected;
        }
        chosen[owner]++;
        return selected;
    }
    void settle(Receipt a,Receipt b,Receipt c,int y,int arm,boolean late,boolean active){
        common.observe(a,b,c,y,active);
        (late?delayed:instant).observe(a,b,c,y,active);
        var actual=arm==BASE?a:arm==LINEAR?b:c;
        if(actual.mask==0)return;
        scored[arm]++;
        if(a.mask==0)return;
        int diff=((actual.mask>>>y)&1)-((a.mask>>>y)&1);
        if(diff>0)wins[arm]++;
        if(diff<0)losses[arm]++;
    }
}
