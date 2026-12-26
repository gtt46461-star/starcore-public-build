package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;

/** Independent of the immutable CP12 and R952 DDL. A link is one fully
 * decoded, ordered, typed source line. A use is a separate compiled proposal. */
public final class SeedLedgerR35 {
    private SeedLedgerR35(){}
    public static final String LINK="r35_seed_link", USE="r35_seed_proposal";
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("SEED_LINK",
            new String[]{
                "CREATE TABLE "+LINK+"(seq INTEGER PRIMARY KEY CHECK(seq BETWEEN 1 AND 4200),"
                    +"asset TEXT NOT NULL,revision TEXT NOT NULL,source_id TEXT NOT NULL,source_hash TEXT NOT NULL,"
                    +"position INTEGER NOT NULL CHECK(position BETWEEN 1 AND 10),seed_hash TEXT UNIQUE NOT NULL,"
                    +"output_type TEXT NOT NULL,ast_hash TEXT NOT NULL,atoms TEXT NOT NULL,previous TEXT NOT NULL,"
                    +"prefix TEXT NOT NULL UNIQUE,offset_bytes INTEGER NOT NULL,sha_state BLOB NOT NULL,"
                    +"generation INTEGER NOT NULL,CHECK(length(sha_state)=111 AND length(prefix)=64 AND length(previous)=64))",
                "CREATE INDEX r35_seed_axis ON "+LINK+"(position,seq)",
                "CREATE TRIGGER r35_seed_adjacent BEFORE INSERT ON "+LINK+" WHEN NEW.seq<>1+"
                    +"coalesce((SELECT max(seq) FROM "+LINK+"),0) OR (NEW.seq>1 AND NOT EXISTS(SELECT 1 FROM "
                    +LINK+" WHERE seq=NEW.seq-1 AND prefix=NEW.previous AND asset=NEW.asset AND revision=NEW.revision"
                    +" AND offset_bytes<NEW.offset_bytes AND generation<=NEW.generation))"
                    +" BEGIN SELECT RAISE(ABORT,'R35_SEED_HOLE'); END",
                "CREATE TABLE "+USE+"(action_id TEXT NOT NULL,slot INTEGER NOT NULL,seq INTEGER NOT NULL REFERENCES "
                    +LINK+"(seq),through_seq INTEGER NOT NULL REFERENCES "+LINK+"(seq),last_prefix TEXT NOT NULL,"
                    +"recipe TEXT NOT NULL,input_ast TEXT NOT NULL,output_ast TEXT NOT NULL,issue TEXT NOT NULL,"
                    +"created_at INTEGER NOT NULL,PRIMARY KEY(action_id,slot),CHECK(seq<=through_seq AND slot BETWEEN 0 AND 1))",
                "CREATE INDEX r35_used_seed ON "+USE+"(seq,created_at)"},
            AdditiveDomainR35.appendOnly(LINK,"seq=NEW.seq OR seed_hash=NEW.seed_hash OR prefix=NEW.prefix"),
            AdditiveDomainR35.appendOnly(USE,"action_id=NEW.action_id AND slot=NEW.slot"));
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    public static void require(SQLiteDatabase db){DOMAIN.require(db);}
}
