package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardPreferenceR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Derive a selector from causal TRAIN predictions. Project once on the
 * first segment. A second, non-overlapping segment can veto that exact
 * expression but cannot choose a replacement. Neither segment is FUTURE. */
final class PreferenceDiscoveryR24 {
    private PreferenceDiscoveryR24(){}
    static final class Design {
        final double[] scatter=new double[INPUTS*INPUTS],response=new double[INPUTS];
        int rows;
        void add(Basis b,double[] y){
            for(int i=0;i<INPUTS;i++){
                for(int j=0;j<K;j++){
                    response[i]+=b.v[i*K+j]*y[j];
                    for(int k=0;k<INPUTS;k++)scatter[i*INPUTS+k]+=b.v[i*K+j]*b.v[k*K+j];
                }
            }
            rows++;
        }
        int mostDistinct(int exclude){
            int best=-1;
            double m=0.;
            for(int i=0;i<INPUTS;i++){
                // These axes already appear in every linear head.
                if(i==exclude||i==0||i==2||i==8)continue;
                double s=response[i],v=scatter[i*INPUTS+i];
                if(exclude>=0){
                    double beta=scatter[i*INPUTS+exclude]/(scatter[exclude*INPUTS+exclude]+1.);
                    s-=beta*response[exclude];v-=beta*scatter[i*INPUTS+exclude];
                }
                if(!(v>0.))continue;
                double score=s*s/(1.+v);
                if(score>m){m=score;best=i;}
            }
            return best;
        }
    }
    static Node attach(EvalContextR27 c,Node original,int start,int fit,int split,int end,
                       Map<String,Object> record){
        return derive(c,original,start,fit,split,end,record,false);
    }
    // Compare every alternative with the site actually chosen by the
    // incumbent. A common miss gives no evidence in favour of switching.
    // A saved hit and a missed rescue enter with opposite signs.
    static int regret(BoardFieldR24.Ticket q,int[] labels,int pick,double[] y){
        int base=(q.masks[pick]>>>(labels[pick]-1))&1;
        Arrays.fill(y,0.);
        int differing=0;
        for(int i=0;i<K;i++)if(i!=pick){
            int delta=((q.masks[i]>>>(labels[i]-1))&1)-base;
            if(delta==0)continue;
            // Paired action difference. Do not count nine correlated
            // alternatives as nine independent issues.
            double v=delta/(double)(K-1);
            y[i]=v;y[pick]-=v;
            differing+=delta;
        }
        return differing;
    }
    static Node derive(EvalContextR27 c,Node original,int start,int fit,int split,int end,
                       Map<String,Object> record,boolean repair){
        var d=c.data;
        if(start<0||start>=fit||fit>=split||split>=end||end>c.split.trainTo||
                ReplayEvaluatorR27.allowedRowsR24(end)!=end||!valid(original)||!repair&&OP.equals(original.op))
            throw new IllegalArgumentException("PAIR_TRAIN_BOUNDARY");
        var info=new LinkedHashMap<String,Object>();
        record.put("preferenceR24",info);info.put("source","H_TRAIN");
        info.put("from",fit);info.put("vetoFrom",split);info.put("to",end);
        String source=base(original);
        int preserved=0,rescued=0,ties=0;
        if(repair)info.put("target","INCUMBENT_VS_NINE");
        var design=new Design();
        var stream=new BoardFieldR24.Stream(original,d,c.cache);
        BoardSignalR24.Clock clock=repair?new BoardSignalR24.Clock():null;
        if(repair)info.put("calendar","PRE_DRAW_PARENT_SCORE_QUANTILE");
        var b=new Basis();double[] y=new double[K],term=new double[K];
        int a=-1,r=-1,f=-1,after=0;
        double[] crosses=new double[4],norm=new double[4];
        double held=0.;
        // Resolve the two axes first, then their composition. No parameter
        // sweep over the selection tape or actual live commitments.
        var support=new BoardCalendarR24(c,fit,split,need(original),24);
        info.put("availability",support.audit());
        int expand=support.cut(1,2);
        info.put("composeFrom",expand);
        for(int t=0;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(t==expand){
                a=design.mostDistinct(-1);r=design.mostDistinct(a);
                info.put("design",design.rows);
                if(a<0||r<0||design.rows<24){info.put("state","NO_INDEPENDENT_AXES");return original;}
            }
            if(t==split){
                double gain=0.;
                for(int j=0;j<crosses.length;j++){
                    double v=crosses[j]*crosses[j]/(1.+norm[j]);
                    if(v>gain){gain=v;f=j;}
                }
                if(f<0){info.put("state","NO_INTERACTION");return original;}
                info.put("gene",code(index(source),a,r,f));
                info.put("designCross",crosses[f]);info.put("designNorm",norm[f]);
            }
            var q=stream.advance(c.labels,t,t+1<end);
            if(repair){
                if(t>0&&!d.consecutive(t,1))clock=new BoardSignalR24.Clock();
                if(q==null||stream.chosen<0||!clock.take(d.ordinals[t],clock.mass(stream.p,stream.chosen)))continue;
            }
            if(t<fit||q==null||!d.causal.label(t)||d.causal.placeholder(t))continue;
            int fence=t<expand?expand:t<split?split:end;
            if(!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(t,d.causal.before(fence)))continue;
            b.extract(q,stream.p,stream.alpha);
            if(repair){
                if(stream.chosen<0)continue;
                int contrast=regret(q,c.labels[t],stream.chosen,y);
                if(contrast>0)rescued++;
                else if(contrast<0)preserved++;
                else ties++;
            }else{
                double mean=0.;
                for(int i=0;i<K;i++){
                    int hit=(q.masks[i]>>>(c.labels[t][i]-1))&1;
                    y[i]=hit-q.mass[i];mean+=y[i]/K;
                }
                for(int i=0;i<K;i++)y[i]-=mean;
            }
            if(t<expand){design.add(b,y);continue;}
            for(int j=t<split?0:f;j<(t<split?4:f+1);j++){
                for(int i=0;i<K;i++)term[i]=b.term(a,r,j,i);
                Basis.normalize(term,0);
                double z=0.,s=0.;
                for(int i=0;i<K;i++){z+=y[i]*term[i];s+=term[i]*term[i];}
                if(t<split){crosses[j]+=z;norm[j]+=s;}
                else{
                    double beta=crosses[j]/(WIDTH+norm[j]);
                    held+=beta*(2.*z-beta*s)/K;
                    after++;
                }
            }
        }
        if(repair){
            info.put("recoverable",rescued);info.put("protected",preserved);info.put("tie",ties);
        }
        info.put("vetoN",after);info.put("vetoGain",held);
        if(after<24||!(held>0.)){info.put("state","VETO_RETAIN_NATIVE");return original;}
        // The interaction and the right to use it were decided on
        // disjoint TRAIN intervals. Only newly created formulas are
        // equipped with the causal role contest. Old genes are immutable.
        int gene=code(index(source),a,r,f)|BoardRoutingR24.MARK|(repair?BoardSignalR24.MARK:0);
        info.put("gene",gene);info.put("roleContest",repair?BoardSignalR24.ABI:"PAIRED_ROLE_ROUTING_1");
        info.put("state","DERIVED");info.put("formula",formula(gene));
        return leaf(OP,original.ints[0],original.ints[1],gene);
    }
}
