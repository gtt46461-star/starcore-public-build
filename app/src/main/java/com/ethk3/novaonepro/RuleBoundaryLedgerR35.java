package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;

/** Separately stamped, append-only extension of the original search attempts. */
public final class RuleBoundaryLedgerR35 {
    private RuleBoundaryLedgerR35(){}
    public static final String TABLE="r35_rule_boundary";
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("RULE_BOUNDARY",new String[]{
        "CREATE TABLE "+TABLE+"(mechanism TEXT NOT NULL,variant INTEGER NOT NULL,attempt TEXT NOT NULL,"
        +"prior TEXT NOT NULL,protocol TEXT NOT NULL,points INTEGER NOT NULL CHECK(points>36),"
        +"mask_hash TEXT NOT NULL,values_hash TEXT NOT NULL,prior_mask TEXT NOT NULL,prior_values TEXT NOT NULL,"
        +"mask_changes INTEGER NOT NULL,numeric_changes INTEGER NOT NULL,max_relative TEXT NOT NULL,first_delta TEXT NOT NULL,"
        +"witness TEXT NOT NULL,compiled_structure TEXT NOT NULL,compiled_parameters TEXT NOT NULL,"
        +"result TEXT NOT NULL,at_ms INTEGER NOT NULL,PRIMARY KEY(mechanism,variant),"
        +"CHECK(mask_changes>=0 AND numeric_changes>=0 AND mask_changes+numeric_changes<=points))",
        "CREATE INDEX r35_rule_boundary_parent ON "+TABLE+"(prior,attempt)"},
        AdditiveDomainR35.appendOnly(TABLE,"mechanism=NEW.mechanism AND variant=NEW.variant"));
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    public static void require(SQLiteDatabase db){DOMAIN.require(db);}
}
