package com.ethk3.novaonepro.strategyv2;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.json.JSONObject;

/** Interpret the original R26 registries. Counts describe registrations only. */
public final class RequirementRegistryR35 {
    private RequirementRegistryR35() {}
    public static final String TRACE="r26/requirements_trace.json", CARDS="r26/unified_128_cards.json";
    public static final int TRACE_BYTES=48176, CARDS_BYTES=225676;
    public static final String KEY="r26RegistrationR35";
    private static final String TRACE_HASH="b83a8c2003edb54287977c7b662f4e193c58dc5813d9051e7dbdf154e54e348a";
    private static final String CARD_HASH="9a13d4c94589ee2f2d88fc34f06fe3ed4136d0bf5e038f0d87e5587f8ad12055";
    // Recomputed independently from every original by the archive reader.
    private static final String SUMMARY_HASH="4eb83230442367aa3e58ce2088d6d84ddad8fc9ba7e4ee35fa678d68ae349d1b";

    private static void check(boolean good) {
        if(!good)throw new IllegalArgumentException("R26_REGISTRY_MISMATCH");
    }
    private static Map<?,?> record(Object value){
        check(value instanceof Map);
        return (Map<?,?>)value;
    }
    private static List<?> rows(Object value){
        check(value instanceof List);
        return (List<?>)value;
    }
    private static String text(Map<?,?> row,String key){
        Object value=row.get(key);
        check(value instanceof String&&!((String)value).trim().isEmpty());
        return (String)value;
    }
    private static void count(Map<String,Integer> counts,String category){
        counts.put(category,counts.getOrDefault(category,0)+1);
    }

    public static String measure(byte[] trace,byte[] cards) {
        check(trace.length==TRACE_BYTES&&cards.length==CARDS_BYTES);
        String source=StatsR27.sha256(trace),unified=StatsR27.sha256(cards);
        check(TRACE_HASH.equals(source)&&CARD_HASH.equals(unified));
        Map<?,?> registry=record(JsonR27.parse(new String(trace,StandardCharsets.UTF_8)));
        Set<String> issues=new TreeSet<>(),ids=new TreeSet<>();
        Map<String,Integer> status=new TreeMap<>(),cardStatus=new TreeMap<>(),origins=new TreeMap<>();
        for(Object original:rows(registry.get("P001_P124_original"))){
            Map<?,?> entry=record(original);
            int n=issues.size()+1;
            String id=text(entry,"id");
            check(id.equals((n<10?"P0":"P")+n)&&issues.add(id));
            text(entry,"source");text(entry,"evidence");text(entry,"title");
            count(status,text(entry,"implementation_status"));
        }
        for(Object card:rows(JsonR27.parse(new String(cards,StandardCharsets.UTF_8)))){
            Map<?,?> entry=record(card);
            String id=text(entry,"id"),origin=text(entry,"origin");
            check(ids.add(id));
            text(entry,"owner");text(entry,"batch");text(entry,"title");
            if(!"R26".equals(origin)){
                String original=text(entry,"original_id");
                check(id.equals("R24".equals(origin)?original:origin+":"+original));
            }
            count(cardStatus,text(entry,"status"));count(origins,origin);
        }
        Map<String,String> links=new TreeMap<>();
        for(Object row:rows(registry.get("P125_P156"))){
            Map<?,?> entry=record(row);
            String id=text(entry,"id"),card=text(entry,"card");
            check(id.equals("P"+(125+links.size()))&&ids.contains(card)&&card.startsWith("A:")
                    &&!links.containsValue(card)&&links.put(id,card)==null);
        }
        check(issues.size()==124&&ids.size()==128&&links.size()==32
                &&origins.equals(Map.of("R24",48,"A",32,"B",32,"R26",16)));
        origins.put("unified",ids.size());
        origins.put("afterR24",ids.size()-origins.get("R24"));
        Map<String,Object> out=new TreeMap<>();
        out.put("schema","R35_R26_REGISTRATION_1");
        out.put("scope","ORIGINALS_ONLY_NOT_REVERIFIED");
        out.put("traceSha256",source);out.put("cardsSha256",unified);
        out.put("cardIdsSha256",StatsR27.sha256(JsonR27.write(new java.util.ArrayList<>(ids))));
        out.put("linksSha256",StatsR27.sha256(JsonR27.write(links)));
        out.put("P001_P124",issues.size());out.put("P125_P156",links.size());
        out.put("byRequirementStatus",status);out.put("byCardStatus",cardStatus);
        out.put("newCards",origins);
        String canonical=JsonR27.write(out);
        check(SUMMARY_HASH.equals(StatsR27.sha256(canonical)));
        return canonical;
    }

    private static boolean matches(JSONObject assets,String key,String hash,int expectedBytes) {
        JSONObject item=assets.optJSONObject(key);
        if(item==null)return false;
        Object bytes=item.opt("bytes");
        return (bytes instanceof Integer||bytes instanceof Long)&&((Number)bytes).longValue()==expectedBytes
                &&hash.equals(item.opt("sha256"))&&("construction-r26-"+hash+".json").equals(item.opt("member"));
    }

    /** Use only the captured attachments. Never complete a prior report from the current install. */
    static JSONObject reopen(JSONObject source) throws org.json.JSONException {
        Object body=source.opt(KEY);
        JSONObject assets=source.optJSONObject("assets");
        if(!(body instanceof String)||((String)body).length()>8192||assets==null
                ||!matches(assets,TRACE,TRACE_HASH,TRACE_BYTES)||!matches(assets,CARDS,CARD_HASH,CARDS_BYTES)
                ||!SUMMARY_HASH.equals(StatsR27.sha256((String)body)))return null;
        return new JSONObject((String)body);
    }
}
