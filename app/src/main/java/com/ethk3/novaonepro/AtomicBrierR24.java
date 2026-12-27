package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** Short old-ABI reference only. Rebuild the binary event from the retained draw and immutable prediction. */
final class AtomicBrierR24 {
    private static final String SOURCE = DrawDependencyInputCP12.SOURCE;
    private static final String TABLE = AtomicToolWorldR943.CONTEXT;
    static final String WINDOW = "SELECT a.target_issue,a.base_issue,a.position,a.n1,a.n2,a.n3,a.features,"+
            "a.probabilities,a.network_probability,a.ablation,a.network_hash,a.trained_until,a.record_hash,a.hit,"+
            "a.settled_at,(SELECT CASE a.position WHEN 1 THEN d.n1 WHEN 2 THEN d.n2 WHEN 3 THEN d.n3"+
            " WHEN 4 THEN d.n4 WHEN 5 THEN d.n5 WHEN 6 THEN d.n6 WHEN 7 THEN d.n7 WHEN 8 THEN d.n8"+
            " WHEN 9 THEN d.n9 WHEN 10 THEN d.n10 END FROM "+SOURCE+" d WHERE d.issue=a.target_issue AND d.dirty=0),"+
            "(SELECT count(*) FROM "+SOURCE+" d WHERE d.issue=a.target_issue AND d.dirty=0)"+
            " FROM "+TABLE+" a WHERE a.hit<>-1 OR a.settled_at>0 ORDER BY a.target_issue DESC LIMIT 139";

    private static boolean valid(Cursor c){
        for(int i:new int[]{2,3,4,5,13,15})if(c.getType(i)!=Cursor.FIELD_TYPE_INTEGER||c.getInt(i)!=c.getLong(i))return false;
        if(c.getType(8)!=Cursor.FIELD_TYPE_FLOAT&&c.getType(8)!=Cursor.FIELD_TYPE_INTEGER)return false;
        String target=c.getString(0),base=c.getString(1),network=c.getString(10),until=c.getString(11);
        int pos=c.getInt(2),a=c.getInt(3),b=c.getInt(4),d=c.getInt(5),actual=c.getInt(15);
        double p=c.getDouble(8);
        if(c.getLong(16)!=1||c.getLong(14)<=0||pos<1||pos>10||actual<1||actual>10||
                !DecisionGateEngine.b12K3(a,b,d)||!Double.isFinite(p)||p<0||p>1||
                !TargetIssueResolver.exact(base,target).valid||!Batch2ContractCoreR926.isSha256(network)||
                until==null||(!until.isEmpty()&&(!TargetIssueResolver.isValid(until)||until.compareTo(target)>=0))
                || (actual==a||actual==b||actual==d?1:0)!=c.getInt(13))return false;
        try{
            return AtomicToolWorldR943.recordHash(target,base,pos,a,b,d,
                    AtomicToolWorldR943.unpack(c.getBlob(6),240),AtomicToolWorldR943.unpack(c.getBlob(7),480),
                    p,AtomicToolWorldR943.unpack(c.getBlob(9),7),network,until).equals(c.getString(12));
        }catch(IllegalArgumentException malformed){return false;}
    }

    static final class Values {
        final List<String> issues=new ArrayList<>();
        final List<String> keys=new ArrayList<>();
        final List<Double> losses=new ArrayList<>();
        int rejected;
        Values(SQLiteDatabase db,CancellationSignal stop){this(db,stop,null);}
        Values(SQLiteDatabase db,CancellationSignal stop,ChartWindowR35 window){
            try(Cursor c=db.rawQuery(WINDOW,null,stop)){
                while(c.moveToNext()){
                    if(stop!=null)stop.throwIfCanceled();
                    boolean accepted=valid(c);
                    if(window!=null)window.row(c,0,0,accepted);
                    if(!accepted){rejected++;continue;}
                    double error=c.getDouble(8)-c.getInt(13);
                    losses.add(0,error*error);issues.add(0,c.getString(0));
                    keys.add(0,c.getString(0)+" 位置 "+c.getInt(2)+" · K3 "+c.getInt(3)+","+c.getInt(4)+","+c.getInt(5)
                            +" · 预测 "+c.getDouble(8)+" · 标签 "+c.getInt(13)+" · 冻结 "+c.getString(12));
                }
            }
        }
    }

    static Panel load(SQLiteDatabase db,CancellationSignal stop){
        return load(db,stop,null);
    }
    static Panel load(SQLiteDatabase db,CancellationSignal stop,ChartWindowR35 window){
        Values v=new Values(db,stop,window);
        List<Point> points=new ArrayList<>();
        for(int i=19;i<v.losses.size();i++){
            double sum=0;StringBuilder detail=new StringBuilder();
            for(int j=i-19;j<=i;j++){sum+=v.losses.get(j);detail.append("\n").append(v.keys.get(j));}
            points.add(new Point(v.issues.get(i),sum/20,Double.NaN,Double.NaN,20,
                    "从 "+v.issues.get(i-19)+" 至 "+v.issues.get(i)+" 的 20 次有效观测，Brier "+sum/20+detail));
        }
        return new Panel(ChartsRepositoryR83.PAGE,"旧 ABI 神经预测误差 · 滚动 20 次","LINE",TABLE+" + "+SOURCE,
                "最近核对 "+(v.losses.size()+v.rejected)+" 条，有效 "+v.losses.size()+"，原件缺失或无效 "+v.rejected,
                "按各期冻结位置和 K3 核对二元误差。常数 0.30 对随机开奖的期望损失为 0.21。短窗只作参考，不能证明学习效果。",
                v.rejected>0?"PARTIAL_SHADOW_PAIRING":points.isEmpty()?"EMPTY_NEEDS_20_SETTLED":"READY",points,null);
    }
}
