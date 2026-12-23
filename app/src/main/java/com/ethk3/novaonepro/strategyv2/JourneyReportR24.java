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
            slots.add(Arrays.asList(WIDTH[h],j.history.windows[h].count,
                    p.weight,2.*p.improvement-p.magnitude));
        }
        return Arrays.asList(ABI,stream.node.toString(),j.history.last,j.forecastCount,j.bank[0].updates,slots);
    }
    static final class Summary {
        int rows,feedback;
        final int[] lo=new int[H],hi=new int[H];
        final double[] scale=new double[H],gain=new double[H];
        void add(List<?> v){
            check(v.size()==6&&ABI.equals(v.get(0))&&v.get(1) instanceof String);
            var n=PolicyAstR27.parse((String)v.get(1));
            check(BoardProgramR24.valid(n)&&direct(n)&&n.toString().equals(v.get(1)));
            int cut=val(v,2,Integer.MAX_VALUE),predicted=val(v,3,cut+1),paid=val(v,4,predicted);
            var slots=list(v.get(5),H);
            check(slots.size()==H);
            int previous=0;
            for(int h=0;h<H;h++){
                var a=list(slots.get(h),4);
                check(a.size()==4&&val(a,0,MAX)==WIDTH[h]);
                int seen=val(a,1,Math.min(WIDTH[h],Math.max(0,cut-2)));
                check(seen>=previous&&seen-previous<=WIDTH[h]-(h==0?0:WIDTH[h-1]));
                previous=seen;
                double weight=EpochFitNoteR24.exact(a.get(2)),delta=EpochFitNoteR24.exact(a.get(3));
                check(weight>=0.&&weight<=paid+1e-8&&Math.abs(delta)<=20.*weight+1e-8);
                lo[h]=rows==0?seen:Math.min(seen,lo[h]);hi[h]=Math.max(seen,hi[h]);
                scale[h]+=weight;gain[h]+=delta;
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
        }
        out.append("\n每组三期。各窗口有重叠。开奖后比较两份事前预测，按原始与修正后整盘平方误差之差加权，正值代表误差降低。仅计训练，不计胜率。");
    }
}
