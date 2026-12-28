package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.ResearchDirectorR952;
import com.ethk3.novaonepro.strategyv2.TransferOwnerR24;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

/** Host controls only. Never open the application or device database. */
public final class PairedRecovery35 {
    private PairedRecovery35() {}
    private static Path isolated(R30DecisionChainAndroidTest.Sandbox app) throws Exception {
        Path root=app.root.toPath().toRealPath();
        Path file=app.getDatabasePath(AppConfig.DB_NAME).getCanonicalFile().toPath();
        assertTrue(root.getFileName().toString().startsWith("r30-synthetic-decision-"));
        assertTrue(file.startsWith(root));
        return file;
    }
    private static List<String> proof(SQLiteDatabase db){
        assertFalse(RealConsentR24.read(db).enabled(RealConsentR24.Route.R31_R27));
        try(var c=db.rawQuery("PRAGMA integrity_check",null)){
            assertTrue(c.moveToFirst());assertEquals("ok",c.getString(0));assertFalse(c.moveToNext());
        }
        try(var c=db.rawQuery("SELECT count(*),sum(settled) FROM trades",null)){
            assertTrue(c.moveToFirst());assertEquals(1,c.getInt(0));assertEquals(1,c.getInt(1));
        }
        try(var c=db.rawQuery("SELECT x.target_issue,x.settled_at,x.seal,q.terminal,q.result_seal,q.posted_at,"+
             "s.learning_base,s.next_model,s.updated_at,s.seal,f.used_for,f.model,f.used_at,f.seal,s.revision,"+
             "lower(hex(f.probabilities)),x.trade_id FROM research_exact_result_r24 x "+
             "JOIN r24_transfer_queue q ON q.target=x.target_issue "+
             "JOIN r24_transfer_step s ON s.seq=q.seq AND s.target=q.target "+
             "JOIN r24_transfer_forecast f ON f.seq=s.seq",null)){
            assertTrue("missing payment or next forecast",c.moveToFirst());
            var values=new ArrayList<String>();
            for(int i=0;i<c.getColumnCount();i++){
                assertFalse("null field "+i,c.isNull(i));
                values.add(c.getString(i));
            }
            assertNotEquals(values.get(6),values.get(7));
            assertEquals(values.get(7),values.get(11));
            assertEquals(TargetIssueResolver.next(values.get(0)).targetIssue,values.get(10));
            assertFalse("duplicate learned result",c.moveToNext());
            return values;
        }
    }
    private static List<String> readDisk(Path file){
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY)){
            return proof(db);
        }
    }
    public static void capture(Path saved) throws Exception {
        assertFalse(Files.exists(saved));
        try(var test=new PairedAuthorityR24AndroidTest(true,1,true)){
            test.exerciseOwner();
            Path source=isolated(test.app);
            assertTrue(Files.isSameFile(source,Path.of(test.db.getPath())));
            var before=proof(test.db);
            assertFalse(test.db.inTransaction());
            try(var c=test.db.rawQuery("PRAGMA wal_checkpoint(FULL)",null)){
                assertTrue(c.moveToFirst());
                assertEquals("checkpoint busy",0,c.getInt(0));
                assertEquals(c.getInt(1),c.getInt(2));
            }
            Files.copy(source,saved);
            assertEquals(-1L,Files.mismatch(source,saved));
            assertEquals(before,readDisk(saved));
            System.out.println("R35_PAIRED_SAVED target="+before.get(0)+" fields="+before.size());
        }
    }
    public static void restart(Context context,Path saved) throws Exception {
        var prior=readDisk(saved);
        var app=new R30DecisionChainAndroidTest.Sandbox(context);
        try{
            Path dest=isolated(app);
            assertFalse(Files.exists(dest));
            Files.copy(saved,dest);
            DbStore store=new DbStore(app);
            try{
                var db=store.readable();
                assertTrue(Files.isSameFile(dest,Path.of(db.getPath())));
                assertEquals(prior,proof(db));
                String target=prior.get(0);
                Models.Draw actual=store.getDrawByIssue(target);
                assertNotNull(actual);
                var terminal=SettlementTaskStoreR36.terminal(store,target);
                assertEquals("COMPLETED",terminal.status);
                new SettlementEngine().settleAfterDrawSaved(store,actual);
                // The exact result can be written before the authoritative
                // COMPLETED transition. The production hook passes the latter.
                long resultTime=Long.parseLong(prior.get(1));
                long wrongTime=resultTime==terminal.completedAt?terminal.completedAt+1L:resultTime;
                try{
                    ResearchDirectorR952.onSettlementCompleted(store,actual,terminal.settlementHash,wrongTime);
                    fail("unauthorized terminal timestamp accepted");
                }catch(IllegalStateException expected){
                    assertNotNull(expected.getCause());
                    assertEquals("R958_AUTHORITATIVE_TERMINAL_REQUIRED",expected.getCause().getMessage());
                }
                assertEquals(prior,proof(db));
                int recovered=ResearchDirectorR952.onSettlementCompleted(
                        store,actual,terminal.settlementHash,terminal.completedAt);
                assertTrue(recovered>=0);
                assertEquals(0,ResearchDirectorR952.onSettlementCompleted(
                        store,actual,terminal.settlementHash,terminal.completedAt));
                TransferOwnerR24.advance(store);
                var again=SettlementTaskStoreR36.terminal(store,target);
                assertEquals(terminal.settlementHash,again.settlementHash);
                assertEquals(terminal.completedAt,again.completedAt);
                System.out.println("R35_PAIRED_TERMINAL resultAt="+resultTime+" completedAt="+terminal.completedAt+
                        " wrongTimeRejected=true recoveredLabels="+recovered+" repeatLabels=0");
                assertEquals(prior,proof(db));
                assertEquals(prior,readDisk(dest));
                assertEquals(0L,ApiClient.connectionAttemptsR24());
                System.out.println("R35_PAIRED_RESTART target="+target+" immutableFields="+prior.size()+
                    " onePayment=true usedFor="+prior.get(10)+" replay=NO_SECOND_UPDATE");
            }finally{store.close();}
        }finally{R30DecisionChainAndroidTest.remove(app.root);}
    }
}
