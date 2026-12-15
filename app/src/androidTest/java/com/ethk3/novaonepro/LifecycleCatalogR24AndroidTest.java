package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class LifecycleCatalogR24AndroidTest {
    private static File probe() throws Exception {
        return File.createTempFile("r24-catalog-", ".db",
                InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir());
    }

    private static List<LifecycleSchemaR31.Definition> large(boolean tables) {
        String[] ddl = new String[271];
        for (int i = 0; i < ddl.length; ++i) {
            ddl[i] = i == 0 || tables
                    ? "CREATE TABLE IF NOT EXISTS r31_gc_probe_" + i + "(x TEXT PRIMARY KEY, y INTEGER)"
                    : "CREATE INDEX IF NOT EXISTS idx_r31_gc_probe_" + i + " ON r31_gc_probe_0(x)";
        }
        return LifecycleSchemaR31.orderedCatalogR24(Arrays.copyOfRange(ddl, 0, 64),
                Arrays.copyOfRange(ddl, 64, 203), Arrays.copyOfRange(ddl, 203, ddl.length));
    }

    private static void seed(File file, List<LifecycleSchemaR31.Definition> declared) {
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
            db.beginTransaction();
            try {
                for (LifecycleSchemaR31.Definition d : declared) db.execSQL(d.sql);
                assertNull(LifecycleSchemaR31.firstMissingR24(db, declared));
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    @Test public void conflictOnTheLastPagePrecedesRepairOfAnEarlyGap() throws Exception {
        File file = probe();
        try {
            var all = large(false);
            seed(file, all);
            try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
                db.beginTransaction();
                try {
                    db.execSQL("DROP INDEX idx_r31_gc_probe_1");
                    assertSame(all.get(1), LifecycleSchemaR31.firstMissingR24(db, all));
                    db.execSQL("DROP INDEX idx_r31_gc_probe_270");
                    db.execSQL("CREATE INDEX idx_r31_gc_probe_270 ON r31_gc_probe_0(y)");
                    var conflict = assertThrows(LifecycleSchemaR31.MigrationConflict.class,
                            () -> LifecycleSchemaR31.firstMissingR24(db, all));
                    assertTrue(conflict.getMessage().endsWith("UNKNOWN_DEFINITION:idx_r31_gc_probe_270"));
                    assertFalse(all.get(1).present(db));
                } finally {
                    db.endTransaction();
                }
                assertNull(LifecycleSchemaR31.firstMissingR24(db, all));
                db.execSQL("DROP INDEX idx_r31_gc_probe_256");
            }
            try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
                assertSame(all.get(256), LifecycleSchemaR31.firstMissingR24(db, all));
                db.execSQL(all.get(256).sql);
                assertNull(LifecycleSchemaR31.firstMissingR24(db, all));
            }
        } finally {
            SQLiteDatabase.deleteDatabase(file);
        }
    }

    @Test public void foreignAttachmentOnFinalTableCannotHideBehindAnEarlierGap() throws Exception {
        File file = probe();
        try {
            var all = large(true);
            seed(file, all);
            try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
                db.execSQL("DROP TABLE r31_gc_probe_3");
                db.execSQL("CREATE TRIGGER probe_foreign AFTER INSERT ON r31_gc_probe_270 BEGIN SELECT 1; END");
                var conflict = assertThrows(LifecycleSchemaR31.MigrationConflict.class,
                        () -> LifecycleSchemaR31.firstMissingR24(db, all));
                assertTrue(conflict.getMessage().endsWith("UNKNOWN_ATTACHMENT:r31_gc_probe_270:probe_foreign"));
                db.execSQL("DROP TRIGGER probe_foreign");
                assertSame(all.get(3), LifecycleSchemaR31.firstMissingR24(db, all));
                db.execSQL(all.get(3).sql);
                assertNull(LifecycleSchemaR31.firstMissingR24(db, all));
            }
        } finally {
            SQLiteDatabase.deleteDatabase(file);
        }
    }

    @Test public void onlyExactCompletedReceiptsCountAfterReopenAndRollback() throws Exception {
        File file = probe();
        String journal = SchemaDomainCoordinatorR926.TABLE_JOURNAL;
        try {
            var all = large(false);
            var contract = new SchemaDomainCoordinatorR926.Contract(
                    LifecycleSchemaR31.DOMAIN, 1, new String[]{"r31_gc_probe_0"});
            var last = all.get(270);
            seed(file, all);
            try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
                SchemaDomainCoordinatorR926.ensureInfrastructure(db);
                db.beginTransaction();
                try {
                    String insert = "INSERT INTO " + journal + "(domain,revision,step_id,status) VALUES(?,?,?,?)";
                    for (var d : all) db.execSQL(insert, new Object[]{contract.domain, 1, d.unit, "COMPLETED"});
                    db.execSQL(insert, new Object[]{contract.domain, 2, last.unit, "COMPLETED"});
                    db.execSQL(insert, new Object[]{"FOREIGN", 1, last.unit, "COMPLETED"});
                    db.execSQL(insert, new Object[]{contract.domain, 1, last.unit + "_OTHER", "COMPLETED"});
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            }
            try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
                assertNull(LifecycleSchemaR31.firstUnreceiptedR24(db, all, contract));
                db.beginTransaction();
                try {
                    String target = " WHERE domain=? AND revision=1 AND step_id=?";
                    Object[] args = {contract.domain, last.unit};
                    db.execSQL("UPDATE " + journal + " SET status='RUNNING'" + target, args);
                    assertSame(last, LifecycleSchemaR31.firstUnreceiptedR24(db, all, contract));
                    db.execSQL("DELETE FROM " + journal + target, args);
                    assertSame(last, LifecycleSchemaR31.firstUnreceiptedR24(db, all, contract));
                    assertNull(LifecycleSchemaR31.firstMissingR24(db, all));
                } finally {
                    db.endTransaction();
                }
                assertNull(LifecycleSchemaR31.firstUnreceiptedR24(db, all, contract));
            }
        } finally {
            SQLiteDatabase.deleteDatabase(file);
        }
    }
}
