package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** The root and all continuation keys are written by the existing single chart publication. */
public final class ChartPagesR24 {
    private static final String INSERT="INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES(?,?,?,?)";
    private static final String VERSION="ORDERED_CHART_PAGES_R24_1";
    static final int MAX_PAGE_BYTES=96*1024,MAX_ITEMS=120,MAX_EDGE_PAGE=20;
    private ChartPagesR24(){}
    private static int bytes(String json){return json.getBytes(StandardCharsets.UTF_8).length;}
    private static List<?> list(Object input){
        if(!(input instanceof List))throw new IllegalArgumentException("PAGE_LIST");
        return (List<?>)input;
    }
    private static String key(int index){return "r24-page-"+index;}
    static List<Map<String,Object>> partition(Map<String,Object> frame){
        List<Map<String,Object>> result=new ArrayList<>();
        List<?> all=list(frame.get("points"));
        if("GRAPH".equals(frame.get("kind"))&&frame.get("edges") instanceof List&&!list(frame.get("edges")).isEmpty()){
            Map<Object,Object> nodes=new LinkedHashMap<>();
            for(Object raw:all)if(nodes.put(((Map<?,?>)raw).get("label"),raw)!=null)
                throw new IllegalArgumentException("AMBIGUOUS_NODE_KEY");
            List<?> edges=list(frame.get("edges"));
            Map<Object,Object> required=new LinkedHashMap<>();
            List<Object> selected=new ArrayList<>();int size=0;
            for(Object edge:edges){
                CooperativeContinuationR26.poll();
                Map<?,?> e=(Map<?,?>)edge;
                Object a=e.get("from"),b=e.get("to");
                if(!nodes.containsKey(a)||!nodes.containsKey(b))throw new IllegalArgumentException("DANGLING_EDGE");
                int extra=bytes(JsonR27.write(edge))+bytes(JsonR27.write(nodes.get(a)))+bytes(JsonR27.write(nodes.get(b)))+3;
                if(extra>MAX_PAGE_BYTES)throw new IllegalArgumentException("OVERSIZE_EDGE");
                if(selected.size()>=MAX_EDGE_PAGE||size+extra>MAX_PAGE_BYTES){
                    append(result,required.values(),selected);
                    required.clear();selected.clear();size=0;
                }
                required.put(a,nodes.get(a));required.put(b,nodes.get(b));selected.add(edge);size+=extra;
            }
            append(result,required.values(),selected);
            return result;
        }
        List<Object> current=new ArrayList<>();int size=0;
        for(Object raw:all){
            int extra=bytes(JsonR27.write(raw))+1;
            if(extra>MAX_PAGE_BYTES)throw new IllegalArgumentException("OVERSIZE_POINT");
            if(current.size()>=MAX_ITEMS||size+extra>MAX_PAGE_BYTES){
                append(result,current,null);current.clear();size=0;
            }
            current.add(raw);size+=extra;
        }
        append(result,current,null);
        return result;
    }
    private static void append(List<Map<String,Object>> into,Collection<?> points,List<?> edges){
        Map<String,Object> page=new LinkedHashMap<>();page.put("points",new ArrayList<>(points));
        if(edges!=null)page.put("edges",new ArrayList<>(edges));
        page.put("index",into.size());into.add(page);
    }
    public static void add(ResearchWriteQueueR27.Batch batch,String id,Map<String,Object> source,String issue,long at){
        List<Map<String,Object>> pages=partition(source);
        List<String> hashes=new ArrayList<>();
        for(Map<String,Object> page:pages){
            page.put("owner",id);hashes.add(StatsR27.sha256(JsonR27.write(page)));
        }
        Map<String,Object> root=new LinkedHashMap<>(source);
        root.put("objectId",id);root.put("paging",VERSION);
        root.put("pointCount",list(source.get("points")).size());
        root.put("edgeCount",source.get("edges") instanceof List?list(source.get("edges")).size():0);
        root.put("pageCount",pages.size());root.put("pageHashes",hashes);
        root.put("pageSetSha256",StatsR27.sha256(JsonR27.write(hashes)));
        if(!root.containsKey("originalRowsSha256"))root.put("projectedRowsSha256",root.get("pageSetSha256"));
        root.put("points",pages.get(0).get("points"));
        if(source.containsKey("edges"))root.put("edges",pages.get(0).getOrDefault("edges",Collections.emptyList()));
        ChartCacheR27.sealR31(root,issue,at);
        String json=JsonR27.write(root);
        if(bytes(json)>512*1024)throw new IllegalArgumentException("PAGE_MANIFEST_TOO_LARGE");
        if("p05_lineage".equals(id)||"p06_idea_survival".equals(id)||"p10_train_holdout_loss".equals(id)||pages.size()>1)
            batch.add("DELETE FROM r27_chart_cache WHERE panel_id=? AND key GLOB 'r24-page-[0-9]*'",id);
        for(int i=1;i<pages.size();i++)batch.add(INSERT,id,key(i),JsonR27.write(pages.get(i)),at);
        batch.add(INSERT,id,"panel",json,at);
    }
    private static int size(Map<String,Object> root,String key){
        Object raw=root.get(key);
        if(!(raw instanceof Number)||((Number)raw).intValue()<0||((Number)raw).doubleValue()!=((Number)raw).intValue())
            throw new IllegalArgumentException("PAGE_COUNT");
        return ((Number)raw).intValue();
    }
    public static Map<String,Object> select(SQLiteDatabase db,String id,Map<String,Object> root,int page,
            String expected,CancellationSignal stop,Map<String,Object> evidence){
        String anchor=String.valueOf(root.get("payloadSha256"));
        if(expected!=null&&!expected.equals(anchor))throw new IllegalStateException("PAGE_SOURCE_CHANGED");
        if(stop!=null)stop.throwIfCanceled();
        if(!root.containsKey("paging"))return legacy(root,page,evidence);
        if(!VERSION.equals(root.get("paging"))||!id.equals(root.get("objectId")))throw new IllegalStateException("PAGE_OWNER");
        int count=size(root,"pageCount");
        List<?> hashes=list(root.get("pageHashes"));
        if(hashes.size()!=count||page<0||page>=count||
                !StatsR27.sha256(JsonR27.write(hashes)).equals(root.get("pageSetSha256")))
            throw new IllegalStateException("PAGE_MANIFEST");
        Map<String,Object> first=new LinkedHashMap<>();
        first.put("points",list(root.get("points")));first.put("index",0);first.put("owner",id);
        if(size(root,"edgeCount")>0)first.put("edges",list(root.get("edges")));
        if(!StatsR27.sha256(JsonR27.write(first)).equals(hashes.get(0)))throw new IllegalStateException("PAGE_ZERO");
        Map<?,?> selected=first;
        int seen=1;
        if(count>1)try(Cursor c=db.rawQuery("SELECT key,CASE WHEN length(CAST(payload_json AS BLOB))<=524288 THEN payload_json END,"+
                "updated_at FROM r27_chart_cache WHERE panel_id=? AND key GLOB 'r24-page-[0-9]*' ORDER BY length(key),key",
                new String[]{id},stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                if(seen>=count||!key(seen).equals(c.getString(0))||c.isNull(1)||
                        ((Number)root.get("capturedAt")).longValue()!=c.getLong(2))
                    throw new IllegalStateException("PAGE_MISSING_OR_REPLACED");
                String raw=c.getString(1);
                if(!StatsR27.sha256(raw).equals(hashes.get(seen)))throw new IllegalStateException("PAGE_HASH");
                if(seen==page)selected=(Map<?,?>)JsonR27.parse(raw);
                seen++;
            }
        }
        if(seen!=count||!id.equals(selected.get("owner"))||((Number)selected.get("index")).intValue()!=page)
            throw new IllegalStateException("PAGE_MISSING");
        evidence.put("pageCount",count);evidence.put("pageIndex",page);
        evidence.put("pageSetSha256",root.get("pageSetSha256"));evidence.put("pageSha256",hashes.get(page));
        Map<String,Object> frame=new LinkedHashMap<>(root);
        frame.put("points",selected.get("points"));
        if(size(root,"edgeCount")>0)frame.put("edges",selected.get("edges"));
        if(count>1)frame.put("window",root.get("window")+" · 第 "+(page+1)+" / "+count+" 页 · "+
                (size(root,"edgeCount")>0?size(root,"edgeCount")+" 条关系":size(root,"pointCount")+" 项"));
        return frame;
    }

    private static Map<String,Object> legacy(Map<String,Object> root,int page,Map<String,Object> evidence){
        List<?> all=list(root.get("points"));
        if(all.size()<=MAX_ITEMS && !"GRAPH".equals(root.get("kind"))){
            if(page!=0)throw new IllegalArgumentException("PAGE_NUMBER");
            return root;
        }
        Map<String,Object> copy=new LinkedHashMap<>(root);
        if("GRAPH".equals(root.get("kind"))){
            // Prefix-only keys cannot be promoted to verified identities.
            copy.put("note",root.get("note")+" 旧版谱系键可能只有前缀，完整身份未核实。");
        }
        List<Map<String,Object>> pages=partition(copy);
        Map<String,Object> chunk=pages.get(page);
        copy.put("points",chunk.get("points"));
        if(chunk.containsKey("edges"))copy.put("edges",chunk.get("edges"));
        copy.put("window",root.get("window")+" · 保留 "+all.size()+" 项，第 "+(page+1)+" / "+pages.size()+" 页");
        evidence.put("pageCount",pages.size());evidence.put("pageIndex",page);
        evidence.put("pointCount",all.size());
        if(!all.isEmpty()){
            String last=String.valueOf(((Map<?,?>)all.get(all.size()-1)).get("label"));
            copy.put("note",copy.get("note")+" 原缓存最后实际端点 "+last+"。未外推至当前期。");
        }
        return copy;
    }
}
