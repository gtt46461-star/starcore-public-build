package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

/** One corrupt cell must not silently become a valid label in any reader. */
public final class ReplayCells35Test {
    private static final String FIRST="202612010001", END="202612010003";
    private static void setup(SQLiteDatabase db){
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,open_time,first_seen_at)");
        for(int i=1;i<=3;i++)db.execSQL("INSERT INTO draws VALUES(?,0,1,2,3,4,5,6,7,8,9,10,1796054400000,1796054400123)",
                new Object[]{"20261201000"+i});
    }
    private static void invalid(String label,ReplayDatasetR27 d){
        assertEquals(label,1,d.rejectedRows);
        assertArrayEquals(label,new String[]{FIRST,END},d.issues);
        assertNotEquals(label,d.segment[0],d.segment[1]);
    }
    @Test public void overflowAtEveryPositionFailsBeforeTraining() {
        try(var db=SQLiteDatabase.create(null)){
            setup(db);
            for(int i=1;i<=10;i++)for(long offset:new long[]{4294967296L,-4294967296L}){
                String col="n"+i;
                db.execSQL("UPDATE draws SET "+col+"=? WHERE issue='202612010002'",new Object[]{offset+i});
                invalid(col+offset,StoreR27.loadDataset(db,3));
                db.execSQL("UPDATE draws SET "+col+"="+i);
            }
        }
    }
    @Test public void fractionsAndTextAreNotNumbersOrObservedTimes(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db);
            for(String cell:new String[]{"n5=5.8","n6='6'","n9=cast(9 as real)",
                    "first_seen_at=1796054400123.5","open_time='1796054400000'","first_seen_at=x'1234'"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE draws SET "+cell+" WHERE issue='202612010002'");
                    invalid(cell,StoreR27.loadDatasetThrough(db,3,END));
                    invalid(cell,StoreR27.loadDatasetPageR341(db,3,END,FIRST,""));
                    invalid(cell,StoreR27.loadDatasetPageR341(db,3,END,FIRST,"",ReplayDatasetR27.READER_ABI_R31));
                }finally{db.endTransaction();}
            }
            assertEquals(3,StoreR27.loadDataset(db,3).size());
        }
    }
    @Test public void missingKnowledgeStaysUnknownAndDirtyOrFutureRowsStayOut(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db);
            db.execSQL("UPDATE draws SET open_time=NULL,first_seen_at=0 WHERE issue=?",new Object[]{FIRST});
            db.execSQL("UPDATE draws SET dirty=1,n2=2.5 WHERE issue='202612010002'");
            db.execSQL("UPDATE draws SET n3=3.5 WHERE issue=?",new Object[]{END});
            var d=StoreR27.loadDatasetThrough(db,3,"202612010002");
            assertEquals(0,d.rejectedRows);
            assertArrayEquals(new String[]{FIRST},d.issues);
            assertEquals(-1,d.openTimeR31[0]);assertEquals(-1,d.knownAtR31[0]);
        }
    }
    @Test public void reopeningDoesNotHideAChangedCalendarOrCreateAPage()throws Exception {
        File f=ColdPinR24AndroidTest.file();
        try{
            String hash,head;
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                FoldStore35Test.populate(db,30,2160000L);
                var clean=StoreR27.loadDataset(db,30);
                assertEquals(30,clean.size());
                hash=clean.datasetHash;head=clean.issues[29];
                db.execSQL("UPDATE draws SET n10=4294967306 WHERE issue=?",new Object[]{clean.issues[10]});
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                var d=StoreR27.loadDataset(db,30);
                assertNotEquals(hash,d.datasetHash);
                assertEquals(1,d.rejectedRows);
                var build=ReplayDatasetBuildR341.start(db,head);
                var error=assertThrows(IllegalStateException.class,()->FoldStore35Test.page(db,build));
                assertEquals("R341_REPLAY_STAGE_REJECTED_SOURCE_ROW",error.getMessage());
                assertNull(ReplayDatasetBuildR341.read(db));
                db.execSQL("UPDATE draws SET n10=10 WHERE n10=4294967306");
                assertEquals(hash,StoreR27.loadDataset(db,30).datasetHash);
                FoldStore35Test.page(db,ReplayDatasetBuildR341.start(db,head));
                assertEquals(30,ReplayDatasetBuildR341.read(db).rows);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
