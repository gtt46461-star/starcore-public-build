package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.ResearchTrainingHookRegistryR952.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;

/**
 * Historical computation on a copy. This deliberately does not apply a
 * migration to the phone, change an original terminal task, use the REAL
 * gate or issue a certificate. The host only stores independent outputs.
 */
public final class RestoreFiveR24 {
    static void check(boolean ok,String reason){if(!ok)throw new IllegalArgumentException(reason);}
    static final Map<String,AtomSpecCP4> registry=new TreeMap<>();
    static Program compileGraph(String raw,Map<String,Object> p){
        CandidateAstR952 ast=CandidateAstR952.parse(raw);
        verifySeedPlan(p,ast,1200,(Long)p.get("seed"),false);
        Set<String> ids=new TreeSet<>();
        for(NodeSpec node:ast.graphSpec.nodes)if(node.kind==NodeKind.ATOM)ids.add(node.source);
        List<AtomSpecCP4> specs=new ArrayList<>();
        for(String id:ids)specs.add(Objects.requireNonNull(registry.get(id)));
        check(ast.graphSpec.modelKind==ModelKind.FIXED_GRAPH&&ast.graphSpec.experts.isEmpty()
                &&ast.graphSpec.manifest.bindingHashes.isEmpty()&&ast.graphSpec.manifest.summarySpecRefs.isEmpty()
                &&((List<?>)p.get("boundFiles")).isEmpty(),"NON_ARCHIVED_DEPENDENCY");
        return CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,specs);
    }
    static int position(String cursor){
        if(cursor.isEmpty())return 0;
        check(cursor.matches("FEATURES[|][0-9]+[|][a-f0-9]{64}"),"BAD_CURSOR");
        return Integer.parseInt(cursor.split("[|]")[1]);
    }
    static Lease forensicLease(SQLiteDatabase db,String[] fields){
        db.beginTransaction();
        try{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
            ResearchTaskQueueR967.schema(db);
            String key=ResearchTaskQueueR967.enqueue(db,"TRAIN_CANDIDATE",fields[2],fields[3],fields[4],fields[5],fields[6]);
            check(key.equals(fields[1]),"DIFFERENT_SOURCE_KEY");
            Lease l=ResearchTaskQueueR967.claim(db,"TRAIN_CANDIDATE",System.currentTimeMillis());
            check(l!=null&&l.id.equals(key),"REPLAY_LEASE");
            db.setTransactionSuccessful();return l;
        }finally{db.endTransaction();}
    }
    static void badInputFails(byte[] raw,TrainingScanR24.Request scan,MemoryBudgetCP4 budget) throws Exception{
        byte[] bad=raw.clone();bad[bad.length/2]^=1;
        try(DevelopmentInputCP9.Input in=DevelopmentInputCP9.read(new ByteArrayInputStream(bad),raw.length,scan.input,scan.header,budget)){
            throw new AssertionError("MUTATED_SCDEV_ACCEPTED");
        }catch(IOException|IllegalArgumentException expected){check(expected.getMessage()!=null,"UNCLASSIFIED_INPUT");}
    }
    static Dataset build(DevelopmentInputCP9.Input in,TrainingScanR24.Request scan,Lease l,Map<String,Object> declaration,
                         Program program,int width,String early,String later,Map<String,Object> out)throws Exception{
        DevelopmentInputCP9.Split split=in.split(program.manifest.requiredHistory);
        check(split.trainN==1200&&in.issue(split.trainFirst).equals(scan.first)
                &&in.issue(split.trainEnd-1).equals(scan.last)&&in.issue(split.validationFirst).equals(scan.validFirst)
                &&in.issue(split.validationEnd-1).equals(scan.validLast),"ORIGINAL_SPLIT_CHANGED");
        int earlier=position(early),subsequent=position(later);
        check(earlier<=subsequent&&subsequent<=1320,"PREFIX_RANGE");
        String chain=sha256("CP12_FEATURE_PREFIX|"+l.id+'|'+l.sequence+'|'+l.inputHash);
        MemoryBudgetCP4 atoms=new MemoryBudgetCP4(8L<<20);
        FeatureManifestR952 manifest=program.manifest;
        check(manifest.orderedFeatureIds.isEmpty()&&manifest.inputDimension==10,"FIXED_GRAPH_SHAPE");
        Modern shape=new Modern(ModelKind.FIXED_GRAPH,program.ast.family,10,0,0,1200,(Long)declaration.get("seed"),scan.validLast,
                manifest.hash,Modern.normalizerHash(manifest.orderedFeatureIds,new double[0],new double[0]),manifest.graphHash,
                "0".repeat(64),new double[0],new double[0],new double[0],new int[0],new double[0],new int[0],
                new int[0],new double[0],Collections.emptyList());
        Dataset.Assembly rows=new Dataset.Assembly(shape,l.sequence,l.inputHash,manifest.orderedFeatureIds,
                manifest.missingPolicyPerFeature,split.trainN);
        for(int lo=0;lo<1320;lo+=width){
            try(FeatureAtomHistoryR79 hist=new FeatureAtomHistoryR79(in,program.ast.position,atoms)){
                for(int i=lo;i<Math.min(lo+width,1320);i++){
                    int target=i<1200?split.trainFirst+i:split.validationFirst+i-1200;
                    FeatureRow row=computeFeatureR24(null,program,declaration,in,l,hist,i,target,1200,atoms);
                    chain=sha256(chain+'|'+row.hash);
                    if(i+1==earlier)check(early.endsWith("|"+chain),"EARLY_PREFIX_MISMATCH");
                    if(i+1==subsequent)check(later.endsWith("|"+chain),"LATE_PREFIX_MISMATCH");
                    rows.accept(decode(row.issue,row.rawHash,row.actual,row.payload));
                }
            }
        }
        check(atoms.reuseR24()[0]==atoms.used(),"REPLAY_MEMORY");
        out.put("checkedPrefix",subsequent);out.put("checkedEarlierPrefix",earlier);out.put("wire",chain);
        return rows.finish();
    }
    static Map<String,Object> replay(String[] f,SQLiteDatabase results)throws Exception{
        Map<String,Object> declaration=StrictCanonicalJson.readContextObject(f[10]);
        Program program=compileGraph(f[9],declaration);
        check(program.ast.family.name().equals(f[0]),"FAMILY");
        String[] identity={f[1],f[2],f[4],f[5],f[6],f[3],TrainingRecoveryR343.REASON,"FAILED_TERMINAL",
                f[7],program.ast.structuralHash,"QUARANTINED","REJECTED",TrainingRecoveryR343.REASON};
        // Identity policy probes only. No changes to original state.
        check(TrainingRecoveryR343.known(identity),"NOT_IN_ORIGINAL_RECOVERY_SET");
        for(int column:new int[]{0,1,2,3,4,6}){
            String[] other=identity.clone();other[column]=sha256("ALIEN|"+identity[column]);
            check(!TrainingRecoveryR343.known(other),"ALIEN_OWNER_ACCEPTED");
        }
        Map<String,Object> wrongAbi=new TreeMap<>(declaration);
        wrongAbi.put("initialWeightsHash","0".repeat(64));
        try{verifySeedPlan(wrongAbi,program.ast,1200,(Long)declaration.get("seed"),false);
            throw new AssertionError("MIXED_SEED_ABI");}
        catch(IllegalArgumentException expected){check("TRAIN_SEED_MIXED_ABI".equals(expected.getMessage()),"ABI_REASON");}
        byte[] raw=Base64.getDecoder().decode(f[11]);
        TrainingScanR24.Request scan=new TrainingScanR24.Request(f[1],f[5],f[4],raw.length,program.manifest.requiredHistory,1200,declaration);
        MemoryBudgetCP4 files=new MemoryBudgetCP4(8L<<20);
        badInputFails(raw,scan,files);
        Map<String,Object> out=fields("family",f[0],"input",f[5],"failed",f[1],"protocol",f[4],
                "ast",program.ast.structuralHash,"train",1200,"validation",120,"mutatedInputRejected",true,"alienOwnerChecks",6,"mixedAbiRejected",true);
        try(SQLiteDatabase scratch=SQLiteDatabase.create(null)){
            Lease l=forensicLease(scratch,f);
            Dataset data;
            try(DevelopmentInputCP9.Input in=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),raw.length,f[5],scan.header,files)){
                verifySeedRange(declaration,in,in.split(program.manifest.requiredHistory));
                data=build(in,scan,l,declaration,program,32,f[8],f[7],out);
                Map<String,Object> direct=new TreeMap<>();
                Dataset single=build(in,scan,l,declaration,program,1320,f[8],f[7],direct);
                check(data.rowsHash.equals(single.rowsHash)&&out.get("wire").equals(direct.get("wire")),"DECODE_DISAGREEMENT");
            }
            State interrupted=start(data);int i=0;
            while(!interrupted.complete()){
                check(step(data,interrupted),"NO_WORK");
                if(++i%37==0)interrupted=restore(data,checkpoint(data,interrupted));
            }
            try(PreparedNumericsCP9 full=prepareNumericsCP9(data,null,Long.MAX_VALUE,files)){
                check(full.complete()&&full.optimizerSteps()==0&&Arrays.equals(full.checkpoint(),checkpoint(data,interrupted)),
                        "REPLAY_NUMERICS");
                DevelopmentBatchCP11 b=candidateBatchCP11(l,program.ast,full,"",0,scan.validFirst,scan.validLast);
                check(b.complete&&b.fit.gradients==0&&b.fit.train==1200&&b.fit.hits==full.validationHits(),"FIXED_RECEIPT");
                check(b.modelHash.equals(Model.parse(b.modelPayload).hash())&&b.receiptHash.equals(sha256(b.receiptJson))
                        &&b.validationHash.equals(sha256(b.validationJson)),"MODEL_VERIFY");
                results.execSQL("INSERT INTO offline_originals VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{
                        f[1],b.modelPayload,b.modelHash,b.receiptJson,b.receiptHash,b.validationJson,b.validationHash,
                        full.checkpoint(),full.checkpointHash});
                out.put("gradientSteps",full.optimizerSteps());out.put("restores",i/37);
                out.put("model",b.modelHash);out.put("receipt",b.receiptHash);out.put("validationHash",b.validationHash);
                out.put("checkpoint",full.checkpointHash);out.put("rowsHash",data.rowsHash);
                out.put("validationHits",full.validationHits());out.put("prediction",full.orderedPredictionHash());
            }
        }
        return out;
    }
    public static void main(String[] args)throws Exception{
        List<String[]> items=new ArrayList<>();
        Set<String> needed=new TreeSet<>();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(System.in,"UTF-8"))){
            for(String line;(line=reader.readLine())!=null;){
                String[] f=line.split("\t",-1);check(f.length==12,"INPUT");
                items.add(f);
                for(NodeSpec n:CandidateAstR952.parse(f[9]).graphSpec.nodes)if(n.kind==NodeKind.ATOM)needed.add(n.source);
            }
        }
        try(BufferedReader in=Files.newBufferedReader(Path.of(args[0]))){
            for(String line;(line=in.readLine())!=null;){
                int start=line.indexOf("ATOM2-");
                if(start<0||!needed.contains(line.substring(start,start+30)))continue;
                AtomSpecCP4 a=AtomSpecCP4.fromAssetLine(line);
                check(registry.put(a.atomId,a)==null,"DUPLICATE_ATOM");
            }
        }
        check(registry.keySet().equals(needed)&&items.size()==5,"MISSING_ATOM");
        List<Map<String,Object>> reports=new ArrayList<>();
        File f=File.createTempFile("offline-five-r24-",".db");
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                db.execSQL("CREATE TABLE offline_originals(task TEXT PRIMARY KEY,payload,model,details,receipt,tape,validation,wire,snapshot)");
                for(String[] item:items)reports.add(replay(item,db));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                for(Map<String,Object> r:reports){
                    try(Cursor c=db.rawQuery("SELECT * FROM offline_originals WHERE task=?",new String[]{(String)r.get("failed")})){
                        check(c.moveToFirst(),"NO_REOPEN");
                        check(Model.parse(c.getString(1)).hash().equals(c.getString(2))&&r.get("model").equals(c.getString(2))
                                &&sha256(c.getString(3)).equals(c.getString(4))&&r.get("receipt").equals(c.getString(4))
                                &&sha256(c.getString(5)).equals(c.getString(6))&&r.get("validationHash").equals(c.getString(6))
                                &&TrainingCasCP12.hex(TrainingCasCP12.sha().digest(c.getBlob(7))).equals(c.getString(8))
                                &&r.get("checkpoint").equals(c.getString(8))&&!c.moveToNext(),"REOPEN_HASH");
                        r.put("reopened",true);
                    }
                    System.out.println("REPLAY "+StrictCanonicalJson.writeContext(r));
                }
            }
        }finally{check(SQLiteDatabase.deleteDatabase(f),"TEMP_DB_DISPOSE");}
    }
}
