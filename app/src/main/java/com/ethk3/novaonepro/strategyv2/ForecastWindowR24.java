package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;

import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.PathReceiptR24.*;
import static com.ethk3.novaonepro.strategyv2.PathStudyR24.need;
import static com.ethk3.novaonepro.strategyv2.PathStudyR24.number;

/**
 * A bounded, disposable explanation for the exact last row scored. Kept
 * separate from issuance, qualification and profit. Never reconstruct a
 * decision from a later cache, nor use chart data to train a policy.
 */
public final class ForecastWindowR24 {
    static final String PREFIX="r24-path-window/";
    static final int HISTORY=120;
    private static final int RESIDUAL=-2,ASSIGNMENT=-3,RELATION=-4,PAIRED=-5;
    static boolean tracked(PolicyAstR27.Node node){
        return node!=null&&(PairedTransportR24.OP.equals(node.op)||RelationalKernelR24.OP.equals(node.op)||AssignmentR24.OP.equals(node.op)||ActionSetR24.RESPONSE.equals(node.op)||OrthogonalPathR24.legal(node));
    }
    private static boolean paired(Object label){
        return (label instanceof Integer||label instanceof Long)&&((Number)label).longValue()==PAIRED;
    }
    private static boolean kernel(Object label){
        return (label instanceof Integer||label instanceof Long)&&((Number)label).longValue()==RELATION;
    }
    private static boolean assignment(Object label){
        return (label instanceof Integer||label instanceof Long)&&((Number)label).longValue()==ASSIGNMENT;
    }
    private static boolean regression(Object label){
        return (label instanceof Integer||label instanceof Long)&&((Number)label).longValue()==RESIDUAL;
    }
    static String slot(long ordinal){return Long.toString(Math.floorMod(ordinal,(long)HISTORY));}
    static final class Capture {
        Frame frame;
        void receive(Frame last){
            if(frame!=null)throw new IllegalStateException("R24_WINDOW_CAPTURE_REUSED");
            frame=last;
        }
    }
    static final class Frame {
        final long target,source;
        final int length,applied;
        final String dataset;
        final List<Object> fits=new ArrayList<>();
        final List<Number> response;
        Frame(OrbitSpectrumR24.Clock clock,int[] count,double[] stamps,double[] weights,double total,
                WindowContestR24.Log log,WindowAdmissionR24.Ticket advice,int age){
            applied=advice==null||!advice.changed?-1:advice.use?MARKS[age]:0;
            int t=length=clock.t;
            var d=clock.d;
            target=d.ordinals[t];source=d.ordinals[clock.source];dataset=d.datasetHash;
            for(int i=0;i<MARKS.length;i++)if(Double.isFinite(stamps[i]))
                fits.add(Arrays.asList(MARKS[i],count[i],weights[i]/total));
            response=log==null||log.last!=t||log.consulted==0?Collections.emptyList():
                    Arrays.asList(MARKS[log.first],MARKS[log.second],MARKS[log.memory],
                            log.seen,log.side,log.code,log.consulted);
        }
        Frame(OrbitSpectrumR24.Clock clock,List<Object> rows,int leading,int updates,double fast,int age){
            applied=RESIDUAL;
            length=clock.t;var d=clock.d;
            target=d.ordinals[length];source=d.ordinals[clock.source];dataset=d.datasetHash;
            fits.addAll(rows);
            response=Arrays.asList(leading,updates,fast,age);
        }
        Frame(OrbitSpectrumR24.Clock clock,List<Object> rows,int leading,int axis,double mass,int updates,int comparisons){
            applied=ASSIGNMENT;length=clock.t;
            var d=clock.d;
            target=d.ordinals[length];source=d.ordinals[clock.source];dataset=d.datasetHash;
            fits.addAll(rows);response=Arrays.asList(leading,axis,mass,updates,comparisons);
        }
        Frame(OrbitSpectrumR24.Clock clock,List<Object> rows,int leading,int axis,double mass,
              int updates,int comparisons,int terms){
            applied=RELATION;length=clock.t;
            var d=clock.d;
            target=d.ordinals[length];source=d.ordinals[clock.source];dataset=d.datasetHash;
            fits.addAll(rows);response=Arrays.asList(leading,axis+1,mass,updates,comparisons,terms);
        }
        Frame(OrbitSpectrumR24.Clock clock,List<Object> rows,int leading,int updates,int comparisons,int lane,boolean changed){
            applied=PAIRED;length=clock.t;
            var d=clock.d;
            target=d.ordinals[length];source=d.ordinals[clock.source];dataset=d.datasetHash;
            fits.addAll(rows);response=Arrays.asList(leading,updates,comparisons,lane+1,changed?1:0);
        }
        List<Object> facts(){return Arrays.asList(target,source,length,dataset,fits,response,applied);}
    }
    static String bind(Object facts,String live,String policy,long ordinal,String issue,int pos,
            byte[] raw,int a,int b,int c,int act,long deadline){
        return FreezeReturnR24.hash("R24_WINDOW_ORIGINAL_V1",live,policy,ordinal,issue,pos,
                StatsR27.sha256(raw),a,b,c,act,deadline,facts);
    }
    /** Must immediately follow the owner's INSERT OR IGNORE. A duplicate,
     * late label or a retry is never allowed to attach a new explanation
     * to an old forecast. FreezeReturn also requires the absence of the
     * old row at transaction entry. Each runtime only keeps two pages. */
    static void append(ResearchWriteQueueR27.Batch batch,Capture capture,String id,String policy,
            long ordinal,String issue,int pos,byte[] raw,int a,int b,int c,int act,long deadline){
        if(capture==null||capture.frame==null)return;
        var f=capture.frame;
        if(f.target!=ordinal||f.source>=ordinal||f.fits.isEmpty())return;
        var body=f.facts();
        String hash=bind(body,id,policy,ordinal,issue,pos,raw,a,b,c,act,deadline);
        String json=JsonR27.write(Arrays.asList(body,hash));
        batch.add("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) "+
                "SELECT ?,?,?,frozen_at FROM r27_live_frozen WHERE changes()=1 AND policy_hash=? "+
                "AND target_ordinal=? AND target_issue=? AND status='FROZEN' AND hit=-1 AND settled_at=0 "+
                "AND deadline_at=? AND position=? AND n1=? AND n2=? AND n3=? AND act=? AND probabilities=?",
                PREFIX+id,slot(ordinal),json,id,ordinal,issue,deadline,pos,a,b,c,act,raw);
    }
    private static int band(Object input){
        int n=number(input);
        need(Arrays.binarySearch(MARKS,n)>=0);return n;
    }
    private static String regressionNote(List<?> rows,List<?> info,int length,String issue,long source){
        need(info.size()==4&&!rows.isEmpty()&&rows.size()<=ResponseFieldR24.H);
        int lead=number(info.get(0)),updates=number(info.get(1)),age=number(info.get(3));
        double fast=finite(info.get(2));
        need(age<=length&&age>10&&updates>0&&updates<=age-10&&fast>=0.&&fast<=1.);
        StringBuilder s=new StringBuilder("第 ").append(issue).append(" 期预测 · 最新可见 ")
                .append(TargetIssueResolver.fromSequenceOrdinalSU1(source))
                .append("\n开奖前多期误差回归 · 最大单项贡献来自 ").append(lead).append("期")
                .append("\n连续区间 ").append(age).append(" 期，已更新 ").append(updates)
                .append(String.format(Locale.ROOT," 次（含部分特征），近期模型权重 %.1f%%。",100.*fast))
                .append("\n后半段/前半段已知样本、路径完整样本、水平与方向系数");
        boolean found=false;int last=0;
        for(Object row:rows){
            var r=list(row,7);
            int h=number(r.get(0)),a=number(r.get(1)),b=number(r.get(2)),u=number(r.get(3)),v=number(r.get(4));
            double x=finite(r.get(5)),y=finite(r.get(6));
            need(ResponseFieldR24.span(h)&&h>last&&h<=age&&a<=h/2&&b<=h/2&&4*a>=h&&4*b>=h&&u<=a&&v<=b);
            if(h==lead){need(x!=0.||y!=0.);found=true;}
            last=h;
            s.append(String.format(Locale.ROOT,"\n%d期 · %d/%d · %d/%d · %+.4g，%+.4g",h,a,b,u,v,x,y));
            if(4*u<h||4*v<h)s.append("（仅用排名与入选信息）");
        }
        need(found);
        return s.append("\n系数表示对误差的修正方向和强度，不能作为中奖概率。").toString();
    }
    private static String assignmentNote(List<?> rows,List<?> info,int length,String issue,long source){
        need(info.size()==5&&!rows.isEmpty()&&rows.size()<=AssignmentR24.H);
        int best=number(info.get(0)),map=number(info.get(1));
        double p=finite(info.get(2));
        int updates=number(info.get(3)),scored=number(info.get(4));
        need(updates<=length&&scored<=updates&&updates>=10&&map<AssignmentR24.AXES&&map>=0&&p>0.&&p<=1.);
        StringBuilder s=new StringBuilder("第 ").append(issue).append(" 期预测 · 最新可见 ")
                .append(TargetIssueResolver.fromSequenceOrdinalSU1(source))
                .append("\n联合指派 · 权重最高的单项为 ").append(best).append(" 期")
                .append(AssignmentR24.route(map)).append(String.format(Locale.ROOT," %.1f%%",100.*p));
        boolean valid=false;
        int last=0;
        double total=0.;
        for(Object v:rows){
            var a=list(v,3);
            int w=number(a.get(0)),n=number(a.get(1));double mass=finite(a.get(2));
            need(w>last&&AssignmentR24.spanKnown(w)&&w<=length&&n>=10&&2*n>=w&&n<=w&&n<=updates);
            need(mass>0.&&mass<=1.+1.e-12&&mass<=p*AssignmentR24.AXES+1.e-12);
            if(best==w){need(p<=mass+1.e-12);valid=true;}
            total+=mass;last=w;
            s.append(String.format(Locale.ROOT,"\n%d期 · 可见 %d 期 · 权重 %.1f%%",w,n,100.*mass));
        }
        need(valid&&Math.abs(total-1.)<1.e-9);
        return s.append("\n累计学习 ").append(updates).append(" 期 · 已比较 ").append(scored)
                .append(" 期 · 权重只反映各窗口的贡献").toString();
    }
    private static String pairedNote(List<?> rows,List<?> info,int length,String issue,long source){
        need(info.size()==5&&!rows.isEmpty()&&rows.size()<=PairedTransportR24.H);
        int lane=number(info.get(3))-1,changed=number(info.get(4));
        need(lane>=-1&&lane<RankExchangeR24.TYPES&&changed>=0&&changed<=1);
        int[] up=new int[PairedTransportR24.H],down=up.clone();
        double[] weights=new double[PairedTransportR24.H];
        int best=number(info.get(0)),updates=number(info.get(1)),scored=number(info.get(2));
        need(10<=updates&&updates<=length&&scored>=0&&scored<=updates);
        var text=new StringBuilder("第 ").append(issue).append(" 期预测 · 最新可见 ")
                .append(TargetIssueResolver.fromSequenceOrdinalSU1(source))
                .append("\n双轨排序 · 交互贡献分解 · 主导窗口 ").append(best).append(" 期");
        double total=0.,peak=0.,leader=0.;
        int last=0,prior=0;
        for(Object raw:rows){
            var row=list(raw,7);
            int span=number(row.get(0)),n=number(row.get(1)),axes=number(row.get(2)),term=number(row.get(3))-1;
            double share=finite(row.get(4));
            need(span>last&&AssignmentR24.spanKnown(span)&&span<=length&&share>0.&&share<=1.+1.e-12);
            need(n>=10&&2*n>=span&&n>=prior&&n<=span&&n<=updates);
            int h=0;
            while(h<PairedTransportR24.H&&PairedTransportR24.span(h)!=span)h++;
            need(h<PairedTransportR24.H);
            up[h]=number(row.get(5));down[h]=number(row.get(6));weights[h]=share;
            need(up[h]>=0&&up[h]<=n&&down[h]>=0&&down[h]<=n-up[h]);
            need(lane>=0||up[h]+down[h]==0);
            for(int j=0;j<h;j++)need(up[j]<=up[h]&&down[j]<=down[h]);
            need(axes>=0&&axes<(1<<ContrastBasisR24.N)&&term>=-1&&term<ContrastBasisR24.N);
            need(term<0?axes==0:(axes&(1<<term))!=0);
            last=span;prior=n;total+=share;peak=Math.max(peak,share);
            if(span==best)leader=share;
            text.append(String.format(Locale.ROOT,"\n%d 期 · 配对 %d 期 · 权重 %.1f%%",span,n,100.*share));
            if(lane>=0)text.append("\n同类换位多中 ").append(up[h]).append(" 次 · 少中 ").append(down[h]).append(" 次");
            if(axes==0)text.append(" · 比较两模型均值");
            else{
                text.append("\n主要贡献 · ").append(ContrastBasisR24.term(term));
                for(int i=0;i<ContrastBasisR24.N;i++)
                    if(i!=term&&(axes&1<<i)!=0)text.append("、").append(ContrastBasisR24.term(i));
            }
        }
        need(leader>0.&&leader==peak&&Math.abs(total-1.)<1.e-9);
        need((changed==1)==(lane>=0&&RankExchangeR24.admit(weights,up,down)));
        text.append("\n保留原式的出手时机。");
        if(lane>=0)text.append("提议").append(RankExchangeR24.name(lane)).append(changed==1?"，已换位。":"，依据不足，沿用原排序。");
        else text.append("未提出可区分的换位，沿用原排序。");
        return text.append("\n已学习 ").append(updates).append(" 期 · 逐期比较 ").append(scored)
                .append(" 期 · 权重表示预测贡献，不能作为命中率。").toString();
    }
    private static String kernelNote(List<?> rows,List<?> info,int length,String issue,long source){
        need(info.size()==6&&!rows.isEmpty()&&rows.size()<=RelationalKernelR24.H);
        int best=number(info.get(0)),axis=number(info.get(1))-1;
        double contribution=finite(info.get(2));
        int updates=number(info.get(3)),scored=number(info.get(4)),terms=number(info.get(5));
        need(10<=updates&&updates<=length&&scored>=0&&scored<=updates&&axis>=-1&&axis<3);
        need(terms>=0&&terms<=rows.size()*RelationalKernelR24.FEATURES&&contribution>=0.&&contribution<=1.+1.e-10);
        need((axis<0)==(terms==0)&&(axis<0)==(contribution==0.));
        var text=new StringBuilder("第 ").append(issue).append(" 期预测 · 最新可见 ")
                .append(TargetIssueResolver.fromSequenceOrdinalSU1(source))
                .append("\n双段位置关系核 · 主导窗口 ").append(best).append(" 期");
        if(axis<0)text.append("\n前后段暂无共同支持，沿用合并分布");
        else text.append("\n主要贡献由").append(RelationalKernelR24.axis(axis))
                .append(String.format(Locale.ROOT,"提供（%.1f%%）",100.*contribution));
        double total=0.,peak=0.,leader=0.;
        int last=0;
        for(Object raw:rows){
            var a=list(raw,4);
            int w=number(a.get(0)),older=number(a.get(1)),recent=number(a.get(2));
            double mass=finite(a.get(3));
            need(w>last&&AssignmentR24.spanKnown(w)&&w<=length&&mass>0.&&mass<=1.+1.e-12);
            need(older<=w/2&&recent<=w/2&&older*4>=w&&recent*4>=w&&older+recent>=10&&older+recent<=updates);
            last=w;
            total+=mass;peak=Math.max(peak,mass);
            if(w==best)leader=mass;
            text.append(String.format(Locale.ROOT,"\n%d期 · 前段 %d 期 · 后段 %d 期 · 权重 %.1f%%",w,older,recent,100.*mass));
        }
        need(leader>0.&&leader==peak&&Math.abs(total-1.)<1.e-9);
        return text.append("\n已学习 ").append(updates).append(" 期 · 已比较 ").append(scored)
                .append(" 期 · 权重表示贡献，不计作胜率").toString();
    }
    static String describe(Object doc,long target,String issue){
        var data=list(doc,7);
        need(data.get(0) instanceof Long&&((Long)data.get(0))==target&&data.get(1) instanceof Long);
        long source=(Long)data.get(1);
        int length=number(data.get(2));
        need(target>source&&source>0&&length<=RemapTensorR24.LIMIT&&length>=MARKS[0]&&
                data.get(3) instanceof String&&((String)data.get(3)).matches("[0-9a-f]{64}"));
        need(data.get(4) instanceof List&&data.get(5) instanceof List);
        List<?> fitting=(List<?>)data.get(4),pair=(List<?>)data.get(5);
        if(paired(data.get(6)))return pairedNote(fitting,pair,length,issue,source);
        if(kernel(data.get(6)))return kernelNote(fitting,pair,length,issue,source);
        if(assignment(data.get(6)))return assignmentNote(fitting,pair,length,issue,source);
        if(regression(data.get(6)))return regressionNote(fitting,pair,length,issue,source);
        need(!fitting.isEmpty()&&fitting.size()<=MARKS.length);
        StringBuilder s=new StringBuilder("第 ").append(issue).append(" 期预测 · 最新可见 ")
                .append(TargetIssueResolver.fromSequenceOrdinalSU1(source)).append("\n窗口长度、有效样本、矩阵权重");
        double sum=0.;int last=0;Set<Integer> available=new HashSet<>();
        for(Object v:fitting){
            var record=list(v,3);int h=band(record.get(0)),n=number(record.get(1));
            double w=finite(record.get(2));
            need(h>last&&h<=length&&n>=MARKS[0]&&2*n>=h&&n<=h&&w>0.&&w<=1.);
            sum+=w;last=h;available.add(h);
            s.append(String.format(Locale.ROOT,"\n%d期 · %d 个 · %.1f%%",h,n,100.*w));
        }
        need(Math.abs(sum-1.)<1.e-9);
        int active=index(data.get(6));
        need(active==-1||!pair.isEmpty());
        if(!pair.isEmpty()){
            need(pair.size()==7);
            int l=band(pair.get(0)),r=band(pair.get(1)),mem=band(pair.get(2)),n=number(pair.get(3));
            int win=number(pair.get(4)),section=number(pair.get(5)),used=number(pair.get(6));
            need(l<r&&available.contains(l)&&available.contains(r)&&mem<=length&&n>0&&n<=mem
                    &&win<=n&&section<WindowContestR24.STATES&&used>0&&used<=WindowContestR24.N);
            s.append("\n主要分歧 · ").append(l).append(" 期与 ").append(r).append(" 期，参考近 ")
                    .append(mem).append(" 期").append(section==0?"跨结构":"同向矩阵").append("反馈。")
                    .append("只有一方命中时前者占 ").append(win).append('/').append(n)
                    .append("，不代表整体胜率。");
        }
        if(active>0){
            need(band(active)<=length&&active>MARKS[0]);
            s.append("\n按近 ").append(active).append(" 期已结结果分段比较后换号，原前三概率之和不变。");
        }else if(active==0)s.append("\n换号证据不足，保留原矩阵前三号码。");
        else s.append("\n本期无可用的换号建议。");
        return s.toString();
    }
    /** Optional projection for the last verified page item. Even an
     * overwritten slot must match the original owner, issue and all ten
     * probabilities. A failed display check never alters a denominator. */
    public static String note(SQLiteDatabase db,CancellationSignal cancel,String id,FormulaDescriptionR24 formula,String issue){
        if(formula==null||!formula.pathWindow||!TargetIssueResolver.isValid(issue))return "";
        String missing="该期无可核实的窗口明细。";
        long target=TargetIssueResolver.sequenceOrdinalSU1(issue);
        try(Cursor row=db.rawQuery("SELECT payload_json,updated_at FROM r27_chart_cache WHERE panel_id=? AND key=?",
                new String[]{PREFIX+id,slot(target)},cancel)){
            if(!row.moveToFirst()||row.isNull(0))return missing;
            var original=FreezeReturnR24.one(db,id,target);
            if(original==null||original.predraw()!=null||!original.f.frozen)return missing;
            var f=original.f;
            if(!issue.equals(f.issue)||f.freeze!=row.getLong(1)||f.pos!=formula.position)return missing;
            var packed=list(JsonR27.parse(row.getString(0)),2);
            String expected=bind(packed.get(0),id,formula.policy,target,issue,f.pos,f.raw,f.a,f.b,f.c,f.act,f.deadline);
            if(!expected.equals(packed.get(1))||
                    paired(list(packed.get(0),7).get(6))!=formula.pairedWindow||
                    kernel(list(packed.get(0),7).get(6))!=formula.kernelWindow||
                    assignment(list(packed.get(0),7).get(6))!=formula.assignmentWindow||
                    regression(list(packed.get(0),7).get(6))!=formula.responseWindow)return missing;
            return describe(packed.get(0),target,issue);
        }catch(RuntimeException broken){
            if(cancel!=null)cancel.throwIfCanceled();
            return missing;
        }
    }
    private ForecastWindowR24(){}
}
