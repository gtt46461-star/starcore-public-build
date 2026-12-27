package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ReportObjectIndexR30.*;

public final class DisplayUse35Test {
    static final String VIEW="R07";
    static final String COMMIT=BuildConfig.SOURCE_COMMIT_R26;
    private static Map<String,Object> chart(Map<String,Object> data){
        var doc=build(Map.of(),Map.of("sourceCommit",COMMIT,"factsReadAt",1L),data);
        for(var item:list(map(doc.get("researchCharts")).get("objects")))
            if(VIEW.equals(map(item).get("objectId")))return map(item);
        throw new AssertionError(VIEW);
    }
    private static Map<String,Object> page(SQLiteDatabase db){
        var spec=ResearchGraphSpecsR30R1.ALL.get(6);
        var original=VisualProofR24.audit(db,spec,new ResearchHeadR24.Reader(db).read(spec,null));
        assertEquals(original.toString(),true,original.get("verified"));
        var heads=Map.of("value",Map.of(VIEW,Map.of("displayR24",original)));
        var proof=map(ChartReadbackR24.capture(db,null,true,heads,null).get(VIEW));
        assertEquals(proof.toString(),true,proof.get("verifiedSource"));
        return proof;
    }
    private static Map<String,Object> read(SQLiteDatabase db,Map<String,Object> page){
        var data=new LinkedHashMap<String,Object>();
        data.put("chartReadbackR24",Map.of(VIEW,page));
        var evidence=ReportSnapshotR30.captureUseR35(db,data,false,true);
        data.put("lifecycleEvidenceR31",Map.of("researchConsumptionR343",evidence));
        return chart(data);
    }
    @Test public void neverTransferTrainingFromAnEarlierRunOfTheSameView()throws Exception{
        var first=ResearchDutyR24AndroidTest.file();
        var other=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 dataset;
            String run;
            Map<String,Object> different;
            try(var db=SQLiteDatabase.openOrCreateDatabase(other,null)){
                StudyPageR24Fixture.moleculeData35(db,2803);
                different=page(db);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(first,null)){
                dataset=StudyPageR24Fixture.moleculeData35(db,2800);
                run=(String)page(db).get("validatedRun");
                assertNotNull(run);assertNotEquals(run,different.get("validatedRun"));
            }
            var child=MoleculeR24AndroidTest.trainOriginal35(first,dataset,run);
            String before=ReportArchiveCP4.hash(first);
            for(int pass=0;pass<2;pass++)try(var db=SQLiteDatabase.openDatabase(first.getCanonicalPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var fresh=page(db);assertEquals(run,fresh.get("validatedRun"));
                var current=read(db,fresh);
                assertEquals(1L,current.get("actualSourceConsumptionReceipts"));
                assertEquals(true,current.get("consumed"));assertNull(current.get("effective"));
                var wrong=read(db,different);
                assertEquals(1L,wrong.get("actualSourceConsumptionReceipts"));
                assertFalse("different study got the first receipt "+run,Boolean.TRUE.equals(wrong.get("consumed")));
                var execution=map(current.get("frameConsumptionR35"));
                assertEquals(run,execution.get("run"));
                assertEquals(child.policyHash(),execution.get("child"));
                assertEquals(true,execution.get("developmentVerified"));
                assertEquals(false,execution.get("independentFuture"));
                assertEquals(false,execution.get("trainedAndUsed"));
                assertEquals("DEVELOPMENT_SCORED",execution.get("state"));
                var text=StudyOutcomeR24.describe(db,run,VIEW,child.policyHash());
                assertTrue(text,text.contains("已训练并用于出手  否")&&text.contains("参数更新 0 步"));
                var changed=new LinkedHashMap<>(fresh);
                changed.put("selectedFrame",StatsR27.sha256("not-the-frame"));
                assertNull(read(db,changed).get("consumed"));
                var unpinned=new LinkedHashMap<String,Object>();
                unpinned.put("chartReadbackR24",Map.of(VIEW,fresh));
                var evidence=ReportSnapshotR30.captureUseR35(db,unpinned,false,false);
                unpinned.put("lifecycleEvidenceR31",Map.of("researchConsumptionR343",evidence));
                assertNull(chart(unpinned).get("consumed"));
                assertThrows(IllegalArgumentException.class,()->ReportSnapshotR30.captureUseR35(db,unpinned,true,false));
                System.out.println("R35_DISPLAY_USE_REOPEN "+pass+" "+JsonR27.write(execution));
            }
            assertEquals(before,ReportArchiveCP4.hash(first));
        }finally{SQLiteDatabase.deleteDatabase(first);SQLiteDatabase.deleteDatabase(other);}
    }
}
