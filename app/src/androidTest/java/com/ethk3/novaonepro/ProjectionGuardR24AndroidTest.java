package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Replacing even the complete cache address cannot confer ownership of an observation. */
@RunWith(AndroidJUnit4.class)
public final class ProjectionGuardR24AndroidTest {
    static String[] load(SQLiteDatabase db,String id){
        try(Cursor q=db.rawQuery("SELECT run_id,payload_json,frame_id,payload_hash FROM r30r1_chart_cache "+
                "WHERE view_id=? ORDER BY updated_at DESC,frame_id LIMIT 1",new String[]{id})){
            assertTrue(id,q.moveToFirst());
            return new String[]{q.getString(0),q.getString(1),q.getString(2),q.getString(3)};
        }
    }

    static void replace(SQLiteDatabase db,String id,String[] before,String key,Object value,boolean rehash){
        @SuppressWarnings("unchecked") Map<String,Object> frame=(Map<String,Object>)JsonR27.parse(before[1]);
        Object old=frame.put(key,value);
        assertNotEquals(key,JsonR27.write(old),JsonR27.write(value));
        String body=JsonR27.write(frame),hash=StatsR27.sha256(body);
        db.execSQL("UPDATE r30r1_chart_cache SET payload_json=?,payload_hash=?,frame_id=? WHERE view_id=? AND run_id=?",
                new Object[]{body,rehash?hash:before[3],rehash?hash:before[2],id,before[0]});
    }

    private static void check(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,String state){
        ResearchVisualDataR82.Panel panel=new ResearchWorkbenchRepositoryR30R1.Page(db,spec.group).read(spec,null);
        Map<String,Object> proof=VisualProofR24.audit(db,spec,new ResearchHeadR24.Reader(db).read(spec,null));
        String message=spec.id+" "+proof+" "+panel.note;
        assertEquals(message,state,proof.get("status"));
        boolean valid=state.equals("DISPLAY_RECOMPUTED_FROM_ORIGINAL");
        assertEquals(message,valid,proof.get("verified"));
        if(valid){
            assertNotEquals(message,"READ_ERROR",panel.status);
            assertNotEquals(message,"HISTORICAL_ABI",panel.status);
            assertNotEquals(message,"WAITING_ANALYSIS",panel.status);
        }else{
            assertEquals(message,state.equals("CURRENT_FRAME_MISSING")?"WAITING_ANALYSIS":"READ_ERROR",panel.status);
            assertEquals(message,0,panel.finitePointCount);
        }
    }

    private static void edits(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,String[] before){
        String id=spec.id;
        check(db,spec,"DISPLAY_RECOMPUTED_FROM_ORIGINAL");
        Map<String,Object> edits=new LinkedHashMap<>();
        edits.put("runId",StatsR27.sha256("foreign"));edits.put("reason","FAKE_GAIN");
        edits.put("throughOrdinal",-1);edits.put("role","FUTURE");
        edits.put("datasetHash",StatsR27.sha256("unowned"));edits.put("observedUnitR24","FUTURE_WIN");
        edits.put("points",Collections.singletonList(Arrays.asList(0,1,1.0)));
        if(id.equals("R06")){
            edits.put("advice","UNREGISTERED");edits.put("mean",42);
            edits.put("completeBlocks",800);edits.put("lower95",12);
        }
        for(Map.Entry<String,Object> e:edits.entrySet()){
            db.beginTransaction();
            try{
                replace(db,id,before,e.getKey(),e.getValue(),true);
                check(db,spec,"DISPLAY_REJECTED");
            }finally{db.endTransaction();}
        }
        db.beginTransaction();
        try{replace(db,id,before,"reason","FORGED",false);check(db,spec,"DISPLAY_REJECTED");}
        finally{db.endTransaction();}
        check(db,spec,"DISPLAY_RECOMPUTED_FROM_ORIGINAL");
        System.out.println("R24_ORIGINAL_GUARD "+id+" rehashed="+edits.size()+" raw=1 recovered=1");
    }

    @Test public void lateCacheCannotSupersedeCommittedHeadAndMissingIsExplicit()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ResearchGraphSpecsR30R1.Spec spec=ResearchGraphSpecsR30R1.ALL.get(4);
            ReplayDatasetR27 d=ResearchHeadR24AndroidTest.create(db);
            ResearchHeadR24AndroidTest.publish(db,d);
            String[] before=load(db,spec.id);
            edits(db,spec,before);
            db.execSQL("INSERT INTO r30r1_analysis_run SELECT 'late',?,policy_hash,role,source_commit,source_revision,"+
                    "from_ordinal,through_ordinal,contract_hash,status,summary_json,recorded_at+100 FROM r30r1_analysis_run WHERE run_id=?",
                    new Object[]{StatsR27.sha256("datasetB"),before[0]});
            db.execSQL("INSERT INTO r30r1_chart_cache SELECT view_id,'late','late','{}','late',updated_at+100 "+
                    "FROM r30r1_chart_cache WHERE view_id='R05' AND run_id=?",new Object[]{before[0]});
            check(db,spec,"DISPLAY_RECOMPUTED_FROM_ORIGINAL");
            db.execSQL("DELETE FROM r30r1_chart_cache WHERE view_id='R05' AND run_id=?",new Object[]{before[0]});
            check(db,spec,"CURRENT_FRAME_MISSING");
        }
    }

    @Test public void numericalAndActionSubstitutionRejectedOnBothStudies()throws Exception{
        for(int index:new int[]{5,6})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ResearchGraphSpecsR30R1.Spec spec=ResearchGraphSpecsR30R1.ALL.get(index);
            if(index==6)StudyPageR24Fixture.currentMolecule(db);
            else StudyPageR24Fixture.build(db,spec);
            edits(db,spec,load(db,spec.id));
        }
    }
}
