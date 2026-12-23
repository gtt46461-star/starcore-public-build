package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.SchemaDomainCoordinatorR926;
import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Disposable files only. Two SQLite handles reproduce unrelated live commits between read and admission. */
@RunWith(AndroidJUnit4.class)
public final class OwnerRecoveryR24AndroidTest {
    static final String SOURCE="r26_incumbent_frozen";
    static void seed(SQLiteDatabase db){
        db.execSQL("CREATE TABLE r26_incumbent_frozen(target_ordinal INTEGER PRIMARY KEY,input_through INTEGER NOT NULL,source_hash TEXT NOT NULL,source_generation INTEGER NOT NULL,numerical_abi TEXT NOT NULL,frozen_at INTEGER NOT NULL,deadline_at INTEGER NOT NULL,preference_table BLOB NOT NULL CHECK(length(preference_table)=400),payload_hash TEXT NOT NULL,CHECK(input_through=target_ordinal-1 AND frozen_at<deadline_at))");
        db.execSQL("INSERT INTO "+SOURCE+" VALUES(4,3,'a',1,'b',1,2,zeroblob(400),'c')");
        db.execSQL("CREATE TABLE unrelated(n INTEGER)");
    }
    static void atomic(SQLiteDatabase db,SchemaDomainCoordinatorR926.Step job){
        db.beginTransaction();
        try{
            job.run(db);
            db.setTransactionSuccessful();
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new AssertionError(failure);}
        finally{db.endTransaction();}
    }
    static long number(SQLiteDatabase db,String sql){
        try(var c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    @Test public void busyNonemptySourceMakesProgressAndCorrectedRootIsNotAccepted() throws Exception {
        File file=File.createTempFile("starcore-owner-",".db");
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            seed(db);
            AtomicInteger attempts=new AtomicInteger();
            try(SQLiteDatabase read=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                RetentionMigrationR34.Writer writer=(context,task)->{
                    if("R34_RETENTION_UNIT".equals(context.operation)){
                        db.execSQL("INSERT INTO unrelated VALUES(1)");
                        if(attempts.incrementAndGet()==2)
                            db.execSQL("UPDATE "+SOURCE+" SET payload_hash='edited' WHERE target_ordinal=4");
                    }
                    atomic(db,task);
                };
                var session=new RetentionMigrationR34.Session(read,writer,"fixture-owner");
                int rejections=0;
                for(int i=0;i<12&&number(db,"SELECT count(*) FROM r34_schema_unit_receipt")==0;i++){
                    try{assertFalse(session.step());}
                    catch(DatabaseCoordinator.SchemaPendingR31 busy){
                        assertTrue(busy.toString(),busy.toString().contains("WAIT_PREPARED_PROOF"));
                        assertEquals(0,number(db,"SELECT count(*) FROM r34_schema_unit_receipt"));
                        rejections++;
                    }
                }
                assertEquals(2,rejections);
                assertEquals(3,attempts.get());
                assertEquals(1,number(db,"SELECT count(*) FROM r34_schema_unit_receipt WHERE unit_index=0"));
                assertEquals(1,number(db,"SELECT count(*) FROM "+SOURCE+" WHERE payload_hash='edited'"));
                String expected=SchemaDomainCoordinatorR926.retentionOriginalRootR34(db,SOURCE);
                try(var row=db.rawQuery("SELECT * FROM r34_schema_unit_receipt WHERE unit_index=0",null)){
                    assertTrue(row.moveToFirst());assertEquals(expected,row.getString(13));assertFalse(row.moveToNext());
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void everyKindOfWriteInvalidatesAndRollbackKeepsOldProof(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db);
            RetentionMigrationR34.Writer writer=(context,task)->atomic(db,task);
            String update="UPDATE "+SOURCE+" SET payload_hash='d' WHERE target_ordinal=4";
            SourceWitnessR24 first=SourceWitnessR24.arm(SOURCE,db,writer);
            db.beginTransaction();
            try{db.execSQL(update);assertFalse(first.unchanged(db));}finally{db.endTransaction();}
            atomic(db,w->assertTrue(first.unchanged(w)));
            for(String edit:new String[]{update,
                    "INSERT INTO "+SOURCE+" VALUES(5,4,'x',1,'z',1,2,zeroblob(400),'q')",
                    "INSERT OR REPLACE INTO "+SOURCE+" VALUES(5,4,'x',1,'z',1,2,zeroblob(400),'r')",
                    "DELETE FROM "+SOURCE+" WHERE target_ordinal=5"}){
                SourceWitnessR24 next=SourceWitnessR24.arm(SOURCE,db,writer);
                atomic(db,w->{assertFalse(first.unchanged(w));assertTrue(next.unchanged(w));});
                db.execSQL(edit);
                atomic(db,w->assertFalse(next.unchanged(w)));
            }
            db.execSQL("DROP TRIGGER r24_source_"+SOURCE+"_2");
            db.execSQL("CREATE TRIGGER r24_source_"+SOURCE+"_2 AFTER UPDATE ON "+SOURCE+" BEGIN SELECT 1; END");
            assertThrows(IllegalStateException.class,()->SourceWitnessR24.arm(SOURCE,db,writer));
            assertThrows(IllegalArgumentException.class,()->SourceWitnessR24.arm("unrelated",db,writer));
        }
    }
    @Test public void correctedOriginalInStepThreeRestartsWithoutPublishingOldWork()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 old=PinColdR24AndroidTest.create(db,1800,false);
            for(String ddl:SchemaR27.DDL)if(ddl.startsWith("CREATE TABLE IF NOT EXISTS r27_evolution_cursor("))db.execSQL(ddl);
            List<ReplayDatasetR27.Row> update=new ArrayList<>();
            try(FeatureCacheR27 data=new FeatureCacheR27(old);
                EvolutionLoopR27 loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),data,null,System::currentTimeMillis)){
                loop.step=3;loop.generation=1;
                db.execSQL("INSERT INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",new Object[]{
                        RuntimeR27.LOOP,1,3,old.datasetHash,loop.rng.state,loop.snapshot(),System.currentTimeMillis()});
            }
            var previous=EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP);
            assertFalse(CorrectedInputR24.eligible(previous,ResearchInputPinR30R1.LoadState.PIN_NOT_FOUND));
            assertFalse(CorrectedInputR24.eligible(previous,ResearchInputPinR30R1.LoadState.ORIGINAL_PROOF_UNAVAILABLE));
            assertFalse(CorrectedInputR24.eligible(previous,ResearchInputPinR30R1.LoadState.READY));
            atomic(db,w->{
                for(int i=0;i<old.size();i++){
                    ReplayDatasetR27.Row row=old.rowR31(i);
                    if(i==45){
                        int[] p=row.numbers.clone();int first=p[0];p[0]=p[9];p[9]=first;
                        row=new ReplayDatasetR27.Row(row.issue,row.ordinal,p,row.openTime,row.knownAt,
                                ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN");
                    }
                    PinColdR24AndroidTest.insert(w,row);update.add(row);
                }
            });
            assertTrue(CorrectedInputR24.eligible(previous,ResearchInputPinR30R1.currentSourceState(db,old.datasetHash)));
            ReplayDatasetR27 fresh=ReplayDatasetR27.of(update);
            assertNotEquals(fresh.datasetHash,old.datasetHash);
            long revision=SchemaR27.liveSourceRevision(db),at=System.currentTimeMillis();
            var publish=new ResearchWriteQueueR27.Batch();
            ResearchInputPinR30R1.append(publish,fresh,revision,at);
            ReplayKnowledgeStoreR31.appendR31(publish,fresh,revision,"NEW_INPUT_PINNED",at);
            publish.add("INSERT INTO r27_replay_dataset VALUES(?,?,?,?,?,?,?,?)",fresh.datasetHash,fresh.issues[0],
                fresh.issues[fresh.size()-1],fresh.size(),fresh.segments(),SplitR27.of(fresh,null).describe(),at,1);
            AtomLedgerR24AndroidTest.apply(db,publish);
            try(FeatureCacheR27 verified=new FeatureCacheR27(fresh)){
                assertThrows(ResearchStoreR30R1.StaleResearch.class,()->CorrectedInputR24.retire(db,previous,verified));
                verified.attachReadbackR24(ReplayPinReadbackR24.verify(db,fresh,revision));
                var repaired=CorrectedInputR24.retire(db,previous,verified);
                try(EvolutionLoopR27 recovered=repaired.boundary){
                    assertEquals(1,recovered.step);
                    assertEquals(2,recovered.generation);
                    assertEquals(previous.rng,recovered.rng.state);
                    assertSame(verified,recovered.context().cache);
                    assertNull(recovered.pendingConfirmation);
                    assertTrue(previous.currentR24(db));
                    var b=new ResearchWriteQueueR27.Batch();repaired.archive(b);
                    AtomLedgerR24AndroidTest.apply(db,b);
                    assertEquals(1,number(db,"SELECT count(*) FROM r30r1_analysis_run WHERE status='INVALID_INPUT_CURSOR_PRESERVED'"));
                    assertTrue(previous.currentR24(db));
                    db.execSQL("UPDATE r27_evolution_cursor SET updated_at=updated_at+1");
                    assertThrows(ResearchStoreR30R1.StaleResearch.class,()->CorrectedInputR24.retire(db,previous,verified));
                }
            }
        }
    }
}
