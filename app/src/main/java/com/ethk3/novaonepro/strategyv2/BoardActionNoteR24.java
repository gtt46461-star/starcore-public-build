package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardTimingR24.KEY;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;

/** Sealed training record. Unverified, mis-scoped and inconsistent blocks fail closed. */
final class BoardActionNoteR24 {
    private static int n(Object x,int max){
        long v=number(x);check(v>=0&&v<=max);return (int)v;
    }
    private static BoardActionStudyR24.Comparison block(StringBuilder text,Object raw,int length,String name){
        var z=list(raw,9);check(z.size()==9);
        var c=new BoardActionStudyR24.Comparison();
        c.n=n(z.get(0),length);c.base=n(z.get(1),c.n);c.beforeWins=n(z.get(2),c.base);
        c.after=n(z.get(3),c.n);c.afterWins=n(z.get(4),c.after);
        c.added=n(z.get(5),c.after);c.removed=n(z.get(6),c.base);
        check(c.added+c.base<=c.n&&c.added-c.removed==c.after-c.base);
        check(c.afterWins-c.beforeWins<=c.added&&c.beforeWins-c.afterWins<=c.removed);
        check(c.gain()==number(z.get(7))&&Boolean.valueOf(c.supported()).equals(z.get(8)));
        text.append("\n").append(name).append(" ").append(c.n).append(" 期 · 原规则 ").append(c.beforeWins)
                .append('/').append(c.base).append(" · 新规则 ").append(c.afterWins).append('/').append(c.after)
                .append("\n新增 ").append(c.added).append(" 次 · 拦下 ").append(c.removed).append(" 次");
        return c;
    }
    static BoardActionStudyR24.Table motion(Object raw,BoardTimingR24.Form form,int length){
        var row=list(JsonR27.parse(JsonR27.write(raw)),6);
        var question=new BoardActionStudyR24.Table(form.kind,form.a,form.b);
        check(n(row.get(0),100)==question.law&&n(row.get(1),10)==form.a&&n(row.get(2),10)==form.b);
        var counts=list(row.get(3),4);var sums=list(row.get(4),4);
        double total=0.;
        for(int j=0;j<4;j++){
            double w=question.n[j]=finite(counts.get(j)),v=question.success[j]=finite(sums.get(j));
            check(w>=8.&&w==Math.rint(w)&&Math.abs(v)<=w+1e-8);
            total+=w;
        }
        check(total<=length&&close(question.evidence(),finite(row.get(5))));
        return question;
    }
    static void append(StringBuilder text,Map<String,Object> record,int gen,String source){
        if(!record.containsKey(KEY))return;
        var m=row(record.get(KEY));
        boolean strict=BoardActionStudyR24.VERSION.equals(m.get("abi"));
        check((strict||BoardActionStudyR24.LEGACY.equals(m.get("abi")))&&source.equals(m.get("dataset"))
                &&count(m,"generation",Integer.MAX_VALUE)==gen&&"I13".equals(m.get("family"))
                &&"H_TRAIN".equals(m.get("scope"))&&count(m,"positions",1023)==1023
                &&Boolean.FALSE.equals(m.get("independent"))&&Boolean.FALSE.equals(m.get("formal")));
        String parent=(String)m.get("parent");check(parent.matches("[0-9a-f]{64}"));
        var cut=list(m.get("cuts"),4);check(cut.size()==4);
        int start=n(cut.get(0),10000),fit=n(cut.get(1),10000),mid=n(cut.get(2),10000),end=n(cut.get(3),10000);
        check(start<=fit&&fit<=mid&&mid<=end);
        String state=(String)m.get("state");
        text.append("\n十位联选 · 出手条件研究    ").append(parent,0,10)
                .append("\n用前段 ").append(count(m,"samples",fit-start)).append(" 期提出条件");
        if(m.containsKey(BoardTrialHistoryR35.RANGE)){
            check(strict&&("PROPOSED".equals(state)||"VETO".equals(state)));
            var bounds=list(m.get(BoardTrialHistoryR35.RANGE),2);
            long first=number(bounds.get(0)),last=number(bounds.get(1));
            check(first<last&&first<=Long.MAX_VALUE-(end-fit-1L)&&last>=first+(end-fit-1L));
            text.append("\n训练内复核区间（期序） ").append(first).append(" 至 ").append(last);
        }
        if(m.containsKey(BoardDeclineR24.SCREEN)){
            check(strict);BoardDeclineR24.screen(text,m,start,fit);
        }
        BoardActionStudyR24.Table wait=null;
        check(!m.containsKey(WaitStudyR35.POOL)||m.containsKey(WaitStudyR35.KEY));
        if(m.containsKey(WaitStudyR35.KEY)){
            check(strict&&m.containsKey(BoardDeclineR24.SCREEN)&&!m.containsKey(BoardDeclineR24.KEY));
            wait=WaitStudyR35.read(text,m,start,fit);
        }
        if(m.containsKey(MigrationStudyR35.KEY)){
            check(strict&&m.containsKey(WaitStudyR35.KEY));
            var direction=MigrationStudyR35.read(text,m,start,fit);
            boolean directionFirst=(gen&1)==0;
            check(m.containsKey(WaitStudyR35.POOL)==(!directionFirst||direction==null));
            if(wait!=null)check(directionFirst&&direction==null&&wait.law==PooledWaitR35.KIND);
            else wait=direction;
        }
        if("NO_INTERACTION".equals(state)){
            check(wait==null);
            check(!m.containsKey("policy")&&!m.containsKey("code")&&!m.containsKey(BoardDeclineR24.KEY));
            text.append(" · 各组证据不足");return;
        }
        var program=RuleProgramR24.parse(m.get("code"));
        check(program.joint!=null);
        check((program.joint.kind==BoardComplementR35.KIND||program.joint.kind==PooledWaitR35.KIND
                ||program.joint.kind==SourceMigrationR35.KIND)==(wait!=null));
        if(wait!=null)check(wait.law==program.joint.kind&&wait.a==program.joint.a&&wait.b==program.joint.b);
        text.append("\n").append(program.describe());
        boolean renewal=program.joint.kind==BoardRenewalR24.KIND;
        check(renewal==m.containsKey("renewal"));
        boolean decline=program.joint.kind==BoardFilterR24.KIND;
        check(decline==m.containsKey(BoardDeclineR24.KEY)&&(!decline||strict));
        if(decline)BoardDeclineR24.describe(text,m,start,fit,program.joint);
        if(renewal){
            var terms=list(m.get("renewal"),3);
            int boundary=n(terms.get(0),fit);
            var early=motion(terms.get(1),program.joint,boundary-start);
            var later=motion(terms.get(2),program.joint,fit-boundary);
            var all=motion(m.get("question"),program.joint,fit-start);
            check(BoardRenewalR24.Discovery.direction(early)*BoardRenewalR24.Discovery.direction(later)>0.);
            for(int i=0;i<4;i++){
                check(early.n[i]+later.n[i]==all.n[i]);
                check(close(early.success[i]+later.success[i],all.success[i]));
            }
            text.append("\n两段迁移方向一致 · 对照同期开出的其余九位")
                    .append("\n按十位候选重叠和位置关系变化，逐期更新各窗口权重");
        }
        if("SAME_RULE".equals(state)){
            check(wait==null&&parent.equals(m.get("parent"))&&!m.containsKey("policy"));text.append("\n条件未变，保留原式");return;
        }
        var data=list(m.get("blocks"),2);check(data.size()==2);
        String tested=(String)m.get("tested");check(tested.matches("[0-9a-f]{64}")&&!parent.equals(tested));
        var left=block(text,data.get(0),mid-fit,"中段");
        var right=block(text,data.get(1),end-mid,"后段");
        if(wait!=null)check(left.removed==0&&right.removed==0);
        boolean absolute=strict||renewal;
        boolean keep=absolute?BoardActionStudyR24.renew(left,right):BoardActionStudyR24.keep(left,right);
        if(absolute){
            if(left.after>0&&right.after>0){
                double l=100.*left.afterWins/left.after,r=100.*right.afterWins/right.after;
                text.append(String.format(Locale.ROOT,"\n新规则 %.2f%% → %.2f%% · 相差 %.2f 个百分点",l,r,Math.abs(l-r)));
            }
            text.append("\n要求两段各至少 24 次新旧信号，新规则均达 35%，段间差小于 3 个百分点")
                    .append("\n两段均需改善超过 35% 基线的命中数，且命中率不能下降");
        }else text.append("\n旧版记录 · 按当时的相对改善条件复核，不授予资格");
        check(keep?"PROPOSED".equals(state)&&tested.equals(m.get("policy")):"VETO".equals(state)&&!m.containsKey("policy"));
        text.append(keep?"\n两段比较通过，提交候选，仍需后续筛选":"\n后两段未共同支持，未提交此次改动");
    }
}
