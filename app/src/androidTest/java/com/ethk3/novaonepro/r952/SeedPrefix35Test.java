package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.open;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class SeedPrefix35Test {
    private static final Context app=ApplicationProvider.getApplicationContext();
    private static MoleculeSeedPageCP12.Page page(MoleculeSeedPageCP12.Cursor from,int stop)throws Exception{
        try(InputStream in=app.getAssets().open(ASSET)){
            long left=from.offset;
            while(left>0){
                long moved=in.skip(left);assertTrue(moved>0);left-=moved;
            }
            return MoleculeSeedPageCP12.prepare(in,from,stop,Long.MAX_VALUE,System::nanoTime);
        }
    }
    private static MoleculeSeedPageCP12.Cursor read(int n)throws Exception{
        MoleculeSeedPageCP12.Cursor at=MoleculeSeedPageCP12.Cursor.zero();
        while(at.row<n)at=page(at,n).after;
        return at;
    }
    static void legacy(SQLiteDatabase db,int rows)throws Exception{
        db.beginTransaction();
        try{
            RuleStreamR24AndroidTest.setupDatabase(db);
            RuleStreamR24AndroidTest.sourceFile(app,db,rows);
            RuleStreamR24AndroidTest.atoms(app,db);
            legacyCheckpoint(db,rows);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void legacyCheckpoint(SQLiteDatabase db,int rows)throws Exception{
            db.execSQL("ALTER TABLE "+SOURCE+" ADD COLUMN output_type TEXT");
            db.execSQL("ALTER TABLE "+SOURCE+" ADD COLUMN alias_of TEXT");
            db.execSQL("ALTER TABLE "+SOURCE+" ADD COLUMN imported_at INTEGER DEFAULT 1");
            db.execSQL("UPDATE "+SOURCE+" SET output_type=CASE WHEN graph_json LIKE '%\"type\":\"BOOL\"}]%' THEN 'BOOL' ELSE 'SCALAR' END");
            ModernSeedFactoryCP12.schema(db);checkpointSchemaCP12(db);
            MoleculeSeedPageCP12.Cursor end=read(TOTAL),part=read(rows);
            assertTrue(end.fullyVerified());
            db.execSQL("INSERT INTO "+IMPORT+" VALUES(?,?,4200,?,?,1,100)",new Object[]{ASSET_SHA,ASSET,rows,
                    rows==TOTAL?"COMPLETE":"IMPORTING"});
            db.execSQL("INSERT INTO "+CHECKPOINT+" VALUES(?,?,4200,3265020,?,?,3265020,?,?,?,?,?,?,1,?,100)",
                    new Object[]{ASSET_SHA,ASSET,rows,TOTAL,end.prefix,end.shaState(),rows,part.offset,part.prefix,part.shaState(),
                            rows==TOTAL?"COMPLETE":"MATERIALIZING"});
    }
    @Test public void validatedCountCannotAttestAnUpgradedPrefix()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            legacy(db,40);
            db.execSQL("UPDATE "+SOURCE+" SET source_seed_id='MOL-00000000000000000000' WHERE rowid=1");
            assertEquals(40,number(db,"SELECT count(*) FROM "+SOURCE+" WHERE state='VALIDATED'"));
        }
        try(SQLiteDatabase db=open(f)){
            assertEquals(0,verifiedMaterializedCountR343(db));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void graphAndSourceMustAgreeEvenWhenTheirShapesAreValid()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            legacy(db,10);
            String raw=page(MoleculeSeedPageCP12.Cursor.zero(),1).rawRows.get(0);
            String wrong=raw.replaceFirst("MOL-[0-9a-f]{20}","MOL-00000000000000000000");
            new SeedRow(raw,0,db);
            assertThrows(IllegalArgumentException.class,()->new SeedRow(wrong,0,db));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    static MoleculeSeedPageCP12.Page typed(MoleculeSeedPageCP12.Cursor at,int end)throws Exception{
        try(InputStream in=app.getAssets().open(ASSET)){
            for(long left=at.offset;left>0;){long skip=in.skip(left);assertTrue(skip>0);left-=skip;}
            return MoleculeSeedPageCP12.authenticated(in,at,end,Long.MAX_VALUE,System::nanoTime);
        }
    }
    static SeedBindingR35.Page bind(SQLiteDatabase db,MoleculeSeedPageCP12.Page page,long gen){
        List<SeedRow> rows=new ArrayList<>();
        for(String line:page.rawRows)rows.add(new SeedRow(line,page.before.row+rows.size(),db));
        return new SeedBindingR35.Page(page,rows,gen);
    }
    static void tx(SQLiteDatabase db,Runnable apply){
        db.beginTransaction();
        try{apply.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void restore(SQLiteDatabase db,int n)throws Exception{
        Checkpoint cp=readCheckpoint(db);
        while(SeedBindingR35.tail(db).row<n){
            SeedBindingR35.Page p=bind(db,typed(SeedBindingR35.tail(db),n),cp.generation);
            tx(db,()->p.restore(db,cp));
        }
    }
    @Test public void rederiveAllBoundariesRejectSwapsAndTruncation()throws Exception{
        java.security.MessageDigest sha=java.security.MessageDigest.getInstance("SHA-256");
        MoleculeSeedPageCP12.Cursor at=MoleculeSeedPageCP12.Cursor.zero();
        while(at.row<TOTAL){
            MoleculeSeedPageCP12.Page p=typed(at,TOTAL);
            for(String line:p.rawRows)sha.update((line+"\n").getBytes("UTF-8"));
            if(p.after.row%25==0){
                byte[] real=((java.security.MessageDigest)sha.clone()).digest();
                assertEquals(SeedBlocksR35.at(p.after.row),String.format(Locale.ROOT,"%064x",new java.math.BigInteger(1,real)));
            }
            at=p.after;
        }
        assertTrue(at.fullyVerified());
        MoleculeSeedPageCP12.Cursor zero=MoleculeSeedPageCP12.Cursor.zero();
        List<String> rows=new ArrayList<>(page(zero,25).rawRows);
        Collections.swap(rows,22,23);
        byte[] swapped=(String.join("\n",rows)+"\n").getBytes("UTF-8");
        assertThrows(IllegalStateException.class,()->MoleculeSeedPageCP12.authenticated(
                new ByteArrayInputStream(swapped),zero,1,Long.MAX_VALUE,System::nanoTime));
        assertThrows(EOFException.class,()->MoleculeSeedPageCP12.authenticated(
                new ByteArrayInputStream(swapped,0,swapped.length-1),zero,1,Long.MAX_VALUE,System::nanoTime));
        assertNull(MoleculeSeedPageCP12.authenticated(new ByteArrayInputStream(swapped),zero,1,5L,()->5L));
    }
    @Test public void interruptedLegacyRestoreResumesExactlyAndFeedsOriginalCompiler()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            legacy(db,40);
            com.ethk3.novaonepro.SeedLedgerR35.ensure(db);
            restore(db,13);
            Checkpoint cp=readCheckpoint(db);
            SeedBindingR35.Page next=bind(db,typed(SeedBindingR35.tail(db),40),cp.generation);
            db.beginTransaction();
            try{next.restore(db,cp);}finally{db.endTransaction();}
            assertEquals(13,SeedBindingR35.tail(db).row);
            assertEquals(0,verifiedMaterializedCountR343(db));
            assertThrows(IllegalStateException.class,()->tx(db,()->appendPage(db,40,Long.MAX_VALUE)));
        }
        try(SQLiteDatabase db=open(f)){
            com.ethk3.novaonepro.SeedLedgerR35.ensure(db);
            assertTrue(equalCursor(read(13),SeedBindingR35.tail(db)));
            restore(db,40);
            assertEquals(40,verifiedMaterializedCountR343(db));
            tx(db,()->assertEquals(40,appendPage(db,40,Long.MAX_VALUE)));
            assertEquals(40,number(db,"SELECT count(*) FROM "+INDEX+" i JOIN r35_seed_link l"
                    +" ON i.entry=l.seq AND i.seed_hash=l.seed_hash AND i.position=l.position"));
            assertEquals(0,number(db,"SELECT count(*) FROM r35_seed_proposal"));
            for(int p=1;p<=10;p++){
                SeedRow a=RuleDirectorR24.source(db,p,p),b=RuleDirectorR24.source(db,10+p,p);
                assertEquals(StrictCanonicalJson.readObject(page(MoleculeSeedPageCP12.Cursor.zero(),10)
                        .rawRows.get(p-1)).get("graphHash"),a.hash);
                CandidateAstR952 child=RuleDirectorR24.lower(db,new RuleProgramR24(RECIPES[0]),a,b);
                CandidateCompilerR952.Program compiled=CandidateCompilerR952.compile(child,child.graphSpec.manifest,
                        ModernFamilyFactoryCP12.registered(db,child));
                assertFalse(compiled.specs.isEmpty());
            }
            db.execSQL("UPDATE "+SOURCE+" SET source_seed_id='MOL-11111111111111111111' WHERE rowid=1");
            assertEquals(0,verifiedMaterializedCountR343(db));
            assertThrows(IllegalArgumentException.class,()->RuleDirectorR24.source(db,1,1));
            assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM r35_seed_link WHERE seq=40"));
            assertThrows(RuntimeException.class,()->db.execSQL("INSERT OR REPLACE INTO r35_seed_link SELECT * FROM r35_seed_link WHERE seq=2"));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void wrongRowsCannotAdvanceEvenWithinOneAuthenticatedPage()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            legacy(db,25);com.ethk3.novaonepro.SeedLedgerR35.ensure(db);
            Checkpoint cp=readCheckpoint(db);
            MoleculeSeedPageCP12.Page p=typed(SeedBindingR35.tail(db),25);
            SeedBindingR35.Page proof=bind(db,p,cp.generation);
            List<SeedRow> swapped=new ArrayList<>(proof.checked);
            Collections.swap(swapped,1,2);
            assertThrows(IllegalArgumentException.class,()->new SeedBindingR35.Page(p,swapped,cp.generation));
            assertThrows(IllegalArgumentException.class,()->new SeedBindingR35.Page(
                    page(p.before,25),proof.checked,cp.generation));
            db.execSQL("UPDATE "+SOURCE+" SET position=position%10+1 WHERE rowid=15");
            assertThrows(IllegalArgumentException.class,()->tx(db,()->proof.restore(db,cp)));
            assertEquals(0,SeedBindingR35.tail(db).row);
            assertEquals(0,verifiedMaterializedCountR343(db));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
