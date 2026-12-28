package com.ethk3.novaonepro;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.TrialPipeline35Test.*;

public final class PublicationClock35Test {
    static String prepare(Fixture f){
        String second=twoReceipts(f);
        // Both main feedback steps precede the first comparative update.
        // Neither the parent nor its label is injected into SQLite.
        f.clock.set(P+126000L);
        assertTrue(ShadowLearningR35.update(f.main,f.connection,f.clock::get,new HashMap<>()));
        f.clock.addAndGet(200);
        assertTrue(ShadowLearningR35.update(f.main,f.connection,f.clock::get,new HashMap<>()));
        assertEquals("2",f.sql("SELECT count(*) FROM s35_learn"));
        assertEquals("seed",f.connection.trials().head());
        return second;
    }

    @Test public void firstTrialAcknowledgementSurvivesClockRollbackAndRestart() throws Exception {
        try(var f=new Fixture(48)){
            String second=prepare(f);
            f.clock.set(P+133000L);
            var trial=new TrialLearningR35();
            assertTrue(trial.update(f.connection,f.main,f.clock::get,new HashMap<>()));
            var head=f.connection.trials().head();
            assertEquals(TARGET,f.connection.trials().model(head).issue);
            f.stop();
            f.clock.set(P+130000L);
            try(var db=f.open()){
                var retry=new TrialLearningR35();
                boolean updated=false;
                try{updated=retry.update(db,f.main,f.clock::get,new HashMap<>());}
                finally{
                    assertEquals("Future parent must not admit an older child","1",f.sql("SELECT count(*) FROM s35_trial_learn"));
                }
                assertFalse(updated);
                assertNull(db.trials().versionFor(second));
                assertEquals(head,db.trials().head());
                assertEquals(second,db.trials().next(f.clock.get()));
            }
            f.clock.set(P+134000L);
            try(var db=f.open()){
                var retry=new TrialLearningR35();
                assertTrue(retry.update(db,f.main,f.clock::get,new HashMap<>()));
                assertFalse(retry.update(db,f.main,f.clock::get,new HashMap<>()));
                var child=db.trials().model(db.trials().head());
                assertEquals(second,child.issue);
                assertEquals(head,child.prior);
                assertTrue(child.published>db.trials().model(head).published);
                assertEquals(2,TrialStateR35.Models.from(child).count);
                assertEquals("2",f.sql("SELECT count(*) FROM s35_trial_learn"));
            }
        }
    }
    @Test public void writerRejectsBackdatedChildEvenIfCallerAlreadyScoredIt() throws Exception{
        try(var f=new Fixture(48)){
            String issue=prepare(f);
            f.clock.set(P+135000L);
            var trial=new TrialLearningR35();
            assertTrue(trial.update(f.connection,f.main,f.clock::get,new HashMap<>()));
            var store=f.connection.trials();
            String parentVersion=store.head();
            var original=f.connection.recorded(GAME,issue);
            long receipt=f.connection.readAck(GAME,issue,"RECEIPT").returned;
            var model=TrialStateR35.Models.from(store.model(parentVersion));
            var scored=TrialPipelineR35.replay(f.connection,original);
            int[] y=TrialStateR35.truth(original);
            var learned=model.update(scored,y);
            String path=scored.assessment(original,receipt,store.action(issue),store.projection(issue),y);
            String child=TrialStateR35.version(parentVersion,path,learned);
            byte[] bytes=TrialStateR35.pack(learned.encode());
            var observation=scored.observation(y,receipt);
            var arms=new TrialArmsR35(issue,model,learned,scored,y);
            f.clock.set(P+137000L);
            var failure=assertThrows(IllegalStateException.class,()->store.publish(original,P+134999L,parentVersion,
                    child,learned.through,learned.continuous(),path,bytes,observation,arms));
            assertEquals("R35_TRIAL_PARENT_TIME",failure.getMessage());
            assertNull(store.versionFor(issue));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_trial_learn"));
            assertEquals("8",f.sql("SELECT count(*) FROM s35_trial_arm"));
            assertTrue(trial.update(f.connection,f.main,f.clock::get,new HashMap<>()));
            assertEquals(child,store.head());
            assertEquals("2",f.sql("SELECT count(*) FROM s35_trial_learn"));
            assertEquals("16",f.sql("SELECT count(*) FROM s35_trial_arm"));
        }
    }
    static String twoReceipts(Fixture f){
        first(f);
        String second=next(TARGET);
        draw(f,TARGET,1,true);f.run(60250);f.run(60251);
        draw(f,second,2,true);f.run(120250);f.run(120251);
        return second;
    }
    static String delayedFirstReturn(Fixture f){
        twoReceipts(f);
        var sample=f.connection.pending(GAME,null,P+126000L);
        assertEquals(TARGET,sample.issue);
        var original=new ShadowLearningR35.Step(f.connection,sample,"seed");
        // Writer starts at 126s, returns at 133s. The database insert timestamp
        // alone cannot make this model visible between those two instants.
        f.clock.set(P+133000L);
        assertEquals(f.clock.get(),original.commit(f.connection,P+126000L).returned);
        return original.next;
    }
    @Test public void mainLearnerWaitsForAcknowledgementNotBodyTimeAfterRestart() throws Exception {
        try(var f=new Fixture(48)){
            String parent=delayedFirstReturn(f);
            f.stop();
            for(long now:new long[]{P+130000L,P+133000L}){
                f.clock.set(now);
                try(var db=f.open()){
                    assertFalse(ShadowLearningR35.update(f.main,db,f.clock::get,new HashMap<>()));
                    assertEquals(parent,db.version(GAME));
                    assertEquals("1",f.sql("SELECT count(*) FROM s35_learn"));
                    assertEquals(next(TARGET),db.pending(GAME,null,now).issue);
                }
            }
            f.clock.incrementAndGet();
            try(var db=f.open()){
                assertTrue(ShadowLearningR35.update(f.main,db,f.clock::get,new HashMap<>()));
                assertFalse(ShadowLearningR35.update(f.main,db,f.clock::get,new HashMap<>()));
                var model=db.model(GAME,db.version(GAME));
                assertEquals(parent,model.prior);
                assertEquals(next(TARGET),model.issue);
                assertEquals("2",f.sql("SELECT count(*) FROM s35_model"));
                assertEquals("2",f.sql("SELECT count(*) FROM s35_score"));
            }
        }
    }
    @Test public void mainWriterRejectsParentAcknowledgedAfterPublication() throws Exception {
        try(var f=new Fixture(48)){
            String parent=delayedFirstReturn(f);
            var db=f.connection;
            f.clock.set(P+136000L);
            var child=new ShadowLearningR35.Step(db,db.pending(GAME,null,f.clock.get()),parent);
            var error=assertThrows(IllegalStateException.class,()->child.commit(db,P+132999L));
            assertEquals("R35_LEARN_PARENT_TIME",error.getMessage());
            assertEquals(parent,db.version(GAME));
            assertNull(db.assessment(GAME,next(TARGET)));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_model"));
            assertTrue(child.commit(db,f.clock.get()).inserted);
            assertEquals(child.next,db.version(GAME));
            assertFalse(child.commit(db,f.clock.get()).inserted);
            assertEquals("2",f.sql("SELECT count(*) FROM s35_model"));
        }
    }
    @Test public void finalPublishClockCannotMoveBehindInputValidation() throws Exception {
        try(var f=new Fixture(48)){
            twoReceipts(f);
            f.clock.set(P+134000L);
            var times=new ArrayDeque<>(List.of(P+131000L,P+132000L,P+131999L));
            assertFalse(ShadowLearningR35.update(f.main,f.connection,times::remove,new HashMap<>()));
            assertTrue(times.isEmpty());
            assertEquals("0",f.sql("SELECT count(*) FROM s35_learn"));
            assertTrue(ShadowLearningR35.update(f.main,f.connection,f.clock::get,new HashMap<>()));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_learn"));
        }
    }
    @Test public void changedParentOnRetryStillQuarantinesTheOriginalRecord() throws Exception {
        try(var f=new Fixture(48)){
            String version=delayedFirstReturn(f);
            var db=f.connection;
            var row=db.recorded(GAME,TARGET);
            var step=new ShadowLearningR35.Step(db,row,"seed");
            var error=assertThrows(IllegalStateException.class,()->db.consume(row,f.clock.get(),
                    "wrong-parent",step.next,ShadowFrameR35.ABI,step.through,step.checkpoint,step.evaluation));
            assertEquals("R35_IMMUTABLE_EVENT_CONFLICT",error.getMessage());
            assertTrue(db.quarantined(GAME));
            assertEquals(version,db.version(GAME));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_learn"));
            f.stop();
            try(var reopened=f.open()){
                assertTrue(reopened.quarantined(GAME));
                assertNull(reopened.pending(GAME,null,P+138000L));
            }
        }
    }
}
