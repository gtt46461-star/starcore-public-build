package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * Prequential mixture of nested graph contexts. At each date there is
 * one prior decision and ONE Bernoulli observation. The other nine rows
 * define its context; they never act as nine independent trials.
 */
final class BoardRenewalR24 {
    static final int KIND=29,COST=12288;
    static final String LABEL="十位关系迁移与分层更新";
    private static final int[] SPAN=BoardFieldR24.SPANS;
    private static final int H=4,D=4,N=1+4+16+32;
    private static final double BASE=.30;

    /** State of a node in the ten-row graph. Edges are common members of
     * the two frozen K3 sets. Contrast its edge turnover with the entire
     * undirected graph. Roles compare the SAME physical row across dates,
     * even when yesterday's winning position was another one. */
    static int context(BoardRowsR24 rows,int t,int site,int a,int b,boolean adjacent){
        int here=rows.coordinates(t,site);
        int now=((here>>>a)&1)|(((here>>>b)&1)<<1);
        if(!adjacent||t==0||rows.members(t-1,site)==0)return -1;
        int prev=rows.coordinates(t-1,site);
        int change=here^prev;
        int motion=((change>>>a)&1)|(((change>>>b)&1)<<1);
        int mine=0,total=0;
        for(int i=0;i<K;i++){
            int cur=rows.members(t,i),old=rows.members(t-1,i);
            if(cur==0||old==0)return -1;
            for(int j=0;j<i;j++){
                int distance=Math.abs(Integer.bitCount(cur&rows.members(t,j))-
                        Integer.bitCount(old&rows.members(t-1,j)));
                if(i==site||j==site)mine+=distance;
                total+=distance;
            }
        }
        return motion|(now<<2)|(K*mine>2*total?16:0);
    }
    static int node(int state,int depth){
        return depth==0?0:depth==1?1+(state&3):depth==2?5+(state&15):21+state;
    }

    /** Data-dependent questions. A motion interaction must recur in two
     * disjoint early segments, with the same sign after subtracting its
     * contemporaneous peer score. Later periods can only reject it. */
    static final class Discovery {
        final int cut;
        final List<BoardActionStudyR24.Table[]> terms=new ArrayList<>();
        BoardActionStudyR24.Table[] winner;
        Discovery(int cut){
            this.cut=cut;
            for(int a=0;a<BoardRowsR24.N;a++)for(int b=a+1;b<BoardRowsR24.N;b++){
                terms.add(new BoardActionStudyR24.Table[]{new BoardActionStudyR24.Table(KIND,a,b),
                        new BoardActionStudyR24.Table(KIND,a,b)});
            }
        }
        void add(BoardFieldR24.Tape tape,int t,int[] opened){
            int i=tape.at(t)-1;
            if(i<0||t<=0||tape.at(t-1)==0)return;
            var rows=tape.rows;
            int h=0,wins=0;
            for(int j=0;j<K;j++){
                int mask=rows.members(t,j);
                if(Integer.bitCount(mask)!=3||rows.members(t-1,j)==0)return;
                int y=(mask>>>(opened[j]-1))&1;
                wins+=y;if(i==j)h=y;
            }
            int state=rows.coordinates(t,i)^rows.coordinates(t-1,i);
            for(var pair:terms)pair[t<cut?0:1].observe(state,(K*h-wins)/(K-1.),1.);
        }
        static double direction(BoardActionStudyR24.Table term){
            double v=0.;
            for(int i=0;i<4;i++){
                if(term.n[i]<8.)return 0.;
                v+=(i==0||i==3?1.:-1.)*term.success[i]/term.n[i];
            }
            return v;
        }
        BoardActionStudyR24.Table choose(){
            winner=null;
            double gain=0.;
            for(var pair:terms){
                // Nominate on the first slice alone, with no runner-up retry.
                double score=pair[0].evidence();
                if(score>gain){winner=pair;gain=score;}
            }
            if(winner==null||direction(winner[0])*direction(winner[1])<=0.){
                winner=null;return null;
            }
            var merged=new BoardActionStudyR24.Table(KIND,winner[0].a,winner[0].b);
            for(var q:winner)for(int i=0;i<4;i++){
                merged.n[i]+=q.n[i];merged.success[i]+=q.success[i];
            }
            return merged;
        }
    }

    static final class Issued {
        final int state;
        final double[] predictions=new double[H*D];
        boolean eligible,original;
        Issued(int state){this.state=state;}
    }

    /** A decayed conditional Bernoulli estimator and the log evidence for
     * each resolution of the graph. Switching between adjacent observations
     * restores prior mass to previously disfavoured resolutions. Delayed
     * labels are scored on their stored predictions, never a current fit. */
    static final class Filter {
        final double fade;
        final double[] count=new double[N],win=new double[N];
        final double[] belief={.25,.25,.25,.25};
        final int[] last=new int[N];
        double exposure,correct,sq,excess,changed;
        Filter(int period){fade=StrictMath.pow(.5,1./period);}
        void tick(){
            exposure*=fade;correct*=fade;sq*=fade*fade;excess*=fade;changed*=fade;
            for(int k=0;k<D;k++)belief[k]=fade*belief[k]+(1.-fade)/D;
        }
        void bring(int j,int now){
            if(last[j]==now)return;
            double w=StrictMath.pow(fade,now-last[j]);
            count[j]*=w;win[j]*=w;last[j]=now;
        }
        double issue(Issued prior,int offset,int time){
            double combined=0.;
            for(int k=0;k<D;k++){
                int j=node(prior.state,k);
                bring(j,time);
                // Beta(3,7) reference represents a three-member subset of ten.
                double p=(3.+win[j])/(10.+count[j]);
                prior.predictions[offset+k]=p;
                combined+=belief[k]*p;
            }
            return combined;
        }
        void observe(Issued prior,int offset,int now,int hit,int age){
            double w=StrictMath.pow(fade,age);
            double total=0.;
            for(int k=0;k<D;k++){
                int j=node(prior.state,k);
                bring(j,now);count[j]+=w;win[j]+=w*hit;
                double p=prior.predictions[offset+k];
                double likelihood=hit==1?p:1.-p;
                belief[k]*=StrictMath.pow(likelihood,w);
                total+=belief[k];
            }
            for(int k=0;k<D;k++)belief[k]/=total;
            if(prior.eligible){exposure+=w;correct+=w*hit;sq+=w*w;}
            int d=(prior.eligible?1:0)-(prior.original?1:0);
            excess+=w*d*(hit*100-WinEnvelopeR24.MIN);
            changed+=w*Math.abs(d);
        }
        boolean supports(){
            return exposure>=1.&&exposure*exposure>=8.*sq&&100*correct>=WinEnvelopeR24.MIN*exposure&&
                    changed>=1.&&excess>0.;
        }
    }

    final Filter[] filters=new Filter[H];
    Issued pending;
    BoardRenewalR24(){
        if(SPAN.length!=H)throw new IllegalStateException("R24_RENEWAL_WINDOWS");
        for(int h=0;h<H;h++)filters[h]=new Filter(SPAN[h]);
    }
    void tick(){for(var f:filters)f.tick();pending=null;}
    double issue(BoardTimingR24 owner,BoardTimingR24.Record q,int t){
        var form=owner.form;
        int state=context(owner.field.rows,t,owner.field.at(t)-1,form.a,form.b,
                t>0&&owner.d.consecutive(t,1)&&owner.field.at(t-1)>0);
        var prior=q.renewal=pending=new Issued(state);
        double p=0.,support=0.;
        for(int h=0;h<H;h++){
            q.forecasts[h]=state<0?BASE:filters[h].issue(prior,h*D,t);
            double w=owner.ownership[h];
            p+=w*q.forecasts[h];
            if(state>=0)support+=w*filters[h].count[node(state,2)];
        }
        owner.localSupport=support;
        owner.predicted=p;owner.advantage=p-BASE;return p;
    }
    boolean decide(boolean ranked,boolean original,int learned,double predicted){
        var q=pending;pending=null;
        if(q==null)throw new IllegalStateException("R24_RENEWAL_ISSUE");
        q.original=original;
        q.eligible=ranked&&q.state>=0&&predicted*100>=WinEnvelopeR24.MIN;
        if(!q.eligible||learned<ScoreCalendarR24.MIN)return false;
        // Only a recommendation. The original registration and later
        // independent, stability and user-authorization gates still apply.
        return (filters[0].supports()||filters[1].supports())&&
                (filters[2].supports()||filters[3].supports());
    }
    void settle(BoardTimingR24 owner,BoardTimingR24.Record q,int hit,int delay){
        var prior=q.renewal;q.renewal=null;
        if(prior==null||delay<0)throw new IllegalStateException("R24_RENEWAL_OBSERVATION");
        if(prior.state<0)return;
        double total=0.;
        for(int h=0;h<H;h++){
            var f=filters[h];f.observe(prior,h*D,owner.last,hit,delay);
            double p=q.forecasts[h];
            owner.ownership[h]*=StrictMath.pow(hit==1?p:1.-p,StrictMath.pow(f.fade,delay));
            total+=owner.ownership[h];
        }
        double share=1./SPAN[1];
        for(int h=0;h<H;h++)owner.ownership[h]=(1.-share)*owner.ownership[h]/total+share/H;
    }
}
