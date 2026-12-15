package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ReportJourneyR24.*;

@RunWith(AndroidJUnit4.class)
public final class ReportJourneyR24AndroidTest {
    static final long OPEN=1796895200000L;
    static final String BASE="202612101439",NEXT="202612101440",AFTER="202612110001";
    static final String JOB="0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    static final String SHA="89abcdef0123456789abcdef0123456789abcdef0123456789abcdef01234567";
    static Map<String,Object> mark(long at){
        return new LinkedHashMap<>(Map.of("factsReadAt",at,"sourceCommit",BuildConfig.SOURCE_COMMIT_R26,
                "reportJobId",JOB,"sourceManifest",Map.of("snapshotSha256",SHA)));
    }
    static Map<?,?> read(Map<?,?> report,String key,String stage){
        Map<?,?> r=(Map<?,?>)report.get(key);
        assertNotNull(r);assertEquals(stage,r.get("stage"));return r;
    }
    private SQLiteDatabase db;
    @Before public void setup(){
        db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER)");
        db.execSQL("CREATE TABLE "+REQUEST+"(target_issue TEXT PRIMARY KEY,base_issue TEXT,generation INTEGER,"+
                "request_hash TEXT,request_at INTEGER,deadline_at INTEGER)");
        db.execSQL("CREATE TABLE "+RESULT+"(target_issue TEXT PRIMARY KEY)");
        db.execSQL("CREATE TABLE "+SelectionReceiptR24.TABLE+"(target_issue TEXT PRIMARY KEY,base_issue TEXT,"+
                "generation INTEGER,request_hash TEXT,request_at INTEGER,deadline_at INTEGER,dispatch TEXT)");
        db.execSQL("INSERT INTO draws VALUES(?,?,0)",new Object[]{BASE,OPEN});
        db.execSQL("INSERT INTO draws VALUES(?,?,1)",new Object[]{AFTER,OPEN+120000});
        db.beginTransaction();
    }
    @After public void close(){db.endTransaction();db.close();}
    @Test public void oldReceiptAndDirtyHeadCannotFillAMissingOpportunity(){
        var r=capture(db,mark(OPEN+300),true,null);
        assertEquals("SNAPSHOT_READ",r.get("stage"));
        assertEquals(NEXT,read(r,CURRENT,"MISSING_REQUEST").get("target"));
        read(r,LAST,"NO_REQUEST");read(r,PAID,"NO_EXACT_RESULT");
        db.execSQL("INSERT INTO "+RESULT+" VALUES(?)",new Object[]{BASE});
        db.execSQL("INSERT INTO "+REQUEST+" VALUES(?,?,2,?,?,?)",new Object[]{NEXT,BASE,JOB,OPEN+5,OPEN+60000});
        var v=capture(db,mark(OPEN+120004),true,null);
        assertEquals(2L,read(v,CURRENT,"STALE_BASE").get("missing"));
        assertEquals(NEXT,read(v,LAST,"MISSING_OPENING").get("target"));
        assertEquals(BASE,read(v,PAID,"MISSING_REQUEST").get("target"));
        assertEquals(false,v.get("canClaimFuture"));assertEquals(false,v.get("canGrant"));
    }
    @Test public void foreignOpeningRejectedBeforeConsultingAnyClaimedResult(){
        db.execSQL("INSERT INTO "+REQUEST+" VALUES(?,?,2,?,?,?)",new Object[]{NEXT,BASE,JOB,OPEN+5,OPEN+60000});
        db.execSQL("INSERT INTO "+SelectionReceiptR24.TABLE+" VALUES(?,?,2,?,?,?,'LIVE_RETURNED')",
                new Object[]{NEXT,BASE,SHA,OPEN+5,OPEN+60000});
        var v=capture(db,mark(OPEN+200),true,null);
        assertEquals("REQUEST_CHANGED",read(v,LAST,"UNVERIFIED_SOURCE").get("reason"));
        assertFalse(read(v,CURRENT,"UNVERIFIED_SOURCE").containsKey("net"));
    }
    @Test public void sharedScopeOrMissingJobDoesNotCreateEvidenceAndCancelPropagates(){
        var incomplete=mark(OPEN+200);incomplete.remove("reportJobId");
        assertEquals("UNPINNED",capture(db,incomplete,true,null).get("stage"));
        assertFalse(capture(db,mark(OPEN+200),false,null).containsKey(LAST));
        var stop=new CancellationSignal();stop.cancel();
        assertThrows(OperationCanceledException.class,()->capture(db,mark(OPEN+200),true,stop));
    }
}
