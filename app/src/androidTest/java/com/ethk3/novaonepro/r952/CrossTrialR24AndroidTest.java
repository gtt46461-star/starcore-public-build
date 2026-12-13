package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;
import static com.ethk3.novaonepro.r952.CrossTrialR24.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Exact atom asset identities, the 50/150 matrix case and disposable
 * SQLite. No live draw, certificate or service population is modified. */
@RunWith(AndroidJUnit4.class)
public final class CrossTrialR24AndroidTest {
    static final String ACTION="r19-matrix",PROTOCOL=sha256("controlled-parent-cross");
    public static List<AtomSpecCP4> registry(){
        List<AtomSpecCP4> out=new ArrayList<>();
        for(String row:new String[]{
            "{\"atomId\":\"ATOM2-981dd3a99c98faf9a98ddfa5\",\"minimumHistory\":50,\"missingPolicy\":\"INSUFFICIENT_HISTORY; NEVER_DEFAULT_ZERO\",\"outputType\":\"SCALAR\",\"spec\":{\"context\":\"PIT_DRAW\",\"family\":\"FREQUENCY\",\"params\":{\"digit\":0,\"window\":50},\"position\":1,\"regime\":\"ALL\",\"transform\":\"IDENTITY\",\"version\":\"CP2\"},\"specHash\":\"981dd3a99c98faf9a98ddfa5b16a47777aa4518691d71ed4fd337a9ef7e59f83\",\"state\":\"DISCOVERED\"}",
            "{\"atomId\":\"ATOM2-613f077c4d485b757cb78510\",\"minimumHistory\":50,\"missingPolicy\":\"INSUFFICIENT_HISTORY; NEVER_DEFAULT_ZERO\",\"outputType\":\"SCALAR\",\"spec\":{\"context\":\"PIT_DRAW\",\"family\":\"FREQUENCY\",\"params\":{\"digit\":1,\"window\":50},\"position\":1,\"regime\":\"ALL\",\"transform\":\"IDENTITY\",\"version\":\"CP2\"},\"specHash\":\"613f077c4d485b757cb78510c89fc5ff35d8790e6e6aa963cd2eaa1da9d84a6f\",\"state\":\"DISCOVERED\"}"}){
            AtomSpecCP4 s=AtomSpecCP4.fromAssetLine(row);
            out.add(AtomSpecCP4.fromRegistry(s.atomId,s.specHash,s.canonicalSpec,s.outputType,s.minimumHistory,s.missingPolicy,"VALIDATED"));
        }
        return out;
    }
    public static CandidateAstR952 graph(AtomSpecCP4 atom,List<AtomSpecCP4> registry,boolean one,boolean matrix){
        List<Object> nodes=new ArrayList<>(),outputs=new ArrayList<>(),refs=new ArrayList<>();
        for(int i=0;i<(one?1:2);i++){
            String id="n"+i;
            nodes.add(fields("id",id,"operator","ATOM","atomId",atom.atomId,"outputType","DOUBLE","stage","FROZEN_PREDRAW",
                    "unit","dimensionless","parameters",Collections.emptyList(),"parents",Collections.emptyList()));
            outputs.add(id);
        }
        if(matrix){
            String selector="POSLAG_1_REGIME_0",metric="row0_0~0";
            refs.add(fields("type","ConditionalTransitionMatrix","partitionRule","CP12/50/"+selector+'/'+metric+"/n0",
                    "manifest",MatrixBindingsCP12.specManifest(MatrixProjectionCP12.Type.ConditionalTransitionMatrix,50,selector,metric)));
        }
        Map<String,Object> root=fields("compilerRevision","AST3_CP4_1","experts",Collections.emptyList(),"family","LINEAR",
                "featureOutputIds",outputs,"game",ReleaseManifestR926.GAME_CODE,"inputDimension",2*outputs.size(),
                "modelKind","SOFTMAX_LINEAR","nodes",nodes,"normalizerPolicy","TRAIN_ONLY_ZSCORE_V1","outputId","@MODEL","position",1,"version",3);
        root.put("featureManifest",fields("revision","CP4_FEATURE_1","graphHash",sha256("pending"),"orderedFeatureIds",Collections.emptyList(),
                "featureTypes",Collections.emptyList(),"requiredHistory",0,"atomSpecHashes",Collections.emptyList(),"bindingHashes",Collections.emptyList(),
                "matrixSpecRefs",refs,"normalizerPolicy","TRAIN_ONLY_ZSCORE_V1","missingPolicyPerFeature",Collections.emptyList(),
                "inputDimension",2*outputs.size(),"estimatedStateBytes",8*1024*1024));
        MutationGraphCP12.rebuildManifest(root,registry);
        return CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(root));
    }
    public static MutationGraphCP12.Proposal cross(CandidateAstR952 a,CandidateAstR952 b,List<AtomSpecCP4> specs){
        return MutationGraphCP12.propose(a,b,ACTION,"CROSSOVER_SAME_TYPE",specs,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
    }
    static List<Models.Draw> rows(long seed,boolean constant,boolean later){
        List<Models.Draw> rows=new ArrayList<>();Random random=new Random(seed);
        long first=TargetIssueResolver.sequenceOrdinalSU1("202609010001");
        for(int i=0;i<600;i++){
            Models.Draw d=new Models.Draw();d.issue=TargetIssueResolver.fromSequenceOrdinalSU1(first+i);
            d.openTime=1_770_000_000_000L+60000L*i;
            for(int k=0;k<10;k++)d.numbers[k]=k+1;
            if(!constant)for(int k=9;k>0;k--){
                int j=random.nextInt(k+1),t=d.numbers[k];d.numbers[k]=d.numbers[j];d.numbers[j]=t;
            }
            if(later&&i>=479){int t=d.numbers[0];d.numbers[0]=d.numbers[1];d.numbers[1]=t;}
            assertTrue(d.isValid());rows.add(d);
        }
        return rows;
    }
    public static DevelopmentInputCP9.Input input(List<Models.Draw> rows)throws Exception{
        DevelopmentInputCP9.Header header=new DevelopmentInputCP9.Header(StrictCanonicalJson.writeContext(fields("revision","SCDEV1",
                "game","PK10","build","test","scheduleRevision","fixture","bindings",Collections.emptyList(),"sourceManifestHash",sha256("splice-input"))));
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DevelopmentInputCP9.Receipt r=DevelopmentInputCP9.write(bytes,header,rows);
        return DevelopmentInputCP9.read(new ByteArrayInputStream(bytes.toByteArray()),bytes.size(),r.inputHash,header,new MemoryBudgetCP4(8L<<20));
    }
    static Plan plan(boolean matrix){
        List<AtomSpecCP4> specs=registry();
        CandidateAstR952 a=graph(specs.get(0),specs,false,false),b=graph(specs.get(1),specs,true,matrix);
        MutationGraphCP12.Proposal q=cross(a,b,specs);assertNotNull(q.reason,q.ast);
        assertEquals(50,a.graphSpec.manifest.requiredHistory);
        assertEquals(matrix?150:50,q.ast.graphSpec.manifest.requiredHistory);
        assertEquals(matrix?1:0,q.ast.graphSpec.manifest.matrixSpecRefs.size());
        return new Plan(a,b,ACTION,q,specs);
    }
    @Test public void exactRemapIsReplayedAndThePlainAtomCannotReplaceTheMatrix(){
        Plan matrix=plan(true),plain=plan(false);
        assertEquals("n2",matrix.edge.moved.get("n0"));
        assertEquals(matrix.plain.ast.structuralHash,plain.child.ast.structuralHash);
        assertNotEquals(matrix.proof.get("child_program"),plain.proof.get("child_program"));
        assertNotEquals(new GraphMeaningR24(matrix.child.ast,registry()).structure,new GraphMeaningR24(plain.child.ast,registry()).structure);
        boolean some=false,other=false;
        for(String issue:new String[]{"202609010001","202609010061"}){
            if(offer(matrix.left.ast,matrix.right.ast,issue))some=true;else other=true;
            assertFalse(offer(matrix.right.ast,matrix.left.ast,issue));
        }
        assertTrue(some&&other);
        try{
            MutationGraphCP12.replayCross(matrix.left.ast,matrix.right.ast,ACTION,
                    new MutationGraphCP12.Proposal(plain.child.ast,0,"OLD_MISSING_MATRIX"),registry());
            fail("lost donor accepted");
        }catch(IllegalStateException ok){assertEquals("R24_CROSS_REPLAY_MISMATCH",ok.getMessage());}
        MutationGraphCP12.Proposal dropped=cross(matrix.right.ast,matrix.left.ast,registry());
        assertNull(dropped.ast);assertTrue(dropped.reason.endsWith("CROSSOVER_MATRIX_PRIMARY_UNREACHABLE"));
    }
    static Page complete(Plan plan,List<Models.Draw> rows)throws Exception{
        try(DevelopmentInputCP9.Input data=input(rows)){
            Page p=new Page(plan,ACTION,PROTOCOL,data.inputHash,479);
            for(int i=0;i<N;i++)p.add(data,479);
            return p;
        }
    }
    @Test public void noLaterLabelCanChangeScoresAndIdenticalFeaturesNeverPass()throws Exception{
        Plan plan=plan(false);
        Page a=complete(plan,rows(1234,false,false)),b=complete(plan,rows(1234,false,true));
        assertNotEquals(a.input,b.input);
        for(int k=0;k<N;k++)for(int role=0;role<7;role++)
            assertArrayEquals(probability(a.frames,k,role),probability(b.frames,k,role),0);
        Result measured=new Result(plan,a.frames,a.key,a.ns);
        assertTrue(measured.json,measured.eligible);
        Page constant=complete(plan,rows(1234,true,false));
        Result rejected=new Result(plan,constant.frames,constant.key,constant.ns);
        assertFalse(rejected.verdict,rejected.eligible);
    }
    @Test public void checkpointMatrixValuesAndReadAllArmsUnderTheSameOriginal()throws Exception{
        Plan plan=plan(true);File dbFile=File.createTempFile("typed-cross-", ".db");
        try(DevelopmentInputCP9.Input data=input(rows(19,false,false))){
            int end=data.rowCount()-121;
            Page first=new Page(plan,ACTION,PROTOCOL,data.inputHash,end);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(dbFile,null)){
                install(db);
                for(int i=0;i<4;i++)first.add(data,end);
                db.beginTransaction();
                try{first.save(db,null);}finally{db.endTransaction();}
                Page empty=new Page(plan,ACTION,PROTOCOL,data.inputHash,end);empty.restore(db);assertEquals(0,empty.first);
                db.beginTransaction();
                try{first.save(db,null);db.setTransactionSuccessful();}finally{db.endTransaction();}
            }
            Result result=null;
            for(int page=1;page<4;page++){
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(dbFile,null)){
                    Page p=new Page(plan(true),ACTION,PROTOCOL,data.inputHash,end);p.restore(db);
                    assertEquals(page*4,p.first);
                    for(int j=0;j<4;j++)p.add(data,end);
                    if(page==3)result=new Result(p.plan,p.frames,p.key,p.ns);
                    db.beginTransaction();
                    try{p.save(db,result);db.setTransactionSuccessful();}finally{db.endTransaction();}
                }
            }
            assertNotNull(result);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(dbFile,null)){
                Page fresh=new Page(plan,ACTION,PROTOCOL,data.inputHash,end);fresh.restore(db);
                assertEquals(N,fresh.first);
                Result replay=new Result(plan,fresh.frames,fresh.key,fresh.ns);
                assertEquals(result.digest,replay.digest);
                verify(db,ACTION,data.inputHash,plan.child.ast.structuralHash,replay);
                assertEquals(N,((Number)StrictCanonicalJson.readContextObject(replay.json).get("samples")).intValue());
                try{new Page(plan,ACTION,PROTOCOL,sha256("wrong"),end).restore(db);fail("another dataset");}
                catch(IllegalStateException expected){assertEquals("R24_CROSS_ROW_BINDING",expected.getMessage());}
                for(int i=0;i<N;i++){
                    Frame row=fresh.frames.get(i);
                    assertEquals(row.values.get(1).get(plan.donor),row.values.get(2).get(plan.at));
                    assertEquals(row.values.get(0).get(1-plan.at),row.values.get(3).get(0));
                    assertEquals(row.raw,compute(plan,data,end-N+i,fresh.key).raw);
                }
                System.out.println("R24_MATRIX_CROSS "+result.verdict+" restored="+fresh.first+" history="+plan.history());
            }
        }finally{SQLiteDatabase.deleteDatabase(dbFile);}
    }
    @Test public void bothLiveBranchesAndConditionalTransitionMagnitudesAreMeasured()throws Exception{
        List<Models.Draw> history=rows(0,true,false);
        // A changing, low entropy prefix with no constant column in either
        // branch. It keeps the conditional selector in regime zero.
        Random rng=new Random(917);
        for(Models.Draw d:history)if(rng.nextDouble()<.35){d.numbers[0]=2;d.numbers[1]=1;}
        Plan p=plan(true);Page page=complete(p,history);
        for(int slot=0;slot<N;slot++){
            int last=479-N+slot,previousOne=0,retained=0;
            for(int i=last-50;i<last;i++){
                if(history.get(i-1).numbers[0]==1){
                    previousOne++;
                    if(history.get(i).numbers[0]==1)retained++;
                }
            }
            double expected=(retained+.5)/(previousOne+5.);
            String observed=page.frames.get(slot).values.get(2).get(p.at);
            assertNotEquals("MISSING",observed);assertEquals(expected,Double.parseDouble(observed),1e-13);
        }
        Result r=new Result(p,page.frames,page.key,page.ns);
        assertTrue(r.verdict,r.eligible);
        assertEquals("BOTH_BRANCHES_MEASURED",r.verdict);
    }
}
