package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import java.util.HashSet;
import java.util.Arrays;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;
import static org.junit.Assert.*;

/** Deliberately small, disposable catalogues. SchemaDrain uses the real cold store. */
public class AttachmentCatalogR24AndroidTest {
    private static final String[] NONE = {};
    private static final String[] ADD = {
        "CREATE TRIGGER IF NOT EXISTS cp8_attach_r24 AFTER INSERT ON draws BEGIN SELECT 1; END"
    };

    private static SQLiteDatabase catalog() {
        SQLiteDatabase db = SQLiteDatabase.create(null);
        ensureInfrastructure(db);
        Contract domain = criticalContract();
        for (String name : new HashSet<>(Arrays.asList(domain.objects))) {
            assertTrue(name.matches("[A-Za-z0-9_]+"));
            db.execSQL("CREATE TABLE IF NOT EXISTS \"" + name + "\"(v TEXT"
                    + (name.equals("draws") ? " UNIQUE" : "") + ")");
        }
        // The seal preserves duplicates after trim and the original SQLite '_' wildcard.
        db.execSQL("CREATE TABLE \" draws \"(v INTEGER)");
        db.execSQL("CREATE TABLE \"\tdraws\n\"(v REAL)");
        db.execSQL("CREATE INDEX sqliteXmask ON draws(v)");
        db.execSQL("CREATE INDEX \" +雪:| \" ON draws(v)");
        verifyAndStamp(db, domain);
        assertEquals("MATCH", matchReason(db,domain));
        return db;
    }

    private static long count(SQLiteDatabase db,String sql) {
        try (Cursor c = db.rawQuery("SELECT count(*) FROM " + sql, null)) {
            assertTrue(c.moveToFirst());
            return c.getLong(0);
        }
    }

    @Test public void newSealKeepsTheOldMultisetAndNeverHidesAnExcludedIndexRemoval() {
        try (SQLiteDatabase db = catalog()) {
            Contract c = criticalContract();
            String before = SchemaFingerprintAndroidTest.original(db,c);
            db.beginTransaction();
            try {
                migrateR3251ResearchAttachments(db, ADD, NONE, target -> target.execSQL(ADD[0]));
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            String after = SchemaFingerprintAndroidTest.original(db,c);
            assertNotEquals(before,after);
            assertEquals(after, fingerprint(db,c));
            assertEquals("MATCH",matchReason(db,c));
            assertEquals(1,count(db,TABLE_JOURNAL+" WHERE before_hash='"+before+"' AND after_hash='"+after+"'"));
            db.beginTransaction();
            try {
                IllegalStateException denied = assertThrows(IllegalStateException.class, () ->
                        migrateR3251ResearchAttachments(db, ADD, NONE, target -> {
                            target.execSQL("DROP INDEX sqliteXmask");
                            assertEquals(after,SchemaFingerprintAndroidTest.original(target,c));
                        }));
                assertEquals("R3251_RESEARCH_ATTACHMENT_CHANGED_EXISTING_CRITICAL_OBJECT",denied.getMessage());
            } finally { db.endTransaction(); }
            assertEquals(1,count(db,"sqlite_master WHERE name='sqliteXmask'"));
            assertEquals("MATCH",matchReason(db,c));
        }
    }

    @Test public void matchingDeclarationsDoNotAuthorizeChangedSqlOrAnotherDatabase() {
        String[] original=com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.criticalSourceAttachmentsR3251();
        String[] guards=com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.criticalReplacementDefinitionsR3251();
        assertTrue(original.length>0);
        String name=original[0].substring("CREATE TRIGGER IF NOT EXISTS ".length()).split("\\s+",2)[0];
        assertTrue(name.matches("cp8_[A-Za-z0-9_]+"));
        for(int database=0;database<2;database++)try(SQLiteDatabase db=catalog()){
            db.beginTransaction();
            try{
                if(database==0){
                    migrateR3251ResearchAttachments(db,original,guards,target->target.execSQL(original[0]));
                    migrateR3251ResearchAttachments(db,original.clone(),guards.clone(),target->{});
                    String[] renamed=original.clone();
                    renamed[0]="CREATE TRIGGER IF NOT EXISTS "+name+" AFTER INSERT ON draws BEGIN SELECT 4; END";
                    assertThrows(DatabaseCoordinator.SchemaPendingR31.class,()->
                            migrateR3251ResearchAttachments(db,renamed,guards,target->fail("wrong definition installed")));
                    String[] collision=original.clone();
                    collision[1]=original[0];
                    assertThrows(IllegalArgumentException.class,()->
                            migrateR3251ResearchAttachments(db,collision,guards,target->fail("duplicate name admitted")));
                    migrateR3251ResearchAttachments(db,original,guards,target->{});
                    db.execSQL("DROP TRIGGER "+name);
                }
                db.execSQL("CREATE TRIGGER "+name+" AFTER INSERT ON draws BEGIN SELECT 8; END");
                assertThrows(DatabaseCoordinator.SchemaPendingR31.class,()->
                        migrateR3251ResearchAttachments(db,original,guards,target->fail("changed SQL admitted")));
            }finally{db.endTransaction();}
        }
    }

    @Test public void changedCatalogueOrJournalInvalidatesThePendingStepBeforePublication() {
        try (SQLiteDatabase db = catalog()) {
            Contract c = criticalContract();
            // Exercise a single UTF-8 catalogue row larger than the digest buffer.
            char[] pad=new char[27000];Arrays.fill(pad,'雪');
            db.execSQL("CREATE TABLE large_entry(x TEXT DEFAULT '"+new String(pad)+"a')");
            for (int i=0;i<4;i++) {
                db.beginTransaction();
                try {
                    assertFalse(prepareExtensionInspection(db,ADD,NONE));
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
                if (i==0) db.execSQL("CREATE TABLE unrelated(v TEXT)");
                if (i==2) {
                    db.execSQL("DROP TABLE large_entry");
                    db.execSQL("CREATE TABLE large_entry(x TEXT DEFAULT '"+new String(pad)+"b')");
                }
                if (i==1) db.execSQL("INSERT INTO "+TABLE_JOURNAL
                        +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                        +" VALUES(?,?,'R24_TAMPER','STARTED',1,'','','',0,0,'')",new Object[]{c.domain,c.revision});
                db.beginTransaction();
                try {
                    assertTrue(prepareExtensionInspection(db,ADD,NONE));
                    if (i<3) {
                        boolean[] entered={false};
                        assertThrows(ChangedExtensionPreimage.class, () -> installInspectedAttachments(
                                db, ADD, target -> {entered[0]=true;target.execSQL(ADD[0]);}));
                        assertFalse("Stale inputs must be rejected before the child is invoked",entered[0]);
                    } else {
                        installInspectedAttachments(db, ADD, target -> target.execSQL(ADD[0]));
                        db.setTransactionSuccessful();
                    }
                } finally { db.endTransaction(); }
                assertEquals(i<3?0:1,count(db,"sqlite_master WHERE name='cp8_attach_r24'"));
                assertEquals(i<3?0:1,count(db,TABLE_JOURNAL+" WHERE step_id LIKE 'R3251_RESEARCH_ATTACHMENT_CUTOVER_V1:%'"));
                assertEquals("MATCH",matchReason(db,c));
            }
        }
    }
}
