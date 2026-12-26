package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.open;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.SeedPrefix35Test.*;
import static org.junit.Assert.*;

/** Full, unmodified APK assets. Only the checkpoint population is synthetic. */
@RunWith(AndroidJUnit4.class)
public final class CatalogScale35Test {
    private static final Context app=ApplicationProvider.getApplicationContext();

    static void allAtoms(SQLiteDatabase db)throws Exception{
        db.execSQL("CREATE TABLE IF NOT EXISTS research_row_revision_v2(generation INTEGER PRIMARY KEY AUTOINCREMENT,"
                +"source_table TEXT NOT NULL, source_rowid INTEGER NOT NULL, UNIQUE(source_table,source_rowid))");
        tx(db,()->AtomCatalogImportCP12.schemaCP12(db));
        while(!AtomCatalogImportCP12.completeCP12(db)){
            AtomCatalogImportCP12.ImportCursor at=AtomCatalogImportCP12.readCursorCP12(db);
            try(InputStream in=app.getAssets().open(AtomCatalogPinnedCP12.ASSET)){
                for(long left=at.offset;left>0;){long skip=in.skip(left);assertTrue(skip>0);left-=skip;}
                AtomCatalogImportCP12.Page p=AtomCatalogImportCP12.preparePageCP12(in,at,Long.MAX_VALUE);
                tx(db,()->assertEquals(p.after.row,AtomCatalogImportCP12.applyPageCP12(db,p,100)));
            }
        }
        assertEquals(25350,number(db,"SELECT count(*) FROM research_atom_spec_v2"));
        assertEquals(130,number(db,"SELECT count(*) FROM research_atom_spec_v2 WHERE state='REQUIRES_BINDING'"));
        assertEquals(AtomCatalogPinnedCP12.SHA256,AtomCatalogImportCP12.readCursorCP12(db).prefixHash);
    }
    private static void materialize(SQLiteDatabase db,int end)throws Exception{
        while(SeedBindingR35.tail(db).row<end){
            Checkpoint cp=readCheckpoint(db);
            SeedBindingR35.Page p=bind(db,typed(cp.material,end),cp.generation+1);
            if(cp.material.row==1303){
                db.beginTransaction();
                try{materialCommit(db,cp,p);}finally{db.endTransaction();}
                assertEquals(1303,SeedBindingR35.tail(db).row);
                assertEquals(1303,number(db,"SELECT count(*) FROM "+SOURCE));
            }
            tx(db,()->materialCommit(db,cp,p));
            if(cp.material.row==1303)
                tx(db,()->assertTrue(materialCommit(db,cp,p).startsWith("SEEDS_MATERIAL_REPLAY")));
        }
    }
    @Test public void restore1303ThenFinish4200WithOriginalImporterAndCompiler()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            legacy(db,1303);
            db.execSQL("ALTER TABLE research_atom_spec_v2 RENAME TO legacy_atom_fixture");
            db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,family TEXT NOT NULL,"
                    +"spec_version TEXT NOT NULL,params_json TEXT NOT NULL,position INTEGER NOT NULL,"
                    +"output_type TEXT NOT NULL,min_history INTEGER NOT NULL,spec_hash TEXT NOT NULL UNIQUE,"
                    +"missing_policy TEXT NOT NULL,state TEXT NOT NULL)");
            com.ethk3.novaonepro.SeedLedgerR35.ensure(db);
            allAtoms(db);
            assertEquals(0,number(db,"SELECT count(*) FROM legacy_atom_fixture o LEFT JOIN research_atom_spec_v2 a"
                    +" ON a.atom_id=o.atom_id AND a.spec_hash=o.spec_hash WHERE a.atom_id IS NULL"));
            assertEquals(0,verifiedMaterializedCountR343(db));
            restore(db,1303);
            assertEquals(1303,verifiedMaterializedCountR343(db));
            tx(db,()->assertEquals(128,appendPage(db,1303,Long.MAX_VALUE)));
            materialize(db,1999);
        }
        try(SQLiteDatabase db=open(f)){
            com.ethk3.novaonepro.SeedLedgerR35.ensure(db);
            assertEquals(1999,verifiedMaterializedCountR343(db));
            materialize(db,TOTAL);
            assertTrue(completeCP12(db));
            assertEquals(TOTAL,verifiedMaterializedCountR343(db));
            for(int i=1;i<33;i++)tx(db,()->assertTrue(appendPage(db,TOTAL,Long.MAX_VALUE)>0));
            tx(db,()->assertEquals(0,appendPage(db,TOTAL,Long.MAX_VALUE)));
            assertEquals(TOTAL,number(db,"SELECT count(*) FROM "+INDEX+" i JOIN r35_seed_link l"
                    +" ON i.entry=l.seq AND i.seed_hash=l.seed_hash AND i.position=l.position"));
            assertEquals(10,number(db,"SELECT count(*) FROM (SELECT position FROM "+INDEX
                    +" GROUP BY position HAVING count(*)=420 AND max(ordinal)=420)"));
            for(int i=0;i<RuleGrammarR24.DESIGNS.length;i++){
                RuleSearchR24.Proposal p=RuleSearchR24.prepare(db,100);
                tx(db,()->assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,p,100)));
            }
            assertEquals(20,number(db,"SELECT count(*) FROM r24_rule_compile"));
            assertEquals(0,number(db,"SELECT count(*) FROM r35_seed_proposal"));
            System.out.println("SYNTHETIC_UPGRADE atomSpecs=25350 requiresBinding=130 recovered=1303 materialized=4200"
                    +" orderedIndex=4200 compiledOperators=20 proposals=0 noTrainingOrAuthority=true");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
