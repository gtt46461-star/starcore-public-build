package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.QUANTILE_WINDOW;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;

/** Probability calibration can change timing even when no digit changes.
 * Price the two complete schedules separately. Also preview the actual
 * score history so a switch cannot borrow a different quantile threshold.
 * These are internal forecast comparisons. The calling selector and the
 * sole authorized decision gate retain their independent responsibilities.
 */
final class CircuitTimingR24 {
    static final class History {
        final ScoreCalendarR24 clock=new ScoreCalendarR24();
        final double[] ring=new double[QUANTILE_WINDOW];
        int head,filled;
        void reset(){head=filled=0;clock.clear();}
        boolean preview(long ordinal,double mass){
            return clock.preview(ordinal,mass,ring,head,filled,OpportunityClockR24.RATE);
        }
        boolean add(long ordinal,double mass){
            boolean act=clock.decide(ordinal,mass,ring,head,filled,OpportunityClockR24.RATE);
            ring[head]=mass;head=(head+1)%QUANTILE_WINDOW;filled=Math.min(filled+1,QUANTILE_WINDOW);
            return act;
        }
    }
    static final class Note {
        int epoch,mask;
        boolean valid,raw,corrected,liveRaw,liveCorrected,used,actual;
        double before,after;
    }
    static final class Tally {
        int seen,baseHits,baseActions,hits,acts,changes,prior,loss,maxPrior,maxLoss;
        double utility,peak,drawdown;
        void reset(){
            seen=baseHits=baseActions=hits=acts=changes=prior=loss=maxPrior=maxLoss=0;
            utility=peak=drawdown=0.;
        }
        void add(boolean a,boolean b,int x){
            seen++;
            if(a){
                baseActions++;baseHits+=x;
                prior=x==1?0:prior+1;maxPrior=Math.max(maxPrior,prior);
            }
            if(b){
                acts++;hits+=x;loss=x==1?0:loss+1;maxLoss=Math.max(maxLoss,loss);
            }
            if(a==b)return;
            changes++;
            // Existing app units for an additional or suppressed action,
            // normalized by the gross return. No currency or order entry.
            utility+=(b?1.:-1.)*(x-30./99.);
            peak=Math.max(peak,utility);drawdown=peak-utility;
        }
        boolean better(){
            return seen>=60&&acts>=12&&baseActions>=12&&changes>=8&&100L*acts>=15L*seen
                    &&hits*100L>=35L*acts&&(long)hits*baseActions>(long)baseHits*acts
                    &&utility>0.&&drawdown<CircuitPolicyR24.PRICE&&maxLoss<=maxPrior;
        }
    }
    final History raw=new History(),corrected=new History(),issued=new History();
    final Tally separate=new Tally(),common=new Tally();
    int epoch,comparison,learned,proposals,adoptions,applied,targeted,shifts,won,lost,wrong,avoided;
    double logGain,brierGain,peak,fall;
    void restart(){
        epoch++;separate.reset();common.reset();
        logGain=brierGain=peak=fall=0.;
    }
    void clear(){
        restart();raw.reset();corrected.reset();issued.reset();
    }
    static double mass(double[] probability,int[] order){
        ReplayEvaluatorR27.top3(probability,order);
        return Math.min(1.,probability[order[0]]+probability[order[1]]+probability[order[2]]);
    }
    boolean eligible(){
        return logGain>0.&&brierGain>0.&&fall<CircuitPolicyR24.PRICE&&separate.better()&&common.better();
    }
    boolean choose(long ordinal,Receipt r,Note note,int[] order){
        need(r.mask!=0);
        note.epoch=epoch;note.mask=r.mask;note.valid=true;
        note.before=mass(r.original,order);note.after=mass(r.p,order);
        note.raw=raw.add(ordinal,note.before);
        note.corrected=corrected.add(ordinal,note.after);
        note.liveRaw=issued.preview(ordinal,note.before);
        note.liveCorrected=issued.preview(ordinal,note.after);
        note.used=eligible();
        if(note.raw!=note.corrected)proposals++;
        if(note.liveRaw!=note.liveCorrected)targeted++;
        if(note.used)adoptions++;
        note.actual=issued.add(ordinal,note.used?note.after:note.before);
        need(note.actual==(note.used?note.liveCorrected:note.liveRaw));
        if(note.actual)applied++;
        comparison++;return note.used;
    }
    void settle(Note a,Receipt r,int y){
        if(!a.valid||a.epoch!=epoch)return;
        need(a.mask==r.mask&&r.mask!=0);
        int hit=(r.mask>>>y)&1;
        separate.add(a.raw,a.corrected,hit);
        common.add(a.liveRaw,a.liveCorrected,hit);
        logGain+=StrictMath.log(r.p[y])-StrictMath.log(r.original[y]);
        double b=a.before-hit,c=a.after-hit;
        brierGain+=b*b-c*c;
        peak=Math.max(peak,logGain);fall=peak-logGain;
        learned++;
        if(a.actual!=a.liveRaw){
            shifts++;
            if(a.actual){if(hit==1)won++;else wrong++;}
            else{if(hit==1)lost++;else avoided++;}
        }
    }
    int[] facts(){
        need(learned<=comparison&&adoptions<=comparison&&proposals<=comparison
                &&shifts<=targeted&&shifts<=adoptions&&shifts==won+lost+wrong+avoided);
        return new int[]{comparison,learned,proposals,targeted,adoptions,applied,shifts,won,lost,wrong,avoided};
    }
}
