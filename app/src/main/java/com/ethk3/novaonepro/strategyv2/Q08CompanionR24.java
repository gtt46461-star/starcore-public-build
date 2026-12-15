package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchCapabilityExperimentR31.Arm.SIGNAL;

/** Synthetic-only companion experiments. Keep the primary 6 x 20 denominator
 * and the original independent power suite intact. No authority is derived here. */
final class Q08CompanionR24 {
    static final String PANEL="r24-factory-companion",KEY="q08CompanionOriginalsR24";
    static final String VERSION="R24_Q08_REGISTERED_COMPANIONS_1";
    static final int CELL=4096,COUNT=60,MAX=262144;
    private static final int[] TIERS={34,37,40};
    private Q08CompanionR24(){}

    private static void check(boolean ok,String code){
        if(!ok)throw new IllegalArgumentException("Q08_COMPANION_"+code);
    }
    static Map<?,?> map(Object x){return x instanceof Map?(Map<?,?>)x:Collections.emptyMap();}
    static String hash(Object x){return StatsR27.sha256(JsonR27.write(x));}
    static long number(Object x){return x instanceof Long||x instanceof Integer?((Number)x).longValue():-1;}
    static String tierKey(String base,int tier){return base+":TIER:"+tier;}
    static String key(String base,int tier,long seed){return tierKey(base,tier)+":SIGNAL:"+seed;}

    /** One compact, hash-bound projection alongside each immutable original.
     * The archive manifest and the two seed owners are separate records. */
    static String cell(EvidenceContractStoreR31.Registration r,int tier,Map<String,Object> artifact,String encoded){
        long seed=number(artifact.get("seed"));
        check(tier!=0&&"SIGNAL".equals(artifact.get("arm"))&&FactoryDesignR24.same(artifact,tier,SIGNAL,seed)
                &&r.source.equals(artifact.get("sourceCommit"))&&FactoryCapabilityExperimentR31.protocolHash(tier).equals(artifact.get("protocolHash"))
                &&Boolean.FALSE.equals(artifact.get("realPermission"))&&Boolean.FALSE.equals(artifact.get("naturalQualityEligible"))
                &&FactoryDesignR24.digest(artifact.get("candidateLedgerSha256")),"IDENTITY");
        check(artifact.get("candidateLedger") instanceof Map&&
                hash(artifact.get("candidateLedger")).equals(artifact.get("candidateLedgerSha256")),"LEDGER");
        var row=FactoryDesignR24.compact(Collections.singletonList(artifact)).get(0);
        row.put("version",VERSION);row.put("binding",r.binding);row.put("realPermission",false);
        row.put("artifactCellSha256",StatsR27.sha256(encoded));row.put("artifactLength",encoded.getBytes(StandardCharsets.UTF_8).length);
        if(artifact.containsKey("fault"))row.put("faultSha256",hash(artifact.get("fault")));
        row.put("recordSha256",EvidenceContractStoreR31.recordHash(row));
        String text=JsonR27.write(row);
        check(text.getBytes(StandardCharsets.UTF_8).length<=CELL,"PROJECTION_CAPACITY");
        return text;
    }
    static void stage(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,EvidenceContractStoreR31.Registration r,
                      int tier,Map<String,Object> row,String encoded,long now){
        String id=key(r.factoryKey(),tier,number(row.get("seed")));
        String value=cell(r,tier,row,encoded);
        check(EvidenceContractStoreR31.read(db,PANEL,id)==null,"DUPLICATE");
        EvidenceContractStoreR31.sameBefore(db,b,PANEL,id,null);
        b.add("INSERT INTO r27_chart_cache VALUES(?,?,?,?)",PANEL,id,value,now);
    }

    /** Preserve the dedicated reader's three SQL calls. Each arm has its
     * own key range, row+1 cap and byte limit. No per-trial SQL callbacks. */
    static final class Scan {
        final SortedMap<String,String> headers=new TreeMap<>(),cells=new TreeMap<>(),units=new TreeMap<>();
        final Map<?,?> registry;
        final String prefix;
        final boolean pinned;
        final long started=System.currentTimeMillis();
        int bytes;
        String failure;
        Scan(Map<?,?> registry,boolean pinned){
            this.registry=registry;this.pinned=pinned;prefix=base(registry)+":TIER:";
        }
        String query(String primary){
            return "SELECT key,payload,0,NULL FROM ("+primary+") "+
                    "UNION ALL SELECT key,payload,1,NULL FROM ("+
                    "SELECT key,CASE WHEN length(CAST(payload_json AS BLOB))<=16384 THEN payload_json END AS payload "+
                    "FROM r27_chart_cache WHERE panel_id=? AND key>=? AND key<? ORDER BY key LIMIT 4) "+
                    "UNION ALL SELECT key,payload,2,n FROM (SELECT x.key AS key,"+
                    "CASE WHEN length(CAST(x.payload_json AS BLOB))<="+CELL+" THEN x.payload_json END AS payload,"+
                    "length(CAST(y.payload_json AS BLOB)) AS n FROM r27_chart_cache x LEFT JOIN r27_chart_cache y "+
                    "ON y.panel_id='r31-factory-trial' AND y.key=x.key WHERE x.panel_id=? AND x.key>=? AND x.key<? "+
                    "ORDER BY x.key LIMIT 61) UNION ALL SELECT key,payload,3,NULL FROM ("+
                    "SELECT key,payload FROM (SELECT key,CASE WHEN length(CAST(payload_json AS BLOB))<=512 "+
                    "THEN payload_json END AS payload FROM r27_chart_cache WHERE panel_id=? AND key>=? AND key<? "+
                    "ORDER BY key LIMIT 541) WHERE instr(payload,?)>0 LIMIT 181)";
        }
        String[] args(String... primary){
            List<String> out=new ArrayList<>(Arrays.asList(primary));
            String upper=base(registry)+":TIER;";
            for(String panel:new String[]{FactorySpectrumR24.PANEL,PANEL})Collections.addAll(out,panel,prefix,upper);
            String group=registry.get("sourceCommit")+":"+FactoryDesignR24.VERSION;
            Collections.addAll(out,FactorySpectrumR24.CELLS,group+":",group+";",prefix);
            return out.toArray(new String[0]);
        }
        boolean consume(Cursor c){
            int kind=(int)c.getLong(2);
            if(kind==0)return false;
            if(failure!=null)return true;
            try{
                String id=c.getString(0),text=c.getString(1);
                check(text!=null,"CELL_BOUNDS");
                int length=text.getBytes(StandardCharsets.UTF_8).length;
                if(kind==1){
                    check(id.startsWith(prefix)&&headers.size()<3&&headers.put(id.substring(prefix.length()),text)==null,"HEADERS");
                }else if(kind==2){
                    check(cells.size()<COUNT&&cells.put(id,text)==null,"DUPLICATE");
                    var cell=EvidenceContractStoreR31.map(text);
                    check(!c.isNull(3)&&number(cell.get("artifactLength"))==c.getLong(3)&&c.getLong(3)>0,"ARCHIVE");
                }else{
                    check(kind==3&&units.size()<3*COUNT&&units.put(id,text)==null,"LINKS");
                    return true;
                }
                bytes+=length;check(bytes<=MAX,"TOTAL_CAPACITY");
            }catch(IllegalArgumentException|IllegalStateException bad){failure=bad.getMessage();}
            return true;
        }
        Map<String,Object> finish(Map<?,?> primary){
            Map<String,Object> receipt=new LinkedHashMap<>();
            receipt.put("version",VERSION);receipt.put("readOnly",true);receipt.put("pinned",pinned);
            receipt.put("readStartedAt",started);receipt.put("registryRecordSha256",registry.get("recordSha256"));
            receipt.put("binding",registry.get("binding"));receipt.put("sourceCommit",registry.get("sourceCommit"));
            receipt.put("realPermission",false);receipt.put("primaryOriginalsSha256",primary.get("originalsSha256"));
            receipt.put("scope","REGISTERED_TRIAL_AND_UNIT_LINKS_ONLY_FULL_ARCHIVE_REPLAY_SEPARATE");
            try{
                check("READ_OK_NOT_A_HEALTH_VERDICT".equals(primary.get("status")),"PRIMARY_READ");
                if(failure!=null)throw new IllegalArgumentException(failure);
                for(var entry:cells.entrySet()){
                    var cell=EvidenceContractStoreR31.map(entry.getValue());
                    String expected=JsonR27.write(Arrays.asList(entry.getKey(),cell.get("artifactCellSha256")));
                    for(String key:FactorySpectrumR24.units(cell))check(expected.equals(units.remove(key)),"UNIT_LINK");
                }
                check(units.isEmpty(),"UNCLAIMED_LINK");
                receipt.put("cells",cells);receipt.put("headers",headers);receipt.put("bytes",bytes);
                receipt.put("originalsSha256",hash(Arrays.asList(headers,cells)));
                receipt.put("status","READ_OK_NOT_A_HEALTH_VERDICT");
            }catch(IllegalArgumentException|IllegalStateException invalid){
                receipt.put("status","UNKNOWN_COMPANION_READ");receipt.put("reason",invalid.getMessage());
            }
            receipt.put("readFinishedAt",System.currentTimeMillis());return receipt;
        }
    }
    static String base(Map<?,?> registry){
        return registry.get("sourceCommit")+":"+registry.get("protocolHash")+":"+registry.get("binding");
    }

    static Map<String,Object> project(Map<?,?> registry,Map<?,?> primary,Map<?,?> receipt,Object source){
        var out=new LinkedHashMap<String,Object>();
        out.put("population","ADDITIONAL_FACTORY_SIGNAL_TIERS_34_37_40_SEPARATE_FROM_PRIMARY");
        out.put("realPermission",false);out.put("naturalQualityEligible",false);
        out.put("descriptiveOnly",true);out.put("required",COUNT);
        out.put("receipt",receipt);
        if(!"READ_OK_NOT_A_HEALTH_VERDICT".equals(receipt.get("status"))){
            out.put("status","UNKNOWN_COMPANION_READ");return out;
        }
        try{validate(registry,primary,receipt,source,out);}
        catch(IllegalArgumentException|ClassCastException|IllegalStateException conflict){
            out.put("status","DATA_CONFLICT");out.put("reason",String.valueOf(conflict.getMessage()));
        }
        return out;
    }

    private static void validate(Map<?,?> registry,Map<?,?> primary,Map<?,?> receipt,Object source,
                                 Map<String,Object> out){
        String root=base(registry);
        var registration=map(registry.get("registration"));
        check(source instanceof String&&!((String)source).isEmpty()&&source.equals(registry.get("sourceCommit"))
                &&FactoryDesignR24.VERSION.equals(registration.get("randomization"))
                &&FactoryCapabilityExperimentR31.protocolHash().equals(registry.get("protocolHash"))
                &&hash(FactorySpectrumR24.registration()).equals(hash(registration.get("companionTiers"))),"DESIGN");
        check(VERSION.equals(receipt.get("version"))&&Boolean.TRUE.equals(receipt.get("readOnly"))
                &&Boolean.FALSE.equals(receipt.get("realPermission"))&&source.equals(receipt.get("sourceCommit"))
                &&FactoryDesignR24.digest(registry.get("recordSha256"))
                &&Objects.equals(receipt.get("registryRecordSha256"),registry.get("recordSha256"))
                &&FactoryDesignR24.digest(registry.get("binding"))
                &&Objects.equals(receipt.get("binding"),registry.get("binding"))&&number(receipt.get("readStartedAt"))>0
                &&number(receipt.get("readFinishedAt"))>=number(receipt.get("readStartedAt")),"SCOPE");
        var headers=map(receipt.get("headers"));var cells=map(receipt.get("cells"));
        check(headers.size()<=3&&cells.size()<=COUNT&&receipt.get("headers") instanceof Map&&receipt.get("cells") instanceof Map
                &&hash(Arrays.asList(headers,cells)).equals(receipt.get("originalsSha256")),"DIGEST");
        Set<Object> inputs=new HashSet<>(),seeds=new HashSet<>();
        var rows=map(primary.get("rows"));
        check(rows.size()<=120&&hash(rows).equals(primary.get("originalsSha256"))&&
                Objects.equals(receipt.get("primaryOriginalsSha256"),primary.get("originalsSha256")),"PRIMARY");
        for(Object text:rows.values())reserve(EvidenceContractStoreR31.map((String)text),inputs,seeds);
        var comparisons=new ArrayList<Map<String,Object>>();
        int used=0,seen=0,failed=0,bytes=0;
        boolean pending=false;
        for(int tier:TIERS){
            Object raw=headers.get(""+tier);
            if(raw==null){pending=true;continue;}
            check(!pending,"ORDER");
            String header=(String)raw;
            bytes+=header.getBytes(StandardCharsets.UTF_8).length;
            var h=EvidenceContractStoreR31.map(header);
            EvidenceContractStoreR31.requireRecordHash(h);
            String protocol=FactoryCapabilityExperimentR31.protocolHash(tier);
            check(source.equals(h.get("sourceCommit"))&&registry.get("binding").equals(h.get("binding"))
                    &&protocol.equals(h.get("protocolHash"))&&number(h.get("tier"))==tier
                    &&Boolean.TRUE.equals(h.get("distinctRandomizationUnits"))&&Boolean.FALSE.equals(h.get("realPermission"))
                    &&FactoryDesignR24.digest(h.get("checkpointHash"))
                    &&"NOT_PROVEN_SYNTHETIC_ONLY".equals(h.get("naturalQuality"))
                    &&hash(FactoryDesignR24.preflight(tier)).equals(hash(h.get("designSensitivity"))),"HEADER");
            long n=number(h.get("completedTrials"));
            check(n>=0&&n<=20&&Boolean.valueOf(n==20).equals(h.get("complete")),"INCOMPLETE");
            pending=n<20;used++;
            var parts=new ArrayList<Map<String,Object>>();
            for(long seed=710000;seed<710000+n;seed++){
                String text=(String)cells.get(key(root,tier,seed));
                check(text!=null&&text.getBytes(StandardCharsets.UTF_8).length<=CELL,"ORIGINAL");
                bytes+=text.getBytes(StandardCharsets.UTF_8).length;
                var part=EvidenceContractStoreR31.map(text);
                EvidenceContractStoreR31.requireRecordHash(part);
                check(VERSION.equals(part.get("version"))&&source.equals(part.get("sourceCommit"))
                        &&registry.get("binding").equals(part.get("binding"))&&protocol.equals(part.get("protocolHash"))
                        &&"SIGNAL".equals(part.get("arm"))&&seed==number(part.get("seed"))
                        &&FactoryDesignR24.same(part,tier,SIGNAL,seed)&&Boolean.FALSE.equals(part.get("realPermission"))
                        &&FactoryDesignR24.digest(part.get("candidateLedgerSha256"))
                        &&FactoryDesignR24.digest(part.get("artifactCellSha256"))&&number(part.get("artifactLength"))>0
                        &&Arrays.asList("DETECTED","NOT_DETECTED","FAILED").contains(part.get("status")),"UNIT");
                if("DETECTED".equals(part.get("status")))check(Boolean.TRUE.equals(map(part.get("confirmation")).get("verified"))
                        &&part.get("certificateFailures") instanceof List&&((List<?>)part.get("certificateFailures")).isEmpty(),"DETECTION");
                reserve(part,inputs,seeds);parts.add(part);
            }
            var funnel=FactoryDesignR24.funnel(parts,SIGNAL);
            int faults=(Integer)funnel.get("faults");
            String status=faults>0?"FAULTED":pending?"RUNNING_INCOMPLETE":"COMPLETE_MEASURED_REQUIRES_REGISTERED_POWER_ASSESSMENT";
            check(hash(Collections.singletonList(funnel)).equals(hash(h.get("detectionStages")))
                    &&number(h.get("failedTrials"))==faults&&status.equals(h.get("status")),"RECOUNT");
            funnel.put("tier",tier);funnel.put("designSensitivity",h.get("designSensitivity"));
            comparisons.add(funnel);seen+=parts.size();failed+=faults;
        }
        check(used==headers.size()&&seen==cells.size()&&bytes<=MAX&&number(receipt.get("bytes"))==bytes
                &&(seen==0||rows.size()==120),"EXTRA_ROWS");
        out.put("tiers",comparisons);out.put("completed",seen);out.put("failed",failed);
        out.put("distinctInputs",inputs.size());out.put("distinctRandomSeeds",seeds.size());
        out.put("status",failed>0?"FAILED_TRIALS":seen<COUNT?"INSUFFICIENT":"COMPLETE_DESCRIPTIVE");
    }
    private static void reserve(Map<?,?> row,Set<Object> inputs,Set<Object> seeds){
        check(FactoryDesignR24.digest(row.get("inputSha256"))&&inputs.add(row.get("inputSha256"))
                &&number(row.get("dataSeed"))>0&&number(row.get("searchSeed"))>0&&seeds.add(row.get("dataSeed"))
                &&seeds.add(row.get("searchSeed")),"REUSED_INPUT_OR_SEED");
    }
}
