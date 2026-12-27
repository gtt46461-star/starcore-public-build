package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LineageContrastR24.*;

/** Prospectively fixed vetoes on the one original 720-opportunity look.
 * Never split the inference budget into new looks. Four calendar strata
 * can veto a reversal, never rescue the original paired test. */
final class LineageRiskR35 {
    static final String KEY="pairedRiskR35";
    static final int PERIODS=4,LENGTH=WINDOW/PERIODS;
    private final int[] hits=new int[PERIODS],acts=new int[PERIODS],labels=new int[WINDOW];
    private final double[] prob=new double[WINDOW];
    private int seen,missing,n;
    private double low=1,high,loss,reference;
    static Map<String,Object> contract(){
        var m=new LinkedHashMap<String,Object>();
        m.put("version","R35_LINEAGE_720_ONE_LOOK_1");
        m.put("fixedStrata",PERIODS);m.put("period",LENGTH);
        m.put("exposure","ACT_ON_CALENDAR");m.put("temporalVeto","NO_EMPTY_OR_REVERSED_STRATUM");
        m.put("calibration","FROZEN_CHILD_K3_ACT_ONLY_WIDTH_AND_MASS");
        m.put("bins",GateV2R29.BINS);m.put("minBin",GateV2R29.MIN_BIN_SUPPORT);
        m.put("minimum",GateV2R29.MIN_VALIDATION_ACTS);m.put("support",GateV2R29.MIN_SUPPORTED_MASS);
        m.put("maxEce",CertificateGateR27.MAX_ECE);m.put("reference",StatsR27.BASE);
        m.put("discrimination","NONCONSTANT_AND_POSITIVE_BSS");
        return m;
    }
    void add(Object value){
        if(seen>=WINDOW)throw new IllegalStateException("R35_LINEAGE_ENDPOINT");
        int block=seen++/LENGTH;
        if(value instanceof String){missing++;return;}
        var arm=(Arm)value;
        if(!arm.act())return;
        labels[n]=arm.outcome;prob[n]=arm.probability;n++;
        hits[block]+=arm.outcome;acts[block]++;
        low=Math.min(low,arm.probability);high=Math.max(high,arm.probability);
        double error=arm.probability-arm.outcome,base=StatsR27.BASE-arm.outcome;
        loss+=error*error;reference+=base*base;
    }
    static final class Pair {
        final int[] gain=new int[PERIODS],joint=new int[PERIODS],wins=new int[PERIODS];
        private int seen,missing;
        void add(Object child,Object comparator){
            if(seen>=WINDOW)throw new IllegalStateException("R35_PAIR_ENDPOINT");
            int block=seen++/LENGTH;
            if(child instanceof String||comparator instanceof String){missing++;return;}
            Arm a=(Arm)child,b=(Arm)comparator;
            gain[block]+=a.tenths()-b.tenths();
            if(a.act()&&b.act()){joint[block]++;wins[block]+=a.outcome-b.outcome;}
        }
        boolean assess(Map<String,Object> out){
            boolean stable=seen==WINDOW&&missing==0;
            for(int j=0;j<PERIODS;j++)stable&=joint[j]>0&&gain[j]>0&&wins[j]>0;
            out.put("calendarGainTenthsByPeriod",gain);
            out.put("matchedActsByPeriod",joint);out.put("matchedNetHitsByPeriod",wins);
            out.put("periodsStable",stable);
            return stable;
        }
    }
    /** Equal-count bins on frozen masses. Never split an equal-mass
     * cluster by the outcome, original ordinal or late arrival time. */
    private double equalMass(){
        Integer[] order=new Integer[n];
        for(int i=0;i<n;i++)order[i]=i;
        Arrays.sort(order,Comparator.comparingDouble(i->prob[i]));
        double weighted=0;int start=0;
        for(int b=1;b<=GateV2R29.BINS&&start<n;b++){
            int end=(n*b+GateV2R29.BINS-1)/GateV2R29.BINS;
            if(end<=start)continue;
            while(end<n&&prob[order[end-1]]==prob[order[end]])end++;
            double error=0;
            for(int k=start;k<end;k++)error+=prob[order[k]]-labels[order[k]];
            weighted+=Math.abs(error);
            start=end;
        }
        return weighted/n;
    }
    boolean assess(Map<String,Object> doc,boolean paired,boolean guarded){
        var m=new LinkedHashMap<String,Object>();
        doc.put(KEY,m);m.put("counts",acts);m.put("hits",hits);
        m.put("opportunities",seen);m.put("missing",missing);m.put("act",n);
        m.put("coverage",n/(double)WINDOW);m.put("target",.30);
        var veto=new ArrayList<String>();
        if(!guarded)veto.add("NO_PREREGISTERED_CALIBRATION");
        if(seen!=WINDOW||missing>0)veto.add("INCOMPLETE_CHILD");
        var calibration=GateV2R29.calibration(prob,labels,n);
        Double mass=n>0?equalMass():null;
        m.put("equalWidth",calibration.json());m.put("equalMassEce",mass);
        if(!"PASS".equals(calibration.status)||mass==null||mass>CertificateGateR27.MAX_ECE)
            veto.add("CHILD_CALIBRATION");
        if(n==0||low>=high)veto.add("CONSTANT_FORECAST");
        if(!(reference>0&&loss<reference))veto.add("NO_BRIER_GAIN");
        if(!paired)veto.add("TIME_BLOCK_REVERSAL_OR_GAP");
        m.put("brier",n>0?loss/n:null);m.put("referenceBrier",n>0?reference/n:null);
        m.put("bss",reference>0?1-loss/reference:null);
        m.put("veto",veto);m.put("supported",veto.isEmpty());
        return veto.isEmpty();
    }
}
