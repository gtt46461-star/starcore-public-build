package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import java.io.File;
import org.junit.Test;
import static com.ethk3.novaonepro.r952.OnlineStreamR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.OnlineStreamR24.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.issue;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.tx;
import static org.junit.Assert.*;

/** Development-only source, model and next-consumer boundaries on SQLite. */
public final class OnlineDelivery35Test {
    @Test public void unpublishedStepDoesNotLeakThenReplayedVersionChangesTheNextForecast()throws Exception{
        File path=file();var anchor=seed(false);
        try{
            String version;
            try(var db=connect(path)){
                schema(db,anchor);predict(db,anchor,1);settle(db,1);train(db,1);
                version=value(db,"SELECT version FROM "+HEAD);
                assertNotEquals(anchor.stream,version);
                predict(db,anchor,2);
                assertEquals("0",value(db,"SELECT COUNT(*) FROM "+INPUT+" WHERE target='"+issue(2)+"'"));
                assertEquals("2",value(db,"SELECT COUNT(*) FROM r958_frozen_predraw"));
            }
            try(var db=connect(path)){
                publish(db);settle(db,2);train(db,2);
                assertEquals("1",value(db,"SELECT train_n FROM "+HEAD));
                predict(db,anchor,3);
                String target=issue(3);
                String where=" WHERE target='"+target+"'";
                assertEquals(version,value(db,"SELECT version FROM "+INPUT+where));
                String input=value(db,"SELECT input_hash FROM "+INPUT+where);
                String record=value(db,"SELECT record_hash FROM "+INPUT+where);
                String x=value(db,"SELECT features FROM "+INPUT+where);
                var actual=new OnlineStateR24.Frame(read(db,anchor.stream,version),anchor.stream,target,x,input,record);
                var cold=new OnlineStateR24.Frame(read(db,anchor.stream,anchor.stream),anchor.stream,target,x,input,record);
                assertEquals(actual.hash,value(db,"SELECT frame_hash FROM "+INPUT+where));
                assertEquals(actual.probabilities,value(db,"SELECT probabilities FROM "+INPUT+where));
                assertNotEquals(actual.probabilities,cold.probabilities);
                System.out.println("SYNTHETIC published="+version+" firstRead="+target+" original="+cold.hash+" actual="+actual.hash);
                settle(db,3);train(db,3);publish(db);
            }
            try(var db=connect(path)){
                assertEquals("2",value(db,"SELECT sum(updates) FROM "+RECEIPT));
                assertEquals("2",value(db,"SELECT count(*) FROM "+FROZEN));
                assertEquals("3",value(db,"SELECT count(*) FROM "+RECEIPT));
                assertEquals("0",value(db,"SELECT sum(settled) FROM r958_frozen_predraw"));
                assertNull(claim(db,TRAIN));assertNull(claim(db,FREEZE));
                assertEquals("ok",value(db,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
    @Test public void ignoredReceiptOrPublicationCannotAdvanceOrCloseTheOriginalLease(){
        for(boolean publishing:new boolean[]{false,true})try(var db=SQLiteDatabase.create(null)){
            var anchor=seed(false);schema(db,anchor);predict(db,anchor,1);settle(db,1);
            if(publishing)train(db,1);
            var task=claim(db,publishing?FREEZE:TRAIN);
            var training=publishing?null:new OnlineTrainR24.Prepared(db,task);
            var frozen=publishing?OnlinePublicationR24.prepare(db,task):null;
            db.execSQL("CREATE TEMP TRIGGER lose_insert BEFORE INSERT ON "+(publishing?FROZEN:RECEIPT)
                    +" BEGIN SELECT RAISE(IGNORE); END");
            Runnable commit=()->tx(db,()->{
                if(publishing)OnlinePublicationR24.consume(db,task,frozen);
                else OnlineTrainR24.commit(db,task,training);
            });
            assertThrows(IllegalStateException.class,commit::run);
            assertEquals(publishing?"1":"0",value(db,"SELECT train_n FROM "+HEAD));
            assertEquals("0",value(db,"SELECT COUNT(*) FROM "+FROZEN));
            tx(db,()->assertTrue(ResearchTaskQueueR967.owns(db,task)));
            db.execSQL("DROP TRIGGER temp.lose_insert");commit.run();
            assertEquals("1",value(db,"SELECT sum(updates) FROM "+RECEIPT));
            assertEquals(publishing?"1":"0",value(db,"SELECT COUNT(*) FROM "+FROZEN));
        }
    }
    @Test public void aCanonicalConflictBeforeCommitRollsBackTheWholeNumericStep(){
        try(var db=SQLiteDatabase.create(null)){
            var a=seed(false);schema(db,a);predict(db,a,1);settle(db,1);
            var table=DbHelper.TABLE_R811_DRAW_CANONICAL;
            db.execSQL("ALTER TABLE "+table+" ADD COLUMN conflict_count INTEGER NOT NULL DEFAULT 0");
            var task=claim(db,TRAIN);
            var p=new OnlineTrainR24.Prepared(db,task);
            db.execSQL("UPDATE "+table+" SET conflict_count=1");
            assertThrows(IllegalStateException.class,()->tx(db,()->OnlineTrainR24.commit(db,task,p)));
            assertEquals(a.stream,value(db,"SELECT version FROM "+HEAD));
            assertEquals("0",value(db,"SELECT count(*) FROM "+RECEIPT));
            assertNull(claim(db,FREEZE));
        }
    }
    @Test public void revisedTerminalAfterTrainBlocksPublicationAndRevokesTheConsumedStream()throws Exception{
        File path=file();var a=seed(false);
        try{
            try(var db=connect(path)){
                schema(db,a);predict(db,a,1);settle(db,1);train(db,1);
                var lease=claim(db,FREEZE);
                var staged=OnlinePublicationR24.prepare(db,lease);
                db.execSQL("UPDATE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" SET settlement_hash=?",
                        new Object[]{OnlineStateR24.hash("different")});
                assertThrows(IllegalStateException.class,()->tx(db,()->OnlinePublicationR24.consume(db,lease,staged)));
                tx(db,()->com.ethk3.novaonepro.SettlementEngine.revokeCertificatesForDrawWithinR30(db,issue(1),
                        "CANONICAL_DRAW_HASH_CONFLICT",OnlineStateR24.hash("different")));
            }
            try(var db=connect(path)){
                assertEquals("QUARANTINED",value(db,"SELECT state FROM "+HEAD));
                assertEquals("1",value(db,"SELECT count(*) FROM "+REVIEW));
                assertEquals("1",value(db,"SELECT count(*) FROM "+RECEIPT));
                assertEquals("0",value(db,"SELECT count(*) FROM "+FROZEN));
                predict(db,a,2);
                assertEquals("1",value(db,"SELECT count(*) FROM "+INPUT));
            }
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
}
