package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.ResearchVisualDataR82.Panel;
import com.ethk3.novaonepro.ResearchVisualDataR82.Point;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ChartCacheR27.*;
import static com.ethk3.novaonepro.strategyv2.GenerationWindowR24.*;

/** P10. The R30 counter is a receipt sequence, not a batch or epoch.
 * Only the sealed ten-way validation ledger carries optimizer coordinates.
 * Never coerce an unrecognized role into a held-out result. */
public final class TrainingWindowR24 {
    private TrainingWindowR24(){}
    private static final int LIMIT=24;
    private static final List<String> SPLITS=Arrays.asList("H_TRAIN","H_SELECT","DEVELOPMENT_VALIDATION_SELECT",
            "DEVELOPMENT_VALIDATION","H_HOLDOUT");
    private static final List<String> LINES=Arrays.asList("训练","开发挑选","复用 SELECT","开发验证","旧留出");
    private static String label(String run,long id){return (run.startsWith("R30_")?"回执":"E")+id;}
    private static double loss(Cursor c,int i){
        if((c.getType(i)==Cursor.FIELD_TYPE_FLOAT||c.getType(i)==Cursor.FIELD_TYPE_INTEGER)
                &&Double.isFinite(c.getDouble(i))&&c.getDouble(i)>=0)return c.getDouble(i);
        return Double.NaN;
    }
    private static final class Entry {
        final double[] values=new double[SPLITS.size()];
        final boolean[] seen=new boolean[values.length];
        final StringBuilder details=new StringBuilder();
        int bad;
        Entry(){Arrays.fill(values,Double.NaN);}
        void read(String split,double v){
            int i=SPLITS.indexOf(split);
            details.append("\n").append(split).append("  ");
            if(i<0){bad++;details.append("未知分段，未绘制");return;}
            if(seen[i]){values[i]=Double.NaN;bad++;details.append("同键冲突，未绘制");return;}
            seen[i]=true;
            values[i]=v;
            if(!Double.isFinite(v)){bad++;details.append("缺数或超界");}else details.append(v);
        }
    }
    private static final String NOTE="同一训练运行的二元对数损失。R30 行号记分段回执，优化步另查。开发验证复用 SELECT，不计独立确认。未知分段留空。";
    static Map<String,Object> latest(SQLiteDatabase db){
        String run=null;
        try(Cursor c=db.rawQuery("SELECT run_id FROM r27_atomnet_epoch ORDER BY recorded_at DESC,run_id LIMIT 1",null)){
            if(c.moveToFirst())run=c.getString(0);
        }
        List<Object> pts=new ArrayList<>();Map<Long,Entry> by=new TreeMap<>();int invalid=0;
        if(run!=null)try(Cursor c=db.rawQuery("SELECT epoch,split,logloss FROM r27_atomnet_epoch WHERE run_id=? ORDER BY epoch,split",new String[]{run})){
            while(c.moveToNext()){
                CooperativeContinuationR26.poll();
                if(c.getType(0)!=Cursor.FIELD_TYPE_INTEGER||c.getLong(0)<0){invalid++;continue;}
                by.computeIfAbsent(c.getLong(0),k->new Entry()).read(c.getString(1),loss(c,2));
            }
        }
        for(Map.Entry<Long,Entry> item:by.entrySet()){
            Entry e=item.getValue();invalid+=e.bad;
            List<Object> values=new ArrayList<>();for(double x:e.values)values.add(f(x));
            boolean paired=!run.startsWith("R30_")&&e.values[1]-e.values[0]>.02;
            Map<String,Object> p=pt(label(run,item.getKey()),values.get(0),null,null,-1,
                    "运行 "+run+e.details+(paired?"\n开发与训练差值超过 0.02，仅供诊断":""));
            p.put("stack",values);p.put("sourceSequence",item.getKey());
            pts.add(p);
        }
        Map<String,Object> m=panel("","LINES","r27_atomnet_epoch",run==null?"暂无训练记录":"运行 "+run,
                NOTE+" 无法归入曲线的记录 "+invalid,pts);
        m.put("series",LINES);m.put("invalidSplitOrLossRows",invalid);
        if(invalid>0)m.put("status","PARTIAL");
        return m;
    }

    private static void require(boolean test){if(!test)throw new IllegalArgumentException("TRAINING_RECEIPT");}
    private static double metric(Map<?,?> raw,String name,double max){
        Object x=raw.get(name);require(x instanceof Number);
        double d=((Number)x).doubleValue();require(Double.isFinite(d)&&d>=0&&d<=max);return d;
    }
    private static String segment(String phase){
        switch(phase){
            case "EVAL_SELECT":return "开发挑选";
            case "EVAL_DEVELOPMENT_VALIDATION":return "开发复核";
            case "EVAL_ONLINE_DEVELOPMENT_VALIDATION":return "在线更新后复核";
            default:throw new IllegalArgumentException("PHASE");
        }
    }
    static String readReceipt(SQLiteDatabase db,String run,Cursor c,List<Point> ce,List<Point> k3){
        long seq=c.getLong(0);
        String label="回执"+seq,details;
        long n=-1;double entropy=Double.NaN,brier=Double.NaN;
        try{
            String body=c.getString(1);
            require(c.getType(0)==Cursor.FIELD_TYPE_INTEGER&&seq>=0&&seq<=Integer.MAX_VALUE
                    &&body!=null&&body.length()<=RankSelectionR24.MAX_RECEIPT
                    &&run.matches("[a-f0-9]{64}")&&RankLedgerR24.verify(db,run,(int)seq,null,body));
            Map<?,?> m=(Map<?,?>)JsonR27.parse(body);
            require(run.equals(m.get("namespace"))&&RankSelectionR24.PROTOCOL.equals(m.get("protocol"))
                    &&SplitR27.SELECT.equals(m.get("role"))&&whole(m.get("receipt"))==seq
                    &&"ORIGINAL_SELECT_REUSED_DEVELOPMENT_ONLY".equals(m.get("sampleScope"))
                    &&"PER_POSITION_TOP3_TEN_WAY".equals(m.get("policy"))&&Boolean.FALSE.equals(m.get("eligibleForFormalUse")));
            long draws=whole(m.get("draws"));
            require(draws>0&&draws<=Integer.MAX_VALUE&&whole(m.get("positions"))==10*draws);
            double x=metric(m,"classCrossEntropy",Double.MAX_VALUE),y=metric(m,"rankedK3Brier",1);
            String scope=segment((String)m.get("phase"));
            details=label+" · "+scope+" · 轮次 "+whole(m.get("executedEpochs"))+
                    " · 已执行训练批次 "+whole(m.get("executedBatches"))+" · 本次 Adam 步 "+whole(m.get("candidateAdam"))+
                    " · 在线样本 "+whole(m.get("consumedOnlineSteps"))+"\n"+m.get("firstIssue")+" 至 "+m.get("lastIssue")+
                    " · 日历期 "+draws+" · 十分类交叉熵 "+x+" · K3 Brier "+y+"\n"+m.get("decision")+
                    " · 检查点 "+c.getString(2);
            n=draws;entropy=x;brier=y;
        }catch(IllegalArgumentException|NullPointerException|ClassCastException invalid){
            details=label+" · 角色、样本或原件不一致，两个指标均留空";
        }
        ce.add(new Point(label,entropy,Double.NaN,Double.NaN,n,details));
        k3.add(new Point(label,brier,Double.NaN,Double.NaN,n,details));
        return details;
    }
    private static final class Slice {
        String run;int size,offset,count;
        String anchor;
    }
    private static Slice locate(SQLiteDatabase db,boolean epoch,String filter,int index,CancellationSignal stop){
        Slice out=new Slice();StringBuilder seal=new StringBuilder(epoch?"EPOCH":"RANK10");
        String table=epoch?"r27_atomnet_epoch":"r24_rank_validation",key=epoch?"run_id":"namespace";
        if(!RankedResultR24.has(db,table)){out.anchor=StatsR27.sha256("EMPTY_"+table);return out;}
        String sql="SELECT "+key+",count(*),max(rowid),max("+(epoch?"recorded_at":"committed_at")+") FROM "+table
                +(filter.isEmpty()?"":" WHERE instr("+key+",?)>0")+" GROUP BY "+key+" ORDER BY 4 DESC,1";
        try(Cursor c=db.rawQuery(sql,filter.isEmpty()?null:new String[]{filter},stop)){
            while(c.moveToNext()){
                String id=c.getString(0);long n=c.getLong(1);
                require(id!=null&&id.length()<=256&&n>0&&n<=Integer.MAX_VALUE);
                seal.append('|').append(id.length()).append('/').append(id).append('/').append(n)
                        .append('/').append(c.getLong(2)).append('/').append(c.getLong(3));
                long pages=(n+LIMIT-1)/LIMIT;
                if(index>=out.count&&index<out.count+pages){
                    out.run=id;
                    int end=(int)n-(index-out.count)*LIMIT;
                    out.size=Math.min(LIMIT,end);out.offset=end-out.size;
                }
                out.count=Math.addExact(out.count,(int)pages);
            }
        }
        out.anchor=StatsR27.sha256(seal.toString());return out;
    }
    public static Page page(SQLiteDatabase db,boolean epoch,String filter,int index,String expected,CancellationSignal stop){
        require(index>=0&&filter!=null&&filter.length()<=256);
        String version=OriginalResearchR24.version(db);
        Slice s=locate(db,epoch,filter,index,stop);
        if(expected!=null&&!s.anchor.equals(expected)||index>=Math.max(1,s.count))throw new IllegalStateException("SOURCE_CHANGED");
        List<Panel> axes=new ArrayList<>();
        StringBuilder text=new StringBuilder();
        if(s.run!=null){
            text.append("第 ").append(index+1).append(" / ").append(s.count).append(" 页 · 运行 ").append(s.run)
                    .append("\n").append(epoch?NOTE:"同一 SELECT 开发样本反复比较，仅用于学习与回退。两张图分别缩放，数值越小越好。");
            List<Point> ce=new ArrayList<>(),k3=new ArrayList<>();
            String sql=(epoch?"SELECT epoch,split,logloss FROM r27_atomnet_epoch WHERE run_id=? ORDER BY epoch,split":
                    "SELECT sequence,CASE WHEN length(CAST(body AS BLOB))<=65536 THEN body END,checkpoint "+
                    "FROM r24_rank_validation WHERE namespace=? ORDER BY sequence")+" LIMIT "+s.size+" OFFSET "+s.offset;
            int found=0;
            try(Cursor c=db.rawQuery(sql,new String[]{s.run},stop)){
                while(c.moveToNext()){
                    found++;if(stop!=null)stop.throwIfCanceled();
                    text.append("\n\n");
                    if(epoch){
                        Entry e=new Entry();e.read(c.getString(1),loss(c,2));
                        text.append(c.getType(0)==Cursor.FIELD_TYPE_INTEGER&&c.getLong(0)>=0?
                                label(s.run,c.getLong(0)):"序号缺证").append(e.details);
                    }else text.append(readReceipt(db,s.run,c,ce,k3));
                }
            }
            require(found==s.size);
            if(!epoch){
                axes.add(axis("十分类交叉熵",ce,s.run));axes.add(axis("排名前三号码的 Brier 误差",k3,s.run));
            }
        }else text.append(epoch?"无匹配的训练分段。":"未找到匹配的十分类原始回执，可切换到分段记录。");
        if(!version.equals(OriginalResearchR24.version(db))
                ||!s.anchor.equals(locate(db,epoch,filter,index,stop).anchor))throw new IllegalStateException("SOURCE_CHANGED");
        return new Page(s.anchor,text.toString(),index,s.count,axes);
    }
    private static Panel axis(String title,List<Point> points,String run){
        return new Panel("charts",title,"LINE","r24_rank_validation",run,
                "SELECT 开发复用 · 越低越好","READY",points,null);
    }
}
