package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.*;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class WriterRecovery35Test {
    @Rule public final TemporaryFolder directory = new TemporaryFolder();
    static final long FIRST=1730000000400L;
    static final int N=1918;
    static final String OWNER="11111111-aaaa-bbbb-cccc-0123456789ab";
    static final class Local extends Context {
        final File folder;
        Local(File f) {folder=f;}
        public File getNoBackupFilesDir(){return folder;}
        public File getFilesDir(){return folder;}
        public File getDatabasePath(String name){return new File(folder,name);}
    }
    static File spool(Local app){return new File(app.folder,"r344-writer-fault-spool");}
    static String event(int i){return HashingSU1.fields("FAULT_TEST",OWNER,""+i);}
    static String payload(int i,String details){
        return HashingSU1.fields(event(i),details,"ROLLED_BACK","boot",""+(FIRST+i),""+i);
    }
    static void seed(Local app,int n) throws Exception {
        File folder=spool(app);
        assertTrue(folder.mkdir());
        for(int i=0;i<n;i++){
            String details=JsonR27.write(Map.of("fixture","SYNTHETIC","writerHoldMs",201+i,"operation","work"));
            var input=new TreeMap<String,Object>();
            input.put("id",event(i));input.put("task","database-writer");input.put("owner",OWNER);
            input.put("operation","work");input.put("outcome","ROLLED_BACK");input.put("boot","boot");
            input.put("details",details);input.put("fence",null);input.put("wall",FIRST+i);
            input.put("elapsed",i);input.put("payload",payload(i,details));
            String body=JsonR27.write(input);
            String wire=JsonR27.write(Map.of("session",OWNER,"body",body,"sha256",HashingSU1.fields(OWNER,body)));
            Files.writeString(new File(folder,WriterHoldFaultsR31.eventFileNameR24(FIRST+i,event(i))).toPath(),wire);
        }
        WriterHoldFaultsR31.restoreSpool(app);
    }
    @Test public void persistedAgeIsNotAnEmptyMemoryQueue()throws Exception{
        Local app=new Local(directory.newFolder());
        seed(app,N);
        var snapshot=WriterHoldFaultsR31.snapshot();
        System.out.println("SYNTHETIC disk queue="+snapshot.get("spooledOriginals")+" oldest="+snapshot.get("oldestPendingWallMs")
            +" memory="+snapshot.get("pendingMemory")+" deferred="+snapshot.get("researchDeferred"));
        assertEquals(N,snapshot.get("spooledOriginals"));
        assertTrue(WriterHoldFaultsR31.deferResearch());
        assertEquals(FIRST,snapshot.get("oldestPendingWallMs"));
    }

    /** The host substitutes only the Android owner and its lock. All queue selection,
     * claim encoding, event SQL, readback and retirement execute production methods. */
    static final class Host extends WriterHoldFaultsR31.DrainStorage implements AutoCloseable {
        final File file;
        SQLiteDatabase writer;
        long now=1000000000000L;
        int commits,attempts,readbacks,busy;
        boolean loseReturn,swapReader;
        List<Long> holds=new ArrayList<>();
        Host(Local context){
            super(null,context);
            file=context.getDatabasePath("writer.db");
            reopen();
            writer.execSQL("PRAGMA journal_mode=WAL");
            for(String sql:SchemaR27.R31_WRITE_DDL) writer.execSQL(sql);
            for(String sql:SchemaR27.R31_DDL) writer.execSQL(sql);
            writer.execSQL("CREATE TABLE IF NOT EXISTS r341_observation_database(singleton INTEGER PRIMARY KEY,identity TEXT NOT NULL)");
            writer.execSQL("INSERT OR IGNORE INTO r341_observation_database VALUES(1,?)",new Object[]{OWNER});
        }
        void reopen(){
            if(writer!=null)writer.close();
            writer=SQLiteDatabase.openOrCreateDatabase(file,null);
            writer.execSQL("PRAGMA busy_timeout=1");
        }
        long elapsed(){return now;}
        SQLiteDatabase readable(){return writer;}
        DatabaseCoordinator.CommitOutcome resolve(DatabaseCoordinator.CommitIdentityR31 id,DatabaseCoordinator.ReceiptVerifierR35 verify) {
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,1)){
                var result=DatabaseCoordinator.readPageR24(db,"R31_WRITER_HOLD_FAULT",id);
                if(result==DatabaseCoordinator.CommitOutcome.COMMITTED && verify!=null) {
                    verify.verify(swapReader?writer:db);
                    readbacks++;
                }
                return result;
            }
        }
        DatabaseCoordinator.CommitOutcome commit(DatabaseCoordinator.WriteContext context,DatabaseCoordinator.CommitIdentityR31 id,
                                                DatabaseCoordinator.WriteCallable<Integer> body,int replay) {
            attempts++;
            long before=System.nanoTime();
            try{writer.beginTransaction();}
            catch(android.database.sqlite.SQLiteException blocked){
                if(String.valueOf(blocked).contains("BUSY") || String.valueOf(blocked).contains("locked"))busy++;
                throw blocked;
            }
            long held=System.nanoTime();
            try{
                assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,DatabaseCoordinator.readPageR24(writer,context.operation,id));
                assertEquals(replay,(int)body.call(writer));
                writer.execSQL("INSERT INTO r31_commit_receipt VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{
                        id.commitKey,id.payloadHash,context.operation,id.taskId,id.ownerEpoch,id.fence,id.inputSnapshot,
                        id.chunkSeq,id.operatorVersion,System.currentTimeMillis()});
                writer.setTransactionSuccessful();
            }catch(RuntimeException e){throw e;}
            catch(Exception e){throw new IllegalStateException(e);}
            finally{writer.endTransaction();}
            long duration=System.nanoTime()-held;
            holds.add(duration);
            commits++;
            if(commits==1||commits%100==0)
                System.out.println("SYNTHETIC writer batch="+commits+" key="+id.commitKey+" waitNs="+(held-before)+" holdNs="+duration);
            if(loseReturn){
                loseReturn=false;
                return DatabaseCoordinator.CommitOutcome.UNKNOWN;
            }
            return DatabaseCoordinator.CommitOutcome.COMMITTED;
        }
        int turn(){now+=6000;return WriterHoldFaultsR31.drainClaimR35(this,4);}
        public void close(){writer.close();}
    }

    static int count(SQLiteDatabase db,String table){
        try(Cursor rows=db.rawQuery("SELECT count(*) FROM "+table,null)){
            assertTrue(rows.moveToFirst());return rows.getInt(0);
        }
    }
    static String failure(){
        var s=WriterHoldFaultsR31.snapshot();
        return s.get("lastDrainFailure")+" phase="+s.get("lastDrainFailurePhase");
    }
    @Test public void realBusyThenUnknownCommitReopenAndDrainAll() throws Exception {
        Local app=new Local(directory.newFolder());
        seed(app,N);
        File outbox=new File(app.folder,"r342-writer-fault-inflight.json");
        File dbFile;
        try(Host io=new Host(app)){
            dbFile=io.file;
            try(SQLiteDatabase lock=SQLiteDatabase.openOrCreateDatabase(io.file,null)){
                lock.beginTransaction();
                try{
                    for(int i=1;i<=14;i++){
                        assertEquals(0,io.turn());
                        assertEquals(failure(),i,io.busy);
                        assertEquals(i,WriterHoldFaultsR31.snapshot().get("claimAttemptR35"));
                        assertEquals(N,WriterHoldFaultsR31.eventNamesR24(spool(app)).length);
                        assertEquals(0,count(io.writer,"r31_commit_receipt"));
                        assertTrue(outbox.isFile());
                    }
                }finally{lock.endTransaction();}
            }
            System.out.println("SYNTHETIC busy="+io.busy+" original="+N+" firstPage="+Files.size(outbox.toPath()));
            io.loseReturn=true;
            assertEquals(0,io.turn());
            assertEquals(failure(),1,io.commits);
            assertEquals(4,count(io.writer,"r31_runtime_fault"));
            assertEquals(N,WriterHoldFaultsR31.eventNamesR24(spool(app)).length);
            io.reopen();
            io.swapReader=true;
            assertEquals(0,io.turn());
            assertTrue(failure(),failure().contains("INDEPENDENT_READER_REQUIRED"));
            io.swapReader=false;
            // Simulate a power loss while deleting the first, independently verified page.
            io.resolve(idForFirst(),r->assertEquals(4,count(r,"r31_runtime_fault")));
            Files.delete(new File(spool(app),WriterHoldFaultsR31.eventFileNameR24(FIRST,event(0))).toPath());
            WriterHoldFaultsR31.restoreSpool(app);
            assertEquals(failure(),4,io.turn());
            assertFalse(outbox.exists());
            assertEquals(1,io.commits);
            assertEquals(1,count(io.writer,"r31_commit_receipt"));
            int left=N-4,crossing=-1;
            while(left>0){
                if(left==N-4 || left==N-400 || left==N-1200) io.reopen();
                int read=io.turn();
                assertEquals(failure(),Math.min(left,4),read);
                left-=read;
                assertEquals(left,WriterHoldFaultsR31.snapshot().get("spooledOriginals"));
                assertEquals(left>=24,WriterHoldFaultsR31.deferResearch());
                if(left>0 && crossing==-1 && !WriterHoldFaultsR31.deferResearch())crossing=left;
            }
            assertEquals(22,crossing);
            assertEquals(0,io.turn());
            assertEquals((N+3)/4,io.commits);
            assertEquals(0L,WriterHoldFaultsR31.snapshot().get("capacityLoss"));
            io.holds.sort(Long::compareTo);
            long p95=io.holds.get((int)Math.ceil(io.holds.size()*0.95)-1);
            System.out.println("SYNTHETIC disk drained="+N+" firstBelow24="+crossing+" transactions="+io.commits
                +" hostSqliteP95Ns="+p95+" maxNs="+Collections.max(io.holds));
            assertTrue(p95<200000000L);
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(),null,1);
            Cursor c=db.rawQuery("SELECT event_id,operation,first_wall_ms,occurrences,cause_chain_json FROM r31_runtime_fault ORDER BY first_wall_ms",null)){
            assertEquals(N,c.getCount());
            assertEquals((N+3)/4,count(db,"r31_commit_receipt"));
            int n=0;
            while(c.moveToNext()){
                assertEquals(event(n),c.getString(0));assertEquals("work",c.getString(1));
                assertEquals(FIRST+n,c.getLong(2));assertEquals(1,c.getLong(3));
                assertTrue(c.getString(4).contains("SYNTHETIC"));n++;
            }
            System.out.println("SYNTHETIC independent reopen events="+n+" receipts="+count(db,"r31_commit_receipt"));
        }
    }
    static DatabaseCoordinator.CommitIdentityR31 idForFirst(){
        StringBuilder ids=new StringBuilder(),payloads=new StringBuilder();
        for(int i=0;i<4;i++){
            ids.append(event(i));
            payloads.append(payload(i,JsonR27.write(Map.of("fixture","SYNTHETIC","writerHoldMs",201+i,"operation","work"))));
        }
        String batch=StatsR27.sha256(ids.toString());
        return new DatabaseCoordinator.CommitIdentityR31("R33_WRITER_HOLD_BATCH:"+batch,StatsR27.sha256(payloads.toString()),
                "writer-hold-fault-evidence",OWNER,0,batch,0,"R33_WRITER_HOLD_BATCH_V1");
    }
}
