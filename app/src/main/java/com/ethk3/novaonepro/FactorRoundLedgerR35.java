package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.FactorStudyR24;

/** Additional cohorts have their own append-protected table. No change to
 * the signed 0..199 range, plan identities, evidence or fitting protocol. */
public final class FactorRoundLedgerR35 {
    private FactorRoundLedgerR35(){}
    public static final String ARM="r35_factor_arm";
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("FACTOR_ROUND",
            FactorStudyR24.extensionDDL(),new String[]{
                "CREATE TRIGGER r35_factor_sequence BEFORE INSERT ON "+ARM+
                " WHEN NEW.pair<>(SELECT coalesce(max(pair),199) FROM "+ARM+")+1-NEW.side"
                +" OR (NEW.side=1 AND NOT EXISTS(SELECT 1 FROM "+ARM+" WHERE pair=NEW.pair AND side=0))"
                +" OR (NEW.side=0 AND (SELECT count(*) FROM "+ARM+" WHERE state='PENDING')>2)"
                +" OR (NEW.side=0 AND NEW.pair%200=0 AND EXISTS(SELECT 1 FROM "+ARM+" WHERE state='PENDING'))"
                +" BEGIN SELECT RAISE(ABORT,'R35_FACTOR_ROUND_SEQUENCE'); END"});
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    public static void require(SQLiteDatabase db){DOMAIN.require(db);}
}
