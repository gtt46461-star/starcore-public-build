package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Receives verified historical draws on stdin. Only aggregates leave the process. */
public final class InductionHistoryR24 {
    private static void require(boolean valid){if(!valid)throw new IllegalStateException("REPLAY_DRIFT");}
    public static void main(String[] args)throws Exception{
        receive(InductionHistoryR24::verify);
    }
    static void receive(java.util.function.Function<ReplayDatasetR27,Map<String,Object>> study)throws Exception{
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
            System.out.println(scope+" "+JsonR27.write(study.apply(d)));
        }
    }
    /** Exposed diagnostics. Two turns per position and search channel include cold restoration
     * and negative feedback. This utility intentionally never promotes a
     * survivor, opens a sealed block, writes to a store or simulates money. */
    @SuppressWarnings("unchecked")
    static Map<String,Object> verify(ReplayDatasetR27 d) {
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("source",d.datasetHash);
        out.put("status","EXPOSED_TRAINING_DIAGNOSTICS_WITHOUT_POPULATION");
        SplitR27 split=SplitR27.of(d,null);
        out.put("split",split.describe());
        List<Object> trials=new ArrayList<>();
        String[][] predecessors=new String[10][10];
        DiscoveryCohortR24 induction=new DiscoveryCohortR24();
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvalContextR27 ctx=new EvalContextR27(cache,split,null)){
            for(int g=0;g<20;g++){
                CreationBudgetR31 budget=new CreationBudgetR31(27,1L<<40,1L<<32);
                long started=System.nanoTime();
                List<PolicySpecR27> set=induction.reserve(ctx,g,80,BirthGateR27.MAX_DEPTH,budget,0);
                List<EvolutionLoopR27.Pending> submissions=new ArrayList<>();
                for(PolicySpecR27 p:set){
                    EvolutionLoopR27.Pending trial=new EvolutionLoopR27.Pending();
                    trial.spec=p;
                    BirthGateR27.Verdict v=new BirthGateR27(cache,split.trainTo).checkCandidate(p);
                    trial.state=v.ok?"BORN":"REJECTED";trial.reason=v.detail;
                    if("BORN".equals(trial.state)&&budget.admit(p.meta.idea,CreationBudgetR31.costUnits(p,split.selectSize()))){
                        trial.tau=ctx.temperature(p);
                        trial.trace=ctx.selectTrace(p,trial.tau);
                    }
                    submissions.add(trial);
                }
                String encoded=JsonR27.write(induction.snapshot());
                induction=DiscoveryCohortR24.restore((Map<String,Object>)JsonR27.parse(encoded));
                require(encoded.equals(JsonR27.write(induction.snapshot())));
                induction.measure(ctx,g,submissions,budget,null);
                Map<String,Object> receipts=new LinkedHashMap<>();
                induction.finish(submissions,Collections.emptyList(),receipts);
                long elapsed=System.nanoTime()-started;
                List<Map<String,Object>> records=new ArrayList<>();
                records.add((Map<String,Object>)receipts.get(InductionLedgerR24.KEY));
                records.addAll((List<Map<String,Object>>)receipts.get(DiscoveryCohortR24.KEY));
                require(records.size()==3);
                Set<Integer> distinct=new HashSet<>();
                for(Map<String,Object> record:records){
                    int pos=((Number)record.get("axis")).intValue()-1;
                    int lane=((Number)record.get("axisOffset")).intValue();
                    Map<String,Object> fit=(Map<String,Object>)record.get("fit");
                    require(distinct.add(pos)&&fit.containsKey("primaryLag"));
                    require(Objects.equals(predecessors[lane][pos],record.get("previous")));
                    predecessors[lane][pos]=(String)record.get("feedback");
                    Map<String,Object> finding=new LinkedHashMap<>();
                    finding.put("generation",g);finding.put("position",pos+1);finding.put("offset",lane);
                    finding.put("fit",fit);finding.put("result",record.get("result"));
                    finding.put("previous",record.get("previous"));finding.put("receipt",record.get("feedback"));
                    finding.put("paired",record.get("paired"));finding.put("totalGenerationElapsedNs",elapsed);
                    finding.put("totalGenerationReserved",budget.spentThisGeneration());trials.add(finding);
                }
                induction=DiscoveryCohortR24.restore((Map<String,Object>)JsonR27.parse(JsonR27.write(induction.snapshot())));
            }
            out.put("experiments",trials);
        }
        return out;
    }
}
