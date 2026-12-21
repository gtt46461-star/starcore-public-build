package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.TripleLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24.Cut;

/** Reopen a development result on the existing research screen. Preserve
 * the distinction between a ranked triple, a selected action and the
 * absence of a legal matrix. Neither a fit nor a routed input is a win. */
final class TripleReceiptR24 {
    static boolean keep(String k){return PLAN.equals(k)||REVIEW.equals(k);}
    static boolean any(Map<String,Object> m){return m.containsKey(PLAN)||m.containsKey(REVIEW);}
    private static void hash(Object x){check(x instanceof String&&((String)x).matches("[0-9a-f]{64}"));}
    private static int n(List<?> values,int i){
        Object v=values.get(i);
        check(v instanceof Integer||v instanceof Long);
        long x=((Number)v).longValue();check(x>=0&&x<=6000000);return (int)x;
    }
    /** Recompute all response projections and their direction. Reject
     * a self-consistent display checksum with inconsistent counts. */
    private static boolean evidence(Map<String,Object> x,Map<String,Object> bank,List<?> cuts){
        var rows=list(x.get("support"),4);var all=list(bank.get("transitions"),3);
        var available=list(x.get("available"),3);var issued=list(bank.get("before"),3);
        var cells=list(x.get("cells"),4);var means=list(x.get("contrast"),4);
        var gains=list(x.get("gain"),4);var noise=list(x.get("variance"),4);
        var effective=list(x.get("effective"),4);var weights=list(x.get("direction"),10);
        double shrink=finite(x.get("shrink"));check(shrink>0.&&shrink<=1.);
        int total=0;
        for(int j=0;j<4;j++){
            if(j<3)check(n(rows,j)<=n(all,j)&&n(all,j)<=n(cuts,j+1)-n(cuts,j)
                    &&n(available,j)<=n(rows,j)&&n(available,j)<=n(issued,j)&&n(issued,j)<=n(all,j));
            else check(n(rows,3)==n(available,2));
            var cell=list(cells.get(j),8);var q=list(means.get(j),10);
            int min=Integer.MAX_VALUE,sum=0;
            double factor=0.,gain=0.,norm=0.,zero=0.;
            for(int k=0;k<8;k++){
                int v=n(cell,k);sum+=v;min=Math.min(min,v);
                if(v>0)factor+=1./v;
                if(j==3)check(v<=n(list(cells.get(2),8),k));
            }
            check(sum==n(rows,j));
            double volume=finite(effective.get(j)),actual=finite(gains.get(j)),variance=finite(noise.get(j));
            check(variance>=0.&&variance<=.125+1.e-12);
            for(int k=0;k<10;k++){
                double d=finite(q.get(k)),w=finite(weights.get(k));
                check(Math.abs(d)<=.5+1.e-10);
                zero+=d;norm+=d*d;gain+=2.*d*w-w*w;
                if(j==0)check(close(w,d*shrink));
            }
            check(close(zero,0.));
            if(j==0)check(norm>variance&&close(shrink,1.-variance/norm));
            if(j<2){check(min>=2&&actual>0.);total+=sum;}
            if(volume==0.)check(j>=2&&norm==0.&&actual==0.&&variance==0.);
            else check(min>=2&&close(volume,64./factor)&&close(gain,actual));
        }
        double scale=2./(1./finite(effective.get(0))+1./finite(effective.get(1)));
        check(close(finite(x.get("merit")),scale*Math.min(finite(gains.get(0)),finite(gains.get(1)))
                -StrictMath.log((n(cuts,2)-n(cuts,0))/(double)total)));
        return finite(effective.get(2))>=20.&&finite(effective.get(3))>=20.
                &&finite(gains.get(2))>0.&&finite(gains.get(3))>0.;
    }
    private static boolean routing(StringBuilder text,Map<String,Object> m,Score s,String op,int cutoff){
        var d=list(m.get("calendar"),6);
        int rows=n(d,0),tickets=n(d,3),issued=n(d,5);
        check(rows<=10000&&rows==s.n+cutoff&&rows==n(d,1)+n(d,2)+tickets&&tickets==n(d,4)+issued);
        var k=list(m.get("receipts"),7);
        int closed=n(k,0),paid=n(k,4);
        check(closed==paid&&n(k,5)==0&&n(k,6)<=closed&&tickets==closed+n(k,1)+n(k,2)+n(k,3));
        var h=list(m.get("history"),6);
        int updates=n(h,3);
        check(n(h,0)==n(h,1)&&n(h,0)<=n(d,1)+n(d,2)&&n(h,2)<=n(h,1)&&updates==paid+n(h,1));
        check(updates<=rows&&n(h,4)<=updates&&n(h,5)<=updates&&
                (updates==0?n(h,4)+n(h,5)==0:n(h,4)>0&&n(h,5)>0&&(long)n(h,4)*n(h,5)>=updates));
        var t=list(m.get("transitions"),6);
        check(n(t,0)<=rows&&n(t,1)<=tickets);
        if(TripleRuleR24.SLOT.equals(op))check(n(t,1)==0);
        for(int j=2;j<6;j++)check(n(t,j)<=paid);
        var v=list(m.get("horizon"),2);
        var all=list(v.get(0),4);var fixed=list(v.get(1),4);
        var heads=list(m.get("heads"),TripleSwitchR24.HEADS);var cells=list(m.get("cells"),8);
        int inputs=0,settled=0,used=0,examples=0;
        for(int j=0;j<4;j++){
            int q=n(all,j),r=n(fixed,j);check(r<=q);
            inputs+=q;settled+=r;used+=n(heads,j);examples+=n(cells,j)+n(cells,j+4);
        }
        for(int j=4;j<heads.size();j++)used+=n(heads,j);
        check(inputs==tickets&&settled==closed&&used==issued&&examples==updates);
        var duel=list(m.get("ranked"),6);var p=list(m.get("reliability"),4);
        int fair=n(duel,0),wins=n(duel,1),votes=n(duel,2),support=n(duel,3),forNew=n(duel,4);
        int switches=n(t,2);
        check(fair<=paid&&fair<=issued&&wins<=fair&&support<=votes&&votes<=5*paid
                &&forNew<=support&&n(duel,5)<=switches);
        check(switches==0?support==0:2*forNew>support&&support>=switches*2);
        double initial=finite(p.get(0)),calibrated=finite(p.get(1)),before=finite(p.get(2)),after=finite(p.get(3));
        check(initial<=fair+1.e-7&&initial+1.e-7>=calibrated&&calibrated+1.e-7>=.3*fair
                &&before>=0.&&before<=fair&&after>=0.&&after<=fair);
        var r=list(m.get("alarms"),11);var law=list(m.get("latestRule"),6);
        int fresh=n(r,0),late=n(r,1),changes=n(r,2),split=n(r,6),trained=n(r,7),won=n(r,8);
        check(fresh+late==paid&&fresh<=n(fixed,0)&&changes==n(r,3)+n(r,4)+n(r,5)+n(r,9)&&n(r,10)<=split
                &&changes<=fresh&&split<=changes&&trained<=2*paid&&won<=switches);
        int why=n(law,0),span=n(law,1),samples=n(law,2),groups=n(law,3);
        int code=count(Collections.singletonMap("v",law.get(4)),"v",16777215);
        double gain=finite(law.get(5));
        if(changes==0)check(why+span+samples+groups+code+trained+won+n(heads,4)+n(heads,5)==0&&gain==0.);
        else{
            check(why>=1&&why<=MatrixBreakR24.TESTS+1&&span>=2&&span<=rows
                    &&(why==MatrixBreakR24.TESTS+1?span==samples&&n(r,9)>0:(span&(span-1))==0)
                    &&2*samples>=span&&samples<=span&&groups>=1&&groups<=8&&gain>0.);
            int unique=0;
            for(int j=0;j<8;j++){
                int leaf=code>>>(j*3)&7;
                check(leaf<=unique);
                if(leaf==unique)unique++;
            }
            check(unique==groups&&(groups<=1||split>0));
        }
        check(finite(m.get("loss"))>=0.);finite(m.get("logGain"));
        text.append("\n累计学习 ").append(updates).append(" 次 · 预测后反馈 ").append(paid)
                .append(" 次 · 仅补训 ").append(n(h,1)).append(" 次 · 未决 ").append(n(k,1)).append(" 次");
        text.append("\n已披露批次 ").append(n(h,4)).append(" · 最大同批 ").append(n(h,5))
                .append(" 期 · 切换 ").append(n(t,2)).append(" 次 · 局部重学 ").append(n(t,3)).append(" 次");
        text.append("\n低阶、联合、纯交互、局部、两条新规则分别预测 ").append(heads).append(" 次");
        text.append("\n按时反馈 ").append(fresh).append(" 次 · 延后或跨期 ").append(late)
                .append(" 次 · 有效分歧 ").append(votes).append(" 对");
        if(fair>0)text.append(String.format(Locale.ROOT,
                "\n全程可比较排名 %d/%d · 预估 %.2f%% → %.2f%% · 均方误差 %.4f → %.4f",
                wins,fair,100.*initial/fair,100.*calibrated/fair,before/fair,after/fair));
        else text.append("\n全程可比较排名无样本");
        text.append("\n结构变化 ").append(changes).append(" 次 · 位置 ").append(n(r,3))
                .append(" · 配对 ").append(n(r,4)).append(" · 联合条件 ").append(n(r,5)).append(" · 优势反转 ").append(n(r,9));
        if(changes>0){
            text.append("\n已学习分组 ").append(split).append(" 次 · 沿用分组 ").append(n(r,10)).append(" 次 · 新规则学习 ").append(trained)
                    .append(" 次 · 取得预测权 ").append(won).append(" 次");
            text.append("\n最近变化的有效样本 ").append(samples).append('/').append(span)
                    .append(" · 八种条件对应 ").append(groups).append(" 组 ");
            for(int j=0;j<8;j++)text.append(1+(code>>>(3*j)&7));
        }
        return n(heads,0)<issued;
    }
    private static boolean controls(StringBuilder text,Map<String,Object> review,Score score,PolicySpecR27 s){
        var keys=new LinkedHashMap<String,Boolean>();
        for(Cut c:TripleStudyR24.ARMS)keys.put(c.name(),TripleStudyR24.required(c));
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
        int rewire=3,best=0;
        for(Object o:list(review.get("controls"),keys.size())){
            var test=row(o);String name=(String)test.get("cut");var paid=row(test.get("paid"));
            if("LOWER".equals(name)){
                same(effects.get("joint"),paid.get("contributes"));
                text.append("\n加入三项交互 · 共同出手 ").append(paid.get("joint")).append(" 次 · 换号 ")
                        .append(paid.get("changed")).append(" 次 · 新增命中 ").append(paid.get("rescued"))
                        .append(" · 损失 ").append(paid.get("harmed"));
            }
            if("NO_BACKFILL".equals(name))
                text.append("\n历史补训 · 换号 ").append(paid.get("changed")).append(" 次 · 新增命中 ")
                        .append(paid.get("rescued")).append(" · 损失 ").append(paid.get("harmed"));
            if(name.startsWith("DROP_")){
                boolean better=count(paid,"valid",score.n)>=60&&count(paid,"joint",score.n)>=6
                        &&count(paid,"rescued",score.n)<count(paid,"harmed",score.n)
                        &&((Number)paid.get("netDeltaTenths")).intValue()<0
                        &&finite(paid.get("brierGain"))<0.&&finite(paid.get("logGain"))<0.
                        &&count(paid,"parentLongest",score.n)<=count(paid,"longest",score.n);
                int value=-((Number)paid.get("netDeltaTenths")).intValue();
                if(better&&value>best){rewire=name.charAt(5)-'A';best=value;}
            }
        }
        same(effects.get("rewire"),rewire);
        text.append("\n下一步 · ").append(rewire<3?"改写第 "+(rewire+1)+" 条关系":
                Boolean.TRUE.equals(effects.get("joint"))?"扩展当前组合":"从新数据重新推导");
        return passed;
    }
    static void append(StringBuilder text,Map<String,Object> r,int gen,String source){
        if(!any(r))return;
        var p=row(r.get(PLAN));String op=law(gen);
        check(research(p)&&source.equals(p.get("dataset"))&&gen==count(p,"generation",Integer.MAX_VALUE)
                &&"TRAIN_INDUCTION".equals(p.get("scope"))&&op.equals(p.get("law")));
        text.append("\n\n三项条件交互 · ").append(TripleRuleR24.SLOT.equals(op)?"原位置":"三角环换位");
        String state=(String)p.get("state");
        if(!"PROPOSED".equals(state)){
            check(!r.containsKey(REVIEW));
            check("NO_TRANSFER".equals(state)||"BUDGET_WAIT".equals(state)||"CONTRACT".equals(state));
            text.append("BUDGET_WAIT".equals(state)?" · 等待预算":" · 本轮没有符合条件的结构");return;
        }
        var s=PolicySpecR27.parse((String)p.get("formula"));var m=row(r.get(REVIEW));
        var bank=row(p.get("bank"));var selection=row(bank.get("champion"));
        check(TripleStudyR24.tracks(s)&&s.meta.operator.equals(TripleStudyR24.OP+op)&&s.meta.generation==gen
                &&s.meta.parents.isEmpty()&&s.ast.op.equals(op)&&s.fullJson().equals(p.get("formula"))
                &&s.policyHash().equals(p.get("child"))&&TripleRuleR24.valid(s.ast)
                &&s.position==count(selection,"position",10)&&op.equals(bank.get("law"))
                &&Long.toString(TripleRuleR24.rule(s.ast)).equals(selection.get("program"))
                &&TripleRuleR24.topology(TripleRuleR24.rule(s.ast)).equals(selection.get("topology"))
                &&MotionLineageR24.digest(p).equals(m.get("plan"))&&research(m));
        for(String field:new String[]{"build","generation","dataset","split"})same(m.get(field),p.get(field));
        int tested=count(bank,"paths",TripleSearchR24.CAP);
        int fits=count(bank,"positions",tested*10),identified=count(bank,"supported",fits);
        check(tested>0&&identified>0&&count(bank,"seen",tested)<tested);
        hash(bank.get("checksum"));
        var cuts=list(bank.get("cuts"),4);
        for(int j=1;j<4;j++)check(n(cuts,j)>n(cuts,j-1)&&n(cuts,j)<=10000);
        boolean confirmed=evidence(selection,bank,cuts);
        var graph=row(bank.get("graph"));var activity=list(graph.get("activities"),8);
        same(graph.get("digest"),MotionLineageR24.digest(graph.get("trace")));
        check(n(activity,7)==tested&&n(activity,0)==n(cuts,1)-n(cuts,0)&&n(activity,1)<=n(activity,0));
        check(n(activity,6)<=n(activity,5)&&n(activity,3)<=TripleInductionR24.LIMIT&&fits==tested*10);
        var timed=list(selection.get("available"),3);var observed=list(selection.get("support"),4);
        same(bank.get("confirmed"),confirmed);
        text.append(" · 公式 ").append(s.policyHash().substring(0,12)).append("\n第 ").append(s.position)
                .append(" 位 · ").append(TripleRuleR24.describe(s.ast));
        text.append("\n训练前段 · 组合 ").append(tested).append(" · 通过第二段的位置与组合 ").append(identified).append('/').append(fits)
                .append(confirmed?" · 第三段方向一致":" · 第三段未支持");
        text.append("\n第三段 · 可在出号前计算 ").append(n(timed,2)).append('/').append(n(observed,2))
                .append(" · 关系替换 ").append(n(activity,6)).append(" 次");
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
        if(score.acts>0)text.append(String.format(Locale.ROOT,
                "\n开发段覆盖 %.2f%% · 按每期 3 单位、命中返 9.9 估算净额 %+.1f",
                100.*score.acts/score.n,(99L*score.hits-30L*score.acts)/10.));
        boolean used=routing(text,row(m.get("process")),score,op,count(tail,"to",10000));
        boolean comparable=controls(text,m,score,s);
        SetRegimeR24.describe(text,row(p.get("predicate")));
        SelectorTransferR24.describe(text,p,row(p.get("predicate")));
        long predicates=((Number)row(p.get("predicate")).get("comparisons")).longValue();
        check(predicates>=0);
        long attempts=Math.multiplyExact(((long)TripleSearchR24.CAP*10+predicates)*(7+TripleStudyR24.ARMS.size()),gen+1L);
        var calendar=ChronologyControlR24.reopen(m.get("calendar"),score,attempts);
        boolean pass=entered&&confirmed&&comparable&&used&&calendar.passed()&&Boolean.TRUE.equals(tail.get("passed"))
                &&score.acts>0&&score.acts*100L>=score.n*15L&&score.hits*100L>=35L*score.acts
                &&count(values,"longestObservedActionLosses",score.acts)<=CertificateGateR27.MAX_LOSS_STREAK;
        same(pass,m.get("passed"));
        same(entered?pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN":"STUDY_ONLY",m.get("state"));
        text.append(pass?" · 通过开发检验，仍需独立验证":" · 尚未证明稳定增益");
    }
    private TripleReceiptR24(){}
}
