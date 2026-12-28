package com.ethk3.novaonepro;

import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteCursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

/** Count actual cursor allocations and verify the full durable identity after restart. */
public final class HistoryCursor35Test {
    private static final String T=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    private static final String P=DbHelper.TABLE_R811_DRAW_PROVENANCE;
    private static final String C=DbHelper.TABLE_R811_DRAW_CANONICAL;
    static File file(){
        return new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                "history-cursors-"+UUID.randomUUID()+".db");
    }
    static void tx(SQLiteDatabase db,Runnable op){
        db.beginTransaction();
        try{op.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void schema(SQLiteDatabase db){
        tx(db,()->{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            DbHelper.ensureR35Schema(db);DbHelper.ensureR36Schema(db);DbHelper.ensureR906CriticalSchema(db);
            db.execSQL("CREATE TABLE "+DbHelper.TABLE_OOS_ACTION_LOG+"(target_issue TEXT PRIMARY KEY)");
            DbHelper.ensureR811CriticalSchema(db);
            db.execSQL(RuntimeSchemaR26.FEEDBACK);
            db.execSQL("CREATE TABLE draws(_id INTEGER PRIMARY KEY,issue TEXT UNIQUE,open_time INTEGER,fetch_time INTEGER,"
                    +"source_line TEXT,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty INTEGER,dirty_reason,first_seen_at,draw_hash_version,draw_hash_v2,raw_json)");
        });
        BaselineShadowR34.schema(db);
    }
    static Models.Draw row(int i){
        Models.Draw d=new Models.Draw();
        d.issue="20261228"+Integer.toString(10000+i).substring(1);
        d.openTime=com.ethk3.novaonepro.research.slowstage.StageClock.due(d.issue);
        d.fetchTime=d.openTime+158;
        d.sourceLine="SYNTHETIC";d.rawJson="test"+i;
        for(int j=0;j<10;j++)d.numbers[j]=1+(j+i)%10;
        return d;
    }
    static void put(SQLiteDatabase db,Models.Draw d){
        FetchLedgerR925.observeDrawWithinR82(db,d);
        var seal=DrawCanonicalizerR811.observeWithinWrite(db,d);
        assertTrue(seal.confirmed);
        assertEquals(DrawHashR36.sha256V2(d),seal.drawHash);
        assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,d.issue));
        db.execSQL("INSERT INTO draws VALUES(NULL,?,?,?,?,?,?,?,?,?,?,?,?,?,?,0,'',?,?,?,?)",
                new Object[]{d.issue,d.openTime,d.fetchTime,d.sourceLine,d.numbers[0],d.numbers[1],d.numbers[2],d.numbers[3],
                        d.numbers[4],d.numbers[5],d.numbers[6],d.numbers[7],d.numbers[8],d.numbers[9],
                        d.fetchTime,DrawHashR36.CURRENT_VERSION,seal.drawHash,d.rawJson});
        FetchLedgerR925.canonicalDrawWithinR82(db,d);
        enqueue(db,d);
    }
    static void enqueue(SQLiteDatabase db,Models.Draw d){
        SettlementTaskStoreR36.enqueueConfirmedWithinWrite(db,d,d.fetchTime+1,
                SettlementTaskStoreR36.BACKLOG,SettlementTaskStoreR36.PRIORITY_BACKLOG,"R914_DRAW_HISTORY_BATCH");
    }
    static long count(SQLiteDatabase db,String t){return DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+t,null);}
    static void verify(SQLiteDatabase db,int n){
        for(String t:List.of("draws",P,C,"r26_feedback",T))assertEquals(t,n,count(db,t));
        try(var c=db.rawQuery("SELECT d.issue,d.first_seen_at,d.draw_hash_v2,c.canonical_draw_hash,c.source_count,c.conflict_count,"
                +"p.raw_payload_sha256,p.permutation,f.payload,f.event_id,t.status,t.draw_hash,t.task_class,t.source,c.evidence_hash "
                +"FROM draws d JOIN "+C+" c ON d.issue=c.target_issue JOIN "+P+" p ON p.parsed_issue=d.issue "
                +"JOIN r26_feedback f ON f.source_hash=d.draw_hash_v2 JOIN "+T+" t ON t.target_issue=d.issue ORDER BY d.issue",null)){
            for(int i=1;i<=n;i++){
                var d=row(i);assertTrue(c.moveToNext());String hash=DrawHashR36.sha256V2(d),raw=V51ChecksumEngine.sha256(d.rawJson);
                assertEquals(d.issue,c.getString(0));assertEquals(d.fetchTime,c.getLong(1));
                assertEquals(hash,c.getString(2));assertEquals(hash,c.getString(3));
                assertEquals(1,c.getInt(4));assertEquals(0,c.getInt(5));
                assertEquals(raw,c.getString(6));assertEquals(d.numbersText(),c.getString(7));
                assertEquals(RuntimeSchemaR26.feedbackPayloadR35(d),c.getString(8));
                assertEquals(RuntimeSchemaR26.feedbackIdR35(d.issue),c.getString(9));
                assertEquals("PENDING",c.getString(10));assertEquals(hash,c.getString(11));
                assertEquals("BACKLOG",c.getString(12));assertEquals("R914_DRAW_HISTORY_BATCH",c.getString(13));
                assertEquals(V51ChecksumEngine.sha256(d.sourceLine+":"+hash+":"+raw),c.getString(14));
            }
            assertFalse(c.moveToNext());
        }
        assertEquals("ok",DatabaseUtils.stringForQuery(db,"PRAGMA integrity_check",null));
    }
    @Test public void newReceiptsDoNotOpenWindowsToLearnThatAnIndexedRowIsMissing(){
        for(boolean migrated:new boolean[]{false,true})validatePage(migrated);
    }
    private static void validatePage(boolean migrated){
        File f=file();AtomicInteger reads=new AtomicInteger();
        SQLiteDatabase.CursorFactory counter=(db,driver,table,query)->{
            reads.incrementAndGet();return new SQLiteCursor(driver,table,query);
        };
        int n=240,windows;
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,counter)){
            schema(db);
            // Research migration commits DDL after the baseline was verified.
            // This is also the first-boot order on a fully populated DB36.
            if(migrated)db.execSQL("CREATE TABLE post_baseline_catalog(change_id INTEGER PRIMARY KEY)");
            reads.set(0);long start=System.nanoTime();
            for(int from=0;from<n;from+=8){
                int first=from+1;
                tx(db,()->{for(int i=0;i<8;i++)put(db,row(first+i));});
            }
            windows=reads.get();
            System.out.println("SYNTHETIC_HISTORY_INGRESS rows="+n+" windows="+windows+" migrated="+migrated+" elapsedUs="+(System.nanoTime()-start)/1000);
            verify(db,n);
        }
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            verify(db,n);
            tx(db,()->{
                for(int i=1;i<=n;i+=8){
                    Models.Draw original=row(i);original.fetchTime+=60000;
                    assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,original).confirmed);
                    enqueue(db,original);
                }
            });
            verify(db,n);
        }
        assertTrue("Too many cursor windows for first receipts: "+windows,windows==0);
    }
    private static void aborted(String key,String injection,String expected){
        File f=file();
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            schema(db);
            tx(db,()->put(db,row(1)));
            db.execSQL("CREATE TEMP TRIGGER "+key+" "+injection+"; END");
            try{
                tx(db,()->{put(db,row(2));put(db,row(3));});
                fail("published a damaged receipt: "+key);
            }catch(IllegalStateException rejected){
                assertTrue(rejected.toString(),rejected.getMessage().contains(expected));
            }
            verify(db,1);
        }
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            verify(db,1);
            tx(db,()->{put(db,row(2));put(db,row(3));});
            verify(db,3);
        }
    }
    @Test public void ignoredOrAlteredSourceHasNoCanonicalHandoff(){
        aborted("ignored_source","BEFORE INSERT ON "+P+" WHEN NEW.parsed_issue='202612280003' BEGIN SELECT RAISE(IGNORE)",
                "DRAW_PROVENANCE_NOT_DURABLE");
        aborted("changed_source","AFTER INSERT ON "+P+" WHEN NEW.parsed_issue='202612280003' BEGIN UPDATE "+P
                +" SET raw_payload_sha256='changed' WHERE parsed_issue=NEW.parsed_issue","DRAW_PROVENANCE_NOT_DURABLE");
    }
    @Test public void firstReceiptRequiresItsExactPermutationAndSource(){
        for(String assignment:List.of("permutation='1,2,3,4,5,6,7,8,9,10'",
                "source_line='OTHER'","draw_hash='tampered'","provenance_id='different'")){
            aborted("wrong_source","AFTER INSERT ON "+P+" WHEN NEW.parsed_issue='202612280003' BEGIN UPDATE "+P
                    +" SET "+assignment+" WHERE parsed_issue=NEW.parsed_issue","DRAW_PROVENANCE_NOT_DURABLE");
        }
    }
    @Test public void anotherSourceStillCountsEvenWithTheSamePermutation(){
        File f=file();
        Models.Draw first=row(3),other=row(3);other.sourceLine="OTHER";
        other.fetchTime+=200;other.rawJson="second";
        String hash=DrawHashR36.sha256V2(first);
        String expected=V51ChecksumEngine.sha256("SYNTHETIC:"+hash+":"+V51ChecksumEngine.sha256(first.rawJson)
                +"|OTHER:"+hash+":"+V51ChecksumEngine.sha256(other.rawJson));
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            schema(db);
            tx(db,()->{
                put(db,first);
                var next=DrawCanonicalizerR811.observeWithinWrite(db,other);
                assertTrue(next.confirmed);
                assertEquals(2,next.sourceCount);
                assertEquals(expected,next.evidenceHash);
            });
        }
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            tx(db,()->{
                var replay=DrawCanonicalizerR811.observeWithinWrite(db,first);
                assertTrue(replay.confirmed);assertEquals(expected,replay.evidenceHash);
                enqueue(db,first);
            });
            assertEquals(1,count(db,T));assertEquals(1,count(db,"r26_feedback"));assertEquals(2,count(db,P));
            assertEquals(expected,DatabaseUtils.stringForQuery(db,"SELECT evidence_hash FROM "+C,null));
            assertEquals("ok",DatabaseUtils.stringForQuery(db,"PRAGMA integrity_check",null));
        }
    }
    @Test public void ignoredOrAlteredFeedbackAbortsTheWholeBatch(){
        aborted("ignored_feedback","BEFORE INSERT ON r26_feedback WHEN NEW.issue_ordinal="+TargetIssueResolver.sequenceOrdinalSU1(row(3).issue)
                +" BEGIN SELECT RAISE(IGNORE)","R26_FEEDBACK_NOT_DURABLE");
        aborted("changed_feedback","AFTER INSERT ON r26_feedback WHEN NEW.issue_ordinal="+TargetIssueResolver.sequenceOrdinalSU1(row(3).issue)
                +" BEGIN UPDATE r26_feedback SET payload='changed' WHERE event_id=NEW.event_id","R26_FEEDBACK_NOT_DURABLE");
    }
    @Test public void ignoredOrPrematurelyCompletedTaskHasNoDurableReceipt(){
        aborted("ignored_task","BEFORE INSERT ON "+T+" WHEN NEW.target_issue='202612280003' BEGIN SELECT RAISE(IGNORE)",
                "R36_DRAW_TASK_NOT_DURABLE");
        aborted("changed_task","AFTER INSERT ON "+T+" WHEN NEW.target_issue='202612280003' BEGIN UPDATE "+T
                +" SET status='COMPLETED' WHERE target_issue=NEW.target_issue","R36_DRAW_TASK_NOT_DURABLE");
    }
    @Test public void aDuplicateCannotRenameAnOriginalFeedbackOrdinalOrACompletedTask(){
        File f=file();
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            schema(db);tx(db,()->put(db,row(1)));
            try{
                tx(db,()->{
                    db.execSQL("UPDATE r26_feedback SET issue_ordinal=issue_ordinal+1");
                    enqueue(db,row(1));
                });
                fail("accepted changed ordinal");
            }catch(IllegalStateException expected){assertEquals("R26_FEEDBACK_CONFLICT",expected.getMessage());}
            verify(db,1);
            tx(db,()->{
                db.execSQL("UPDATE "+T+" SET status='COMPLETED',completed_at=12345,settlement_hash='original'");
                enqueue(db,row(1));
            });
        }
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            assertEquals(1,count(db,"r26_feedback"));
            assertEquals(1,count(db,T+" WHERE status='COMPLETED' AND completed_at=12345 AND settlement_hash='original'"));
        }
    }
}
