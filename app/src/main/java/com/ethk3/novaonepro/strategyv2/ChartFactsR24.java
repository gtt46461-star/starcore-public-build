package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.OperationCanceledException;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ChartCacheR27.*;

/** Missing input is a gap at the original key. A measured zero is a finite observation. */
final class ChartFactsR24 {
    private ChartFactsR24(){}
    static String failure(RuntimeException e){
        if(e instanceof OperationCanceledException||e instanceof java.util.concurrent.CancellationException||
                e instanceof CooperativeContinuationR26.CapacityUnavailable)throw e;
        String text=String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT);
        if(e instanceof SecurityException||text.contains("permission")||text.contains("not authorized"))return "PERMISSION_DENIED";
        if(text.contains("no such table")||text.contains("no such column"))return "SOURCE_MISSING";
        if(text.contains("locked")||text.contains("busy"))return "SOURCE_LOCKED";
        return "READ_ERROR";
    }
    static final class Fact {
        final String source,status;
        final Long value;
        Fact(String source,Long value,String status){this.source=source;this.status=status;this.value=value;}
        Map<String,Object> item(String label){
            Map<String,Object> entry=pt(label,value,null,null,value==null?-1:value,
                    label+"  "+describe()+"\n原键 "+source);
            entry.put("sourceKey",source);entry.put("readStatus",status);
            return entry;
        }
        String describe(){return value==null?"未知 · "+status:String.valueOf(value);}
    }
    static Fact scalar(SQLiteDatabase db,String source,String sql,String...args){
        try(Cursor c=db.rawQuery(sql,args.length==0?null:args)){
            if(!c.moveToFirst())return new Fact(source,null,"EMPTY_NO_ROWS");
            if(c.isNull(0))return new Fact(source,null,"NOT_RECORDED");
            if(c.getType(0)!=Cursor.FIELD_TYPE_INTEGER||c.getLong(0)<0)return new Fact(source,null,"INVALID_COUNT");
            long v=c.getLong(0);
            return c.moveToNext()?new Fact(source,null,"AMBIGUOUS"):new Fact(source,v,"READ_OK");
        }catch(RuntimeException failure){return new Fact(source,null,failure(failure));}
    }
    private static Long whole(Object v){
        if(!(v instanceof Number))return null;
        long n=((Number)v).longValue();
        return n>=0&&((Number)v).doubleValue()==n?n:null;
    }
    static Map<String,Object> counters(SQLiteDatabase db){
        List<Object> points=new ArrayList<>();
        int missing=0;
        Long from=null,to=null;
        String where=" WHERE loop='"+RuntimeR27.LOOP+"'";
        try(Cursor c=db.rawQuery("SELECT generation,detail_json,started_at,finished_at,dataset_hash FROM "+
                "r27_generation"+where+" ORDER BY generation DESC LIMIT 120",null)){
            while(c.moveToNext()){
                String gen="G"+c.getLong(0);
                StringBuilder info=new StringBuilder(RuntimeR27.LOOP+" · "+gen+" · "+c.getString(4)+
                        "\n代起止 "+c.getLong(2)+" 至 "+c.getLong(3));
                Map<?,?> values=Collections.emptyMap();
                try{
                    Object raw=((Map<?,?>)JsonR27.parse(c.getString(1))).get("counters");
                    if(raw instanceof Map)values=(Map<?,?>)raw;
                }catch(RuntimeException bad){info.append("\n计数原件 ").append(failure(bad));}
                List<Object> series=new ArrayList<>();
                for(String field:EvolutionLoopR27.COUNTERS){
                    Long v=whole(values.get(field));series.add(v);if(v==null)missing++;
                    info.append("\n").append(field).append("  ").append(v==null?"未记录":v.toString());
                }
                Map<String,Object> p=pt(gen,series.get(6),null,null,1,info.toString());
                p.put("stack",series);p.put("sourceKey",RuntimeR27.LOOP+"/"+gen);
                p.put("startedAt",c.getLong(2));p.put("finishedAt",c.getLong(3));
                points.add(0,p);
                if(to==null)to=c.getLong(3);from=c.getLong(2);
            }
        }
        Fact cpu=scalar(db,"r31_task_observation.work_cpu_ms/r27-evolution",
                "SELECT work_cpu_ms FROM r31_task_observation WHERE task_id='r27-evolution'");
        String first=from==null?"没有代记录":from+" 至 "+to;
        Map<String,Object> m=panel("","LINES","r27_generation + r31_task_observation",
                RuntimeR27.LOOP+" · 近 "+points.size()+" 代 · "+first,
                "按原代记录的累计计数，uniquePolicies 为去重策略数。缺测 "+missing+
                " 项保留断点。独立确认查 P15。进化任务记录的累计 CPU 毫秒 "+cpu.describe()+
                "，不能按代分摊或当作通过数量。",points);
        m.put("series",list((Object[])EvolutionLoopR27.COUNTERS));m.put("missingCounters",missing);
        m.put("cpuMs",cpu.value);m.put("cpuSource",cpu.source);m.put("cpuRead",cpu.status);
        if(missing>0)m.put("status","PARTIAL");
        return m;
    }
    static Map<String,Object> funnel(SQLiteDatabase db){
        List<Object> pts=new ArrayList<>();int unavailable=0;
        List<?> values=Collections.emptyList();Map<?,?> record=Collections.emptyMap();
        String key="r27_generation/"+RuntimeR27.LOOP,state="MISSING_GENERATION";
        try(Cursor c=db.rawQuery("SELECT generation,detail_json FROM r27_generation WHERE loop=? "+
                "ORDER BY generation DESC LIMIT 1",new String[]{RuntimeR27.LOOP})){
            if(c.moveToFirst()){
                key+="/"+c.getLong(0);state="MISSING_LEVEL";
                record=(Map<?,?>)JsonR27.parse(c.getString(1));Object levels=record.get("funnel");
                if(levels instanceof List)values=(List<?>)levels;
                if(values.size()>4){values=Collections.emptyList();state="UNKNOWN_LEVEL_ABI";}
            }
        }catch(RuntimeException failure){state=failure(failure);}
        for(int i=0;i<4;i++){
            Long v=i<values.size()?whole(values.get(i)):null;
            Fact part=new Fact(key+"/funnel/"+i,v,v==null?state:"READ_OK");
            Map<String,Object> bar=part.item(new String[]{"R0","R1","R2","存活"}[i]);
            if(v!=null&&i<3)bar.put("details",bar.get("details")+"\n"+BirthCohortR24.reasons(record,i));
            pts.add(bar);
            if(v==null)unavailable++;
        }
        Fact[] counts={
            scalar(db,"r27_policy/ACTIVE","SELECT count(*) FROM r27_policy WHERE state='ACTIVE'"),
            scalar(db,"r27_live_shadow/ACTIVE","SELECT count(*) FROM r27_live_shadow WHERE status IN ('ACTIVE','ACTIVE_REPAIR1')"),
            scalar(db,"r27_eprocess/QUALIFIED","SELECT count(*) FROM r27_eprocess WHERE state=?",SequentialQualificationR27.QUALIFIED),
            scalar(db,"r27_certificate/ACTIVE","SELECT count(*) FROM r27_certificate WHERE status='ACTIVE'")
        };
        for(int i=0;i<counts.length;i++){
            pts.add(counts[i].item(new String[]{"种群","影子池","资格","证书"}[i]));
            if(counts[i].value==null)unavailable++;
        }
        Map<String,Object> panel=panel("","BAR","r27_generation, r27_policy, r27_live_shadow, r27_eprocess, r27_certificate",
                key,"前四项为同代筛选记录。后四项是各表当前存量，不相加，也不推断授权。缺失 "+unavailable+" 项。",pts);
        if(unavailable>0)panel.put("status",unavailable==pts.size()?"READ_ERROR":"PARTIAL");
        return panel;
    }
    static Map<String,Object> health(SQLiteDatabase db,long now){
        List<Object> points=new ArrayList<>();int unavailable=0;
        String cause="EMPTY_NO_ROWS";
        try(Cursor rows=db.rawQuery("SELECT cpu_ms,wall_ms FROM r27_thread_cpu WHERE updated_at>? AND updated_at<=?",
                new String[]{Long.toString(now-120000),Long.toString(now)})){
            long cpu=0,wall=0;int threads=0;
            while(rows.moveToNext()){
                if(rows.getType(0)!=Cursor.FIELD_TYPE_INTEGER||rows.getType(1)!=Cursor.FIELD_TYPE_INTEGER||rows.getLong(0)<0||rows.getLong(1)<0)
                    throw new IllegalStateException("COUNTER");
                cpu=Math.addExact(cpu,rows.getLong(0));wall=Math.addExact(wall,rows.getLong(1));threads++;
            }
            if(wall>0){
                double ratio=cpu/(double)wall;
                points.add(pt("CPU/线程",ratio,null,null,threads,"r27_thread_cpu 最近 120 秒活跃线程的累计 CPU "+
                        cpu+" ms / 累计线程墙钟 "+wall+" ms。各线程记录独立于服务总表。"));
                cause=null;
            }else if(threads>0)cause="NO_WALL_INTERVAL";
        }catch(RuntimeException error){cause=failure(error);}
        if(cause!=null){unavailable++;points.add(new Fact("r27_thread_cpu",null,cause).item("CPU/线程"));}
        try(Cursor row=db.rawQuery("SELECT cpu_ms,wall_ms FROM r26_service_total ORDER BY rowid DESC LIMIT 1",null)){
            if(row.moveToFirst()&&row.getType(0)==Cursor.FIELD_TYPE_INTEGER&&row.getType(1)==Cursor.FIELD_TYPE_INTEGER&&row.getLong(0)>=0&&row.getLong(1)>0){
                points.add(pt("服务 CPU",row.getLong(0)/(double)row.getLong(1),null,null,1,
                        "r26_service_total 累计 CPU "+row.getLong(0)+" ms / 服务墙钟 "+row.getLong(1)+" ms"));
            }else{points.add(new Fact("r26_service_total",null,"NO_INTERVAL").item("服务 CPU"));unavailable++;}
        }catch(RuntimeException error){points.add(new Fact("r26_service_total",null,failure(error)).item("服务 CPU"));unavailable++;}
        int stuck=0,never=0,tasks=0;
        cause=null;
        try(Cursor c=db.rawQuery("SELECT task_id,wait_kind,wait_detail,wait_since,registered_at,cursor,last_progress FROM r26_task",null)){
            while(c.moveToNext()){
                WaitKindR27.Health h=WaitKindR27.health(c.getString(0),c.getString(1),c.getString(2),c.getLong(3),c.getLong(4),
                        c.getLong(5),c.getLong(6),now);
                if(h.stuck)stuck++;if(h.neverRun)never++;tasks++;
            }
            if(tasks==0)cause="NO_REGISTERED_TASKS";
        }catch(RuntimeException error){cause=failure(error);}
        if(cause!=null)unavailable+=2;
        points.add(new Fact("r26_task/stuck",cause==null?(long)stuck:null,cause==null?"READ_OK":cause).item("卡住"));
        points.add(new Fact("r26_task/never",cause==null?(long)never:null,cause==null?"READ_OK":cause).item("未运行"));
        String day=Long.toString(now-86400000);
        Fact generations=scalar(db,"r27_generation/24h/"+RuntimeR27.LOOP,
                "SELECT count(*) FROM r27_generation WHERE loop=? AND finished_at>? AND finished_at<=?",
                RuntimeR27.LOOP,day,Long.toString(now));
        points.add(generations.item("代/24h"));if(generations.value==null)unavailable++;
        Double p95=null;cause="NOT_RECORDED";
        try(Cursor row=db.rawQuery("SELECT detail_json FROM r27_generation WHERE loop=? ORDER BY generation DESC LIMIT 1",
                new String[]{RuntimeR27.LOOP})){
            if(row.moveToFirst()){
                Object v=((Map<?,?>)JsonR27.parse(row.getString(0))).get("candidateReplayP95Ms");
                if(v instanceof Number&&Double.isFinite(((Number)v).doubleValue())&&((Number)v).doubleValue()>=0)
                    p95=((Number)v).doubleValue();
            }
        }catch(RuntimeException error){cause=failure(error);}
        if(p95==null)unavailable++;
        points.add(pt("回放P95ms",p95,null,null,-1,"r27_generation/candidateReplayP95Ms  "+
                (p95==null?cause:p95+" ms")));
        Fact waits=scalar(db,"r27_write_wait/1h","SELECT sum(waits_over_200ms) FROM r27_write_wait WHERE hour_start>? AND hour_start<=?",
                Long.toString(now-3600000),Long.toString(now));
        points.add(waits.item("写等待>200ms/h"));if(waits.value==null)unavailable++;
        cause="MISSING_DENOMINATOR";
        try(Cursor row=db.rawQuery("SELECT sum(scheduled),sum(deadline_missed) FROM r27_opportunity "+
                "WHERE recorded_at>? AND recorded_at<=?",new String[]{day,Long.toString(now)})){
            if(row.moveToFirst()&&!row.isNull(0)&&!row.isNull(1)){
                long total=row.getLong(0),miss=row.getLong(1);
                if(total>0&&miss>=0&&miss<=total){
                    points.add(pt("冻结缺失率",miss/(double)total,null,null,total,"r27_opportunity 最近 24 小时 "+miss+" / "+total));
                    cause=null;
                }else if(total==0&&miss==0)cause="NOT_APPLICABLE";
            }
        }catch(RuntimeException error){cause=failure(error);}
        if(cause!=null){points.add(new Fact("r27_opportunity",null,cause).item("冻结缺失率"));unavailable++;}
        Map<String,Object> out=panel("","BAR","r27_thread_cpu, r26_service_total, r26_task, r27_generation, r27_write_wait, r27_opportunity",
                "采集于 "+now,"各指标单位和原始分母见点选说明。缺少 "+unavailable+" 项，不计作实测零。",points);
        if(unavailable>0)out.put("status",unavailable==points.size()?"READ_ERROR":"PARTIAL");
        return out;
    }

    static Map<String,Object> decision(SQLiteDatabase db){
        final String owner=com.ethk3.novaonepro.ResearchMainlineContributionAuditR922.TABLE;
        List<Object> points=new ArrayList<>();String read="READ_OK";
        Set<String> targets=new LinkedHashSet<>();
        try(Cursor c=db.rawQuery("SELECT target_issue,candidate_name,candidate_id,applied,influence_weight,status FROM "+
                owner+" ORDER BY target_issue DESC LIMIT 120",null)){
            while(c.moveToNext()){
                String issue=c.getString(0);int applied=c.getInt(3);
                boolean valid=com.ethk3.novaonepro.TargetIssueResolver.isValid(issue)&&c.getString(2)!=null&&!c.getString(2).isEmpty()
                        &&c.getType(3)==Cursor.FIELD_TYPE_INTEGER&&(applied==0||applied==1)
                        &&SkillWindowR24.Rows.number(c,4)&&c.getDouble(4)>=0&&c.getDouble(4)<=1
                        &&(applied==1||c.getDouble(4)==0);
                if(!valid)read="INVALID_WEIGHT";
                String detail="历史参与记录 "+issue+"\n候选 "+c.getString(2)+" · "+c.getString(1)+
                        "\n历史状态 "+c.getString(5)+" · "+(!valid?"权重矛盾":applied==1?"已参与":"未参与");
                Map<String,Object> p=pt(issue,valid?100*c.getDouble(4):null,null,null,valid?1:-1,detail);
                p.put("policyKey",c.getString(2));points.add(0,p);
                if(com.ethk3.novaonepro.TargetIssueResolver.isValid(issue))targets.add(issue);
            }
        }catch(RuntimeException error){read=failure(error);targets.clear();points.clear();}
        String active=DecisionReadR24.annotate(db,targets,points);
        Map<String,Object> panel=panel("","LINE",owner+" · V51 授权与精确结算",
                "历史参与权重 · "+points.size()+" 条",
                "历史权重按百分比展示，零权重不能说明当前资格。历史表 "+read+"。\n"+active,points);
        if(!"READ_OK".equals(read))panel.put("status","INVALID_WEIGHT".equals(read)?"PARTIAL":read);
        else if(points.isEmpty())panel.put("status","EMPTY_ALLOWED_ZERO");
        panel.put("legacyReadStatus",read);return panel;
    }
}
