package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.V51ChecksumEngine;
import static com.ethk3.novaonepro.r952.RollingFrozenPublisherR343.*;

/** A committed first page reserves the review, never a certificate. All progress
 * is bound to the original immutable page chain, learner and queue generation.
 * A new head may train while the old version is being replayed. */
public final class RollingReviewR24 {
    static final String REVIEW="r24_rolling_review";
    static final long KEEP_MS=24L*60*60*1000;
    private RollingReviewR24(){}
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+REVIEW+"(version_id TEXT PRIMARY KEY,learner TEXT NOT NULL,"
                +"cutoff TEXT NOT NULL,binding TEXT NOT NULL,task_id TEXT NOT NULL,generation INTEGER NOT NULL,"
                +"verified INTEGER NOT NULL,total INTEGER NOT NULL,prefix TEXT NOT NULL,receipt TEXT NOT NULL,"
                +"started INTEGER NOT NULL,expires INTEGER NOT NULL,advanced INTEGER NOT NULL,"
                +"replayed_at INTEGER,replay_model TEXT,first_target TEXT,"
                +"CHECK(verified>0 AND verified<=total AND total<=1320))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_review_owner ON "+REVIEW+"(learner,version_id)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_review_identity BEFORE UPDATE OF "
                +"version_id,learner,cutoff,binding,task_id,total,started,expires ON "+REVIEW+
                " BEGIN SELECT RAISE(ABORT,'R24_REVIEW_LOCK'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_review_preserve BEFORE DELETE ON "+REVIEW+
                " BEGIN SELECT RAISE(ABORT,'R24_REVIEW_KEEP'); END");
    }
    static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    static String identity(String version,String learner,String cutoff,String protocol,String input,
                           String ast,String model,String result,String checkpoint,String prefix,int rows){
        return V51ChecksumEngine.sha256("R24_FREEZE_REVIEW|"+version+'|'+learner+'|'+cutoff+'|'+protocol+'|'+input
                +'|'+ast+'|'+model+'|'+result+'|'+checkpoint+'|'+prefix+'|'+rows);
    }
    static boolean timely(long start,long now){return start>0&&now>=start&&now-start<KEEP_MS;}
    static boolean hasPages(SQLiteDatabase db,String version){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+PAGE+" WHERE version_id=? LIMIT 1",new String[]{version})){
            return c.moveToFirst();
        }
    }
    /** The original task remains exclusive across restart. A pre-upgrade chain
     * is imported only after the original publisher has recomputed every page. */
    static void advance(SQLiteDatabase db,String version,String learner,String cutoff,String binding,
                        String task,long generation,int first,int end,int total,String before,
                        String prefix,String receipt,long now){
        require(db.inTransaction(),"R24_REVIEW_TX");
        long bytes=RollingStorageAccountingR343.liveBytes(db);
        if(bytes<0)throw new DevelopmentProductionCP12.Wait("WAIT_ROLLING_ACCOUNTING");
        require(bytes<=64L<<20,"R24_REVIEW_RAW_QUOTA");
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+REVIEW+" r WHERE r.learner=? AND r.version_id<>?"
                +" AND NOT EXISTS(SELECT 1 FROM "+TABLE+" f WHERE f.version_id=r.version_id)"
                +" AND NOT EXISTS(SELECT 1 FROM "+REJECT+" x WHERE x.version_id=r.version_id) LIMIT 1",
                new String[]{learner,version})){
            if(c.moveToFirst())throw new DevelopmentProductionCP12.Wait("WAIT_EXISTING_ROLLING_REVIEW");
        }
        long started;
        try(Cursor c=db.rawQuery("SELECT created_at FROM "+PAGE+" WHERE version_id=? AND first_index=0",new String[]{version})){
            require(c.moveToFirst(),"R24_REVIEW_FIRST_MISSING");started=c.getLong(0);
        }
        require(timely(started,now),"R24_REVIEW_RETENTION_EXPIRED");
        try(Cursor c=db.rawQuery("SELECT end_index,prefix_after,receipt_hash FROM "+PAGE+
                " WHERE version_id=? ORDER BY first_index DESC LIMIT 1",new String[]{version})){
            require(c.moveToFirst()&&c.getInt(0)==end&&prefix.equals(c.getString(1))&&receipt.equals(c.getString(2)),
                    "R24_REVIEW_TAIL_CAS");
        }
        try(Cursor c=db.rawQuery("SELECT verified,prefix,generation,binding,task_id,receipt FROM "+REVIEW+" WHERE version_id=?",
                new String[]{version})){
            if(!c.moveToFirst()){
                db.execSQL("INSERT INTO "+REVIEW+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,NULL,NULL,NULL)",
                    new Object[]{version,learner,cutoff,binding,task,generation,end,total,prefix,receipt,started,started+KEEP_MS,now});
                return;
            }
            require(binding.equals(c.getString(3))&&task.equals(c.getString(4)),"R24_REVIEW_SOURCE_CHANGED");
            if(end==c.getInt(0)&&prefix.equals(c.getString(1))&&receipt.equals(c.getString(5)))return;
            require(first==c.getInt(0)&&before.equals(c.getString(1))&&generation>c.getLong(2),"R24_REVIEW_PREDECESSOR");
        }
        db.execSQL("UPDATE "+REVIEW+" SET generation=?,verified=?,prefix=?,receipt=?,advanced=? WHERE version_id=?",
                new Object[]{generation,end,prefix,receipt,now,version});
    }
    static boolean check(SQLiteDatabase db,String version,String task,String binding,int rows,String prefix,long now){
        try(Cursor c=db.rawQuery("SELECT binding,task_id,verified,prefix,started,expires FROM "+REVIEW+" WHERE version_id=?",
                new String[]{version})){
            if(!c.moveToFirst())return false;
            require(binding.equals(c.getString(0))&&task.equals(c.getString(1))
                    &&rows==c.getInt(2)&&prefix.equals(c.getString(3)),"R24_REVIEW_SOURCE_CHANGED");
            require(timely(c.getLong(4),now)&&c.getLong(5)==c.getLong(4)+KEEP_MS,"R24_REVIEW_RETENTION_EXPIRED");
            return true;
        }
    }
    static void replayed(SQLiteDatabase db,String version,String binding,String model,String future,long now){
        require(db.inTransaction(),"R24_REVIEW_REPLAY_TX");
        db.execSQL("UPDATE "+REVIEW+" SET replayed_at=coalesce(replayed_at,?),replay_model=coalesce(replay_model,?),"
                +"first_target=coalesce(first_target,?) WHERE version_id=? AND binding=? AND verified=total "
                +"AND (replay_model IS NULL OR replay_model=?) AND started<=? AND expires>?",
                new Object[]{now,model,future,version,binding,model,now,now});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){
            require(c.moveToFirst()&&c.getInt(0)==1,"R24_REVIEW_NOT_VERIFIED");
        }
    }
    static String readback(SQLiteDatabase db,String id,long generation,String input,String cursor){
        if(cursor==null||!cursor.startsWith("ORIGINALS|"))return null;
        try(Cursor c=db.rawQuery("SELECT p.receipt_hash FROM "+ResearchTaskQueueR967.TABLE+" t JOIN "+REVIEW+
                " r ON r.task_id=t.task_id AND r.version_id=t.authority_ref AND r.generation=t.generation "
                +" JOIN "+PAGE+" p ON p.version_id=r.version_id AND p.end_index=r.verified AND p.prefix_after=r.prefix "
                +" AND p.receipt_hash=r.receipt WHERE t.kind=? AND t.status='YIELDED' AND t.task_id=? AND t.generation=? "
                +" AND t.input_hash=? AND t.cursor=? AND t.cursor=('ORIGINALS|'||r.verified||'|'||r.prefix)",
                new String[]{KIND,id,Long.toString(generation),input,cursor})){
            return c.moveToFirst()?c.getString(0):null;
        }
    }
}
