package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.AtomReplayR27;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AtomSamplingR24AndroidTest {
    @Test public void componentPointerRequiresPublishedMatchingDatasetKindAndOperator(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r31_atom_result_run(run_id,kind,dataset_hash,state,source_revision,operator_version)");
            db.execSQL("CREATE TABLE r31_atom_result_active(run_id,kind)");
            db.execSQL("INSERT INTO r31_atom_result_run VALUES('X','MOLECULES','S','PREPARING',8,?)",
                    new Object[]{AtomPublicationStoreR31.OPERATOR});
            db.execSQL("INSERT INTO r31_atom_result_active VALUES('X','MOLECULES')");
            assertEquals("",ActiveIngredientsR24.pointer(db,"MOLECULES","S"));
            db.execSQL("UPDATE r31_atom_result_run SET state='PUBLISHED'");
            assertEquals("X",ActiveIngredientsR24.pointer(db,"MOLECULES","S"));
            assertEquals("",ActiveIngredientsR24.pointer(db,"MOLECULES","T"));
            assertEquals("",ActiveIngredientsR24.pointer(db,"SCORES","S"));
            ActiveIngredientsR24.unchanged(db,"MOLECULES","X","S");
            db.execSQL("UPDATE r31_atom_result_run SET operator_version='older'");
            assertEquals("",ActiveIngredientsR24.pointer(db,"MOLECULES","S"));
            try{ActiveIngredientsR24.unchanged(db,"MOLECULES","X","S");fail("changed during read");}
            catch(RuntimeException ex){assertTrue(ex.getMessage().contains("INGREDIENT_RUN_CHANGED"));}
        }
    }
    @Test public void replayOriginalDrawsAgainstThePublishedStatesOrShowMissing(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String run=StatsR27.sha256("test-run"),dataset=StatsR27.sha256("test-data");
            db.execSQL("CREATE TABLE r31_atom_result_run(run_id,kind,dataset_hash,state,source_revision,operator_version)");
            db.execSQL("INSERT INTO r31_atom_result_run VALUES(?,'SCORES',?,'PUBLISHED',8,?)",
                    new Object[]{run,dataset,AtomPublicationStoreR31.OPERATOR});
            db.execSQL("CREATE TABLE r31_atom_score_stage(run_id,dataset_hash,entry_index,atom_index,state)");
            db.execSQL("CREATE TABLE r27_generation(loop,generation,dataset_hash,detail_json,finished_at)");
            int i=0;
            for(int a:AtomReplayR27.eligible()){
                db.execSQL("INSERT INTO r31_atom_score_stage VALUES(?,?,?,?,?)",
                        new Object[]{run,dataset,i++,a,a/20==2?"HARMFUL":"USEFUL"});
            }
            AtomSamplingR24.Source source=AtomSamplingR24.stored(db,run,dataset);
            assertNotNull(source);assertNull(AtomSamplingR24.stored(db,run,"unrelated"));
            IdeaFamilyR27.Context ic=new IdeaFamilyR27.Context();
            ic.leafWeight=source.weights;ic.sampling=new AtomSamplingR24(source);
            StatsR27.SplitMix rng=new StatsR27.SplitMix(123);
            ic.sampling.begin("I05",1);
            for(i=0;i<100;i++)IdeaFamilyR27.Grow.pick(new String[]{"trans1","gaprank","knn"},ic,rng);
            ic.sampling.finish(null);assertTrue(ic.sampling.changed>0);
            Map<String,Object> stats=new LinkedHashMap<>();
            stats.put("birthBuildR24",BuildConfig.SOURCE_COMMIT_R26);stats.put("datasetHash",dataset);
            stats.put("generation",9);stats.put("birthPolicyHashes",Collections.emptyList());
            ic.sampling.save(stats,9,BuildConfig.SOURCE_COMMIT_R26);
            db.execSQL("INSERT INTO r27_generation VALUES(?,9,?,?,25)",new Object[]{RuntimeR27.LOOP,dataset,JsonR27.write(stats)});
            String text=AtomWindowR24.page(db,false,false,run,0,null,null).body;
            assertTrue(text,text.contains("等权 ")&&text.contains("实际 ")&&text.contains("未提交候选"));
            db.execSQL("UPDATE r31_atom_score_stage SET state='NEUTRAL' WHERE entry_index=3");
            assertTrue(AtomWindowR24.page(db,false,false,run,0,null,null).body.contains("未通过核对"));
            db.execSQL("DELETE FROM r31_atom_score_stage WHERE entry_index=3");
            assertNull(AtomSamplingR24.stored(db,run,dataset));
        }
    }
}
