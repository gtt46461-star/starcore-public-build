package com.ethk3.novaonepro.strategyv2;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TrainingSamplesR24.*;

public final class TrainingSamplesR24Test {
    @Test public void workingSetRequiresEnoughSpaceForAnotherFullPageAndARetry(){
        long bound=AtomNetPublicationR31.MAX_RESERVED_SAMPLE_BYTES-2L*AtomNetSampleArchiveR324.MAX_BYTES;
        assertTrue(room(new AtomNetPublicationR31.ReservationR32(301,36030,60000000)));
        assertTrue(room(new AtomNetPublicationR31.ReservationR32(4093,99760,bound)));
        assertFalse(room(new AtomNetPublicationR31.ReservationR32(4094,1,1)));
        assertFalse(room(new AtomNetPublicationR31.ReservationR32(301,99761,100)));
        assertFalse(room(new AtomNetPublicationR31.ReservationR32(301,20,bound+1)));
        for(String mode:new String[]{"MATERIALIZE","TRAIN","EVAL_TRAIN","EVAL_SELECT","EVAL_DEVELOPMENT_VALIDATION","FILL"})
            assertTrue(preparing(mode));
        for(String mode:new String[]{null,"ONLINE","EVAL_ONLINE_DEVELOPMENT_VALIDATION","OTHER"})
            assertFalse(preparing(mode));
    }
    @Test public void inlineGuardRequiresAPrivateSingleManifestAndComposesInsteadOfReplacing(){
        var batch=new ResearchWriteQueueR27.Batch();
        var stage=new ResearchWriteQueueR27.Batch();
        assertThrows(IllegalArgumentException.class,()->join(batch,stage,"id","hash",db->0));
        stage.add("INSERT OR IGNORE INTO manifest VALUES(?)","id");
        assertThrows(IllegalArgumentException.class,()->join(batch,stage,"id","hash",db->0));
        stage.guardBefore(db->0);
        batch.guardBefore(db->-1);
        batch.add("INSERT INTO target VALUES(?)","value");
        join(batch,stage,"id","hash",db->-1);
        assertEquals(2,batch.ops.size());assertSame(stage.ops.get(0),batch.ops.get(0));
        try{assertEquals(-1,batch.before.call(null).intValue());assertEquals(-1,batch.after.call(null).intValue());}
        catch(Exception e){throw new AssertionError(e);}
        stage.guardAfter(db->0);
        assertThrows(IllegalArgumentException.class,()->join(batch,stage,"id","hash",db->0));
        assertEquals(2,batch.ops.size());
    }
}
