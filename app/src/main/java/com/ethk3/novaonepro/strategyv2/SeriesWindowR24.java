package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** The visible R02 series use the same cluster membership as the original estimates.
 * No component can borrow the first curve's sample count or fill a missing block. */
final class SeriesWindowR24 {
    private SeriesWindowR24(){}
    static void attach(Map<String,Object> frame,Map<String,Object> result){
        TreeMap<Long,List<Object>> values=new TreeMap<>();
        Map<Long,List<Object>> coverage=new HashMap<>();
        Map<Long,Long> ends=new HashMap<>();
        List<String> series=new ArrayList<>();
        List<?> cells=(List<?>)result.get("cells");
        int width=cells.size();
        if(width>12||width==0)throw new IllegalStateException("R02_SERIES_COUNT");
        for(Object item:cells){
            Map<?,?> cell=(Map<?,?>)item;
            String name="W"+cell.get("window")+":"+cell.get("target");
            if(series.contains(name))throw new IllegalStateException("R02_REPEATED_SERIES");
            int index=series.size();
            series.add(name);
            for(Object raw:(List<?>)cell.get("blocks")){
                Map<?,?> block=(Map<?,?>)raw;
                long start=((Number)block.get("fromOrdinal")).longValue();
                long end=((Number)block.get("throughOrdinal")).longValue();
                long count=((Number)block.get("presentIssues")).longValue();
                long span=end-start+1;
                Long seen=ends.put(start,end);
                if(span<1||span>64||count<0||count>span||seen!=null&&seen!=end)
                    throw new IllegalStateException("R02_BLOCK_SUPPORT");
                List<Object> amounts=coverage.computeIfAbsent(start,key->new ArrayList<>(Collections.nCopies(width,null)));
                if(amounts.set(index,count)!=null)throw new IllegalStateException("R02_REPEATED_BLOCK");
                List<Object> row=values.computeIfAbsent(start,key->new ArrayList<>(Collections.nCopies(width,null)));
                if(Boolean.TRUE.equals(block.get("included"))){
                    if(count!=64||block.get("meanGain")==null)throw new IllegalStateException("R02_INCOMPLETE_BLOCK");
                    row.set(index,block.get("meanGain"));
                }
            }
        }
        List<Object> rows=new ArrayList<>();
        for(Map.Entry<Long,List<Object>> e:values.entrySet()){
            long from=e.getKey(),to=ends.get(from);
            List<Object> v=e.getValue();
            boolean included=false;
            for(Object value:v)included|=value!=null;
            Map<String,Object> row=ResearchObservatoryR30R1.point("ordinal:"+from,v.get(0),included?64:-1,
                    "固定 64 期日历块，各序列的缺期与尾块按原始支持数单独列出。");
            row.put("stack",v);row.put("seriesCountsR24",coverage.get(from));
            row.put("blockStartR24",from);row.put("blockEndR24",to);
            rows.add(row);
        }
        frame.put("points",rows);frame.put("series",series);
        frame.put("xAxis","PREDECLARED_CALENDAR_BLOCK_START_ORDINAL");
    }
}
