package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.CandidateCalibrationR932.*;

@RunWith(AndroidJUnit4.class)
public class ScoreSeparationR24AndroidTest {
    private static String hash(String s){return V51ChecksumEngine.sha256(s);}
    private static String issue(int n){return TargetIssueResolver.fromSequenceOrdinalSU1(
            TargetIssueResolver.sequenceOrdinalSU1("202601010001")+n);}
    private static void tx(SQLiteDatabase db,Runnable r){
        db.beginTransaction();
        try{r.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    private static String seed(SQLiteDatabase db,int positives){
        schema(db);
        db.execSQL("CREATE TABLE "+ResearchMultiplicityR932.IDENTITY+"(hypothesis_hash,structure_hash,candidate_key)");
        String numbers=",n1,n2,n3,n4,n5,n6,n7,n8,n9,n10";
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_DRAWS+"(issue TEXT PRIMARY KEY,open_time,dirty"+numbers+")");
        db.execSQL("CREATE TABLE "+DrawDependencyInputCP12.TABLE+"(issue TEXT PRIMARY KEY"+numbers+")");
        db.execSQL("CREATE TABLE "+FixedResearchWindowR932.CHAMPION+"(target_issue,prediction_hash,input_hash,"
                +"selection_hash,bundle_hash,position,n1,n2,n3,frozen_at)");
        db.execSQL("CREATE TABLE "+ChampionProbabilityEvidenceR82.TABLE+"(target_issue,bundle_hash,champion_prediction_hash,"
                +"input_hash,selection_hash,position,n1,n2,n3,probability,calibration_hash,status,proof_json,proof_hash,frozen_at)");
        String key="test:rank",structure=hash("structure"),bundle=hash("bundle"),selector=hash("selector");
        db.execSQL("INSERT INTO "+ResearchMultiplicityR932.IDENTITY+" VALUES(?,?,?)",new Object[]{hash(key),structure,key});
        String study=study(db,key,structure,bundle,selector);
        db.execSQL("INSERT INTO "+STUDY+" VALUES(?,?,241,241,'READY',?)",new Object[]{study,key,issue(0)});
        for(int i=0;i<241;i++){
            long time=1767225600000L+i*60000L;
            int hit=(i<120?i%40<positives:i>120&&(i-121)%40<positives)?1:0;
            String target=issue(i);
            db.execSQL("INSERT INTO "+DbHelper.TABLE_DRAWS+" VALUES(?,?,0,"+(hit==1?"1,2,3,4":"4,2,3,1")+",5,6,7,8,9,10)",
                    new Object[]{target,time});
            db.execSQL("INSERT INTO "+OBS+" VALUES(?,?,?,?,?,?,0.4,1,1,2,3,?,?,?)",
                    new Object[]{study,target,key,structure,bundle,selector,hash(target),time-1,hit});
        }
        return study;
    }
    @Test public void twoConstantScoreModelsCanBeCalibratedButHaveNoSeparation()throws Exception{
        Context ctx=ApplicationProvider.getApplicationContext();
        for(int positives:new int[]{11,12}){
            File f=File.createTempFile("separation-r24-",".db",ctx.getCacheDir());
            String[] study={null};
            try{
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    tx(db,()->study[0]=seed(db,positives));
                    FitSnapshot snap=loadFit(db,study[0]);
                    assertNotNull(snap);
                    JSONObject prior=ResearchLogisticCalibrationR932.fitCompared(snap.scores,snap.hits);
                    double[] flipped=snap.hits.clone();
                    for(int i=120;i<241;i++)flipped[i]=1-flipped[i];
                    assertEquals(prior.toString(),ResearchLogisticCalibrationR932.fitCompared(snap.scores,flipped).toString());
                    String json=fitModel(snap);
                    JSONObject model=new JSONObject(json),support=model.getJSONObject(ScoreSeparationR24.FIELD);
                    assertEquals("CALIBRATION_QUALIFIED",model.getString("quality_state"));
                    assertEquals("CONSTANT_SCORE",support.getJSONObject("raw").getString("status"));
                    assertEquals(positives*3,support.getJSONObject("raw").getInt("hits"));
                    assertEquals(.5,support.getJSONObject("calibrated").getDouble("auc"),0);
                    assertTrue(support.isNull("outer_below"));
                    assertEquals(120,support.getJSONArray("positions").getJSONObject(0).getInt("n"));
                    assertTrue(support.getJSONArray("positions").getJSONObject(1).isNull("brier"));
                    db.execSQL("UPDATE "+OBS+" SET position=2 WHERE target_issue=?",new Object[]{issue(160)});
                    try{tx(db,()->publishFit(db,snap,json));fail();}
                    catch(IllegalStateException expected){assertEquals("R24_CAL_INPUT_LABEL",expected.getMessage());}
                    // Position five preserves the miss. A consistent label still
                    // cannot mask replacement of a row used by the original fit.
                    db.execSQL("UPDATE "+OBS+" SET position=5 WHERE target_issue=?",new Object[]{issue(160)});
                    try{tx(db,()->publishFit(db,snap,json));fail();}
                    catch(IllegalStateException expected){assertEquals("R948_CAL_FIT_SOURCE_CHANGED",expected.getMessage());}
                    db.execSQL("UPDATE "+OBS+" SET position=1 WHERE target_issue=?",new Object[]{issue(160)});
                    tx(db,()->assertTrue(publishFit(db,snap,json)));
                    tx(db,()->assertFalse(publishFit(db,snap,json)));
                }
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    Map<String,Object> report=ScoreSeparationR24.report(db);
                    assertEquals("MEASURED",report.get("status"));
                    assertTrue(report.get("note").toString().contains("恒定"));
                    try(Cursor c=db.rawQuery("SELECT count(*) FROM "+MODEL+" WHERE study_hash=?",study)){
                        assertTrue(c.moveToFirst());assertEquals(1,c.getInt(0));
                    }
                }
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }
}
