package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** A detached, bounded projection. The cache is never a source of authority. */
public final class StabilityPanelR24 {
    private StabilityPanelR24(){}
    static final String CELL="snapshot:competition";
    static void capture(Map<String,Object> data,Object json){
        if(!(json instanceof String)||((String)json).length()>24576)return;
        try{
            Object parsed=JsonR27.parse((String)json);
            if(!(parsed instanceof Map))return;
            Map<?,?> m=(Map<?,?>)parsed;
            Object value=m.get(StablePoolR24.KEY);
            if(!(value instanceof Map))return;
            Map<?,?> record=(Map<?,?>)value;
            if(!valid(record)||!Objects.equals(record.get("size"),m.get("qualified"))
                    ||!Objects.equals(record.get("selected")==null?
                        "PRODUCTION_FALLBACK|NO_VALID_CERTIFICATE":record.get("selected"),m.get("choice")))return;
            data.put(StablePoolR24.KEY,record);
        }catch(IllegalArgumentException|ClassCastException|IndexOutOfBoundsException malformed){
            // Missing, old or bad projections never imply zero qualifying experiments.
        }
    }
    private static boolean valid(Map<?,?> r){
        if(!StablePoolR24.VERSION.equals(r.get("version"))
                ||!"INDEPENDENT_QUALIFICATION_NOT_BOOKINGS".equals(r.get("scope"))
                ||!(r.get("size") instanceof Number)||!(r.get("through") instanceof Number))return false;
        var copy=new LinkedHashMap<>(r);
        Object hash=copy.remove("sha256");
        if(!StatsR27.sha256(JsonR27.write(copy)).equals(hash))return false;
        Object id=r.get("selected");
        if(id==null)return ((Number)r.get("size")).longValue()==0&&"NO_ACTIVE".equals(r.get("result"));
        if(!(id instanceof String)||!ResearchDutyR24.hex((String)id)||!(r.get("selectedSummary") instanceof Map))return false;
        Map<?,?> summary=(Map<?,?>)r.get("selectedSummary");
        return summary.get("executable") instanceof String&&ResearchDutyR24.hex((String)summary.get("executable"))
                &&id.equals(summary.get("experiment"))&&Objects.equals(r.get("through"),summary.get("through"))
                &&summary.get("windows") instanceof Map&&((Number)r.get("size")).longValue()>0;
    }
    public static String explain(Map<?,?> frame){
        Object raw=frame.get(StablePoolR24.KEY);
        if(!(raw instanceof Map))return "";
        Map<?,?> r=(Map<?,?>)raw;
        if(!valid(r))return "";
        String note="\n上次资格比较截至序号 "+r.get("through")+"，合格 "+r.get("size")+" 个实验";
        if(r.get("selected")==null)return note+"，未选中。";
        String why;
        switch(String.valueOf(r.get("result"))){
            case "STABLE_GAIN":why="同段收益改善，近期风险未增";break;
            case "RETAINED":why="替换证据不足，保留在役公式";break;
            case "V1_REFERENCE":why="无在役合格公式，采用原资格排序";break;
            default:return "";
        }
        Map<?,?> summary=(Map<?,?>)r.get("selectedSummary");
        StringBuilder b=new StringBuilder(note).append("。").append(why)
                .append("。\n公式 ").append(String.valueOf(summary.get("executable")),0,12)
                .append("，独立验证期记录，与正式账本分开。");
        var windows=(Map<?,?>)summary.get("windows");
        long last=0;
        for(String k:Arrays.asList("24","72","240","720")){
            Object win=windows.get(k);
            if(!(win instanceof Map))return "";
            var w=(Map<?,?>)win;
            for(String f:Arrays.asList("periods","hits","acts","futureNet","futureDrawdown","longest"))
                if(!(w.get(f) instanceof Number))return "";
            long periods=((Number)w.get("periods")).longValue();
            if(periods==last)continue;
            last=periods;
            Object rate=w.get("rate");
            b.append("\n近 ").append(periods).append(" 期　命中 ").append(w.get("hits")).append('/').append(w.get("acts"))
                    .append(rate instanceof Number?String.format(Locale.ROOT," (%.1f%%)",100*((Number)rate).doubleValue()):" (未出号)")
                    .append(String.format(Locale.ROOT,"　净值 %+.1f　回撤 %.1f　最长连失 %d",
                            ((Number)w.get("futureNet")).doubleValue(),((Number)w.get("futureDrawdown")).doubleValue(),
                            ((Number)w.get("longest")).longValue()));
        }
        return b.toString();
    }
}
