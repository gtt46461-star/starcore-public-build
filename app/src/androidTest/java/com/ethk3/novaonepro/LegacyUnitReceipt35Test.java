package com.ethk3.novaonepro;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;

public final class LegacyUnitReceipt35Test {
    @Test public void substepOnlyMatchesThisInitializingDomainAndItsCompletedCursor() throws Exception {
        try(var db=SQLiteDatabase.create(null)){
            var contract=SchemaDomainCoordinatorR926.legacyContract();
            String unit="R31UF_RUNTIME_REALTIME_REPORT";
            String domain=SchemaDomainCoordinatorR926.TABLE_DOMAIN;
            String journal=SchemaDomainCoordinatorR926.TABLE_JOURNAL;
            SchemaDomainCoordinatorR926.markState(db,contract,"INITIALIZING",unit,"");
            assertFalse(LegacySchemaCoordinatorR926.committedUnitR35(db));
            SchemaDomainCoordinatorR926.runStepAutocommitR31(db,contract,unit,
                    x->x.execSQL("CREATE TABLE ledger_fixture(id INTEGER PRIMARY KEY)"));
            assertTrue(LegacySchemaCoordinatorR926.committedUnitR35(db));
            assertFalse(SchemaDomainCoordinatorR926.matches(db,contract));
            for(String change:new String[]{
                    domain+" SET state='READY'",domain+" SET state='FAILED'",
                    domain+" SET cursor='LEGACY_RUNTIME'",domain+" SET cursor='R31UF_RUNTIME_TEACHER_SNAPSHOT'",
                    domain+" SET contract_hash='invalid'",domain+" SET revision=revision+1",
                    journal+" SET status='FAILED'",journal+" SET status='PENDING'",
                    journal+" SET cursor='RETRY'",journal+" SET attempt=0",journal+" SET completed_at=0",
                    journal+" SET after_hash=''",journal+" SET after_hash=replace(hex(zeroblob(32)),'0','z')",
                    journal+" SET revision=revision+1",journal+" SET domain='RESEARCH'"}){
                db.beginTransaction();
                try {
                    db.execSQL("UPDATE "+change);
                    assertFalse(change,LegacySchemaCoordinatorR926.committedUnitR35(db));
                } finally {db.endTransaction();}
                assertTrue(change,LegacySchemaCoordinatorR926.committedUnitR35(db));
            }
        }
    }

    @Test public void poolOpeningIsRegisteredAndOnlyDefersASeparateMigration() {
        String op="R31_LEGACY_POOL_OPEN";
        var migration=DatabaseCoordinator.WriteClass.MIGRATION;
        assertEquals(migration,DatabaseCoordinator.OPERATION_REGISTRY_R31.get(op));
        assertTrue(DatabaseCoordinator.deferColdStartR24(migration,op,false));
        assertFalse(DatabaseCoordinator.deferColdStartR24(migration,op,true));
        assertFalse(DatabaseCoordinator.deferColdStartR24(migration,op+"_REPLAY",false));
        assertFalse(DatabaseCoordinator.deferColdStartR24(DatabaseCoordinator.WriteClass.LIVE_FREEZE,op,false));
    }
}
