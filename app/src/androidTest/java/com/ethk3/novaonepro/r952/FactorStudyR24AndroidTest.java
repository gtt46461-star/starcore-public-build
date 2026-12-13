package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.*;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.FactorArm.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.Program;

@RunWith(AndroidJUnit4.class)
public final class FactorStudyR24AndroidTest {
    static final int AT=568;
    static void registry(SQLiteDatabase db)throws Exception{
        db.execSQL("CREATE TABLE research_matrix_checkpoint_v2(matrix_id,matrix_type,partition_key,window_size,"
                +"feature_manifest_hash,schema_hash,version,through_issue,last_receipt,sample_count,payload,payload_hash,payload_codec)");
        registryAtoms(db);
    }
    static void registryAtoms(SQLiteDatabase db)throws Exception{
        db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,spec_hash,params_json,output_type,min_history,missing_policy,state,family,spec_version,position)");
        Context app=ApplicationProvider.getApplicationContext();int needed=4;
        try(BufferedReader r=new BufferedReader(new InputStreamReader(app.getAssets().open("cp4_atom_registry.jsonl"),"UTF-8"))){
            String line;
            while(needed>0&&(line=r.readLine())!=null){
                if(!line.contains("\"position\":3,")||!(line.contains("\"family\":\"FREQUENCY\"")&&line.contains("\"digit\":0,")
                        &&(line.contains("\"window\":20}")||line.contains("\"window\":120}")||line.contains("\"window\":50}"))
                        ||line.contains("\"family\":\"ENTROPY\"")&&line.contains("\"window\":20}")))continue;
                AtomSpecCP4 s=AtomSpecCP4.fromAssetLine(line);
                db.execSQL("INSERT INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{s.atomId,s.specHash,
                        s.canonicalSpec,s.outputType,s.minimumHistory,s.missingPolicy,s.state,s.family,s.version,s.position});
                needed--;
            }
        }
        assertEquals(0,needed);
    }
    static Program compile(Proposal p){return CandidateCompilerR952.compile(p.ast,p.ast.graphSpec.manifest,p.specs);}
    static Program compile(SQLiteDatabase db,FactorArm arm){return compile(factorR24(db,3,0,arm));}
    static PITSnapshotContractR952 pit(List<Models.Draw> rows){
        StringBuilder b=new StringBuilder("R958_PIT_V2|").append(issue(AT));
        for(int i=AT-1;i>=0;i--)b.append('|').append(rows.get(i).issue).append(':').append(rows.get(i).numbersText());
        return PITSnapshotContractR952.fromFrozenHistory(issue(AT),rows.subList(0,AT),sha(b.toString()));
    }
    static DevelopmentInputCP9.Input input(List<Models.Draw> rows)throws Exception{
        DevelopmentInputCP9.Header h=new DevelopmentInputCP9.Header(StrictCanonicalJson.writeContext(fields(
                "revision","SCDEV1","game","PK10","build","test","scheduleRevision","fixture",
                "bindings",Collections.emptyList(),"sourceManifestHash",sha("factor-study"))));
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DevelopmentInputCP9.Receipt r=DevelopmentInputCP9.write(bytes,h,rows);
        return DevelopmentInputCP9.read(new ByteArrayInputStream(bytes.toByteArray()),bytes.size(),r.inputHash,h,new MemoryBudgetCP4(8L<<20));
    }
    static List<Models.Draw> rows(int change){
        List<Models.Draw> out=new ArrayList<>();
        for(int i=0;i<600;i++){
            Models.Draw d=row(i);
            if(i==change){int tmp=d.numbers[3];d.numbers[3]=d.numbers[4];d.numbers[4]=tmp;}
            assertTrue(d.isValid());out.add(d);
        }
        return out;
    }
    static double reference(List<Models.Draw> rows,int position){
        int prior=rows.get(AT-1).numbers[position-1],denominator=0,numerator=0;
        for(int i=AT-50;i<AT;i++)if(rows.get(i-1).numbers[position-1]==prior){
            denominator++;if(rows.get(i).numbers[2]==1)numerator++;
        }
        return (numerator+.5)/(denominator+5);
    }
    static double evaluate(SQLiteDatabase db,Program p,List<Models.Draw> rows,int source)throws Exception{
        double expected=reference(rows,source);
        MatrixBindingsCP12.Ref ref=MatrixBindingsCP12.validate(p.ast,p.manifest).get(0);
        assertArrayEquals(new int[]{source,1},ref.metricSourceCP13(3));assertEquals(3,p.ast.position);
        MatrixBindingsCP12.Frozen read=MatrixBindingsCP12.capture(db,p,pit(rows)).get(ref.node());
        assertEquals(ref.partition(3),read.partition);assertTrue(read.present);assertEquals(50,read.window);
        assertEquals(issue(AT-1),read.throughIssue);assertEquals(expected,read.value,0);
        try(DevelopmentInputCP9.Input in=input(rows)){
            TypedAtomMoleculeGraphR930.Value train=MatrixHistoricalDrawCP12.evaluateCP12(p,in,AT).get(ref.node());
            assertTrue(train.present(0));assertEquals(read.value,train.valuesCopy()[0],0);
            assertEquals(read.throughIssue,train.maxSourceIssue);
        }
        return read.value;
    }
    @Test public void crossInputAndOnlyCrossInputDependsOnFourthPositionBeforeCutoff()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            registry(db);
            Program own=compile(db,OWN_LAG),cross=compile(db,CROSS_LAG);
            List<Models.Draw> original=rows(-1),before=rows(AT-1),future=rows(AT+1);
            double a=evaluate(db,own,original,3),b=evaluate(db,cross,original,4);
            assertEquals(a,evaluate(db,own,before,3),0);
            assertNotEquals(b,evaluate(db,cross,before,4),0);
            assertEquals(b,evaluate(db,cross,future,4),0);assertEquals(a,evaluate(db,own,future,3),0);
            assertEquals(b,evaluate(db,cross,rows(AT),4),0);
            assertThrows(IllegalArgumentException.class,()->PITSnapshotContractR952.fromFrozenHistory(
                    issue(AT),original.subList(0,AT+1),sha("forged target")));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void removingInteractionRemovesBothItsValueAndItsPresenceBit()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            registry(db);Program base=compile(db,WITHOUT_INTERACTION),product=compile(db,WITH_INTERACTION);
            assertEquals(120,base.manifest.requiredHistory);assertEquals(120,product.manifest.requiredHistory);
            assertEquals(4,base.manifest.inputDimension);assertEquals(6,product.manifest.inputDimension);
            assertEquals(3,product.specs.size());assertEquals(5,product.ast.graphSpec.nodes.size());
            assertEquals(2,base.manifest.orderedFeatureIds.size());assertEquals(3,product.manifest.orderedFeatureIds.size());
            assertEquals(base.manifest.orderedFeatureIds,product.manifest.orderedFeatureIds.subList(0,2));
            assertEquals(CandidateCompilerR952.ModelKind.SOFTMAX_LINEAR,product.ast.graphSpec.modelKind);
            assertNotEquals(product.ast.semanticHashCP12,base.ast.semanticHashCP12);
            assertThrows(IllegalArgumentException.class,()->factorR24(db,11,0,WITH_INTERACTION));
            assertThrows(IllegalArgumentException.class,()->factorR24(db,3,10,WITHOUT_INTERACTION));
            assertThrows(IllegalArgumentException.class,()->CandidateCompilerR952.compile(product.ast,base.manifest,base.specs));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static void catalog(SQLiteDatabase db)throws Exception{
        registry(db);
        FactorStudyR24.install(db);
        db.execSQL("CREATE TABLE research_finding_v2(finding_id TEXT PRIMARY KEY,game_code,candidate_version,source_issue,"
                +"episode_start_issue,problem_type,severity,evidence_hash,evidence_json,hypothesis,falsification_test,state,created_at,updated_at)");
        db.execSQL("CREATE TABLE research_action_v2(action_id TEXT PRIMARY KEY,finding_id,action_type,operator,proposal_json,"
                +"evidence_hash,seed,parent_hashes_json,protocol_hash,planned_endpoint,alpha_identity,state)");
        db.execSQL("CREATE TABLE research_action_input_boundary_cp12(action_id TEXT PRIMARY KEY,source,target,p,e,at)");
    }
    @Test public void openingCannotDisplaceExistingWorkOrRetryAStalledPair()throws Exception{
        File file=file();
        try(SQLiteDatabase db=open(file)){
            catalog(db);
            db.execSQL("CREATE TABLE r952_candidate(id INTEGER PRIMARY KEY)");
            db.execSQL("CREATE TABLE "+TrainingEvidenceR24.FIT+"(id INTEGER PRIMARY KEY)");
            assertFalse(FactorStudyR24.founding(db,false,1));
            assertFalse(FactorStudyR24.founding(db,true,2));
            assertTrue(FactorStudyR24.founding(db,true,1));
            db.execSQL("INSERT INTO r952_candidate VALUES(1)");
            assertFalse(FactorStudyR24.founding(db,true,1));
            db.execSQL("DELETE FROM r952_candidate");
            db.execSQL("INSERT INTO "+TrainingEvidenceR24.FIT+" VALUES(1)");
            assertFalse(FactorStudyR24.founding(db,true,1));
            db.execSQL("DELETE FROM "+TrainingEvidenceR24.FIT);
            FactorStudyR24.Arm original=new FactorStudyR24.Arm(db,0,0,issue(AT));
            tx(db,()->original.insert(db,10));
            assertFalse(FactorStudyR24.founding(db,true,1));
            FactorStudyR24.Pending p=FactorStudyR24.next(db,11);
            assertTrue(FactorStudyR24.openingSide(true,2,p));
            assertFalse(FactorStudyR24.openingSide(false,2,p));
            assertFalse(FactorStudyR24.openingSide(true,4,p));
            tx(db,()->p.update(db,"PENDING","WAIT_INPUT_IO",20,null,null));
            assertFalse(FactorStudyR24.openingSide(true,3,FactorStudyR24.next(db,20)));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void pairedCommitSurvivesRestartAndRefusesSubstitutionOrStaleWriter()throws Exception{
        File f=file();String t=FactorStudyR24.TABLE;
        try{
            FactorStudyR24.Pending old;
            try(SQLiteDatabase db=open(f)){
                catalog(db);
                FactorStudyR24.Arm a=new FactorStudyR24.Arm(db,0,0,issue(AT));
                FactorStudyR24.Arm b=new FactorStudyR24.Arm(db,0,1,issue(AT));
                FactorStudyR24.Arm other=new FactorStudyR24.Arm(db,0,1,issue(AT+1));
                db.beginTransaction();
                try{
                    a.insert(db,10);
                    assertThrows(RuntimeException.class,()->other.insert(db,11));
                }finally{db.endTransaction();}
                assertEquals(0,FactorStudyR24.nextPair(db));
                assertEquals("0",value(db,"SELECT count(*) FROM research_action_input_boundary_cp12"));
                db.beginTransaction();
                try{a.insert(db,12);b.insert(db,12);db.setTransactionSuccessful();}finally{db.endTransaction();}
                assertEquals("2",value(db,"SELECT count(*) FROM research_action_input_boundary_cp12 WHERE source='"
                        +issue(AT)+"' AND target='"+issue(AT+1)+"'"));
                assertEquals("2",value(db,"SELECT count(DISTINCT evidence_hash) FROM research_action_v2 WHERE parent_hashes_json='[]'"));
                old=FactorStudyR24.next(db,12);
                assertEquals(0,old.side);assertTrue(old.owns(db));
                old.update(db,"PENDING","WAIT_INPUT_IO",200,null,null);
                assertFalse(old.owns(db));
                assertThrows(IllegalStateException.class,()->old.update(db,"REJECTED","STALE",0,null,null));
                assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+t+" SET ast_hash='x',generation=generation+1"));
                assertThrows(RuntimeException.class,()->db.execSQL("INSERT OR REPLACE INTO "+t+" SELECT * FROM "+t));
                assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM "+t));
            }
            try(SQLiteDatabase db=open(f)){
                FactorStudyR24.install(db);
                assertEquals(1,FactorStudyR24.nextPair(db));assertFalse(old.owns(db));
                FactorStudyR24.Pending b=FactorStudyR24.next(db,100);
                assertEquals(1,b.side);
                b.update(db,"REJECTED","INCOMPATIBLE_ABI",0,null,null);
                assertNull(FactorStudyR24.next(db,199));
                FactorStudyR24.Pending a=FactorStudyR24.next(db,200);
                assertEquals(0,a.side);assertEquals(1,a.generation);assertEquals(old.action,a.action);
                assertEquals(a.ast,new FactorStudyR24.Arm(db,0,0,a.source).graph.ast.canonical);
                assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+t+
                        " SET state='PENDING',generation=generation+1 WHERE side=1"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
