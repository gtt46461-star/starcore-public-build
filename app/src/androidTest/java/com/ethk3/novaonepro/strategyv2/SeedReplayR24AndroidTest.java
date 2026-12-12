package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;

/** No durable user state. The same schema definitions and production callbacks
 * are exercised on an Android SQLite connection. */
@RunWith(AndroidJUnit4.class)
public final class SeedReplayR24AndroidTest {
    @Test public void shadowIdentitySurvivesRepeatAndCannotReviveRetired(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL(StrategySchemaSU2.DDL[0]);
            for(String ddl:RuntimeSchemaR26.DDL)if(ddl.startsWith("CREATE TABLE IF NOT EXISTS r26_policy_identity("))db.execSQL(ddl);
            ModelGenomeSU2 g=FamilyRegistryR26.genome("F03").bindBirth(StatsR27.sha256("BOOTSTRAP"),150);
            db.beginTransaction();
            try{
                ModelStoreSU2.recordShadowGenomeR21(db,g,"history",150,17);
                ModelStoreSU2.recordShadowGenomeR21(db,g,"history",150,18);
                assertFalse(ModelStoreSU2.shadowIdentityAvailableR21(db,g,"other",150));
                assertFalse(ModelStoreSU2.shadowIdentityAvailableR21(db,g,"history",151));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            try(Cursor c=db.rawQuery("SELECT g.genome_key,dev_fitness,val_fitness,state FROM su2_model_genome g JOIN r26_policy_identity p ON p.policy_hash=g.genome_key",null)){
                assertTrue(c.moveToFirst());assertEquals(g.key(),c.getString(0));assertTrue(c.isNull(1));assertTrue(c.isNull(2));
                assertEquals("RESEARCH",c.getString(3));assertFalse(c.moveToNext());
            }
            db.execSQL("UPDATE su2_model_genome SET state='RETIRED'");
            assertFalse(ModelStoreSU2.shadowIdentityAvailableR21(db,g,"history",150));
            db.beginTransaction();
            try{
                try{ModelStoreSU2.recordShadowGenomeR21(db,g,"history",150,19);fail("retired revival");}
                catch(IllegalStateException rejected){assertEquals("R26_SHADOW_BIRTH_CAS",rejected.getMessage());}
            }finally{db.endTransaction();}
        }
    }
    @Test public void publicationMissingQueryFailureCorruptAndLegacyAreDistinct(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            assertEquals("QUERY_FAILED",ReplayKnowledgeStoreR31.report(db).get("reasonR24"));
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
            assertEquals("NO_PUBLICATION",ReplayKnowledgeStoreR31.report(db).get("reasonR24"));
            ReplayDatasetR27 d=ReplayDatasetR27.synthetic(66,133,null);
            String payload=ReplayKnowledgeStoreR31.appendProjectionR31(new ResearchWriteQueueR27.Batch(),d,3,"NEW_INPUT_PINNED",7);
            db.execSQL("INSERT INTO r27_chart_cache VALUES(?,?,?,?)",new Object[]{ReplayKnowledgeStoreR31.PANEL,ReplayKnowledgeStoreR31.KEY,payload,7});
            assertEquals("LEGACY_KNOWLEDGE_TIME_UNKNOWN",ReplayKnowledgeStoreR31.report(db).get("status"));
            db.execSQL("UPDATE r27_chart_cache SET payload_json='{}'");
            assertEquals("BYTES_OR_METADATA_INVALID",ReplayKnowledgeStoreR31.report(db).get("reasonR24"));
        }
    }
}
