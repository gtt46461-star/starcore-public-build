package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardRaceR24.*;

/** Controlled dates and receipts. This does not create a real exposure. */
@RunWith(AndroidJUnit4.class)
public final class BoardTurnStoreR24AndroidTest {
    private static final String SOURCE=StatsR27.sha256("controlled training record");
    private static void store(SQLiteDatabase db,int gen,Map<String,Object> rec){
        db.execSQL("INSERT INTO r27_generation VALUES(?,?,?,?)",new Object[]{gen,RuntimeR27.LOOP,SOURCE,JsonR27.write(rec)});
    }
    private static Map<String,Object> record(int gen,boolean legacy){
        var rec=new LinkedHashMap<String,Object>();rec.put("generation",gen);rec.put("datasetHash",SOURCE);
        if(legacy)return rec;
        var trial=new LinkedHashMap<String,Object>();
        var fixed=new Lane(0,1,2);var updated=new Lane(0,1,2);
        var q=new BoardGrowthR24.Proposal(PolicyAstR27.leaf(BoardProgramR24.TRANSPORT,1,0));
        q.fixed=fixed;q.lane=updated;
        int[] y={1,2,3,4,5,6,7,8,9,10},masks={14,7,7,7,7,7,7,7,7,7};
        fixed.submit(0,true,0,masks,y,.34);updated.submit(0,true,1,masks,y,.35);
        fixed.submit(1,false,0,masks,y,.34);updated.submit(1,true,1,masks,y,.35);
        select(Collections.singletonList(q),q,Collections.emptySet(),trial);
        trial.put("policy","frozen");trial.put("state","PROPOSED");trial.put("scope","H_TRAIN");
        trial.put("formal",false);trial.put("independent",false);trial.put("positions",1023);
        var m=new LinkedHashMap<String,Object>();m.put("abi",BoardProcessNoteR24.ABI);
        m.put("dataset",SOURCE);m.put("generation",gen);m.put("scope","H_TRAIN_AND_SELECT");
        m.put("formal",false);m.put("independent",false);m.put("positions",1023);
        m.put("outcomes",Collections.emptyMap());
        publish(m,Collections.singletonList(trial));
        rec.put(BoardProcessNoteR24.KEY,m);
        ResearchSheetR24.seal(rec);
        return rec;
    }
    private static void schema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE r27_generation(generation INTEGER,loop TEXT,dataset_hash TEXT,detail_json TEXT)");
    }
    @Test public void readAndRejectAlteredOrCancelledReceipt(){
        try(var db=SQLiteDatabase.create(null)){
            var signal=new CancellationSignal();
            assertNull(BoardTurnStoreR24.latest(db,signal).report);
            schema(db);
            store(db,3,record(3,true));assertNull(BoardTurnStoreR24.latest(db,signal).report);
            var r=record(4,false);store(db,4,r);store(db,5,record(5,true));
            var page=BoardTurnStoreR24.latest(db,signal);
            assertEquals(5,page.latest);assertEquals(4,page.report.generation);
            assertEquals(1,page.report.half(0).savedAt(1));
            assertEquals(1,page.report.half(1).single(0,true));
            assertTrue(DiscoverySummaryR24.recent(db,signal).contains("两路共同信号 1"));
            var invalid=record(6,false);invalid.put(ResearchSheetR24.KEY,StatsR27.sha256("different"));
            store(db,6,invalid);
            assertThrows(IllegalStateException.class,()->BoardTurnStoreR24.latest(db,signal));
            signal.cancel();
            assertThrows(OperationCanceledException.class,()->BoardTurnStoreR24.latest(db,signal));
        }
    }
    @Test public void pagedFullSealStillRequiredAndSourceCannotBeSubstituted(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            var x=record(6,false);x.put("unrelated",new String(new char[DiscoverySummaryR24.BYTE_CAP+12]).replace('\0','x'));
            store(db,6,x);
            var page=BoardTurnStoreR24.latest(db,new CancellationSignal());
            assertEquals(6,page.report.generation);assertEquals(1,page.report.whole().recovered());
            db.execSQL("UPDATE r27_generation SET dataset_hash=?",new Object[]{StatsR27.sha256("wrong file")});
            assertThrows(IllegalStateException.class,()->BoardTurnStoreR24.latest(db,new CancellationSignal()));
        }
    }
}
