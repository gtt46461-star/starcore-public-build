package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.FactorStudyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static org.junit.Assert.*;

/** Original feature decoder, trainer and freeze contract over a closed
 * engineering prefix. No future performance or access to the app DB. */
public final class FrozenGraphFixtureR24 {
    private FrozenGraphFixtureR24(){}
    public static PITSnapshotContractR952 train(SQLiteDatabase db)throws Exception{
        registry(db);
        var program=compile(db,ModernFamilyFactoryCP12.FactorArm.CROSS_LAG);
        var m=program.manifest;
        List<Models.Draw> prefix=rows(-1).subList(0,AT);
        List<Row> decoded=new ArrayList<>();
        String protocol=sha("GRAPH_SOURCE_TEST"),history;
        try(DevelopmentInputCP9.Input data=input(prefix);
            DevelopmentProductionCP12.FeatureAtomHistoryR79 cursor=
                new DevelopmentProductionCP12.FeatureAtomHistoryR79(data,program.ast.position,
                        RuntimeMemoryGuardR811.algorithmAtomMatrixBudget(),TrainingEvidenceR24.DEV)){
            for(int i=140;i<=560;i++){
                if(i==440)continue;
                decoded.add(DevelopmentProductionCP12.probeRowR24(program,data,i,cursor,protocol));
            }
            history=data.inputHash;
        }
        var shape=DevelopmentProductionCP12.initialShapeR24(program.ast,300,42,issue(560));
        Dataset dataset=new Dataset(shape,protocol,history,m.orderedFeatureIds,m.missingPolicyPerFeature,decoded,300);
        State state=start(dataset);
        while(!state.complete())step(dataset,state);
        assertTrue(state.optimizerSteps()>0);
        var model=finish(dataset,state,sha(dataset.rowsHash+"|graph test"));
        assertEquals(300,model.updates);
        assertNotEquals(model.hash(),CandidateCompilerR952.Model.fromModern(shape).hash());
        String structure=FrozenCandidateAdapterR958.structure(program.ast,model);
        String id=FrozenCandidateAdapterR958.PREFIX+structure.substring(0,24);
        db.execSQL("INSERT INTO r967_frozen_candidate_all VALUES(?,?,?,?,?,?,?,?,'','','',0,?,?)",
                new Object[]{id,id,program.ast.canonical,model.payload(),structure,model.hash(),issue(560),
                        issue(561),System.currentTimeMillis(),dataset.rowsHash});
        return pit(prefix);
    }
}
