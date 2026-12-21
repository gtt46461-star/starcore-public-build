package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.require;
import static com.ethk3.novaonepro.strategyv2.TimingCreditR24.*;

/**
 * The earlier aggregate comparison can finance an unprofitable increase
 * with well-timed removals. Separate the two conditional questions.
 * The winning offer must also predict future payoffs after competition,
 * including while suspended. No permission to act is generated here.
 */
final class DirectionalTimingR24 {
    static final int OPEN=0,CLOSE=1,SIDES=2,WORK=4096;
    static final int MATCH=0,WINDOW=1,ROUTER=2,RUN=3,ACCEPT=4;
    static final class Side {
        // Prequential likelihood ratio from a one-sided, smoothed
        // alternative against the requested break point. A changing
        // sequence can switch back to the reference. The most recent
        // disjoint actions are checked separately from that likelihood.
        final double reference;
        final boolean adding;
        final MatrixProductsR24.Evidence proof=new MatrixProductsR24.Evidence();
        final byte[] hits=new byte[LIMIT];
        final int[] sums=new int[WIDTH.length];
        int offset,n;
        Side(boolean open){
            adding=open;reference=adding?WinEnvelopeR24.MIN/100.:PRICE/(double)PRIZE;
        }
        void clear(){
            offset=n=0;proof.clear();Arrays.fill(sums,0);
        }
        double forecast(){
            double p=(sums[sums.length-1]+.5)/(n+1.);
            return adding?Math.max(reference,p):Math.min(reference,p);
        }
        void pay(int hit){
            require(hit==0||hit==1);
            double p=forecast();
            proof.pay(hit==1?p/reference:(1.-p)/(1.-reference));
            for(int i=0;i<WIDTH.length;i++){
                if(n>=WIDTH[i])sums[i]-=hits[(offset+LIMIT-WIDTH[i])%LIMIT];
                sums[i]+=hit;
            }
            hits[offset]=(byte)hit;offset=(offset+1)%LIMIT;
            n=Math.min(LIMIT,n+1);
        }
        boolean positive(){
            if(n<WIDTH[0]||proof.odds<=1.+1.e-10)return false;
            for(int i=0;i<WIDTH.length;i++){
                int length=Math.min(n,WIDTH[i]);
                int net=PRIZE*sums[i]-PRICE*length;
                if(adding?net<=0||100*sums[i]<WinEnvelopeR24.MIN*length:net>=0)return false;
                if(n==length)break;
            }
            return true;
        }
    }
    static final class Pair {
        final Side[] sides={new Side(true),new Side(false)};
        void clear(){for(var s:sides)s.clear();}
        void pay(boolean before,boolean after,int hit){
            if(before!=after)sides[after?OPEN:CLOSE].pay(hit);
        }
    }
    static final class Log {
        final int[][] decision=new int[SIDES][ACCEPT+1];
        final int[] offered=new int[SIDES],hits=new int[SIDES],used=new int[SIDES],correct=new int[SIDES];
        int longest,prior,phases;
        List<Integer> row(int j){
            int[] a=decision[j];
            return Arrays.asList(a[MATCH],a[WINDOW],a[ROUTER],a[RUN],a[ACCEPT],
                    offered[j],hits[j],used[j],correct[j]);
        }
        List<Object> values(){return Arrays.asList(row(OPEN),row(CLOSE),longest,prior,phases);}
        void check(WindowTimingR24.Log timing){
            int requests=0;
            for(int j=0;j<SIDES;j++){
                int total=0;for(int v:decision[j])total+=v;
                requests+=total;
                require(offered[j]<=total&&hits[j]<=offered[j]&&used[j]<=decision[j][ACCEPT]
                        &&correct[j]<=used[j]&&correct[j]<=hits[j]
                        &&used[j]-correct[j]<=offered[j]-hits[j]);
            }
            var c=timing.live.common;
            require(requests<=timing.opened&&decision[OPEN][ACCEPT]+decision[CLOSE][ACCEPT]==timing.adaptive
                    &&used[OPEN]==c.added+c.wrong&&used[CLOSE]==c.missed+c.saved
                    &&correct[OPEN]==c.added&&correct[CLOSE]==c.missed
                    &&longest<=c.acts()-c.correct()&&prior<=timing.live.own.reference-timing.live.own.hits);
        }
    }
    final Pair actual=new Pair();
    final Log log;
    int losses,referenceLoss,high;
    int proposal=-1;
    boolean granted;
    DirectionalTimingR24(Log log){this.log=log;}
    void clear(){
        actual.clear();losses=referenceLoss=high=0;proposal=-1;log.phases++;
    }
    boolean issue(boolean base,boolean preview,WindowTimingR24.Head winner){
        granted=false;proposal=-1;
        if(winner==null)return false;
        require(winner.preview!=preview&&winner.other==winner.preview);
        int j=winner.preview?OPEN:CLOSE;
        int cause;
        if(base!=preview)cause=MATCH;
        else{
            proposal=j;
            if(!winner.sides.sides[j].positive())cause=WINDOW;
            else if(!actual.sides[j].positive())cause=ROUTER;
            // When our own run already exceeds the reference, return
            // to the unmodified score. Never force an action to end it.
            else if(losses>high)cause=RUN;
            else{cause=ACCEPT;granted=true;}
        }
        log.decision[j][cause]++;
        return granted;
    }
    void settle(boolean base,boolean issued,int hit){
        if(proposal>=0){
            int j=proposal;proposal=-1;
            actual.sides[j].pay(hit);log.offered[j]++;log.hits[j]+=hit;
            if(granted){log.used[j]++;log.correct[j]+=hit;}
        }
        if(base){
            referenceLoss=hit==1?0:referenceLoss+1;high=Math.max(high,referenceLoss);
            log.prior=Math.max(log.prior,referenceLoss);
        }
        if(issued){
            losses=hit==1?0:losses+1;log.longest=Math.max(log.longest,losses);
        }
    }
}
