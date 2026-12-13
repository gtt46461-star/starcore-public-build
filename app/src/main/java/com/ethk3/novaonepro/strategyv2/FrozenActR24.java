package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** R13. Binary K3 event calibration learned only from actual training
 * actions. No change to the parent's ranking, temperature or ACT decision.
 * Evaluate the frozen monotone map only within its supported probability
 * range. Q05 maintains its independent rolling protocol. */
final class FrozenActR24 {
    static final String KEY="trainingCalibrationR24";
    static final class Domain{
        final long[] n=new long[10],hits=new long[10];
        final double[] p=new double[10];
        double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
        int supported;
        Domain(){Arrays.fill(p,Double.NaN);}
        static int bin(double mass){
            check(mass>=0&&mass<=1,"CAL_MASS");return Math.min(9,(int)(mass*10));
        }
        void fit(EvalContextR27 c,ReplayEvaluatorR27.Trace t){
            check(t.from==c.split.trainFrom&&t.to==c.split.selectTo&&c.split.trainTo<=c.split.selectFrom,"TRAIN_WINDOW");
            for(int i=c.split.trainFrom;i<c.split.trainTo;i++){
                if((i&63)==0)CooperativeContinuationR26.poll();
                if(t.skipped[i]||!t.act[i])continue;
                check(t.hit[i]==0||t.hit[i]==1,"TRAIN_EVENT");
                int b=bin(t.pHit[i]);n[b]++;hits[b]+=t.hit[i];
                low=Math.min(low,t.pHit[i]);high=Math.max(high,t.pHit[i]);
            }
            // Weighted isotonic regression. Pools never confer support
            // on a sparse cell, including cells between two valid pools.
            int groups=0;
            int[] first=new int[10],last=new int[10];
            long[] w=new long[10],y=new long[10];
            for(int i=0;i<10;i++)if(n[i]>=20){
                supported+=n[i];
                first[groups]=last[groups]=i;w[groups]=n[i];y[groups]=hits[i];groups++;
                while(groups>=2){
                    int b=groups-1,a=b-1;
                    if(y[a]*w[b]<=y[b]*w[a])break;
                    last[a]=last[b];w[a]+=w[b];y[a]+=y[b];groups--;
                }
            }
            for(int g=0;g<groups;g++)for(int j=first[g];j<=last[g];j++)if(n[j]>=20)p[j]=(double)y[g]/w[g];
        }
        String reject(double mass){
            int i=bin(mass);
            if(supported<200)return "TRAIN_SUPPORT_BELOW_200";
            if(mass<low||mass>high)return "OUTSIDE_TRAIN_RANGE";
            return n[i]<20?"TRAIN_BIN_BELOW_20":null;
        }
        Map<String,Object> frozen(EvalContextR27 c,ReplayEvaluatorR27.Trace t,String parent){
            Map<String,Object> record=new LinkedHashMap<>();
            record.put("method","WEIGHTED_ISOTONIC_TRAIN_ACT_K3_1");
            record.put("trainFrom",c.data.ordinals[c.split.trainFrom]);
            record.put("trainThrough",c.data.ordinals[c.split.trainTo-1]);
            record.put("position",t.position);record.put("parent",parent);
            record.put("fittedTemperature",t.temperature);
            record.put("trainingSupported",supported);
            record.put("minTrainingMass",Double.isFinite(low)?low:null);record.put("maxTrainingMass",Double.isFinite(high)?high:null);
            List<Object> bins=new ArrayList<>();
            for(int i=0;i<10;i++)bins.add(Arrays.asList(n[i],hits[i],Double.isFinite(p[i])&&supported>=200?p[i]:null));
            record.put("trainingBins",bins);
            record.put("status",supported<200?"INSUFFICIENT_TRAIN_SUPPORT":"FROZEN");
            record.put("frozenHash",StatsR27.sha256(JsonR27.write(record)));
            return record;
        }
    }
    static Map<String,Object> fit(PolicySpecR27 parent,EvalContextR27 c,ReplayEvaluatorR27.Trace t){
        Domain d=new Domain();d.fit(c,t);
        Map<String,Object> m=d.frozen(c,t,parent.policyHash());
        Map<String,Integer> refused=new TreeMap<>();
        double raw=0,adjusted=0,baseline=0;
        int paired=0;
        for(int i=c.split.selectFrom;i<c.split.selectTo;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(t.skipped[i]||!t.act[i])continue;
            double x=t.pHit[i];String reason=d.reject(x);
            if(reason!=null){refused.put(reason,refused.getOrDefault(reason,0)+1);continue;}
            double p=d.p[Domain.bin(x)],y=t.hit[i];
            raw+=(x-y)*(x-y);adjusted+=(p-y)*(p-y);baseline+=(.3-y)*(.3-y);paired++;
        }
        m.put("pairedActions",paired);m.put("outside",refused);
        m.put("rawBrier",paired>0?raw/paired:null);m.put("calibratedBrier",paired>0?adjusted/paired:null);
        m.put("baselineBrier",paired>0?baseline/paired:null);
        m.put("rawBSS",baseline>0?1-raw/baseline:null);m.put("calibratedBSS",baseline>0?1-adjusted/baseline:null);
        m.put("fitUse","TRAIN_ONLY");m.put("scoreUse","SELECT_SAME_ACTS");
        return m;
    }
    static void attach(Map<String,Object> frame,PolicySpecR27 p,EvalContextR27 c,ReplayEvaluatorR27.Trace t){
        frame.put(KEY,fit(p,c,t));frame.put("actOwnerSpecR24",p.fullJson());
    }
    static void reopen(Map<?,?> frame,EvalContextR27 c,long revision){
        check(frame.get("actOwnerSpecR24") instanceof String,"ACT_SPEC");
        PolicySpecR27 p=PolicySpecR27.parse((String)frame.get("actOwnerSpecR24"));
        equal(p.policyHash(),frame.get("parentHash"),"ACT_PROGRAM");
        ReplayEvaluatorR27.Trace trace=FusionStudyR30R1.trace(p,c);
        equal(JsonR27.write(ActLedgerR24.create(p,c,trace,revision)),JsonR27.write(frame.get(ActLedgerR24.KEY)),"ACT_REPLAY");
        equal(JsonR27.write(fit(p,c,trace)),JsonR27.write(frame.get(KEY)),"TRAIN_SUPPORT_MAP");
    }
}
