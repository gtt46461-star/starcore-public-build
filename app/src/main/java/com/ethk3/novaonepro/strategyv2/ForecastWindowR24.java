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
    static String describe(Object doc,long target,String issue){
        var data=list(doc,7);
        need(data.get(0) instanceof Long&&((Long)data.get(0))==target&&data.get(1) instanceof Long);
        long source=(Long)data.get(1);
        int length=number(data.get(2));
        need(target>source&&source>0&&length<=RemapTensorR24.LIMIT&&length>=MARKS[0]&&
                data.get(3) instanceof String&&((String)data.get(3)).matches("[0-9a-f]{64}"));
        need(data.get(4) instanceof List&&data.get(5) instanceof List);
        List<?> fitting=(List<?>)data.get(4),pair=(List<?>)data.get(5);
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
            if(!expected.equals(packed.get(1)))return missing;
            return describe(packed.get(0),target,issue);
        }catch(RuntimeException broken){
            if(cancel!=null)cancel.throwIfCanceled();
            return missing;
        }
    }
    private ForecastWindowR24(){}
}
