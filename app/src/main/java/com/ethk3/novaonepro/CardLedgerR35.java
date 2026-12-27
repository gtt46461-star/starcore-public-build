package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;

/** The card study lives in the existing research transaction. A single
 * predecessor may have one successor, even across generation restarts,
 * input rollover and compiler upgrades. Never replace an old experiment. */
public final class CardLedgerR35 {
    private CardLedgerR35(){}
    public static final String EPOCH="r35_card_epoch",TRIAL="r35_card_trial";
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("CARD_STUDY",new String[]{
            "CREATE TABLE "+EPOCH+"(receipt TEXT NOT NULL PRIMARY KEY,prior TEXT NOT NULL UNIQUE,"
            +"series TEXT NOT NULL,round INTEGER NOT NULL,source TEXT NOT NULL,dataset TEXT NOT NULL,"
            +"probe TEXT NOT NULL,prefix TEXT NOT NULL,initial INTEGER NOT NULL,first INTEGER NOT NULL,"
            +"last INTEGER NOT NULL UNIQUE,episode TEXT NOT NULL UNIQUE,read_plan TEXT NOT NULL,"
            +"write_plan TEXT NOT NULL,first_use TEXT NOT NULL,result TEXT NOT NULL,slots INTEGER NOT NULL,"
            +"same_slot_changes INTEGER NOT NULL,details TEXT NOT NULL,frozen BLOB NOT NULL,"
            +"UNIQUE(series,round),CHECK(length(receipt)=64 AND length(prior) IN (0,64) "
            +"AND length(episode)=64 AND length(first_use) IN (0,64) AND first>initial AND last>=first "
            +"AND round>0 AND slots BETWEEN 4 AND 104 AND same_slot_changes BETWEEN 0 AND slots))",
            "CREATE TABLE "+TRIAL+"(trial TEXT NOT NULL PRIMARY KEY,epoch TEXT NOT NULL,dispatch INTEGER NOT NULL,"
            +"arm TEXT NOT NULL,execution TEXT NOT NULL UNIQUE,mechanism TEXT NOT NULL,kernel TEXT NOT NULL,"
            +"phenotype TEXT NOT NULL,operator TEXT NOT NULL,parents TEXT NOT NULL,trained TEXT NOT NULL,"
            +"status TEXT NOT NULL,updates INTEGER NOT NULL,acts INTEGER NOT NULL,hits INTEGER NOT NULL,"
            +"max_miss INTEGER NOT NULL,control_check INTEGER NOT NULL,raw_digest TEXT NOT NULL,raw BLOB NOT NULL,"
            +"UNIQUE(epoch,dispatch),FOREIGN KEY(epoch) REFERENCES "+EPOCH+"(receipt),"
            +"CHECK(arm IN ('FIXED','FEEDBACK') AND operator IN ('SEED','MUTATE','FUSE') AND updates>0 "
            +"AND hits BETWEEN 0 AND acts AND acts BETWEEN 0 AND 96 AND max_miss BETWEEN 0 AND acts "
            +"AND control_check IN (0,1) AND length(raw_digest)=64 AND length(trial)=64))",
            "CREATE INDEX r35_card_trial_law ON "+TRIAL+"(mechanism,epoch,arm)"},
            AdditiveDomainR35.appendOnly(EPOCH,"receipt=NEW.receipt OR prior=NEW.prior OR last=NEW.last "
                    +"OR episode=NEW.episode OR (series=NEW.series AND round=NEW.round)"),
            AdditiveDomainR35.appendOnly(TRIAL,"trial=NEW.trial OR execution=NEW.execution OR (epoch=NEW.epoch AND dispatch=NEW.dispatch)"));
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    public static void require(SQLiteDatabase db){DOMAIN.require(db);}
    public static void verify(SQLiteDatabase db){DOMAIN.verify(db);}
}
