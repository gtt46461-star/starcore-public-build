package com.ethk3.novaonepro.r952;

import java.io.*;
import java.util.*;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.Value;
import com.ethk3.novaonepro.r952.TrainingScanR24.*;
import static com.ethk3.novaonepro.r952.BatchReplayR24.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.featureHashCP12;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/**
 * TP03 host experiment. Reopen the authentic CAS for every page. Run the
 * actual AST3, row wire codec, membership chain and CP9 optimizer. Keep the
 * row journal in memory here. Only the separate native tests cover SQLite
 * transactions, the lifetime guard, lease loss or Android writer pressure.
 */
public final class ReplayWidthsR24 {
    static final List<String> masks=Collections.nCopies(10,"MASK");
    static final Map<String,Object> protocol=new TreeMap<>();
    static final List<ScdevBlocksR24.Block> blocks=new ArrayList<>();
    static Request q;
    static Progress scan;
    static Program program;
    static void setup()throws Exception{
        List<Object> nodes=new ArrayList<>();
        Set<String> hashes=new TreeSet<>();
        for(AtomSpecCP4 a:specs){
            hashes.add(a.specHash);
            nodes.add(fields("id",ids.get(nodes.size()),"operator","ATOM","outputType","DOUBLE","atomId",a.atomId,
                    "stage","FROZEN_PREDRAW","unit","dimensionless","parents",new ArrayList<>(),"parameters",new ArrayList<>()));
        }
        String norm="TRAIN_ONLY_ZSCORE_V1";
        Map<String,Object> graph=fields("version",3,"compilerRevision","AST3_CP4_1","game",ReleaseManifestR926.GAME_CODE,
                "position",1,"family","LINEAR","modelKind","SOFTMAX_LINEAR","normalizerPolicy",norm,"nodes",nodes,
                "featureOutputIds",ids,"outputId","@MODEL","inputDimension",20,"experts",new ArrayList<>());
        graph.put("featureManifest",fields("revision","CP4_FEATURE_1","graphHash",CandidateAstR952.hashGraphKernelWithoutManifest(graph),
                "orderedFeatureIds",ids,"featureTypes",Collections.nCopies(10,"DOUBLE"),"requiredHistory",80,
                "atomSpecHashes",new ArrayList<>(hashes),"bindingHashes",new ArrayList<>(),"matrixSpecRefs",new ArrayList<>(),
                "normalizerPolicy",norm,"missingPolicyPerFeature",masks,"inputDimension",20,"estimatedStateBytes",8*1024*1024));
        FeatureMetadataR82.decorate(graph,Arrays.asList(specs));
        CandidateAstR952 ast=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(graph));
        program=CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,Arrays.asList(specs));
        try(TrainingCasCP12.LockedFile f=TrainingCasCP12.open(root.toFile(),raw.inputHash,TrainingCasCP12.INPUT_SUFFIX);
            InputStream stream=f.open();
            DevelopmentInputCP9.Input in=DevelopmentInputCP9.read(stream,f.bytes,f.hash,header,new MemoryBudgetCP4(8L<<20))){
            DevelopmentInputCP9.Split s=in.split(program.manifest.requiredHistory);
            require(s.trainN==300&&s.trainFirst==80&&s.validationFirst==381&&s.validationEnd==N,"SPLIT");
            protocol.put("header",header.canonical);protocol.put("inputHash",raw.inputHash);
            protocol.put("program",program.codeHash);protocol.put("seed",61);
            protocol.put("trainFirst",in.issue(s.trainFirst));protocol.put("trainLast",in.issue(s.trainEnd-1));
            protocol.put("validationFirst",in.issue(s.validationFirst));protocol.put("validationLast",in.issue(s.validationEnd-1));
            q=new Request(sha256("TP03|173|"+program.codeHash),f.hash,sha256(StrictCanonicalJson.writeContext(protocol)),
                    f.bytes,WARMUP,s.trainN,protocol);
        }
        scan=Progress.start(q);
        while(!scan.complete()){
            scan=TrainingCasCP12.scanR24(root.toFile(),q,scan,Long.MAX_VALUE);blocks.add(scan.block);
        }
        require(ScdevBlocksR24.contiguous(q,scan,blocks),"BAD_BLOCK_SEQUENCE");
    }
    static final class Wire {
        final String issue,rawHash,role,hash;
        final int actual;
        final byte[] payload;
        Wire(int i,Row r){
            issue=r.issue;rawHash=r.inputHash;role=i<300?"TRAIN":"VALIDATION";actual=r.actual;
            payload=DevelopmentProductionCP12.encode(r.valuesCopy(),r.presentCopy());hash=calculate(i);
        }
        String calculate(int i){return featureHashCP12(q.task,q.protocol,q.input,i,role,issue,actual,NONE,rawHash,payload);}
    }
    static long count(String k){return ((Number)ScdevBlocksR24.statistics().get(k)).longValue();}
    static final class Arm {
        final boolean fast;
        final int width;
        final MemoryBudgetCP4 files=new MemoryBudgetCP4(8L<<20),atoms=new MemoryBudgetCP4(8L<<20);
        Arm(boolean fast,int width){this.fast=fast;this.width=width;}
        Row row(DevelopmentInputCP9.Input in,int t,DevelopmentProductionCP12.FeatureAtomHistoryR79 hist){
            Map<String,Value> values=new TreeMap<>();
            for(int k=0;k<10;k++){
                AtomSpecCP4 spec=specs[k];
                AtomEvaluatorCP4.Result r=fast?hist.rawAtom(t,spec,NONE):
                        AtomEvaluatorCP4.evaluate(spec.mathSpec,hist.before(t),null,t);
                require(r.present,"MISSING");
                values.put("CP4:"+ids.get(k),new Value(new double[]{r.value},new boolean[]{true},in.issue(t-1),
                        in.openTime(t)-1,0,sha256("SCDEV_ATOM|"+in.inputHash+'|'+in.issue(t)+'|'+spec.specHash)));
            }
            return WorldFeatureComputationR974.rawTrainingRowCP11(program,in,t,q.protocol,values,Collections.emptyList(),NONE,atoms);
        }
        String run(int iteration,int order,boolean warm)throws Exception{
            List<Wire> log=new ArrayList<>(420);
            String startHash=sha256("CP12_FEATURE_PREFIX|"+q.task+'|'+q.protocol+'|'+q.input);
            String chain=startHash,lastStart=null;
            long previous=0;
            long reads=count("decodedRows"),reused=count("reusedRows"),verified=count("verifiedBlocks");
            long begin=System.nanoTime();int pages=0;
            for(int lo=0;lo<420;lo+=width){
                pages++;
                if(!log.isEmpty()){
                    // Recheck the newest complete page or the entire persisted prefix.
                    String prior=fast?lastStart:startHash;
                    for(int j=fast?lo-width:0;j<lo;j++){
                        Wire w=log.get(j);
                        if(fast)require(w.calculate(j).equals(w.hash),"PAGE_BYTES");
                        prior=sha256(prior+'|'+w.hash);previous++;
                    }
                    require(prior.equals(chain),"PREFIX_REPLAY");
                }
                lastStart=chain;
                int bytes=0;
                try(TrainingCasCP12.LockedFile f=TrainingCasCP12.open(root.toFile(),raw.inputHash,TrainingCasCP12.INPUT_SUFFIX);
                    InputStream stream=f.open();
                    DevelopmentInputCP9.Input in=fast?ScdevBlocksR24.partial(f,q,scan,blocks,files):
                        DevelopmentInputCP9.read(stream,f.bytes,f.hash,header,files);
                    DevelopmentProductionCP12.FeatureAtomHistoryR79 hist=
                        new DevelopmentProductionCP12.FeatureAtomHistoryR79(in,1,atoms)){
                    DevelopmentInputCP9.Split s=in.split(WARMUP);
                    DevelopmentProductionCP12.verifySeedRange(protocol,in,s);
                    for(int j=lo;j<Math.min(420,lo+width);j++){
                        int t=j<300?s.trainFirst+j:s.validationFirst+j-300;
                        Wire w=new Wire(j,row(in,t,hist));bytes+=w.payload.length;
                        require(bytes<=131072,"PAGE_SIZE");
                        log.add(w);chain=sha256(chain+'|'+w.hash);
                    }
                }
            }
            long featureNs=System.nanoTime()-begin;
            require(log.size()==420,"JOURNAL_SIZE");
            List<Row> rows=new ArrayList<>(420);
            String full=startHash;
            try(TrainingCasCP12.LockedFile f=TrainingCasCP12.open(root.toFile(),raw.inputHash,TrainingCasCP12.INPUT_SUFFIX);
                InputStream stream=f.open();
                DevelopmentInputCP9.Input in=DevelopmentInputCP9.read(stream,f.bytes,f.hash,header,files)){
                DevelopmentInputCP9.Split s=in.split(WARMUP);
                DevelopmentProductionCP12.verifySeedRange(protocol,in,s);
                for(int j=0;j<420;j++){
                    Wire w=log.get(j);int t=j<300?s.trainFirst+j:s.validationFirst+j-300;
                    require(w.issue.equals(in.issue(t))&&w.actual==in.actual(t,1)&&w.calculate(j).equals(w.hash),"REVIEW");
                    full=sha256(full+'|'+w.hash);
                    rows.add(DevelopmentProductionCP12.decode(w.issue,w.rawHash,w.actual,w.payload));
                }
            }
            require(full.equals(chain),"FINAL");
            double[] sd=new double[10];Arrays.fill(sd,1.0);
            Modern shape=new Modern(ModelKind.SOFTMAX_LINEAR,program.ast.family,20,10,0,300,61,q.validLast,
                    program.manifest.hash,Modern.normalizerHash(ids,new double[10],sd),program.manifest.graphHash,
                    "0".repeat(64),new double[10],sd,new double[Modern.expectedWeights(ModelKind.SOFTMAX_LINEAR,20,10,0)],
                    new int[0],new double[0],new int[0],new int[0],new double[0],Collections.emptyList());
            Dataset data=new Dataset(shape,q.protocol,q.input,ids,masks,rows,300);
            long numericNs=System.nanoTime()-begin;
            State state=start(data);String checkpoints="";int steps=0;
            while(!state.complete()){
                require(step(data,state),"FAILED_STEP");
                if(++steps%211==0||state.complete()){
                    byte[] saved=checkpoint(data,state);
                    checkpoints=sha256(checkpoints+'|'+TrainingCasCP12.hex(TrainingCasCP12.sha().digest(saved)));
                    if(fast)state=restore(data,saved);
                }
            }
            Model model=finish(data,state,q.protocol);
            long until=System.nanoTime()-begin;
            String aggregate=sha256(data.rowsHash+'|'+chain+'|'+checkpoints+'|'+model.hash()+'|'+state.orderedPredictionHash()
                    +'|'+state.validationHits()+'|'+state.validationCE()+'|'+state.validationBrier()+'|'+weightHashR24(model.modern().weights()));
            require(files.reuseR24()[0]==files.used()&&atoms.reuseR24()[0]==atoms.used(),"MEMORY_LEAK");
            if(iteration>0){
                Map<String,Object> m=fields("width",width,"pages",pages,"iteration",iteration,"arm",fast?"paged":"full",
                    "order",order,"cache",warm?"primed":"cold","source",raw.inputHash,"graph",program.ast.structuralHash,
                    "decoded",fast?count("decodedRows")-reads:pages*N,"cached",count("reusedRows")-reused,
                    "blockVerifications",count("verifiedBlocks")-verified,"reviews",previous,"finalReads",420,
                    "decodedFinal",N,"wire",chain,"checkpoints",checkpoints,"artifact",model.hash(),"aggregate",aggregate,
                    "featureNs",featureNs,"firstNumericNs",numericNs,"wallNs",until,"budgetUsed",files.used()+atoms.used());
                System.out.println(StrictCanonicalJson.writeContext(m));
            }
            return aggregate;
        }
    }
    public static void main(String[] args)throws Exception{
        initialize(args[0],System.in.readAllBytes());setup();
        String expected=new Arm(false,64).run(0,0,false);
        require(expected.equals(new Arm(true,64).run(0,0,false)),"CHECK_FAST");
        for(int width:new int[]{1,16,64})for(boolean warm:new boolean[]{false,true}){
            for(int i=1;i<=5;i++)for(int j=1;j<=2;j++){
                Arm current=new Arm((i+j)%2==1,width);
                if(warm)require(expected.equals(current.run(0,0,false)),"WARMUP");
                require(expected.equals(current.run(i,j,warm)),"RESULT");
            }
        }
    }
}
