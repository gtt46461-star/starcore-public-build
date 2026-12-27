package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;

/** Permanent trial numbers are separate from projections and live pool
 * membership. Older rows reserve their number and name only. A migration
 * must never invent a registration clock, parent, proof or certificate. */
public final class PromotionBookR35 {
    private PromotionBookR35(){}
    public static final String TRIAL="r35_promotion", LEGACY="r35_prior_trial";
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("TRIALS",new String[]{
            "CREATE TABLE "+TRIAL+"(global_index INTEGER NOT NULL PRIMARY KEY CHECK(global_index>0),"
            +"experiment TEXT NOT NULL UNIQUE CHECK(length(experiment)=64),policy TEXT NOT NULL,"
            +"recipe TEXT NOT NULL,temperature REAL NOT NULL CHECK(temperature>0),semantic_abi TEXT NOT NULL,"
            +"registered_at INTEGER NOT NULL,head TEXT NOT NULL,head_open INTEGER NOT NULL,first_ordinal INTEGER NOT NULL,"
            +"alpha REAL NOT NULL,target_rate REAL NOT NULL,contract TEXT NOT NULL,origin TEXT NOT NULL,"
            +"receipt TEXT NOT NULL UNIQUE CHECK(length(receipt)=64),"
            +"CHECK(head_open>0 AND registered_at>=head_open AND first_ordinal>0 AND alpha>0 AND alpha<1 "
            +"AND target_rate BETWEEN 0 AND 1 AND length(policy)=64 AND length(recipe)=64 AND length(semantic_abi)>0))",
            "CREATE TABLE "+LEGACY+"(experiment TEXT NOT NULL,global_index INTEGER NOT NULL,"
            +"PRIMARY KEY(experiment,global_index))",
            "CREATE INDEX r35_prior_trial_number ON "+LEGACY+"(global_index,experiment)"},
            AdditiveDomainR35.appendOnly(TRIAL,"global_index=NEW.global_index OR experiment=NEW.experiment OR receipt=NEW.receipt"),
            AdditiveDomainR35.appendOnly(LEGACY,"experiment=NEW.experiment AND global_index=NEW.global_index"));
    static boolean exists(SQLiteDatabase db,String name){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{name})){
            return c.moveToFirst();
        }
    }
    public static void require(SQLiteDatabase db){DOMAIN.require(db);}
    public static void verify(SQLiteDatabase db){DOMAIN.verify(db);}
    public static void ensure(SQLiteDatabase db){
        boolean own=!db.inTransaction();
        if(own)db.beginTransaction();
        try{
            DOMAIN.ensure(db);
            reserveExisting(db);
            if(own)db.setTransactionSuccessful();
        }finally{if(own)db.endTransaction();}
    }
    private static void reserveExisting(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+LEGACY+" WHERE experiment='' AND global_index=0",null)){
            if(c.moveToFirst())return;
        }
        // The application can be upgraded before research has been enabled.
        // Preserve even unpaired owners. The zero row seals this one-time scan.
        StringBuilder rows=new StringBuilder("SELECT '',0");
        for(String[] source:new String[][]{
                {"r27_live_shadow","policy_hash","global_index"},
                {"r27_eprocess","policy_hash","global_index"},
                {"r30_registration_proof_r24","experiment_id","global_index"},
                {"r29_control_arm_r24","id","global_index"},
                {"r29_qual_calendar","experiment_id","0"}}) {
            if(exists(db,source[0]))rows.append(" UNION SELECT ").append(source[1]).append(',')
                    .append(source[2]).append(" FROM ").append(source[0]).append(" WHERE ")
                    .append(source[1]).append(" IS NOT NULL")
                    .append("0".equals(source[2])?"":" AND global_index>0");
        }
        db.execSQL("INSERT INTO "+LEGACY+"(experiment,global_index) "+rows);
    }
}
