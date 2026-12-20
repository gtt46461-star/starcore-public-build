package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.Cut;
import static com.ethk3.novaonepro.strategyv2.AllocationPolicyR24.Audit;
import static com.ethk3.novaonepro.strategyv2.SurfaceReceiptR24.cells;

/** Both controls and forecasts use the original program, donor positions,
 * selection clock, and budget. No timing or qualification authority. */
final class AllocationReviewR24 {
    static final List<Cut> CONTROLS=Collections.unmodifiableList(Arrays.asList(
            Cut.NO_LEFT,Cut.NO_RIGHT,Cut.NO_WORD,Cut.OLD_SURFACE,Cut.NO_PRUNE,Cut.UNSPLIT,
            Cut.NO_ASSIGNMENT,Cut.OTHER,Cut.REORDER,Cut.ON_TIME,Cut.LOCAL_ONLY,
            Cut.NO_EDIT,Cut.BASE_EDIT,Cut.LINEAR_EDIT,Cut.FROZEN));
    static int group(Cut cut){
        int i=CONTROLS.indexOf(cut);
        if(i<0)throw new IllegalArgumentException("R24_ASSIGNMENT_CONTROL");
        return i/2;
    }
    static long[] costs(int fit,int end,long parent,long replay){
        // At most two whole interventions per independently yielding
        // group. Price the prefix probe at the entire TRAIN length.
        long probe=(long)AllocationPilotR24.WORK*fit;
        long study=(parent+3*replay+16384)*fit;
        long main=(parent+replay+4096)*end;
        long[] controls=new long[8];
        for(Cut cut:CONTROLS)controls[group(cut)]+=(cut==Cut.FROZEN?3072:replay)*end;
        controls[7]+=ChronologyControlR24.units(end-fit);
        var x=new long[25];int j=0;
        for(int k=0;k<3;k++){
            x[j++]=probe;x[j++]=study;
            if(k==0)continue;
            x[j++]=main;
            for(long price:controls)x[j++]=price;
        }
        x[j]=replay*end;
        return x;
    }
    static boolean improved(Audit a){
        return a!=null&&a.used>0&&a.increment>0&&a.likelihood>0&&a.forecast>0&&a.advantage>0
                &&a.acceptedWins>a.acceptedLosses&&a.reversedWins>a.reversedLosses&&a.exchangeGain>0;
    }
    static boolean inactive(Cut cut,Audit a){
        return cut==Cut.NO_PRUNE&&a.revoked+a.newWindows==0||cut==Cut.UNSPLIT&&a.changes+a.shifts==0
                ||cut==Cut.ON_TIME&&a.leftLate+a.rightLate+a.delayed+a.expired==0;
    }
    static long attempts(int gen,int tests,Map<?,?> plan,Audit a){
        long q=8*number(plan.get("pilots"))+9*number(plan.get(AllocationPilotR24.PROBES))+2L*a.attempts+a.searches
                +AllocationExchangeR24.WIDTH+2L*a.pairedChoices;
        return Math.multiplyExact(gen+1L,Math.addExact(1L+tests,q));
    }
    static Audit read(Map<String,Object> m,int n,String role){
        var a=new Audit();
        check(m.size()==11&&AllocationPolicyR24.kind(role)&&n>0&&n<=10000);
        var x=cells(m,"offers",5,n);var y=cells(m,"arrivals",6,n);
        var z=cells(m,"updates",6,n);var b=cells(m,"exposures",4,120*n);
        var d=cells(m,"clocks",7,32*n);var v=cells(m,"capacity",4,n);
        check(x[0]+x[1]==n&&x[2]<=x[1]&&x[3]<=x[2]&&x[4]<=Math.min(y[0],x[2]));
        check(y[0]+y[2]+y[3]+y[4]==x[1]&&y[1]<=y[0]&&y[4]<=RankSurfaceR24.WAIT&&y[5]==0);
        check(z[0]+z[1]==y[0]&&z[2]<=z[0]&&z[2]-z[4]==z[3]&&z[3]<=z[5]
                &&z[5]<=Math.min(3,z[2])&&v[2]+v[3]<=z[4]);
        check(b[0]==(AllocationPolicyR24.CYCLE.equals(role)?120:45)*y[0]&&b[2]<=b[1]
                &&b[3]<=b[1]&&b[1]<=6*b[3]&&b[3]+v[0]+v[1]+v[2]==z[0]);
        check(d[0]<=z[0]&&d[1]<=d[0]&&d[2]<=x[1]+v[3]&&d[4]>=1&&d[4]<=n
                &&d[5]==d[6]&&d[5]<=10*n&&d[5]%10==0);
        var w=cells(m,"whole",5,AllocationShapeR24.TERMS*AllocationHistoryR24.MAX_BLOCKS*n);
        check(w[0]<=x[1]*AllocationLossR24.D&&w[1]<=w[0]&&w[2]<=AllocationShapeR24.TERMS*d[3]
                &&w[4]<=w[3]&&w[3]<=w[2]);
        var confirmation=cells(m,"validation",5,n);
        check(confirmation[0]<=Math.min(w[2],x[1])&&confirmation[3]<=1
                &&confirmation[0]==w[3]+confirmation[1]+confirmation[2]+confirmation[3]
                &&confirmation[4]<=z[0]&&2*(w[3]+confirmation[1])<=confirmation[4]);
        a.proposed=confirmation[0];a.rejected=confirmation[1];a.abandoned=confirmation[2];
        a.open=confirmation[3];a.compared=confirmation[4];
        a.weighed=w[0];a.supported=w[1];a.searches=w[2];a.shifts=w[3];a.dependence=w[4];
        var r=list(m.get("exchanges"),14);
        int[] e=new int[13];
        for(int k=0;k<e.length;k++){
            e[k]=Math.toIntExact(number(r.get(k)));check(e[k]>=0&&e[k]<=3*n);
        }
        check(e[0]+e[12]==x[3]&&e[1]<=e[0]&&e[1]<=e[2]&&e[2]<=3*e[1]&&e[3]<=e[2]);
        check(e[4]<=Math.min(e[1],x[4])&&e[5]<=e[4]&&e[5]==e[6]+e[7]&&e[6]<=z[0]);
        check(e[8]+e[9]<=e[3]&&e[10]+e[11]<=e[2]-e[3]&&e[8]+e[9]+e[10]+e[11]==e[5]);
        a.pairedChoices=e[2];a.acceptedWins=e[8];a.acceptedLosses=e[9];
        a.reversedWins=e[10];a.reversedLosses=e[11];a.exchangeGain=finite(r.get(13));
        check(Math.abs(a.exchangeGain)<=4.*StrictMath.log(10.)*(e[10]+e[11])+1.e-8);
        var l=list(m.get("lossReduction"),4);
        a.likelihood=finite(l.get(0));a.forecast=finite(l.get(1));a.advantage=finite(l.get(2));a.increment=finite(l.get(3));
        check(a.likelihood<=x[4]*StrictMath.log(3.)+1.e-8&&a.forecast<=x[4]*StrictMath.log(10.)+1.e-8
                &&a.advantage<=x[4]*StrictMath.log(3628800.)+1.e-8);
        check(m.get("word") instanceof String);
        a.code=(String)m.get("word");
        check(a.code.length()==z[3]);
        for(int j=0;j<a.code.length();j++){
            int code=a.code.charAt(j)-'0';
            check(code>=0&&code<(AllocationPolicyR24.CYCLE.equals(role)?6:Math.max(3,j+2)));
        }
        a.unavailable=x[0];a.ready=x[1];a.emitted=x[2];a.used=x[3];a.judged=x[4];
        a.receipts=y[0];a.delayed=y[1];a.cleared=y[2];a.expired=y[3];a.pending=y[4];
        a.updated=z[0];a.dropped=z[1];a.formed=z[2];a.retained=z[3];a.pruned=z[4];a.deep=z[5];
        a.timed=b[0];a.questions=b[1];a.attempts=b[2];a.eligible=b[3];
        a.trained=d[0];a.selected=d[1];a.changes=d[2];a.decisions=d[3];
        a.segments=d[4];a.leftLate=d[5];a.rightLate=d[6];
        a.saturated=v[0];a.unavailableTerms=v[1];a.revoked=v[2];a.newWindows=v[3];
        return a;
    }
    static void append(StringBuilder out,String law,Audit a){
        out.append("\n整期反馈 ").append(a.receipts).append(" 期 · 延迟 ").append(a.delayed)
                .append(" · 到期未见 ").append(a.expired).append(" · 待结 ").append(a.pending)
                .append("\n本期前已学 ").append(a.trained).append(" 期 · 本次采用 ").append(a.selected)
                .append(" 期 · 区间变化 ").append(a.changes).append(" 次 · 重新建式 ").append(a.newWindows).append(" 次")
                .append("\n新分界 ").append(a.proposed).append(" 个 · 后续比较 ").append(a.compared).append(" 期 · 拒绝 ").append(a.rejected)
                .append(" · 失效 ").append(a.abandoned).append(" · 待定 ").append(a.open)
                .append("\n整期结构触发切换 ").append(a.shifts).append(" 次 · 其中方差或关联变化 ").append(a.dependence).append(" 次")
                .append("\n整期响应支持的系数 ").append(a.supported).append("/").append(a.weighed)
                .append(" · 分段对照 ").append(a.searches).append(" 次")
                .append("\n配对换号 ").append(a.pairedChoices).append(" 对 · 仅统计开奖落入分歧对的结果")
                .append("\n采纳后多中 ").append(a.acceptedWins).append(" 次 · 少中 ").append(a.acceptedLosses)
                .append(" 次 · 撤回后多中 ").append(a.reversedWins).append(" 次 · 少中 ").append(a.reversedLosses).append(" 次")
                .append("\n新增矩阵项 ").append(a.formed).append(" 个 · 撤销 ").append(a.pruned)
                .append(" 个 · 最多同时使用 ").append(a.deep).append(" 个")
                .append("\n表达式参与预测 ").append(a.used).append(" 期 · 原式过期只结算 ").append(a.dropped)
                .append(" 期\nA 为转移场，B 为窗口场，新增项已扣除前序分量")
                .append("\n").append(AllocationWordR24.explain(law,a.code))
                .append(String.format(Locale.ROOT,"\n条件对数增益 %+.3f · 整体 %+.3f · 目标位 %+.3f · 新增项 %+.3f",
                        a.likelihood,a.advantage,a.forecast,a.increment));
    }
    private AllocationReviewR24(){}
}
