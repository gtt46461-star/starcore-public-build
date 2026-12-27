package com.ethk3.novaonepro.strategyv2;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class FoldStore35Test {
    static void page(SQLiteDatabase db,ReplayDatasetBuildR341 build)throws Exception{
        var b=new ResearchWriteQueueR27.Batch();
        build.preparePage(db,b,40+build.pages);
        db.beginTransaction();
        try{ResearchWriteQueueR27.execute(db,b,"R341_FIXTURE_WRITER");db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    static void populate(SQLiteDatabase db,int size,long base){
        db.beginTransaction();
        try{
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,first_seen_at INTEGER,dirty INTEGER,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
            db.execSQL("CREATE TABLE r27_history_import(issue TEXT,ordinal INTEGER,numbers TEXT,status TEXT,db_numbers TEXT)");
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
            for(String sql:ResearchSchemaR30R1.DDL)db.execSQL(sql);
            for(String sql:SchemaR27.sourceRevisionDefinitionsR31())db.execSQL(sql);
            db.execSQL("INSERT INTO r30_live_source_revision VALUES(1,0)");
            ResearchSourceJournalR31.ensureSchemaR31(db);
            for(int i=0;i<size;i++){
                String id=TargetIssueResolver.fromSequenceOrdinalSU1(base+i);
                long open=StageClock.due(id);
                db.execSQL("INSERT INTO draws VALUES(?,?,?,0,1,2,3,4,5,6,7,8,9,10)",new Object[]{id,open,open+400});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    @SuppressWarnings("unchecked")
    void operation(boolean swap)throws Exception{
        File file=ColdPinR24AndroidTest.file();
        int size=2160;long base=720L*3000;
        String head=TargetIssueResolver.fromSequenceOrdinalSU1(base+size-1);
        try{
            ReplayDatasetR27 original;
            try(SQLiteDatabase w=SQLiteDatabase.openOrCreateDatabase(file,null)){
                populate(w,size,base);
                original=StoreR27.loadDataset(w,5000);
                assertTrue(original.foldsR35);
                page(w,ReplayDatasetBuildR341.start(w,head));
                var first=ReplayDatasetBuildR341.read(w);
                assertEquals(512,first.rows);
                if(swap){
                    var record=(Map<String,Object>)JsonR27.parse(first.raw);
                    record.remove("reader");
                    w.execSQL("UPDATE r27_chart_cache SET payload_json=? WHERE key='active'",new Object[]{JsonR27.write(record)});
                }
            }
            try(SQLiteDatabase r=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var build=ReplayDatasetBuildR341.read(r);
                while(!build.complete()){page(r,build);build=ReplayDatasetBuildR341.read(r);}
                if(swap){
                    var changed=build;
                    var e=assertThrows(IllegalStateException.class,()->changed.assemble(r));
                    assertEquals("R35_REPLAY_STAGE_MIXED_READERS",e.getMessage());
                }else{
                    var verified=build.assemble(r);
                    assertEquals(original.datasetHash,verified.datasetHash);
                    assertTrue(SplitR27.of(verified,null).isolated());
                    String split=SplitR27.of(verified,null).describe();
                    assertEquals(split,SplitR27.of(ReplayDatasetR27.originalBytesR31(verified.originalBytesR31()),null).describe());
                    r.execSQL("UPDATE draws SET first_seen_at=first_seen_at+10 WHERE issue=?",new Object[]{head});
                    assertFalse(build.currentSource(r));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void nativeIndependentHandlesRecoverIdenticalRoles()throws Exception{operation(false);}
    @Test public void changesOfReaderBetweenPagesAreRejected()throws Exception{operation(true);}
}
