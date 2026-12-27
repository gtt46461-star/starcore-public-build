package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;

/** Append-only replay identity. A later grant cannot replace the owner of a prior birth. */
public final class ReplayLedgerR35 {
    private ReplayLedgerR35(){}
    public static final String ORIGIN="r35_grant_origin",FIT="r35_grant_fit";
    private static final String KEY="child=NEW.child AND dataset=NEW.dataset AND generation=NEW.generation";
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("REPLAY_GRANT",new String[]{
            "CREATE TABLE "+ORIGIN+"(child TEXT NOT NULL,dataset TEXT NOT NULL,generation INTEGER NOT NULL,"
            +"grant_id INTEGER NOT NULL,fence INTEGER NOT NULL,seq INTEGER NOT NULL,version TEXT NOT NULL,"
            +"mixed INTEGER NOT NULL,born INTEGER NOT NULL,PRIMARY KEY(child,dataset,generation),"
            +"CHECK(mixed IN(0,1) AND length(version)=64 AND seq>0 AND grant_id>0 AND fence>=0 AND born>0)) WITHOUT ROWID",
            "CREATE INDEX r35_grant_windows ON "+ORIGIN+"(grant_id,fence,seq)",
            "CREATE TABLE "+FIT+"(child TEXT NOT NULL,dataset TEXT NOT NULL,generation INTEGER NOT NULL,"
            +"train_through INTEGER NOT NULL,select_through INTEGER NOT NULL,trained INTEGER,"
            +"result TEXT NOT NULL,PRIMARY KEY(child,dataset,generation),"
            +"CHECK(train_through<select_through AND result IN('APPLIED','REPLAY','MIXED','NO_OWNER','MISSING',"
            +"'OWNER_CHANGED','CONFLICT') AND (result IN('APPLIED','REPLAY','MIXED'))=(trained IS NOT NULL))) WITHOUT ROWID",
            "CREATE INDEX r35_grant_fit_generation ON "+FIT+"(dataset,generation,result)"},
            AdditiveDomainR35.appendOnly(ORIGIN,KEY),AdditiveDomainR35.appendOnly(FIT,KEY));
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    public static void require(SQLiteDatabase db){DOMAIN.require(db);}
}
