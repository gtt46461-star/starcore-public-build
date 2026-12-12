package com.ethk3.novaonepro.r952;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Engineering-only comparison of the original CP4/CP9 numerical path
 * with the paged reader. Parameter variants are not new strategies.
 * Stdin is the manifest-verified stream from check_recorded24.py. */
public final class BatchReplayR24 {
    static final int N=501,WARMUP=80;
    static final AtomSpecCP4[] specs=new AtomSpecCP4[10];
    static final List<String> ids=new ArrayList<>();
    static final String NONE=sha256("CP12_NO_BOUND_FEATURES");
    static Path root;
    static DevelopmentInputCP9.Header header;
    static DevelopmentInputCP9.Receipt raw;
    static String manifest;
    static void require(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);}
    static String proof="";
    static void prepare(byte[] source)throws Exception{
        try(BufferedReader input=Files.newBufferedReader(Paths.get("app/src/main/assets/cp4_atom_registry.jsonl"))){
            for(String line;(line=input.readLine())!=null;){
                if(!line.contains("\"family\":\"FREQUENCY\"")||!line.contains("\"window\":80,")&&!line.contains("\"window\":80}"))continue;
                AtomSpecCP4 s=AtomSpecCP4.fromAssetLine(line);
                if(s.position==1&&s.regime.equals("ALL")&&s.mathSpec.w==80){
                    require(specs[s.mathSpec.digit]==null,"AMBIGUOUS_ATOM");specs[s.mathSpec.digit]=s;
                }
            }
        }
        StringBuilder graph=new StringBuilder();
        for(AtomSpecCP4 spec:specs){
            require(spec!=null,"MISSING_ATOM");String id="n"+ids.size();ids.add(id);
            graph.append('|').append(id).append('=').append(spec.atomId).append('/').append(spec.specHash);
        }
        manifest=sha256(graph.toString());
        BufferedReader in=new BufferedReader(new InputStreamReader(new ByteArrayInputStream(source),"UTF-8"));
        List<Models.Draw> draws=new ArrayList<>();long prior=0;
        StringBuilder clocks=new StringBuilder("ARCHIVE_173_FIRST_501_ONLY");
        for(String scope;(scope=in.readLine())!=null;){
            require(scope.matches("[a-f0-9]+"),"INPUT");
            for(int i=0;i<5000;i++){
                String line=in.readLine();
                if(!"173".equals(scope)||i>=N)continue;
                String[] f=line.split(" ");Models.Draw d=new Models.Draw();
                d.issue=f[0];d.openTime=Long.parseLong(f[1]);long observed=Long.parseLong(f[2]);
                require(prior<d.openTime&&observed>=d.openTime,"NOT_AVAILABLE");
                require(observed<=1795534258000L,"ORIGINAL_W05_DEVELOPMENT_CUTOFF");
                for(int j=0;j<10;j++)d.numbers[j]=Integer.parseInt(f[3+j]);
                require(d.isValid()&&(draws.isEmpty()||TargetIssueResolver.exact(draws.get(i-1).issue,d.issue).valid),"SOURCE");
                draws.add(d);prior=observed;clocks.append('|').append(line);
            }
        }
        require(draws.size()==N,"FIXTURE_SIZE");
        Map<String,Object> h=new TreeMap<>();
        h.put("revision","SCDEV1");h.put("game","PK10");h.put("build","R24-BENCH");
        h.put("scheduleRevision","ARCHIVE173");h.put("bindings",Collections.emptyList());
        h.put("sourceManifestHash",sha256(clocks.toString()));
        header=new DevelopmentInputCP9.Header(StrictCanonicalJson.writeContext(h));
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        raw=DevelopmentInputCP9.write(bytes,header,draws);
        Files.write(root.resolve(raw.inputHash+TrainingCasCP12.INPUT_SUFFIX),bytes.toByteArray(),StandardOpenOption.CREATE_NEW);
    }
    static final class Arm {
        final boolean paged;
        final MemoryBudgetCP4 atoms=new MemoryBudgetCP4(8L<<20),files=new MemoryBudgetCP4(8L<<20);
        long replayNs,fitNs,restoreN,totalSteps;
        final boolean check;
        Arm(boolean paged,boolean check){this.paged=paged;this.check=check;}
        String candidate(int i)throws Exception{
            long startNs=System.nanoTime();
            ModelKind kind=i%10==0?ModelKind.SOFTMAX_LINEAR:i%10==1?ModelKind.OVR_LOGISTIC:ModelKind.FIXED_GRAPH;
            CandidateAstR952.Family family=i%10==0?CandidateAstR952.Family.LINEAR:i%10==1?
                    CandidateAstR952.Family.LOGISTIC:CandidateAstR952.Family.FREQUENCY;
            int features=kind==ModelKind.FIXED_GRAPH?0:10;
            int width=features==0?10:20;
            String protocol=sha256("R24_BENCH_VARIANT|"+i+'|'+kind+'|'+raw.inputHash+'|'+manifest);
            List<Row> rows=new ArrayList<>(420);String last;
            try(TrainingCasCP12.LockedFile file=TrainingCasCP12.open(root.toFile(),raw.inputHash,TrainingCasCP12.INPUT_SUFFIX);
                    InputStream stream=file.open();
                    DevelopmentInputCP9.Input data=paged?DevelopmentInputCP9.fromVerifiedR24(file,header,files):
                            DevelopmentInputCP9.read(stream,file.bytes,file.hash,header,files);
                    DevelopmentProductionCP12.FeatureAtomHistoryR79 history=
                            new DevelopmentProductionCP12.FeatureAtomHistoryR79(data,1,atoms)){
                DevelopmentInputCP9.Split s=data.split(WARMUP);
                require(s.trainN==300&&s.trainEnd+1==s.validationFirst&&s.validationEnd==N,"BOUNDARY");
                last=data.issue(s.validationEnd-1);
                for(int j=0;j<420;j++){
                    int t=j<300?s.trainFirst+j:s.validationFirst+j-300;
                    double[] v=new double[10];boolean[] seen=new boolean[10];
                    StringBuilder rowKey=new StringBuilder(protocol).append('|').append(data.issue(t));
                    for(int k=0;k<10;k++){
                        AtomEvaluatorCP4.Result r=paged?history.rawAtom(t,specs[k],NONE):
                                AtomEvaluatorCP4.evaluate(specs[k].mathSpec,history.before(t),null,t);
                        require(r.present,"MISSING_ORDINARY_FREQUENCY");
                        // Fixed, predeclared smoothing variants share only raw evidence.
                        seen[k]=true;v[k]=(80*r.value+i/100.0)/(80+i/10.0);
                        rowKey.append('|').append(Double.doubleToLongBits(v[k]));
                    }
                    rows.add(new Row(data.issue(t),sha256(rowKey.toString()),v,seen,data.actual(t,1)));
                }
            }
            long trainNs=System.nanoTime();replayNs+=trainNs-startNs;
            double[] std=new double[features];Arrays.fill(std,1.0);
            Modern shape=new Modern(kind,family,width,features,0,300,61+i,last,manifest,protocol,protocol,NONE,
                    new double[features],std,new double[Modern.expectedWeights(kind,width,features,0)],
                    new int[0],new double[0],new int[0],new int[0],new double[0],Collections.emptyList());
            Dataset data=new Dataset(shape,protocol,raw.inputHash,features==0?Collections.emptyList():ids,
                    Collections.nCopies(features,"MASK"),rows,300);
            State s=start(data);int units=0;
            while(!s.complete()){
                require(step(data,s),"STEP");
                units++;
                if(check&&(units%37==0||s.complete())){
                    byte[] bytes=checkpoint(data,s);
                    proof=sha256(proof+'|'+i+'|'+units+'|'+TrainingCasCP12.hex(TrainingCasCP12.sha().digest(bytes)));
                    if(paged)s=restore(data,bytes);
                }else if(paged&&!check&&units%227==0){
                    s=restore(data,checkpoint(data,s));restoreN++;
                }
            }
            Model model=finish(data,s,protocol);
            String weights=weightHashR24(model.modern().weights());
            String digest=sha256(data.rowsHash+'|'+s.orderedPredictionHash()+'|'+model.hash()+'|'+weights+'|'
                    +s.validationHits()+'|'+s.validationCE()+'|'+s.validationBrier()+'|'+s.optimizerSteps()+'|'+s.selectedEpoch());
            totalSteps+=s.optimizerSteps();fitNs+=System.nanoTime()-trainNs;
            return digest;
        }
        String run(int n,int repetition,boolean warm,int order)throws Exception{
            if(warm)candidate(0); // shared atomic inputs only, no reused label/weights
            long[] prior=atoms.reuseR24(),priorIn=files.reuseR24();replayNs=fitNs=restoreN=totalSteps=0;
            long[] times=new long[n];StringBuilder digest=new StringBuilder();
            long started=System.nanoTime();
            for(int i=0;i<n;i++){
                long one=System.nanoTime();digest.append(candidate(i));
                times[i]=System.nanoTime()-one;
            }
            long elapsed=System.nanoTime()-started;String result=sha256(digest.toString());
            long[] counters=atoms.reuseR24(),inputs=files.reuseR24();
            long hits=counters[2]-prior[2],misses=paged?counters[3]-prior[3]:4200L*n;
            require(hits+misses==4200L*n,"UNACCOUNTED_SCALARS");
            require(counters[0]==atoms.used()&&inputs[0]==files.used(),"BUDGET_LEAK");
            Map<String,Object> record=new LinkedHashMap<>();
            record.put("n",n);record.put("repeat",repetition);record.put("order",order);
            record.put("entry",paged?"paged_resume":"original");record.put("cache",warm?"primed":"cold");
            record.put("aggregate",result);record.put("input",raw.inputHash);record.put("featureNs",replayNs);
            record.put("fitNs",fitNs);record.put("wallNs",elapsed);record.put("optimizerSteps",totalSteps);
            record.put("restores",restoreN);record.put("scalarHits",hits);record.put("scalarEvaluations",misses);
            record.put("fileHits",inputs[2]-priorIn[2]);record.put("recomputedRows",misses/10);
            record.put("atomRetainedBytes",atoms.used());record.put("inputRetainedBytes",files.used());
            List<Long> ns=new ArrayList<>();for(long t:times)ns.add(t);
            record.put("candidateNs",ns);record.put("writerWaitNs",null);
            if(repetition>0)System.out.println(StrictCanonicalJson.writeContext(record));
            return result;
        }
    }
    public static String initialize(String where,byte[] bytes)throws Exception{
        root=Files.createDirectory(Paths.get(where));
        prepare(bytes);
        return DevelopmentTrainerCP9.class.getProtectionDomain().getCodeSource().getLocation().toString();
    }
    public static String runArm(boolean modern,int n,int round,boolean warm,int order)throws Exception{
        return new Arm(modern,round<0).run(n,round,warm,order);
    }
    public static String checkpoints(){return proof;}
    public static void main(String[] args)throws Exception{
        byte[] verified=System.in.readAllBytes();
        List<java.net.URL> cp=new ArrayList<>();
        cp.add(Paths.get(args[1]).toUri().toURL());
        for(String path:System.getProperty("java.class.path").split(File.pathSeparator))
            cp.add(Paths.get(path).toUri().toURL());
        try(java.net.URLClassLoader isolated=new java.net.URLClassLoader(cp.toArray(new java.net.URL[0]),
                ClassLoader.getPlatformClassLoader())){
            Class<?> baseline=Class.forName(BatchReplayR24.class.getName(),true,isolated);
            String loaded=(String)baseline.getMethod("initialize",String.class,byte[].class)
                    .invoke(null,args[0]+"/old",verified);
            String current=initialize(args[0]+"/new",verified);
            require(!loaded.equals(current)&&Files.isSameFile(Paths.get(new java.net.URI(loaded)),Paths.get(args[1])),
                    "REFERENCE_TRAINER_NOT_ISOLATED");
            java.lang.reflect.Method original=baseline.getMethod("runArm",boolean.class,int.class,int.class,boolean.class,int.class);
            String first=(String)original.invoke(null,false,10,-1,false,0);
            String resumed=runArm(true,10,-1,false,1);
            require(first.equals(resumed)&&!proof.isEmpty()&&proof.equals(baseline.getMethod("checkpoints").invoke(null)),
                    "CHECKPOINT_OR_MODEL_DRIFT");
            System.err.println("MATCHED_CHECKPOINTS_AND_PREDICTIONS "+proof+" "+resumed);
            // Symmetric JIT warmup before the five measured pairs. Arm state
            // and the application cache are re-created on every measured run.
            for(int step=0;step<6;step++){
                original.invoke(null,false,10,0,false,0);runArm(true,10,0,false,0);
            }
            for(int n:new int[]{1,10,100})for(boolean warm:new boolean[]{false,true}){
                String expected=null;
                for(int repeat=1;repeat<=5;repeat++)for(int order=0;order<2;order++){
                    boolean paged=(repeat+order)%2==0;
                    String result=paged?runArm(true,n,repeat,warm,order+1):
                            (String)original.invoke(null,false,n,repeat,warm,order+1);
                    if(expected==null)expected=result;
                    require(expected.equals(result),"DIVERGENT_OUTPUT");
                }
            }
        }
    }
}
