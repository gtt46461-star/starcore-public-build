package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import java.util.*;

/** CP4 allows deletion under an authenticated retention permit. Even the same
 * business key is a fresh queue instance on reinsert. CP12 reviews must never
 * transfer to that instance. Existing rows are epoch zero until retired. */
public final class TaskBirthR24 {
    private TaskBirthR24(){}
    public static final String STEP="R24_CP12_QUEUE_BIRTH_V1";
    static final String TABLE="r24_train_birth",Q=ResearchTaskQueueR967.TABLE;
    static final String SCHEMA="CREATE TABLE "+TABLE+"(epoch INTEGER PRIMARY KEY AUTOINCREMENT,task TEXT UNIQUE NOT NULL)";
    static final String ADD="CREATE TRIGGER r24_train_birth_add AFTER INSERT ON "+Q+" WHEN NEW.kind='TRAIN_CANDIDATE'"
            +" BEGIN DELETE FROM "+TABLE+" WHERE task=NEW.task_id; INSERT INTO "+TABLE+"(task) VALUES(NEW.task_id); END";
    static final String END="CREATE TRIGGER r24_train_birth_end AFTER DELETE ON "+Q+" WHEN OLD.kind='TRAIN_CANDIDATE'"
            +" BEGIN DELETE FROM "+TABLE+" WHERE task=OLD.task_id; END";
    static final String PERMIT=ResearchMigrationRegistryR952.permittedTaskDeleteR24();
    public static Set<String> objects(){return new HashSet<>(Arrays.asList("r24_train_birth_add","r24_train_birth_end"));}
    public static void attach(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R24_BIRTH_OWNER");
        db.execSQL(SCHEMA.replace("CREATE TABLE ","CREATE TABLE IF NOT EXISTS "));
        for(String g:new String[]{ADD,END})db.execSQL(g.replace("CREATE TRIGGER ","CREATE TRIGGER IF NOT EXISTS "));
        if(!exact(db))throw new IllegalStateException("R24_BIRTH_GUARDS");
    }
    public static boolean exact(SQLiteDatabase db){
        int seen=0;
        try(Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE name IN ('r24_train_birth','r24_train_birth_add','r24_train_birth_end')",null)){
            while(c.moveToNext()){
                String sql=c.getString(0);
                if(!SCHEMA.equals(sql)&&!ADD.equals(sql)&&!END.equals(sql))return false;
                seen++;
            }
        }
        return seen==3;
    }
    static long epoch(SQLiteDatabase db,String id){
        try(Cursor c=db.rawQuery("SELECT epoch FROM "+TABLE+" WHERE task=?",new String[]{id})){
            if(!c.moveToFirst())return 0;
            long value=c.getLong(0);
            if(value<1)throw new IllegalStateException("R24_BIRTH_EPOCH");
            return value;
        }
    }
}
