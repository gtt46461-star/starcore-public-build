package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** A single mutation lottery per generation. The previous vector is a
 * readback value only. Relative evidence, local net credit and the response
 * to the preceding cohort are all applied before mixing in exploration. */
final class OperatorBudgetR24 {
    static final String KEY = "mutationBudgetR24";
    static final String VERSION = "BEFORE_UNIFORM_V1";
    static final double EXPLORE = .25;
    static final String[] OPS = MutationOpsR27.OPS;

    static Map<String,Object> request(int generation,String dataset,Object split,long births,long inert) {
        if(births<1||births>Integer.MAX_VALUE||inert<0||inert>births||10*inert<=3*births)return null;
        Map<String,Object> source=new LinkedHashMap<>();
        source.put("datasetHash",dataset);
        source.put("split",split);
        source.put("generation",(long)generation);
        source.put("births",births);
        source.put("noOp",inert);
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("code","NO_OP_OVER_30");
        result.put("source",source);
        result.put("inputHash",StatsR27.sha256(JsonR27.write(source)));
        result.put("applyAt",generation+1L);
        result.put("operators",Arrays.asList("M_CONST","M_WINDOW"));
        return result;
    }

    static boolean applies(Map<String,Object> request,int generation,String dataset,Object split) {
        if(request==null||generation<1||!(request.get("source") instanceof Map))return false;
        Map<?,?> src=(Map<?,?>)request.get("source");
        if(!(src.get("births") instanceof Number)||!(src.get("noOp") instanceof Number))return false;
        Map<String,Object> expected=request(generation-1,dataset,split,
            ((Number)src.get("births")).longValue(),((Number)src.get("noOp")).longValue());
        return expected!=null&&JsonR27.write(expected).equals(JsonR27.write(request));
    }

    final double[] probabilities;
    final Map<String,Object> record=new LinkedHashMap<>();
    final Map<String,Long> calls=new LinkedHashMap<>();
    final List<Map<String,Object>> trials=new ArrayList<>();

    private static double[] mixed(double[] mass,double exploration) {
        double sum=0;
        for(double value:mass){
            if(value<0||!Double.isFinite(value))throw new IllegalArgumentException("OPERATOR_MASS");
            sum+=value;
        }
        if(!(sum>0)||!Double.isFinite(sum))throw new IllegalArgumentException("OPERATOR_TOTAL");
        double[] result=new double[OPS.length];
        for(int i=0;i<result.length;i++)
            result[i]=exploration/result.length+(1-exploration)*mass[i]/sum;
        return result;
    }

    OperatorBudgetR24(int generation,String dataset,Object split,CreationBudgetR31 creation,
                      ResearchContextR30R1 research,double[] before,Map<String,Object> request,
                      boolean firstAllocation){
        this(generation,dataset,split,creation,research,before,request,firstAllocation,Collections.emptyMap(),false);
    }

    OperatorBudgetR24(int generation,String dataset,Object split,CreationBudgetR31 creation,
                      ResearchContextR30R1 research,double[] before,Map<String,Object> request,
                      boolean firstAllocation,Map<String,Double> reductions,boolean rollback){
        double[] fixed=MutationOpsR27.defaultWeights();
        var overlap=new ArrayList<String>();
        record.put("restoredFixedR35",rollback);
        if(rollback&&research!=null)research.releaseOperatorR35();
        double[] suggested=rollback||research==null?null:research.relativeOperatorsR35(before,creation,dataset,overlap);
        record.put("overlapExcludedR35",overlap);
        record.put("creditPartitionR35",creation.credit.partition());
        record.put("creditHeadR35",creation.credit.proof());
        boolean response=!rollback&&applies(request,generation,dataset,split);
        double[] costs=new double[OPS.length];
        List<Long> support=new ArrayList<>();
        boolean supported=false;
        for(int i=0;i<OPS.length;i++){
            support.add(creation.operatorSupport(OPS[i]));
            costs[i]=rollback?1.:creation.operatorFactorR24(OPS[i]);
            supported|=!rollback&&support.get(i)>=CreationBudgetR31.MIN_CREDIT_SUPPORT;
        }
        // Only a fresh explicitly restricted operator set is a constrained
        // experiment. Never infer the enabled set from a restored vector.
        boolean disabled=false;
        for(double value:before)if(value==0){disabled=true;break;}
        boolean restricted=firstAllocation&&suggested==null&&!supported&&!response
                &&disabled;
        double[] raw=restricted?before.clone():suggested==null?fixed.clone():suggested.clone();
        for(int i=0;i<OPS.length;i++)raw[i]*=costs[i];
        double uniform=restricted?0:EXPLORE;
        boolean baseline=!restricted&&suggested==null&&!supported;
        if(baseline){
            // The original unassisted distribution already contains the
            // shared floor. Reserve that part before applying an intervention.
            // Re-adding exploration to the whole prior changes the cold search.
            raw=mixed(fixed,0);
            for(int i=0;i<raw.length;i++)raw[i]-=uniform/raw.length;
        }
        if(!rollback&&!restricted&&!reductions.isEmpty()){
            for(int i=0;i<OPS.length;i++)raw[i]*=reductions.getOrDefault(OPS[i],1.);
            baseline=false;
            record.put("measuredRollback",new TreeMap<>(reductions));
        }
        double[] control=mixed(raw,uniform);
        if(response){raw[0]*=.7;raw[1]*=.7;}
        probabilities=mixed(raw,uniform);
        record.put("version",VERSION);
        record.put("operators",Arrays.asList(OPS));
        record.put("fixedPriors",fixed);
        record.put("previousCursor",before.clone());
        record.put("researchRelative",suggested);
        record.put("sourceRun",suggested==null?null:research.operatorRunR24());
        record.put("localSupport",support);
        record.put("netCreditFactors",costs);
        record.put("generation",(long)generation);
        record.put("request",request);
        record.put("responseApplied",response);
        record.put("explorationMass",uniform);
        record.put("unassistedFixedDistribution",baseline);
        record.put("control",control);
        record.put("actual",probabilities);
        record.put("pickHash",StatsR27.sha256(JsonR27.write(probabilities)));
        record.put("trials",trials);
        if(suggested!=null)research.operatorAllocationR24(record);
    }

    private long beforeDraw;
    private String outstanding;
    String pick(StatsR27.SplitMix rng) {
        beforeDraw=rng.state;
        String chosen=MutationOpsR27.pick(probabilities,rng);
        outstanding=chosen;
        calls.merge(chosen,1L,Long::sum);
        return chosen;
    }

    PolicySpecR27 firstParentR35;
    void proposal(String chosen,int slot,PolicySpecR27 candidate,PolicySpecR27 parent){
        boolean first=trials.isEmpty();
        proposal(chosen,slot,candidate);
        if(first)firstParentR35=parent;
        trials.get(trials.size()-1).put("parentR35",parent.policyHash());
    }
    void proposal(String chosen,int slot,PolicySpecR27 candidate) {
        Map<String,Object> row=new LinkedHashMap<>();
        if(!Objects.equals(chosen,outstanding)||chosen==null)throw new IllegalStateException("R35_MISSING_DRAW");
        outstanding=null;
        row.put("rngBefore",beforeDraw);
        row.put("picked",chosen);
        row.put("fixedPick",MutationOpsR27.pick(MutationOpsR27.defaultWeights(),new StatsR27.SplitMix(beforeDraw)));
        row.put("proposal",candidate==null?null:candidate.policyHash());
        row.put("slot",candidate==null?-1L:(long)slot);
        row.put("producedBy",candidate==null||candidate.meta==null?null:candidate.meta.operator);
        row.put("result",candidate==null?"NO_PROPOSAL":"AWAIT_GATE");
        trials.add(row);
    }

    static boolean readback(Map<?,?> stats,String run,int generation,String actual){
        Object raw=stats.get(KEY);
        if(!(raw instanceof Map))return false;
        Map<?,?> report=(Map<?,?>)raw;
        if(!VERSION.equals(report.get("version"))||!run.equals(report.get("sourceRun"))
            ||!Long.valueOf(generation).equals(report.get("generation"))
            ||!actual.equals(JsonR27.write(report.get("actual")))
            ||!StatsR27.sha256(actual).equals(report.get("pickHash"))
            ||!(report.get("trials") instanceof List))return false;
        Map<String,Long> counted=new TreeMap<>();
        List<?> trials=(List<?>)report.get("trials");
        if(trials.isEmpty()||!Long.valueOf(trials.size()).equals(report.get("draws")))return false;
        for(Object row:trials){
            if(!(row instanceof Map))return false;
            Object op=((Map<?,?>)row).get("picked");
            if(!Arrays.asList(OPS).contains(op))return false;
            counted.merge((String)op,1L,Long::sum);
        }
        if(!counted.equals(stats.get("operatorCallsR24"))||!seal(report).equals(report.get("drawProofR35")))return false;
        try{
            var weights=(List<?>)JsonR27.parse(actual);
            if(weights.size()!=OPS.length)return false;
            var w=new double[OPS.length];
            for(int i=0;i<w.length;i++)w[i]=((Number)weights.get(i)).doubleValue();
            long previous=-1;
            for(Object value:trials){
                var row=(Map<?,?>)value;
                long seed=(Long)row.get("rngBefore"),slot=(Long)row.get("slot");
                if(!MutationOpsR27.pick(w,new StatsR27.SplitMix(seed)).equals(row.get("picked"))
                    ||!MutationOpsR27.pick(MutationOpsR27.defaultWeights(),new StatsR27.SplitMix(seed)).equals(row.get("fixedPick")))return false;
                if(slot==-1){
                    if(!"NO_PROPOSAL".equals(row.get("result"))||row.get("proposal")!=null||
                            row.get("producedBy")!=null||row.get("childHash")!=null)return false;
                }else{
                    if(slot<=previous||slot>Integer.MAX_VALUE||!(row.get("proposal") instanceof String)
                            ||"NO_PROPOSAL".equals(row.get("result")))return false;
                    if("BORN".equals(row.get("result"))!=row.get("proposal").equals(row.get("childHash")))return false;
                    previous=slot;
                }
            }
            return true;
        }catch(IllegalArgumentException|ClassCastException|NullPointerException malformed){return false;}
    }

    private static String seal(Map<?,?> report){
        return StatsR27.sha256(JsonR27.write(Arrays.asList("R35_DRAW_1",report.get("sourceRun"),
                report.get("generation"),report.get("creditPartitionR35"),report.get("pickHash"),report.get("trials"))));
    }

    void publish(Map<String,Object> stats) {
        record.put("draws",(long)trials.size());
        record.put("drawProofR35",seal(record));
        stats.put(KEY,record);
        stats.put("operatorCallsR24",calls);
    }

    @SuppressWarnings("unchecked")
    static void closeGate(Map<String,Object> stats,List<EvolutionLoopR27.Pending> pending) {
        Object raw=stats.get(KEY);
        if(!(raw instanceof Map))return;
        Map<String,Object> report=new LinkedHashMap<>((Map<String,Object>)raw);
        List<Map<String,Object>> rows=new ArrayList<>();
        Map<String,Long> admitted=new LinkedHashMap<>();
        for(Map<String,Object> trial:(List<Map<String,Object>>)report.get("trials")){
            Map<String,Object> row=new LinkedHashMap<>(trial);
            int slot=((Number)row.get("slot")).intValue();
            if(slot>=0){
                EvolutionLoopR27.Pending child=pending.get(slot);
                if(report.containsKey("drawProofR35")&&(child.spec==null
                        ||!child.spec.policyHash().equals(row.get("proposal"))
                        ||!Objects.equals(child.spec.meta==null?null:child.spec.meta.operator,row.get("producedBy"))))
                    throw new IllegalStateException("R35_OPERATOR_SLOT");
                row.put("result",child.state);
                if("BORN".equals(child.state)){
                    row.put("childHash",child.spec.policyHash());
                    String producer=(String)row.get("producedBy");
                    admitted.merge(producer==null?"UNATTRIBUTED":producer,1L,Long::sum);
                }else row.put("reason",child.reason);
            }
            rows.add(row);
        }
        if(report.containsKey("drawProofR35")&&!seal(report).equals(report.get("drawProofR35")))
            throw new IllegalStateException("R35_OPERATOR_DRAW_CHANGED");
        report.put("trials",rows);
        if(report.containsKey("drawProofR35"))report.put("drawProofR35",seal(report));
        report.put("admitted",admitted);
        stats.put(KEY,report);
    }
}
