package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.CriticalSourceR24AndroidTest;
import com.ethk3.novaonepro.SchemaDomainCoordinatorR926;
import org.junit.Test;
import static org.junit.Assert.*;

public final class WitnessWriterR24AndroidTest {
    @Test public void armUsesExistingWriterAndSealsAtEveryCommit()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            CriticalSourceR24AndroidTest.seed(db);
            int[] commits={0};
            RetentionMigrationR34.Writer writer=(ctx,task)->{
                OwnerRecoveryR24AndroidTest.atomic(db,task);
                commits[0]++;
                assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(db,SchemaDomainCoordinatorR926.criticalContract()));
            };
            SourceWitnessR24 first=SourceWitnessR24.arm("r26_feedback",db,writer);
            assertEquals(5,commits[0]);CriticalSourceR24AndroidTest.opens(db);
            OwnerRecoveryR24AndroidTest.atomic(db,tx->assertTrue(first.unchanged(tx)));
            for(String sql:new String[]{"INSERT INTO r26_feedback VALUES('new',35,'source','label',15)",
                    "UPDATE r26_feedback SET payload='corrected' WHERE event_id='new'",
                    "DELETE FROM r26_feedback WHERE event_id='new'"}){
                SourceWitnessR24 next=SourceWitnessR24.arm("r26_feedback",db,writer);
                OwnerRecoveryR24AndroidTest.atomic(db,tx->{
                    assertFalse(first.unchanged(tx));assertTrue(next.unchanged(tx));
                    tx.execSQL(sql);assertFalse(next.unchanged(tx));
                });
            }
            assertEquals(8,commits[0]);CriticalSourceR24AndroidTest.opens(db);
        }
    }
}
