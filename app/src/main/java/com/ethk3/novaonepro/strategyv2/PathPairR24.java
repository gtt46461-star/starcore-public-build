package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PathStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.TimingCreditR24.PRICE;
import static com.ethk3.novaonepro.strategyv2.TimingCreditR24.PRIZE;

/**
 * Exposed research only. All differences compare the same target and
 * calendar. A shared change of K3 cancels the price of the ticket.
 * Entering or leaving the calendar pays the actual per-ticket price.
 * An absent forecast never becomes a zero-payoff abstention.
 */
final class PathPairR24 {
    static int net(int acts,int hits){
        need(acts>=0&&hits>=0&&hits<=acts);
        return PRIZE*hits-PRICE*acts;
    }
    static int mask(ReplayDatasetR27 d,int from,int to,Trace privateControl){
        // Only the private detached control is edited. Keep the response,
        // policy and replay owned by EvolutionLoop unchanged. A result
        // seen after SELECT closed must not guide the next experiment.
        need(from>=0&&from<to&&to<=d.size()&&privateControl.from<=from&&privateControl.to==to);
        int deferred=0;
        for(int i=from;i<to;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(!RankRepairR24.known(d,i,to)){
                // Count a late response even if causal eligibility had
                // already suppressed its score. Reapplication is idempotent.
                if(!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(i,d.causal.before(to)))deferred++;
                privateControl.skipped[i]=true;
            }
        }
        return deferred;
    }
    static final class Half {
        int valid,common,changed,plus,minus,added,gained,removed,missed;
        void accept(Trace a,Trace b,int t){
            if(a.skipped[t]||b.skipped[t])return;
            valid++;
            if(a.act[t]&&b.act[t]){
                common++;
                if(a.signature(t)!=b.signature(t))changed++;
                if(a.hit[t]>b.hit[t])plus++;
                else if(a.hit[t]<b.hit[t])minus++;
            }else if(a.act[t]){added++;gained+=a.hit[t];}
            else if(b.act[t]){removed++;missed+=b.hit[t];}
        }
        int rank(){return PRIZE*(plus-minus);}
        int timing(){return net(added,gained)-net(removed,missed);}
        int netGain(){return rank()+timing();}
        int margin(){return 100*(plus-minus+gained-missed)-WinEnvelopeR24.MIN*(added-removed);}
        List<Integer> record(){
            need(common+added+removed<=valid&&plus+minus<=changed&&changed<=common&&gained<=added&&missed<=removed);
            return Arrays.asList(valid,common,changed,plus,minus,added,gained,removed,missed,rank(),timing(),margin());
        }
        static Half read(Object v){
            var r=PathReceiptR24.list(v,12);
            var h=new Half();h.valid=number(r.get(0));h.common=number(r.get(1));h.changed=number(r.get(2));
            h.plus=number(r.get(3));h.minus=number(r.get(4));h.added=number(r.get(5));h.gained=number(r.get(6));
            h.removed=number(r.get(7));h.missed=number(r.get(8));
            need(h.valid<=RemapTensorR24.LIMIT&&digest(r).equals(digest(h.record())));
            return h;
        }
        boolean sufficient(){return valid>=120&&common+added+removed>=50;}
    }
    final Half a,b;
    PathPairR24(Trace x,Trace y,int from,int to){
        need(x.position==y.position&&from>=x.from&&from>=y.from&&to==x.to&&to==y.to);
        a=new Half();b=new Half();int midpoint=(from+to)/2;
        for(int i=from;i<to;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            (i<midpoint?a:b).accept(x,y,i);
        }
    }
    private PathPairR24(Half x,Half y){a=x;b=y;}
    int gain(){return a.netGain()+b.netGain();}
    int margin(){return a.margin()+b.margin();}
    List<Integer> picks(){return Arrays.asList(a.common+b.common,a.changed+b.changed,a.plus+b.plus,a.minus+b.minus);}
    String diagnosis(){
        if(!a.sufficient()||!b.sufficient())return "INSUFFICIENT";
        if(b.rank()<0&&a.rank()<0&&a.rank()+b.rank()<a.timing()+b.timing())return "RANK";
        if(a.timing()<0&&b.timing()<0&&a.timing()+b.timing()<a.rank()+b.rank())return "TIMING";
        if(a.netGain()>0&&b.netGain()<0)return "REVERSAL";
        if(a.netGain()>0&&b.netGain()>0&&a.margin()>0&&b.margin()>0)return "BOTH_SEGMENTS";
        return "MIXED";
    }
    List<Object> record(){
        return Arrays.asList(a.record(),b.record(),gain(),margin(),diagnosis());
    }
    static PathPairR24 read(Object v){
        var r=PathReceiptR24.list(v,5);
        var x=new PathPairR24(Half.read(r.get(0)),Half.read(r.get(1)));
        need(digest(x.record()).equals(digest(v)));
        return x;
    }
    boolean passes(PolicyContrastR24.Pair pair,boolean requireGain){
        need(a.valid+b.valid==pair.valid&&a.common+b.common==pair.common&&
                a.plus+b.plus-a.minus-b.minus==pair.delta);
        if(requireGain)return a.sufficient()&&b.sufficient()&&a.changed+b.changed>0&&
                gain()>0&&margin()>=0&&a.netGain()>=0&&b.netGain()>=0;
        return pair.valid<240||pair.distinct==0||gain()>=0;
    }
}
