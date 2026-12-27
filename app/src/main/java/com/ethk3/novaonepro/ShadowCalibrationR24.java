package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.GenerationWindowR24;
import java.util.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** CH03. This is a diagnostic view. It never updates a model or a gate. */
final class ShadowCalibrationR24 {
    private static final String SHADOW=DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    private static final String LABEL=DbHelper.TABLE_R35_OOS_LABEL;
    private static final int PER_PAGE=12;
    private static final String PAIRS =
            "SELECT s.target_issue,s.base_issue,s.position,s.n1,s.n2,s.n3,s.selected_hit_p,s.hit_label,"+
            "s.actual_number,s.record_hash,s.settlement_hash,s.runtime_version,s.bundle_hash,s.contract_hash,"+
            "s.lane,s.decision_action,l.provenance_hash,count(*),"+
            "CASE WHEN l.record_hash=s.settlement_hash AND s.game_code=l.game_code AND s.game_code=?"+
            " AND s.base_issue=l.base_issue AND s.position=l.position AND s.n1=l.n1 AND s.n2=l.n2 AND s.n3=l.n3"+
            " AND s.pre_draw_frozen=1 AND l.pre_draw_frozen=1 AND "+SettlementDisputeR35.ELIGIBLE_L+
            " AND l.prediction_created_at=CASE WHEN s.commit_at>0 THEN s.commit_at ELSE s.created_at END"+
            " AND l.prediction_created_at>0 AND l.draw_open_time>l.prediction_created_at"+
            " AND l.settled_at=s.settled_at AND s.settled_at>=l.draw_open_time"+
            " AND s.hit_label=l.hit_label AND s.actual_number=l.actual_number AND s.selected_hit_p=l.selected_hit_p"+
            " THEN 1 ELSE 0 END"+
            " FROM "+SHADOW+" s LEFT JOIN "+LABEL+" l ON l.target_issue=s.target_issue"+
            " WHERE s.settled=1 GROUP BY s.target_issue ORDER BY s.target_issue DESC LIMIT 2000";

    static final class Bin {
        int n,hits;
        double sum;
        final String name,latest;
        final int box;
        String first;
        Bin(String name,String issue,int box){this.name=name;latest=issue;this.box=box;}
        void add(double p,int label,String issue){n++;sum+=p;hits+=label;first=issue;}
        Point point() {
            double mean=sum/n;
            double[] interval=ChartsRepositoryR83.wilson(hits,n);
            String info=name+"\n"+first+" — "+latest+"，箱 ["+box*10+"%, "+(box+1)*10+"%"+(box==9?"]":")")
                    +"，预测均值 "+mean+"，命中 "+hits+"/"+n+"。每期一份冻结 K3 与原结算。";
            return new Point(name+" 箱"+(box+1),hits/(double)n,interval[0],interval[1],n,info,
                    Double.NaN,mean,null,null,true);
        }
    }

    private final List<Bin> boxes=new ArrayList<>();
    private final List<String> evidence=new ArrayList<>();
    private final Map<List<String>,Bin> indexed=new LinkedHashMap<>();
    private int total,badLabel,missingP,badP,unpaired,unknown,accepted;
    private static boolean hash(String value){return Batch2ContractCoreR926.isSha256(value);}
    private static boolean named(String value){return value!=null&&!value.trim().isEmpty();}
    private static boolean integer(Cursor c,int i) {
        return c.getType(i)==Cursor.FIELD_TYPE_INTEGER && c.getLong(i)==c.getInt(i);
    }
    private static boolean verified(Cursor c){
        if(c.getLong(17)!=1||c.getInt(18)!=1||!hash(c.getString(9))||!hash(c.getString(16))
                ||!TargetIssueResolver.exact(c.getString(1),c.getString(0)).valid)return false;
        int pos=c.getInt(2),a=c.getInt(3),b=c.getInt(4),d=c.getInt(5),actual=c.getInt(8);
        for(int i:new int[]{2,3,4,5,8})if(!integer(c,i))return false;
        if(pos<1||pos>10||!DecisionGateEngine.b12K3(a,b,d)||actual<1||actual>10)return false;
        int hit=(actual==a||actual==b||actual==d)?1:0;
        return hit==c.getInt(7)&&V51ChecksumEngine.sha256(c.getString(16)+"|"+actual+"|"+hit).equals(c.getString(10));
    }

    private String admit(Cursor c) {
        total++;
        int hit=c.getInt(7);
        if(!integer(c,7)||(hit!=0&&hit!=1)){badLabel++;return "非法标签";}
        if(c.isNull(6)){missingP++;return "概率未记录";}
        if(c.getType(6)!=Cursor.FIELD_TYPE_FLOAT&&c.getType(6)!=Cursor.FIELD_TYPE_INTEGER){
            badP++;return "概率类型错误";
        }
        double p=c.getDouble(6);
        if(p==-1d){missingP++;return "概率未记录（-1）";}
        if(!Double.isFinite(p)||p<0||p>1){badP++;return "非法概率";}
        if(!verified(c)){unpaired++;return "冻结或结算不匹配";}
        String issue=c.getString(0),version=c.getString(11),bundle=c.getString(12),contract=c.getString(13),
                lane=c.getString(14),role=c.getString(15),pos=c.getString(2);
        if(!named(version)||!hash(bundle)||!hash(contract)||!named(lane)||!named(role)){
            unknown++;return "旧 ABI 无法还原";
        }
        int b=Math.min(9,(int)(10*p));
        List<String> identity=Arrays.asList(version,bundle,contract,lane,role,pos,String.valueOf(b));
        Bin bin=indexed.get(identity);
        if(bin==null){
            bin=new Bin(version+" · 位置 "+pos+" · "+lane+" / "+role+" · K3 命中\n模型 "+bundle+"\n契约 "+contract,issue,b);
            boxes.add(bin);indexed.put(identity,bin);
        }
        bin.add(p,hit,issue);accepted++;
        return "有效 · 箱 "+(b+1);
    }

    private ShadowCalibrationR24(SQLiteDatabase db,CancellationSignal stop,boolean rows){this(db,stop,rows,null);}
    private ShadowCalibrationR24(SQLiteDatabase db,CancellationSignal stop,boolean rows,ChartWindowR35 window) {
        try(Cursor c=db.rawQuery(PAIRS,new String[]{V51Repository.GAME_CODE},stop)) {
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                int before=accepted;
                String status=admit(c);
                if(window!=null)window.row(c,0,0,accepted!=before);
                if(rows)evidence.add(c.getString(0)+" · "+status+" · "+c.getString(11)+" · "+c.getString(14)+"/"+c.getString(15)
                        +"\n位置 "+c.getString(2)+" · K3 "+c.getString(3)+","+c.getString(4)+","+c.getString(5)
                        +" · 概率 "+c.getString(6)+" · 开奖 "+c.getString(8)+" · 标签 "+c.getString(7)
                        +"\n冻结 "+c.getString(9)+"\n结算 "+c.getString(10)
                        +"\n模型 "+c.getString(12)+"\n契约 "+c.getString(13));
            }
        }
    }

    static int[] counts(SQLiteDatabase db,CancellationSignal stop) {
        ShadowCalibrationR24 view=new ShadowCalibrationR24(db,stop,false);
        return new int[]{view.total,view.accepted,view.boxes.size(),view.badLabel,view.unpaired,
                view.badP,view.missingP,view.unknown};
    }
    private String summary() {
        return "最近已结 "+total+"，有效 "+accepted+"，非法标签 "+badLabel+"，未记录概率 "+missingP
                +"，非法概率 "+badP+"，原件不匹配 "+unpaired+"，未知 ABI "+unknown+"，共 "+boxes.size()+" 箱";
    }
    static Panel panel(SQLiteDatabase db,CancellationSignal stop){return panel(db,stop,null);}
    static Panel panel(SQLiteDatabase db,CancellationSignal stop,ChartWindowR35 window){
        ShadowCalibrationR24 view=new ShadowCalibrationR24(db,stop,false,window);
        List<Point> points=new ArrayList<>();
        for(Bin b:view.boxes){if(points.size()==MAX_POINTS)break;points.add(b.point());}
        return new Panel(ChartsRepositoryR83.PAGE,"冻结影子概率校准 · 分版本与角色","RELIABILITY",
                SHADOW+" + "+LABEL,view.summary()+"。按最近目标期显示前 "+points.size()+" 箱",
                "横轴是同组平均预测，纵轴是实际命中率，竖线为 Wilson 95% 区间。不同组的点不相连。重叠点可按箱查询，仅作诊断。",
                points.isEmpty()?(view.total==0?"EMPTY_NEEDS_SETTLED_P":"NO_VERIFIED_PROBABILITY"):
                        view.accepted==view.total?"READY":"PARTIAL_SHADOW_PAIRING",points,null);
    }

    static GenerationWindowR24.Page page(SQLiteDatabase db,boolean rows,String key,int index,String expected,CancellationSignal stop){
        ShadowCalibrationR24 view=new ShadowCalibrationR24(db,stop,true);
        List<String> lines=new ArrayList<>();
        List<Point> axis=new ArrayList<>();
        StringBuilder signature=new StringBuilder(view.summary()).append('|').append(rows).append('|').append(key);
        for(String s:view.evidence) {
            signature.append('|').append(s.length()).append('#').append(s);
            if(rows&&s.contains(key))lines.add(s);
        }
        if(!rows)for(Bin b:view.boxes){
            Point p=b.point();
            if(p.details.contains(key)){
                if(lines.size()/PER_PAGE==index)axis.add(p);
                lines.add(p.details);
            }
        }
        String anchor=V51ChecksumEngine.sha256(signature.toString());
        int count=Math.max(1,(lines.size()+PER_PAGE-1)/PER_PAGE);
        if(expected!=null&&!expected.equals(anchor)||index<0||index>=count)
            throw new IllegalStateException("SOURCE_CHANGED");
        StringBuilder body=new StringBuilder(view.summary()).append("\n匹配 ").append(lines.size())
                .append(" 条 · 第 ").append(index+1).append(" / ").append(count).append(" 页");
        for(int i=index*PER_PAGE;i<Math.min(lines.size(),(index+1)*PER_PAGE);i++)body.append("\n\n").append(lines.get(i));
        return new GenerationWindowR24.Page(anchor,body.toString(),index,count,
                axis.isEmpty()?Collections.emptyList():Collections.singletonList(new Panel(ChartsRepositoryR83.PAGE,
                        "同模型、角色、位置分箱","RELIABILITY",SHADOW+" + "+LABEL,view.summary(),"逐组诊断","READY",axis,null)));
    }
}
