package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;

/** The cursor owns each phase. An edge in r27_lineage can represent many different tasks. */
public final class GenerationLedgerR35 {
    private GenerationLedgerR35(){}
    public static final String EVENTS="r35_generation_event";
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("GENERATION_EVENT",new String[]{
            "CREATE TABLE "+EVENTS+"(loop TEXT NOT NULL,dataset_hash TEXT NOT NULL,generation INTEGER NOT NULL,"
            +"step INTEGER NOT NULL,task_key TEXT NOT NULL,kind TEXT NOT NULL,prior TEXT NOT NULL,"
            +"detail_json TEXT NOT NULL,digest TEXT NOT NULL,PRIMARY KEY(loop,dataset_hash,generation,step,task_key),"
            +"UNIQUE(loop,dataset_hash,generation,step),CHECK(generation>=0 AND step IN(7,8,9) "
            +"AND length(digest)=64 AND length(prior) IN(0,64)))",
            "CREATE INDEX r35_generation_task ON "+EVENTS+"(task_key,step,generation)"},
            AdditiveDomainR35.appendOnly(EVENTS,"loop=NEW.loop AND dataset_hash=NEW.dataset_hash "
                    +"AND generation=NEW.generation AND step=NEW.step"));
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    public static void require(SQLiteDatabase db){DOMAIN.require(db);}
}
