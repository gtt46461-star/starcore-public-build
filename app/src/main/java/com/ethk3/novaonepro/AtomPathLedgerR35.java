package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/** Training inputs and prospective research use have different owners.
 * The keys must be joined through a matched fitted artifact and publication. */
public final class AtomPathLedgerR35 {
    public static final String INPUT="r35_atom_input",FIT="r35_atom_fit",SCORE="r35_atom_score";
    private AtomPathLedgerR35(){}
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("ATOM_PATH",new String[]{
            "CREATE TABLE "+INPUT+"(protocol TEXT NOT NULL,node TEXT NOT NULL,atom TEXT NOT NULL,spec TEXT NOT NULL,"
                    +"origin TEXT NOT NULL,outputs INTEGER NOT NULL CHECK(outputs BETWEEN 1 AND 4294967295),"
                    +"PRIMARY KEY(protocol,node))",
            "CREATE INDEX r35_input_atom ON "+INPUT+"(atom,protocol)",
            "CREATE TABLE "+FIT+"(artifact TEXT PRIMARY KEY,protocol TEXT NOT NULL,rows_hash TEXT NOT NULL,"
                    +"train_seen INTEGER NOT NULL,validation_seen INTEGER NOT NULL,"
                    +"CHECK(train_seen BETWEEN 0 AND 4294967295 AND validation_seen BETWEEN 0 AND 4294967295))",
            "CREATE INDEX r35_fitted_protocol ON "+FIT+"(protocol)",
            "CREATE TABLE "+SCORE+"(frozen TEXT NOT NULL,node TEXT NOT NULL,protocol TEXT NOT NULL,artifact TEXT NOT NULL,"
                    +"model TEXT NOT NULL,issue TEXT NOT NULL,prediction TEXT NOT NULL,features TEXT NOT NULL,"
                    +"outputs INTEGER NOT NULL CHECK(outputs BETWEEN 1 AND 4294967295),PRIMARY KEY(frozen,node),"
                    +"FOREIGN KEY(protocol,node) REFERENCES "+INPUT+"(protocol,node),"
                    +"FOREIGN KEY(artifact) REFERENCES "+FIT+"(artifact))",
            "CREATE INDEX r35_scored_artifact ON "+SCORE+"(artifact)"},
            AdditiveDomainR35.appendOnly(INPUT,"protocol=NEW.protocol AND node=NEW.node"),
            AdditiveDomainR35.appendOnly(FIT,"artifact=NEW.artifact"),
            AdditiveDomainR35.appendOnly(SCORE,"frozen=NEW.frozen AND node=NEW.node"));
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    public static boolean ready(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN(?,?,?,?)",
                new String[]{INPUT,FIT,SCORE,ImportDutyR35.DUTY})){
            if(!c.moveToFirst()||c.getInt(0)==0)return false;
            if(c.getInt(0)<3)throw new IllegalStateException("R35_INCOMPLETE_ATOM_PATH");
        }
        if(db.inTransaction())DOMAIN.require(db);else DOMAIN.verify(db);
        return true;
    }
}
