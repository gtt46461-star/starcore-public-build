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
    static final String PAIRS="jointK3FitR24";
    static List<Object> record(BoardEpochR24 model){
        var q=model.choice;
        if(!q.ledger.pending.isEmpty()||q.ledger.received!=model.forecasts||
                q.ledger.reordered!=model.filter.reordered)throw new IllegalStateException("R24_K3_OPEN_FIT");
        var entries=new ArrayList<Object>();
        for(int h=0;h<BoardChoiceR24.REF;h++)entries.add(Arrays.asList(q.changes[h],q.won[h],q.lost[h]));
        return Arrays.asList(BoardChoiceR24.ABI,model.forecasts,q.moved,q.better,q.worse,values(q.applied),entries);
    }
    static void publish(Map<String,Object> note,Object studies){
        if(!(studies instanceof List))return;
        var records=new ArrayList<Object>();var paired=new ArrayList<Object>();
        for(Object item:(List<?>)studies){
            var trial=row(item);
            if(!trial.containsKey(KEY)||!"PROPOSED".equals(trial.get("state"))||trial.get("policy")==null)continue;
            check("H_TRAIN".equals(trial.get("scope"))&&BoardEpochR24.kind(String.valueOf(trial.get("domain")))&&
                    "I06".equals(trial.get("family"))&&count(trial,"positions",1023)==1023&&
                    Boolean.FALSE.equals(trial.get("independent"))&&Boolean.FALSE.equals(trial.get("formal")));
            var m=list(trial.get(KEY),6);
            check(val(m,1,10000)==count(trial,"assignmentFit",10000));
            if(BoardChoiceR24.OP.equals(trial.get("domain"))){
                var keys=list(trial.get(PAIRS),7);
                check(val(keys,1,10000)==val(m,1,10000));
                paired.add(keys);
            }else check(!trial.containsKey(PAIRS));
            records.add(m);
        }
        if(!records.isEmpty())note.put(KEY,records);
        if(!paired.isEmpty())note.put(PAIRS,paired);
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
    static void compare(StringBuilder out,Map<String,Object> m,int proposals,int fit){
        if(!m.containsKey(PAIRS)){check(fit==0&&proposals==0);return;}
        var records=list(m.get(PAIRS),proposals);check(proposals>0&&records.size()==proposals);
        int n=0,total=0,win=0,loss=0;
        var applied=new double[EpochFilterR24.N];var changed=new int[BoardChoiceR24.REF];
        var good=changed.clone();var bad=changed.clone();
        for(Object obj:records){
            var z=list(obj,7);check(z.size()==7&&BoardChoiceR24.ABI.equals(z.get(0)));
            int rows=val(z,1,10000),moved=val(z,2,10*rows),won=val(z,3,moved),lost=val(z,4,moved-won);
            n+=rows;total+=moved;win+=won;loss+=lost;
            add(z.get(5),rows,applied);
            var bySource=list(z.get(6),changed.length);check(bySource.size()==changed.length);
            for(int j=0;j<changed.length;j++){
                var item=list(bySource.get(j),3);check(item.size()==3);
                int d=val(item,0,rows*10),a=val(item,1,d),b=val(item,2,d-a);
                changed[j]+=d;good[j]+=a;bad[j]+=b;
            }
        }
        check(n==fit);
        out.append("\n三号码对照 · ").append(n).append(" 期 · 十位逐位比较");
        if(n==0)return;
        out.append("\n重新组合 ").append(total).append(" 个位置 · 多中 ").append(win)
            .append(" · 少中 ").append(loss).append(" · 持平 ").append(total-win-loss);
        out.append("\n以下是各来源单独对照原组合的净变化和实际分配权重");
        String[] names={"10 期","100 期","1,000 期","4,096 期","跨期迁移","片段检索"};
        for(int j=0;j<changed.length;j++){
            out.append("\n").append(names[j]).append(" · 改组 ").append(changed[j]).append(" · 净中 ");
            if(good[j]>bad[j])out.append("+");
            out.append(good[j]-bad[j]).append(" · ").append(percent(applied[j],n));
        }
        out.append("\n保留原分配 ").append(percent(applied[BoardChoiceR24.REF],n));
        out.append("\n仅作训练对照，十个位置不计十次出手，各来源不可相加。");
    }
}
