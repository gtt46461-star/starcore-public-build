package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardGrowthR24.Proposal;
import static com.ethk3.novaonepro.strategyv2.BoardActionPairR24.Window;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Isolate the contribution of a whole-board posterior. Same axes, same
 * dates and deployment cadence, but the reference has no spectrum state.
 * Each arm learns separately. The two comparisons live entirely in TRAIN.
 */
final class BoardSpectrumTrialR24 {
    private BoardSpectrumTrialR24(){}
    static final String KEY="posteriorTrialsR24",FIT="posteriorFitR24";
    static void record(Map<String,Object> training,Counts c){
        training.put("assignmentFit",c.received);
        training.put(FIT,Arrays.asList(c.received,c.active,c.changed,Long.bitCount(c.contexts)));
    }
    static boolean compare(BoardGrowthR24 g,Map<String,Object> trial,String family,
                           Proposal selected,int start,int fit,int freeze,int cut,int end,int depth){
        var n=selected.n;
        if(!kind(n.op)||!BoardJourneyR24.direct(n))throw new IllegalArgumentException("SPECTRUM_DUEL");
        var control=PolicyAstR27.leaf(BoardProgramR24.TRANSPORT,n.ints[0],n.ints[1]);
        long units=2L*(end-start)*(BoardFieldR24.WORK+BoardScalePathR24.cost(control));
        if(!g.budget.quoteR24(units,units,false)||!g.budget.reserveComparisonR24(family,units)){
            trial.put("state","WAIT_SPECTRUM_CONTROL");return false;
        }
        trial.put("spectrumControlUnits",units);
        var base=new Proposal(control);
        BoardRaceR24.measure(g,base,fit,freeze,cut,end,depth);
        if(base.lane==null||selected.lane==null||!Double.isFinite(base.score())){
            trial.put("state","INCOMPLETE_SPECTRUM_CONTROL");return false;
        }
        var a=base.lane.compare(selected.lane,0);
        var b=base.lane.compare(selected.lane,1);
        boolean adverse=BoardTurnR24.harm(BoardTurnR24.read(selected));
        boolean stable=FieldDuelR24.accept(a,b);
        trial.put(KEY,Arrays.asList(ABI,n.toString(),control.toString(),selected.training.get(FIT),
                a.values(),b.values(),adverse,stable));
        if(!stable||adverse){
            trial.put("state",adverse?"SPECTRUM_FEEDBACK_HARM":"SPECTRUM_NO_STABLE_LIFT");
            return false;
        }
        return true;
    }
    static final class Totals {
        final long[] values=new long[13];
        String op;
        void add(Object raw){
            var q=list(raw,8);
            check(ABI.equals(q.get(0))&&q.get(1) instanceof String&&q.get(2) instanceof String);
            var n=PolicyAstR27.parse((String)q.get(1));
            check(BoardProgramR24.valid(n)&&kind(n.op)&&BoardJourneyR24.direct(n));
            check(PolicyAstR27.leaf(BoardProgramR24.TRANSPORT,n.ints[0],n.ints[1]).toString().equals(q.get(2)));
            check(op==null||op.equals(n.op));op=n.op;
            var fit=list(q.get(3),4);
            int received=BoardActionPairR24.val(fit,0,10000);
            int active=BoardActionPairR24.val(fit,1,received);
            int changed=BoardActionPairR24.val(fit,2,active);
            BoardActionPairR24.val(fit,3,Math.min(received,BoardSpectrumSpaceR24.BINS));
            var a=Window.read(q.get(4));var b=Window.read(q.get(5));
            check(q.get(6) instanceof Boolean&&Boolean.valueOf(FieldDuelR24.accept(a,b)).equals(q.get(7)));
            ++values[0];values[1]+=received;values[2]+=active;values[3]+=changed;
            if(Boolean.TRUE.equals(q.get(7))&&Boolean.FALSE.equals(q.get(6)))++values[4];
            for(var w:Arrays.asList(a,b)){
                values[5]+=w.both;values[6]+=w.switched;values[7]+=w.rescued;values[8]+=w.lost;
                values[9]+=w.actions();values[10]+=w.childHits;
                values[11]+=w.both+w.removed;values[12]+=w.nativeHits;
            }
        }
    }
    static void publish(Map<String,Object> note,Object studies){
        if(!(studies instanceof List))return;
        var results=new TreeMap<String,Totals>();
        for(Object item:(List<?>)studies){
            var trial=row(item);
            if(!trial.containsKey(KEY))continue;
            String op=String.valueOf(trial.get("domain"));
            check(kind(op)&&"H_TRAIN".equals(trial.get("scope"))&&Boolean.FALSE.equals(trial.get("formal"))
                    &&Boolean.FALSE.equals(trial.get("independent"))&&count(trial,"positions",1023)==1023);
            Totals sums=results.computeIfAbsent(op,unused->new Totals());
            sums.add(trial.get(KEY));check(op.equals(sums.op));
        }
        if(results.isEmpty())return;
        var out=new TreeMap<String,List<Long>>();
        for(var e:results.entrySet()){
            var totals=new ArrayList<Long>();
            for(long value:e.getValue().values)totals.add(value);
            out.put(e.getKey(),totals);
        }
        note.put(KEY,out);
    }
    static void append(StringBuilder out,Map<String,Object> note){
        if(!note.containsKey(KEY))return;
        var data=row(note.get(KEY));check(!data.isEmpty()&&data.size()<=2);
        for(var e:data.entrySet()){
            check(kind(e.getKey()));
            var source=list(e.getValue(),13);long[] v=new long[source.size()];
            for(int i=0;i<v.length;i++)v[i]=BoardActionPairR24.val(source,i,Integer.MAX_VALUE);
            check(v[0]>0&&v[1]<=10000L*v[0]&&v[2]<=v[1]&&v[3]<=v[2]&&v[4]<=v[0]&&
                    v[5]<=Math.min(v[9],v[11])&&v[6]<=v[5]&&v[7]+v[8]<=v[6]&&
                    v[10]<=v[9]&&v[12]<=v[11]&&v[9]+v[11]-v[5]<=10000L*v[0]);
            out.append("\n").append(title(e.getKey())).append(" · 训练对照 ").append(v[0])
                    .append(" 条，双段达标 ").append(v[4]).append(" 条")
                    .append("\n历史反馈 ").append(v[1]).append(" 次，参与预测 ").append(v[2])
                    .append(" 次，改变至少一行三码 ").append(v[3]).append(" 次")
                    .append("\n同日均出号 ").append(v[5]).append(" 次，选位或三码改变 ").append(v[6])
                    .append(" 次，挽回 ").append(v[7]).append(" 次，丢失 ").append(v[8]).append(" 次")
                    .append("\n训练命中 ").append(v[10]).append("/").append(v[9])
                    .append("，同路径对照 ").append(v[12]).append("/").append(v[11])
                    .append("。含淘汰研究，按公式累计，不计未来成绩。");
        }
    }
}
