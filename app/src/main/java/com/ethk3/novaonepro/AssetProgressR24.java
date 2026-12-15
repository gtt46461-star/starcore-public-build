package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.util.*;

/** A29. Count distinct units, distinct executable identities and original
 * receipts separately. A set difference is only meaningful on identities.
 * Every stage is rebuilt from its own source, never by subtracting totals. */
public final class AssetProgressR24 {
    public static final String KEY="assetProgressR24",FORMAT="R24_POPULATIONS_1";
    public enum Stage {
        structure("独立结构","去除数值参数后的结构"),
        behavior("有效行为","同一探测区间和位置的非空动作序列"),
        trained("已训练","实际拟合或更新的程序"),
        used("已使用","实际预测过的程序，含开发验证"),
        independent("独立未来","有完整预登记配对记录的实验"),
        certified("曾持证","可回读原签发记录的资产"),
        frozen("正式冻结","正式授权并写入的资产"),
        settled("正式已结","已核对正式结算的资产");
        public final String label,unit;
        Stage(String label,String unit){this.label=label;this.unit=unit;}
    }
    public static final class Row {
        public final String id,actor,identity,scope,evidence;
        public Row(String id,String actor,String identity,String scope,String evidence){
            this.id=name(id);this.actor=name(actor);this.identity=name(identity);this.scope=name(scope);
            if(!Batch2ContractCoreR926.isSha256(evidence))throw new IllegalArgumentException("R24_PROGRESS_EVIDENCE");
            this.evidence=evidence;
        }
        public List<String> wire(){return Arrays.asList(id,actor,identity,scope,evidence);}
    }
    private static String name(String value){
        if(value==null||value.isEmpty()||value.length()>1024||value.indexOf('\n')>=0||value.indexOf('\t')>=0
                ||value.indexOf('\r')>=0||value.indexOf('\0')>=0)throw new IllegalArgumentException("R24_PROGRESS_NAME");
        return value;
    }
    public static final class Population {
        public final Stage stage;
        final SortedMap<String,Row> entries=new TreeMap<>();
        final SortedSet<String> distinct=new TreeSet<>(),actors=new TreeSet<>();
        final SortedMap<String,String> blocked=new TreeMap<>();
        Population(Stage stage){this.stage=stage;}
        public int count(){return distinct.size();}
        public int actors(){return actors.size();}
        public int records(){return entries.size();}
        public Collection<Row> rows(){return Collections.unmodifiableCollection(entries.values());}
        public Map<String,String> blocked(){return Collections.unmodifiableMap(blocked);}
        public String digest(){
            // Fixed, independently reproducible UTF-8 wire. Free text is
            // excluded. Every cell is checked for separators before hashing.
            StringBuilder b=new StringBuilder(FORMAT).append('\t').append(stage.name()).append('\n');
            for(Row r:entries.values())b.append(String.join("\t",r.wire())).append('\n');
            for(var pair:blocked.entrySet())b.append("!\t").append(pair.getKey()).append('\t').append(pair.getValue()).append('\n');
            return HashingSU1.text(b.toString());
        }
        Map<String,Object> report(Population previous){
            var r=new LinkedHashMap<String,Object>();var all=new ArrayList<List<String>>();
            for(Row row:entries.values())all.add(row.wire());
            r.put("populationDigest",digest());r.put("unit",stage.unit);r.put("distinct",count());r.put("actors",actors());
            r.put("receipts",all);r.put("blocked",new TreeMap<>(blocked));
            if(previous!=null){
                r.put("previousStage",previous.stage.name());
                r.put("onlyPrevious",difference(previous.actors,actors));
                r.put("onlyHere",difference(actors,previous.actors));
            }
            return r;
        }
    }
    private final EnumMap<Stage,Population> stages=new EnumMap<>(Stage.class);
    private final Map<String,String> reasons=new TreeMap<>();
    public final Map<String,String> outstanding=Collections.unmodifiableMap(reasons);
    public AssetProgressR24(){for(Stage stage:Stage.values())stages.put(stage,new Population(stage));}
    public Population stage(Stage s){return stages.get(s);}
    public void missing(String source,String reason){reasons.put(name(source),name(reason));}
    public void add(Stage stage,String id,String actor,String unit,String role,String original){
        Row r=new Row(id,actor,unit,role,original);
        Population p=stage(stage);
        if(p.entries.containsKey(id))throw new IllegalArgumentException("R24_PROGRESS_DUPLICATE_"+stage);
        p.entries.put(id,r);p.distinct.add(unit);p.actors.add(actor);
    }
    public void block(Stage stage,String id,String why){
        var p=stage(stage);
        id=name(id);why=name(why);
        if(p.blocked.containsKey(id)&&!p.blocked.get(id).equals(why))throw new IllegalArgumentException("R24_PROGRESS_CONFLICT");
        p.blocked.put(id,why);
    }
    private static List<String> difference(Set<String> left,Set<String> right){
        var list=new ArrayList<String>();
        for(String x:left)if(!right.contains(x))list.add(x);
        return list;
    }
    public List<String> only(Stage left,Stage right){return difference(stage(left).actors,stage(right).actors);}
    public Map<String,Object> report(){
        var out=new LinkedHashMap<String,Object>();out.put("format",FORMAT);
        out.put("canGrant",false);out.put("scope","RETAINED_OWNER_ORIGINALS");
        out.put("forecastScope","R27_FORMULAS_AND_R958_FITS");
        out.put("independentScope","R27_COMPLETE_PAIRED_THROUGH_READ_FRONTIER");
        out.put("issuerScope","FOUR_ROUTES_HISTORICAL_ISSUANCE_NOT_CURRENT_AUTHORITY");
        out.put("tradeScope","ALL_VERIFIED_IN_AUTHORIZED_DEPLOYMENT");
        out.put("outstanding",new TreeMap<>(reasons));
        out.put("columns",Arrays.asList("id","actor","unit","role","evidenceSha256"));
        var byName=new LinkedHashMap<String,Object>();
        Population previous=null;
        for(var p:stages.values()){
            byName.put(p.stage.name(),p.report(previous));
            previous=p;
        }
        out.put("funnelStages",byName);
        return out;
    }
}
