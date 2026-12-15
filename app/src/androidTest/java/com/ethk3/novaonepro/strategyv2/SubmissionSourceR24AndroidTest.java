package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class SubmissionSourceR24AndroidTest {
    static RuntimeCoordinatorR26.Claim lease() {
        return new RuntimeCoordinatorR26.Claim("r27-evolution","epoch",7,13);
    }
    static final String ID=StatsR27.sha256("staging-payload");
    static SQLiteDatabase source() {
        SQLiteDatabase db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE draws(issue INTEGER PRIMARY KEY,dirty INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE r30_live_source_revision(singleton INTEGER PRIMARY KEY,generation INTEGER)");
        db.execSQL("INSERT INTO r30_live_source_revision VALUES(1,32)");
        db.execSQL("INSERT INTO draws VALUES(110,0),(120,1)");
        return db;
    }
    static void deny(Runnable f) {
        try { f.run();fail("accepted unbound source"); }
        catch(IllegalStateException|IllegalArgumentException expected) { assertTrue(expected.getMessage().startsWith("R24_")); }
    }
    @Test public void immutablePagesObserveOneAdmissionAndThePublicationReadsTheNewSource() {
        try (SQLiteDatabase db=source()) {
            RuntimeCoordinatorR26.Claim c=lease();
            SubmissionSourceR24 first=SubmissionSourceR24.open(db,c,c.task,c.owner,c.fence,ID,4);
            assertEquals("110",first.latest);
            assertEquals(32L,first.revision);
            first.require(c,"EVOLUTION_STAGING_4_0",ID+"|slice=0",0);
            db.beginTransaction();
            try {
                db.execSQL("UPDATE draws SET dirty=0 WHERE issue=120");
                db.execSQL("UPDATE r30_live_source_revision SET generation=33");
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            for(int i=1;i<=64;i++)first.require(c,"EVOLUTION_STAGING_4_"+i,ID+"|slice="+i,i);
            assertEquals(32L,first.revision);
            SubmissionSourceR24 finish=first.publication(db,c);
            assertEquals(33L,finish.revision);
            assertEquals("120",finish.latest);
            finish.require(c,"EVOLUTION_STEP_"+EvolutionLoopR27.STEPS[4],ID,-1);
            deny(()->first.require(c,"EVOLUTION_STEP_"+EvolutionLoopR27.STEPS[4],ID,-1));
            deny(()->finish.require(c,"EVOLUTION_STAGING_4_0",ID+"|slice=0",0));
            deny(()->finish.publication(db,c));
        }
    }
    @Test public void wrongFenceOwnerTaskStepPayloadPageClaimAndMissingFinalSourceAllStop() {
        try (SQLiteDatabase db=source()) {
            RuntimeCoordinatorR26.Claim c=lease();
            deny(()->SubmissionSourceR24.open(db,c,c.task,c.owner,6,ID,0));
            deny(()->SubmissionSourceR24.open(db,c,c.task,"other",7,ID,0));
            deny(()->SubmissionSourceR24.open(db,c,"r27-live",c.owner,7,ID,0));
            deny(()->SubmissionSourceR24.open(db,c,c.task,c.owner,7,ID,-1));
            SubmissionSourceR24 s=SubmissionSourceR24.open(db,c,c.task,c.owner,7,ID,0);
            deny(()->s.require(c,"EVOLUTION_STAGING_1_0",ID+"|slice=0",0));
            deny(()->s.require(c,"EVOLUTION_STAGING_0_0",ID+"|slice=2",0));
            deny(()->s.require(c,"EVOLUTION_STAGING_0_0","other|slice=0",0));
            deny(()->s.require(lease(),"EVOLUTION_STAGING_0_0",ID+"|slice=0",0));
            deny(()->s.publication(db,lease()));
            db.execSQL("DELETE FROM r30_live_source_revision");
            deny(()->s.publication(db,c));
        }
    }
}
