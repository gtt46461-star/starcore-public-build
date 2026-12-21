package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.CircuitLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.CircuitPolicyR24.Cut;

/** Reopen a development result on the existing research screen. Preserve
 * the distinction between a ranked triple, a selected action and the
 * absence of a legal matrix. Neither a fit nor a routed input is a win. */
final class CircuitReceiptR24 {
    static boolean keep(String k){return PLAN.equals(k)||REVIEW.equals(k);}
    static boolean any(Map<String,Object> m){return m.containsKey(PLAN)||m.containsKey(REVIEW);}
    private static void hash(Object x){check(x instanceof String&&((String)x).matches("[0-9a-f]{64}"));}
    private static int n(List<?> values,int i){
        Object v=values.get(i);
        check(v instanceof Integer||v instanceof Long);
        long x=((Number)v).longValue();check(x>=0&&x<=3000000);return (int)x;
    }
    private static List<?> calendar(Object raw){
        var v=list(raw,6);
        check(n(v,0)==n(v,1)+n(v,2)+n(v,3)+n(v,4)&&n(v,0)<=10000&&n(v,5)<=n(v,3)+n(v,4));
        return v;
    }
    private static void routing(StringBuilder text,Map<String,Object> m,Score s,String op){
        var a=calendar(m.get("calendar"));var b=calendar(m.get("selection"));
        for(int j=0;j<6;j++)check(n(b,j)<=n(a,j));
        int valid=n(a,3)+n(a,4);check(s.n==n(b,0)&&s.valid<=n(b,4));
        var paid=list(m.get("arrivals"),6);
        int closed=n(paid,0);
        check(valid==closed+n(paid,2)+n(paid,3)+n(paid,4)&&n(paid,1)<=closed&&n(paid,5)<=n(a,5));
        var t=list(m.get("training"),7);
        check(closed==n(t,0)+n(t,1)+n(t,3)&&n(t,2)<=closed&&n(t,4)<=closed&&n(t,5)<=3*closed
                &&n(t,6)==(n(t,0)+n(t,1))*(RelationCircuitR24.SWAP.equals(op)?45:240));
        var v=list(m.get("routing"),8);
        int[] total=new int[3];int sum=0;
        for(int i=0;i<3;i++){
            int selected=n(list(v.get(0),3),i);total[i]=selected;sum+=selected;
            int settled=n(list(v.get(1),3),i);
            int plus=n(list(v.get(2),3),i),minus=n(list(v.get(3),3),i);
            check(plus+minus<=settled&&settled<=selected&&settled<=closed);
            if(i==0)check(plus+minus==0);
        }
        var clock=list(m.get("timing"),11);
        check(n(clock,0)==n(a,4)&&n(clock,1)<=closed&&n(clock,2)<=n(clock,0)
                &&n(clock,3)<=n(clock,0)&&n(clock,4)<=n(clock,0)&&n(clock,5)<=n(clock,0)
                &&n(clock,6)<=n(clock,3)&&n(clock,6)<=n(clock,4)
                &&n(clock,6)==n(clock,7)+n(clock,8)+n(clock,9)+n(clock,10));
        text.append("\n校准时机对照 · 已反馈 ").append(n(clock,1)).append(" 期 · 实际改变 ").append(n(clock,6))
                .append(" 次 · 增加命中 ").append(n(clock,7)).append(" · 错过命中 ").append(n(clock,8))
                .append(" · 新增失误 ").append(n(clock,9)).append(" · 避免失误 ").append(n(clock,10));
        var contexts=list(m.get("context"),2);
        int exchanges=0,success=0,failure=0;
        for(int i=0;i<2;i++){
            var g=list(contexts.get(i),10);
            check(n(g,0)<=valid&&n(g,1)<=n(g,0)&&n(g,2)<=n(g,0)&&n(g,3)<=n(g,2)
                    &&n(g,4)<=n(g,3)&&n(g,6)==n(g,7)+n(g,8)+n(g,9)&&n(g,6)<=n(g,1)
                    &&n(g,6)<=total[i+1]&&n(g,7)<=n(list(v.get(2),3),i+1)&&n(g,8)<=n(list(v.get(3),3),i+1));
            exchanges+=n(g,6);success+=n(g,7);failure+=n(g,8);
        }
        text.append("\n结构条件选用 ").append(exchanges).append(" 次 · 新增命中 ").append(success)
                .append(" · 损失命中 ").append(failure);
        var resets=list(m.get("trials"),12);
        check(n(resets,1)<=n(resets,0)&&n(resets,2)+n(resets,3)<=n(resets,0)
                &&n(resets,0)<=n(resets,2)+n(resets,3)+1
                &&n(resets,5)+n(resets,6)<=n(resets,4)&&n(resets,4)<=n(t,4));
        for(int k=9;k<12;k++)finite(resets.get(k));
        check(sum==valid&&n(v,4)<=sum&&n(v,5)<=sum&&n(v,6)<=sum&&n(v,7)<=2*sum);
        text.append("\n筛选段 · 缺可见起点 ").append(n(b,1)).append(" · 缺有效路径 ").append(n(b,2))
                .append(" · 无法区分前三名 ").append(n(b,3)).append(" · 其余未评分 ").append(n(b,4)-s.valid);
        text.append("\n训练及筛选段 · 双输入 ").append(total[0]).append(" 期 · 线性组合 ").append(total[1])
                .append(" 期 · 非线性组合 ").append(total[2]).append(" 期");
        text.append("\n已反馈 ").append(closed).append(" 期 · 延后 ").append(n(paid,1)).append(" 期 · 开启竞争 ")
                .append(n(resets,0)).append(" 次 · 完成换代 ").append(n(resets,2)).append(" 次");
    }
    static boolean required(Cut mode){
        return mode==Cut.BASE_ONLY||mode==Cut.NO_LEFT||mode==Cut.NO_RIGHT
                ||mode==Cut.NO_MATRIX||mode==Cut.SWAP_LOSS||mode==Cut.ROTATION_LOSS;
    }
    static boolean payment(Map<String,Object> paid,int span){
        check(count(paid,"span",span)==span);
        int known=count(paid,"known",span),valid=count(paid,"valid",known);
        int a=count(paid,"actions",known),h=count(paid,"hits",a);
        int r=count(paid,"parentActions",known),k=count(paid,"parentHits",r);
        int common=count(paid,"joint",Math.min(valid,Math.min(a,r)));
        int moved=count(paid,"changed",common),up=count(paid,"rescued",moved),down=count(paid,"harmed",moved);
        int lost=count(paid,"longest",a-h),previous=count(paid,"parentLongest",r-k);
        check(up+down<=moved&&moved<=count(paid,"triples",valid)
                &&count(paid,"retimed",valid-common)<=valid-common&&count(paid,"gaps",known-valid)<=known-valid);
        int net=99*(h-k)-30*(a-r);
        same(paid.get("netDeltaTenths"),net);
        boolean price=finite(paid.get("brierGain"))>0.;
        boolean gain=finite(paid.get("logGain"))>0.;
        boolean effect=valid>=60&&common>=6&&up>down&&net>0&&price&&gain&&lost<=previous;
        same(paid.get("contributes"),effect);return effect;
    }
    private static boolean controls(StringBuilder text,Map<String,Object> review,Score score,PolicySpecR27 s){
        var keys=new LinkedHashMap<String,Boolean>();
        for(Cut mode:CircuitStudyR24.ARMS){
            if(mode==Cut.SWAP_LOSS&&RelationCircuitR24.SWAP.equals(s.ast.op)
                    ||mode==Cut.ROTATION_LOSS&&RelationCircuitR24.CYCLE.equals(s.ast.op))continue;
            keys.put(mode.name(),required(mode));
        }
        if(s.program!=null)keys.put("REFERENCE_CLOCK",false);
        if(review.containsKey("previousPolicy")){
            hash(review.get("previousPolicy"));hash(review.get("pairedPolicy"));
            new Score(review.get("previousResult"),score.n);
            int target=count(review,"previousPosition",10);check(target>0);
            text.append("\n亲本原位置 ").append(target).append(" · 同位置对照采用第 ").append(s.position).append(" 位");
            keys.put("PARENT_AT_SAME_TARGET",true);
        }
        return controls(text,review,score,keys,true);
    }
    static boolean controls(StringBuilder text,Map<String,Object> review,Score score,
                            LinkedHashMap<String,Boolean> keys,boolean circuit){
        var rows=list(review.get("controls"),keys.size());
        int ix=0,changed=0,improved=0;
        boolean allowed=true;
        var effects=circuit?row(review.get("effects")):null;
        for(var k:keys.entrySet()){
            var m=row(rows.get(ix++));var pair=row(m.get("pair"));var paid=row(m.get("paid"));
            same(m.get("cut"),k.getKey());same(m.get("required"),k.getValue());
            var ref=new Score(m.get("result"),score.n);
            var diff=new Contrast(score,m.get("result"),pair);
            boolean contributes=payment(paid,score.n);
            int valid=count(pair,"valid",score.valid),common=count(pair,"commonActions",score.acts);
            int n=count(paid,"known",score.n),unreleased=score.n-n;
            int acts=count(paid,"actions",score.acts),other=count(paid,"parentActions",ref.acts);
            int h=count(paid,"hits",score.hits),k0=count(paid,"parentHits",ref.hits);
            int matched=count(paid,"joint",common),v=count(paid,"valid",valid);
            int exchanges=count(paid,"changed",matched),clock=count(paid,"retimed",v-matched);
            int edited=count(pair,"changed",valid);
            check(score.acts-acts<=unreleased&&ref.acts-other<=unreleased&&score.hits-h<=score.acts-acts
                    &&ref.hits-k0<=ref.acts-other&&valid-v<=unreleased&&common-matched<=unreleased
                    &&exchanges+clock<=edited&&edited<=exchanges+clock+unreleased);
            if(common==matched)same(pair.get("hitDifference"),PolicyContrastR24.ratio(
                    count(paid,"rescued",matched)-count(paid,"harmed",matched),matched));
            boolean rank=Boolean.TRUE.equals(m.get("rankGain")),time=Boolean.TRUE.equals(m.get("timeGain"));
            check(m.get("rankGain") instanceof Boolean&&m.get("timeGain") instanceof Boolean);
            if(rank)check(contributes&&diff.won&&!time);
            if(time)check(clock>0&&count(paid,"triples",v)==0&&common>=30&&valid>=200);
            if(rank||time)improved++;
            if(edited>0)changed++;
            if(k.getValue())allowed&=rank;
            else if(edited>0||"REFERENCE_CLOCK".equals(k.getKey()))allowed&=rank||time;
            if(circuit&&Cut.BASE_ONLY.name().equals(k.getKey())||!circuit&&"CLOCK_PARENT".equals(k.getKey())){
                if(circuit)same(effects.get("joint"),contributes);
                else check(clock==0&&n>=0&&valid==score.valid&&score.valid==ref.valid&&matched==acts&&matched==other);
                text.append("\n同位置去掉组合层 · 共同出手 ").append(matched).append(" 次 · 换号 ").append(exchanges)
                        .append(" 次 · 新增命中 ").append(paid.get("rescued")).append(" · 损失 ").append(paid.get("harmed"));
            }
        }
        if(circuit){
            same(effects.get("left"),payment(row(effects.get("leftOnly")),score.n));
            same(effects.get("right"),payment(row(effects.get("rightOnly")),score.n));
            check(!Boolean.TRUE.equals(effects.get("left"))||!Boolean.TRUE.equals(effects.get("right")));
        }
        same(changed,review.get("compared"));same(improved,review.get("improved"));
        text.append("\n对照 ").append(keys.size()).append(" 组 · 行为有差异 ").append(changed)
                .append(" 组 · 达到增益条件 ").append(improved).append(" 组");
        return allowed;
    }
    static void append(StringBuilder text,Map<String,Object> r,int gen,String source){
        if(!any(r))return;
        var p=row(r.get(PLAN));String op=law(gen);
        check(research(p)&&source.equals(p.get("dataset"))&&gen==count(p,"generation",Integer.MAX_VALUE)
                &&"TRAIN_INDUCTION".equals(p.get("scope"))&&op.equals(p.get("law")));
        text.append("\n\n结构推导 · ").append(RelationCircuitR24.SWAP.equals(op)?"成对换位":"三位旋转");
        String state=(String)p.get("state");
        if(!"PROPOSED".equals(state)){
            check(!r.containsKey(REVIEW));
            check("NO_SUPPORTED_PRODUCT".equals(state)||"BUDGET_WAIT".equals(state)||"CONTRACT".equals(state));
            text.append("BUDGET_WAIT".equals(state)?" · 等待预算":" · 本轮没有符合条件的结构");return;
        }
        var s=PolicySpecR27.parse((String)p.get("formula"));var m=row(r.get(REVIEW));
        var bank=row(p.get("bank"));var selection=row(p.get("selection"));
        check(CircuitStudyR24.tracks(s)&&s.meta.operator.equals(CircuitStudyR24.OP+op)&&s.meta.generation==gen
                &&s.meta.parents.isEmpty()&&s.ast.op.equals(op)&&s.fullJson().equals(p.get("formula"))
                &&s.policyHash().equals(p.get("child"))&&RelationCircuitR24.valid(s.ast)
                &&s.position==count(selection,"target",10)&&op.equals(selection.get("role"))
                &&RelationCircuitR24.form(RelationCircuitR24.word(s.ast),false).equals(selection.get("expression"))
                &&MotionLineageR24.digest(p).equals(m.get("plan"))&&research(m));
        for(String field:new String[]{"build","generation","dataset","split"})same(m.get(field),p.get(field));
        int tested=count(bank,"tested",2048),identified=count(bank,"identified",tested);
        check(count(bank,"recent",identified)<identified);
        text.append(" · 公式 ").append(s.policyHash().substring(0,12)).append("\n第 ").append(s.position)
                .append(" 位 · ").append(RelationCircuitR24.describe(s.ast));
        text.append("\n训练前段 · 可区分结构 ").append(identified).append('/').append(tested);
        var tail=row(p.get("tail"));
        int acts=count(tail,"actions",512),hits=count(tail,"hits",acts);
        text.append(" · 训练尾段 ").append(acts==0?"无出手":hits+"/"+acts);
        text.append(s.program==null?" · 保留原时机规则":" · 采用新条件规则");
        if("NOT_EXECUTED".equals(m.get("state"))){
            check(Boolean.FALSE.equals(m.get("executed"))&&Boolean.FALSE.equals(m.get("passed"))
                    &&!"BORN".equals(m.get("admission")));
            text.append("\n未执行 · ").append(m.get("admission"));return;
        }
        check("EXPOSED_SELECT".equals(m.get("scope")));
        var values=row(m.get("result"));
        var score=new Score(values,count(values,"opportunities",10000));
        boolean entered=Boolean.TRUE.equals(m.get("executed"));
        check(m.get("executed") instanceof Boolean&&entered=="BORN".equals(m.get("admission")));
        text.append(entered?"\n筛选段":"\n仅作对照").append(" · 可评分 ").append(score.valid).append('/').append(score.n)
                .append(" · 观望 ").append(score.valid-score.acts).append(" 期");
        if(score.acts>0)text.append(String.format(Locale.ROOT,"\n命中 %d/%d（%.2f%%） · 最长连失 %d 次",
                score.hits,score.acts,100.*score.hits/score.acts,values.get("longestObservedActionLosses")));
        else text.append(" · 无出手样本");
        routing(text,row(m.get("process")),score,op);
        boolean comparable=controls(text,m,score,s);
        SetRegimeR24.describe(text,row(p.get("predicate")));
        SelectorTransferR24.describe(text,p,row(p.get("predicate")));
        long predicates=((Number)row(p.get("predicate")).get("comparisons")).longValue();
        check(predicates>=0);
        long attempts=Math.multiplyExact((2048L+predicates)*(4+CircuitStudyR24.ARMS.size()),gen+1L);
        var calendar=ChronologyControlR24.reopen(m.get("calendar"),score,attempts);
        boolean pass=entered&&comparable&&calendar.passed()&&Boolean.TRUE.equals(tail.get("passed"))
                &&score.acts>0&&score.acts*100L>=score.n*15L&&score.hits*100L>=35L*score.acts
                &&count(values,"longestObservedActionLosses",score.acts)<=CertificateGateR27.MAX_LOSS_STREAK;
        same(pass,m.get("passed"));
        same(entered?pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN":"STUDY_ONLY",m.get("state"));
        text.append(pass?" · 通过开发检验，仍需独立验证":" · 尚未证明稳定增益");
    }
    private CircuitReceiptR24(){}
}
