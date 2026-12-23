package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotionTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProcessNoteR24.val;

/** Read-only evidence of new conditions and their use at the TRAIN cut.
 * Never an eligibility record. No partial check of a later drawing. */
final class BoardTreeNoteR24 {
    static final String KEY="motionTreeR24";
    static void measured(Map<String,Object> note,BoardFieldR24.Stream s){
        var a=s.motion;
        var rules=new ArrayList<Object>();
        for(int i=0;i<a.nodes.size();i++){
            var n=a.nodes.get(i);
            if(n.first<0)continue;
            var split=new ArrayList<Object>(Arrays.asList(i,n.first,n.depth,n.feature,Double.toHexString(n.cut),
                    Double.toHexString(n.lowerGain)));
            if(a.paired)split.add(Double.toHexString(n.secondCut));
            rules.add(split);
        }
        note.put(KEY,Arrays.asList(a.paired?BoardInteractionR24.ABI:ABI,s.node.toString(),a.issued,a.settled,a.nominated,a.judged,a.passed,
                a.maximumDepth,a.forecasts,a.applied,a.graded,a.changed,a.stale,Math.round(a.realized*1.e6),
                a.lastFeature+1,rules,a.interruptions,a.skipped,a.carried,a.lateAcross));
    }
    static final class Record {
        final List<?> a;
        final boolean paired;
        final String domain;
        final int issued,settled,nominated,judged,passed,depth,applied,graded,changed,feature,gaps,skipped,carried,late;
        final long gain;
        Record(Object x){
            a=list(x,20);
            check(a.size()==20&&a.get(1) instanceof String);
            paired=BoardInteractionR24.ABI.equals(a.get(0));
            check(paired||ABI.equals(a.get(0)));
            domain=paired?BoardInteractionR24.OP:OP;
            var p=PolicyAstR27.parse((String)a.get(1));
            check(BoardProgramR24.valid(p)&&domain.equals(p.op));
            issued=val(a,2,10000);settled=val(a,3,issued);
            gaps=val(a,16,10000);skipped=val(a,17,gaps*(BoardJourneyR24.MAX-1));
            carried=val(a,18,settled);late=val(a,19,carried);
            check(skipped>=gaps&&(gaps>0||carried==0));
            nominated=val(a,4,settled/(GROW+WARM));judged=val(a,5,nominated);
            passed=val(a,6,judged);depth=val(a,7,passed);
            int forecasts=val(a,8,issued);
            applied=val(a,9,forecasts);graded=val(a,10,Math.min(forecasts,settled));
            changed=val(a,11,Math.min(applied,graded));
            val(a,12,settled);
            gain=ResearchSignalR24.number(a.get(13));
            int bound=paired?BoardInteractionR24.LIMIT:FEATURES;
            feature=val(a,14,bound)-1;
            check(!paired||feature==-1||feature>=FEATURES);
            check((feature>=0)==(nominated>0)&&gain>=-2000000L*graded&&gain<=2000000L*graded);
            check((GROW+WARM)*nominated+2*BLOCK*judged<=settled);
            check(passed>0||forecasts==0&&depth==0);
            var rules=list(a.get(15),passed);check(rules.size()==passed);
            int[] branch=new int[1+2*passed];Arrays.fill(branch,-1);
            int[] level=new int[branch.length];
            int longest=0;
            for(Object rule:rules){
                int width=paired?7:6;
                var r=list(rule,width);check(r.size()==width);
                int parent=val(r,0,branch.length-1),first=val(r,1,branch.length-2);
                check(first>parent&&first%2==1&&branch[parent]==-1);
                check((parent==0||level[parent]>0)&&val(r,2,depth)==level[parent]&&level[first]==0);
                int id=val(r,3,bound-1);check(!paired||id>=FEATURES);
                for(int k=4;k<width;k++){
                    check(r.get(k) instanceof String);
                    double v=Double.parseDouble((String)r.get(k));
                    check(Double.isFinite(v)&&Double.toHexString(v).equals(r.get(k))&&(k!=5||v>0.));
                }
                branch[parent]=first;level[first]=level[first+1]=level[parent]+1;
                longest=Math.max(longest,level[first]);
            }
            check(longest==depth);
        }
        boolean used(){return changed>0&&gain>0;}
    }
    static boolean applied(Map<String,Object> training){
        return training.containsKey(KEY)&&new Record(training.get(KEY)).used();
    }
    static void publish(Map<String,Object> note,Object studies){
        if(!(studies instanceof List))return;
        var out=new ArrayList<Object>();
        for(Object item:(List<?>)studies){
            var q=row(item);
            if(!q.containsKey(KEY))continue;
            var r=new Record(q.get(KEY));
            check(r.domain.equals(q.get("domain"))&&"H_TRAIN".equals(q.get("scope"))&&
                    Boolean.FALSE.equals(q.get("formal"))&&Boolean.FALSE.equals(q.get("independent"))&&
                    count(q,"positions",1023)==1023);
            if("NO_CONDITIONAL_EFFECT".equals(q.get("state"))){
                check(!r.used()&&q.get("policy")==null);
            }else{
                check("PROPOSED".equals(q.get("state"))&&r.used());
                if(q.get("policy")==null)continue;
                var policy=PolicyAstR27.parse((String)q.get("program"));
                check(BoardProgramR24.valid(policy)&&!BoardBlendR24.blend(policy)&&BoardMotionTreeR24.member(policy)
                        &&BoardProgramR24.underlying(policy).toString().equals(r.a.get(1)));
            }
            out.add(r.a);
        }
        if(!out.isEmpty())note.put(KEY,out);
    }
    static void append(StringBuilder out,Map<String,Object> note){
        if(!note.containsKey(KEY))return;
        check(note.get(KEY) instanceof List);
        var entries=(List<?>)note.get(KEY);check(!entries.isEmpty()&&entries.size()<=100000);
        var single=new ArrayList<Record>();
        var paired=new ArrayList<Record>();
        for(Object item:entries){
            Record r=new Record(item);
            (r.paired?paired:single).add(r);
        }
        if(!single.isEmpty())section(out,single,NAME);
        if(!paired.isEmpty())section(out,paired,BoardInteractionR24.NAME);
    }
    private static void section(StringBuilder out,List<Record> entries,String name){
        long proposed=0,judged=0,won=0,applied=0,acted=0,settled=0,changed=0,used=0,gain=0,gaps=0,skipped=0,carried=0,late=0;
        int depth=0,feature=-1;
        for(Record r:entries){
            proposed+=r.nominated;judged+=r.judged;won+=r.passed;
            applied+=r.applied;acted+=r.graded;settled+=r.settled;changed+=r.changed;gain+=r.gain;
            gaps+=r.gaps;skipped+=r.skipped;carried+=r.carried;late+=r.late;
            if(r.used())used++;
            if(r.depth>depth)depth=r.depth;
            if(r.feature>=0)feature=r.feature;
        }
        out.append("\n").append(name).append(" · 训练研究 ").append(entries.size()).append(" 条 · 形成候选 ").append(used)
                .append("\n新条件 ").append(proposed).append(" 个 · 完成双段对照 ").append(judged)
                .append(" 个 · 通过 ").append(won).append(" 个 · 最深 ").append(depth).append(" 层");
        if(feature>=0)out.append("\n最近检验条件 · ").append(cue(feature));
        out.append("\n收到整盘反馈 ").append(settled).append(" 次 · 分支参与修正 ").append(applied)
                .append(" 次 · 已结分支比较 ").append(acted).append(" 次 · 改变至少一行三码 ").append(changed).append(" 次");
        if(gaps>0)out.append("\n时间中断 ").append(gaps).append(" 次 · 缺 ").append(skipped)
                .append(" 期 · 保留前段已结反馈 ").append(carried).append(" 次，其中跨段迟到 ").append(late).append(" 次");
        if(acted>0)out.append("\n整盘平均平方误差改善 ").append(String.format(Locale.ROOT,"%+.6f",gain/(1.e6*acted)))
                .append(" · 正值代表改善");
        if(used==0)out.append("\n尚无兼具已结三码变化和误差改善的提案，保留研究。");
        out.append("\n按训练公式累计，同一期可重复。此处不计正式成绩。");
    }
}
