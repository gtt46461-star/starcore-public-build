package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import com.ethk3.novaonepro.ImportDutyR35;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbStore;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.*;
import static com.ethk3.novaonepro.r952.CandidateAstR952.Family;

/** Durable scheduling only. A wake confers neither a seed nor model eligibility. */
public final class FamilyWakeR24 {
    private FamilyWakeR24() {}
    static final String WAKE="r24_family_wake";
    static final String LANES="r24_import_turn";
    static boolean usesSeed(Family family){
        switch(family){
            case LINEAR:case LOGISTIC:case NEURAL:case TREE:case HYBRID:return true;
            default:return false;
        }
    }
    static boolean waitingForSeed(String reason){
        return "WAIT_MOLECULE_CATALOG_VERIFICATION".equals(reason)||"WAIT_FEATURE_SEED".equals(reason)
                ||"WAIT_NUMERIC_PARENT_FEATURE".equals(reason);
    }
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WAKE+"(family TEXT PRIMARY KEY,prefix_hash TEXT NOT NULL,"
                +"material_rows INTEGER NOT NULL,material_generation INTEGER NOT NULL,variant INTEGER NOT NULL,"
                +"due INTEGER NOT NULL,previous_reason TEXT NOT NULL,selected_at INTEGER NOT NULL DEFAULT 0,"
                +"outcome TEXT NOT NULL DEFAULT '',completed_at INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+LANES+"(singleton INTEGER PRIMARY KEY CHECK(singleton=1),"
                +"turn INTEGER NOT NULL,priority INTEGER NOT NULL,prefix_hash TEXT NOT NULL DEFAULT '')");
        db.execSQL("INSERT OR IGNORE INTO "+LANES+"(singleton,turn,priority) VALUES(1,0,1)");
    }
    static boolean familyTurn(DbStore store){
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_TRAIN_CATALOG_TURN",db->{
            db.execSQL("UPDATE "+LANES+" SET turn=1-turn WHERE singleton=1");
            try(Cursor c=db.rawQuery("SELECT turn FROM "+LANES+" WHERE singleton=1",null)){
                need(c.moveToFirst());
                boolean ordinary=c.getInt(0)==0;
                boolean selected=ImportDutyR35.offer(db,ImportDutyR35.RULE,ordinary,System.currentTimeMillis());
                // An extra recovery visit must not consume the catalog page's place.
                if(selected&&!ordinary)db.execSQL("UPDATE "+LANES+" SET turn=0 WHERE singleton=1");
                return selected;
            }
        });
    }
    static final class Choice {
        final Family family;final boolean wake;final String prefix;
        Choice(Family f,boolean w,String p){family=f;wake=w;prefix=p;}
    }
    static void observe(SQLiteDatabase db,String prefix,int rows,long gen){
        need(db.inTransaction()&&prefix!=null&&prefix.length()==64&&rows>0&&rows<=ModernSeedFactoryCP12.TOTAL);
        // Five bounded lookups, only when a new material prefix becomes visible.
        for(Family f:Family.values())if(usesSeed(f)){
            int variant;String reason;
            try(Cursor c=db.rawQuery("SELECT next_variant,last_reason FROM "+CURSOR+" WHERE family=?",new String[]{f.name()})){
                need(c.moveToFirst());variant=c.getInt(0);reason=c.getString(1);
            }
            if(variant>=LIMIT||!waitingForSeed(reason))continue;
            db.execSQL("INSERT OR IGNORE INTO "+WAKE+"(family,prefix_hash,material_rows,material_generation,variant,"
                    +"due,previous_reason) VALUES(?,?,?,?,?,1,?)",new Object[]{f.name(),prefix,rows,gen,variant,reason});
            // Preserve ordering across frequent importer callbacks. A waiting
            // late family must not lose its place to a newly added first family.
            db.execSQL("UPDATE "+WAKE+" SET prefix_hash=?,material_rows=?,material_generation=?,variant=?,"
                    +"due=1,previous_reason=?,outcome='',completed_at=0 WHERE family=? AND prefix_hash<>?",
                    new Object[]{prefix,rows,gen,variant,reason,f.name(),prefix});
        }
        db.execSQL("UPDATE "+LANES+" SET prefix_hash=? WHERE singleton=1",new Object[]{prefix});
    }
    static Choice pick(SQLiteDatabase db){
        int next;long generation;boolean priority;String prior;
        try(Cursor c=db.rawQuery("SELECT w.next_family,w.generation,l.priority,l.prefix_hash FROM "+WHEEL
                +" w JOIN "+LANES+" l ON w.singleton=l.singleton WHERE w.singleton=1",null)){
            need(c.moveToFirst());next=c.getInt(0);generation=c.getLong(1);priority=c.getInt(2)!=0;prior=c.getString(3);
        }
        ModernSeedFactoryCP12.Checkpoint verified=ModernSeedFactoryCP12.verifiedVersionR24(db,prior);
        String prefix=verified==null?"":verified.material.prefix;
        if(verified!=null&&!prior.equals(prefix))observe(db,prefix,verified.material.row,verified.generation);
        Family chosen=null;
        if(!prefix.isEmpty())try(Cursor c=db.rawQuery("SELECT p.family,c.last_reason FROM "+WAKE+" p JOIN "+CURSOR
                +" c ON p.family=c.family AND p.variant=c.next_variant WHERE p.due=1 AND p.prefix_hash=?"
                +" ORDER BY p.selected_at,p.family",new String[]{prefix})){
            while(c.moveToNext()){
                Family f=Family.valueOf(c.getString(0));
                if(usesSeed(f)&&waitingForSeed(c.getString(1))&&(priority||f.ordinal()==next)){chosen=f;break;}
            }
        }
        // Alternate urgent wake and the unchanged round-robin owner. Rapid
        // materialization cannot starve existing strategies or teacher families.
        boolean urgent=chosen!=null&&priority;
        if(!urgent){
            db.execSQL("UPDATE "+WHEEL+" SET next_family=?,generation=generation+1 WHERE singleton=1 AND generation=?",
                    new Object[]{(next+1)%Family.values().length,generation});
            need(DevelopmentProductionCP12.changed(db)==1);
        }
        db.execSQL("UPDATE "+LANES+" SET priority=? WHERE singleton=1",new Object[]{urgent?0:1});
        if(chosen==null)return new Choice(Family.values()[next],false,prefix);
        db.execSQL("UPDATE "+WAKE+" SET due=0,selected_at=?,outcome='SELECTED' WHERE family=? AND prefix_hash=? AND due=1",
                new Object[]{System.currentTimeMillis(),chosen.name(),prefix});
        need(DevelopmentProductionCP12.changed(db)==1);
        return new Choice(chosen,true,prefix);
    }
    static void result(SQLiteDatabase db,Family f,int variant,String reason,long now){
        db.execSQL("UPDATE "+WAKE+" SET outcome=?,completed_at=? WHERE family=? AND variant=? AND due=0",
                new Object[]{reason,now,f.name(),variant});
    }
    private static void need(boolean ok){if(!ok)throw new IllegalStateException("R24_FAMILY_WHEEL_IDENTITY");}
}
