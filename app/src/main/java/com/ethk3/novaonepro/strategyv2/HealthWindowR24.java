package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.ResearchVisualDataR82.Panel;
import com.ethk3.novaonepro.ResearchVisualDataR82.Point;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ChartCacheR27.*;

/** P13. One primary state per registered task. Diagnostic flags may overlap
 * that state. Numbers sharing a plot must have the same unit. */
public final class HealthWindowR24 {
    private HealthWindowR24(){}
    static final String[] STATE={"租约内运行","等待新期或事件","依赖受阻","未调度","租约过期","用户停用","隔离","资源等待","其他","缺证"};
    private static int classify(Cursor c,long now){
        String kind=c.getString(1),status=c.getString(7);
        if(c.isNull(0)||status==null||kind==null)return 9;
        if("RUNNING".equals(status)){
            if(c.getType(8)!=Cursor.FIELD_TYPE_INTEGER||c.getLong(8)<=0)return 9;
            return c.getLong(8)>now?0:4;
        }
        if(WaitKindR27.DISABLED_BY_USER.equals(kind))return 5;
        if(WaitKindR27.QUARANTINED.equals(kind)||"QUARANTINED".equals(status))return 6;
        if(WaitKindR27.NO_NEW_EVENT.equals(kind))return 1;
        if(WaitKindR27.DEPENDENCY.equals(kind))return 2;
        if(WaitKindR27.RESOURCE.equals(kind))return 7;
        for(int i:new int[]{4,5,6,9,10,11})if(c.getType(i)!=Cursor.FIELD_TYPE_INTEGER||c.getLong(i)<0)return 9;
        if(c.getLong(4)>0&&c.getLong(4)<=now&&c.getLong(5)==0&&c.getLong(6)==0
                &&c.getLong(9)==0&&c.getLong(10)==0&&c.getLong(11)==0)return 3;
        return 8;
    }
    static List<Object> tasks(SQLiteDatabase db,long now,String key,CancellationSignal stop,StringBuilder lines){
        List<Object> items=new ArrayList<>();long[] counts=new long[STATE.length];int total=0,stuck=0,never=0;
        String cause=null;
        try(Cursor c=db.rawQuery("SELECT task_id,wait_kind,substr(wait_detail,1,320),wait_since,registered_at,cursor,last_progress,"+
                "status,lease_until,last_served,fence,steps FROM r26_task WHERE instr(task_id,?)>0 ORDER BY task_id",
                new String[]{key},stop)){
            while(c.moveToNext()){
                int s=classify(c,now);
                WaitKindR27.Health h=WaitKindR27.health(c.getString(0),c.getString(1),c.getString(2),c.getLong(3),c.getLong(4),
                        c.getLong(5),c.getLong(6),now);
                if(h.stuck&&s!=0)stuck++;
                if(h.neverRun&&s==3)never++;
                counts[s]++;total++;
                if(lines!=null)lines.append("\n\n").append(c.getString(0)).append(" · ").append(STATE[s])
                        .append("\n调度 ").append(c.getString(7)).append(" · 游标 ").append(c.getString(5))
                        .append(" · 上次推进 ").append(c.getString(6)).append(" · 租约截止 ").append(c.getString(8))
                        .append("\n上次等待 ").append(h.detail);
            }
            if(total==0)cause=key.isEmpty()?"NO_REGISTERED_TASKS":"NO_MATCHING_TASK";
        }catch(RuntimeException e){cause=ChartFactsR24.failure(e);}
        for(int i=0;i<STATE.length;i++){
            items.add(new ChartFactsR24.Fact("r26_task/"+i,cause==null?counts[i]:null,
                    cause==null?"READ_OK":cause).item(STATE[i]));
        }
        if(lines!=null)lines.append(cause==null?"\n\n同时满足长时阻塞条件 "+stuck+" 项。登记超过一小时仍未调度 "+never+" 项。":
                "\n任务记录不可核对 · "+cause);
        return items;
    }
    static Map<String,Object> assemble(List<Object> metrics,List<Object> tasks,long now){
        // Ordered measurements produced by ChartFactsR24.health.
        Map<String,List<Object>> units=new LinkedHashMap<>();
        units.put("CPU / 墙钟时间",metrics.subList(0,2));
        units.put("任务数",tasks);
        units.put("代数 / 24 小时",Collections.singletonList(metrics.get(2)));
        units.put("回放耗时（毫秒）",Collections.singletonList(metrics.get(3)));
        units.put("长写等待次数 / 小时",Collections.singletonList(metrics.get(4)));
        units.put("错过冻结比例",Collections.singletonList(metrics.get(5)));
        List<Object> visible=units.values().iterator().next();String name="CPU / 墙钟时间";
        int missing=0;boolean found=false;
        for(Map.Entry<String,List<Object>> entry:units.entrySet())for(Object point:entry.getValue()){
            if(!(((Map<?,?>)point).get("value") instanceof Number)){missing++;continue;}
            if(!found){name=entry.getKey();visible=entry.getValue();found=true;}
        }
        // The first two P13 positions have a published identity. If neither
        // CPU measurement exists, retain their gaps and plot only one
        // available unit after them. No unlike values ever share an axis.
        if(!"CPU / 墙钟时间".equals(name)){
            List<Object> withGaps=new ArrayList<>(metrics.subList(0,2));withGaps.addAll(visible);visible=withGaps;
        }
        Map<String,Object> out=panel("","BAR","r27_thread_cpu, r26_service_total, r26_task, r27_generation, r27_write_wait, r27_opportunity",
                name+" · "+now,"不同单位分别展示。查看分项可查任务与写等待。缺少 "+missing+" 项，均保留缺证。",visible);
        out.put("unitsR24",units);
        if(missing>0)out.put("status",found?"PARTIAL":"READ_ERROR");
        return out;
    }
    @SuppressWarnings("unchecked")
    public static GenerationWindowR24.Page read(SQLiteDatabase db,String key,CancellationSignal stop){
        String version=OriginalResearchR24.version(db);
        long now=System.currentTimeMillis();
        StringBuilder lines=new StringBuilder("任务筛选仅影响任务图，其他指标为全库快照。时间戳为毫秒。");
        List<Object> tasks=tasks(db,now,key,stop,lines);
        stop.throwIfCanceled();
        Map<String,Object> packet=ChartFactsR24.health(db,now,tasks);
        Map<String,List<Object>> units=(Map<String,List<Object>>)packet.get("unitsR24");
        List<Panel> axes=new ArrayList<>();
        StringBuilder summary=new StringBuilder("采集时刻 "+now);
        for(Map.Entry<String,List<Object>> e:units.entrySet()){
            List<Point> group=new ArrayList<>();
            for(Object row:e.getValue()){
                Map<?,?> p=(Map<?,?>)row;
                Double v=ReportChartsR30.finite(p.get("value"));
                group.add(new Point((String)p.get("label"),v==null?Double.NaN:v,Double.NaN,Double.NaN,
                        ((Number)p.get("n")).longValue(),(String)p.get("details")));
                summary.append("\n").append(p.get("label")).append(" · ").append(v==null?p.get("details"):p.get("value"));
            }
            axes.add(new Panel("charts",e.getKey(),"BAR",String.valueOf(packet.get("source")),String.valueOf(now),
                    "独立单位","READY",group,null));
        }
        stop.throwIfCanceled();
        if(!version.equals(OriginalResearchR24.version(db)))throw new IllegalStateException("SOURCE_CHANGED");
        return new GenerationWindowR24.Page(version,summary+"\n\n"+lines,0,1,axes);
    }
}
