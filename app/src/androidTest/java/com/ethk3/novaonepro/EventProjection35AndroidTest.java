package com.ethk3.novaonepro;

import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteCursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.RuntimeEventLedgerR926.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class EventProjection35AndroidTest {
    private static final String ISSUE="202612240133";
    private static Event e(int i,String type,int rank,String epoch,String attempt,long at) {
        return Event.replay("original-"+i,ISSUE,epoch,attempt,type,"step-"+i,rank,
                "payload-"+i,"captured","receipt-"+i,at);
    }
    private static void schema(SQLiteDatabase db){
        db.beginTransaction();
        try {ensureSchema(db);db.setTransactionSuccessful();}
        finally {db.endTransaction();}
    }
    private static boolean add(SQLiteDatabase db,Event event){
        db.beginTransaction();
        try {
            boolean wrote=appendWithinTransaction(db,event);
            db.setTransactionSuccessful();
            return wrote;
        } finally {db.endTransaction();}
    }
    private static String row(SQLiteDatabase db){
        try(var c=db.rawQuery("SELECT * FROM "+TABLE_PROJECTION+" WHERE target_issue=?",new String[]{ISSUE})){
            assertTrue(c.moveToFirst());
            StringBuilder all=new StringBuilder();
            for(int i=0;i<c.getColumnCount();i++){
                all.append(c.getColumnName(i)).append('=').append(c.getString(i)).append('|');
            }
            assertFalse(c.moveToNext());
            return all.toString();
        }
    }

    @Test public void appendAndRebuildNeverMaterializeThePriorProjection() throws Exception {
        var cache=InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir();
        File file=File.createTempFile("projection-r35-",".db",cache);
        AtomicInteger reads=new AtomicInteger();
        SQLiteDatabase.CursorFactory factory=(db,driver,table,query)->{
            if (query.toString().contains(" FROM "+TABLE_PROJECTION+" WHERE game_code="))reads.incrementAndGet();
            return new SQLiteCursor(driver,table,query);
        };
        String expected,csv;
        int calls;
        try {
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,factory)){
                schema(db);
                int before=reads.get();
                String[] types={"REQUESTED","ACCEPTED","QUEUED","STARTED","FROZEN","CANONICAL",
                        "SETTLED","FULL","LEARNED","REJECTED","RECOVERY","FETCH_BINDING_R82"};
                int[] ranks={10,20,30,40,50,60,70,80,90,20,90,10};
                for(int i=0;i<types.length;i++){
                    Event event=e(i,types[i],ranks[i],i==10?"":"epoch"+i,i==8?"":"try"+i,5000-i);
                    assertTrue(add(db,event));
                    assertFalse(add(db,event));
                }
                calls=reads.get()-before;
                Projection p=readProjection(db,ISSUE);
                assertNotNull(p);
                assertEquals("step-10",p.currentState);
                assertEquals("original-11",p.lastEventId);
                assertEquals(90,p.stateRank);
                assertEquals("epoch8",p.epochId);
                assertEquals("try10",p.attemptId);
                assertEquals(5000,p.asOf);
                assertEquals("step-9",p.lastErrorCode);
                assertEquals(DatabaseUtils.longForQuery(db,"SELECT MAX(seq) FROM "+TABLE_EVENT,null),p.eventWatermark);
                assertArrayEquals(new int[]{1,1,1,1,1,1,1,1,1,1,1},new int[]{p.requestSeen,p.acceptedSeen,
                        p.rejectedSeen,p.queuedSeen,p.startedSeen,p.frozenSeen,p.canonicalSeen,p.settledSeen,
                        p.fullSeen,p.learnedSeen,p.recoverySeen});
                expected=row(db);
                csv=exportCsv(db,10);
                assertTrue(csv.contains(ISSUE));
                assertEquals(1,db.delete(TABLE_PROJECTION,"target_issue=?",new String[]{ISSUE}));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,factory)){
                int before=reads.get();
                db.beginTransaction();
                try {assertEquals(1,reconcile(db,10));db.setTransactionSuccessful();}
                finally {db.endTransaction();}
                int replay=reads.get()-before;
                assertEquals(expected,row(db));
                assertEquals(csv,exportCsv(db,10));
                assertEquals(0,reconcile(db,10));
                assertEquals(12,DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM "+TABLE_EVENT,null));
                System.out.println("R35_PROJECTION appendReads="+calls+" replayReads="+replay
                        +" hash="+V51ChecksumEngine.sha256(expected)+" csv="+V51ChecksumEngine.sha256(csv));
                assertEquals("Each event used to allocate a cursor to reload 18 fields",0,calls+replay);
            }
        } finally {SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void rollbackAndAnotherIssueKeepTheOriginalProjection() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            assertTrue(add(db,e(20,"SETTLED",70,"e","a",4000)));
            String first=row(db);
            assertTrue(add(db,Event.of("202612240134","b","c","CANONICAL","OTHER",60,
                    "body","other","second-issue")));
            assertEquals(first,row(db));
            db.execSQL("CREATE TEMP TRIGGER refuse_projection BEFORE INSERT ON "+TABLE_PROJECTION+
                    " WHEN NEW.target_issue='"+ISSUE+"' BEGIN SELECT RAISE(ABORT,'injected'); END");
            try {add(db,e(21,"LEARNED",90,"later","later",5000));fail("aborted projection");}
            catch(SQLiteException rejected){assertTrue(rejected.toString().contains("injected"));}
            assertEquals(first,row(db));
            assertEquals(2,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+TABLE_EVENT,null));
            db.execSQL("DROP TRIGGER refuse_projection");
            assertTrue(add(db,e(21,"LEARNED",90,"later","later",5000)));
            assertEquals("step-21",readProjection(db,ISSUE).currentState);
            assertEquals("OTHER",readProjection(db,"202612240134").currentState);
        }
    }
}
