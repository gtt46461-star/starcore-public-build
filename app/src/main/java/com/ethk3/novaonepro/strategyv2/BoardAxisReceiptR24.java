package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardAxisStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardTurnR24.val;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** Preserved in the sealed generation record, including held proposals. */
final class BoardAxisReceiptR24 {
    private BoardAxisReceiptR24(){}
    static final List<String> states=Arrays.asList(BUDGET,SHORT,NONE,SAME,REJECT,DUP,WAIT,LOSS,HOLD,APPLIED);
    static final String[] why={"等待比较预算","有效时段不足","未识别独立方向","无新增解释量","末段未复现",
        "已有相同路径","等待完整比较","全盘误差未改善","选位出号未胜出","采用新路径"};
    static List<Object> encode(Plan p,String law){
        return Arrays.asList(ABI,law,p.state,p.depth,p.explored,p.row,p.column,p.dim,
                p.dates[0],p.dates[1],p.dates[2],p.selected,p.base,p.first,p.second,p.benchmark,p.attempt);
    }
    static double score(List<?> v,int i){
        check(v.get(i) instanceof Number);
        double x=((Number)v.get(i)).doubleValue();
        check(Double.isFinite(x)&&Math.abs(x)<=30.);
        return x;
    }
    static Plan read(Object value){
        var v=list(value,17);check(v.size()==17&&ABI.equals(v.get(0))&&v.get(1) instanceof String);
        String law=(String)v.get(1);
        int stage=states.indexOf(v.get(2));check(stage>=0&&BoardGeometryR24.supports(law));
        Plan p=new Plan(states.get(stage));
        p.depth=val(v,3,MAX_LAG+1);check(stage==0?p.depth==0:p.depth>=3);
        p.explored=val(v,4,stage==0?0:limit(p.depth));
        p.row=val(v,5,0x3fffffff);p.column=val(v,6,0x3fffffff);p.dim=val(v,7,SCALES);
        boolean enough=true;
        for(int i=0;i<3;i++){
            int n=p.dates[i]=val(v,i+8,stage==0?0:Integer.MAX_VALUE);
            enough&=n>=(i==2?2:1)*OrderedMovementR24.MIN;
        }
        check(enough==(stage>=2));
        check(stage<2?p.explored==0:p.explored>=4*(p.depth-1));
        p.selected=score(v,11);p.base=score(v,12);p.first=score(v,13);
        p.second=score(v,14);p.benchmark=score(v,15);
        check(v.get(16) instanceof String);p.attempt=(String)v.get(16);
        if(stage<3)check(p.row==0&&p.column==0&&p.dim==0&&p.selected==0.&&p.base==0.);
        else{
            check(word(p.row)&&word(p.column)&&p.row>0&&p.column>0&&(p.row&31)!=(p.column&31)&&
                    depth(p.row)<=p.depth&&depth(p.column)<=p.depth&&p.dim>0);
            check(p.selected>EPS&&p.base>=0.&&(p.selected>p.base+EPS)==(stage>=4));
        }
        if(stage<4)check(p.first==0.&&p.second==0.&&p.benchmark==0.);
        else check(p.benchmark>=0.&&holds(p)==(stage>=5));
        if(stage<7)check(p.attempt.isEmpty());
        else check(PolicyAstR27.leaf(law,p.row,p.column).toString().equals(p.attempt)||
                PolicyAstR27.leaf(law,BoardJourneyR24.TAG|p.row,p.column).toString().equals(p.attempt)||
                PolicyAstR27.leaf(law,BoardJourneyR24.TAG|p.row,BoardJourneyR24.TAG|p.column).toString().equals(p.attempt));
        return p;
    }
    static void publish(Map<String,Object> note,Object studies){
        if(!(studies instanceof List))return;
        var evidence=new ArrayList<Object>();
        for(Object raw:(List<?>)studies){
            var m=row(raw);
            if(!m.containsKey(KEY)||!"PROPOSED".equals(m.get("state"))||m.get("policy")==null)continue;
            var v=list(m.get(KEY),17);
            var p=read(v);
            String law=(String)v.get(1);
            check(law.equals(m.get("domain"))&&BoardGeometryR24.source(law).equals(m.get("family"))&&
                    Boolean.FALSE.equals(m.get("independent"))&&Boolean.FALSE.equals(m.get("formal"))&&
                    "H_TRAIN".equals(m.get("scope"))&&count(m,"positions",1023)==1023);
            var cuts=list(m.get("cuts"),5);
            int start=val(cuts,0,Integer.MAX_VALUE),fit=val(cuts,1,Integer.MAX_VALUE),end=val(cuts,4,Integer.MAX_VALUE);
            check(start<fit&&fit<end&&p.dates[0]+(long)p.dates[1]+p.dates[2]<=fit-start);
            if(BUDGET.equals(p.state))check(!m.containsKey("axisStudyUnits"));
            else check(ResearchSignalR24.number(m.get("axisStudyUnits"))==work(fit-start,p.depth));
            if(p.attempt.isEmpty())check(!m.containsKey("axisReplayUnits"));
            else{
                long price=BoardFieldR24.WORK;
                price+=BoardScalePathR24.cost(PolicyAstR27.parse(p.attempt));
                check(ResearchSignalR24.number(m.get("axisReplayUnits"))==2L*price*(end-start));
                var race=row(m.get(BoardRaceR24.KEY));
                check(!p.attempt.equals(race.get("baseline"))&&p.attempt.equals(race.get("selected"))==APPLIED.equals(p.state));
                int occurred=0;
                for(Object arm:(List<?>)m.get("laws"))if(p.attempt.equals(list(arm,6).get(0)))occurred++;
                check(occurred==1);
            }
            evidence.add(v);
        }
        if(!evidence.isEmpty())note.put(KEY,evidence);
    }
    static void append(StringBuilder out,Map<String,Object> note){
        if(!note.containsKey(KEY))return;
        check(note.get(KEY) instanceof List);
        List<?> rows=(List<?>)note.get(KEY);check(!rows.isEmpty());
        Map<String,int[]> outcomes=new TreeMap<>();
        List<?> example=null;int highest=-1,trained=0,used=0;
        for(Object raw:rows){
            var v=list(raw,17);var p=read(v);String law=(String)v.get(1);
            int i=states.indexOf(p.state);
            outcomes.computeIfAbsent(law,k->new int[states.size()])[i]++;
            if(!p.attempt.isEmpty())trained++;
            if(APPLIED.equals(p.state))used++;
            if(i>highest){highest=i;example=v;}
        }
        out.append("\n家族独立选路 · 完整训练对照 ").append(trained).append(" 次 · 采用 ").append(used).append(" 次");
        for(var entry:outcomes.entrySet()){
            out.append("\n").append(BoardGeometryR24.title(entry.getKey()));
            for(int i=0;i<why.length;i++)if(entry.getValue()[i]>0)
                out.append(" · ").append(why[i]).append(" ").append(entry.getValue()[i]);
        }
        if(highest>=3){
            var p=read(example);
            out.append("\n").append(BoardGeometryR24.title((String)example.get(1))).append(" · 三段有效期 ")
                    .append(p.dates[0]).append(" / ").append(p.dates[1]).append(" / ").append(p.dates[2])
                    .append("\n位置路径 ").append(shape(p.row,true)).append(" · 号码路径 ").append(shape(p.column,true))
                    .append("\n扣除四个尺度的原始贡献后保留 ").append(p.dim).append(" 个独立方向 · ").append(why[highest]);
        }
        out.append("\n仅为训练段选路，未计入正式结算。");
    }
}
