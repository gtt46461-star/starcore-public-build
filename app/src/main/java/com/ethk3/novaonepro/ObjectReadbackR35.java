package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.*;
import java.io.IOException;
import java.util.*;
import org.json.JSONObject;

/** The 96 catalog checks and the 63 original object reads are different
 * populations. Derive per-object outcomes from this job's captured document.
 * No DB access, training or replacement of a failed source during publication. */
final class ObjectReadbackR35 {
    static final String KEY="objectReadbackR35";
    private static final String[] GROUP={"legacyCharts","researchCharts","logicalTables"};
    private static final String[] TITLE={"旧视图","研究图","逻辑表"};
    private static final String[] STATE={"READ_ERROR","WRONG_SOURCE","STALE","UNAVAILABLE","EMPTY",
            "WAITING","PARTIAL","READ_OK","STATUS_ONLY","UNVERIFIED"};
    private static final String[] LABEL={"读取失败","来源不符","历史版本","来源缺失","无记录",
            "等待输入","部分数据","已核实数据","状态说明","待核实"};
    private static final List<String> STATES=Arrays.asList(STATE);
    private ObjectReadbackR35(){}
    private static void need(boolean ok,String id)throws IOException{
        if(!ok)throw new IOException("REPORT_R35_OBJECT_CONFLICT_"+id);
    }
    private static Map<?,?> map(Object v){return v instanceof Map?(Map<?,?>)v:Collections.emptyMap();}
    private static List<?> list(Object v){return v instanceof List?(List<?>)v:Collections.emptyList();}
    private static long number(Object v){return v instanceof Integer||v instanceof Long?
            ((Number)v).longValue():-1L;}
    private static List<String> ids(int group){
        if(group==0)return ChartRegistryR31.visibleLegacyIds();
        if(group==2)return new ArrayList<>(ResearchTableAdaptersR30R1.ids());
        List<String> views=new ArrayList<>();
        for(ChartRegistryR31.Entry entry:ChartRegistryR31.all())
            if(entry.group==ChartRegistryR31.Group.RESEARCH)views.add(entry.id);
        return views;
    }
    private static Map<String,Map<?,?>> unique(Object rows,int group)throws IOException{
        var out=new LinkedHashMap<String,Map<?,?>>();
        for(Object x:list(rows)){
            var row=map(x);String id=String.valueOf(row.get("id"));
            need(out.put(id,row)==null,id);
        }
        need(out.keySet().equals(new HashSet<>(ids(group))),GROUP[group]);
        return out;
    }
    private static String table(String id,Map<?,?> obj,Map<?,?> page)throws IOException{
        need(obj.entrySet().containsAll(page.entrySet())&&Boolean.TRUE.equals(page.get("readOnly")),id);
        Map<String,Object> body=new TreeMap<>();
        for(var e:page.entrySet())body.put((String)e.getKey(),e.getValue());
        Object digest=body.remove("receiptSha256");
        need(StatsR27.sha256(JsonR27.write(body)).equals(digest),id+"_RECEIPT");
        int rows=list(page.get("rows")).size();
        need(page.get("rows") instanceof List&&rows==number(page.get("shown"))
                &&rows==number(page.get("pageRows"))&&rows==number(page.get("returnedRows")),id+"_ROWS");
        String status=String.valueOf(page.get("status"));
        if(status.equals("READ_ERROR"))return status;
        long total=number(page.get("totalMatchingRows")),retained=number(page.get("totalRetained"));
        long offset=number(page.get("offset")),current=number(page.get("currentSourceRows"));
        need(Boolean.TRUE.equals(page.get("totalKnown"))&&total>=0&&retained>=total&&current<=retained&&offset>=0,id+"_TOTAL");
        if(status.equals("EMPTY_NO_ROWS")){
            need(rows==0&&offset>=total,id+"_FALSE_EMPTY");
            return "EMPTY";
        }
        need(status.equals("READ_OK")&&rows>0&&offset<=total-rows,id+"_PAGE");
        return Boolean.TRUE.equals(page.get("hasMore"))?"PARTIAL":"READ_OK";
    }
    private static String chart(String id,String commit,Map<?,?> obj,List<String> used,List<String> visible)throws IOException{
        var obs=map(obj.get("chartObservationR24"));
        if(obs.isEmpty()){
            need(obj.get("produced")==null&&obj.get("shown")==null,id);
            return "UNAVAILABLE";
        }
        need(id.equals(obj.get("objectId"))&&id.equals(obs.get("id"))&&commit.equals(obs.get("observedBy"))
                &&Objects.equals(obs.get("shown"),obj.get("shown")),id);
        boolean data=Boolean.TRUE.equals(obj.get("produced"));
        boolean verified=Boolean.TRUE.equals(obs.get("verifiedSource"));
        if(data)need(verified&&Boolean.TRUE.equals(obs.get("produced"))&&Boolean.FALSE.equals(obs.get("historical"))
                &&Boolean.TRUE.equals(obs.get("canDraw"))&&(number(obs.get("finiteSamples"))>0||number(obs.get("drawableNodes"))>0),id+"_VALUES");
        var raw=obs.containsKey("readBindingR35")?map(obs.get("readBindingR35")):obs;
        if(obs.get("originalSha256R35")!=null)
            need(verified&&obs.get("originalSha256R35").equals(ChartVisitsR24.original(id,raw)),id+"_WINDOW");
        if(Boolean.TRUE.equals(obs.get("shown"))){
            var visit=map(obs.get("lastMatchingVisit"));
            long marks=number(visit.get("visibleMarks"));
            need(verified&&Boolean.TRUE.equals(obs.get("canDraw"))
                    &&number(visit.get("versionCode"))==BuildConfig.VERSION_CODE&&number(visit.get("observedAt"))>0
                    &&number(visit.get("drawnMarks"))<=Integer.MAX_VALUE
                    &&id.equals(visit.get("view"))&&commit.equals(visit.get("sourceCommit"))
                    &&Objects.equals(visit.get("displaySha256"),obs.get("displaySha256"))
                    &&Objects.equals(visit.get("originalSha256R35"),obs.get("originalSha256R35"))
                    &&Objects.equals(visit.get("originalSha256R35"),ChartVisitsR24.original(id,raw))
                    &&marks>0&&marks<=number(visit.get("drawnMarks"))&&"".equals(visit.get("failure")),id+"_VISIT");
            visible.add(id);
        }
        if("DISPLAYED_RUN_ONLY".equals(obj.get("consumptionScope"))&&Boolean.TRUE.equals(obj.get("consumed"))){
            var proof=map(obj.get("frameConsumptionR35"));var binding=map(obs.get("readBindingR35"));
            need(data&&Boolean.TRUE.equals(proof.get("consumed"))&&id.equals(binding.get("view"))
                    &&commit.equals(binding.get("source_commit"))&&"SELECT".equals(binding.get("role"))
                    &&binding.get("run_id") instanceof String&&binding.get("run_id").equals(proof.get("run"))
                    &&binding.get("run_id").equals(obs.get("validatedRun"))
                    &&StatsR27.sha256(JsonR27.write(Arrays.asList(id,binding,obs.get("displaySha256")))).equals(proof.get("binding")),id+"_CONSUMER");
            used.add(id);
        }
        String s=String.valueOf(obs.get("status"));
        if(s.startsWith("READ_ERROR_SNAPSHOT_")||s.equals("READ_ERROR_FRAME_ID"))return "WRONG_SOURCE";
        if(s.contains("ERROR")||s.startsWith("READ_")&&!s.equals("READ_OK")||s.equals("SOURCE_LOCKED"))return "READ_ERROR";
        if(s.contains("MISSING")||s.equals("SOURCE_NOT_PRESENT")||s.equals("SOURCE_UNAVAILABLE")||s.equals("PERMISSION_DENIED"))
            return "UNAVAILABLE";
        if(Boolean.TRUE.equals(obs.get("historical"))||s.startsWith("STALE"))return "STALE";
        if(data)return s.startsWith("PARTIAL")?"PARTIAL":"READ_OK";
        if(s.startsWith("WAITING")||s.startsWith("INSUFFICIENT")||s.startsWith("EMPTY_NEEDS")||s.startsWith("EMPTY_WAITING"))return "WAITING";
        if(s.startsWith("EMPTY"))return "EMPTY";
        if(obs.get("sourceMismatchR35")!=null&&!"UNVERIFIED_ORIGINAL".equals(obs.get("sourceMismatchR35")))return "WRONG_SOURCE";
        return id.equals("status")&&verified?"STATUS_ONLY":"UNVERIFIED";
    }
    static Map<String,Object> capture(Map<?,?> document,String commit,String snapshot,String report)throws IOException{
        var objects=map(document.get("objectIndex"));var mark=map(document.get("snapshotWatermark"));
        need(commit.equals(mark.get("sourceCommit"))&&commit.equals(objects.get("sourceCommit"))
                &&mark.get("factsReadAt")!=null&&mark.get("factsReadAt").equals(objects.get("sourceSnapshot")),"WATERMARK");
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("commit",commit);out.put("snapshot",snapshot);out.put("report",report);
        var pages=unique(document.get("researchTables"),2);
        List<String> used=new ArrayList<>(),visible=new ArrayList<>();
        for(int group=0;group<GROUP.length;group++){
            var source=unique(map(objects.get(GROUP[group])).get("objects"),group);
            Map<String,String> states=new TreeMap<>();
            for(String id:ids(group)){
                var obj=source.get(id);
                states.put(id,group==2?table(id,obj,pages.get(id)):chart(id,commit,obj,used,visible));
            }
            out.put(GROUP[group],states);
        }
        Collections.sort(visible);Collections.sort(used);
        out.put("seen",visible);out.put("consumed",used);
        out.put("sha256",StatsR27.sha256(JsonR27.write(out)));
        return out;
    }
    static String render(JSONObject value,String commit,String snapshot,String report)throws Exception{
        var data=map(JsonR27.parse(value.toString()));
        Object receipt=data.remove("sha256");
        need(commit.equals(data.get("commit"))&&report.equals(data.get("report"))&&snapshot.equals(data.get("snapshot"))
                &&StatsR27.sha256(JsonR27.write(data)).equals(receipt),"DELIVERY");
        StringBuilder text=new StringBuilder("\n\n本次导出的原件读取情况（与 96 项检测分开核对）");
        for(int group=0;group<GROUP.length;group++){
            Map<?,?> rows=map(data.get(GROUP[group]));
            List<String> ordered=ids(group);
            need(rows.keySet().equals(new HashSet<>(ordered)),GROUP[group]);
            int[] counts=new int[STATE.length];String first=null;
            for(String id:ordered){
                int code=STATES.indexOf(rows.get(id));need(code>=0,id);
                counts[code]++;
                if(first==null&&code<4)first=id+" "+LABEL[code];
            }
            text.append('\n').append(TITLE[group]).append(' ').append(ordered.size()).append(" 项");
            for(int i=0;i<counts.length;i++)if(counts[i]>0)text.append(" · ").append(LABEL[i]).append(' ').append(counts[i]);
            if(first!=null)text.append("\n  首项异常  ").append(first);
        }
        text.append("\n同版同画面可见记录 ").append(list(data.get("seen")).size())
                .append(" 项，当前研究批次有执行回执 ").append(list(data.get("consumed")).size())
                .append(" 项。训练或预算执行不代表未来净增益。");
        return text.toString();
    }
}
