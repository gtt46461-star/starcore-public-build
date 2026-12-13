package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Synthetic, disposable checks of real pin bytes and source events. */
@RunWith(AndroidJUnit4.class)
public final class PinColdR24AndroidTest {
    static void schema(SQLiteDatabase db) {
        db.beginTransaction();
        try{
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,first_seen_at INTEGER,dirty INTEGER,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
            db.execSQL("CREATE TABLE r27_history_import(issue TEXT,ordinal INTEGER,numbers TEXT,status TEXT,db_numbers TEXT)");
            for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_chart_cache(")
                    ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_replay_dataset("))db.execSQL(sql);
            for(String sql:ResearchSchemaR30R1.DDL)db.execSQL(sql);
            for(String sql:SchemaR27.sourceRevisionDefinitionsR31())db.execSQL(sql);
            db.execSQL("INSERT INTO r30_live_source_revision VALUES(1,0)");
            ResearchSourceJournalR31.ensureSchemaR31(db);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void insert(SQLiteDatabase db,ReplayDatasetR27.Row row){
        Object[] args=new Object[13];args[0]=row.issue;args[1]=row.openTime;args[2]=row.knownAt;
        for(int i=0;i<10;i++)args[i+3]=row.numbers[i];
        db.execSQL("INSERT INTO draws VALUES(?,?,?,0,?,?,?,?,?,?,?,?,?,?)",args);
    }
    static ReplayDatasetR27 create(SQLiteDatabase db,int n,boolean legacy)throws Exception{
        return create(db,n,legacy,false);
    }
    static ReplayDatasetR27 create(SQLiteDatabase db,int n,boolean legacy,boolean controlledPeerSignal)throws Exception{
        return create(db,n,legacy,controlledPeerSignal,false);
    }
    static ReplayDatasetR27 create(SQLiteDatabase db,int n,boolean legacy,boolean controlledPeerSignal,boolean twoSignals)throws Exception{
        return create(db,n,legacy,controlledPeerSignal,twoSignals,0);
    }
    static ReplayDatasetR27 create(SQLiteDatabase db,int n,boolean legacy,boolean controlledPeerSignal,boolean twoSignals,int mode)throws Exception{
        int previous=-1;
        schema(db);
        long first=TargetIssueResolver.sequenceOrdinalSU1("202604301427");
        List<ReplayDatasetR27.Row> rows=new ArrayList<>(n);
        db.beginTransaction();
        try{
            StatsR27.SplitMix rng=new StatsR27.SplitMix(687661);
            for(int i=0;i<n;i++){
                long ordinal=first+i,open=1778198400000L+i*60000L;
                String issue=TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
                int[] p=ReplayDatasetR27.randomPermutation(rng);
                // Repeated local positions are planted only to test the window chooser.
                if(mode==1&&i%8!=0)for(int j=0;j<10;j++)p[j]=j+1;
                if(mode==2&&i>=n-256)for(int j=0;j<10;j++)p[j]=j+1;
                if(controlledPeerSignal&&previous!=-1&&i%8!=0){
                    for(int j=0;j<10;j++)if(p[j]==previous){p[j]=p[0];p[0]=previous;break;}
                }
                previous=p[twoSignals&&i%2==1?2:1];
                ReplayDatasetR27.Row row=legacy?new ReplayDatasetR27.Row(issue,ordinal,p):
                    new ReplayDatasetR27.Row(issue,ordinal,p,open,open+(i==99?69000:120),
                            ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN");
                rows.add(row);insert(db,row);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        ReplayDatasetR27 data=ReplayDatasetR27.of(rows);
        long revision=SchemaR27.liveSourceRevision(db),at=System.currentTimeMillis();
        assertEquals(n,revision);
        ResearchWriteQueueR27.Batch publish=new ResearchWriteQueueR27.Batch();
        ResearchInputPinR30R1.append(publish,data,revision,at);
        ReplayKnowledgeStoreR31.appendR31(publish,data,revision,"NEW_INPUT_PINNED",at);
        publish.add("INSERT INTO r27_replay_dataset VALUES(?,?,?,?,?,?,?,?)",data.datasetHash,data.issues[0],
            data.issues[n-1],n,data.segments(),SplitR27.of(data,null).describe(),at,1);
        AtomLedgerR24AndroidTest.apply(db,publish);
        db.execSQL("DELETE FROM draws");
        assertEquals("0",AtomLedgerR24AndroidTest.count(db,"draws"));
        return data;
    }
    @Test public void coldReadBindsEveryRowAndAnyLaterCorrectionStopsReuse()throws Exception{
        android.content.Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("coldpin-",".db",app.getCacheDir());
        try{
            ReplayDatasetR27 d;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){d=create(db,2224,false);}
            long start=System.nanoTime();
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                String hash=d.datasetHash;
                ResearchInputPinR30R1.LoadResult r=ResearchInputPinR30R1.forDatasetOwnerR24(db,hash);
                long read=System.nanoTime();
                assertEquals(ResearchInputPinR30R1.LoadState.READY,r.state);
                Map<String,Object> m=ReplayPinReadbackR24.verifyLoaded(db,d,d.size(),true,r);
                long done=System.nanoTime();
                assertEquals(hash,m.get("dataset"));
                assertEquals(Boolean.FALSE,m.get("forecastEvidence"));
                assertArrayEquals(d.originalBytesR31(),r.pin.data.originalBytesR31());
                System.out.println("R24_COLD_PIN 2224 hash="+hash+" readNs="+(read-start)+" verifyNs="+(done-read));
                db.execSQL("UPDATE r27_replay_dataset SET segments=99");
                try{ReplayPinReadbackR24.verifyLoaded(db,d,d.size(),true,r);fail();}
                catch(IllegalStateException expected){assertEquals("R24_REPLAY_WRONG_HEADER",expected.getMessage());}
                db.execSQL("UPDATE r27_replay_dataset SET segments=1");
                insert(db,d.rowR31(45));
                assertEquals(ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED,
                        ResearchInputPinR30R1.forDatasetOwnerR24(db,hash).state);
                try{ReplayPinReadbackR24.verifyLoaded(db,d,d.size(),true,r);fail();}
                catch(ResearchStoreR30R1.StaleResearch expected){}
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void noSchemaMemoAfterDropAndRecreateAndNoCorruptOriginalFallback()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=create(db,1800,true);
            assertEquals(ResearchInputPinR30R1.LoadState.READY,ResearchInputPinR30R1.forDatasetOwnerR24(db,d.datasetHash).state);
            String ddl;
            try(Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE name='r30r1_pin_immutable'",null)){
                assertTrue(c.moveToFirst());ddl=c.getString(0);
            }
            db.execSQL("DROP TRIGGER r30r1_pin_immutable");
            assertFalse(ResearchSourceJournalR31.readySchemaR31(db));
            db.execSQL(ddl.replace("BEFORE UPDATE","AFTER UPDATE"));
            assertEquals(ResearchInputPinR30R1.LoadState.PIN_SCHEMA_PENDING,
                    ResearchInputPinR30R1.forDatasetOwnerR24(db,d.datasetHash).state);
            db.execSQL("DROP TRIGGER r30r1_pin_immutable");
            db.execSQL("UPDATE r30r1_analysis_run SET summary_json='{}'");
            db.execSQL(ddl);
            assertTrue(ResearchSourceJournalR31.readySchemaR31(db));
            assertEquals(ResearchInputPinR30R1.LoadState.PIN_BYTES_INVALID,
                    ResearchInputPinR30R1.loadCurrentResult(db,d.datasetHash).state);
            try{ResearchInputPinR30R1.forDatasetOwnerR24(db,d.datasetHash);fail();}
            catch(IllegalStateException expected){assertEquals("PIN_PAYLOAD_HASH_OR_BOUNDS",expected.getMessage());}
        }
    }
}
