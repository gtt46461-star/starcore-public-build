package com.ethk3.novaonepro;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ProfileBridgeR24.*;

/** Disposable synthetic controls exercise the real frozen settlement reader,
 * learning engine, parent profile, CAS, lost acknowledgments and reopen. */
@RunWith(AndroidJUnit4.class)
public class ProfileBridgeR24AndroidTest {
    static final String PRED=FrozenCandidateAdapterR958.PREDRAW, AUTH=DbHelper.TABLE_R36_SETTLEMENT_TASK,
            CANON=DbHelper.TABLE_R811_DRAW_CANONICAL,F=ResearchEvaluationRunR967.EVAL,
            HASH=V51ChecksumEngine.sha256("TYPED_FIXTURE"),
            ID=ResearchEvaluationRunR967.PREFIX+HASH.substring(0,24);
    static void tx(SQLiteDatabase db,Runnable r){
        db.beginTransaction();
        try{r.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static File fresh()throws Exception{
        Context ctx=ApplicationProvider.getApplicationContext();
        return File.createTempFile("typed-",".sqlite",ctx.getCacheDir());
    }
    static SQLiteDatabase open(File f){return SQLiteDatabase.openOrCreateDatabase(f,null);}
    static String one(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(sql,c.moveToFirst());return c.getString(0);}
    }
    static void schema(SQLiteDatabase db){
        tx(db,()->{
            RollingFixtureR24.source(db);
            db.execSQL("CREATE TABLE "+PRED+"(target_issue TEXT,candidate_id TEXT,record_hash TEXT,input_hash TEXT,"
                    +"position,n1,n2,n3,score,captured_at,settled,hit,settlement_hash,label_hash,proof_error,"
                    +"PRIMARY KEY(candidate_id,target_issue))");
            db.execSQL("CREATE TABLE "+AUTH+"(target_issue TEXT PRIMARY KEY,draw_issue,draw_hash,status,settlement_hash,completed_at)");
            db.execSQL("CREATE TABLE "+CANON+"(target_issue TEXT PRIMARY KEY,status,canonical_draw_hash)");
            db.execSQL("CREATE TABLE "+F+"(candidate_id TEXT PRIMARY KEY,model_hash,structural_hash,created_issue,trained_until_issue)");
            db.execSQL("INSERT INTO "+F+" VALUES(?,?,?,'202409090001','202409080003')",new Object[]{ID,HASH,HASH});
            install(db);install(db);
        });
    }
    static Models.Draw settle(SQLiteDatabase db,int i){
        Models.Draw draw=new Models.Draw();draw.issue="20240909000"+i;draw.openTime=1726000000000L+60000*i;
        for(int k=0;k<10;k++)draw.numbers[k]=(k+(i==1?0:5))%10+1;
        String hash=DrawHashR36.sha256V2(draw),authority=V51ChecksumEngine.sha256("SETTLED|"+draw.issue);
        tx(db,()->{
            RollingFixtureR24.save(db,draw);
            db.execSQL("INSERT INTO "+PRED+" VALUES(?,?,?,?,1,1,2,3,.33,?,0,NULL,'','','')",
                    new Object[]{draw.issue,ID,V51ChecksumEngine.sha256("PRE|"+draw.issue),HASH,draw.openTime-1000});
            db.execSQL("INSERT INTO "+CANON+" VALUES(?,'CONFIRMED_CANONICAL_DRAW',?)",new Object[]{draw.issue,hash});
            db.execSQL("INSERT INTO "+AUTH+" VALUES(?,?,?,'COMPLETED',?,?)",new Object[]{draw.issue,draw.issue,hash,authority,draw.openTime+20});
            assertEquals(1,FrozenCandidateAdapterR958.settleOneR24(db,draw,authority,ID));
            assertEquals(0,FrozenCandidateAdapterR958.settleOneR24(db,draw,authority,ID));
        });
        return draw;
    }
    @Test public void originalOwnerCommitsOnceAcrossReopen()throws Exception{
        File f=fresh();
        try{
            Prepared first;
            try(SQLiteDatabase db=open(f)){
                schema(db);settle(db,1);settle(db,2);
                first=new Prepared(db,head(db,System.currentTimeMillis()));
                tx(db,()->assertTrue(first.commit(db)));
            }
            try(SQLiteDatabase db=open(f)){
                tx(db,()->assertFalse(first.commit(db)));
                assertEquals("1",one(db,"SELECT version FROM "+HEAD));
                Prepared next=new Prepared(db,head(db,System.currentTimeMillis()));
                assertEquals(first.next.profile,next.source.prior);
                assertThrows(IllegalArgumentException.class,()->tx(db,()->{
                    db.execSQL("UPDATE "+PRED+" SET score=.32 WHERE target_issue='202409090002'");
                    next.commit(db);
                }));
                assertEquals("1",one(db,"SELECT version FROM "+HEAD));
                tx(db,()->assertTrue(next.commit(db)));assertNull(head(db,System.currentTimeMillis()));
                try(Cursor c=db.rawQuery("SELECT payload,profile_hash,receipt FROM "+HEAD,null)){
                    assertTrue(c.moveToFirst());Models.DeepProfile p=ProfileModelR24.decode(c.getBlob(0),c.getString(1));
                    assertEquals(2,p.totalSample);assertEquals(1,p.totalHit);assertEquals(next.receipt,c.getString(2));
                }
                assertEquals("2",one(db,"SELECT count(DISTINCT receipt) FROM "+WORK+" WHERE state='COMMITTED' AND action<>''"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void absentParentOrOriginalDrawDoesNotWriteProfile()throws Exception{
        File f=fresh();
        try(SQLiteDatabase db=open(f)){
            schema(db);Models.Draw d=settle(db,1);String[] key=head(db,System.currentTimeMillis());
            tx(db,()->db.execSQL("DELETE FROM "+F));
            assertEquals("WAIT_FROZEN_VERSION",assertThrows(Missing.class,()->new Prepared(db,key)).getMessage());
            tx(db,()->{
                db.execSQL("INSERT INTO "+F+" VALUES(?,?,?,'202409090001','202409080003')",new Object[]{ID,HASH,HASH});
                db.execSQL("DELETE FROM "+CANON);
            });
            String reason=assertThrows(Missing.class,()->new Prepared(db,key)).getMessage();
            assertEquals("WAIT_DRAW_OR_AUTHORITY",reason);
            tx(db,()->assertTrue(hold(db,key,reason,false,100)));
            assertNull(head(db,30099));assertArrayEquals(key,head(db,30100));
            assertEquals("0",one(db,"SELECT count(*) FROM "+HEAD));
            assertEquals("WAIT",one(db,"SELECT state FROM "+WORK+" WHERE target='"+d.issue+"'"));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
