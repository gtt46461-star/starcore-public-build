package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DrawDependencyInputCP12;
import java.util.*;

/** A normal new period extends the active fold. A correction to a paid
 * original, old-key replacement, changed trigger set or lost receipt forces
 * fresh reconstruction. Hot-to-CP12 moves keep the exact original. */
final class PairedFenceR24 {
    static final String EPOCH="r29_pair_revision_r24",TIP="r29_pair_tip_r24",
            PAGE="r29_pair_page_r24",DEBT="r29_pair_debt_r24";
    private static final String INC=" BEGIN UPDATE "+EPOCH+" SET revision=revision+1 WHERE id=1; END";
    private static final String INPUT=DrawDependencyInputCP12.TABLE;
    private static final String PAID="EXISTS(SELECT 1 FROM r29_qual_receipt r WHERE r.experiment_id=X.policy_hash"+
            " AND r.target_ordinal=X.target_ordinal)";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+EPOCH+"(id INTEGER PRIMARY KEY CHECK(id=1),revision INTEGER NOT NULL)");
        db.execSQL("INSERT OR IGNORE INTO "+EPOCH+" VALUES(1,0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TIP+"(id TEXT PRIMARY KEY,scope TEXT NOT NULL,epoch TEXT NOT NULL,"+
                "through_ordinal INTEGER NOT NULL,fold_json TEXT NOT NULL,summary_hash TEXT NOT NULL,proof TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PAGE+"(id TEXT PRIMARY KEY,experiment TEXT NOT NULL,scope TEXT NOT NULL,"+
                "epoch TEXT NOT NULL,first_ordinal INTEGER NOT NULL,through_ordinal INTEGER NOT NULL,previous_proof TEXT NOT NULL,"+
                "originals_hash TEXT NOT NULL,summary_hash TEXT NOT NULL,source_revision INTEGER NOT NULL,"+
                "recorded_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_pair_review_r24 ON "+PAGE+"(experiment,through_ordinal)");
        ResearchDutyR24.protect(db,PAGE);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+DEBT+"(id TEXT PRIMARY KEY,through_ordinal INTEGER NOT NULL,"+
                "reason TEXT NOT NULL,detail_json TEXT NOT NULL,observed_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_pair_draw_r24 ON r29_freeze_verdict_r24(target_issue,reason)");
        db.execSQL(LiveShadowsR27.PIT_DDL_R30);
        for(String op:new String[]{"INSERT","UPDATE","DELETE"}){
            String tag=op.toLowerCase(Locale.ROOT);
            boolean insert=op.equals("INSERT");
            String ref=insert?"NEW":"OLD";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_freeze_"+tag+" BEFORE "+op+
                    " ON r27_live_frozen WHEN "+PAID.replace("X.",ref+".")+INC);
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_receipt_"+tag+" BEFORE "+op+
                    " ON r29_qual_receipt"+(insert?" WHEN EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash=NEW.experiment_id"+
                      " AND e.last_ordinal>=NEW.target_ordinal)":"")+INC);
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_pit_"+tag+" AFTER "+op+
                    " ON r30_pit_violation WHEN "+ref+".source='LIVE' AND "+PAID.replace("X.",ref+".")+INC);
        }
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_pit_new_update AFTER UPDATE ON r30_pit_violation"+
                " WHEN NEW.source='LIVE' AND "+PAID.replace("X.","NEW.")+INC);
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_freeze_new_update BEFORE UPDATE ON r27_live_frozen"+
                " WHEN (NEW.policy_hash IS NOT OLD.policy_hash OR NEW.target_ordinal IS NOT OLD.target_ordinal) AND "+
                PAID.replace("X.","NEW.")+INC);
        if(!SchemaR27.tableExists(db,INPUT))return;
        String used="EXISTS(SELECT 1 FROM r29_freeze_verdict_r24 v WHERE v.target_issue=X.issue AND v.reason='VALID')";
        String old=used.replace("X.","OLD."),latest=used.replace("X.","NEW.");
        String moved="EXISTS(SELECT 1 FROM "+INPUT+" pin WHERE pin.issue=OLD.issue";
        StringJoiner changed=new StringJoiner(" OR ");
        for(String k:("_id,issue,open_time,fetch_time,source_line,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty,"+
                "dirty_reason,first_seen_at,draw_hash_version,draw_hash_v2").split(",")){
            moved+=" AND pin."+k+" IS OLD."+k;
            changed.add("NEW."+k+" IS NOT OLD."+k);
        }
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_draw_update AFTER UPDATE ON draws WHEN ("+changed+") AND ("+old+" OR "+latest+")"+INC);
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_draw_insert BEFORE INSERT ON draws WHEN "+latest+INC);
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_draw_delete BEFORE DELETE ON draws WHEN "+old+" AND NOT "+moved+")"+INC);
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_pin_update BEFORE UPDATE ON "+INPUT+" WHEN "+old+INC);
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_pin_delete BEFORE DELETE ON "+INPUT+" WHEN "+old+INC);
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_pair_pin_replace BEFORE INSERT ON "+INPUT+" WHEN "+latest+
                " AND EXISTS(SELECT 1 FROM "+INPUT+" x WHERE x.issue=NEW.issue)"+INC);
    }
    static String epoch(SQLiteDatabase db){
        long generation;
        try(Cursor c=db.rawQuery("SELECT revision FROM "+EPOCH+" WHERE id=1",null)){
            if(!c.moveToFirst())throw new IllegalStateException("R24_PAIR_EPOCH_MISSING");
            generation=c.getLong(0);
        }
        return FreezeReturnR24.hash("R24_PAIRED_FOLD_2",QualityFoldR24.VERSION,generation,SchemaR27.liveSourceSchemaVersion(db),
                FrozenConfirmationR30.currentSemantics());
    }
    private PairedFenceR24(){}
}
