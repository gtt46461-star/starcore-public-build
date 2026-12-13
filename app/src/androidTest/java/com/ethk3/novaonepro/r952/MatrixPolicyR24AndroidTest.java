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
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.*;
import static com.ethk3.novaonepro.r952.MatrixSourceRouterCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSourceR24AndroidTest.enqueue;
import static com.ethk3.novaonepro.r952.MatrixPairR24AndroidTest.setupPairs;
import static com.ethk3.novaonepro.r952.MatrixPolicyViewsCP12.View;

@RunWith(AndroidJUnit4.class)
public final class MatrixPolicyR24AndroidTest {
    static final String A=sha("A");
    static final Type[] TYPES={Type.CandidateWindowMatrix,Type.CandidateErrorMatrix,Type.ConfidenceMatrix,Type.ResidualMatrix};
    static void original(SQLiteDatabase db){
        setupPairs(db);RollingFixtureR24.save(db,row(10));
        for(String name:new String[]{"score REAL","candidate_id TEXT","input_hash TEXT"})
            db.execSQL("ALTER TABLE r958_frozen_predraw ADD COLUMN "+name);
        for(String name:new String[]{"payload TEXT","prediction_hash TEXT","input_hash TEXT","score_hash TEXT","action_count INTEGER","frozen_at INTEGER"})
            db.execSQL("ALTER TABLE research_candidate_execution_r932 ADD COLUMN "+name);
        assertTrue(MatrixPairQueueR24.installed(db));
        tx(db,()->registerFrozenPolicyMatricesCP12(db,A));
    }
    static Spec spec(Type type){return frozenPolicySpecCP12(type,A,300);}
    static double valueAt(Map<String,View> v,Type type,String key){
        double v20=v.get(type+"/20").scalar(key);
        for(int w:new int[]{50,100,300})assertEquals(v20,v.get(type+"/"+w).scalar(key),0);
        return v20;
    }
    static void advance(SQLiteDatabase db,int issue){
        for(Type type:TYPES){
            PreparedInput prepared=prepareFormalCandidateInputCP12(db,spec(type));
            assertNotNull(type.name(),prepared);assertEquals(issue(issue),prepared.issue);
            enqueue(db,prepared);
        }
    }
    @Test public void noProbabilityZeroAndMissingAreDistinctAndAckRevocationIsScoped()throws Exception{
        File f=file();
        try{
            try(SQLiteDatabase db=open(f)){
                original(db);
                db.execSQL("UPDATE research_fixed_pair_r932 SET selected_hit_p=NULL WHERE target_issue=?",new Object[]{issue(10)});
                db.execSQL("UPDATE research_fixed_pair_r932 SET selected_hit_p=0.0 WHERE target_issue=?",new Object[]{issue(11)});
                advance(db,10);
                Map<String,View> masked=MatrixPolicyViewsCP12.readAtCP12(db,A,issue(10));
                assertEquals(0,valueAt(masked,Type.CandidateWindowMatrix,"N"),0);
                assertEquals(1,valueAt(masked,Type.CandidateErrorMatrix,"missingProbability"),0);
                assertEquals(0,valueAt(masked,Type.CandidateErrorMatrix,"missingCapture"),0);
                assertFalse(masked.get("ConfidenceMatrix/20").metrics.containsKey("ece"));
                advance(db,11);
            }
            try(SQLiteDatabase db=open(f)){
                Map<String,View> v=MatrixPolicyViewsCP12.readAtCP12(db,A,issue(11));
                assertEquals(16,v.size());
                assertEquals(2,valueAt(v,Type.CandidateWindowMatrix,"eligibleN"),0);
                assertEquals(1,valueAt(v,Type.CandidateWindowMatrix,"N"),0);
                assertEquals(.5,valueAt(v,Type.CandidateWindowMatrix,"coverage"),0);
                assertEquals(1,valueAt(v,Type.CandidateWindowMatrix,"hitRate"),0);
                assertEquals(1,valueAt(v,Type.ConfidenceMatrix,"ece"),0);
                assertEquals(1,valueAt(v,Type.ConfidenceMatrix,"brier"),0);
                assertEquals(0,valueAt(v,Type.ConfidenceMatrix,"rawConfidenceN"),0);
                assertEquals(1,valueAt(v,Type.ResidualMatrix,"mean"),0);
                assertTrue(MatrixPolicyViewsCP12.readAtCP12(db,A,issue(10)).get("ResidualMatrix/300").replayed);
                tx(db,()->{
                    assertTrue(MatrixPolicyViewsCP12.fenceCP12(db,A,issue(11),v));
                    db.execSQL("INSERT INTO research_projection_ack_v2 VALUES(?,?,?,?,0)",
                            new Object[]{"MATRIX_CP4/"+sha("elsewhere"),sha("input"),sha("result"),issue(11)});
                    assertTrue(MatrixPolicyViewsCP12.fenceCP12(db,A,issue(11),v));
                    db.execSQL("DELETE FROM research_projection_ack_v2 WHERE consumer=?",
                            new Object[]{"MATRIX_CP4/"+spec(Type.ResidualMatrix).matrixId});
                    assertFalse(MatrixPolicyViewsCP12.fenceCP12(db,A,issue(11),v));
                });
                assertThrows(IllegalStateException.class,()->MatrixPolicyViewsCP12.readAtCP12(db,A,issue(11)));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void wrongTruthOrRegistrationCannotAuthorizeAnObservation()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            original(db);
            db.execSQL("UPDATE "+TASK+" SET draw_hash=?",new Object[]{sha("foreign")});
            for(Type t:TYPES)assertThrows(IllegalStateException.class,()->prepareFormalCandidateInputCP12(db,spec(t)));
            db.execSQL("UPDATE "+TASK+" SET draw_hash=? WHERE target_issue=?",new Object[]{DrawHashR36.sha256V2(row(10)),issue(10)});
            db.execSQL("UPDATE research_fixed_window_r932 SET registered_at=?",new Object[]{row(10).openTime});
            for(Type t:TYPES)assertThrows(IllegalStateException.class,()->prepareFormalCandidateInputCP12(db,spec(t)));
            db.execSQL("UPDATE research_fixed_window_r932 SET registered_at=?",new Object[]{row(9).openTime});
            db.execSQL("UPDATE research_fixed_pair_r932 SET candidate_hit=-1");
            for(Type t:TYPES)assertNull(prepareFormalCandidateInputCP12(db,spec(t)));
            db.execSQL("DELETE FROM research_fixed_pair_r932");
            advance(db,10);
            Map<String,View> empty=MatrixPolicyViewsCP12.readAtCP12(db,A,issue(10));
            assertEquals(1,valueAt(empty,Type.CandidateErrorMatrix,"missingCapture"),0);
            assertEquals(0,valueAt(empty,Type.CandidateErrorMatrix,"missingProbability"),0);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
