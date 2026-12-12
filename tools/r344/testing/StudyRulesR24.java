package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.ResearchTrainingHookRegistryR952.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.r952.RuleGrammarR24.*;

/** Retrospective development at the archived registration cutoff. Do not
 * convert behavior or selected loss into a prospective or live result. */
public final class StudyRulesR24 {
    static void check(boolean good,String reason){if(!good)throw new IllegalArgumentException(reason);}
    // Zero-based offsets fixed before the first model is trained. All pairs use
    // target one. The gates have the same digit but different windows. The
    // weighted and conditional pairs compare distinct input families.
    static final int[][] PAIRS={{10,0},{1120,1630},{3110,3800}};
    static Map<Integer,SeedRow> catalog(SQLiteDatabase db,Path bank)throws Exception{
        Path raw=bank.resolveSibling(ASSET);
        check(ASSET_SHA.equals(OptimizerR24.hash(Files.readAllBytes(raw))),"SEED_DIGEST");
        check(AtomCatalogPinnedCP12.SHA256.equals(OptimizerR24.hash(Files.readAllBytes(bank))),"BANK_DIGEST");
        List<String> lines=Files.readAllLines(raw);
        check(lines.size()==TOTAL,"ASSET_LENGTH");
        Set<String> needed=new TreeSet<>();
        for(int[] pair:PAIRS)for(int offset:pair){
            Map<String,Object> g=map(StrictCanonicalJson.readObject(lines.get(offset)).get("graph"));
            for(Object n:list(g.get("nodes")))if("ATOM".equals(map(n).get("op")))needed.add(ModernSeedFactoryCP12.str(map(n),"atomId"));
        }
        db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,spec_hash,params_json,output_type,min_history,missing_policy,state)");
        try(BufferedReader in=Files.newBufferedReader(bank)){
            for(String line;(line=in.readLine())!=null;){
                int start=line.indexOf("ATOM2-");
                if(start<0||!needed.contains(line.substring(start,start+30)))continue;
                AtomSpecCP4 a=AtomSpecCP4.fromAssetLine(line);
                db.execSQL("INSERT INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?)",new Object[]{
                        a.atomId,a.specHash,a.canonicalSpec,a.outputType,a.minimumHistory,a.missingPolicy,a.state});
                needed.remove(a.atomId);
            }
        }
        check(needed.isEmpty(),"UNBOUND_CATALOG");
        Map<Integer,SeedRow> out=new TreeMap<>();
        for(int[] pair:PAIRS)for(int index:pair)out.put(index,new SeedRow(lines.get(index),index,db));
        return out;
    }
    static Lease registration(SQLiteDatabase db,String protocol,String input,String id,String target){
        db.beginTransaction();
        try{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
            ResearchTaskQueueR967.schema(db);
            String key=ResearchTaskQueueR967.enqueue(db,"TRAIN_CANDIDATE","STUDY-"+id.substring(0,24),target,protocol,input,
                    sha256("RETROSPECTIVE_R24|"+protocol));
            Lease l=ResearchTaskQueueR967.claim(db,"TRAIN_CANDIDATE",System.currentTimeMillis());
            check(l!=null&&l.id.equals(key),"STUDY_LEASE");db.setTransactionSuccessful();return l;
        }finally{db.endTransaction();}
    }
    static void run(SQLiteDatabase registry,DevelopmentInputCP9.Input in,String target,String pair,
                    SeedRow first,SeedRow second,boolean right,Design d)throws Exception{
        String design=d==null?(right?"RIGHT":"LEFT"):d.mechanism;
        CandidateAstR952 ast=d==null?first.ast:RuleDirectorR24.lower(registry,expand(d,0),first,second);
        Program program=CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,ModernFamilyFactoryCP12.registered(registry,ast));
        DevelopmentInputCP9.Split s=in.split(program.manifest.requiredHistory);
        check(s.trainN==1200&&s.trainEnd==s.embargo&&s.validationFirst==s.embargo+1,"CALENDAR");
        String validFirst=in.issue(s.validationFirst),validLast=in.issue(s.validationEnd-1);
        check(TargetIssueResolver.exact(validLast,target).valid,"TARGET_MUST_FOLLOW_ARCHIVE");
        SeedPlan seed=new SeedPlan(ast,in.issue(s.trainFirst),in.issue(s.trainEnd-1),s.trainN);
        DevelopmentScreenR24.Plan plan=new DevelopmentScreenR24.Plan(in,s,ast,TrainingEvidenceR24.DEV,program.specs);
        Map<String,Object> declaration=fields("role","HISTORICAL_ONLY","design",design,"ast",ast.structuralHash,"pair",pair,
                "input",in.inputHash,"trainFirst",in.issue(s.trainFirst),"trainLast",in.issue(s.trainEnd-1),
                "embargoIssue",in.issue(s.embargo),"validationFirst",validFirst,"validationLast",validLast,"boundFiles",Collections.emptyList());
        seed.bind(declaration);plan.bind(declaration);
        String protocol=sha256(StrictCanonicalJson.writeContext(declaration));
        try(SQLiteDatabase scratch=SQLiteDatabase.create(null)){
            Lease lease=registration(scratch,protocol,in.inputHash,ast.structuralHash,target);
            MemoryBudgetCP4 mem=new MemoryBudgetCP4(12L<<20);
            Modern shape=initialShapeR24(ast,1200,seed.seed,validLast);
            Dataset.Assembly matrix=new Dataset.Assembly(shape,protocol,in.inputHash,program.manifest.orderedFeatureIds,
                    program.manifest.missingPolicyPerFeature,1200);
            Set<Long> values=new HashSet<>();int available=0;
            for(int lo=0;lo<1320;lo+=32)try(FeatureAtomHistoryR79 history=new FeatureAtomHistoryR79(in,ast.position,mem)){
                for(int i=lo;i<Math.min(1320,lo+32);i++){
                    int index=i<1200?s.trainFirst+i:s.validationFirst+i-1200;
                    FeatureRow r=computeFeatureR24(null,program,declaration,in,lease,history,i,index,1200,mem);
                    Row row=decode(r.issue,r.rawHash,r.actual,r.payload);
                    try{matrix.accept(row);}
                    catch(IllegalArgumentException missing){
                        if(!"TRAIN_ALL_FEATURES_MISSING".equals(missing.getMessage())||d==null
                                ||row.presentCopy().length!=1||row.presentCopy()[0])throw missing;
                        Map<String,Object> refusal=fields("input",in.inputHash,"pair",pair,"design",design,"family",d.family,
                                "calendar",plan.calendar,"initial",declaration.get("initialWeightsHash"),"train",0,"valid",0,
                                "issue",r.issue,"rawHash",r.rawHash,"index",i,"reason",missing.getMessage(),
                                "ast",ast.structuralHash,"structure",plan.meaning.structure,"parameters",plan.meaning.parameters,
                                "state","REFUSED","gradients",0,"availableBefore",available);
                        System.out.println("STUDY: "+StrictCanonicalJson.writeContext(refusal));
                        return;
                    }
                    if(row.presentCopy()[0]){available++;values.add(Double.doubleToLongBits(row.valuesCopy()[0]));}
                }
            }
            Dataset data=matrix.finish();
            State resumed=start(data);int steps=0,restores=0;
            while(!resumed.complete()){
                check(step(data,resumed),"NO_PROGRESS");
                if(++steps%317==0){resumed=restore(data,checkpoint(data,resumed));restores++;}
            }
            try(PreparedNumericsCP9 full=prepareNumericsCP9(data,null,Long.MAX_VALUE,mem)){
                check(restores>0&&full.complete()&&Arrays.equals(full.checkpoint(),checkpoint(data,resumed)),"RESUME_DRIFT");
                DevelopmentBatchCP11 b=candidateBatchCP11(lease,ast,full,"",0,validFirst,validLast);
                TrainingEvidenceR24.Fit fit=b.fit;DevelopmentScreenR24.Score score=fit.score;
                check(fit.train==1200&&fit.gradients>0&&fit.selected!=null&&fit.selected>0&&score.hits==full.validationHits(),"FIT");
                check(fit.initial.equals(declaration.get("initialWeightsHash")),"INITIAL_DRIFT");
                check(b.modelHash.equals(Model.parse(b.modelPayload).hash())&&b.receiptHash.equals(sha256(b.receiptJson))
                        &&b.validationHash.equals(sha256(b.validationJson)),"PUBLICATION_RECHECK");
                GraphMeaningR24 m=plan.meaning;
                Map<String,Object> out=fields("state","FITTED","family",d==null?design:d.family,"input",in.inputHash,"pair",pair,"design",design,"calendar",plan.calendar,
                        "train",fit.train,"valid",120,"initial",fit.initial,"weights",fit.weights,"rows",data.rowsHash,
                        "receipt",b.receiptHash,"model",b.modelHash,"tape",score.digest,"ast",ast.structuralHash,
                        "structure",m.structure,"parameters",m.parameters,"idea",m.idea,"mechanism",m.mechanism,
                        "distinct",score.distinctActions,"actions",score.maskHash,"probabilities",score.probabilityHash,
                        "available",available,"uniqueX",values.size(),"gradients",fit.gradients,"selected",fit.selected,
                        "validationHits",score.hits,"validationCE",Double.toHexString(score.ce),
                        "validationBrier",Double.toHexString(score.brier),"restores",restores,"restoreMatches",true);
                System.out.println("STUDY: "+StrictCanonicalJson.writeContext(out));
            }
        }
    }
    public static void main(String[] args)throws Exception{
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
            SQLiteDatabase catalog=SQLiteDatabase.create(null)){
            Map<Integer,SeedRow> seeds=catalog(catalog,Path.of(args[0]));
            for(String line;(line=reader.readLine())!=null;){
                String[] f=line.split("\t",-1);check(f.length==4,"WIRE");
                byte[] raw=Base64.getDecoder().decode(f[2]);
                Map<String,Object> declaration=StrictCanonicalJson.readContextObject(f[1]);
                DevelopmentInputCP9.Header header=new DevelopmentInputCP9.Header((String)declaration.get("header"));
                try(DevelopmentInputCP9.Input input=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),raw.length,f[0],
                        header,new MemoryBudgetCP4(8L<<20))){
                    for(int[] group:PAIRS){
                        String pair=group[0]+"+"+group[1];
                        SeedRow a=seeds.get(group[0]),b=seeds.get(group[1]);
                        run(catalog,input,f[3],pair,a,b,false,null);run(catalog,input,f[3],pair,b,a,true,null);
                        for(Design d:DESIGNS)run(catalog,input,f[3],pair,a,b,false,d);
                        System.err.println("STUDY_GROUP "+f[0].substring(0,10)+" "+pair+" completed");
                    }
                }
            }
        }
    }
}
