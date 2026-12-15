package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Arrays;
import org.junit.Test;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;
import static org.junit.Assert.*;

/** Disposable catalogues. End-to-end approval and revocation use the actual
 * tables in PairedAuthorityR24AndroidTest, including the final writer check. */
public class MainlineCatalogR24AndroidTest {
    private final Contract choice=r31MainlineChoiceContract();
    private final Contract receipt=r31QualificationReceiptContract();
    private SQLiteDatabase create(){
        SQLiteDatabase db=SQLiteDatabase.create(null);
        ensureInfrastructure(db);
        for(String name:choice.objects){
            assertTrue(name.matches("[A-Za-z0-9_]+"));
            db.execSQL("CREATE TABLE "+name+"(id INTEGER UNIQUE)");
        }
        db.execSQL("CREATE TABLE unrelated(v TEXT)");
        db.execSQL("CREATE TABLE \" r31_mainline_choice \"(id INT)");
        db.execSQL("CREATE INDEX \"汉|表\" ON r31_mainline_choice(id)");
        db.execSQL("CREATE INDEX sqliteXmask ON r31_mainline_choice(id)");
        // The same row must be authenticated by the receipt's own name and
        // as an attachment to the choice root. A set union would lose this.
        for(String guard:receipt.objects)trigger(db,guard,"r31_mainline_choice",1);
        verifyAndStamp(db,choice);
        verifyAndStamp(db,receipt);
        return db;
    }
    private static void trigger(SQLiteDatabase db,String guard,String table,int value){
        assertTrue(guard.matches("[A-Za-z0-9_]+"));
        db.execSQL("CREATE TRIGGER "+guard+" BEFORE DELETE ON "+table+" BEGIN SELECT "+value+"; END");
    }
    private boolean original(SQLiteDatabase db){return matches(db,choice)&&matches(db,receipt);}
    private void agree(SQLiteDatabase db,boolean expected){
        assertEquals("separate",expected,original(db));
        assertEquals("combined",expected,mainlineContractsReadyR24(db));
    }

    @Test public void everyStampAndAttachmentIsFreshIncludingOverlappingRootsAndRollback(){
        assertFalse(mainlineContractsReadyR24(null));
        try(SQLiteDatabase db=create()){
            agree(db,true);
            for(Contract c:new Contract[]{choice,receipt}){
                for(String edit:new String[]{"revision=revision+1","contract_hash='moved'",
                        "state='PENDING'","fingerprint='invalid'","domain='moved'"}){
                    db.beginTransaction();
                    try{
                        agree(db,true);
                        db.execSQL("UPDATE "+TABLE_DOMAIN+" SET "+edit+" WHERE domain=?",new Object[]{c.domain});
                        agree(db,false);
                    }finally{db.endTransaction();}
                    agree(db,true);
                }
            }
            db.execSQL("CREATE INDEX a_unrelated ON unrelated(v)");
            db.execSQL("DROP INDEX sqliteXmask");
            agree(db,true);
            db.execSQL("DROP TABLE \" r31_mainline_choice \"");
            agree(db,false);
            verifyAndStamp(db,choice);
            agree(db,true);
            db.execSQL("CREATE INDEX \"附加\" ON r31_mainline_choice(id)");
            agree(db,false);
            db.execSQL("DROP INDEX \"附加\"");
            agree(db,true);
            db.execSQL("DROP TRIGGER "+receipt.objects[0]);
            trigger(db,receipt.objects[0],"r31_mainline_choice",2);
            assertFalse(matches(db,choice));assertFalse(matches(db,receipt));
            agree(db,false);
            verifyAndStamp(db,choice);
            assertTrue(matches(db,choice));
            agree(db,false);
            verifyAndStamp(db,receipt);
            agree(db,true);
            db.execSQL("DROP TABLE "+TABLE_DOMAIN);
            agree(db,false);
        }
    }

    @Test public void correctionOnTheSameNameAndCrossDatabaseReadsDoNotReuseEarlierStamps(){
        try(SQLiteDatabase a=create();SQLiteDatabase b=create()){
            agree(a,true);agree(b,true);
            a.execSQL("UPDATE "+TABLE_DOMAIN+" SET state='REVOKED' WHERE domain=?",new Object[]{receipt.domain});
            for(int i=0;i<4;i++){agree(a,false);agree(b,true);}
            a.execSQL("UPDATE "+TABLE_DOMAIN+" SET state='READY' WHERE domain=?",new Object[]{receipt.domain});
            agree(a,true);
            a.execSQL("DROP TRIGGER "+receipt.objects[1]);
            trigger(a,receipt.objects[1],"unrelated",1);
            agree(a,false);
            agree(b,true);
            b.execSQL("DELETE FROM "+TABLE_DOMAIN+" WHERE domain=?",new Object[]{choice.domain});
            agree(b,false);
        }
    }

    // Alternating order, no flaky latency assertion. Performance never decides
    // a contract result. The returned authorization predicates must agree.
    @Test public void compareRepeatedChecksAgainstTheSameBusyCatalogue(){
        try(SQLiteDatabase db=create()){
            db.beginTransaction();
            try{
                for(int i=0;i<380;i++)db.execSQL("CREATE INDEX u"+i+" ON unrelated(v)");
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            agree(db,true);
            long[][] nanos=new long[2][9];
            for(int i=-2;i<9;i++)for(int j=0;j<2;j++){
                int kind=(i+j)&1;
                long start=System.nanoTime();
                for(int k=0;k<4;k++)assertTrue(kind==0?original(db):mainlineContractsReadyR24(db));
                if(i>=0)nanos[kind][i]=System.nanoTime()-start;
            }
            Arrays.sort(nanos[0]);Arrays.sort(nanos[1]);
            try(Cursor q=db.rawQuery("SELECT COUNT(*) FROM sqlite_master",null)){
                assertTrue(q.moveToFirst());
                System.out.println("R24_MAINLINE_CENSUS objects="+q.getInt(0)
                        +" checksPerSample=4 separateNs="+Arrays.toString(nanos[0])
                        +" combinedNs="+Arrays.toString(nanos[1]));
            }
        }
    }
}
