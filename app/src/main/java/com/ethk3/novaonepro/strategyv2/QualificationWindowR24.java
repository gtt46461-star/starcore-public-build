package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.ResearchVisualDataR82.Panel;
import com.ethk3.novaonepro.ResearchVisualDataR82.Point;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ChartCacheR27.*;
import static com.ethk3.novaonepro.strategyv2.QualificationInboxR29.*;

/** P11. Read-only. No state below is passed back to the issuer or the gate. */
public final class QualificationWindowR24 {
    private QualificationWindowR24(){}
    private static final String FROM=" FROM r27_eprocess e JOIN r27_live_shadow l ON l.policy_hash=e.policy_hash ";
    private static final String SELECT="SELECT e.policy_hash,e.global_index,e.alpha,e.log_e_up,e.log_e_down,"
            +"e.n,e.acts,e.hits,e.last_ordinal,e.state,e.target_rate,l.status,t.first_ordinal,"
            +"c.blocked_ordinal,c.blocked_reason,c.consumed_total,"
            +"EXISTS(SELECT 1 FROM r29_qual_conflict x WHERE x.experiment_id=e.policy_hash AND x.resolved_at=0)"
            +FROM+"LEFT JOIN r29_qual_calendar t ON t.experiment_id=e.policy_hash "
            +"LEFT JOIN r29_qual_cursor c ON c.experiment_id=e.policy_hash ";
    private static final String ORDER=" ORDER BY e.global_index DESC";
    private static boolean real(Cursor c,int i){
        int t=c.getType(i);
        return (t==Cursor.FIELD_TYPE_INTEGER||t==Cursor.FIELD_TYPE_FLOAT)&&Double.isFinite(c.getDouble(i));
    }
    private static boolean ints(Cursor c,int... cols){
        for(int i:cols)if(c.getType(i)!=Cursor.FIELD_TYPE_INTEGER)return false;
        return true;
    }
    private static boolean same(double a,double b){
        return Double.isFinite(b)&&Math.abs(a-b)<=Math.ulp(a)*8;
    }
    private static final class Head {
        final long n,hits,acts,first,last,index;
        final String id,state,reason,description;
        final double alpha,rate,up,down,threshold;
        final boolean ok;
        Head(SQLiteDatabase db,Cursor c,CancellationSignal stop){
            id=c.getString(0);index=c.getLong(1);alpha=c.getDouble(2);up=c.getDouble(3);down=c.getDouble(4);
            n=c.getLong(5);acts=c.getLong(6);hits=c.getLong(7);last=c.getLong(8);state=c.getString(9);
            rate=c.getDouble(10);first=c.getLong(12);
            threshold=alpha>0&&alpha<1?Math.log(1/alpha):Double.NaN;
            if(index<=0||!real(c,2)||!real(c,3)||!real(c,4)||!real(c,10)||!Double.isFinite(threshold)
                    ||!same(SequentialQualificationR27.alpha(index),alpha)||!(rate>0&&rate<=1)
                    ||!ints(c,1,5,6,7,8)||hits<0||acts<hits||n<acts)reason="INVALID_EXPERIMENT";
            else if(!ints(c,12,13,15)||first<0||c.isNull(14))reason="MISSING_CALENDAR_OR_CURSOR";
            else if(c.getInt(16)!=0)reason="OPEN_CONFLICT";
            else if(c.getLong(15)!=n||!continuous(db,stop))reason="RECEIPT_GAP_OR_COUNTER_CONFLICT";
            else if(!BLOCK_NONE.equals(c.getString(14))&&!BLOCK_NOT_DUE.equals(c.getString(14)))
                reason=c.getString(14)+" @"+c.getLong(13);
            else if((BLOCK_NONE.equals(c.getString(14))&&c.getLong(13)!=-1)
                    ||(BLOCK_NOT_DUE.equals(c.getString(14))&&c.getLong(13)!=(n>0?last+1:first)))
                reason="CURSOR_BOUNDARY";
            else reason="";
            ok=reason.isEmpty();
            description="实验 "+id+" · 全局序号 "+index+" · "+c.getString(11)+"\n日历 "+n+" · 出手 "+acts+
                    " · 命中 "+hits+" · 末序号 "+last+"\nα "+alpha+" · 阈值 "+threshold+
                    "\n上行 log e "+up+" · 下行 log e "+down+" · 账载状态 "+state+
                    (ok?"\n连续性与计数相符 · "+c.getString(14):"\n阻断 "+reason);
        }
        boolean continuous(SQLiteDatabase db,CancellationSignal stop){
            try(Cursor q=db.rawQuery("SELECT count(*),min(target_ordinal),max(target_ordinal),sum(act),"+
                    "sum(CASE WHEN act=1 AND hit=1 THEN 1 ELSE 0 END),"+
                    "sum(CASE WHEN (act=1 AND hit IN(0,1) OR act=0 AND hit=-1) AND length(digest)=64 "+
                    "AND typeof(target_ordinal)='integer' THEN 0 ELSE 1 END) FROM r29_qual_receipt WHERE experiment_id=?",
                    new String[]{id},stop)){
                if(!q.moveToFirst()||n!=q.getLong(0))return false;
                if(n==0)return last==-1&&up==0&&down==0;
                return first==q.getLong(1)&&last==q.getLong(2)&&last-first==n-1&&acts==q.getLong(3)
                        &&hits==q.getLong(4)&&q.getLong(5)==0;
            }
        }
    }

    static Map<String,Object> overview(SQLiteDatabase db){
        List<Object> points=new ArrayList<>();int bad=0;
        try(Cursor c=db.rawQuery(SELECT+ORDER+" LIMIT 60",null)){
            while(c.moveToNext()){
                CooperativeContinuationR26.poll();
                Head h=new Head(db,c,null);
                if(!h.ok)bad++;
                Map<String,Object> bar=pt("#"+h.index,h.ok?f(h.up/h.threshold):null,
                        h.ok?f(-h.down/h.threshold):null,null,h.n,h.description);
                bar.put("experiment",h.id);bar.put("continuityBlock",h.reason);
                points.add(0,bar);
            }
        }
        Map<String,Object> result=panel("","BAR","r27_eprocess · r29_qual_cursor · r29_qual_receipt",
                "按全局序号取最近 "+points.size()+" 项 · 阻断 "+bad,
                "上行 log e 与实际阈值之比。断档与待结算保留原因，逐期曲线可另查。达到阈值仍须资格审查和授权。",points);
        result.put("refs",list(1.0,-1.0));if(bad>0)result.put("status","PARTIAL");
        return result;
    }

    private static Panel reconcile(SQLiteDatabase db,Head h,CancellationSignal stop){
        SequentialQualificationR27.State state=new SequentialQualificationR27.State(h.id,h.index,h.rate);
        List<Point> points=new ArrayList<>();
        int wanted=(int)Math.min(h.n,120);
        try(Cursor c=db.rawQuery("SELECT target_ordinal,target_issue,act,hit,u,state_after,digest FROM r29_qual_receipt "+
                "WHERE experiment_id=? ORDER BY target_ordinal",new String[]{h.id},stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                boolean act=c.getLong(2)==1,hit=c.getLong(3)==1;
                if(!ints(c,0,2,3)||c.isNull(1)||!real(c,4)||!same(act?(hit?1d:0d)-StatsR27.BASE:0d,c.getDouble(4))
                        ||c.isNull(6)||!c.getString(6).matches("[0-9a-f]{64}")||c.getLong(0)!=h.first+state.n)return null;
                state.observeContiguousR341(c.getLong(0),h.first+state.n,act,hit);
                if(!state.state.equals(c.getString(5)))return null;
                long cursor=wanted<2?0:(h.n-1)*points.size()/(wanted-1);
                if(state.n-1==cursor){
                    double a=state.logUp/h.threshold,b=-state.logDown/h.threshold;
                    points.add(new Point(c.getString(1),a,Double.NaN,Double.NaN,state.n,
                            c.getString(1)+" · 日历 "+state.n+" · 出手 "+state.acts+" · 命中 "+state.hits+
                            "\n上行 log e "+state.logUp+" · 下行 log e "+state.logDown+"\n"+state.state+
                            "\n回执 "+c.getString(6),Double.NaN,Double.NaN,new double[]{a,b}));
                }
            }
        }
        if(state.n!=h.n||state.hits!=h.hits||state.acts!=h.acts||state.lastOrdinal!=h.last
                ||!state.state.equals(h.state)||!same(state.logUp,h.up)||!same(state.logDown,h.down)||points.size()!=wanted)return null;
        return new Panel("charts","累计证据与阈值之比","LINES","r29_qual_receipt",h.id,"按日历顺序复算",
                "READY",points,null,Arrays.asList(1d,-1d),Arrays.asList("上行","下行（反向）"));
    }
    private static String anchor(SQLiteDatabase db,CancellationSignal stop){
        try(Cursor c=db.rawQuery("SELECT count(*),max(global_index),max(updated_at),sum(n),"+
                "(SELECT max(updated_at) FROM r29_qual_cursor),(SELECT max(rowid) FROM r29_qual_receipt) FROM r27_eprocess",null,stop)){
            if(!c.moveToFirst())throw new IllegalStateException("QUALIFICATION_VERSION");
            StringBuilder b=new StringBuilder();for(int k=0;k<c.getColumnCount();k++)b.append('|').append(c.getString(k));
            return b.toString();
        }
    }
    public static GenerationWindowR24.Page page(SQLiteDatabase db,String term,int index,String expected,CancellationSignal stop){
        if(term==null||term.length()>128||index<0)throw new IllegalArgumentException("QUALIFICATION_KEY");
        String version=OriginalResearchR24.version(db),anchor=StatsR27.sha256(term+anchor(db,stop));
        if(expected!=null&&!expected.equals(anchor))throw new IllegalStateException("SOURCE_CHANGED");
        String where=" WHERE instr(e.policy_hash,?)>0 OR '#'||e.global_index=?";
        String[] args={term,term};int count;
        try(Cursor c=db.rawQuery("SELECT count(*)"+FROM+where,args,stop)){
            if(!c.moveToFirst())throw new IllegalStateException("EXPERIMENT_COUNT");
            count=c.getInt(0);
        }
        if(index>=Math.max(1,count))throw new IllegalStateException("SOURCE_CHANGED");
        StringBuilder text=new StringBuilder();List<Panel> axes=new ArrayList<>();
        if(count==0)text.append("暂无匹配的序贯实验。");
        else try(Cursor c=db.rawQuery(SELECT+where+ORDER+" LIMIT 1 OFFSET "+index,args,stop)){
            if(!c.moveToFirst())throw new IllegalStateException("SOURCE_CHANGED");
            Head h=new Head(db,c,stop);
            text.append("第 ").append(index+1).append(" / ").append(count).append(" 页\n").append(h.description);
            if(h.ok&&h.n>0){
                Panel p=reconcile(db,h,stop);
                if(p==null)text.append("\n阻断 · 逐期回执与实验累计证据不一致");
                else{
                    axes.add(p);
                    text.append("\n已逐期复算 ").append(h.n).append(" 条回执，含首末点显示 ")
                            .append(p.points.size()).append(" 条。");
                }
            }else if(h.ok)text.append("\n等待首份有效回执。");
            text.append("\n此页仅复算回执中的计数和序贯数学。预测原件、独立性、证书与授权须分别核验。");
        }
        if(!version.equals(OriginalResearchR24.version(db))||!anchor.equals(StatsR27.sha256(term+anchor(db,stop))))
            throw new IllegalStateException("SOURCE_CHANGED");
        return new GenerationWindowR24.Page(anchor,text.toString(),index,count,axes);
    }
}
