package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.*;

/**
 * Matched two-schedule decomposition. Only DEVELOPMENT comparisons on
 * timely observed labels enter here. Evaluate both triples on the union,
 * never charge both schedules for one outcome. Counts are disjoint by
 * decision AND event. Zero actions carry no rate.
 */
final class CalendarSplitR24 {
    static final String KEY="matchedCalendars",CAUSE="timingDirection";
    static final int ADD=1,DROP=2,EITHER=3;
    private static int value(Object raw){
        long n=number(raw);check(n>=0&&n<=1000000);return (int)n;
    }
    private static List<?> list(Object raw,int size){
        check(raw instanceof List&&((List<?>)raw).size()==size);return (List<?>)raw;
    }
    // First three bins are trial alone correct, reference alone correct,
    // both correct. Last is neither correct. All are factual label checks,
    // including counterfactuals where one of the policies did not act.
    static final class Cell {
        int own,other,shared,miss;
        int n(){return own+other+shared+miss;}
        int a(){return own+shared;}
        int b(){return other+shared;}
        int diff(){return own-other;}
        void add(int a,int b){
            check((a==0||a==1)&&(b==0||b==1));
            if(a==b){if(a==1)shared++;else miss++;}
            else if(a==1)own++;else other++;
        }
        void merge(Cell q){own+=q.own;other+=q.other;shared+=q.shared;miss+=q.miss;}
        List<Integer> record(){return Arrays.asList(own,other,shared,miss);}
        void read(Object raw){
            List<?> v=list(raw,4);
            own=value(v.get(0));other=value(v.get(1));shared=value(v.get(2));miss=value(v.get(3));
        }
    }
    static final class Block {
        final Cell common=new Cell(),opened=new Cell(),held=new Cell();
        int idle;
        int n(){return idle+common.n()+opened.n()+held.n();}
        int rankA(){return common.diff()+opened.diff();}
        int rankB(){return common.diff()+held.diff();}
        // Tenths of excess hits relative to the existing K=3/10 control.
        // timeA changes only the schedule while retaining A's predictions.
        int timeA(){return 10*(opened.a()-held.a())-3*(opened.n()-held.n());}
        int timeB(){return 10*(opened.b()-held.b())-3*(opened.n()-held.n());}
        int solo(){return 10*(opened.a()-held.b())-3*(opened.n()-held.n());}
        int gain(){return 10*common.diff()+solo();}
        void add(boolean a,boolean b,int x,int y){
            if(a&&b)common.add(x,y);
            else if(a)opened.add(x,y);
            else if(b)held.add(x,y);
            else idle++;
        }
        void merge(Block q){
            common.merge(q.common);opened.merge(q.opened);held.merge(q.held);idle+=q.idle;
        }
        List<Object> record(){return Arrays.asList(idle,common.record(),opened.record(),held.record());}
        void read(Object raw){
            List<?> v=list(raw,4);idle=value(v.get(0));
            common.read(v.get(1));opened.read(v.get(2));held.read(v.get(3));
            check(n()<=1000000&&10*rankA()+timeB()==gain()&&10*rankB()+timeA()==gain());
        }
        // A hypothesis only. Both rankings must point in the same
        // direction. Never count related ablations as independent evidence.
        int hypothesis(){
            if(timeA()>=0||timeB()>=0||common.diff()<=0||rankA()<=0||rankB()<=0)return 0;
            int change=0;
            if(held.n()>0&&100L*Math.min(held.a(),held.b())>=35L*held.n())change|=ADD;
            if(opened.n()>0&&10L*Math.max(opened.a(),opened.b())<3L*opened.n())change|=DROP;
            return change;
        }
    }
    final Block early=new Block(),late=new Block();
    List<Object> record(){return Arrays.asList(early.record(),late.record());}
    static CalendarSplitR24 read(Object raw){
        List<?> parts=list(raw,2);
        var x=new CalendarSplitR24();x.early.read(parts.get(0));x.late.read(parts.get(1));
        return x;
    }
    Block total(){var v=new Block();v.merge(early);v.merge(late);return v;}
    int direction(){
        // Reversal between chronological halves invalidates the proposal.
        // No threshold or direction is selected by maximising a hit rate.
        return early.hypothesis() & late.hypothesis();
    }
    private static boolean equal(Object v,double expected){
        return v instanceof Number&&Math.abs(((Number)v).doubleValue()-expected)<1.e-8;
    }
    void verify(Map<?,?> x,Map<?,?> paired){
        Block z=total();
        check(z.n()==value(paired.get("valid"))&&z.common.n()==value(paired.get("commonActions"))
                &&z.opened.n()+z.common.n()==value(x.get("compared"))
                &&z.opened.n()==value(x.get("opened"))&&z.opened.b()==value(x.get("openedHits"))
                &&z.held.n()==value(x.get("held"))&&z.held.b()==value(x.get("heldHits"))
                &&z.common.own+z.opened.own==value(x.get("won"))
                &&z.common.other+z.opened.other==value(x.get("lost"))
                &&z.rankA()==number(x.get("rankGain"))&&equal(x.get("timeGain"),z.timeB()/10.));
        check(z.common.n()==0?paired.get("hitDifference")==null:
                equal(paired.get("hitDifference"),z.common.diff()/(double)z.common.n()));
        check(z.n()==0?paired.get("meanUtilityDifference")==null:
                equal(paired.get("meanUtilityDifference"),z.gain()/(10.*z.n())));
    }
    void describe(StringBuilder out){
        Block z=total();
        out.append("\n共同出手 ").append(z.common.n()).append(" 次 · 新式单中 ").append(z.common.own)
                .append(" · 对照单中 ").append(z.common.other).append(" · 都中 ").append(z.common.shared);
        out.append("\n仅新式出手 ").append(z.opened.n()).append(" 次，命中 ").append(z.opened.a())
                .append(" · 仅对照出手 ").append(z.held.n()).append(" 次，命中 ").append(z.held.b());
        out.append(String.format(Locale.ROOT,"\n分别固定新式和对照的出手期，换号净命中 %+d / %+d",
                z.rankA(),z.rankB()));
        out.append(String.format(Locale.ROOT," · 固定双方各自号码，时机差 %+.1f / %+.1f（按 30%% 基准折算）",
                z.timeA()/10.,z.timeB()/10.));
    }
    static final String REVIEW="rejectedSchedules";
    private static String arm(int i,String role){
        return i<2?(i==0?"LEFT":"RIGHT"):ActionStudyR24.controls(role)[i-2].name();
    }
    // Old untagged schedule panels used either the common arms or
    // the response-only extension. Never infer a new family from a length.
    private static String legacyRole(int n){
        return n==2+ActionStudyR24.CONTROLS.length?ActionSetR24.COVER:ActionSetR24.RESPONSE;
    }
    static List<Object> nominate(List<?> controls){
        return nominate(controls,legacyRole(controls.size()));
    }
    static List<Object> nominate(List<?> controls,String role){
        int n=controls.size();
        check(ActionStudyR24.ROLES.contains(role)&&n==2+ActionStudyR24.controls(role).length);
        var pending=new ArrayList<Object>();
        for(int i=0;i<n;i++){
            var item=object(controls.get(i));
            check(arm(i,role).equals(item.get("arm")));
            var x=object(item.get("exchanges"));
            var split=read(x.get(KEY));split.verify(x,object(item.get("paired")));
            pending.add(Arrays.asList(arm(i,role),split.record()));
        }
        return pending;
    }
    static int direction(Object evidence){
        check(evidence instanceof List);
        return direction(evidence,legacyRole(((List<?>)evidence).size()));
    }
    static int direction(Object evidence,String role){
        check(evidence instanceof List&&ActionStudyR24.ROLES.contains(role));
        int n=((List<?>)evidence).size();
        check(n==2+ActionStudyR24.controls(role).length);
        var cells=list(evidence,n);int supported=0;
        for(int i=0;i<n;i++){
            var item=list(cells.get(i),2);
            check(arm(i,role).equals(item.get(0)));
            supported|=read(item.get(1)).direction();
        }
        return supported;
    }
    static int request(Map<?,?> proof){
        if(!proof.containsKey(REVIEW)){check(!proof.containsKey(CAUSE));return 0;}
        int scope=proof.containsKey("role")?direction(proof.get(REVIEW),(String)proof.get("role"))
                :direction(proof.get(REVIEW));
        check(scope>0&&scope==value(proof.get(CAUSE)));
        return scope;
    }
    static String directions(Map<?,?> plan){
        int d=request(plan);
        if(d==0)return "";
        var names=new StringJoiner("、");
        for(Object item:(List<?>)plan.get(REVIEW)){
            var entry=(List<?>)item;
            if(read(entry.get(1)).direction()!=0)names.add(label((String)entry.get(0)));
        }
        return "\n两段和双方出手期一致 · 对照 "+names+" · "+
                (d==ADD?"只研究补入":d==DROP?"只研究暂缓":"分别研究补入和暂缓")+"，需从训练段重学";
    }
    static String label(String name){
        switch(name){
            case "LEFT":return "父式甲";
            case "RIGHT":return "父式乙";
            case "NO_LEFT":return "去甲";
            case "NO_RIGHT":return "去乙";
            case "NO_ORBIT":return "去轨道";
            case "LINEAR_ONLY":return "仅线性传递";
            case "UNRESTRICTED_ONLY":return "仅完整传递";
            case "FIXED_POOL":return "固定等权";
            case "LINEAR":return "线性";
            case "QUADRATIC":return "二次";
            case "CLASS_ONLY":return "仅分类";
            case "OTHER_LOSS":return "替代损失";
            case "LONG_ONLY":return "仅长期";
            case "SHORT_ONLY":return "仅近期";
            case "POOLED_ASSIGNMENT":return "联合指派基准";
            case "TWO_ERRORS":return "仅最近两份误差";
            default:throw new IllegalStateException("R24_UNKNOWN_MATCHED_CONTROL");
        }
    }
}
