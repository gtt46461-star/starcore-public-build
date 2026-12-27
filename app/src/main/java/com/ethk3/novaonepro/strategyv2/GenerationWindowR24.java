package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ChartCacheR27.*;
import static com.ethk3.novaonepro.strategyv2.GenerationEvidenceR24.*;

/** Reads the immutable task of the same generation, not a task from the
 * most recent available dataset. Used by both plots and the original list. */
public final class GenerationWindowR24 {
    private static final String G="r27_generation";
    private static final String[] CURVES={"championHoldout","nullHoldout","i00Holdout"};
    private static final String[] COLUMNS={"champion_holdout_hr","null_champion_holdout_hr","i00_champion_holdout_hr"};
    private static final String[] LABELS={"主进化","打乱标签","随机对照"};
    static String source(SQLiteDatabase db){
        if(!RankedResultR24.has(db,"r30_frozen_confirm"))return G;
        return GenerationEvidenceR24.relation(new ArrayList<>());
    }
    static long whole(Object v){
        if(!integer(v)||((Number)v).longValue()<0)throw new IllegalArgumentException("COUNT");
        return ((Number)v).longValue();
    }
    private static Object read(Cursor c,int i){
        switch(c.getType(i)){
            case Cursor.FIELD_TYPE_STRING:return c.getString(i);
            case Cursor.FIELD_TYPE_INTEGER:return c.getLong(i);
            case Cursor.FIELD_TYPE_FLOAT:return c.getDouble(i);
            default:return null;
        }
    }
    private static String text(Object v){return v==null?"未记录":String.valueOf(v);}
    static final class Row {
        final Map<String,Object> m=new LinkedHashMap<>();
        final Double[] values=new Double[3];
        final long generation;
        final String loop,dataset,champion;
        final StringBuilder proof=new StringBuilder();
        String state="UNKNOWN_NO_HOLDOUT";
        Double lower;
        boolean verified;
        FrozenConfirmationR30.Task task;
        Row(Cursor c){
            for(int i=0;i<c.getColumnCount();i++)m.put(c.getColumnName(i),read(c,i));
            generation=whole(m.get("generation"));loop=text(m.get("loop"));dataset=text(m.get("dataset_hash"));
            champion=text(m.get("champion_hash"));
            try{
                Object h=((Map<?,?>)JsonR27.parse((String)m.get("detail_json"))).get("holdout");
                if(h instanceof Map)inspect((Map<?,?>)h);
            }catch(RuntimeException bad){state="INVALID_GENERATION_"+ChartFactsR24.failure(bad);Arrays.fill(values,null);}
            m.remove("detail_json");m.remove("frozen_packet_json");m.remove("frozen_result_json");
        }
        void inspect(Map<?,?> h){
            proof.append("\n确认任务 ").append(text(h.get("taskKey"))).append("\n原状态 ").append(text(h.get("status")));
            if(h.get("sourceGeneration")!=null&&!equal(h.get("sourceGeneration"),generation)){
                state="REUSED_EVIDENCE";proof.append(" · 复用 G").append(h.get("sourceGeneration"));return;
            }
            if(!Boolean.TRUE.equals(h.get("confirmationOutsideEvolution"))){state="LEGACY_OR_UNCONFIRMED";return;}
            if(!dataset.equals(h.get("datasetHash"))){state="CONFLICT_DATASET";return;}
            if(!"COMPLETED".equals(h.get("status"))){state="INCOMPLETE";return;}
            String reason=check(m,h,false);
            if(reason!=null){state=reason;return;}
            task=FrozenConfirmationR30.Task.parse((String)m.get("frozen_packet_json"));
            proof.append("\n留出块 ").append(task.block).append(" · [").append(task.from).append(", ").append(task.to)
                    .append(") · 冻结 ").append(task.frozenAt).append("\n源提交 ").append(task.sourceCommit);
            int missing=0;
            for(int i=0;i<3;i++){
                values[i]=score(i,h);
                if(values[i]==null)missing++;
            }
            state=missing==0?"VERIFIED_SCORE_ROWS":"SCORE_GAPS_"+missing;
            Double point=ReportChartsR30.finite(h.get("pairedLcbVsPrevious"));
            Double stored=ReportChartsR30.finite(m.get("paired_lcb"));
            boolean mark=equal(m.get("verified"),1);
            if(point!=null&&point.equals(stored)&&task.previous!=null&&mark==Boolean.TRUE.equals(h.get("verified"))
                    &&(!mark||point>0)){
                lower=point;verified=mark;
            }
        }
        private Double score(int i,Map<?,?> h){
            proof.append("\n").append(LABELS[i]).append(" · ");
            FrozenConfirmationR30.Policy p=i==0?task.champion:i==1?task.nullPolicy:task.i00;
            if(p==null||p.shuffled!=(i==1)||p.control!=(i!=0)||!dataset.equals(p.evaluationDatasetHash)){
                proof.append("未找到同角色、同数据集的冻结者");return null;
            }
            proof.append(p.policyHash);
            if(!(h.get(CURVES[i]) instanceof Map)){proof.append(" 缺损失和命中记录");return null;}
            Map<?,?> score=(Map<?,?>)h.get(CURVES[i]);
            try{
                long opportunities=whole(score.get("nSched")),acts=whole(score.get("nAct")),hits=whole(score.get("hits"));
                long gaps=whole(score.get("skippedGap"));
                Double value=ReportChartsR30.finite(score.get("hitRate"));
                if(!SplitR27.HOLDOUT.equals(score.get("split"))||opportunities!=task.to-task.from||gaps>opportunities
                        ||hits>acts||acts>opportunities-gaps)throw new IllegalArgumentException("SCOPE");
                proof.append(" · 命中 ").append(hits).append(" / ").append(acts).append(" · 机会 ").append(opportunities)
                        .append(" · 缺口 ").append(gaps);
                if(acts==0&&value==null&&m.get(COLUMNS[i])==null)return null;
                if(acts==0||value==null||Math.abs(value-hits/(double)acts)>1e-12||
                        !value.equals(ReportChartsR30.finite(m.get(COLUMNS[i]))))throw new IllegalArgumentException("RATE");
                return value;
            }catch(IllegalArgumentException invalid){proof.append(" · 原件冲突");return null;}
        }
        String summary(){
            return loop+" · G"+generation+"\n数据集 "+dataset+"\n当代首选 "+champion+"\n"+state+proof+
                    "\n与前代配对下界 "+text(lower)+" · "+(verified?"历史独立留出已确认":"无独立提升确认");
        }
    }

    static List<Row> read(SQLiteDatabase db,String where,String[] args,String order,int limit,CancellationSignal stop){
        List<Row> rows=new ArrayList<>();
        String sql="SELECT * FROM "+source(db)+" WHERE "+where+" ORDER BY "+order+" LIMIT "+limit;
        try(Cursor c=db.rawQuery(sql,args,stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                CooperativeContinuationR26.poll();
                rows.add(new Row(c));
            }
        }
        return rows;
    }
    static Map<String,Object> scores(SQLiteDatabase db){
        List<Object> points=new ArrayList<>();
        List<Row> rows=read(db,"loop=?",new String[]{RuntimeR27.LOOP},"generation DESC",120,null);
        int missing=0;
        String latest=rows.isEmpty()?"":rows.get(0).dataset;
        for(Row r:rows){
            if(!latest.equals(r.dataset))break;
            Map<String,Object> p=pt("G"+r.generation,r.values[0],null,null,-1,r.summary());
            p.put("open",r.values[1]);p.put("expected",r.values[2]);
            p.put("dataset",r.dataset);p.put("taskRead",r.state);
            if(!"VERIFIED_SCORE_ROWS".equals(r.state))missing++;
            points.add(0,p);
        }
        Map<String,Object> m=panel("","LINE3","r27_generation + r30_frozen_confirm",
                RuntimeR27.LOOP+" · "+latest+" · "+points.size()+" 代",
                "每代按同一冻结区间重算主策略、打乱标签与随机对照的命中率。"+
                "缺失或冲突 "+missing+" 代。历史留出不能证明未来表现，独立确认下界见 P15。",points);
        m.put("series",list("主进化","打乱标签","随机基线"));m.put("refs",list(0.30));
        if(missing>0)m.put("status",missing==points.size()?"INSUFFICIENT":"PARTIAL");
        return m;
    }
    static Map<String,Object> events(SQLiteDatabase db){
        List<Object> points=new ArrayList<>();
        Object[] labels={"出生","拒绝","无变化","重复","淘汰","存活","已确认接替"};
        String sql="SELECT generation,births,rejected,no_op,duplicates,retired,survivors,dataset_hash,champion_hash,"+
                "started_at,finished_at FROM r27_generation WHERE loop=? ORDER BY generation DESC LIMIT 60";
        int absent=0;
        try(Cursor c=db.rawQuery(sql,new String[]{RuntimeR27.LOOP})){
            while(c.moveToNext()){
                CooperativeContinuationR26.poll();
                String g="G"+c.getLong(0);
                StringBuilder evidence=new StringBuilder(RuntimeR27.LOOP+" · "+g+"\n数据集 "+c.getString(7)+
                        "\n当代首选 "+text(c.getString(8))+"\n起止 "+c.getLong(9)+" 至 "+c.getLong(10));
                List<Object> series=new ArrayList<>();
                for(int i=1;i<=6;i++)series.add(c.getType(i)==Cursor.FIELD_TYPE_INTEGER&&c.getLong(i)>=0?c.getLong(i):null);
                ChartFactsR24.Fact promoted=ChartFactsR24.scalar(db,"r27_lineage/"+g,
                        "SELECT count(*) FROM r27_lineage WHERE origin=? AND generation=? AND child_hash=? "+
                        "AND operator='SUCCESSION' AND role='CHAMPION_VERIFIED' AND parent_hash<>child_hash",
                        RuntimeR27.LOOP,Long.toString(c.getLong(0)),c.isNull(8)?"":c.getString(8));
                series.add(promoted.value);
                for(int i=0;i<series.size();i++){
                    if(series.get(i)==null)absent++;
                    evidence.append("\n").append(labels[i]).append("  ").append(text(series.get(i)));
                }
                evidence.append("\n接替记录 ").append(promoted.status);
                Map<String,Object> p=pt(g,series.get(0),null,null,-1,evidence.toString());
                p.put("stack",series);points.add(0,p);
            }
        }
        Map<String,Object> m=panel("","LINES","r27_generation + r27_lineage",RuntimeR27.LOOP+" · 最近 "+points.size()+" 代",
                "各阶段分列，单条策略可经历多个阶段。接替只统计同循环同代的冠军交接记录，不将验证标记当作晋升次数。",points);
        m.put("series",list(labels));if(absent>0)m.put("status","PARTIAL");
        return m;
    }

    /** Stable, parameterized lookup into all original generations including
     * unplotted ones. A source change restarts the sequence, never splices it. */
    public static final class Page {
        public final String anchor,body;
        public final int index,count;
        public final List<com.ethk3.novaonepro.ResearchVisualDataR82.Panel> axes;
        Page(String anchor,String body,int index,int count){
            this(anchor,body,index,count,Collections.emptyList());
        }
        public Page(String anchor,String body,int index,int count,List<com.ethk3.novaonepro.ResearchVisualDataR82.Panel> axes){
            this.anchor=anchor;this.body=body;this.index=index;this.count=count;
            this.axes=Collections.unmodifiableList(new ArrayList<>(axes));
        }
    }
    private static final int PAGE=6;
    static String watermark(SQLiteDatabase db,String loop,String term,CancellationSignal stop){
        StringBuilder id=new StringBuilder("GENERATION_1|"+loop+"|"+term);
        boolean tasks=RankedResultR24.has(db,"r30_frozen_confirm");
        boolean events=RuntimeR27.LOOP.equals(loop)&&RankedResultR24.has(db,com.ethk3.novaonepro.GenerationLedgerR35.EVENTS);
        String sql="SELECT count(*),max(rowid),max(finished_at),sum(verified)"+
                (events?",(SELECT max(rowid) FROM r35_generation_event)":"")+
                (tasks?",(SELECT max(rowid) FROM r30_frozen_confirm),(SELECT max(completed_at) FROM r30_frozen_confirm)":"")+
                " FROM r27_generation WHERE loop=?";
        try(Cursor c=db.rawQuery(sql,new String[]{loop},stop)){
            if(!c.moveToFirst())throw new IllegalStateException("GENERATION_ANCHOR");
            for(int i=0;i<c.getColumnCount();i++)id.append('|').append(c.getString(i));
        }
        return StatsR27.sha256(id.toString());
    }
    public static Page page(SQLiteDatabase db,boolean legacy,String filter,int index,String expected,CancellationSignal stop){
        String loop=legacy?"MAIN":RuntimeR27.LOOP,term=filter==null?"":filter.trim();
        if(index<0||index>Integer.MAX_VALUE/PAGE||term.length()>128)throw new IllegalArgumentException("INVALID_PAGE");
        String version=OriginalResearchR24.version(db),anchor=watermark(db,loop,term,stop);
        if(expected!=null&&!anchor.equals(expected))throw new IllegalStateException("SOURCE_CHANGED");
        String where="loop=?";
        List<String> args=new ArrayList<>();args.add(loop);
        if(!term.isEmpty()){
            String generation=term.matches("(?i)G[0-9]+")?term.substring(1):term;
            where+=" AND (CAST(generation AS TEXT)=? OR champion_hash=? OR dataset_hash=?)";
            args.add(generation);args.add(term);args.add(term);
        }
        String[] keys=args.toArray(new String[0]);
        int count;
        try(Cursor c=db.rawQuery("SELECT count(*) FROM r27_generation WHERE "+where,keys,stop)){
            if(!c.moveToFirst())throw new IllegalStateException("GENERATION_COUNT");
            count=(int)((c.getLong(0)+PAGE-1)/PAGE);
        }
        if(index>=Math.max(1,count))throw new IllegalStateException("SOURCE_CHANGED");
        StringBuilder details=new StringBuilder(loop+" · "+(count==0?"没有匹配代次":"第 "+(index+1)+" / "+count+" 页"));
        try(Cursor c=db.rawQuery("SELECT * FROM "+source(db)+" WHERE "+where+
                " ORDER BY generation DESC LIMIT "+PAGE+" OFFSET "+(index*PAGE),keys,stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                Row r=new Row(c);
                details.append("\n\n").append(r.summary()).append("\n出生 ").append(r.m.get("births"))
                        .append(" · 拒绝 ").append(r.m.get("rejected")).append(" · 淘汰 ").append(r.m.get("retired"))
                        .append(" · 存活 ").append(r.m.get("survivors"));
                if(!legacy&&RankedResultR24.has(db,com.ethk3.novaonepro.GenerationLedgerR35.EVENTS))
                    details.append(GenerationEventsR35.summary(db,r.dataset,r.generation,stop));
            }
        }
        if(!version.equals(OriginalResearchR24.version(db))||!anchor.equals(watermark(db,loop,term,stop)))
            throw new IllegalStateException("SOURCE_CHANGED");
        return new Page(anchor,details.toString(),index,count);
    }
}
