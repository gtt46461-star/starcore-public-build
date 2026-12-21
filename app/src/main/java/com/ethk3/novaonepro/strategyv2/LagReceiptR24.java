package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.LagLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24.Cut;

/** Reopen a development result on the existing research screen. Preserve
 * the distinction between a ranked triple, a selected action and the
 * absence of a legal matrix. Neither a fit nor a routed input is a win. */
final class LagReceiptR24 {
    static boolean keep(String k){return PLAN.equals(k)||REVIEW.equals(k);}
    static boolean any(Map<String,Object> m){return m.containsKey(PLAN)||m.containsKey(REVIEW);}
    private static void hash(Object x){check(x instanceof String&&((String)x).matches("[0-9a-f]{64}"));}
    private static int n(List<?> values,int i){
        Object v=values.get(i);
        check(v instanceof Integer||v instanceof Long);
        long x=((Number)v).longValue();check(x>=0&&x<=6000000);return (int)x;
    }
    private static void routing(StringBuilder text,Map<String,Object> m,Score s,String op){
        var d=list(m.get("calendar"),6);
        int rows=n(d,0),tickets=n(d,3),issued=n(d,5);
        check(rows<=10000&&rows>=s.n&&rows==n(d,1)+n(d,2)+tickets&&tickets==n(d,4)+issued);
        var k=list(m.get("receipts"),7);
        int closed=n(k,0),paid=n(k,4);
        check(closed==paid+n(k,5)&&n(k,6)<=closed&&tickets==closed+n(k,1)+n(k,2)+n(k,3));
        var x=list(m.get("signals"),5);
        check(n(x,0)<=tickets&&n(x,1)<=tickets&&n(x,2)<=tickets&&n(x,3)<=issued&&n(x,4)<=rows);
        var t=list(m.get("transitions"),6);
        check(n(t,0)+n(t,1)==paid&&n(t,2)<=n(t,0)&&n(t,3)<=rows&&n(t,4)<=issued&&n(t,5)<=issued);
        var v=list(m.get("horizon"),3);
        var all=list(v.get(0),4);var fixed=list(v.get(1),4);var used=list(v.get(2),4);
        int inputs=0,settled=0,local=0;
        for(int j=0;j<4;j++){
            int q=n(all,j),r=n(fixed,j),u=n(used,j);
            check(r<=q&&u<=q);
            inputs+=q;settled+=r;local+=u;
        }
        check(inputs==tickets&&settled==closed&&local==n(t,5));
        var a=list(m.get("samples"),4);var b=list(m.get("fullRank"),3);
        check(n(a,0)==n(a,1)+n(a,2)+n(a,3));
        for(int j=0;j<3;j++)check(n(b,j)<=tickets&&n(b,j)<=n(a,j+1));
        finite(m.get("pairedLog"));
        text.append("\n逐期学习 ").append(paid).append(" 次 · 迟到结算 ").append(n(k,6))
                .append(" 次 · 未决 ").append(n(k,1)).append(" 次 · 过期 ").append(n(k,2)).append(" 次");
        text.append("\n按披露间隔分组的训练回执 ").append(fixed)
                .append(" · 局部模型入选 ").append(local).append(" 次");
        text.append("\n近段、中段、长段参照 ").append(n(a,1)).append(" / ").append(n(a,2))
                .append(" / ").append(n(a,3)).append(" · 包含配对残差 ").append(n(x,1)).append(" 期");
    }
    private static boolean controls(StringBuilder text,Map<String,Object> review,Score score,PolicySpecR27 s){
        var keys=new LinkedHashMap<String,Boolean>();
        for(Cut c:LagStudyR24.ARMS)keys.put(c.name(),LagStudyR24.required(c));
        long w=LagWordR24.word(s.ast);
        if(LagSearchR24.inverse(w)!=w)keys.put("INVERSE",false);
        if(trim(w)!=0)keys.put("SIMPLER",false);
        if(s.program!=null)keys.put("REFERENCE_CLOCK",false);
        if(review.containsKey("previousPolicy")){
            hash(review.get("previousPolicy"));hash(review.get("pairedPolicy"));
            new Score(review.get("previousResult"),score.n);check(count(review,"previousPosition",10)>0);
            keys.put("PARENT_AT_SAME_TARGET",true);
        }
        if(review.containsKey("otherPolicy")){
            hash(review.get("otherPolicy"));hash(review.get("otherMatched"));
            if(!s.policyHash().equals(review.get("otherMatched")))keys.put("DONOR_AT_SAME_TARGET",true);
        }
        boolean passed=CircuitReceiptR24.controls(text,review,score,keys,false);
        var effects=row(review.get("effects"));
        for(Object o:list(review.get("controls"),keys.size())){
            var test=row(o);String name=(String)test.get("cut");var paid=row(test.get("paid"));
            if("SINGLE".equals(name)){
                same(effects.get("joint"),paid.get("contributes"));
                text.append("\n加入配对项 · 共同出手 ").append(paid.get("joint")).append(" 次 · 换号 ")
                        .append(paid.get("changed")).append(" 次 · 新增命中 ").append(paid.get("rescued"))
                        .append(" · 损失 ").append(paid.get("harmed"));
            }
            if("NO_SET".equals(name))
                text.append("\n三选组合训练 · 换号 ").append(paid.get("changed")).append(" 次 · 新增命中 ")
                        .append(paid.get("rescued")).append(" · 损失 ").append(paid.get("harmed"));
            if("INVERSE".equals(name)||"SIMPLER".equals(name)){
                boolean better=count(paid,"valid",score.n)>=60&&count(paid,"joint",score.n)>=6
                        &&count(paid,"rescued",score.n)<count(paid,"harmed",score.n)
                        &&((Number)paid.get("netDeltaTenths")).intValue()<0
                        &&finite(paid.get("brierGain"))<0.&&finite(paid.get("logGain"))<0.
                        &&count(paid,"parentLongest",score.n)<=count(paid,"longest",score.n);
                same(effects.get("INVERSE".equals(name)?"reverse":"simplify"),better);
            }
        }
        if(!keys.containsKey("INVERSE"))same(effects.get("reverse"),false);
        if(!keys.containsKey("SIMPLER"))same(effects.get("simplify"),false);
        return passed;
    }
    static void append(StringBuilder text,Map<String,Object> r,int gen,String source){
        if(!any(r))return;
        var p=row(r.get(PLAN));String op=law(gen);
        check(research(p)&&source.equals(p.get("dataset"))&&gen==count(p,"generation",Integer.MAX_VALUE)
                &&"TRAIN_INDUCTION".equals(p.get("scope"))&&op.equals(p.get("law")));
        text.append("\n\n披露间隔与组合推导 · ").append(LagWordR24.SYMMETRIC.equals(op)?"无向边关联":"有向边外积");
        String state=(String)p.get("state");
        if(!"PROPOSED".equals(state)){
            check(!r.containsKey(REVIEW));
            check("NO_TRANSFER".equals(state)||"BUDGET_WAIT".equals(state)||"CONTRACT".equals(state));
            text.append("BUDGET_WAIT".equals(state)?" · 等待预算":" · 本轮没有符合条件的结构");return;
        }
        var s=PolicySpecR27.parse((String)p.get("formula"));var m=row(r.get(REVIEW));
        var bank=row(p.get("bank"));var selection=row(bank.get("champion"));
        check(LagStudyR24.tracks(s)&&s.meta.operator.equals(LagStudyR24.OP+op)&&s.meta.generation==gen
                &&s.meta.parents.isEmpty()&&s.ast.op.equals(op)&&s.fullJson().equals(p.get("formula"))
                &&s.policyHash().equals(p.get("child"))&&LagWordR24.valid(s.ast)
                &&s.position==count(selection,"position",10)&&op.equals(bank.get("law"))
                &&Long.toString(LagWordR24.word(s.ast)).equals(selection.get("word"))
                &&LagWordR24.topology(LagWordR24.word(s.ast)).equals(selection.get("topology"))
                &&MotionLineageR24.digest(p).equals(m.get("plan"))&&research(m));
        for(String field:new String[]{"build","generation","dataset","split"})same(m.get(field),p.get(field));
        int tested=count(bank,"paths",LagSearchR24.CAP);
        int fits=count(bank,"positions",tested*10),identified=count(bank,"supported",fits);
        check(tested>0&&identified>0&&count(bank,"seen",tested)<tested);
        hash(bank.get("checksum"));
        var cuts=list(bank.get("cuts"),4);
        for(int j=1;j<4;j++)check(n(cuts,j)>n(cuts,j-1)&&n(cuts,j)<=10000);
        var rows=list(selection.get("support"),3);var all=list(bank.get("support"),3);
        int total=0;
        for(int j=0;j<3;j++){
            check(n(rows,j)<=n(all,j)&&n(all,j)<=n(cuts,j+1)-n(cuts,j));total+=n(all,j);
        }
        same(bank.get("pairs"),total);
        var gains=list(selection.get("effects"),3);
        check(finite(gains.get(0))>0.&&finite(gains.get(1))>0.);
        boolean confirmed=n(rows,2)>=20&&finite(gains.get(2))>0.;
        same(bank.get("confirmed"),confirmed);
        text.append(" · 公式 ").append(s.policyHash().substring(0,12)).append("\n第 ").append(s.position)
                .append(" 位 · ").append(LagWordR24.describe(s.ast));
        text.append("\n训练前段 · 路径 ").append(tested).append(" · 通过第二段的位置与路径 ").append(identified).append('/').append(fits)
                .append(confirmed?" · 第三段方向一致":" · 第三段未支持");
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
        long attempts=Math.multiplyExact(((long)LagSearchR24.CAP*10+predicates)*(7+LagStudyR24.ARMS.size()),gen+1L);
        var calendar=ChronologyControlR24.reopen(m.get("calendar"),score,attempts);
        boolean pass=entered&&confirmed&&comparable&&calendar.passed()&&Boolean.TRUE.equals(tail.get("passed"))
                &&score.acts>0&&score.acts*100L>=score.n*15L&&score.hits*100L>=35L*score.acts
                &&count(values,"longestObservedActionLosses",score.acts)<=CertificateGateR27.MAX_LOSS_STREAK;
        same(pass,m.get("passed"));
        same(entered?pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN":"STUDY_ONLY",m.get("state"));
        text.append(pass?" · 通过开发检验，仍需独立验证":" · 尚未证明稳定增益");
    }
    private LagReceiptR24(){}
}
