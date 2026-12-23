package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * Dynamic regression on two orthogonal components of one complete draw.
 * The response of the original chosen site equals its board projection
 * plus its residual. Projection weights come from the 10 by 10 covariance
 * implied by the actual issued sets and sampling without replacement.
 * It is a reference geometry, never an assumption of predictive skill.
 *
 * Each time scale has two mean-reverting Kalman filters. Predictions
 * used to compare scales, the native choice and the proposed decision
 * are sealed before observing labels. No fitted value replaces the
 * probability, position or numbers of the underlying policy.
 */
final class BoardFilterR24 {
    static final int KIND=43,COST=16384,D=13;
    static final String LABEL="整盘与首选误差分解";
    static final double BASE=.30,VAR=BASE*(1.-BASE);
    static final int H=4;
    static final long BYTES=24L<<10,PER_RECORD=512L;
    static boolean uses(PolicySpecR27 p){
        return BoardTimingR24.uses(p)&&p.program.joint.kind==KIND;
    }
    static final class Issued {
        final double[] x=new double[D];
        double common,loading,residual;
        boolean original,proposed,closed;
        double probability;
    }

    // R_ii=189 and R_ij=9-10|S_i intersect S_j|. The actual covariance
    // matrix is (0.21/189) R. Identical K3s have deterministic mean 0.3.
    static void encode(Issued q,BoardFieldR24.Tape tape,int t,int a,int b,double mass,boolean linked){
        int site=tape.at(t)-1;
        var rows=tape.rows;
        if(site<0||site>=K)throw new IllegalArgumentException("R24_FILTER_POSITION");
        int mask=rows.members(t,site),bits=rows.coordinates(t,site);
        int row=0,sum=0,agree=0,outer=0,lift=0,turnover=0,degree=0;
        for(int i=0;i<K;i++){
            int current=rows.members(t,i),z=rows.coordinates(t,i);
            if(Integer.bitCount(current)!=3)throw new IllegalArgumentException("R24_FILTER_MASK");
            if(linked&&rows.members(t-1,i)==0)throw new IllegalArgumentException("R24_FILTER_LINK");
            int u=2*((z>>>a)&1)-1,v=2*((z>>>b)&1)-1;
            agree+=u;outer+=v;lift+=u*v;
            if(linked)turnover+=3-Integer.bitCount(current&rows.members(t-1,i));
            if(site!=i)degree+=(3-Integer.bitCount(mask&current))*u*v;
            sum+=189;
            for(int j=0;j<i;j++)sum+=2*(9-10*Integer.bitCount(current&rows.members(t,j)));
            row+=i==site?189:9-10*Integer.bitCount(mask&current);
        }
        long remainder=189L*sum-(long)row*row;
        if(sum<0||remainder<0||sum==0&&row!=0)throw new IllegalStateException("R24_FILTER_PROJECTION");
        q.common=StrictMath.sqrt(VAR*sum/(189.*K*K));
        q.loading=sum==0?0.:K*(double)row/sum;
        q.residual=sum==0?StrictMath.sqrt(VAR):StrictMath.sqrt(VAR*remainder/(189.*sum));
        double[] x=q.x;
        x[0]=1.;x[1]=2*((bits>>>a)&1)-1.;x[2]=2*((bits>>>b)&1)-1.;x[3]=x[1]*x[2];
        x[4]=agree/(double)K;x[5]=outer/(double)K;x[6]=lift/(double)K;
        x[7]=degree/(3.*(K-1));x[8]=q.loading*q.common/StrictMath.sqrt(VAR);
        x[9]=mass-BASE;
        if(linked){
            x[10]=(3-Integer.bitCount(mask&rows.members(t-1,site)))/3.-turnover/(3.*K);
            x[11]=site==tape.at(t-1)-1?1.:-1.;
            int before=rows.coordinates(t-1,site);
            x[12]=x[3]-(2*((before>>>a)&1)-1)*(2*((before>>>b)&1)-1);
        }
    }
    // A scalar observation with unit reference variance. The posterior
    // covariance is updated symmetrically. A late observation is processed
    // at arrival with reduced precision, never inserted into the past.
    static final class State {
        static final double PRIOR=1./D;
        final double[] beta=new double[D],p=new double[D*D],px=new double[D];
        State(){for(int i=0;i<D;i++)p[i*D+i]=PRIOR;}
        void advance(double keep){
            double sq=keep*keep;
            for(int i=0;i<D;i++){
                beta[i]*=keep;
                for(int j=0;j<D;j++)p[i*D+j]*=sq;
                p[i*D+i]+=(1.-sq)*PRIOR;
            }
        }
        double predict(double[] x){
            double v=0.;
            for(int i=0;i<D;i++)v+=x[i]*beta[i];
            return v;
        }
        void add(double[] x,double y,double precision){
            if(precision<=0.)return;
            double variance=0.;
            for(int i=0;i<D;i++){
                double v=0.;
                for(int j=0;j<D;j++)v+=p[i*D+j]*x[j];
                px[i]=v;variance+=x[i]*v;
            }
            double scale=precision/(1.+precision*variance),error=y-predict(x);
            if(!Double.isFinite(error)||!Double.isFinite(scale)||scale<=0.)
                throw new IllegalStateException("R24_FILTER_GAIN");
            for(int i=0;i<D;i++){
                double gain=scale*px[i];
                beta[i]+=gain*error;
                for(int j=0;j<=i;j++){
                    double entry=p[i*D+j]-gain*px[j];
                    p[i*D+j]=entry;p[j*D+i]=entry;
                }
            }
        }
    }
    static final class Horizon {
        final State common=new State(),extra=new State();
        final double keep;
        double stake,squares,wins,difference,changes,improvement;
        Horizon(int span){keep=StrictMath.pow(.5,1./span);}
        void tick(){
            common.advance(keep);extra.advance(keep);
            stake*=keep;wins*=keep;squares*=keep*keep;
            difference*=keep;changes*=keep;improvement*=keep;
        }
        double forecast(Issued q){
            double v=BASE+q.loading*q.common*common.predict(q.x)+q.residual*extra.predict(q.x);
            return Math.max(.001,Math.min(.999,v));
        }
        double observe(Issued q,int hit,int board,double raw,int delay){
            double weight=delay==0?1.:StrictMath.pow(keep,delay);
            double overall=board/(double)K-BASE;
            if(q.common>0.)common.add(q.x,overall/q.common,weight);
            if(q.residual>0.)extra.add(q.x,(hit-BASE-q.loading*overall)/q.residual,weight);
            // Close every proposal, including internal recommendations
            // that were withheld for insufficient paired evidence.
            if(q.proposed){stake+=weight;squares+=weight*weight;wins+=weight*hit;}
            int d=(q.proposed?1:0)-(q.original?1:0);
            difference+=d*weight*(100*hit-WinEnvelopeR24.MIN);
            changes+=weight*Math.abs(d);
            improvement+=weight*((hit-raw)*(hit-raw)-(hit-q.probability)*(hit-q.probability));
            return weight;
        }
        boolean supports(){
            return stake>=1.&&stake*stake>=8.*squares&&100.*wins>=WinEnvelopeR24.MIN*stake
                    &&changes>=1.&&difference>0.&&improvement>0.;
        }
    }
    final Horizon[] models=new Horizon[H];
    Issued current;
    BoardFilterR24(){
        if(BoardFieldR24.SPANS.length!=H)throw new IllegalStateException("R24_FILTER_HORIZONS");
        for(int k=0;k<H;k++)models[k]=new Horizon(BoardFieldR24.SPANS[k]);
    }
    void tick(){
        if(current!=null)throw new IllegalStateException("R24_FILTER_UNDECIDED");
        for(var model:models)model.tick();
    }
    double issue(BoardTimingR24 owner,BoardTimingR24.Record r,int t){
        if(current!=null)throw new IllegalStateException("R24_FILTER_DOUBLE_ISSUE");
        var q=r.filter=current=new Issued();
        boolean linked=t>0&&owner.d.consecutive(t,1)&&owner.field.at(t-1)>0;
        encode(q,owner.field,t,owner.form.a,owner.form.b,r.baseline,linked);
        double p=0.;
        for(int k=0;k<H;k++){
            r.forecasts[k]=models[k].forecast(q);
            p+=owner.ownership[k]*r.forecasts[k];
        }
        owner.advantage=p-BASE;owner.predicted=p;
        return q.probability=p;
    }
    boolean decide(boolean ranked,boolean original,int learned){
        var q=current;current=null;
        if(q==null)throw new IllegalStateException("R24_FILTER_NO_ISSUE");
        q.original=original;q.proposed=ranked&&100.*q.probability>=WinEnvelopeR24.MIN;
        return q.proposed&&learned>=ScoreCalendarR24.MIN&&
                (models[0].supports()||models[1].supports())&&
                (models[2].supports()||models[3].supports());
    }
    void settle(BoardTimingR24 owner,BoardTimingR24.Record r,int t){
        var q=r.filter;
        int delay=t-r.t-1;
        if(q==null||q==current||q.closed||delay<0)throw new IllegalStateException("R24_FILTER_RECEIPT");
        int selected=owner.field.at(r.t)-1,hit=-1,total=0;
        int[] y=owner.labels[r.t];
        if(!ReplayDatasetR27.legal(y))throw new IllegalArgumentException("R24_FILTER_DRAW");
        for(int i=0;i<K;i++){
            int h=owner.field.rows.members(r.t,i)>>>(y[i]-1)&1;
            total+=h;if(i==selected)hit=h;
        }
        double sum=0.;
        for(int k=0;k<H;k++){
            double w=models[k].observe(q,hit,total,r.baseline,delay);
            // Only the score at issue competes for horizon weight.
            double loss=r.forecasts[k]-hit;
            sum+=owner.ownership[k]*=StrictMath.exp(-2.*w*loss*loss);
        }
        double share=1./BoardFieldR24.SPANS[1];
        for(int k=0;k<H;k++)owner.ownership[k]=(1.-share)*owner.ownership[k]/sum+share/H;
        q.closed=true;r.filter=null;
    }
}
