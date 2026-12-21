package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.HankelModeR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;
import static com.ethk3.novaonepro.strategyv2.SurfaceReceiptR24.cells;

/** A bounded projection of the last issued cascade. Keep exact values
 * for its two leading loadings per axis and bind every remaining term
 * by the hash of the whole fitted form. Full program replay checks the
 * unabridged fit. The projection has no input role in the predictor. */
final class HankelBookR24 {
    private static final String[] TYPE={"转移响应","窗口响应","响应乘积","转移平方差","窗口平方差"};
    private static List<Object> direction(double[] x){
        int first=-1,second=-1;
        for(int j=0;j<x.length;j++){
            if(first<0||Math.abs(x[j])>Math.abs(x[first])){second=first;first=j;}
            else if(second<0||Math.abs(x[j])>Math.abs(x[second]))second=j;
        }
        return Arrays.asList(first,x[first],second,x[second]);
    }
    static List<Object> describe(HankelProgramR24 program){
        var result=new ArrayList<Object>();
        for(int j=0;j<program.depth;j++){
            var l=program.stack[j];var m=l.mode;
            check(m.n==TERMS+j);
            result.add(Arrays.asList(l.identity,l.after,l.reversal,l.refit,m.key(),m.mean,
                    m.first,m.second,direction(m.a),direction(m.b),program.conditional));
        }
        return result;
    }
    private static String name(int i){
        if(i>=TERMS)return "第"+(1+i-TERMS)+"层输出";
        int band=i/WIDTH;
        return TYPE[i%WIDTH]+(band==0?"上一期":(1<<band)+"期前后半段差");
    }
    private static String axis(Object raw,int limit){
        var x=list(raw,4);
        int a=Math.toIntExact(number(x.get(0))),b=Math.toIntExact(number(x.get(2)));
        double p=finite(x.get(1)),q=finite(x.get(3));
        check(a>=0&&b>=0&&a<limit&&b<limit&&a!=b&&p!=0.&&Math.abs(p)>=Math.abs(q)
                &&Math.abs(p)<=StrictMath.sqrt(CAP)+1.e-8);
        return String.format(Locale.ROOT,"%s %+.4g",name(a),p)+(q==0.?"":String.format(Locale.ROOT,"，%s %+.4g",name(b),q));
    }
    static String unpack(List<?> items,boolean path,int end,int offers){
        int id=0,time=-1,depth=0;
        var text=new StringBuilder();
        for(Object raw:items){
            var line=list(raw,11);
            check(line.get(10) instanceof Boolean&&(depth==0||line.get(10).equals(((List<?>)items.get(0)).get(10))));
            int uid=Math.toIntExact(number(line.get(0))),at=Math.toIntExact(number(line.get(1)));
            check(uid>id&&uid<=offers&&at>time&&at<end&&line.get(2) instanceof Boolean
                    &&line.get(3) instanceof Boolean&&!(Boolean.TRUE.equals(line.get(2))&&Boolean.TRUE.equals(line.get(3))));
            String key=(String)line.get(4);check(key.matches("[a-f0-9]{64}"));
            double center=finite(line.get(5)),u=finite(line.get(6)),v=finite(line.get(7));
            check(Math.abs(center)<=1.+1.e-8&&Math.abs(u*u+v*v-1.)<1.e-8);
            text.append("\n第").append(depth+1).append("层 · ")
                    .append(Boolean.TRUE.equals(line.get(10))?"目标位条件分解 · ":"整期排列 · ")
                    .append(Boolean.TRUE.equals(line.get(2))?"反向复用":Boolean.TRUE.equals(line.get(3))?"重建替换":"新结构")
                    .append(" · ").append(key,0,12).append("\n左轴主要项 ").append(axis(line.get(8),TERMS+depth))
                    .append("\n右轴主要项 ").append(axis(line.get(9),TERMS+depth))
                    .append(path?"\n相邻期交叉乘积之差的一半":"\n同期两轴乘积")
                    .append(String.format(Locale.ROOT," · 中心 %.4g · 两路响应方向 %+.4g / %+.4g",center,u,v));
            id=uid;time=at;depth++;
        }
        return text.toString();
    }

    int paid,terms,births,edits,won,lost,expired,delayed,leftLate,rightLate,maxDepth,levels;
    int offered,renewed,inversions,recovered,dependent,rebuilt,redrawn,attempts,started,rejected,abandoned;
    int settled,judged,stale,selected,pruned,emitted;
    double total,focused,added,target;
    String details;
    List<?> templates;
    int fits,formed,revoked,changes,measured,contributed,recent,scale,applied,common;
    int comparisons,overturned,improved,worse;
    double wholeWindow,targetWindow;
    int contested,resolved,switched,gained,missed,cellsUsed;
    double logSeat,logMoved;
    int switches,observedHead,secondAxis,testedHead,headOffers,headSelections,headFailures,headPredictions,up,down;
    double headGain;
    int unresolved,parked,allocated,additional,continued,adverse,exhausted,invalidated,longest,reversalFailures,reversalUndecided,localExpired;
    private void continuation(Map<String,Object> m,int end,int issued,int open){
        var x=cells(m,"extension",13,CAP);
        unresolved=x[0];parked=x[1];allocated=x[2];additional=x[3];continued=x[4];
        adverse=x[5];exhausted=x[6];invalidated=x[7];longest=x[8];int held=x[9];
        reversalFailures=x[10];reversalUndecided=x[11];localExpired=x[12];
        check(reversalFailures<=rejected&&reversalUndecided<=unresolved&&localExpired<=unresolved
                &&reversalFailures+reversalUndecided+recovered<=inversions);
        check(held<=1&&held<=open&&open-held<=1&&(held==0||selected==0)
                &&parked==continued+adverse+exhausted+invalidated+held
                &&unresolved<=offered&&parked<=attempts&&allocated<=issued
                &&additional<=Math.min(started,allocated)&&continued+adverse+exhausted<=additional
                &&TERMS*parked+additional<=started&&continued<=paid&&adverse<=rejected
                &&exhausted<=unresolved&&invalidated<=abandoned
                &&(parked==0?longest==0&&allocated==0:longest>=2*TERMS)
                &&(longest==CAP||longest%TERMS==0&&Integer.bitCount(longest/TERMS)<=1)
                &&(parked==0||end>=2*TERMS));
    }
    private void conditional(Map<String,Object> m,int end,int issued){
        var v=list(m.get("conditional"),12);
        int[] z=new int[11];
        for(int k=0;k<z.length;k++){
            z[k]=Math.toIntExact(number(v.get(k)));
            check(z[k]>=0&&z[k]<=end);
        }
        switches=z[0];observedHead=z[1];secondAxis=z[2];headOffers=z[4];
        testedHead=z[5];headSelections=z[6];headFailures=z[7];headPredictions=z[8];up=z[9];down=z[10];
        headGain=finite(v.get(11));
        check(switches<=rejected+unresolved+parked&&observedHead<=issued&&secondAxis<=observedHead
                &&z[3]<=Math.min(observedHead,settled)&&headOffers<=offered&&testedHead<=Math.min(z[3],started)
                &&headSelections<=paid&&headFailures<=rejected&&headSelections+headFailures+localExpired<=Math.min(testedHead,headOffers)
                &&headPredictions<=Math.min(terms,z[3])&&up+down<=headPredictions
                &&Math.abs(headGain)<=100.*headPredictions&&(observedHead==0||switches>0)
                &&(headPredictions==0||headSelections>0)&&(testedHead==0||headOffers>0));
    }
    private void decisions(Map<String,Object> m,int end,int active,int received){
        var v=list(m.get("boundary"),14);
        int[] b=new int[12];
        for(int i=0;i<b.length;i++){
            b[i]=Math.toIntExact(number(v.get(i)));
            check(b[i]>=0&&b[i]<=(i==11?32:i==3||i==5?3:1)*end);
        }
        check(b[0]<=active&&b[1]+b[2]<=b[0]&&b[2]<=b[3]&&b[3]<=3*b[2]
                &&b[4]<=b[2]&&b[4]<=b[5]&&b[5]<=Math.min(3*b[4],b[3])
                &&b[6]<=Math.min(b[2],received)&&b[7]<=b[6]&&b[8]<=Math.min(b[4],b[7])
                &&b[9]+b[10]==b[8]&&b[11]<=32*b[7]&&(b[7]==0||b[11]>=32));
        contested=b[3];switched=b[4];resolved=b[7];gained=b[9];missed=b[10];cellsUsed=b[11];
        logSeat=finite(v.get(12));logMoved=finite(v.get(13));
        check(Math.abs(logSeat)<=100.*resolved&&Math.abs(logMoved)<=100.*b[8]
                &&(gained>0||logMoved<=0.)&&(missed>0||logMoved>=0.));
    }
    private void ranges(Map<String,Object> m,int end){
        templates=(List<?>)m.get("templates");
        var spans=list(m.get("windows"),19);
        int[] a=new int[17];
        for(int i=0;i<a.length;i++){
            a[i]=Math.toIntExact(number(spans.get(i)));
            check(0<=a[i]&&a[i]<=(i==7||i==9||i==10?HankelWindowsR24.SIZE*end:end));
        }
        fits=a[0];formed=a[1];revoked=a[3];changes=a[4];scale=a[5];
        measured=a[7];contributed=a[8];common=a[11];overturned=a[12];
        improved=a[13];worse=a[14];recent=a[15];applied=a[16];comparisons=a[9];
        check(formed<=fits&&a[2]<=formed&&formed-a[2]<=HankelWindowsR24.SIZE&&revoked<=a[2]
                &&changes<=revoked&&fits*TERMS<=4L*end&&a[6]<=end&&a[6]<=measured
                &&(scale==0)==(formed==0)&&(scale==0||scale%TERMS==0&&Integer.bitCount(scale/TERMS)==1));
        check(contributed<=a[6]&&measured<=a[6]*HankelWindowsR24.SIZE&&measured>=comparisons+a[10]+revoked
                &&improved+worse<=overturned&&overturned<=common&&common<=contributed
                &&recent<=formed&&applied<=contributed&&(recent>0||applied==0));
        wholeWindow=finite(spans.get(17));targetWindow=finite(spans.get(18));
        check(Math.max(Math.abs(wholeWindow),Math.abs(targetWindow))<=100.*contributed+1.e-8);
        check(templates!=null&&templates.size()+recent==formed);
        int last=-1;
        for(Object y:templates){
            var form=list(y,3);int at=Math.toIntExact(number(form.get(0))),n=Math.toIntExact(number(form.get(1)));
            check(at>=last&&at<end&&at>=n&&n>=TERMS&&n<=scale&&n%TERMS==0&&Integer.bitCount(n/TERMS)==1
                    &&form.get(2) instanceof String&&((String)form.get(2)).matches("[0-9a-f]{64}"));
            last=at;
        }
    }
    boolean retained(Map<?,?> m){
        if(!(m.get("schedule") instanceof List))return false;
        var schedule=(List<?>)m.get("schedule");
        int next=0;
        for(Object raw:templates){
            if(next==schedule.size())break;
            var witness=list(schedule.get(next),8);var x=(List<?>)raw;
            if(number(witness.get(0))==number(x.get(0))&&number(witness.get(1))==number(x.get(1))
                    &&x.get(2).equals(witness.get(2)))next++;
        }
        return next>0&&next==schedule.size();
    }
    Map<String,Object> original;
    static HankelBookR24 capture(HankelProgramR24 p,AllocationInputR24 stream,int end,int skipped){
        p.verify();
        var m=new LinkedHashMap<String,Object>();
        m.put("issued",Arrays.asList(skipped,p.inputs,p.unavailable,p.issued,p.emitted,p.terms));
        m.put("settled",Arrays.asList(p.settled,p.judged,p.delayed,p.expired,p.cleared,p.waiting(),p.segments));
        m.put("clock",Arrays.asList(stream.transition.late,stream.observation.late,p.levels));
        m.put("training",Arrays.asList(p.rows,p.started,p.capacity,p.empty,p.stale,p.renewed));
        m.put("hypotheses",Arrays.asList(p.attempts,p.offered,p.paid,p.rejected,p.abandoned,p.activeTrials()));
        m.put("extension",Arrays.asList(p.unresolved,p.parked,p.allocated,p.additional,p.continued,
                p.adverse,p.exhausted,p.invalidated,p.longest,p.extended==null?0:1,
                p.rejectedReversals,p.unresolvedReversals,p.localExpired));
        m.put("terms",Arrays.asList(p.maxDepth,p.depth,p.pruned,p.inversions,p.recovered,
                p.dependent,p.rebuilt,p.redrawn,p.refitRows));
        m.put("overlap",Arrays.asList(p.paired,p.edits,p.won,p.lost));
        m.put("likelihood",Arrays.asList(p.total,p.focused,p.added,p.restrictedGain,p.selectedGain));
        m.put("structure",p.exposed);
        m.put("conditional",p.head.summary());
        m.put("boundary",p.boundary.snapshot());
        m.put("windows",p.windows.snapshot());m.put("templates",p.windows.templates);
        return read(m,end,p.learner.alternating);
    }
    static HankelBookR24 read(Map<String,Object> m,int end,boolean path){
        check(m.size()==14&&end>0&&end<=CAP);
        var a=cells(m,"issued",6,end);var b=cells(m,"settled",7,end);
        var c=cells(m,"clock",3,Math.max(10*end,(1<<SCALES)-1));
        var d=cells(m,"training",6,end);var h=cells(m,"hypotheses",6,end);
        var t=cells(m,"terms",9,end);var o=cells(m,"overlap",4,end);
        var q=list(m.get("likelihood"),5);
        check(a[0]+a[1]==end&&a[2]+a[3]==a[1]&&a[4]<=a[3]&&a[5]<=a[4]);
        check(b[0]+b[3]+b[4]+b[5]==a[3]&&b[1]<=Math.min(b[0],a[4])&&b[2]<=b[0]
                &&b[5]<=RankSurfaceR24.WAIT&&b[6]>=1&&c[0]==c[1]&&c[0]%10==0&&c[0]<=10*end);
        check(c[2]<(1<<SCALES)&&Integer.highestOneBit(c[2])<end);
        check(d[1]<=b[0]);
        check(h[0]*TERMS<=d[0]&&h[1]<=h[0]+t[3]&&h[5]<=2);
        check(t[1]<=t[0]&&t[0]<=Math.min(DEPTH,h[2])&&t[1]+t[2]==h[2]&&t[3]==d[5]
                &&t[4]<=Math.min(t[3],h[2])&&t[6]<=Math.min(h[0],t[4])&&t[7]<=t[6]&&t[8]<=d[0]
                &&t[2]>=d[5]+t[5]+t[7]&&t[4]+t[7]<=h[2]);
        check(o[0]<=Math.min(a[5],b[1])&&o[1]<=o[0]&&o[2]+o[3]<=o[1]);
        var w=new HankelBookR24();
        check(m.get("templates") instanceof List);
        w.ranges(m,end);
        w.decisions(m,end,a[4],b[1]);
        w.total=finite(q.get(0));w.focused=finite(q.get(1));w.added=finite(q.get(2));w.target=finite(q.get(3));
        double selectedGain=finite(q.get(4));
        check(w.total<=b[1]*HankelIssueR24.LOG_BASE+1.e-7&&w.focused<=b[1]*StrictMath.log(10.)+1.e-7
                &&Math.abs(w.added)<=100.*a[5]+1.e-7&&Math.abs(w.target)<=100.*a[5]+1.e-7
                &&selectedGain>=0.&&selectedGain<=100.*d[1]&&(selectedGain>0.)==(h[2]>0));
        check(m.get("structure") instanceof List);
        var form=(List<?>)m.get("structure");
        check(form.size()<=t[0]&&(a[5]>0)==!form.isEmpty());
        w.details=unpack(form,path,end,h[1]);
        w.emitted=a[4];w.terms=a[5];w.settled=b[0];w.judged=b[1];w.delayed=b[2];w.expired=b[3];
        w.leftLate=c[0];w.rightLate=c[1];w.levels=c[2];w.started=d[1];w.stale=d[4];w.renewed=d[5];
        w.attempts=h[0];w.offered=h[1];w.paid=h[2];w.rejected=h[3];w.abandoned=h[4];
        w.maxDepth=t[0];w.selected=t[1];w.pruned=t[2];w.inversions=t[3];w.recovered=t[4];
        w.dependent=t[5];w.rebuilt=t[6];w.redrawn=t[7];w.edits=o[1];w.won=o[2];w.lost=o[3];
        w.births=w.offered-w.inversions;w.continuation(m,end,a[3],h[5]);
        check(h[1]==h[2]+h[3]+h[4]+h[5]+w.unresolved);
        check(d[0]+d[1]+d[2]+d[3]+d[4]+d[5]==b[0]+w.additional-w.continued);
        w.conditional(m,end,a[3]);w.original=m;return w;
    }
    boolean improved(){
        return terms>0&&total>0.&&focused>0.&&added>0.&&target>0.&&won>lost
                &&contributed>0&&wholeWindow>0.&&targetWindow>0.&&improved>worse
                &&gained>missed&&logSeat>0.&&logMoved>0.
                &&(headPredictions==0||headGain>0.&&up>down);
    }
    void append(StringBuilder b){
        b.append("\n按原期号还原整期关系 · 最大可比跨度 ").append(Integer.highestOneBit(levels))
                .append(" 期 · 反馈 ").append(settled).append(" 期 · 迟到 ").append(delayed).append(" 期 · 到期未见 ").append(expired)
                .append("\n候选结构 ").append(births).append(" 个 · 反向变体 ").append(inversions)
                .append(" 个 · 后续比较 ").append(started).append(" 期")
                .append("\n获准参与研究预测 ").append(paid).append(" 个 · 拒绝 ").append(rejected)
                .append(" 个 · 试用失效 ").append(abandoned).append(" 个")
                .append("\n证据不足结项 ").append(unresolved).append(" 个 · 延长观察 ").append(parked)
                .append(" 个 · 续评实际反馈 ").append(additional).append("/").append(allocated).append(" 期")
                .append("\n续评通过 ").append(continued).append(" 个 · 反证淘汰 ").append(adverse)
                .append(" 个 · 到期仍不足 ").append(exhausted).append(" 个 · 失效 ").append(invalidated).append(" 个")
                .append(" · 最长计划 ").append(longest).append(" 期")
                .append("\n失效后重学 ").append(renewed).append(" 次 · 连带撤销 ").append(dependent)
                .append(" 层 · 旧结构只读反馈 ").append(stale).append(" 期")
                .append("\n反向复用通过 ").append(recovered).append(" 次 · 反证 ").append(reversalFailures)
                .append(" 次 · 证据不足 ").append(reversalUndecided).append(" 次 · 重建替换 ").append(redrawn)
                .append("/").append(rebuilt).append(" · 最深 ").append(maxDepth).append(" 层")
                .append("\n实际使用新结构 ").append(terms).append(" 期 · 同期换号 ").append(edits)
                .append(" 次 · 多中 ").append(won).append(" 次 · 少中 ").append(lost).append(" 次")
                .append(String.format(Locale.ROOT,"\n整期对数增益 %+.4f · 目标位 %+.4f · 最后层 %+.4f · 该层目标位 %+.4f",
                        total,focused,added,target));
        b.append("\n多尺度独立拟合 ").append(fits).append(" 次 · 最长 ").append(scale)
                .append(" 条有效反馈 · 产生 ").append(formed).append(" 个方向 · 撤回 ").append(revoked)
                .append("\n实际影响预测 ").append(contributed).append(" 期 · 同期换号 ")
                .append(overturned).append(" 次 · 多中 ").append(improved).append(" 次 · 少中 ").append(worse)
                .append("\n区间变化后重学 ").append(changes).append(" 次 · 形成 ").append(recent)
                .append(" 个局部方向 · 参与 ").append(applied).append(" 期")
                .append(String.format(Locale.ROOT,"\n分段整期对数增益 %+.4f · 目标位置 %+.4f",wholeWindow,targetWindow));
        b.append("\n前三名边界 · 候选交换 ").append(contested).append(" 对 · 有区分力的反馈 ")
                .append(resolved).append(" 期 · 实际修正 ").append(switched).append(" 期")
                .append("\n相对未修正结果多中 ").append(gained).append(" 次 · 少中 ").append(missed)
                .append(String.format(Locale.ROOT," 次 · 条件对数增益 %+.4f · 改选后目标位 %+.4f",logSeat,logMoved));
        b.append("\n目标位条件分解 · 切换 ").append(switches).append(" 次 · 两项可区分 ").append(secondAxis)
                .append("/").append(observedHead).append(" 期 · 候选 ").append(headOffers)
                .append("\n后续比较 ").append(testedHead).append(" 期 · 通过 ").append(headSelections)
                .append(" · 拒绝 ").append(headFailures).append(" · 证据不足 ").append(localExpired).append(" · 影响预测 ").append(headPredictions)
                .append(" 期 · 多中 ").append(up).append(" 次 · 少中 ").append(down)
                .append(String.format(Locale.ROOT," 次 · 对数增益 %+.4f",headGain));
        if(!details.isEmpty())b.append("\n最近使用的学习结构").append(details);
    }
    private HankelBookR24(){}
}
