package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.PreparedTurnsR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;

@RunWith(AndroidJUnit4.class)
public final class DatasetQueueR24AndroidTest {
    static CandidateCompilerR952.Program linear()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        AtomSpecCP4 a=null;
        try(BufferedReader r=new BufferedReader(new InputStreamReader(context.getAssets().open("cp4_atom_registry.jsonl"),"UTF-8"))){
            String s;
            while((s=r.readLine())!=null){
                if(!s.contains("\"FREQUENCY\""))continue;
                a=AtomSpecCP4.fromAssetLine(s);
                if(a.position==1&&a.minimumHistory==20)break;
            }
        }
        assertNotNull(a);assertEquals(20,a.minimumHistory);
        String norm="TRAIN_ONLY_ZSCORE_V1";
        Map<String,Object> node=fields("id","n0","operator","ATOM","outputType","DOUBLE","atomId",a.atomId,
                "stage","FROZEN_PREDRAW","unit","dimensionless","parents",new ArrayList<>(),"parameters",new ArrayList<>());
        Map<String,Object> graph=fields("version",3,"compilerRevision","AST3_CP4_1","game",ReleaseManifestR926.GAME_CODE,
                "position",1,"family","LINEAR","modelKind","SOFTMAX_LINEAR","normalizerPolicy",norm,"nodes",List.of(node),
                "featureOutputIds",List.of("n0"),"outputId","@MODEL","inputDimension",2,"experts",new ArrayList<>());
        graph.put("featureManifest",fields("revision","CP4_FEATURE_1","graphHash",CandidateAstR952.hashGraphKernelWithoutManifest(graph),
                "orderedFeatureIds",List.of("n0"),"featureTypes",List.of("DOUBLE"),"requiredHistory",20,
                "atomSpecHashes",List.of(a.specHash),"bindingHashes",new ArrayList<>(),"matrixSpecRefs",new ArrayList<>(),
                "normalizerPolicy",norm,"missingPolicyPerFeature",List.of("MASK"),"inputDimension",2,"estimatedStateBytes",8*1024*1024));
        FeatureMetadataR82.decorate(graph,List.of(a));
        CandidateAstR952 ast=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(graph));
        return CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,List.of(a));
    }
    @Test public void fullPageDecodeSurvivesYieldAndNeverDefeatsGuardChanges()throws Exception{
        File f=fresh();
        CandidateCompilerR952.Program program=linear();
        MemoryBudgetCP4 model=new MemoryBudgetCP4(8L<<20);
        List<DevelopmentTrainerCP9.Row> expected=new ArrayList<>();
        try(SQLiteDatabase db=PreparedTurnsR24AndroidTest.open(f)){
            setupQueue(db,1);
            db.execSQL("UPDATE research_training_protocol_v2 SET train_n=300,validation_first=?,validation_last=?",
                    new Object[]{issue(301),issue(420)});
            for(int k=0;k<420;k+=32){
                Lease lease=FeatureProofR24AndroidTest.next(db);
                Protocol p=readProtocol(db,lease);
                FeaturePrefix before=FeatureProofR24.read(db,lease,p,Long.MAX_VALUE);
                assertEquals(k,before.next);
                List<FeatureRow> page=new ArrayList<>();
                String hash=before.hash;
                for(int i=k;i<420&&i<k+32;i++){
                    DevelopmentTrainerCP9.Row row=new DevelopmentTrainerCP9.Row(issue(i<300?i:i+1),sha("raw"+i),
                            new double[]{(i%7)/20.0},new boolean[]{true},i%10+1);
                    expected.add(row);
                    FeatureRow value=FeatureRow.of(lease,i,i<300?"TRAIN":"VALIDATION",row,sha("source"+i));
                    page.add(value);hash=sha(hash+"|"+value.hash);
                }
                String tip=hash;
                tx(db,()->assertTrue(commitFeaturePage(db,lease,p,before,page,tip)));
            }
            Lease l=FeatureProofR24AndroidTest.next(db);
            Protocol p=readProtocol(db,l);
            FeaturePrefix full=FeatureProofR24.read(db,l,p,Long.MAX_VALUE);
            assertEquals(420,full.next);assertTrue(full.applies(db));
            long bytes=datasetBytesCP12(300,1);
            try(MemoryBudgetCP4.Lease reserved=model.acquire(bytes)){
                try{
                    readDatasetR24(db,l,p,full,program,model,bytes,System.nanoTime()-1);
                    fail("Past deadline");
                }catch(Wait wait){assertEquals("TRAIN_DATASET_PAGE",wait.reason);}
                DevelopmentTrainerCP9.Dataset d=readDatasetR24(db,l,p,full,program,model,bytes,Long.MAX_VALUE);
                assertEquals(new DevelopmentTrainerCP9.Dataset(d.shape,l.sequence,l.inputHash,List.of("n0"),
                        List.of("MASK"),expected,300).rowsHash,d.rowsHash);
                assertSame(d,readDatasetR24(db,l,p,full,program,model,bytes,Long.MAX_VALUE));
                model.trimReusableR24();
                DevelopmentTrainerCP9.Dataset rebuilt=readDatasetR24(db,l,p,full,program,model,bytes,Long.MAX_VALUE);
                assertNotSame(d,rebuilt);assertEquals(d.rowsHash,rebuilt.rowsHash);
                String sql=value(db,"SELECT sql FROM sqlite_master WHERE name='cp12_feature_no_update'");
                db.execSQL("DROP TRIGGER cp12_feature_no_update");
                db.execSQL("UPDATE research_training_feature_row_cp11 SET actual_number=1 WHERE row_index=123");
                db.execSQL(sql);
                try{readDatasetR24(db,l,p,full,program,model,bytes,Long.MAX_VALUE);fail("Stale guard");}
                catch(Wait wait){assertEquals("TRAIN_PREFIX_SCHEMA_CHANGED",wait.reason);}
                try{FeatureProofR24.read(db,l,p,Long.MAX_VALUE);fail("Tampered label");}
                catch(IllegalStateException rejected){assertEquals("TRAIN_FEATURE_PROOF_CONFLICT",rejected.getMessage());}
            }
            model.trimReusableR24();
            assertEquals(0,model.used());
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
