package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;

/** A historical control, never authority. Freeze the original selector on
 * development, calibrate the selected event, then evaluate it on two distinct
 * later horizons. Persist scores so a cached comparison needs no second look. */
final class FoldStudyR35 {
    static final String ABI="R35_ORDERED_ACT_PLATT_1";
    private FoldStudyR35(){}
    static void require(boolean ok,String reason){
        if(!ok)throw new IllegalStateException("R35_FOLD_"+reason);
    }
    static final class Metric {
        private final int[] n=new int[10],hits=new int[10];
        private final double[] total=new double[10];
        private double brier,constant,nll;
        int size,correct;
        void add(double p,double actual,int y){
            require(Double.isFinite(p)&&p>=0&&p<=1&&Double.isFinite(actual)&&actual>=0&&actual<=1
                    &&(y==0||y==1),"INVALID_PROBABILITY");
            int k=Math.min(9,(int)(10*p));
            n[k]++;total[k]+=p;hits[k]+=y;size++;correct+=y;
            brier+=(p-y)*(p-y);constant+=(StatsR27.BASE-y)*(StatsR27.BASE-y);
            nll-=Math.log(Math.max(1e-12,actual));
        }
        double ece(){
            double e=0;
            for(int k=0;k<n.length;k++)e+=Math.abs(total[k]-hits[k]);
            return size==0?Double.NaN:e/size;
        }
        double gap(){return size==0?Double.NaN:(brier-constant)/size;}
        Map<String,Object> report(){
            var out=new LinkedHashMap<String,Object>();
            out.put("rows",size);out.put("hits",correct);
            out.put("ece",size==0?null:ece());out.put("brier",size==0?null:brier/size);
            out.put("constantBrier",size==0?null:constant/size);out.put("nll10",size==0?null:nll/size);
            var bins=new ArrayList<Object>();
            for(int k=0;k<10;k++)bins.add(Arrays.asList(n[k],total[k],hits[k]));
            out.put("bins",bins);
            return out;
        }
    }
    /** Raw p never changes a K3 here. Only declared actions may train the
     * ACT calibrator. A missing support count cannot silently produce p=0. */
    static final class Fit {
        final int available;
        final double[] ab;
        final String proof;
        Fit(ReplayDatasetR27 d,SplitR27 s,ReplayEvaluatorR27.Trace t){
            List<CalibrationRowsR27.Row> rows=new ArrayList<>();
            StringBuilder key=new StringBuilder(ABI);
            for(int i=s.selectTo;i<s.calibrationTo;i++){
                if((i&63)==0)CooperativeContinuationR26.poll();
                if(t.skipped[i]||!t.act[i])continue;
                require(s.eligible(d,i,1),"CALIBRATION_OVERLAP");
                double p=t.pHit[i];
                require(p>=0&&p<=1&&(t.hit[i]==0||t.hit[i]==1),"CALIBRATION_DOMAIN");
                rows.add(new CalibrationRowsR27.Row(d.issues[i],"REPLAY",0,0,p,t.hit[i],t.at(i),true,true,d.ordinals[i]));
                key.append('|').append(d.ordinals[i]).append(':').append(t.at(i)).append(':')
                        .append(t.k3[i*3]).append(',').append(t.k3[i*3+1]).append(',').append(t.k3[i*3+2])
                        .append(':').append(Double.toHexString(p)).append(':').append(t.hit[i]);
            }
            available=rows.size();proof=StatsR27.sha256(key.toString());
            ab=available>=CalibrationRowsR27.FIT?CalibrationRowsR27.platt(rows):null;
            if(ab!=null)require(Double.isFinite(ab[0])&&Double.isFinite(ab[1]),"FIT_NONFINITE");
        }
        double adjust(double p){return CalibrationRowsR27.sigmoid(ab[0]*p+ab[1]);}
    }
    static final class Score {
        int scheduled,unavailable;
        final Metric valid=new Metric(),act=new Metric(),hold=new Metric(),calibrated=new Metric();
        Score(ReplayEvaluatorR27.Trace t,int from,int to,Fit fit){
            scheduled=to-from;
            for(int i=from;i<to;i++){
                if((i&63)==0)CooperativeContinuationR26.poll();
                if(t.skipped[i]){unavailable++;continue;}
                double p=t.pHit[i],observed=t.pActual[i];
                valid.add(p,observed,t.hit[i]);
                if(t.act[i]){
                    act.add(p,observed,t.hit[i]);
                    if(fit!=null&&fit.ab!=null)calibrated.add(fit.adjust(p),observed,t.hit[i]);
                }else hold.add(p,observed,t.hit[i]);
            }
            require(act.size+hold.size+unavailable==scheduled,"DENOMINATOR");
        }
        Map<String,Object> report(){
            var out=new LinkedHashMap<String,Object>();
            out.put("scheduled",scheduled);out.put("skipped",unavailable);
            out.put("valid",valid.report());out.put("act",act.report());out.put("hold",hold.report());
            out.put("actRecalibrated",calibrated.report());return out;
        }
    }
    private static void row(ReplayDatasetR27 d,SplitR27 s,ReplayEvaluatorR27.Trace t,int i){
        if(t.skipped[i])return;
        int pos=t.at(i),a=1+t.k3[i*3],b=1+t.k3[i*3+1],c=1+t.k3[i*3+2];
        require(s.eligible(d,i,1)&&pos>=1&&pos<=10&&1<=a&&a<b&&b<c&&c<=10,"ROW");
        int actual=d.draws[i][pos-1],hit=actual==a||actual==b||actual==c?1:0;
        require(hit==t.hit[i]&&t.pHit[i]>=0&&t.pHit[i]<=1&&t.pActual[i]>=0&&t.pActual[i]<=1,"OUTCOME");
    }
    // Called before the first row of each new fold is evaluated. In
    // particular no holdout hit can enter the selector or its lock.
    static final class Clock {
        final ReplayDatasetR27 d;
        final SplitR27 s;
        final ReplayEvaluatorR27.Trace t;
        private Fit calibration;
        Clock(ReplayDatasetR27 d,SplitR27 s,ReplayEvaluatorR27.Trace t){
            this.d=d;this.s=s;this.t=t;
            t.foldStartR35=s.selectTo;t.foldCutR35=s.calibrationTo;
        }
        void before(int row){
            if(row==s.calibrationTo)calibration=new Fit(d,s,t);
            if(row==s.holdoutFrom){
                require(calibration!=null&&t.foldLockR35==null,"ORDER");
                t.foldLockR35=lock(t,s,calibration,new Score(t,s.calibrationTo,s.holdoutFrom,calibration));
            }
        }
    }
    private static String lock(ReplayEvaluatorR27.Trace t,SplitR27 s,Fit fitted,Score choice){
        return StatsR27.sha256(ABI+"|"+s.describe()+"|"+t.position+"|"+Double.toHexString(t.temperature)+"|"+
                fitted.proof+"|"+encode(t,s.holdoutFrom)+"|"+decision(choice)+"|"+calibrationChoice(fitted,choice));
    }
    private static String calibrationChoice(Fit fitted,Score independent){
        if(fitted.ab==null)return "WAIT_ACT_CALIBRATION";
        if(independent.act.size==0)return "WAIT_INDEPENDENT_ACTION";
        return independent.calibrated.gap()<=independent.act.gap()?"RETEST_ON_FUTURE":"REJECT_DEVELOPMENT";
    }
    static final class Review {
        final Fit fitted;
        final Score independent,sealed;
        final String decision;
        final Map<String,Object> report=new LinkedHashMap<>();
        Review(ReplayDatasetR27 d,SplitR27 s,ReplayEvaluatorR27.Trace t){
            require(s.isolated()&&s.holdoutAvailable&&t.foldStartR35==s.selectTo&&t.foldCutR35==s.calibrationTo
                    &&t.to==s.holdoutTo&&t.u.length==d.size(),"BOUNDARY");
            for(int i=s.selectTo;i<s.holdoutTo;i++)row(d,s,t,i);
            fitted=new Fit(d,s,t);
            independent=new Score(t,s.calibrationTo,s.holdoutFrom,fitted);
            require(lock(t,s,fitted,independent).equals(t.foldLockR35),"SELECTION_CHANGED");
            String recalibration=calibrationChoice(fitted,independent);
            decision=decision(independent);
            sealed=new Score(t,s.holdoutFrom,s.holdoutTo,fitted);
            report.put("selectionLock",t.foldLockR35);
            report.put("protocol",ABI);report.put("split",s.describe());report.put("fitSource","H_CALIBRATE_ACT");
            report.put("fitRows",fitted.available);report.put("fitHash",fitted.proof);
            report.put("platt",fitted.ab==null?null:Arrays.asList(fitted.ab[0],fitted.ab[1]));
            report.put("independent",independent.report());report.put("sealed",sealed.report());
            report.put("recalibration",recalibration);
            report.put("decision",decision);report.put("futureEvidence",false);
        }
    }
    static String decision(Score independent){
        if(independent.act.size==0)return "WAIT_INDEPENDENT_ACTION";
        if(100L*independent.act.size<15L*independent.scheduled)return "INDEPENDENT_COVERAGE_LT_15";
        if(independent.valid.gap()>SuccessiveHalvingR27.BRIER_SLACK)return "INDEPENDENT_ALL_BRIER";
        if(independent.act.gap()>SuccessiveHalvingR27.BRIER_SLACK)return "INDEPENDENT_ACT_BRIER";
        // A poor candidate recalibration is rejected on its own. Neither
        // version changes which triples were issued, or inherits a certificate.
        return "RETAIN_FROZEN_SELECTOR";
    }
    /** Preserve the original raw ACT/HOLD trace, plus the distinct
     * calibration and independent windows. No confirmation replay is needed
     * to reopen a previous parent. Skipped rows never carry invented values. */
    static String encode(ReplayEvaluatorR27.Trace t,int end){
        try{
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();
            try(DataOutputStream out=new DataOutputStream(buffer)){
                out.writeUTF(ABI);out.writeInt(t.foldStartR35);out.writeInt(t.foldCutR35);out.writeInt(end);
                for(int i=t.foldStartR35;i<end;i++){
                    if(t.skipped[i]){out.writeByte(0);continue;}
                    out.writeByte(t.at(i));out.writeBoolean(t.act[i]);out.writeByte(t.hit[i]);
                    for(int k=0;k<3;k++)out.writeByte(t.k3[i*3+k]);
                    out.writeDouble(t.pHit[i]);out.writeDouble(t.pActual[i]);
                }
            }
            return Base64.getEncoder().encodeToString(buffer.toByteArray());
        }catch(IOException impossible){throw new AssertionError(impossible);}
    }
    static void restore(ReplayEvaluatorR27.Trace t,String value){
        require(value!=null&&value.length()<=128L+32L*t.from,"WIRE_LENGTH");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(value)))){
            require(ABI.equals(in.readUTF()),"PROTOCOL");
            t.foldStartR35=in.readInt();t.foldCutR35=in.readInt();
            require(t.foldStartR35>=0&&t.foldStartR35<t.foldCutR35&&t.foldCutR35<t.from&&t.from==in.readInt(),"RANGE");
            for(int i=t.foldStartR35;i<t.from;i++){
                int p=in.readUnsignedByte();
                if(p==0)continue;
                if(t.position==0)t.bind(i,p);else require(t.position==p,"POSITION");
                t.skipped[i]=false;t.act[i]=in.readBoolean();t.hit[i]=in.readByte();
                for(int k=0;k<3;k++)t.k3[i*3+k]=in.readUnsignedByte();
                t.pHit[i]=in.readDouble();t.pActual[i]=in.readDouble();
                t.u[i]=t.act[i]?t.hit[i]-StatsR27.BASE:0;
            }
            require(in.read()==-1&&encode(t,t.from).equals(value),"NONCANONICAL");
        }catch(IOException err){throw new IllegalStateException("R35_FOLD_ENCODING",err);}
    }
}
