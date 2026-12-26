package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.LanePacing35Test.*;

/** The original pinned catalogs, real page decoder, Android owner's SQL and
 * exact committed offset. This host run grants no prediction authority. */
public final class LaneCatalog35Test {
    static AtomCatalogImportCP12.Page page(SQLiteDatabase db,long stalls)throws Exception{
        var cursor=AtomCatalogImportCP12.readCursorCP12(db);
        var budget=ResearchWorkBudgetR927.enterLane(850L,stalls);
        try(FileInputStream in=new FileInputStream("app/src/main/assets/"+AtomCatalogPinnedCP12.ASSET)){
            in.getChannel().position(cursor.offset);
            return AtomCatalogImportCP12.preparePageCP12(in,cursor,System.nanoTime()+10_000_000_000L);
        }finally{ResearchWorkBudgetR927.leave(budget);}
    }
    @Test public void originalAssetReachesTheSameDigestAfterWriteRetryAndReopen()throws Exception{
        File f=File.createTempFile("atom-r35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                initial(db);
                tx(db,()->{
                    db.execSQL("CREATE TABLE research_row_revision_v2(generation INTEGER PRIMARY KEY AUTOINCREMENT,source_table TEXT NOT NULL,source_rowid INTEGER NOT NULL,UNIQUE(source_table,source_rowid))");
                    AtomCatalogImportCP12.schemaCP12(db);
                    db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,family TEXT NOT NULL,spec_version TEXT NOT NULL,"
                            +"params_json TEXT NOT NULL,position INTEGER NOT NULL,output_type TEXT NOT NULL,min_history INTEGER NOT NULL,"
                            +"spec_hash TEXT NOT NULL UNIQUE,missing_policy TEXT NOT NULL,state TEXT NOT NULL)");
                });
                for(int i=0;i<8;i++)tx(db,()->{
                    var lease=take(db,13);
                    assertTrue(ResearchTaskQueueR967.yield(db,lease,lease.cursor,"RESOURCE_QUEUE",0));
                });
                var task=new ResearchTaskQueueR967.Lease[1];
                tx(db,()->task[0]=take(db,13));
                var lease=task[0];
                assertEquals(8,lease.stallsR35());
                var small=page(db,lease.stallsR35());
                assertEquals(1,small.after.row);
                db.beginTransaction();
                try{AtomCatalogImportCP12.applyPageCP12(db,small,1);}finally{db.endTransaction();}
                assertEquals(0,AtomCatalogImportCP12.readCursorCP12(db).row);
                tx(db,()->assertEquals(1,AtomCatalogImportCP12.applyPageCP12(db,small,2)));
                tx(db,()->assertTrue(ResearchTaskQueueR967.yield(db,lease,lease.cursor,"YIELD_AFTER_IMPORT",0)));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertEquals(1,AtomCatalogImportCP12.readCursorCP12(db).row);
                tx(db,()->{
                    var lease=take(db,13);assertEquals(0,lease.stallsR35());
                    assertTrue(ResearchTaskQueueR967.yield(db,lease,lease.cursor,"NEXT_SLOT",0));
                });
                int calls=0;
                while(!AtomCatalogImportCP12.completeCP12(db)){
                    var next=page(db,calls%10);
                    tx(db,()->AtomCatalogImportCP12.applyPageCP12(db,next,100+next.after.row));
                    assertTrue(++calls<3000);
                }
                var done=AtomCatalogImportCP12.readCursorCP12(db);
                assertEquals(AtomCatalogPinnedCP12.SHA256,done.prefixHash);
                assertEquals("25350",text(db,"SELECT count(distinct spec_hash) FROM research_atom_spec_v2"));
                System.out.println("PINNED lane:13 short-then-full atoms="+done.row+" prefix="+done.prefixHash+" turns="+calls);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void molecularOffsetsStayPinnedAcrossChangingPageSize()throws Exception{
        var c=MoleculeSeedPageCP12.Cursor.zero();
        int turn=0;
        while(!c.fullyVerified()){
            var scope=ResearchWorkBudgetR927.enterLane(700,turn%10);
            try(var in=new FileInputStream("app/src/main/assets/"+ModernSeedFactoryCP12.ASSET)){
                in.getChannel().position(c.offset);
                var next=MoleculeSeedPageCP12.prepare(in,c,4200,Long.MAX_VALUE,System::nanoTime);
                assertTrue(next.rawRows.size()<=LanePacingR35.page(turn%10,25));
                c=next.after;
            }finally{ResearchWorkBudgetR927.leave(scope);}
            assertTrue(++turn<2000);
        }
        assertEquals(ModernSeedFactoryCP12.ASSET_SHA,c.prefix);
        System.out.println("PINNED lane:13 molecule rows="+c.row+" digest="+c.prefix+" turns="+turn);
    }
}
