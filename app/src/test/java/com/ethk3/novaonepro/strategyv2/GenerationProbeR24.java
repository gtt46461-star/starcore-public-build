package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static org.junit.Assert.*;

/** Optional host collection of unprojected controlled test data. No formal trace or
 * outcome is supplied by this recorder. The reader starts with the reopened programs. */
final class GenerationProbeR24 {
    private static final String TARGET=System.getProperty("r24.study.directory");
    private static Path path(String name){
        Path root=Path.of(TARGET);
        if(!root.isAbsolute()||!Files.isDirectory(root))throw new AssertionError("R24_STUDY_DIRECTORY");
        return root.resolve(name);
    }
    private static void record(String filename,Object event){
        try{
            Files.write(path(filename),(JsonR27.write(event)+"\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        }catch(IOException error){throw new AssertionError(error);}
    }
    static void change(String card,String key,Node input,Node result){
        if(TARGET==null)return;
        boolean nested=key.startsWith("nested|");
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("card",card);row.put("key",key);row.put("before",input.toString());
        row.put("present",result!=null);
        if(result!=null){
            Node n=nested?result.kids[0]:result;
            row.put("left",n.kids[0].kids[0].ints[1]);
            row.put("right",n.kids[1].kids[0].ints[1]);
            row.put("same",input.equals(result));
            row.put("after",result.toString());
        }
        record("issued.jsonl",row);
        Map<String,Object> graph=new LinkedHashMap<>();
        graph.put("scenario",key);graph.put("origin",card);
        graph.put("prior",WindowResearchR24Test.spec(input).fullJson());
        if(result!=null)graph.put("sealed",WindowResearchR24Test.spec(result).fullJson());
        record("programs.jsonl",graph);
    }
    @SuppressWarnings("unchecked")
    static void round(int generation,Map<String,Object> observed,EvolutionLoopR27 reopened){
        if(TARGET==null)return;
        String name="round"+generation;
        record("rounds.jsonl",Map.of("generation",generation,"receipt",observed));
        Map<String,Object> saved=BranchScheduleR24Test.read(reopened);
        Map<String,Object> body=BranchScheduleR24Test.body(saved,BranchScheduleR24.ONLINE);
        List<String> parents=(List<String>)body.get("parentPrograms");
        record("reopened.jsonl",Map.of("key",name,"payload",saved.get(BranchScheduleR24.ONLINE),
                "incumbent",reopened.champion.policyHash()));
        replay(name,PolicySpecR27.parse((String)body.get("childProgram")),PolicySpecR27.parse(parents.get(0)),
                PolicySpecR27.parse(parents.get(1)));
    }
    static void arms(BranchTrialR24.Trial trial,PolicySpecR27 left,PolicySpecR27 right){
        if(TARGET==null)return;
        record("paired.jsonl",trial.receipt);
        replay("both",PolicySpecR27.parse(trial.child.fullJson()),PolicySpecR27.parse(left.fullJson()),PolicySpecR27.parse(right.fullJson()));
    }
    private static void replay(String key,PolicySpecR27 child,PolicySpecR27 a,PolicySpecR27 b){
        ReplayDatasetR27 data=BranchTrialR24Test.data(true);
        try(FeatureCacheR27 fresh=new FeatureCacheR27(data);
            EvalContextR27 ctx=new EvalContextR27(fresh,SplitR27.of(data,null),null)){
            Map<String,PolicySpecR27> programs=new LinkedHashMap<>();
            programs.put("child",child);programs.put("parentA",a);programs.put("parentB",b);
            programs.put("uniform",child.withAst(constant(0),child.meta));
            Node x=child.ast.kids[0],y=child.ast.kids[1];
            programs.put("dropA",child.withAst(y,child.meta));
            programs.put("dropB",child.withAst(x,child.meta));
            Node fa=BranchUpdateR24.branch(a,ctx.temperature(a),false);
            Node fb=BranchUpdateR24.branch(b,ctx.temperature(b),false);
            programs.put("noLearning",child.withAst(op(child.ast.op,fa,fb),child.meta));
            programs.put("noUpdateA",child.withAst(op(child.ast.op,fa,y),child.meta));
            programs.put("noUpdateB",child.withAst(op(child.ast.op,x,fb),child.meta));
            for(Map.Entry<String,PolicySpecR27> item:programs.entrySet()){
                PolicySpecR27 policy=item.getValue();
                ReplayEvaluatorR27.Trace trace=ReplayEvaluatorR27.selectTraceWithProbabilities(policy,ctx,ctx.temperature(policy));
                String label=key+"-"+item.getKey();
                record("streams.jsonl",Map.of("ref",label,"program",policy.policyHash(),
                        "rowFrom",ctx.split.selectFrom,"until",ctx.split.selectTo,"data",data.datasetHash));
                try(DataOutputStream s=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(
                         path(label+".bin"),StandardOpenOption.CREATE_NEW)))){
                    for(int i=ctx.split.selectFrom;i<ctx.split.selectTo;i++){
                        assertFalse(trace.skipped[i]);
                        s.writeLong(data.ordinals[i]);
                        s.writeInt(ctx.labels[i][policy.position-1]);
                        s.writeInt(trace.signature(i));
                        s.writeBoolean(trace.act[i]);
                        for(double p:trace.probabilityRows[i])s.writeDouble(p);
                    }
                }catch(IOException error){throw new AssertionError(error);}
            }
        }
    }
}
