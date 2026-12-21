package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.*;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.MASK;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.mass;

/**
 * Learn which interactions move a candidate up or down, and separately
 * which ones change the probability that the chosen set will be right.
 * For each pair of disjoint intervals a row is the tensor product of
 * two centred slot vectors. Rank uses the categorical likelihood; the
 * second head sees the difference of means inside and outside the
 * ALREADY chosen triple. It cannot choose or replace any digit.
 *
 * Only past paired outcomes buy mixing weight. Training-only history
 * has a different buffer and cannot buy a vote. A single-step issue
 * that was not paid at its next boundary cannot be reconstructed here.
 */
final class MatrixProductsR24 {
    static final int GROUPS=MatrixContextR24.GROUPS,L=D*D,WORK=73728;
    static final String ABI="R24_DISJOINT_PRODUCTS_1";
    static final class Record {
        int rows,tickets,paid,rankOn,timeOn,changed,won,lost;
        double log,brier,event,quadratic;
        List<Object> values(int index){
            return Arrays.asList(index,rows,tickets,paid,rankOn,timeOn,changed,won,lost,
                    log,brier,event,quadratic);
        }
        void verify(){
            require(paid<=tickets&&rankOn<=paid&&timeOn<=paid&&changed<=paid
                    &&won+lost<=changed&&Double.isFinite(log+brier+event+quadratic)
                    &&Math.abs(brier)<=paid+1.e-8&&Math.abs(quadratic)<=paid+1.e-8);
        }
    }
    static final class Log {
        MatrixAttributionR24 study;
        final SetExchangeR24.Log exchange=new SetExchangeR24.Log();
        final Record actual=new Record();
        final Record[] bands=new Record[GROUPS];
        Log(){for(int i=0;i<GROUPS;i++)bands[i]=new Record();}
        void check(int issued,int settled){
            actual.verify();require(actual.tickets<=issued&&actual.paid<=settled
                    &&actual.changed<=actual.rankOn&&actual.rows==0);
            for(var r:bands){
                r.verify();require(r.tickets<=actual.tickets&&r.paid<=actual.paid);
            }
        }
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("version",ABI);m.put("actual",actual.values(GROUPS));
            var r=new ArrayList<Object>();
            for(int i=0;i<GROUPS;i++)r.add(bands[i].values(i));
            m.put("bands",r);m.put("exchange",exchange.record());return m;
        }
    }
    static double square(double x){return x*x;}
    static double gain(boolean hit,double trial,double prior){
        return StrictMath.log(hit?trial/prior:(1.-trial)/(1.-prior));
    }
    // A bounded-share two-model filter. Mixing weight must be earned
    // against the contemporaneous frozen alternative. A reversal can
    // reduce it back to zero. The band's prior telescopes across scales.
    static final class Evidence {
        double odds=1.;
        int paid;
        void clear(){odds=1.;paid=0;}
        double weight(int j){
            // Rounding in a ten-way normalization cannot earn a vote.
            if(odds<=1.+32.*Math.ulp(1.))return 0.;
            return (odds-1.)/((j+1.)*(j+2.));
        }
        void pay(double ratio){
            require(ratio>0.&&Double.isFinite(ratio));
            double p=odds*ratio,share=1./(++paid+2.);
            odds=((1.-share)*p+share)/((1.-share)+share*p);
        }
    }
    static final class Row {
        final double[] z=new double[K*L],left=new double[D],right=new double[D],p=new double[K];
        void form(double[] x,double[] y){
            Arrays.fill(left,0.);Arrays.fill(right,0.);
            for(int j=0;j<K;j++)for(int a=0;a<D;a++){
                left[a]+=x[j*D+a];right[a]+=y[j*D+a];
            }
            for(int a=0;a<D;a++){left[a]/=K;right[a]/=K;}
            for(int j=0;j<K;j++)for(int a=0;a<D;a++){
                double v=x[j*D+a]-left[a];
                for(int b=0;b<D;b++)z[j*L+a*D+b]=v*(y[j*D+b]-right[b]);
            }
        }
        void predict(double[] prior,double[] weights){
            double sum=0.;
            for(int k=0;k<K;k++){
                double d=0.;
                for(int j=0;j<L;j++)d+=weights[j]*z[k*L+j];
                sum+=p[k]=prior[k]*StrictMath.exp(d);
            }
            require(sum>0.&&Double.isFinite(sum));
            for(int k=0;k<K;k++)p[k]/=sum;
        }
        void rankGradient(double[] g,int y){
            Arrays.fill(g,0.);
            for(int k=0;k<K;k++){
                double r=p[k]-(k==y?1.:0.);
                for(int j=0;j<L;j++)g[j]+=r*z[k*L+j];
            }
        }
        void setFeatures(double[] v,int mask){
            require(Integer.bitCount(mask)==3);
            Arrays.fill(v,0.);
            for(int k=0;k<K;k++){
                double r=(mask&(1<<k))!=0?1./3:-1./(K-3);
                for(int j=0;j<L;j++)v[j]+=r*z[k*L+j];
            }
        }
    }
    static final class Learner {
        final double[] beta=new double[L],diag=new double[L];
        final Evidence evidence=new Evidence();
        Learner(){clear();}
        void clear(){Arrays.fill(beta,0.);Arrays.fill(diag,1.);evidence.clear();}
        void train(double[] g){MatrixModelR24.step(beta,diag,g,StrictMath.sqrt(D));}
    }
    static final class Band {
        final Learner order=new Learner(),trust=new Learner();
        final Row issued=new Row();
        final double[] shape=new double[L];
        final Record report;
        final int index;
        double share,clock,q,rho,old,estimate,meanSquare;
        int exposures;
        boolean ready;
        int mask;
        Band(int i,Record r){index=i;report=r;}
        void clear(){order.clear();trust.clear();ready=false;meanSquare=0.;exposures=0;}
        void start(double[] x,double[] y,double[] base,SetReliabilityR24 rank){
            issued.form(x,y);issued.predict(base,order.beta);
            mask=rank.seal(issued.p,0)&MASK;
            share=mask==0?0.:order.evidence.weight(index);
            clock=trust.evidence.weight(index);
            ready=true;
        }
        void calibrate(int selected,double raw,double base){
            issued.setFeatures(shape,selected);
            // Learn the actual binary event with an offset, not the
            // derivative of the reliability multiplier. That derivative
            // vanished whenever the unadjusted triple was near 0.30.
            // Do not magnify cancellation noise or low-energy rows.
            double magnitude=0.;
            for(double v:shape)magnitude+=v*v;
            meanSquare+=(magnitude-meanSquare)/(++exposures);
            double scale=StrictMath.sqrt(Math.max(1.e-24,Math.max(meanSquare,magnitude)));
            double shift=0.;
            for(int a=0;a<L;a++){
                shape[a]/=scale;
                shift+=shape[a]*trust.beta[a];
            }
            old=.3+(raw-.3)*base;
            double odds=old*StrictMath.exp(shift);
            estimate=shift==0.?old:odds/(1.-old+odds);
            // The unconstrained head learns either sign. Only a feasible
            // shrinkage can buy a vote. Score the exact projected ticket
            // that would be used. Keep the strict ranking and its anchor.
            double desired=estimate==old||raw<=.3?base:Math.max(0.,Math.min(1.,(estimate-.3)/(raw-.3)));
            rho=.5*(base+desired);
            q=.3+(raw-.3)*rho;
            require(estimate>0.&&estimate<1.&&rho>0.&&rho<1.&&q>=.3&&q<1.);
        }
        void confidenceGradient(double[] g,boolean hit){
            double score=estimate-(hit?1.:0.);
            for(int j=0;j<L;j++)g[j]=score*shape[j];
        }
        void settle(double[] base,int reference,int selected,int answer,double[] g){
            int bit=1<<answer;boolean hit=(bit&selected)!=0;
            boolean better=(mask&bit)!=0,prior=(reference&bit)!=0;
            report.paid++;
            if(share>0.)report.rankOn++;
            if(clock>0.)report.timeOn++;
            if(mask!=0){
                double ratio=issued.p[answer]/base[answer];
                order.evidence.pay(ratio);report.log+=StrictMath.log(ratio);
                report.brier+=square(mass(reference,base,0)-(prior?1.:0.))-square(mass(mask,issued.p,0)-(better?1.:0.));
                if(mask!=reference)report.changed++;
                if(better&&!prior)report.won++;
                if(!better&&prior)report.lost++;
            }
            double evidence=gain(hit,q,old);
            trust.evidence.pay(StrictMath.exp(evidence));
            report.event+=evidence;
            report.quadratic+=square(old-(hit?1.:0.))-square(q-(hit?1.:0.));
            issued.rankGradient(g,answer);order.train(g);
            confidenceGradient(g,hit);trust.train(g);
        }
    }
    final Band[] bands=new Band[GROUPS];
    final Row history=new Row();
    final SetReliabilityR24 rank=new SetReliabilityR24(true);
    final double[] g=new double[L],previous=new double[K],proposal=new double[K];
    final boolean useRank,useTime;
    final Record trace;
    final SetExchangeR24 exchange;
    final MatrixAttributionR24 study;
    final double[][] sealed;
    boolean pending,routed,calibrated;
    int reference,selected;
    double before,after,plain;
    MatrixProductsR24(MatrixContextR24 context,MatrixPolicyR24.Cut cut,Log log){
        trace=log.actual;study=log.study;
        exchange=cut==MatrixPolicyR24.Cut.NO_EXCHANGE_PROOF?null:new SetExchangeR24(log.exchange,cut);
        sealed=study==null?null:new double[GROUPS][L];
        useRank=cut!=MatrixPolicyR24.Cut.NO_CROSS_RANK;
        useTime=cut!=MatrixPolicyR24.Cut.NO_CROSS_CONFIDENCE;
        for(int i=0;i<GROUPS;i++)if(context.earlier[i]!=null)bands[i]=new Band(i,log.bands[i]);
    }
    void clear(){
        pending=false;
        if(exchange!=null)exchange.clear();
        for(Band band:bands)if(band!=null)band.clear();
    }
    void backfill(Scale[] scales,MatrixContextR24 context,int length,double[] base,int y){
        for(int j=0;j<GROUPS&&MARKS[j+1]<=length;j++){
            Band b=bands[j];if(b==null)continue;
            history.form(scales[j].history.x,context.earlier[j].issue.x);
            history.predict(base,b.order.beta);history.rankGradient(g,y);
            b.order.train(g);b.report.rows++;
        }
    }
    void issue(Scale[] scales,MatrixContextR24 context,int length,double[] p){
        pending=routed=calibrated=false;
        if(exchange!=null)exchange.discard();
        if(length<MARKS[1])return;
        reference=rank.seal(p,0)&MASK;
        if(reference==0)return;
        System.arraycopy(p,0,previous,0,K);
        System.arraycopy(p,0,proposal,0,K);
        double total=1.;
        for(int j=0;j<GROUPS;j++){
            Band b=bands[j];if(b==null)continue;
            b.ready=false;
            if(length<MARKS[j+1])continue;
            require(scales[j].issue.ready);
            b.start(scales[j].issue.x,context.earlier[j].issue.x,previous,rank);
            if(study!=null)System.arraycopy(b.order.beta,0,sealed[j],0,L);
            pending=true;b.report.tickets++;
            if(!useRank||b.share==0.)continue;
            total+=b.share;
            for(int k=0;k<K;k++)proposal[k]+=b.share*b.issued.p[k];
        }
        if(!pending)return;
        trace.tickets++;selected=reference;
        if(total>1.){
            for(int k=0;k<K;k++)proposal[k]/=total;
            int mask=rank.seal(proposal,0)&MASK;
            if(mask!=0&&(mask==reference||exchange==null||exchange.propose(reference,mask,
                    mass(mask,proposal,0)>mass(reference,previous,0),previous,proposal,scales))){
                selected=mask;routed=true;
                System.arraycopy(proposal,0,p,0,K);
            }
        }
        // Keep the exact chosen distribution, including a possible tie
        // fallback. Later backfill can change the weights, never this row.
        if(!routed)System.arraycopy(p,0,proposal,0,K);
    }
    double calibrate(int sealed,double rho){
        plain=rho;
        if(!pending)return rho;
        require((sealed&MASK)==selected&&rho>0.&&rho<1.);
        double q=mass(selected,proposal,0),sum=rho,total=1.;
        for(var b:bands)if(b!=null&&b.ready){
            b.calibrate(selected,q,rho);
            if(useTime&&b.clock>0.&&b.rho!=rho){sum+=b.clock*b.rho;total+=b.clock;}
        }
        before=.3+(q-.3)*rho;
        double result=sum/total;
        after=.3+(q-.3)*result;calibrated=after!=before;
        require(result>0.&&result<1.&&after<1.);
        return result;
    }
    void settle(int i,int y){
        if(!pending)return;
        pending=false;trace.paid++;
        if(exchange!=null)exchange.settle(y);
        boolean prior=(reference&(1<<y))!=0,correct=(selected&(1<<y))!=0;
        if(routed)trace.rankOn++;
        if(calibrated)trace.timeOn++;
        if(reference!=selected)trace.changed++;
        if(correct&&!prior)trace.won++;
        if(!correct&&prior)trace.lost++;
        trace.log+=StrictMath.log(proposal[y]/previous[y]);
        trace.brier+=square(mass(reference,previous,0)-(prior?1.:0.))
                -square(mass(selected,proposal,0)-(correct?1.:0.));
        trace.event+=gain(correct,after,before);
        trace.quadratic+=square(before-(correct?1.:0.))-square(after-(correct?1.:0.));
        for(Band b:bands)if(b!=null&&b.ready){
            if(study!=null)study.pay(i,b.index,b.issued,sealed[b.index],y);
            b.settle(previous,reference,selected,y,g);
        }
    }
}
