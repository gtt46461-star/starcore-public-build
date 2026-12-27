package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

/** Offline transport for the production factory runner and its registered six arms. */
@androidx.annotation.RequiresApi(26)
public final class QualityExperimentR341 {
    private static final String SCOPE="ENGINEERING_ONLY_SYNTHETIC_FULL_FACTORY";
    private QualityExperimentR341() {}

    public static void main(String[] args)throws Exception{
        if(args.length!=3&&args.length!=4)throw new IllegalArgumentException("expected source commit, output directory, step budget and optional tier");
        int tier=args.length==4?Integer.parseInt(args[3]):0;
        FactoryDesignR24.tier(tier);
        if(!args[0].matches("[0-9a-f]{40}")||!BuildConfig.SOURCE_COMMIT_R26.equals(args[0]))
            throw new IllegalArgumentException("R341_FACTORY_SOURCE_COMMIT_MISMATCH");
        int budget=Integer.parseInt(args[2]);
        if(budget<1)throw new IllegalArgumentException("R341_FACTORY_STEP_BUDGET");
        Path out=Paths.get(args[1]).toAbsolutePath().normalize();
        Files.createDirectories(out);
        boolean complete;
        try(FileChannel channel=FileChannel.open(out.resolve("factory.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
                FileLock lock=channel.tryLock()){
            if(lock==null)throw new IllegalStateException("R341_FACTORY_OUTPUT_BUSY");
            complete=run(args[0],out,budget,tier);
        }
        if(!complete)System.exit(2);
    }

    static boolean run(String source,Path out,int budget)throws Exception{return run(source,out,budget,0);}
    static boolean run(String source,Path out,int budget,int tier)throws Exception{
        Path manifest=out.resolve("registration.json"),checkpoint=out.resolve("checkpoint.json");
        Map<String,Object> registration=new LinkedHashMap<>();registration.put("sourceCommit",source);
        registration.put("scope",SCOPE);registration.put("protocolHash",FactoryCapabilityExperimentR31.protocolHash(tier));
        registration.put("protocol",FactoryCapabilityExperimentR31.protocol(tier));
        registration.put("preflight",FactoryDesignR24.preflight(tier));
        registration.put("productionWritable",false);registration.put("naturalQualityEligible",false);
        String registered=JsonR27.write(registration);
        if(Files.exists(manifest)){
            if(!registered.equals(read(manifest)))throw new IllegalStateException("R341_FACTORY_REGISTRATION_DRIFT");
        }else write(manifest,registered);
        try(FactoryCapabilityExperimentR31 experiment=Files.exists(checkpoint)
                ?FactoryCapabilityExperimentR31.restore(read(checkpoint)):new FactoryCapabilityExperimentR31(source,tier)){
            if(tier!=experiment.tier()||!source.equals(experiment.source()))throw new IllegalStateException("R341_FACTORY_RESTART_SOURCE_MISMATCH");
            Path trials=out.resolve("trials");Files.createDirectories(trials);
            // The checkpoint owns the completed trial including its measured
            // cost. A crash after committing that cursor can re-materialize
            // exactly the original without a second timed search.
            if(experiment.pendingArtifact()!=null)preserveTrial(trials,experiment.pendingArtifact());
            verifyExisting(trials,experiment);
            for(int step=0;step<budget&&!experiment.complete();step++){
                experiment.step();
                write(checkpoint,experiment.snapshot());
                Map<String,Object> trial=experiment.pendingArtifact();
                if(trial!=null){
                    preserveTrial(trials,trial);
                    System.out.println("R24_Q08_ORIGINAL "+trial.get("arm")+" "+trial.get("seed")+" "+
                            trial.get("status")+" "+trial.get("inputSha256"));
                }
            }
            Map<String,Object> summary=publishSummary(out,experiment);
            System.out.println(JsonR27.write(summary));
            return experiment.complete()&&(tier==0?Boolean.TRUE.equals(summary.get("meetsRegisteredExperiment")):
                    Boolean.TRUE.equals(summary.get("distinctRandomizationUnits"))&&((Number)summary.get("failedTrials")).longValue()==0);
        }
    }

    static Map<String,Object> publishSummary(Path out,FactoryCapabilityExperimentR31 experiment)throws Exception{
        Map<String,Object> summary=experiment.summary();summary.put("scope",SCOPE);
        summary.put("originalTrialDirectory","trials");
        write(out.resolve("summary.json"),JsonR27.write(summary));
        return summary;
    }

    static void preserveTrial(Path dir,Map<String,Object> current)throws Exception{
        String arm=String.valueOf(current.get("arm"));long seed=((Number)current.get("seed")).longValue();
        if(!arm.matches("[A-Z_]+")||seed<710000||seed>=710000+FactoryCapabilityExperimentR31.REPLICATES)
            throw new IllegalStateException("R341_FACTORY_TRIAL_IDENTITY");
        Path trial=dir.resolve(arm+"-"+seed+".json");
        String value=JsonR27.write(current);
        if(Files.exists(trial)){
            if(!value.equals(read(trial)))throw new IllegalStateException("R341_FACTORY_ORIGINAL_TRIAL_CONFLICT:"+trial);
        }else write(trial,value);
    }
    static void verifyExisting(Path dir,FactoryCapabilityExperimentR31 experiment)throws Exception{
        java.util.Set<String> expected=new java.util.HashSet<>();
        for(Object o:(java.util.List<?>)experiment.summary().get("trialResults")){
            Map<?,?> receipt=(Map<?,?>)o;
            String name=receipt.get("arm")+"-"+receipt.get("seed")+".json";
            Map<?,?> actual=(Map<?,?>)JsonR27.parse(read(dir.resolve(name)));
            Object ledger=actual.remove("candidateLedger");
            if(!(ledger instanceof Map)||!StatsR27.sha256(JsonR27.write(ledger)).equals(receipt.get("candidateLedgerSha256"))||
                    !JsonR27.write(actual).equals(JsonR27.write(receipt))||!expected.add(name))
                throw new IllegalStateException("R341_FACTORY_ORIGINAL_TRIAL_MISMATCH:"+name);
        }
        try(var files=Files.newDirectoryStream(dir,"*.json")){
            for(var path:files)if(!expected.contains(path.getFileName().toString()))
                throw new IllegalStateException("R341_FACTORY_UNEXPECTED_TRIAL:"+path);
        }
    }

    static String read(Path path)throws Exception{
        if(Files.size(path)>64L<<20)throw new IllegalStateException("R341_FACTORY_ORIGINAL_SIZE");
        return new String(Files.readAllBytes(path),StandardCharsets.UTF_8);
    }

    static void write(Path path,String text)throws Exception{
        Path pending=path.resolveSibling(path.getFileName()+".pending");
        byte[] bytes=text.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>64L<<20)throw new IllegalStateException("R341_FACTORY_OUTPUT_SIZE");
        try(FileChannel channel=FileChannel.open(pending,StandardOpenOption.CREATE,StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING)){
            java.nio.ByteBuffer buffer=java.nio.ByteBuffer.wrap(bytes);
            while(buffer.hasRemaining())channel.write(buffer);
            channel.force(true);
        }
        Files.move(pending,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
}
