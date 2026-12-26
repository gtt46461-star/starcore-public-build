package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FeedbackCursorR24.*;
import static com.ethk3.novaonepro.FeedbackCursorR24AndroidTest.*;

/** Receiver committed its original CP12 projection in a different turn. */
public final class FeedbackResume35Test {
    static void deliver(SQLiteDatabase db,Ticket t,boolean mismatch){
        var source=ResearchFeedbackCP12.readSource(db,t.window,t.issue,true,Long.MAX_VALUE);
        var history=Collections.singletonList(source.observation());
        var result=ResearchFeedbackCP12.projectionResultHash(source,history,
                ResearchFeedbackCP12.Metrics.of(history,source.key),Collections.emptyList());
        if(mismatch)source.actual=10;
        tx(db,()->ResearchFeedbackCP12.commitProjectionRowsCP12(db,source,Collections.emptyList(),result));
    }
    @Test public void originalReceiverCanBeReopenedWithoutRepeatingItsProjection()throws Exception{
        File f=path();
        try{
            Ticket initial;
            try(var db=open(f)){
                tx(db,()->schema(db));new Original(db).add(db,1,1,true);
                initial=claim(db,100);deliver(db,initial,false);
                assertEquals("CHECKING",scalar(db,"SELECT state FROM "+WORK));
            }
            try(var db=open(f)){
                Ticket t=claim(db,40000);
                assertNotNull("Committed ACK stranded in scheduler",t);
                assertEquals(initial.source,t.source);assertTrue(t.generation>initial.generation);
                consume(db,t);
                assertEquals("ACK",scalar(db,"SELECT state FROM "+WORK));
                assertEquals(scalar(db,"SELECT result_hash FROM "+ACK),scalar(db,"SELECT receipt FROM "+WORK));
                assertEquals("1",scalar(db,"SELECT count(*) FROM "+OBS));
                assertEquals("1",scalar(db,"SELECT count(*) FROM "+FindingWorkR24.ACK));
                assertNull(claim(db,99000));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void sameDigestButDifferentObservedDigitCannotFinishAnOutstandingTicket()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            tx(db,()->schema(db));new Original(db).add(db,1,1,true);
            var t=claim(db,10);
            var prepared=prepare(db,t);
            deliver(db,t,true);
            var failed=assertThrows(IllegalStateException.class,()->tx(db,()->prepared.commit(db,Long.MAX_VALUE)));
            assertEquals("R35_FEEDBACK_READBACK_DRIFT",failed.getMessage());
            assertEquals("CHECKING",scalar(db,"SELECT state FROM "+WORK));
            assertEquals("1",scalar(db,"SELECT count(*) FROM "+OBS));
        }
    }
}
