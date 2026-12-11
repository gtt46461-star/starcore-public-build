package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;

/** Isolated fixture. The only forecast target has no draw row. */
public final class CompilerPathProbe {
    static Method method(Class<?> owner, String name, Class<?>... args) throws Exception {
        Method m=owner.getDeclaredMethod(name,args);
        m.setAccessible(true);
        return m;
    }
    static Object field(Object o,String name) throws Exception {
        Field f=o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o);
    }
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    interface Case {void run() throws Exception;}
    static void reject(String reason,Case test) throws Exception {
        try { test.run(); }
        catch(IllegalArgumentException | IllegalStateException ex) {
            if(reason.equals(ex.getMessage()))return;
            throw ex;
        }
        throw new AssertionError("expected "+reason);
    }
    @SuppressWarnings("unchecked")
    static CandidateAstR952 candidate(List<AtomSpecCP4> specs) throws Exception {
        Class<?> factory=ModernFamilyFactoryCP12.class;
        Class<?> builder=Class.forName(factory.getName()+"$Builder");
        Constructor<?> ctor=builder.getDeclaredConstructor(List.class,int.class);
        ctor.setAccessible(true);
        Object b=ctor.newInstance(specs,3);
        Method atom=method(builder,"atom",String.class,Map.class);
        String fast=(String)atom.invoke(b,"FREQUENCY",Map.of("window",20,"digit",0));
        String slow=(String)atom.invoke(b,"FREQUENCY",Map.of("window",120,"digit",0));
        String entropy=(String)atom.invoke(b,"ENTROPY",Map.of("window",20));
        Method node=method(builder,"node",String.class,String.class,List.class,double[].class);
        String spread=(String)node.invoke(b,"SUBTRACT","DOUBLE",List.of(fast,slow),new double[0]);
        String cross=(String)node.invoke(b,"MULTIPLY","DOUBLE",List.of(spread,entropy),new double[0]);
        Map<String,Object> root=(Map<String,Object>)method(factory,"base",CandidateAstR952.Family.class,
            int.class,String.class,List.class,List.class,String.class,int.class,List.class).invoke(null,
            CandidateAstR952.Family.LINEAR,3,"SOFTMAX_LINEAR",field(b,"nodes"),List.of(spread,entropy,cross),"@MODEL",6,List.of());
        method(factory,"finishManifest",Map.class,List.class,List.class).invoke(null,root,specs,List.of());
        CandidateAstR952 ast=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(root));
        root.put("inputDimension",5);
        reject("AST3_FEATURE_DIMENSION",()->CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(root)));
        return ast;
    }
    static List<Models.Draw> observations() {
        List<Models.Draw> out=new ArrayList<>(); String issue="202601010001";
        Random random=new Random(3409);
        for(int i=0;i<541;i++){
            Models.Draw row=new Models.Draw();row.issue=issue;row.openTime=1767225600000L+60000L*i;row.fetchTime=row.openTime;
            for(int p=0;p<10;p++)row.numbers[p]=p+1;
            for(int p=9;p>0;p--){int j=random.nextInt(p+1),tmp=row.numbers[p];row.numbers[p]=row.numbers[j];row.numbers[j]=tmp;}
            out.add(row);issue=TargetIssueResolver.next(issue).targetIssue;
        }
        return out;
    }
    static Cursor projected(Object... columns) {
        return (Cursor)Proxy.newProxyInstance(Cursor.class.getClassLoader(),new Class<?>[]{Cursor.class},
            (proxy,m,args)->{if(!Set.of("getString","getInt","getLong").contains(m.getName()))
                                 throw new AssertionError("unexpected projected column "+m);
                              return columns[(int)args[0]];});
    }
    static CandidateCompilerR952.Modern shape(CandidateAstR952 ast,DevelopmentInputCP9.Input in,
            DevelopmentInputCP9.Split split,DevelopmentProductionCP12.PreparedProtocol stored)throws Exception {
        Cursor cursor=projected(ast.canonical,stored.protocolJson,in.issue(split.validationFirst),in.issue(split.validationEnd-1),
                               split.trainN,in.byteCount,stored.seed);
        DevelopmentProductionCP12.Protocol protocol=new DevelopmentProductionCP12.Protocol(cursor);
        return (CandidateCompilerR952.Modern)method(DevelopmentProductionCP12.class,"shape",CandidateAstR952.class,
            DevelopmentProductionCP12.Protocol.class).invoke(null,ast,protocol);
    }
    static DevelopmentProductionCP12.PreparedProtocol prepare(CandidateAstR952 ast,TrainingCasCP12.LockedFile file,
            DevelopmentInputCP9.Header header,DevelopmentInputCP9.Input input) throws Exception {
        Constructor<DevelopmentProductionCP12.PreparedProtocol> ctor=DevelopmentProductionCP12.PreparedProtocol.class.getDeclaredConstructor(
            CandidateAstR952.class,String.class,String.class,String.class,TrainingCasCP12.LockedFile.class,
            DevelopmentInputCP9.Header.class,DevelopmentInputCP9.Input.class,List.class,long.class,String.class,List.class);
        ctor.setAccessible(true);
        String last=input.issue(input.rowCount()-1);
        return ctor.newInstance(ast,"host-recipe","host-action",TargetIssueResolver.next(last).targetIssue,file,
            header,input,List.of(),1L,last,List.of());
    }
    static double[] reference(List<Models.Draw> history,int index) {
        int[] counts=new int[10];int slow=0;
        for(int i=index-120;i<index;i++){
            int digit=history.get(i).numbers[2]-1;
            if(digit==0)slow++;
            if(i>=index-20)counts[digit]++;
        }
        double h=0;for(int n:counts)if(n>0){double p=n/20.0;h-=p*Math.log(p);}
        double delta=counts[0]/20.0-slow/120.0;
        return new double[]{delta,h,delta*h};
    }
    static void close(double[] expected,double[] actual){
        check(expected.length==actual.length,"dimension");
        for(int i=0;i<actual.length;i++)check(Double.isFinite(actual[i])&&Math.abs(expected[i]-actual[i])<1e-11,"feature "+i);
    }
    @SuppressWarnings("unchecked")
    static CandidateCompilerR952.Model train(CandidateCompilerR952.Program p,DevelopmentInputCP9.Input in,
                                              List<Models.Draw> history,MemoryBudgetCP4 memory,DevelopmentProductionCP12.PreparedProtocol stored) throws Exception {
        DevelopmentInputCP9.Split split=in.split(p.manifest.requiredHistory);
        check(split.trainFirst==120&&split.trainEnd==420&&split.embargo==420&&split.validationFirst==421&&split.validationEnd==541,"split");
        stored.requireOpen(); String protocol=stored.protocolHash;
        List<DevelopmentTrainerCP9.Row> rows=new ArrayList<>();
        Method atoms=method(DevelopmentProductionCP12.class,"dataAtoms",CandidateCompilerR952.Program.class,
            DevelopmentInputCP9.Input.class,int.class,HistoricalTrainingReceiptCP12.Row.class,DevelopmentProductionCP12.FeatureAtomHistoryR79.class);
        try(DevelopmentProductionCP12.FeatureAtomHistoryR79 cache=new DevelopmentProductionCP12.FeatureAtomHistoryR79(in,3,memory)){
            for(int i=split.trainFirst;i<split.validationEnd;i++){
                if(i==split.embargo)continue;
                HistoricalTrainingReceiptCP12.Row bound=HistoricalTrainingReceiptCP12.readFor(null,p,Map.of(),in.issue(i),in.openTime(i));
                Map<String,Value> values=(Map<String,Value>)atoms.invoke(null,p,in,i,bound,cache);
                DevelopmentTrainerCP9.Row row=WorldFeatureComputationR974.rawTrainingRowCP11(p,in,i,protocol,values,bound.experts,bound.hash,memory);
                close(reference(history,i),row.valuesCopy());
                check(Arrays.equals(row.presentCopy(),new boolean[]{true,true,true}),"presence");
                rows.add(row);
            }
        }
        DevelopmentTrainerCP9.Dataset d=new DevelopmentTrainerCP9.Dataset(shape(p.ast,in,split,stored),protocol,in.inputHash,
            p.manifest.orderedFeatureIds,p.manifest.missingPolicyPerFeature,rows,split.trainN);
        DevelopmentTrainerCP9.State state=DevelopmentTrainerCP9.start(d);
        int operations=0;
        while(!state.complete()) {
            DevelopmentTrainerCP9.step(d,state);operations++;
            if(operations==315)state=DevelopmentTrainerCP9.restore(d,DevelopmentTrainerCP9.checkpoint(d,state));
            check(operations<1_000_000,"training must finish");
        }
        check(state.optimizerSteps()==150&&state.executedEpochs()==15&&state.normalizerCount(0)==300,"pinned fixture training");
        Constructor<ResearchTaskQueueR967.Lease> lease=ResearchTaskQueueR967.Lease.class.getDeclaredConstructor(Cursor.class,long.class);
        lease.setAccessible(true);
        ResearchTaskQueueR967.Lease task=lease.newInstance(projected("host-task","TRAIN_CANDIDATE",stored.candidateId,stored.registeredIssue,
            protocol,in.inputHash,stored.actionId,"",0L),1L);
        byte[] complete=DevelopmentTrainerCP9.checkpoint(d,state);
        try(ResearchTrainingHookRegistryR952.PreparedNumericsCP9 numeric=ResearchTrainingHookRegistryR952.prepareNumericsCP9(
                d,complete,Long.MAX_VALUE,memory)) {
            ResearchTrainingHookRegistryR952.DevelopmentBatchCP11 batch=ResearchTrainingHookRegistryR952.candidateBatchCP11(task,p.ast,numeric,
                "",0,in.issue(split.validationFirst),in.issue(split.validationEnd-1));
            CandidateCompilerR952.Model model=CandidateCompilerR952.Model.parse(batch.modelPayload);
            check(batch.complete&&model.hash().equals(batch.modelHash)&&V51ChecksumEngine.sha256(batch.receiptJson).equals(batch.receiptHash)
                    &&V51ChecksumEngine.sha256(batch.validationJson).equals(batch.validationHash),"development receipt and replay");
            check(batch.receiptHash.equals("8e89008b1ec87700db0abf325ed9c1ae893777904e6e103d0d24c2f200899df2")
                &&model.hash().equals("2fd78bc124d384c5abf084d9aa5c2647098c85e7bb9174427d6b9a5956519dca"),"pinned model fixture");
            System.out.println("input="+in.inputHash+" protocol="+protocol+" receipt="+batch.receiptHash);
            System.out.println("trainRows=300 embargo=1 validationRows=120 updates="+state.optimizerSteps()+" epochs="+state.executedEpochs()+" replayedCheckpoint=315");
            System.out.println("model="+model.hash()+" validationTape="+state.orderedPredictionHash());
            return model;
        }
    }
    static void forecast(CandidateCompilerR952.Program prog,CandidateCompilerR952.Model model,List<Models.Draw> past,
                         MemoryBudgetCP4 budget)throws Exception {
        String target=TargetIssueResolver.next(past.get(past.size()-1).issue).targetIssue;
        List<Models.Draw> support=past.subList(past.size()-120,past.size());
        PITSnapshotContractR952 pit=(PITSnapshotContractR952)method(PITSnapshotContractR952.class,"prepare",String.class,List.class,
            String.class).invoke(null,target,support,null);
        long at=support.get(119).openTime+1000;Map<String,Value> values=new TreeMap<>();
        try(AtomWindowCP4 window=new AtomWindowCP4(budget)){
            for(int i=0;i<support.size();i++)window.append(i,support.get(i).numbers[2]-1);
            for(NodeSpec n:prog.ast.graphSpec.nodes)if(n.kind==NodeKind.ATOM){
                AtomSpecCP4 s=prog.specById(n.source);
                AtomEvaluatorCP4.Result a=AtomEvaluatorCP4.evaluate(s.mathSpec,window,null,support.size());
                check(a.present,"predraw atom");
                String hash=V51ChecksumEngine.sha256("fixture-prior|"+pit.snapshotHash+"|"+s.specHash);
                values.put(n.qualifiedId(),new Value(new double[]{a.value},new boolean[]{true},pit.lastIssue,at,0,hash));
            }
        }
        String freeze=V51ChecksumEngine.sha256("fixture-frozen|"+model.hash());
        reject("AST3_CONTEXT_REQUIRED",()->CandidateSandboxR952.execute(prog,pit,model));
        Map<String,Value> late=new TreeMap<>(values);
        String key=late.keySet().iterator().next(); Value original=late.get(key);
        late.put(key,new Value(original.valuesCopy(),original.maskCopy(),target,at,0,original.sourceHash));
        reject("FROZEN_ATOM_PIT",()->FrozenGraphContextCP4.fromCaptured(prog,model,pit,freeze,at,late,List.of(),Map.of(),budget));
        PITSnapshotContractR952 early=(PITSnapshotContractR952)method(PITSnapshotContractR952.class,"prepare",String.class,List.class,
            String.class).invoke(null,model.modern().trainedUntil,past.subList(past.size()-121,past.size()-1),null);
        reject("MODEL_TRAINED_AFTER_TARGET",()->FrozenGraphContextCP4.fromCaptured(prog,model,early,freeze,at,values,List.of(),Map.of(),budget));
        try(FrozenGraphContextCP4 frozen=FrozenGraphContextCP4.fromCaptured(prog,model,pit,freeze,at,values,List.of(),Map.of(),budget);
            FrozenGraphContextCP4 replay=FrozenGraphContextCP4.fromRecipe(frozen.canonicalJson(),frozen.contextHash,prog.ast,pit,model,budget)){
            CandidateSandboxR952.Prediction pred=CandidateSandboxR952.execute(prog,pit,model,frozen);
            CandidateSandboxR952.Prediction again=CandidateSandboxR952.execute(prog,pit,model,replay);
            check(pred.mask==again.mask&&pred.features.equals(again.features)&&Arrays.equals(pred.probabilities(),again.probabilities()),"replay");
            double[] expected=reference(past,past.size()),actual=pred.computation.values();
            double[] means=model.modern().means(),std=model.modern().standardDeviations();
            for(int i=0;i<3;i++)expected[i]=(expected[i]-means[i])/std[i];
            close(new double[]{expected[0],expected[1],expected[2],1,1,1},actual);
            Object scored=method(FrozenCandidateAdapterR958.class,"score",CandidateAstR952.class,CandidateCompilerR952.Model.class,
                PITSnapshotContractR952.class,FrozenGraphContextCP4.class,boolean.class).invoke(null,prog.ast,model,pit,frozen,true);
            double[] scores=(double[])field(scored,"scores");int best=(int)field(scored,"ordinal");
            K3ActionSpaceEngine.ActionIdentity a=K3ActionSpaceEngine.enumerateIdentityUniverse()[best];
            check(scores.length==1200&&best==293&&a.position==3&&a.n1==2&&a.n2==5&&a.n3==10&&AppConfig.buildK3Mask(a.n1,a.n2,a.n3)==pred.mask,"full action rank");
            CandidateExecutionAuditR932.Proof proof=(CandidateExecutionAuditR932.Proof)field(scored,"proof");
            check(proof.selectedOrdinal==best&&proof.maxError==0&&proof.scoreHash.matches("[0-9a-f]{64}"),"action replay proof");
            System.out.println("scoreHash="+proof.scoreHash+" rankingHash="+proof.rankingHash+" maxReplayError="+proof.maxError);
            check(Integer.bitCount(pred.mask)==3&&Arrays.stream(pred.probabilities()).allMatch(x->Double.isFinite(x)&&x>0),"K3");
            System.out.println("unseenTarget="+target+" K3="+a.n1+","+a.n2+","+a.n3+" actionOrdinal="+best+" actionCount="+scores.length+" replay=true");
        }
    }
    public static void main(String[] args)throws Exception {
        List<AtomSpecCP4> specs=new ArrayList<>();
        for(String row:Files.readAllLines(Path.of(args[0])))specs.add(AtomSpecCP4.fromAssetLine(row));
        CandidateAstR952 ast=candidate(specs);
        CandidateCompilerR952.Program program=CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,specs);
        reject("UNKNOWN_ATOM",()->CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,specs.subList(0,2)));
        check(program.manifest.requiredHistory==120&&program.ast.graphSpec.inputDimension==6,"contract");
        System.out.println("ast="+ast.structuralHash+" manifest="+program.manifest.hash+" program="+program.codeHash);
        List<Models.Draw> past=observations();
        Map<String,Object> header=Map.of("revision","SCDEV1","game","PK10","build",AppConfig.VERSION_NAME,
            "sourceManifestHash",V51ChecksumEngine.sha256("fixture-seed-3409"),"scheduleRevision","TARGET_ISSUE_RESOLVER_R980","bindings",List.of());
        DevelopmentInputCP9.Header h=new DevelopmentInputCP9.Header(StrictCanonicalJson.writeContext(header));
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DevelopmentInputCP9.Receipt receipt=DevelopmentInputCP9.write(bytes,h,past);
        MemoryBudgetCP4 memory=new MemoryBudgetCP4(16L<<20);
        Path cas=Path.of(args[1]); Files.createDirectories(cas);
        Files.write(cas.resolve(receipt.inputHash+TrainingCasCP12.INPUT_SUFFIX),bytes.toByteArray());
        try(TrainingCasCP12.LockedFile file=TrainingCasCP12.open(cas.toFile(),receipt.inputHash,TrainingCasCP12.INPUT_SUFFIX);
            InputStream stream=file.open();
            DevelopmentInputCP9.Input in=DevelopmentInputCP9.read(stream,receipt.byteCount,receipt.inputHash,h,memory);
            DevelopmentProductionCP12.PreparedProtocol prepared=prepare(ast,file,h,in)){
            forecast(program,train(program,in,past,memory,prepared),past,memory);
        }
        check(memory.used()==0,"memory release");
        System.out.println("rejects=AST3_FEATURE_DIMENSION,UNKNOWN_ATOM,AST3_CONTEXT_REQUIRED,FROZEN_ATOM_PIT,MODEL_TRAINED_AFTER_TARGET");
    }
}
