package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;

/** A read-only account of issued controls, including failures. Verify
 * the actual raw moments, issued denominators and decision before any
 * explanatory text is returned. No replay or retraining on the UI. */
final class SurfaceReceiptR24 {
    private static final int MAX=10000;
    static boolean keep(String key){
        if(NEXT.equals(key)||PREVIOUS.equals(key))return true;
        for(String law:FactorLawR24.ALL)if((KEY+law).equals(key)||(PAIR+law).equals(key))return true;
        return false;
    }
    static boolean any(Map<String,Object> record){
        for(String k:record.keySet())if(keep(k))return true;
        return false;
    }
    static int[] cells(Map<String,Object> paper,String key,int size,int bound){
        var values=list(paper.get(key),size);int[] result=new int[size];
        for(int i=0;i<size;i++){
            long n=number(values.get(i));check(n>=0&&n<=bound);result[i]=(int)n;
        }
        return result;
    }
    static Audit detail(Map<String,Object> paper,int end){
        var x=cells(paper,"inputs",5,end);var r=cells(paper,"settled",6,end);
        var l=cells(paper,"clocks",5,end);var edges=cells(paper,"edges",2,end);
        var m=cells(paper,"atoms",5,10*end);var diff=cells(paper,"sameReceipt",4,end);
        check(x[0]+x[1]==end&&x[2]+x[3]==x[0]&&x[4]<=x[2]&&r[0]+r[3]+r[4]+r[5]==x[0]
                &&r[1]<=Math.min(r[0],x[2])&&r[2]<=r[0]&&r[3]<=WAIT&&l[3]<=r[0]&&l[4]<=r[0]);
        check(edges[1]<=edges[0]&&edges[0]<=x[0]&&diff[0]<=r[1]&&diff[1]<=diff[0]
                &&diff[2]+diff[3]<=diff[1]);
        for(Object scale:list(paper.get("calibration"),2))check(finite(scale)>=0&&finite(scale)<=1);
        var a=new Audit();a.interactions=x[4];a.receipts=r[0];a.late=r[2];a.expired=r[4];
        a.mainChanges=l[0];a.jointChanges=l[1];a.distinctClocks=l[2];a.path.late=m[1];a.window.late=m[3];
        a.edges=edges[0];a.usedEdges=edges[1];a.common=diff[0];a.selectedOther=diff[1];
        a.third.late=count(paper,"intervalLate",end);
        var evidence=row(paper.get("conditional"));var paths=a.paths=new RankOddsR24(true);
        paths.scored=count(evidence,"scored",Math.min(a.receipts,a.edges));
        paths.changed=count(evidence,"changed",a.edges);
        paths.dominant=count(evidence,"dominant",a.edges);
        paths.alone=count(evidence,"reopened",Math.min(paths.changed,paths.dominant));
        paths.resets=count(evidence,"retired",paths.scored*RankOddsR24.PATHS);
        paths.stale=count(evidence,"stale",paths.scored*RankOddsR24.PATHS);
        paths.edge=Math.toIntExact(number(evidence.get("edge")));paths.high=finite(evidence.get("peak"));
        check(paths.dominant==0?paths.edge==-1&&paths.high==0:
                paths.edge>=0&&paths.edge<RankOddsR24.PATHS&&paths.high>RankOddsR24.PRICE);
        var recorded=row(paper.get("routing"));var choices=a.routing=new RankChoiceR24(true,true);
        var z=cells(recorded,"choices",7,end);var v=cells(recorded,"confidence",4,end);
        check(z[1]<=z[0]&&z[2]<=z[0]&&z[3]+z[4]==z[2]&&z[5]<=z[3]&&z[6]<=z[4]&&z[5]+z[6]<=z[1]
                &&v[0]<=a.receipts&&v[1]<=x[0]&&v[2]<=x[3]);
        choices.disagreements=z[0];choices.switched=z[1];choices.exclusive=z[2];
        choices.wouldGain=z[3];choices.wouldLose=z[4];choices.gained=z[5];choices.lost=z[6];
        choices.learned=v[0];choices.softened=v[1];choices.withheld=v[2];choices.cleared=v[3];
        choices.brier=finite(recorded.get("brierGain"));check(Math.abs(choices.brier)<=v[0]);
        a.corrected=diff[2];a.damaged=diff[3];a.logGain=finite(paper.get("allForecastLogGain"));
        a.brierGain=finite(paper.get("allForecastBrierGain"));
        if(paper.containsKey("factors"))a.factors=FactorSheetR24.read(row(paper.get("factors")),x[0],r[0],x[2],v[2]);
        return a;
    }
    private static int[] actions(Map<String,Object> paper,String key,int due){
        var values=list(paper.get(key),6);int[] q=new int[values.size()];
        for(int i=0;i<q.length;i++)q[i]=Math.toIntExact(number(values.get(i)));
        check(0<=q[2]&&q[2]<=q[1]&&q[1]<=q[0]&&q[0]<=due&&q[3]==99*q[2]-30*q[1]);
        check(q[4]>=0&&q[4]<=q[1]-q[2]&&q[4]*(1L+q[2])>=q[1]-q[2]&&q[5]>=30*q[4]&&q[5]<=30*(q[1]-q[2]));
        return q;
    }
    static ArrivalFitnessR24.Fold fold(Map<String,Object> m,int n){
        var f=new ArrivalFitnessR24.Fold();
        f.due=count(m,"due",n);
        int[] p=actions(m,"base",f.due),q=actions(m,"trial",f.due);
        f.oldAvailable=p[0];f.oldActs=p[1];f.oldHits=p[2];f.oldNet=p[3];f.oldWorst=p[4];f.oldDrawdown=p[5];
        f.available=q[0];f.acts=q[1];f.hits=q[2];f.net=q[3];f.worst=q[4];f.drawdown=q[5];
        f.changes=count(m,"changes",f.due);f.overlap=count(m,"overlap",Math.min(f.available,f.oldAvailable));
        check(f.overlap>=f.available+f.oldAvailable-f.due);
        f.added=count(m,"added",f.acts);f.removed=count(m,"removed",f.oldActs);
        check(f.added+f.removed<=f.changes&&f.acts-f.added==f.oldActs-f.removed);
        int[] late=cells(m,"shortPrefix",3,f.due);f.late=late[0];f.lateActions=late[1];f.lateChange=late[2];
        check(f.lateActions<=Math.min(f.late,f.acts)&&f.lateChange<=Math.min(f.late,f.changes));
        f.score=finite(m.get("logGain"));f.absolute=finite(m.get("overUniform"));f.brier=finite(m.get("brierGain"));
        f.noise=finite(m.get("squaredUtilityDelta"));
        check(f.noise>=0&&f.noise<=9801.*f.changes&&f.noise==StrictMath.rint(f.noise));
        same(m,SurfaceStudyR24.foldRecord(f));return f;
    }
    static boolean train(Map<String,Object> plan,List<String> ids,int[] cuts){
        boolean good=true;int at=0;
        var references=new ArrayList<String>();
        if(HankelScreenR24.kind((String)plan.get("law"))){
            for(Cut cut:HankelReviewR24.TRAIN)references.add(cut.name());
        }else if(AllocationPolicyR24.kind((String)plan.get("law"))){
            references.add(Cut.NO_WORD.name());references.add(Cut.OLD_SURFACE.name());
        }else references.add(Cut.LAG_ONLY.name());
        if(FactorLawR24.program((String)plan.get("law")))references.add(Cut.NO_RULES.name());
        references.addAll(ids);
        for(Object raw:list(plan.get("train"),references.size())){
            var item=row(raw);check(references.get(at).equals(item.get("reference")));
            check(finite(item.get("scale"))>0);int i=1;boolean pass=true;
            for(Object window:list(item.get("folds"),3)){
                var f=fold(row(window),cuts[i+1]-cuts[i]);
                pass&=i==3?f.stronger():f.adequate()&&f.value()>0;
                i++;
            }
            same(item.get("passed"),pass);good&=pass;at++;
        }
        same(plan.get("trainGain"),good);return good;
    }
    private static boolean control(Map<String,Object> m,Map<String,Object> observed,Score full,Audit a,
                                   String name,Cut cut,StringBuilder out){
        check(name.equals(m.get("arm"))&&finite(m.get("tau"))>0);
        var reference=row(m.get("control"));var ref=new Score(reference,full.n);
        var p=row(m.get("paired"));var pair=new Contrast(full,reference,p);
        var q=fold(row(m.get("quality")),full.n);
        check(q.acts<=full.acts&&q.oldActs<=ref.acts&&q.hits<=full.hits&&q.oldHits<=ref.hits);
        int n=count(p,"valid",full.n);
        var x=row(m.get("exchanges"));
        int changed=count(x,"changed",count(x,"compared",Math.min(n,full.acts)));
        int won=count(x,"won",changed),lost=count(x,"lost",changed-won);
        int opened=count(x,"opened",full.acts),held=count(x,"held",ref.acts);
        int hits=count(x,"openedHits",opened),spared=count(x,"heldHits",held);
        int singles=count(x,"one",changed);
        int third=count(x,"third",singles),thirdWon=count(x,"thirdWon",Math.min(won,third));
        count(x,"thirdLost",Math.min(lost,third-thirdWon));
        int additions=count(x,"added",Math.min(won,singles));
        count(x,"removed",Math.min(lost,singles-additions));
        check(opened+held<=n&&number(x.get("rankGain"))==won-lost);
        double time=hits-spared-StatsR27.BASE*(opened-held);
        check(close(time,finite(x.get("timeGain"))));
        check(close(won-lost+time,n==0?0:n*finite(p.get("meanUtilityDifference"))));
        boolean gain=pair.won&&q.stronger()&&full.acts>0&&ref.acts>0
                &&count(observed,"longestObservedActionLosses",full.acts)<=count(reference,"longestObservedActionLosses",ref.acts)
                &&full.hits*(long)ref.acts>ref.hits*(long)full.acts
                &&finite(observed.get("meanTop3Brier"))<finite(reference.get("meanTop3Brier"))&&won>lost;
        same(m.get("gain"),gain);
        String state=(String)m.get("state");
        if(cut==Cut.FROZEN){check("FROZEN_EMPTY".equals(state)&&ref.valid==0&&!gain);return true;}
        if("INACTIVE_IDENTICAL".equals(state)){
            check(inactive(cut,a)&&!gain&&n==full.valid&&count(p,"changed",n)==0);
            same(observed,reference);return true;
        }
        check((gain?"PAIRED_GAIN":"NO_PAIRED_GAIN").equals(state));
        if(a.temporal!=null&&(cut==Cut.POOLED||cut==Cut.NO_SUBSET||cut==Cut.NO_CHANGE||cut==Cut.NO_MINOR
                ||cut==Cut.NO_SITE||HankelReviewR24.TRAIN.contains(cut))){
            String title=cut==Cut.POOLED?"合并两路权重":cut==Cut.LINEAR?"去高阶交互":cut==Cut.RAW_LINEAR?"只留线性时序":
                    cut==Cut.NO_EXTENSION?"期限到即停":cut==Cut.NO_CONDITIONAL?"只学整期响应":cut==Cut.NO_SITE?"去目标位直接项":cut==Cut.NO_MINOR?"去其他位置约束项":
                    cut==Cut.NO_BOUNDARY?"去前三名边界学习":cut==Cut.NO_SUBSET?"去条件组合":cut==Cut.NO_CHANGE?"去近期断点":
                    cut==Cut.NO_RANGE?"去跨尺度拟合":cut==Cut.OLD_FIELD?"原排列条件模型":"原双因子曲面";
            out.append("\n对照 · ").append(title);
            if(ref.acts>0)out.append(" ").append(ref.hits).append("/").append(ref.acts);
            else out.append(" · 无出号");
            out.append(" · 换号净命中 ").append(won-lost)
                    .append(String.format(Locale.ROOT," · 时机差 %+.2f",time));
        }
        if(a.assignment!=null&&(cut==Cut.NO_WORD||cut==Cut.OLD_SURFACE||cut==Cut.NO_ASSIGNMENT
                ||cut==Cut.OTHER||cut==Cut.REORDER||cut==Cut.LOCAL_ONLY||cut==Cut.NO_EDIT||cut==Cut.BASE_EDIT||cut==Cut.LINEAR_EDIT)){
            String title=cut==Cut.NO_WORD?"仅原始场":cut==Cut.OLD_SURFACE?"原双因子曲面":
                    cut==Cut.NO_EDIT?"全采纳新增项":cut==Cut.BASE_EDIT?"保留前项排序":cut==Cut.LINEAR_EDIT?"去换号交互项":
                    cut==Cut.LOCAL_ONLY?"仅局部互换证据":cut==Cut.NO_ASSIGNMENT?"去排列约束":cut==Cut.OTHER?"换条件似然":"换组合方式";
            out.append("\n对照 · ").append(title);
            if(ref.acts>0)out.append(" ").append(ref.hits).append("/").append(ref.acts);
            else out.append(" · 无出号");
            out.append(" · 换号净命中 ").append(won-lost).append(String.format(Locale.ROOT," · 时机差 %+.2f",time));
        }
        if(cut==Cut.LAG_ONLY||cut==Cut.NO_LINK||cut==Cut.DENSE_ONLY||cut==Cut.UNSPLIT
                ||cut==Cut.NO_RULES||cut==Cut.ONE_SPLIT||cut==Cut.NO_AXES||cut==Cut.NO_RESTART){
            String label=cut==Cut.NO_RULES?"去条件树":cut==Cut.ONE_SPLIT?"单层分支":cut==Cut.NO_AXES?"仅原始轴":
                    cut==Cut.NO_RESTART?"停用反转重学":cut==Cut.DENSE_ONLY?"仅完整矩阵":cut==Cut.LAG_ONLY?"去交互":cut==Cut.NO_LINK?"去跨期响应":"固定窗口";
            out.append("\n对照 · ").append(label);
            if(ref.acts>0)out.append(" ").append(ref.hits).append("/").append(ref.acts);
            else out.append(" · 无出号");
            out.append(" · 换号净命中 ").append(won-lost)
                    .append(String.format(Locale.ROOT," · 时机差 %+.2f",time));
        }
        return gain;
    }
    static Audit readDetail(Map<String,Object> paper,int end,String role){
        if(HankelScreenR24.kind(role)){
            check(paper.size()==1);
            var a=new Audit();
            a.temporal=HankelBookR24.read(row(paper.get("temporal")),end,HankelScreenR24.PATH.equals(role));
            return a;
        }
        check(!paper.containsKey("temporal"));
        if(!AllocationPolicyR24.kind(role)){
            check(!paper.containsKey("assignment"));
            return detail(paper,end);
        }
        check(paper.size()==1);
        var a=new Audit();
        a.assignment=AllocationReviewR24.read(row(paper.get("assignment")),end,role);
        return a;
    }
    private static void show(StringBuilder out,Map<String,Object> plan,Object raw,Map<String,Object> previous,
                             int gen,String source,String role){
        check(role.equals(plan.get("law"))&&SCOPE.equals(plan.get("scope"))&&ABI.equals(plan.get("abi"))
                &&count(plan,"generation",Integer.MAX_VALUE)==gen&&Boolean.FALSE.equals(plan.get("formal"))
                &&(source==null||source.equals(plan.get("dataset"))));
        boolean program=FactorLawR24.program(role);
        String original=FactorLawR24.source(role);
        boolean allocation=AllocationPolicyR24.kind(role);
        var origin=row(AllocationPilotR24.catalog(previous,role).get(original));
        var d=decode(origin);var p=d.child(role,gen);
        check(p.fullJson().equals(plan.get("formula"))&&d.key.equals(plan.get("key"))&&d.family.equals(plan.get("shape"))
                &&previous.get("seal").equals(plan.get("source"))&&previous.get("dataset").equals(plan.get("dataset")));
        same(origin.get("matrix"),plan.get("matrix"));same(previous.get("pilots"),plan.get("pilots"));
        same(p.meta.parents,plan.get("parents"));
        boolean temporal=HankelScreenR24.kind(role);
        if(temporal){
            same(previous.get(AllocationPilotR24.PROBES),plan.get(AllocationPilotR24.PROBES));
            same(previous.get(HankelScreenR24.PROBES),plan.get(HankelScreenR24.PROBES));
            same(origin.get(HankelScreenR24.PAPER),plan.get(HankelScreenR24.PAPER));
            var test=row(plan.get(HankelScreenR24.PAPER));
            out.append(HankelScreenR24.PATH.equals(role)?"\n相邻期方向与多尺度响应":"\n多尺度对称交互与响应")
                    .append(" · 逐段冻结 ").append(((List<?>)test.get("schedule")).size()).append(" 个方向 · 后续考察 ")
                    .append(test.get("evaluated")).append(" 期");
        }else if(allocation){
            same(previous.get(AllocationPilotR24.PROBES),plan.get(AllocationPilotR24.PROBES));
            same(origin.get(AllocationPilotR24.FIELD),plan.get(AllocationPilotR24.FIELD));
            out.append(AllocationPolicyR24.PAIR.equals(role)?"\n双位互换条件模型":"\n三位有向轮换条件模型");
        }else out.append(TENSOR.equals(original)?"\n转移、强度与间隔的三元作用":JOINT.equals(original)?"\n双因子交互曲面":"\n三期轨迹的有向面积");
        if(program)out.append(" · 条件树");
        out.append(" · 第 ").append(p.position).append(" 位 · ").append(p.policyHash(),0,10);
        out.append("\n").append(PolicyAstR27.describe(p.ast));
        int tests=controls(role).size()+p.meta.parents.size();
        ResearchSheetR24.verdict(out,plan,raw,tests);
        if(!"PROPOSED".equals(plan.get("state")))return;
        check(p.policyHash().equals(plan.get("child")));
        int[] cuts=cells(plan,"bounds",5,MAX);
        for(int j=1;j<5;j++)check(cuts[j]>cuts[j-1]);
        check(cuts[0]==count(previous,"from",MAX)&&cuts[1]==count(previous,"end",MAX));
        int until=count(plan,"until",MAX);
        verifyCost(plan,p,d,cuts[4],until);
        boolean ok=train(plan,p.meta.parents,cuts);
        var learning=readDetail(row(plan.get("learning")),cuts[4],role);
        check(program==(learning.factors!=null));
        if(temporal)check(learning.temporal.retained(row(plan.get(HankelScreenR24.PAPER))));
        var report=row(raw);
        if("NOT_EXECUTED".equals(report.get("state"))){
            out.append(" · ").append(verifyStop(plan,report).text);return;
        }
        var observed=row(report.get("full"));var full=new Score(observed,count(observed,"opportunities",MAX));
        int end=cuts[4]+full.n;
        check(end==until);
        var audit=readDetail(row(report.get("learning")),end,role);
        check(program==(audit.factors!=null));
        if(program)ok&=audit.factors.improved();
        ok&=full.acts>0&&100L*full.hits>=35L*full.acts&&100L*full.acts>=15L*full.n
                &&count(observed,"longestObservedActionLosses",full.acts)<=CertificateGateR27.MAX_LOSS_STREAK;
        if(temporal){
            check(audit.temporal.retained(row(plan.get(HankelScreenR24.PAPER))));
            ok&=audit.temporal.improved();
            audit.temporal.append(out);
        }else if(allocation){
            ok&=AllocationReviewR24.improved(audit.assignment);
            AllocationReviewR24.append(out,role,audit.assignment);
        }else{
            ok&=audit.interactions>0&&audit.corrected>audit.damaged&&audit.logGain>0&&audit.brierGain>=0;
            out.append("\n训练及筛选已读回 ").append(audit.receipts).append(" 期 · 迟到 ").append(audit.late)
                    .append(" · 过期 ").append(audit.expired);
            out.append("\n独立分段 · 单因子切换 ").append(audit.mainChanges).append(" 次 · 交互切换 ")
                    .append(audit.jointChanges).append(" 次 · 跨期响应采用 ").append(audit.usedEdges).append("/").append(audit.edges);
            var paths=audit.paths;
            out.append("\n跨期误差改动 ").append(paths.changed).append(" 次 · 路径证据足额 ")
                    .append(paths.dominant).append(" 次 · 反转重学 ").append(paths.resets).append(" 条");
            var rules=audit.routing;
            out.append("\n换号采纳 ").append(rules.switched).append("/").append(rules.disagreements)
                    .append(" · 已揭晓独占命中 ").append(rules.exclusive).append(" · 采纳后改对 ")
                    .append(rules.gained).append(" · 改错 ").append(rules.lost);
            out.append("\n时机反馈 ").append(rules.learned).append(" 期 · 下调 ").append(rules.softened)
                    .append(" · 停用 ").append(rules.withheld);
            out.append("\n共同预测 ").append(audit.common).append(" 期 · 交互换号 ").append(audit.selectedOther)
                    .append(" · 改对 ").append(audit.corrected).append(" · 改错 ").append(audit.damaged);
            if(program)audit.factors.append(out,role);
        }
        int k=0;
        for(Object item:list(report.get("controls"),tests)){
            int ix=k-p.meta.parents.size();Cut cut=ix<0?null:controls(role).get(ix);
            ok&=control(row(item),observed,full,audit,cut==null?p.meta.parents.get(k):cut.name(),cut,out);
            k++;
        }
        long attempts=temporal?HankelReviewR24.attempts(gen,tests,plan,audit.temporal):
                allocation?AllocationReviewR24.attempts(gen,tests,plan,audit.assignment):
                attempts(gen,tests,number(plan.get("pilots")),audit.factors);
        ok&=ChronologyControlR24.reopen(report.get("calendar"),full,attempts).passed();
        same(report.get("passed"),ok);
    }
    static void append(StringBuilder text,Map<String,Object> record,int gen,String source){
        if(!any(record))return;
        Map<String,Object> past=null;
        for(String key:Arrays.asList(PREVIOUS,NEXT)){
            if(record.get(key)==null)continue;
            var ticket=row(record.get(key));validate(ticket);
            check((source==null||source.equals(ticket.get("dataset")))
                    &&count(ticket,"generation",Integer.MAX_VALUE)==(NEXT.equals(key)?gen:gen-1));
            if(PREVIOUS.equals(key)){past=ticket;continue;}
            text.append("\n下一代因子研究 · 可配 ").append(ticket.get("pairs")).append(" 组 · 实测矩阵 ")
                    .append(ticket.get("pilots")).append(" 组 · 三元实测 ").append(ticket.get("measuredTriples"))
                    .append("/").append(ticket.get("triples")).append(" · 提名 ").append(row(ticket.get("designs")).size()).append(" 个");
            if(ticket.get(HankelScreenR24.PROBES)!=null)
                text.append("\n时序交互候选 · 跨段考察 ").append(ticket.get(HankelScreenR24.PROBES))
                    .append(" 组 · 提名 ").append(HankelScreenR24.designs(ticket).size()).append(" 个");
            if(ticket.get(AllocationPilotR24.PROBES)!=null)
                text.append("\n全排列候选 · 跨段考察 ").append(ticket.get(AllocationPilotR24.PROBES))
                    .append(" 组 · 提名 ").append(AllocationPilotR24.assignments(ticket).size()).append(" 个");
        }
        for(String role:FactorLawR24.ALL){
            Object p=record.get(KEY+role),q=record.get(PAIR+role);
            if(p==null){check(q==null);continue;}
            check(past!=null);show(text,row(p),q,past,gen,source,role);
        }
    }
    private SurfaceReceiptR24(){}
}
