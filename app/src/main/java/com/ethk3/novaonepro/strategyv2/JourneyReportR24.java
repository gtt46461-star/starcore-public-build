package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardTurnR24.val;

/** Read back what was available at the fitting cut. A training input
 * observation counts one whole ordered pair, not its one hundred cells.
 * No conversion into actions or qualification is defined here. */
final class JourneyReportR24 {
    private JourneyReportR24(){}
    static List<Object> record(BoardFieldR24.Stream stream){
        var j=stream.journey;
        var slots=new ArrayList<Object>();
        for(int h=0;h<H;h++){
            var p=j.bank[h];
            if(p.updates!=j.bank[0].updates)throw new IllegalStateException("R24_PARTIAL_MOTION");
            var x=new ArrayList<Object>(Arrays.asList(WIDTH[h],j.history.windows[h].count,
                    p.weight,2.*p.improvement-p.magnitude));
            var a=p.credit;
            if(a!=null){
                x.add(a.proposed);x.add(a.applied);x.add(2.*a.product-a.energy);
            }
            slots.add(x);
        }
        return Arrays.asList(j.path==null?ABI:BoardScalePathR24.VERSION,stream.node.toString(),j.history.last,j.forecastCount,j.bank[0].updates,slots);
    }
    static final class Summary {
        int rows,feedback,pathRows;
        final int[] proposed=new int[H],used=new int[H];
        final double[] alternatives=new double[H],exposure=new double[H];
        final int[] lo=new int[H],hi=new int[H];
        final double[] scale=new double[H],gain=new double[H];
        void add(List<?> v){
            check(v.size()==6&&v.get(1) instanceof String);
            var n=PolicyAstR27.parse((String)v.get(1));
            check(BoardProgramR24.valid(n)&&direct(n)&&n.toString().equals(v.get(1)));
            boolean path=BoardScalePathR24.active(n);
            check((path?BoardScalePathR24.VERSION:ABI).equals(v.get(0)));
            if(path)pathRows++;
            int cut=val(v,2,Integer.MAX_VALUE-1),predicted=val(v,3,cut+1),paid=val(v,4,predicted);
            var slots=list(v.get(5),H);
            check(slots.size()==H);
            int previous=0;
            for(int h=0;h<H;h++){
                var a=list(slots.get(h),path?7:4);
                check(a.size()==(path?7:4)&&val(a,0,MAX)==WIDTH[h]);
                int seen=val(a,1,Math.min(WIDTH[h],Math.max(0,cut-2)));
                check(seen>=previous&&seen-previous<=WIDTH[h]-(h==0?0:WIDTH[h-1]));
                previous=seen;
                double weight=EpochFitNoteR24.exact(a.get(2)),delta=EpochFitNoteR24.exact(a.get(3));
                check(weight>=0.&&weight<=paid+1e-8&&Math.abs(delta)<=20.*weight+1e-8);
                lo[h]=rows==0?seen:Math.min(seen,lo[h]);hi[h]=Math.max(seen,hi[h]);
                scale[h]+=weight;gain[h]+=delta;
                if(path){
                    int full=val(a,4,paid),taken=val(a,5,full);
                    double paired=EpochFitNoteR24.exact(a.get(6));
                    check(Math.abs(paired)<=20.*weight+1e-8);
                    if(full==0)check(paired==0.);
                    if(taken==0)check(delta==0.);
                    proposed[h]+=full;used[h]+=taken;
                    alternatives[h]+=paired;exposure[h]+=weight;
                }
            }
            rows++;feedback+=paid;
        }
    }
    static void publish(Map<String,Object> note,Object studies){
        if(!(studies instanceof List))return;
        var records=new ArrayList<Object>();var summary=new Summary();
        for(Object x:(List<?>)studies){
            var m=row(x);
            if(!m.containsKey(KEY)||!"PROPOSED".equals(m.get("state"))||m.get("policy")==null)continue;
            check("H_TRAIN".equals(m.get("scope"))&&count(m,"positions",1023)==1023&&
                    Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(m.get("independent")));
            var v=list(m.get(KEY),6);summary.add(v);
            var program=PolicyAstR27.parse((String)m.get("program"));
            check(BoardProgramR24.valid(program)&&direct(program)&&
                    BoardProgramR24.underlying(program).toString().equals(v.get(1))&&
                    v.get(1).equals(row(m.get(BoardRaceR24.KEY)).get("selected")));
            records.add(v);
        }
        if(!records.isEmpty())note.put(KEY,records);
    }
    static void compared(StringBuilder out,Summary s){
        check(s.rows>0&&s.rows==s.pathRows);
        out.append("\n跨窗对照 · 已用修正次数 / 可比较次数");
        for(int h=0;h<H;h++){
            out.append("\n近 ").append(WIDTH[h]).append(" 期 · 有效迁移 ").append(s.lo[h]);
            if(s.lo[h]!=s.hi[h])out.append(" 至 ").append(s.hi[h]);
            out.append(" 组 · ").append(s.used[h]).append(" / ").append(s.proposed[h]);
            if(s.exposure[h]>0.)out.append(String.format(Locale.ROOT,"\n误差改善 %+.6f · 若全用 %+.6f",
                    s.gain[h]/s.exposure[h],s.alternatives[h]/s.exposure[h]));
        }
    }
    static void append(StringBuilder out,Map<String,Object> note){
        if(!note.containsKey(KEY))return;
        check(note.get(KEY) instanceof List);
        var s=new Summary();
        for(Object x:(List<?>)note.get(KEY))s.add(list(x,6));
        check(s.rows>0);
        out.append("\n整盘迁移 · 历史提案 ").append(s.rows).append(" 条 · 十位共同反馈 ").append(s.feedback)
                .append(" 期次\n按号码追踪十个位置，比较去向、先后次序、同步和后续迁移。");
        for(int h=0;h<H;h++){
            out.append("\n近 ").append(WIDTH[h]).append(" 期 · 有效迁移 ").append(s.lo[h]);
            if(s.lo[h]!=s.hi[h])out.append(" 至 ").append(s.hi[h]);
            out.append(" 组");
            if(s.scale[h]>0.)out.append(" · 误差改善 ").append(String.format(Locale.ROOT,"%+.6f",s.gain[h]/s.scale[h]));
            if(s.pathRows>0&&!note.containsKey(BoardScaleTrialR24.KEY)){
                out.append("\n跨窗对照 · 已用 ").append(s.used[h]).append(" / 可比较 ").append(s.proposed[h]);
                if(s.exposure[h]>0.)out.append(" · 若全用 ").append(String.format(Locale.ROOT,"%+.6f",s.alternatives[h]/s.exposure[h]));
            }
        }
        out.append("\n每组三期，重叠窗口不能相加。跨窗计算先分近期和较早两段，遇缺期不拼接。开奖后比较两份事前预测，按原始与修正后整盘平方误差之差加权，正值代表误差降低。仅计训练，不计胜率。");
    }
}
