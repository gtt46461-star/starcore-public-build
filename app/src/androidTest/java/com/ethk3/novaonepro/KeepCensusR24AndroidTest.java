package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class KeepCensusR24AndroidTest {
    private static boolean table(SQLiteDatabase db, String name) {
        try (Cursor c = db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", new String[]{name})) {
            return c.moveToFirst();
        }
    }

    private static void compare(SQLiteDatabase db) {
        List<String> baseline = new ArrayList<>();
        for (String name : ResearchRetentionR30.PROTECTED_TABLES) {
            if (KeepArchiveRetirementR31.eligible(name) && table(db, name) && table(db, "r30_keep_" + name))
                baseline.add(KeepArchiveRetirementR31.guardDdl(name));
        }
        assertArrayEquals(baseline.toArray(new String[0]), KeepArchiveRetirementR31.guardDefinitionsR31(db));
    }

    @Test public void aFreshCatalogMatchesEveryOriginalCheckAcrossSchemaChanges() throws Exception {
        File file = File.createTempFile("r24-archives-", ".db",
                InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir());
        try {
            List<String> names = new ArrayList<>(ResearchRetentionR30.PROTECTED_TABLES);
            names.remove(KeepMismatchReferenceR31.SOURCE);
            String first = names.get(0), last = names.get(names.size() - 1);
            try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
                compare(db);
                db.beginTransaction();
                try {
                    for (String name : ResearchRetentionR30.PROTECTED_TABLES) {
                        db.execSQL("CREATE TABLE " + name + "(k INTEGER)");
                        db.execSQL("CREATE TABLE r30_keep_" + name + "(k INTEGER)");
                    }
                    compare(db);
                    assertEquals(names.size(), KeepArchiveRetirementR31.guardDefinitionsR31(db).length);
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
                db.beginTransaction();
                try {
                    db.execSQL("DROP TABLE r30_keep_" + first);
                    db.execSQL("CREATE VIEW r30_keep_" + first + " AS SELECT k FROM " + first);
                    db.execSQL("DROP TABLE " + last);
                    db.execSQL("CREATE TABLE " + last.toUpperCase(Locale.ROOT) + "(k INTEGER)");
                    compare(db);
                    assertEquals(names.size()-2, KeepArchiveRetirementR31.guardDefinitionsR31(db).length);
                } finally { db.endTransaction(); }
                compare(db);
                assertEquals(names.size(), KeepArchiveRetirementR31.guardDefinitionsR31(db).length);
                db.execSQL("DROP TABLE r30_keep_" + last);
            }
            try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY)) {
                compare(db);
                assertEquals(names.size()-1, KeepArchiveRetirementR31.guardDefinitionsR31(db).length);
            }
        } finally { SQLiteDatabase.deleteDatabase(file); }
    }
}
