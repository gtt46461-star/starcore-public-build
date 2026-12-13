package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.Program;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.*;

/** MX02. Fixture observations have no formal, future or monetary status. */
@RunWith(AndroidJUnit4.class)
public final class MatrixPrefixR24AndroidTest {
    static final Type CONDITIONAL=Type.ConditionalTransitionMatrix;
    static final String SELECTOR="POSLAG_1_REGIME_1",METRIC="row1_9~0";
    static PITSnapshotContractR952 pit(List<Models.Draw> rows,int n){
        StringBuilder b=new StringBuilder("R958_PIT_V2|").append(issue(n));
        for(int i=n-1;i>=0;i--)b.append('|').append(rows.get(i).issue).append(':').append(rows.get(i).numbersText());
        return PITSnapshotContractR952.fromFrozenHistory(issue(n),rows.subList(0,n),sha(b.toString()));
    }
    static MatrixBindingsCP12.Ref ref(Type type,int w,String selector,String metric){
        return new MatrixBindingsCP12.Ref(new FeatureManifestR952.MatrixRef(fields("type",type.name(),
                "partitionRule","CP12/"+w+"/"+selector+"/"+metric+"/n0",
                "manifest",MatrixBindingsCP12.specManifest(type,w,selector,metric))));
    }
    static Spec spec(MatrixBindingsCP12.Ref ref){
        return new Spec(ref.type,ref.partition(3),ref.window,ref.manifest);
    }
    static Program conditional(SQLiteDatabase db){
        Program p=FactorStudyR24AndroidTest.compile(db,ModernFamilyFactoryCP12.FactorArm.OWN_LAG);
        String prior=p.manifest.matrixSpecRefs.get(0).manifest;
        String graph=p.ast.canonical.replace(prior,MatrixBindingsCP12.specManifest(CONDITIONAL,50,SELECTOR,METRIC))
                .replace("CP12/50/POSLAG_1/sourceSmoothedRowV2~0/","CP12/50/"+SELECTOR+"/"+METRIC+"/")
                .replace("\"TransitionMatrix\"","\"ConditionalTransitionMatrix\"")
                .replace("\"requiredHistory\":120","\"requiredHistory\":150");
        Map<String,Object> tree=new TreeMap<>(StrictCanonicalJson.readObject(graph.substring(5)));
        tree.put("featureManifest",new TreeMap<>(CandidateAstR952.object(tree.get("featureManifest"))));
        FeatureMetadataR82.decorate(tree,p.specs);
        CandidateAstR952 ast=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(tree));
        return CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,p.specs);
    }
    static Sample slot(int i){
        return new Sample(MatrixSourceRouterCP12.issueOrdinal(issue(i)),0,(i+1)%10,(i+2)%10,1,0,0,0,0,0);
    }
    static CheckpointCP4 partial(Spec spec,int missing){
        State state=empty(spec);
        for(int i=missing<0?140:100;i<150;i++)if(i!=missing){
            Sample s=slot(i);apply(state,s.ordinal,s,null);
            if(i==144)state=decode(spec,encode(state));
        }
        return new CheckpointCP4(spec.type.name(),spec.partition,spec.window,spec.manifest,
                SCHEMA_HASH,0,issue(149),sha("sparse/"+missing),state.samples(),encode(state));
    }
    static void store(SQLiteDatabase db,CheckpointCP4 cp){
        db.execSQL("INSERT INTO research_matrix_checkpoint_v2(matrix_id,matrix_type,partition_key,window_size,"
                +"feature_manifest_hash,schema_hash,version,through_issue,last_receipt,sample_count,payload,payload_hash,payload_codec)"
                +" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,'BINARY_V1')",new Object[]{cp.matrixId,cp.matrixType,cp.partitionKey,
                cp.windowSize,cp.featureManifestHash,cp.schemaHash,cp.version,cp.throughIssue,cp.lastReceipt,cp.sampleCount,cp.payload(),cp.payloadHash});
    }
    @Test public void realGraphReadsTheSamePrefixAcrossRestartAndNeverRewritesSparseEvidence()throws Exception{
        File f=file();
        List<Models.Draw> rows=FactorStudyR24AndroidTest.rows(-1);
        int at=150;
        try{
            try(SQLiteDatabase db=open(f)){
                FactorStudyR24AndroidTest.registry(db);
                Spec s=spec(ref(CONDITIONAL,50,SELECTOR,METRIC));
                CheckpointCP4 sparse=partial(s,-1);
                Map<String,double[]> old=metrics(decode(s,sparse.payload()));
                assertEquals(1,old.get("rowSupport1_9")[0],0);
                assertEquals(.25,old.get("row1_9")[0],0);
                store(db,sparse);
            }
            try(SQLiteDatabase db=open(f)){
                Program p=conditional(db);
                MatrixBindingsCP12.Ref r=MatrixBindingsCP12.validate(p.ast,p.manifest).get(0);
                Spec s=spec(r);
                PITSnapshotContractR952 before=pit(rows,at);
                CheckpointCP4 read=MatrixBindingsCP12.inputR22(db,r,3,s,before);
                assertEquals(issue(149),read.throughIssue);
                assertArrayEquals(partial(s,0).payload(),read.payload());
                assertEquals(5,metrics(decode(s,read.payload())).get("rowSupport1_9")[0],0);
                MatrixBindingsCP12.Frozen frozen=MatrixBindingsCP12.capture(db,p,before).get(r.node());
                assertEquals(.55,frozen.value,0);assertTrue(frozen.present);
                try(DevelopmentInputCP9.Input data=FactorStudyR24AndroidTest.input(rows)){
                    TypedAtomMoleculeGraphR930.Value v=MatrixHistoricalDrawCP12.evaluateCP12(p,data,at).get(r.node());
                    assertEquals(frozen.value,v.valuesCopy()[0],0);assertEquals(frozen.bindingHash,v.sourceHash);
                }
                assertEquals("10",value(db,"SELECT sample_count FROM research_matrix_checkpoint_v2"));
                db.execSQL("DELETE FROM research_matrix_checkpoint_v2");
                store(db,partial(s,118));
                assertEquals("49",value(db,"SELECT sample_count FROM research_matrix_checkpoint_v2"));
                Collections.swap(rows,at,at+1);
                assertEquals(frozen.bindingHash,MatrixBindingsCP12.capture(db,p,pit(rows,at)).get(r.node()).bindingHash);
                assertEquals("49",value(db,"SELECT sample_count FROM research_matrix_checkpoint_v2"));
                rows.remove(127);Models.Draw earlier=row(9);earlier.issue=issue(-1);rows.add(0,earlier);
                PITSnapshotContractR952 gap=pit(rows,at);
                assertThrows(IllegalArgumentException.class,()->MatrixBindingsCP12.capture(db,p,gap));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void totalRequiredHistoryIncludesLagAndWarmup(){
        assertEquals(5000,MatrixHistoricalDrawCP12.minimumHistoryCP12(ref(CONDITIONAL,4900,SELECTOR,METRIC)));
        assertEquals(5000,MatrixHistoricalDrawCP12.minimumHistoryCP12(ref(Type.TransitionMatrix,4998,"POSLAG_2","row0_9~0")));
        assertThrows(IllegalArgumentException.class,()->ref(CONDITIONAL,4901,SELECTOR,METRIC));
        assertThrows(IllegalArgumentException.class,()->ref(CONDITIONAL,50,SELECTOR,"row2_9~0"));
        assertThrows(IllegalArgumentException.class,()->ref(Type.TransitionMatrix,5000,"POSLAG_1","row0_9~0"));
        assertThrows(IllegalArgumentException.class,()->ref(Type.DriftMatrix,2501,"POSITION","js"));
    }
}
