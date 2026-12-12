package com.ethk3.novaonepro.r952;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RollingFrozenPublisherR343.*;
import static com.ethk3.novaonepro.r952.RollingReviewR24.*;
import static org.junit.Assert.*;

/** Controlled queue/page interleavings. No model, publication or future score is credited. */
@RunWith(AndroidJUnit4.class)
public class RollingReviewR24AndroidTest {
    static final String V=RollingLearnerR343.VERSION,H=RollingLearnerR343.HEAD,O=RollingLearnerR343.OFFER;
    static final long START=1800000000000L;
    static void base(SQLiteDatabase db){
        ResearchTaskQueueR967.schema(db);RollingFrozenPublisherR343.schema(db);
        db.execSQL("CREATE TABLE research_lifecycle_r932(candidate_key TEXT PRIMARY KEY,state)");
        db.execSQL("CREATE TABLE "+RollingStorageAccountingR343.CAPACITY+"(singleton,phase,live_bytes)");
        db.execSQL("INSERT INTO "+RollingStorageAccountingR343.CAPACITY+" VALUES(1,2,65536)");
        db.execSQL("CREATE TABLE "+V+"(version_id TEXT PRIMARY KEY,candidate_id,state,model_hash,receipt_hash,cutoff_issue)");
        db.execSQL("CREATE TABLE "+H+"(candidate_id TEXT PRIMARY KEY,version_id,through_issue,model_hash)");
        db.execSQL("CREATE TABLE "+O+"(version_id TEXT PRIMARY KEY,candidate_id,cutoff_issue,model_hash,receipt_hash,created_at)");
    }
    static void offer(SQLiteDatabase db,String who,String version,int boundary){
        db.execSQL("INSERT INTO "+V+" VALUES(?,?,'COMPLETE',?,?,?)",
                new Object[]{version,who,"m"+version,"r"+version,issue(boundary)});
        db.execSQL("INSERT INTO "+O+" VALUES(?,?,?,?,?,?)",
                new Object[]{version,who,issue(boundary),"m"+version,"r"+version,boundary});
        db.execSQL("INSERT OR REPLACE INTO "+H+" VALUES(?,?,?,?)",new Object[]{who,version,issue(boundary),"m"+version});
    }
    static void page(SQLiteDatabase db,String v,String owner,String task,int n,int total){
        int at=n*32,end=Math.min(at+32,total);
        db.execSQL("INSERT INTO "+PAGE+" VALUES(?,?,?,?,?,?,?)",
                new Object[]{v,at,end,"p"+at,"p"+end,"h"+end,START+n});
        advance(db,v,owner,issue(0),"binding"+v,task,n+1L,at,end,total,"p"+at,"p"+end,"h"+end,START+n);
    }
    @Test public void sevenHeadChangesKeep294PagesAndBindExactlyOneReview()throws Exception{
        File file=file();
        try(SQLiteDatabase db=open(file)){
            tx(db,()->{
                base(db);
                for(int i=0;i<7;i++){
                    String who="c"+i,v="v"+i;offer(db,who,v,0);
                    for(int n=0;n<42;n++)page(db,v,who,"t"+i,n,1320);
                    offer(db,who,v+"-new",1);
                }
                offer(db,"middle","a",0);page(db,"a","middle","t7",0,64);offer(db,"middle","b",1);
                assertNull(superseded(db,"a"));page(db,"a","middle","t7",1,64);
                offer(db,"fresh","x",0);offer(db,"fresh","y",1);
                assertEquals("x",superseded(db,"x")[0]);assertNull(superseded(db,"y"));
            });
        }
        try(SQLiteDatabase db=open(file)){
            tx(db,()->{
                assertEquals("296",value(db,"SELECT count(*) FROM "+PAGE));
                for(int i=0;i<7;i++){
                    String v="v"+i;assertNull(superseded(db,v));assertTrue(pinsRawVersion(db,v));
                    assertTrue(check(db,v,"t"+i,"binding"+v,1320,"p1320",START+100));
                    assertThrows(IllegalStateException.class,()->check(db,v,"old","binding"+v,1320,"p1320",START+100));
                    assertThrows(IllegalStateException.class,()->check(db,v,"t","tampered",1320,"p1320",START+100));
                }
                assertThrows(IllegalStateException.class,()->check(db,"v0","t0","bindingv0",1320,"p1320",START+KEEP_MS));
                assertEquals("0",value(db,"SELECT count(*) FROM "+TABLE));
                assertEquals("0",value(db,"SELECT count(*) FROM "+REJECT));
            });
            assertThrows(DevelopmentProductionCP12.Wait.class,()->tx(db,()->page(db,"b","middle","other",0,64)));
            assertFalse(hasPages(db,"b"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void rolledBackFinalPageAndLostAckOnReopen()throws Exception{
        File file=file();
        String input=sha("input"),cursor="ORIGINALS|32|p32";
        String id=ResearchTaskQueueR967.naturalKey(KIND,"v",issue(1),"P");
        try(SQLiteDatabase db=open(file)){
            tx(db,()->{
                base(db);offer(db,"learner","v",0);
                ResearchTaskQueueR967.enqueue(db,KIND,"v",issue(1),"P",input,"v");
            });
            assertThrows(IllegalArgumentException.class,()->tx(db,()->{
                page(db,"v","learner",id,0,32);
                throw new IllegalArgumentException("INJECT_REJECTION");
            }));
            assertFalse(hasPages(db,"v"));
            assertEquals("0",value(db,"SELECT count(*) FROM "+REVIEW));
            tx(db,()->{
                ResearchTaskQueueR967.Lease l=ResearchTaskQueueR967.claim(db,KIND,System.currentTimeMillis());
                assertNotNull(l);page(db,"v","learner",id,0,32);
                assertTrue(ResearchTaskQueueR967.yield(db,l,cursor,"ROLLING_PUBLICATION_ORIGINAL_PAGE",250));
            });
        }
        try(SQLiteDatabase db=open(file)){
            assertEquals("h32",readback(db,id,1,input,cursor));assertEquals("h32",readback(db,id,1,input,cursor));
            assertNull(readback(db,id,0,input,cursor));assertNull(readback(db,id,1,sha("other"),cursor));
            assertNull(readback(db,id,1,input,"ORIGINALS|32|fake"));
            assertEquals("1",value(db,"SELECT count(*) FROM "+PAGE));
            assertThrows(IllegalStateException.class,()->tx(db,()->
                    replayed(db,"v","wrong","m",issue(2),START+20)));
            assertEquals("0",value(db,"SELECT count(*) FROM "+REVIEW+" WHERE replayed_at IS NOT NULL"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
