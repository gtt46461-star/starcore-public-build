package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchCapabilityExperimentR31.*;
import static com.ethk3.novaonepro.strategyv2.FactoryCapabilityExperimentR31.*;

/** Fixed synthetic-design randomization. The old 710000..710019 identifiers
 * remain transport keys. They must never be used directly as SplitMix states.
 * The draw process multiplies its seed by the SplitMix increment, so merely
 * assigning consecutive seeds would shift a shared trajectory. */
final class FactoryDesignR24 {
    static final String VERSION="R24_FACTORY_DISJOINT_1",ARCHIVE="R31_FULL_FACTORY_EXPERIMENT_2_FIXED_FUTURE";
    static final long SLOT=710000;
    static final int PRIMARY=0;
    static boolean digest(Object x){return x instanceof String&&((String)x).matches("[0-9a-f]{64}");}
    static final int TOTAL=(Arm.values().length+3)*REPLICATES;
    static final double STAGE_ALPHA=.05/TOTAL;
    static void tier(int tier){
        if(tier!=PRIMARY&&tier!=34&&tier!=37&&tier!=40)throw new IllegalArgumentException("R24_UNREGISTERED_TIER");
    }
    static int count(int tier){tier(tier);return tier==PRIMARY?Arm.values().length*REPLICATES:REPLICATES;}
    static double strength(int tier){tier(tier);return tier==PRIMARY?.30:(tier/100.0-.30)/.70;}
    static long key(String domain,int tier,Arm arm,long slot){
        tier(tier);
        if(slot<SLOT||slot>=SLOT+REPLICATES||tier!=PRIMARY&&arm!=Arm.SIGNAL)
            throw new IllegalArgumentException("R24_ARM_KEY");
        String digest=StatsR27.sha256(VERSION+"|"+domain+"|"+tier+"|"+arm.name()+"|"+slot);
        // 52 bits preserve integer identities even in a JavaScript exporter.
        return Long.parseLong(digest.substring(0,13),16);
    }
    static long data(int tier,Arm arm,long slot){return key("DATA",tier,arm,slot);}
    static long search(int tier,Arm arm,long slot){return key("SEARCH",tier,arm,slot);}
    static Map<String,Object> preflight(int tier){
        tier(tier);
        double upper=tier==PRIMARY?.51:tier/100.0;
        double necessary=CertificateGateR27.streakGatePassProbabilityR31(CertificateGateR27.MIN_ACTS,upper,
                CertificateGateR27.MAX_LOSS_STREAK);
        // Invert the fixed lower confidence limit at the required power.
        int minimum=1;
        while(minimum<=REPLICATES&&binomialCdf(REPLICATES-minimum,REPLICATES,.30)>.05)minimum++;
        double tail=0;
        for(int k=minimum;k<=REPLICATES;k++)
            tail+=Math.exp(logChoose(REPLICATES,k)+k*Math.log(necessary)+(REPLICATES-k)*Math.log1p(-necessary));
        var p=new LinkedHashMap<String,Object>();
        p.put("role","CONDITIONAL_BOUND_IDEAL_GENERATOR_NOT_FIELD_FORECAST");
        p.put("assumptions","INDEPENDENT_INNOVATIONS_AND_STRICT_PREDRAW_WITHOUT_GENERATOR_ACCESS");
        p.put("maximumK3Probability",upper);p.put("minimumActions",CertificateGateR27.MIN_ACTS);
        p.put("maximumLossStreak",CertificateGateR27.MAX_LOSS_STREAK);
        p.put("probabilityCeilingFromStreakAlone",necessary);
        p.put("minimumDetectedForPowerLower95",minimum);
        p.put("probabilityOfMeetingDesignUpperBound",tail);
        p.put("designWarning",necessary<.70?"POWER_FLOOR_INCOMPATIBLE_WITH_NECESSARY_STREAK_BOUND":"NO_GUARANTEE");
        return p;
    }
    static Map<String,Object> contract(int tier){
        tier(tier);
        var m=new LinkedHashMap<String,Object>();m.put("version",VERSION);m.put("legacyArchive",ARCHIVE);
        m.put("targetTier",tier);m.put("slotBase",SLOT);m.put("replicates",REPLICATES);
        m.put("source","FIRST_13_HEX_SHA256_OF_VERSION_PIPE_DOMAIN_PIPE_TIER_PIPE_ARM_PIPE_LEGACY_SLOT");
        m.put("domains",Arrays.asList("DATA","SEARCH"));m.put("unit","DISTINCT_DOMAIN_SEEDS_AND_9000_DRAW_CONTENT");
        m.put("predeclaredTargetTiers",Arrays.asList(34,37,40));m.put("closedFamilySize",TOTAL);
        m.put("duplicate","BLOCK_ANY_INFERENCE_KEEP_FAILED_ROW_DO_NOT_REDRAW");
        m.put("distinguishability","PREVIOUS_POSITION_THREE_AND_TWO_LOWEST_OTHERS_K3_HOEFFDING_LOWER_ABOVE_030");
        m.put("distinguishabilityAlpha",STAGE_ALPHA);
        m.put("stages",Arrays.asList("GENERATOR_CHECK","FIXED_SELECTION_AND_CONFIRMATION","ALL_ORIGINAL_CERTIFICATE_GATES"));
        m.put("noRealPermission",true);m.put("preflight","STREAK_NECESSARY_CONDITION_250_WITH_IDEAL_GENERATOR_CEILING");
        return m;
    }
    /** Commit the exact 9000 permutations, without an arm name in the hash. */
    static String content(int[][] draws){
        if(draws.length!=WARM+FUTURE)throw new IllegalArgumentException("R24_STREAM_LENGTH");
        byte[] bytes=new byte[10*draws.length];int pos=0;
        for(int i=0;i<draws.length;i++){
            if((i&255)==0)CooperativeContinuationR26.poll();
            int mask=0;
            if(draws[i]==null||draws[i].length!=10)throw new IllegalArgumentException("R24_ROW_LENGTH");
            for(int value:draws[i]){
                if(value<1||value>10||(mask&(1<<value))!=0)throw new IllegalArgumentException("R24_PERMUTATION");
                mask|=1<<value;bytes[pos++]=(byte)value;
            }
        }
        return StatsR27.sha256(bytes);
    }
    static Map<String,Object> probe(int[][] draws){
        int hits=0;
        for(int i=WARM;i<draws.length;i++){
            int previous=draws[i-1][2],actual=draws[i][2];
            if(actual==previous||actual<=(previous<=2?3:2))hits++;
        }
        double lower=hits/(double)FUTURE-Math.sqrt(-Math.log(STAGE_ALPHA)/(2*FUTURE));
        var m=new LinkedHashMap<String,Object>();
        m.put("hits",hits);m.put("actions",FUTURE);m.put("lower",lower);
        m.put("recognizable",lower>StatsR27.BASE);m.put("factoryInput",false);
        return m;
    }
    static void addIdentity(Map<String,Object> row,int tier,Arm arm,long slot,String content){
        row.put("tier",(long)tier);row.put("dataSeed",data(tier,arm,slot));row.put("searchSeed",search(tier,arm,slot));
        row.put("inputSha256",content);row.put("randomization",VERSION);
    }
    static boolean same(Map<?,?> row,int tier,Arm arm,long slot){
        if(slot<SLOT||slot>=SLOT+REPLICATES||tier!=PRIMARY&&arm!=Arm.SIGNAL)return false;
        return VERSION.equals(row.get("randomization"))&&Long.valueOf(tier).equals(row.get("tier"))&&
                Long.valueOf(data(tier,arm,slot)).equals(row.get("dataSeed"))&&
                Long.valueOf(search(tier,arm,slot)).equals(row.get("searchSeed"))&&
                digest(row.get("inputSha256"));
    }
    static boolean independent(Collection<? extends Map<?,?>> cells,int tier){
        Set<Object> hashes=new HashSet<>(),seeds=new HashSet<>();
        for(Map<?,?> cell:cells){
            try{
                var arm=Arm.valueOf(String.valueOf(cell.get("arm")));
                if(!(cell.get("seed") instanceof Number)||!same(cell,tier,arm,((Number)cell.get("seed")).longValue())||
                        !hashes.add(cell.get("inputSha256"))||!seeds.add(cell.get("dataSeed"))||!seeds.add(cell.get("searchSeed")))
                    return false;
            }catch(IllegalArgumentException bad){return false;}
        }
        return true;
    }
    /** Android keeps the complete original in the immutable trial cell.
     * Do not duplicate all candidate ledgers and confirmation tables in each
     * succeeding checkpoint. The synth-only CLI still returns every original. */
    static List<Map<String,Object>> compact(List<Map<String,Object>> results){
        List<Map<String,Object>> out=new ArrayList<>();
        for(var row:results){
            Map<String,Object> m=new LinkedHashMap<>();
            for(String field:new String[]{"sourceCommit","protocolHash","arm","seed","dataSeed","searchSeed","tier",
                    "randomization","inputSha256","status","reason","candidateLedgerSha256","generatorCheck","certificateFailures"})
                if(row.containsKey(field))m.put(field,row.get(field));
            if(row.get("confirmation") instanceof Map)m.put("confirmation",
                    Collections.singletonMap("verified",((Map<?,?>)row.get("confirmation")).get("verified")));
            out.add(m);
        }
        return out;
    }
    static Map<String,Object> funnel(List<Map<String,Object>> results,Arm arm){
        int count=0,identifiable=0,confirmed=0,passed=0,failed=0;
        Map<String,Integer> rejected=new TreeMap<>();
        for(var row:results)if(arm.name().equals(row.get("arm"))){
            count++;
            if(row.get("generatorCheck") instanceof Map&&Boolean.TRUE.equals(((Map<?,?>)row.get("generatorCheck")).get("recognizable")))identifiable++;
            if(row.get("confirmation") instanceof Map&&Boolean.TRUE.equals(((Map<?,?>)row.get("confirmation")).get("verified")))confirmed++;
            if("DETECTED".equals(row.get("status")))passed++;
            if("FAILED".equals(row.get("status")))failed++;
            if(row.get("certificateFailures") instanceof List)for(Object why:(List<?>)row.get("certificateFailures"))
                rejected.merge(String.valueOf(why),1,Integer::sum);
            else if(row.get("reason")!=null)rejected.merge(String.valueOf(row.get("reason")),1,Integer::sum);
        }
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("arm",arm.name());m.put("attempted",count);m.put("required",REPLICATES);m.put("faults",failed);
        m.put("signalReadable",stage(identifiable,count,failed));m.put("confirmation",stage(confirmed,count,failed));
        m.put("allOriginalGates",stage(passed,count,failed));m.put("rejectionCounts",rejected);
        return m;
    }
    static Map<String,Object> stage(int passed,int count,int faults){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("passed",passed);m.put("observed",count);
        m.put("rate",count==0?null:passed/(double)count);
        m.put("lower95",faults==0&&count==REPLICATES?clopperPearsonLower(passed,count,.05):null);
        m.put("upper95",faults==0&&count==REPLICATES?clopperPearsonUpper(passed,count,.05):null);
        return m;
    }
    private FactoryDesignR24(){}
}
