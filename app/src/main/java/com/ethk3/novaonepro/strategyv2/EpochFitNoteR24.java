package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardEpochR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardTurnR24.val;

/** Input to the generation research sheet, never a live eligibility flag. */
final class EpochFitNoteR24 {
    static final String KEY="jointEpochFitR24";
    private EpochFitNoteR24(){}
    static List<Double> values(double[] raw){
        var list=new ArrayList<Double>();for(double x:raw)list.add(x);return list;
    }
    static List<Object> report(BoardEpochR24 model){
        var f=model.filter;
        if(!f.pending.isEmpty()||f.received!=model.forecasts)
            throw new IllegalStateException("R24_EPOCH_OPEN_FIT");
        return Arrays.asList(ABI,model.forecasts,f.reordered,values(model.total),values(model.clock),model.evidence);
    }
    static double exact(Object x){
        check(x instanceof Number);double v=((Number)x).doubleValue();check(Double.isFinite(v));return v;
    }
    static void add(Object raw,int n,double[] sums){
        List<?> xs=list(raw,sums.length);check(xs.size()==sums.length);
        double total=0.;
        for(int h=0;h<sums.length;h++){
            double x=exact(xs.get(h));check(x>=0.&&x<=n+1e-8);
            sums[h]+=x;total+=x;
        }
        check(Math.abs(total-n)<=1e-9*Math.max(n,1));
    }
    static void publish(Map<String,Object> note,Object studies){
        if(!(studies instanceof List))return;
        var records=new ArrayList<Object>();
        for(Object item:(List<?>)studies){
            var trial=row(item);
            if(!trial.containsKey(KEY)||!"PROPOSED".equals(trial.get("state"))||trial.get("policy")==null)continue;
            check("H_TRAIN".equals(trial.get("scope"))&&OP.equals(trial.get("domain"))&&
                    "I06".equals(trial.get("family"))&&count(trial,"positions",1023)==1023&&
                    Boolean.FALSE.equals(trial.get("independent"))&&Boolean.FALSE.equals(trial.get("formal")));
            var m=list(trial.get(KEY),6);
            check(val(m,1,10000)==count(trial,"assignmentFit",10000));
            records.add(m);
        }
        if(!records.isEmpty())note.put(KEY,records);
    }
    static String percent(double x,int count){return String.format(Locale.ROOT,"%.1f%%",100.*x/count);}
    static void append(StringBuilder out,Map<String,Object> m,int proposals,int fit){
        if(!m.containsKey(KEY)){check(fit==0&&proposals==0);return;}
        var entries=list(m.get(KEY),proposals);check(proposals>0&&entries.size()==proposals);
        var raw=new double[EpochFilterR24.N];var clock=new double[EpochFilterR24.H];
        int n=0,holes=0;double evidence=0.;
        for(Object item:entries){
            var v=list(item,6);check(v.size()==6&&ABI.equals(v.get(0)));
            int size=val(v,1,10000);
            holes+=val(v,2,size);n+=size;
            add(v.get(3),size,raw);add(v.get(4),size,clock);
            double gain=exact(v.get(5));check(gain<=size*StrictMath.log(90.)+1e-8);
            evidence+=gain;
        }
        check(n==fit);
        out.append("\n在线分段 · 训练反馈 ").append(n).append(" 期次 · 越过待结期先到 ").append(holes).append(" 次");
        if(n==0)return;
        out.append("\n预测来源平均权重");
        String[] names={"10 期","100 期","1,000 期","4,096 期","跨期迁移","片段检索","均匀基准"};
        for(int i=0;i<raw.length;i++){
            out.append((i%3)==0?"\n":"  ").append(names[i]).append(" ").append(percent(raw[i],n));
        }
        out.append("\n分段半衰期权重");
        for(int i=0;i<clock.length;i++)out.append((i%2)==0?"\n":"  ").append(names[i]).append(" ").append(percent(clock[i],n));
        out.append(String.format(Locale.ROOT,"\n整期平均对数似然比 %+.5f · 正值优于均匀基准，仅限训练段",evidence/n));
    }
}
