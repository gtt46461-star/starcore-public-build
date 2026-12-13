package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Receives verified historical draws on stdin. Only aggregates leave the process. */
public final class PermutationHistoryR24 {
    private static void require(boolean valid){if(!valid)throw new IllegalStateException("REPLAY_DRIFT");}
    public static void main(String[] args)throws Exception{
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
        for(String scope;(scope=in.readLine())!=null;){
            require(scope.matches("[0-9a-f]{1,8}"));
            List<ReplayDatasetR27.Row> rows=new ArrayList<>();
            for(int i=0;i<5000;i++) {
                String[] f=in.readLine().split(" ");
                long ordinal=(LocalDate.parse(f[0].substring(0,8),DateTimeFormatter.BASIC_ISO_DATE).toEpochDay()
                        -LocalDate.of(2020,1,1).toEpochDay())*1440L+Integer.parseInt(f[0].substring(8));
                int[] p=new int[10];for(int k=0;k<10;k++)p[k]=Integer.parseInt(f[k+3]);
                rows.add(new ReplayDatasetR27.Row(f[0],ordinal,p,Long.parseLong(f[1]),Long.parseLong(f[2]),
                        ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            }
            ReplayDatasetR27 d=ReplayDatasetR27.of(rows);
            require(d.size()==5000&&d.rejectedRows==0);
            require(ReplayDatasetR27.originalBytesR31(d.originalBytesR31()).datasetHash.equals(d.datasetHash));
            System.out.println(scope+" "+JsonR27.write(verify(d)));
        }
    }
    /** Preregistered form zero on the next reference slot for all ten positions.
     * Only TRAIN tunes temperature. SELECT outcomes are development diagnostics.
     * Source intervals may overlap so we deliberately return independent reports. */
    static Map<String,Object> verify(ReplayDatasetR27 d){
        SplitR27 split=SplitR27.of(d,null);
        Map<String,Object> summary=new LinkedHashMap<>();
        summary.put("scope","EXPOSED_DEVELOPMENT_ONLY");
        summary.put("input",d.datasetHash);summary.put("split",split.describe());
        List<Map<String,Object>> byPosition=new ArrayList<>();
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(cache,split,null)){
            for(int target=1;target<=10;target++){
                Map<String,Object> trials=new LinkedHashMap<>();
                trials.put("target",target);
                int ref=PermutationSearchR24.reference(target,target-1);
                trials.put("reference",ref);
                ReplayEvaluatorR27.Trace f=run(PermutationSearchR24.frequency(target),c,"frequency",trials);
                ReplayEvaluatorR27.Trace s=run(PermutationSearchR24.strict(target),c,"strict",trials);
                for(int arm=0;arm<PermutationSearchR24.COUNT;arm++){
                    PolicySpecR27 policy=PermutationSearchR24.policy(arm,target,ref,0,target-1,0);
                    String key=PermutationSearchR24.LAWS[arm];
                    ReplayEvaluatorR27.Trace trace=run(policy,c,key,trials);
                    PolicyContrastR24.Pair paired=new PolicyContrastR24.Pair(trace,s,c);
                    trials.put(key+".vsFrequency",new PolicyContrastR24.Pair(trace,f,c).summary());
                    trials.put(key+".vsStrict",paired.summary());
                    trials.put(key+".strictComparable",paired.common>=30&&paired.valid>=200);
                }
                byPosition.add(trials);
            }
        }
        summary.put("evaluated",byPosition);
        return summary;
    }
    static ReplayEvaluatorR27.Trace run(PolicySpecR27 p,EvalContextR27 c,String key,Map<String,Object> doc){
        require(PolicyContractR30.violations(p).isEmpty());
        long start=System.nanoTime();
        double temperature=c.temperature(p);
        ReplayEvaluatorR27.Trace tr=c.selectTrace(p,temperature);
        long elapsed=System.nanoTime()-start;
        PolicyContrastR24 metric=new PolicyContrastR24(tr,c);
        Map<String,Object> m=metric.summary();
        m.put("durationNs",elapsed);m.put("program",p.policyHash());
        m.put("temperature",temperature);doc.put(key,m);
        return tr;
    }
}
