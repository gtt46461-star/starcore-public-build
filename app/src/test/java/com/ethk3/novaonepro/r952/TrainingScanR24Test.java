package com.ethk3.novaonepro.r952;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.r952.TrainingScanR24.*;
import java.io.*;
import java.util.*;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public final class TrainingScanR24Test {
    private Request request;
    private byte[] raw;
    private final Map<String,Object> protocol=new TreeMap<>();
    private static String hash(String s){return V51ChecksumEngine.sha256(s);}
    private static final int ROWS=687;
    @Before public void create()throws Exception{
        Map<String,Object> header=new TreeMap<>();
        header.put("revision","SCDEV1");header.put("game","PK10");header.put("build","test");
        header.put("scheduleRevision","fixture");header.put("bindings",Collections.emptyList());
        header.put("sourceManifestHash",hash("isolated"));
        DevelopmentInputCP9.Header expected=new DevelopmentInputCP9.Header(StrictCanonicalJson.writeContext(header));
        List<Models.Draw> draws=new ArrayList<>();
        long start=TargetIssueResolver.sequenceOrdinalSU1("202611260001");
        for(int i=0;i<ROWS;i++){
            Models.Draw draw=new Models.Draw();
            draw.issue=TargetIssueResolver.fromSequenceOrdinalSU1(start+i);draw.openTime=1780000000000L+i*60000;
            for(int j=0;j<10;j++)draw.numbers[j]=(i+j)%10+1;
            draws.add(draw);
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        DevelopmentInputCP9.Receipt r=DevelopmentInputCP9.write(out,expected,draws);
        raw=out.toByteArray();
        DevelopmentInputCP9.Split s=DevelopmentInputCP9.splitR24(ROWS,20);
        protocol.put("header",expected.canonical);protocol.put("inputHash",r.inputHash);
        protocol.put("trainFirst",draws.get(s.trainFirst).issue);protocol.put("trainLast",draws.get(s.trainEnd-1).issue);
        protocol.put("validationFirst",draws.get(s.validationFirst).issue);protocol.put("validationLast",draws.get(s.validationEnd-1).issue);
        request=new Request(hash("test task"),r.inputHash,hash(StrictCanonicalJson.writeContext(protocol)),r.byteCount,20,s.trainN,protocol);
    }
    private static Progress next(Request q,byte[] data,Progress p)throws IOException{
        ByteArrayInputStream stream=new ByteArrayInputStream(data);
        assertEquals(p.offset,stream.skip(p.offset));
        return TrainingScanR24.read(stream,q,p,Long.MAX_VALUE);
    }
    @Test public void boundedRawReadsKeepEveryApplicableAtomIdenticalToFullPrefix()throws Exception{
        java.nio.file.Path path=java.nio.file.Paths.get("src/main/assets/cp4_atom_registry.jsonl");
        if(!java.nio.file.Files.exists(path))path=java.nio.file.Paths.get("app").resolve(path);
        Set<String> seen=new HashSet<>();List<AtomSpecCP4> specs=new ArrayList<>();
        try(BufferedReader reader=java.nio.file.Files.newBufferedReader(path)){
            for(String s;(s=reader.readLine())!=null;){
                if(!s.contains("\"position\":1,"))continue;
                AtomSpecCP4 spec=AtomSpecCP4.fromAssetLine(s);
                if(spec.requiresSummary||spec.requiresBinding||spec.minimumHistory>500||!seen.add(spec.family))continue;
                specs.add(spec);
            }
        }
        assertTrue(seen.toString(),seen.size()>=20);assertTrue(seen.contains("OMISSION"));
        specs.sort(Comparator.comparingInt(v->v.family.startsWith("OMISSION")?5000:v.minimumHistory));
        MemoryBudgetCP4 mem=new MemoryBudgetCP4(8L<<20);
        try(DevelopmentInputCP9.Input data=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),raw.length,
                request.input,request.header,mem);
            DevelopmentProductionCP12.FeatureAtomHistoryR79 clipped=new DevelopmentProductionCP12.FeatureAtomHistoryR79(data,1,mem);
            AtomWindowCP4 full=new AtomWindowCP4(mem)){
            for(int i=0;i<ROWS;i++){
                if(i>=503&&i%13==0)for(AtomSpecCP4 spec:specs){
                    AtomEvaluatorCP4.Result expected=AtomEvaluatorCP4.evaluate(spec.mathSpec,full,null,i);
                    AtomEvaluatorCP4.Result actual=clipped.rawAtom(i,spec,ReplayAtomR24.EMPTY_RECEIPT);
                    assertEquals(spec.family,expected.present,actual.present);
                    assertEquals(spec.family,expected.reason,actual.reason);
                    assertEquals(spec.family,Double.doubleToLongBits(expected.value),Double.doubleToLongBits(actual.value));
                }
                full.append(i,data.actual(i,1)-1);
            }
        }
        System.out.println("R24_SCDEV_SOURCES families="+seen.size()+" original=FULL_PREFIX bounded=BIT_IDENTICAL");
        mem.trimReusableR24();assertEquals(0,mem.used());
    }
    @Test public void lazySlicesAreIdenticalAndVerifyEveryByteBeforeReuse()throws Exception{
        Progress p=Progress.start(request);
        List<ScdevBlocksR24.Block> blocks=new ArrayList<>();
        while(!p.complete()){
            p=next(request,raw,p);
            blocks.add(p.block);
        }
        final Progress last=p;
        assertEquals(6,blocks.size());
        assertTrue(ScdevBlocksR24.contiguous(request,last,blocks));
        List<ScdevBlocksR24.Block> hole=new ArrayList<>(blocks);hole.remove(2);
        assertFalse(ScdevBlocksR24.contiguous(request,last,hole));
        List<ScdevBlocksR24.Block> duplicated=new ArrayList<>(blocks);duplicated.add(2,blocks.get(1));
        assertThrows(IllegalArgumentException.class,()->ScdevBlocksR24.contiguous(request,last,duplicated));
        java.nio.file.Path root=java.nio.file.Files.createTempDirectory("training-blocks");
        java.nio.file.Path source=root.resolve(request.input+TrainingCasCP12.INPUT_SUFFIX);
        java.nio.file.Files.write(source,raw);
        MemoryBudgetCP4 budget=new MemoryBudgetCP4(8L<<20);
        try(TrainingCasCP12.LockedFile file=TrainingCasCP12.open(root.toFile(),request.input,TrainingCasCP12.INPUT_SUFFIX);
            DevelopmentInputCP9.Input reference=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),raw.length,request.input,request.header,budget)){
            for(int round=0;round<2;round++){
                long before=((Number)ScdevBlocksR24.statistics().get("verifiedBlocks")).longValue();
                try(DevelopmentInputCP9.Input data=ScdevBlocksR24.partial(file,request,last,blocks,budget)){
                    assertEquals(reference.issue(409),data.issue(409));
                    assertEquals(reference.actual(409,10),data.actual(409,10));
                    assertEquals(before+1,ScdevBlocksR24.statistics().get("verifiedBlocks"));
                    for(int i=ROWS-1;i>=0;i--){
                        assertEquals(reference.issue(i),data.issue(i));
                        assertEquals(reference.openTime(i),data.openTime(i));
                        for(int k=1;k<=10;k++)assertEquals(reference.actual(i,k),data.actual(i,k));
                    }
                    assertEquals(before+6,ScdevBlocksR24.statistics().get("verifiedBlocks"));
                    assertEquals(reference.split(20).trainN,data.split(20).trainN);
                    DevelopmentProductionCP12.verifySeedRange(protocol,data,data.split(20));
                    assertEquals(reference.issue(482),data.historyBefore(483,32).get(31).issue);
                }
            }
            byte[] altered=raw.clone();altered[(int)blocks.get(3).begin+15]^=1;
            java.nio.file.Files.write(source,altered);
            try(DevelopmentInputCP9.Input data=ScdevBlocksR24.partial(file,request,last,blocks,budget)){
                assertThrows(IllegalArgumentException.class,()->data.actual(409,2));
            }
            assertThrows(IllegalArgumentException.class,()->TrainingCasCP12.open(root.toFile(),request.input,TrainingCasCP12.INPUT_SUFFIX));
        }finally{
            java.nio.file.Files.deleteIfExists(source);java.nio.file.Files.deleteIfExists(root.resolve("publication.lock"));
            java.nio.file.Files.deleteIfExists(root);
        }
        budget.trimReusableR24();assertEquals(0,budget.used());
    }
    @Test public void everyCheckpointRestartsWithoutReReadingThePrefix()throws IOException{
        Progress p=Progress.start(request);
        assertSame(p,TrainingScanR24.read(new ByteArrayInputStream(raw),request,p,0));
        int pages=0;
        while(!p.complete()){
            Progress n=next(request,raw,p);
            assertTrue(n.rows>p.rows&&n.rows<=p.rows+128&&n.offset>p.offset);
            p=new Progress(request,n.count,n.rows,n.offset,n.prior,n.time,n.checkpoint());pages++;
            assertEquals(n.hash,p.hash);
        }
        assertEquals(6,pages);assertEquals(ROWS,p.rows);assertEquals(raw.length,p.offset);
        MemoryBudgetCP4 mem=new MemoryBudgetCP4(DevelopmentInputCP9.RETAINED_BUDGET);
        try(DevelopmentInputCP9.Input full=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),
                raw.length,request.input,request.header,mem)){
            assertEquals(full.rowCount(),p.rows);assertEquals(full.issue(ROWS-1),p.prior);
            assertEquals(full.openTime(ROWS-1),p.time);
        }
        assertEquals(0,mem.used());
    }
    @Test public void tamperedStateRowsTailOrLengthAreRefused()throws IOException{
        Progress first=next(request,raw,Progress.start(request));
        byte[] invalid=first.checkpoint();invalid[0]^=1;
        assertThrows(IllegalArgumentException.class,()->new Progress(request,first.count,first.rows,
                first.offset,first.prior,first.time,invalid));
        for(int offset:new int[]{(int)first.offset+12,(int)first.offset+30,raw.length-1}){
            byte[] bad=raw.clone();bad[offset]^=1;
            assertThrows(IllegalArgumentException.class,()->finish(bad,first));
        }
        assertThrows(IOException.class,()->finish(Arrays.copyOf(raw,raw.length-1),first));
        assertThrows(IllegalArgumentException.class,()->finish(Arrays.copyOf(raw,raw.length+1),first));
        protocol.put("validationFirst","202611260001");
        Request wrong=new Request(request.task,request.input,hash(StrictCanonicalJson.writeContext(protocol)),
                request.bytes,20,request.trainN,protocol);
        assertThrows(IllegalArgumentException.class,()->{
            Progress p=Progress.start(wrong);while(!p.complete())p=next(wrong,raw,p);
        });
    }
    private void finish(byte[] b,Progress p)throws IOException{while(!p.complete())p=next(request,b,p);}

    private AtomSpecCP4 firstAtom()throws Exception{
        java.nio.file.Path path=java.nio.file.Paths.get("src/main/assets/cp4_atom_registry.jsonl");
        if(!java.nio.file.Files.exists(path))path=java.nio.file.Paths.get("app").resolve(path);
        try(BufferedReader reader=java.nio.file.Files.newBufferedReader(path)){
            return AtomSpecCP4.fromAssetLine(reader.readLine());
        }
    }
    @Test public void immutableSourceReopensForTwoConsumersThenRejectsChangedBytes()throws Exception{
        java.nio.file.Path root=java.nio.file.Files.createTempDirectory("replay-pages");
        java.nio.file.Path source=root.resolve(request.input+TrainingCasCP12.INPUT_SUFFIX);
        java.nio.file.Files.write(source,raw);
        MemoryBudgetCP4 memory=new MemoryBudgetCP4(8L<<20);
        MemoryBudgetCP4 atoms=new MemoryBudgetCP4(8L<<20);
        AtomSpecCP4 spec=firstAtom();
        double[] expected=new double[80];
        String bound=hash("CP12_NO_BOUND_FEATURES");
        try{
            for(int pass=0;pass<2;pass++){
                try(TrainingCasCP12.LockedFile file=TrainingCasCP12.open(root.toFile(),request.input,TrainingCasCP12.INPUT_SUFFIX);
                        DevelopmentInputCP9.Input data=DevelopmentInputCP9.fromVerifiedR24(file,request.header,memory);
                        DevelopmentProductionCP12.FeatureAtomHistoryR79 history=new DevelopmentProductionCP12.FeatureAtomHistoryR79(data,1,atoms);
                        DevelopmentProductionCP12.FeatureAtomHistoryR79 uncached=new DevelopmentProductionCP12.FeatureAtomHistoryR79(data,1,atoms)){
                    for(int i=25;i<105;i++){
                        AtomEvaluatorCP4.Result direct=AtomEvaluatorCP4.evaluate(spec.mathSpec,uncached.before(i),null,i);
                        AtomEvaluatorCP4.Result reused=history.rawAtom(i,spec,bound);
                        assertEquals(direct.present,reused.present);assertEquals(direct.value,reused.value,0);
                        if(pass==0)expected[i-25]=reused.value;else assertEquals(expected[i-25],reused.value,0);
                    }
                    assertNotEquals(ReplayAtomR24.key(data,60,1,spec,bound),ReplayAtomR24.key(data,60,1,spec,hash("other teacher")));
                    assertNotEquals(ReplayAtomR24.key(data,60,1,spec,bound),ReplayAtomR24.key(data,60,1,spec,bound,TrainingEvidenceR24.ROLL));
                    assertThrows(IllegalArgumentException.class,()->ReplayAtomR24.key(data,60,1,spec,bound,"LIVE"));
                    assertThrows(IllegalArgumentException.class,()->ReplayAtomR24.key(data,60,2,spec,bound));
                }
            }
            assertEquals(80,atoms.reuseR24()[2]);assertEquals(1,memory.reuseR24()[2]);
            try(TrainingCasCP12.LockedFile file=TrainingCasCP12.open(root.toFile(),request.input,TrainingCasCP12.INPUT_SUFFIX)){
                DevelopmentInputCP9.Header other=new DevelopmentInputCP9.Header(request.header.canonical.replace("fixture","edited"));
                assertThrows(IllegalArgumentException.class,()->DevelopmentInputCP9.fromVerifiedR24(file,other,memory));
            }
            byte[] changed=raw.clone();changed[changed.length-100]^=7;
            java.nio.file.Files.write(source,changed);
            assertThrows(IllegalArgumentException.class,()->TrainingCasCP12.open(root.toFile(),request.input,TrainingCasCP12.INPUT_SUFFIX));
            try(MemoryBudgetCP4.Lease everything=memory.acquire(memory.limit)){
                assertEquals(0,memory.reuseR24()[0]);assertEquals(memory.limit,memory.used());
                assertFalse(memory.rememberR24("discard","test",500));
            }
            assertEquals(0,memory.used());
            atoms.trimReusableR24();assertEquals(0,atoms.used());
        }finally{
            java.nio.file.Files.deleteIfExists(source);java.nio.file.Files.deleteIfExists(root.resolve("publication.lock"));
            java.nio.file.Files.deleteIfExists(root);
        }
    }
    @Test public void replayLabelCannotEnterItsOwnInputAndCurrentTimeIsNotAReceipt()throws Exception{
        AtomSpecCP4 spec=firstAtom();
        MemoryBudgetCP4 memory=new MemoryBudgetCP4(8L<<20);
        try(DevelopmentInputCP9.Input base=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),raw.length,request.input,request.header,memory)){
            List<Models.Draw> oldest=new ArrayList<>(base.historyBefore(ROWS-1,5000));
            int target=150;
            String bound=hash("CP12_NO_BOUND_FEATURES");
            String priorKey=null;double result=Double.NaN;
            for(int mode=0;mode<3;mode++){
                Models.Draw d=oldest.get(target);
                if(mode==1){
                    int first=d.numbers[0];d.numbers[0]=d.numbers[1];d.numbers[1]=first;
                    d.fetchTime+=1000000L;
                }else if(mode==2)d.openTime+=7;
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                DevelopmentInputCP9.Receipt r=DevelopmentInputCP9.write(out,request.header,oldest);
                try(DevelopmentInputCP9.Input input=DevelopmentInputCP9.read(new ByteArrayInputStream(out.toByteArray()),
                        r.byteCount,r.inputHash,request.header,memory);
                        DevelopmentProductionCP12.FeatureAtomHistoryR79 history=new DevelopmentProductionCP12.FeatureAtomHistoryR79(input,1,memory)){
                    String key=ReplayAtomR24.key(input,target,1,spec,bound);
                    double value=history.rawAtom(target,spec,bound).value;
                    if(mode==0)result=value;else {assertNotEquals(priorKey,key);assertEquals(result,value,0);}
                    priorKey=key;
                }
            }
        }
        memory.trimReusableR24();assertEquals(0,memory.used());
    }

    @Test public void groupedPrefixHasOriginalBytesAndNoCrossTaskOrCorruptHit(){
        MemoryBudgetCP4 memory=new MemoryBudgetCP4(8L<<20);
        String prior=hash("initial"),grouped=prior,direct=prior;
        for(int n=0;n<1320;n+=32){
            StringBuilder page=new StringBuilder();
            for(int i=n;i<Math.min(1320,n+32);i++){
                String item=hash("row"+i);
                direct=hash(direct+'|'+item);
                page.append(item);
            }
            String result=ReplayAtomR24.fold(memory,grouped,page.toString());
            assertEquals(direct,result);assertEquals(result,ReplayAtomR24.fold(memory,grouped,page.toString()));
            assertNotEquals(result,ReplayAtomR24.fold(memory,hash("other"),page.toString()));
            page.replace(0,64,hash("drift"));
            assertNotEquals(result,ReplayAtomR24.fold(memory,grouped,page.toString()));
            grouped=result;
        }
        assertThrows(IllegalArgumentException.class,()->ReplayAtomR24.fold(memory,prior,"truncated"));
    }
    @Test public void parsedDeclarationsRequireOriginalInputsAndFreshTaskFields(){
        MemoryBudgetCP4 memory=new MemoryBudgetCP4(4000000);
        String raw=StrictCanonicalJson.writeContext(protocol);
        DevelopmentProductionCP12.DeclarationR24 parsed=DevelopmentProductionCP12.DeclarationR24.verify(
                memory,raw,request.protocol,request.input);
        assertSame(parsed,DevelopmentProductionCP12.DeclarationR24.verify(memory,new String(raw),request.protocol,request.input));
        assertThrows(UnsupportedOperationException.class,()->parsed.json.put("inputHash","forged"));
        assertThrows(RuntimeException.class,()->DevelopmentProductionCP12.DeclarationR24.verify(
                memory,raw,request.protocol,hash("different source")));
        assertThrows(RuntimeException.class,()->DevelopmentProductionCP12.DeclarationR24.verify(
                memory,raw.replace(request.input,hash("changed")),request.protocol,request.input));
        Request a=parsed.request(request.task,request.bytes,request.required,request.trainN);
        assertSame(a,parsed.request(request.task,request.bytes,request.required,request.trainN));
        assertNotSame(a,parsed.request(hash("new owner"),request.bytes,request.required,request.trainN));
        memory.trimReusableR24();
        assertNotSame(parsed,DevelopmentProductionCP12.DeclarationR24.verify(memory,raw,request.protocol,request.input));
    }
    @Test public void compactAtomsAreImmutableAndCannotCrossRolesOrWindows()throws Exception{
        MemoryBudgetCP4 atoms=new MemoryBudgetCP4(8L<<20);
        AtomSpecCP4 spec=firstAtom();
        String plain=ReplayAtomR24.EMPTY_RECEIPT;
        int cut=ROWS-120;
        try(DevelopmentInputCP9.Input d=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),raw.length,
                request.input,request.header,new MemoryBudgetCP4(8L<<20))){
            ReplayAtomR24.Block fit=new ReplayAtomR24.Block(d,cut-1,1,spec,TrainingEvidenceR24.DEV);
            ReplayAtomR24.Block val=new ReplayAtomR24.Block(d,cut,1,spec,TrainingEvidenceR24.DEV);
            assertEquals(cut,fit.to);assertEquals(cut,val.from);assertNotEquals(fit.key,val.key);
            try(DevelopmentProductionCP12.FeatureAtomHistoryR79 a=new DevelopmentProductionCP12.FeatureAtomHistoryR79(d,1,atoms);
                    DevelopmentProductionCP12.FeatureAtomHistoryR79 b=new DevelopmentProductionCP12.FeatureAtomHistoryR79(d,1,atoms);
                    DevelopmentProductionCP12.FeatureAtomHistoryR79 c=new DevelopmentProductionCP12.FeatureAtomHistoryR79(
                            d,1,atoms,TrainingEvidenceR24.ROLL)){
                for(int i=cut-80;i<cut+80;i++){
                    AtomEvaluatorCP4.Result r=a.rawAtom(i,spec,plain);
                    assertSame(r,b.rawAtom(i,spec,plain));
                    assertNotSame(r,c.rawAtom(i,spec,plain));
                }
                assertEquals(160,atoms.reuseR24()[2]);
                assertTrue(atoms.reuseR24()[1]<20);
                assertNotSame(a.rawAtom(cut+85,spec,plain),b.rawAtom(cut+85,spec,hash("updated source")));
                atoms.trimReusableR24();
                assertNotSame(a.rawAtom(cut+86,spec,plain),evictAndRead(b,atoms,cut+86,spec));
            }
        }
        atoms.trimReusableR24();assertEquals(0,atoms.used());
    }
    private static AtomEvaluatorCP4.Result evictAndRead(DevelopmentProductionCP12.FeatureAtomHistoryR79 b,
            MemoryBudgetCP4 memory,int i,AtomSpecCP4 spec){
        memory.trimReusableR24();return b.rawAtom(i,spec,ReplayAtomR24.EMPTY_RECEIPT);
    }
}
