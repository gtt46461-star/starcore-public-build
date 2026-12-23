package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProcessR24.*;

/** A bounded summary of the actual pre-selection searches and the subsequent
 * halving outcome. Never a source of labels, eligibility, trades or rewards. */
final class BoardProcessNoteR24 {
    private BoardProcessNoteR24(){}
    static final String KEY="jointMethods372",ABI="R24_JOINT_PROCESS_RECEIPT_1";
    static void measured(Map<String,Object> trial,BoardFieldR24.Stream selected){
        if(selected.journey!=null)trial.put(BoardJourneyR24.KEY,JourneyReportR24.record(selected));
        if(selected.spectrum!=null){
            BoardSpectrumTrialR24.record(trial,selected.spectrum.counts);return;
        }
        if(selected.motion!=null){
            trial.put("assignmentFit",selected.motion.settled);
            BoardTreeNoteR24.measured(trial,selected);return;
        }
        if(selected.epoch!=null){
            trial.put("assignmentFit",selected.epoch.filter.received);
            trial.put(EpochFitNoteR24.KEY,EpochFitNoteR24.report(selected.epoch));
            if(selected.epoch.choice!=null)trial.put(EpochFitNoteR24.PAIRS,EpochFitNoteR24.record(selected.epoch));
            return;
        }
        if(selected.alignment instanceof BoardAssignmentR24){
            var model=(BoardAssignmentR24)selected.alignment;
            trial.put("assignmentFit",model.updates);
            trial.put("assignmentBasis",model instanceof BoardInnovationR24?BoardInnovationR24.ABI:
                    model instanceof BoardCohortR24?BoardCohortR24.ABI:
                    model instanceof BoardMotifR24?BoardMotifR24.ABI:
                    model instanceof BoardContrastR24?BoardContrastR24.ABI:
                    model instanceof BoardNeuralR24?BoardNeuralR24.ABI:BoardOrderR24.ABI);
            trial.put("jointCells",model.learned);
            return;
        }
        if(selected.alignment instanceof BoardAdaptiveR24){
            trial.put("assignmentFit",((BoardAdaptiveR24)selected.alignment).updates);
            return;
        }
        if(!(selected.alignment instanceof BoardProcessR24))return;
        var learner=(BoardProcessR24)selected.alignment;
        trial.put("assignmentFit",learner.updates);
        if(learner.words!=null){
            trial.put("expanded",learner.words.issued-BoardWordsR24.ROOTS);
            trial.put("replaced",learner.words.replaced);
        }else trial.put("separated",learner.branches.specialized());
    }
    private static String kind(PolicySpecR27 p){
        return BoardBlendR24.blend(p.ast)?BoardBlendR24.OP:BoardPreferenceR24.base(p.ast);
    }
    private static int value(Map<String,Object> trial,String key){
        return trial.get(key) instanceof Number?((Number)trial.get(key)).intValue():0;
    }
    static void record(Map<String,Object> stats,int gen,String dataset,SuccessiveHalvingR27.Result result){
        Map<String,int[]> reached=new TreeMap<>();
        int[] roles=new int[8];
        var order=new BoardOrderAuditR24();
        for(var pool:Arrays.asList(result.survivors,result.retired)){
            for(var c:pool){
                if(!BoardProgramR24.root(c.spec)||PolicyContractR30.controlOnly(c.spec))continue;
                int[] a=reached.computeIfAbsent(kind(c.spec),unused->new int[7]);
                a[0]++;if(pool==result.survivors)a[1]++;
                if(c.trace!=null&&c.trace.order!=null&&BoardAssignmentR24.kind(kind(c.spec)))
                    order.collect(c.trace.order);
                if(c.trace!=null&&c.trace.routing!=null&&BoardRoutingR24.member(c.spec.ast)
                        &&!BoardBlendR24.blend(c.spec.ast)){
                    var q=c.trace.routing;
                    roles[0]++;if(pool==result.survivors)roles[1]++;
                    roles[2]+=q.eligible;roles[3]+=q.changed;
                    roles[4]+=q.signals;roles[5]+=q.redirected;
                    roles[6]+=q.saved;roles[7]+=q.lost;
                }
            }
        }
        Object studies=stats.get(BoardGrowthR24.KEY);
        if(studies instanceof List)for(Object o:(List<?>)studies){
            if(!(o instanceof Map))continue;
            Map<String,Object> m=row(o);
            if(!"PROPOSED".equals(m.get("state"))||m.get("policy")==null||!"H_TRAIN".equals(m.get("scope")))continue;
            String op=String.valueOf(m.get("domain"));
            if((!BoardSpectrumR24.kind(op)&&!BoardMotionTreeR24.kind(op)&&!BoardEpochR24.kind(op)&&!supports(op)&&!BoardAdaptiveR24.supports(op)&&!BoardAssignmentR24.kind(op))||!m.containsKey("assignmentFit"))continue;
            int[] a=reached.computeIfAbsent(op,unused->new int[7]);
            a[2]++;a[3]+=value(m,"assignmentFit");a[4]+=value(m,"expanded");
            a[5]+=value(m,"replaced");a[6]+=value(m,"separated");
        }
        var note=new LinkedHashMap<String,Object>();
        BoardRaceR24.publish(note,studies);
        JourneyReportR24.publish(note,studies);
        BoardScaleTrialR24.publish(note,studies);
        BoardTreeNoteR24.publish(note,studies);
        BoardSpectrumTrialR24.publish(note,studies);
        EpochFitNoteR24.publish(note,studies);
        BoardTransferR24.publish(note,studies);
        OrderedMovementR24.publish(note,studies);
        BoardAxisReceiptR24.publish(note,studies);
        BoardActionPairR24.publish(note,studies);
        if(stats.containsKey(BoardParentsR24.WAIT))note.put(BoardParentsR24.WAIT,
                new LinkedHashMap<>(row(stats.get(BoardParentsR24.WAIT))));
        if(note.isEmpty()&&reached.isEmpty()&&!stats.containsKey(BoardFeedbackR24.KEY))return;
        note.put("abi",ABI);note.put("generation",gen);note.put("dataset",dataset);
        note.put("scope","H_TRAIN_AND_SELECT");note.put("positions",1023);
        note.put("formal",false);note.put("independent",false);
        var byLaw=new LinkedHashMap<String,Object>();
        for(var e:reached.entrySet()){
            List<Integer> a=new ArrayList<>();
            for(int z:e.getValue())a.add(z);
            byLaw.put(e.getKey(),a);
        }
        note.put("outcomes",byLaw);
        BoardAtomPriorR24.publish(note,studies);
        order.publish(note);
        if(roles[0]>0){
            var summary=new ArrayList<Integer>();
            for(int n:roles)summary.add(n);
            note.put("siteContest",summary);
            note.put("siteContestScope","H_SELECT");
        }
        Object input=stats.get(BoardFeedbackR24.KEY);
        if(input instanceof Map){
            var r=row(input);
            note.put("observed",Arrays.asList(r.get("state"),value(r,"available"),value(r,"observations"),
                    value(r,"eligible"),value(r,"nomination")));
        }
        stats.put(KEY,note);
    }
    static int val(List<?> values,int index,int high){
        long x=ResearchSignalR24.number(values.get(index));
        check(x>=0&&x<=high);return (int)x;
    }
    static void append(StringBuilder out,Map<String,Object> stats,int gen,String source){
        if(!stats.containsKey(KEY))return;
        var m=row(stats.get(KEY));
        check(ABI.equals(m.get("abi"))&&source.equals(m.get("dataset"))&&"H_TRAIN_AND_SELECT".equals(m.get("scope"))
                &&count(m,"generation",Integer.MAX_VALUE)==gen&&count(m,"positions",1023)==1023
                &&Boolean.FALSE.equals(m.get("independent"))&&Boolean.FALSE.equals(m.get("formal")));
        var methods=row(m.get("outcomes"));
        int screened=0,survived=0,ordered=0,segments=0,measurements=0,choices=0,paired=0;
        StringBuilder lines=new StringBuilder();
        check(methods.size()<=BoardProgramR24.OPS.length+10);
        for(var entry:methods.entrySet()){
            String op=entry.getKey();
            check(BoardSpectrumR24.kind(op)||BoardMotionTreeR24.kind(op)||BoardInnovationR24.OP.equals(op)||BoardBlendR24.OP.equals(op)||BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op)||BoardCohortR24.OP.equals(op)||BoardMotifR24.OP.equals(op)||Arrays.asList(BoardProgramR24.OPS).contains(op));
            var a=list(entry.getValue(),7);check(a.size()==7);
            int n=val(a,0,100000),kept=val(a,1,n),proposals=val(a,2,100000);
            screened+=n;survived+=kept;
            int fit=val(a,3,Integer.MAX_VALUE),expanded=val(a,4,fit),replaced=val(a,5,expanded);
            int partitions=val(a,6,proposals*BoardBranchesR24.NODES*LEVELS);
            check(PRODUCT.equals(op)||expanded==0);
            check(BRANCH.equals(op)||partitions==0);
            if(BoardAssignmentR24.kind(op)){
                check(fit<=10000L*proposals&&fit>=48L*proposals);
                ordered+=n;
                lines.append(BoardInnovationR24.OP.equals(op)?"\n双向误差矩阵 · 送筛 ":
                        BoardCohortR24.OP.equals(op)?"\n十位分组迁移 · 送筛 ":
                        BoardMotifR24.OP.equals(op)?"\n双路径交汇校正 · 送筛 ":
                        BoardContrastR24.OP.equals(op)?"\n四尺度竞争网络 · 送筛 ":
                        BoardNeuralR24.OP.equals(op)?"\nAtomNet 十位联选 · 送筛 ":"\n行列联合分配 · 送筛 ").append(n).append(" · 通过 ").append(kept);
                if(proposals>0)lines.append("\n形成本轮提案 ").append(proposals).append(" 条 · 累计拟合 ").append(fit).append(" 期次");
                continue;
            }
            if(BoardSpectrumR24.kind(op)){
                check(fit<=10000L*proposals&&expanded==0&&partitions==0);
                lines.append("\n").append(BoardSpectrumR24.title(op)).append(" · 送筛 ").append(n).append(" · 通过 ").append(kept);
                continue;
            }
            if(BoardMotionTreeR24.kind(op)){
                check(fit<=10000L*proposals&&expanded==0&&partitions==0);
                lines.append("\n").append(BoardMotionTreeR24.title(op)).append(" · 送筛 ").append(n).append(" · 通过 ").append(kept);
                continue;
            }
            if(BoardEpochR24.kind(op)){
                check(fit<=10000L*proposals&&expanded==0&&partitions==0);
                segments+=proposals;measurements+=fit;
                if(BoardChoiceR24.OP.equals(op)){choices=proposals;paired=fit;}
                lines.append("\n").append(BoardSequenceR24.label(op)).append(" · 送筛 ").append(n).append(" · 通过 ").append(kept);
                continue;
            }
            if(BoardAdaptiveR24.supports(op)){
                check(fit<=10000L*proposals);
                lines.append("\n").append(BoardAdaptiveR24.name(op)).append(" · 送筛 ").append(n).append(" · 通过 ").append(kept);
                // An earlier version reported only screening. Do not
                // reconstruct its fit count from the end of the interval.
                if(proposals>0)lines.append("\n已生成 ").append(proposals).append(" 条 · 训练反馈 ").append(fit).append(" 期次");
                continue;
            }
            if(!supports(op)){check(proposals==0&&fit==0);continue;}
            lines.append("\n").append(label(op)).append(" · 送筛 ").append(n).append(" · 通过 ").append(kept);
            if(proposals==0)continue;
            lines.append("\n结构提案 ").append(proposals).append(" 条 · 累计拟合 ").append(fit).append(" 期次");
            if(PRODUCT.equals(op))lines.append("\n内部路径新增 ").append(expanded).append(" · 替换 ").append(replaced);
            else lines.append("\n较上层更受支持的分支 ").append(partitions).append(" 个（按学习尺度分别计）");
        }
        out.append("\n十位联选 · 历史送筛 ").append(screened).append(" 条 · 通过三轮 ").append(survived)
                .append(" 条").append(lines);
        BoardParentsR24.explainWait(out,m);
        BoardOrderAuditR24.describe(out,m,ordered);
        BoardActionPairR24.append(out,m);
        BoardRaceR24.append(out,m);
        OrderedMovementR24.append(out,m);
        BoardAxisReceiptR24.append(out,m);
        JourneyReportR24.append(out,m);
        BoardScaleTrialR24.append(out,m);
        BoardTreeNoteR24.append(out,m);
        BoardSpectrumTrialR24.append(out,m);
        BoardAtomPriorR24.append(out,m,source,gen);
        EpochFitNoteR24.append(out,m,segments,measurements);
        EpochFitNoteR24.compare(out,m,choices,paired);
        BoardTurnR24.append(out,m,gen,source);
        if(m.containsKey(BoardTransferR24.KEY)){
            var p=BoardTransferR24.read(m.get(BoardTransferR24.KEY));
            out.append("\n十位跨期关联 · 发现段测试 ").append(p.tested()).append(" 个其他间隔，")
                    .append(p.eligible()).append(" 个跨尺度重复\n")
                    .append("回溯 ").append(p.lag).append(" 期 · ").append(BoardTransferR24.status(p));
        }
        if(m.containsKey("siteContest")){
            var a=list(m.get("siteContest"),8);check(a.size()==8);
            int n=val(a,0,screened),kept=val(a,1,Math.min(n,survived));
            int rows=val(a,2,Integer.MAX_VALUE),switched=val(a,3,rows);
            int signals=val(a,4,rows),changed=val(a,5,Math.min(signals,switched));
            int plus=val(a,6,changed),minus=val(a,7,changed-plus);
            check(n>0&&rows<=10000L*n&&switched-changed<=rows-signals&&n-kept<=screened-survived);
            boolean segmented=m.containsKey("siteContestScope");
            if(segmented)check("H_SELECT".equals(m.get("siteContestScope")));
            out.append("\n动态选位 · 历史送筛 ").append(n).append(" 条 · 通过 ").append(kept)
                    .append(segmented?" 条\n筛选段评分 ":" 条\n旧版训练及筛选合计评分 ").append(rows).append(" 次 · 与原选不同 ").append(switched)
                    .append(" 次\n原定信号对照 · 本规则发出 ").append(signals).append(" 次信号，其中换位 ")
                    .append(changed).append(" 次 · 挽回 ").append(plus).append(" 次 · 丢失 ").append(minus)
                    .append(" 次\n只在新规则发信号的期次比较，不改变原结算。");
        }
        if(m.containsKey("observed")){
            var a=list(m.get("observed"),5);check(a.size()==5);
            int available=val(a,1,BoardFeedbackR24.LIMIT),used=val(a,2,available),eligible=val(a,3,used);
            long lag=ResearchSignalR24.number(a.get(4));check(lag>=-31&&lag<=31);
            String action;
            switch(String.valueOf(a.get(0))){
                case "QUESTION_ONLY":check(lag!=0);action="提出滞后路径 "+lag;break;
                case "VETO_NO_REPEATED_RESIDUAL":check(lag==0);action="分段不一致，未采用";break;
                case "WAIT_SETTLED_BOARDS":action="等待训练段内的已结记录";break;
                case "WAIT_CHRONOLOGY":action="等待时间顺序完整";break;
                case "SOURCE_UNVERIFIED":action="原件未核实";break;
                default:throw new IllegalArgumentException("R24_BOARD_RECEIPT");
            }
            out.append("\n已结反馈 · 读到 ").append(available).append(" 期 · 对齐 ").append(used)
                    .append(" 期 · 可比较 ").append(eligible).append(" 期\n").append(action);
        }
    }
}
