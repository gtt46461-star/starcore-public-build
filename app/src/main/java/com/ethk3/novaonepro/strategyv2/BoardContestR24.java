package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * A contest between two parents, a fitted distribution and the immutable
 * 50/50 reference. Learn from the forecast locked at issue time. A changing
 * position is part of that forecast. This is a training rule, not a future
 * qualification test or an order source.
 */
final class BoardContestR24 {
    static final int REFERENCE=3,N=4;
    static final class Snapshot {
        final int[] picks=new int[N],sets=new int[N*K];
        int expert;
        void save(int arm,int site,int[] masks){
            picks[arm]=site;
            System.arraycopy(masks,0,sets,arm*K,K);
        }
        int result(int arm,int site,int[] truth){
            return (sets[arm*K+site]>>>(truth[site]-1))&1;
        }
    }
    static final class Clock {
        // [exposure, relative hits, squared changes, board mean, board square].
        // One joint outcome contributes at most one unit regardless of the
        // number of disagreeing sites.
        final double[] m=new double[5];
        final double decay;
        Clock(int span){decay=StrictMath.pow(.5,1./span);}
        void tick(){for(int i=0;i<m.length;i++)m[i]*=decay;}
        void update(int age,int delta,double field){
            double w=age==0?1.:StrictMath.pow(decay,age);
            m[0]+=w;m[1]+=w*delta;m[2]+=w*delta*delta;
            m[3]+=w*field;m[4]+=w*field*field;
        }
        double merit(){
            // Paired downside penalty with the same scale on every expert.
            // A single rescue or a large number of identical decisions
            // cannot become evidence of superiority.
            return (m[1]-StrictMath.sqrt(1.+m[2]))/(1.+m[0]);
        }
        boolean adverse(){
            return m[1]<-StrictMath.sqrt(1.+m[2])||m[3]<-StrictMath.sqrt(1.+m[4]);
        }
    }
    final Clock[][] evidence=new Clock[REFERENCE][SPANS.length];
    final double[] neutral=new double[CELL],rank=new double[K];
    final int[] masks=new int[K];
    BoardContestR24(){
        for(var arm:evidence)for(int h=0;h<arm.length;h++)arm[h]=new Clock(SPANS[h]);
    }
    void tick(){for(var arm:evidence)for(var c:arm)c.tick();}
    void settle(Ticket q,int[] truth,int t){
        if(t<=q.issued||q.contest==null)throw new IllegalStateException("FIELD_CONTEST_RECEIPT");
        var z=q.contest;
        int reference=z.picks[REFERENCE];
        if(reference<0)return;
        for(int a=0;a<REFERENCE;a++){
            int chosen=z.picks[a];
            if(chosen<0||chosen==reference&&z.sets[a*K+chosen]==z.sets[REFERENCE*K+reference])continue;
            int lift=z.result(a,chosen,truth)-z.result(REFERENCE,reference,truth);
            int aggregate=0;
            for(int i=0;i<K;i++)aggregate+=z.result(a,i,truth)-z.result(REFERENCE,i,truth);
            for(Clock c:evidence[a])c.update(t-q.issued-1,lift,(double)aggregate/K);
        }
    }
    int bestSupported(Snapshot z){
        int winner=REFERENCE;double best=0.;
        if(z.picks[REFERENCE]<0)return winner;
        // An isolated positive spike cannot displace the reference.
        // Require agreement from neighbouring time scales. Recent harm
        // vetoes older support before the next forecast.
        for(int a=0;a<REFERENCE;a++){
            if(z.picks[a]<0)continue;
            Clock[] arm=evidence[a];double prior=0.,merit=0.;
            for(Clock c:arm){
                if(c.adverse()){merit=0.;break;}
                double now=c.merit();
                merit=Math.max(merit,Math.min(prior,now));prior=now;
            }
            if(merit>best){winner=a;best=merit;}
        }
        return winner;
    }
    void choose(Stream out,Ticket q,Stream a,Ticket left,Stream b,Ticket right){
        if(q.contest==null)q.contest=new Snapshot();
        var z=q.contest;
        for(int i=0;i<CELL;i++)neutral[i]=.5*a.p[i]+.5*b.p[i];
        for(int i=0;i<K;i++){
            masks[i]=top(neutral,i*K);
            double x=a.rank[i]-left.mass[i],y=b.rank[i]-right.mass[i];
            rank[i]=mass(neutral,i*K,masks[i])+.5*x+.5*y;
        }
        z.save(0,a.chosen,left.masks);z.save(1,b.chosen,right.masks);
        z.save(2,best(out.rank),q.masks);z.save(REFERENCE,best(rank),masks);
        int winner=z.expert=bestSupported(z);
        if(winner==2)return;
        double[] values=winner==0?a.p:winner==1?b.p:neutral;
        double[] ordered=winner==0?a.rank:winner==1?b.rank:rank;
        System.arraycopy(values,0,out.p,0,CELL);
        System.arraycopy(ordered,0,out.rank,0,K);
        for(int i=0;i<K;i++){
            q.masks[i]=z.sets[winner*K+i];
            q.mass[i]=mass(values,i*K,q.masks[i]);
        }
    }
}
