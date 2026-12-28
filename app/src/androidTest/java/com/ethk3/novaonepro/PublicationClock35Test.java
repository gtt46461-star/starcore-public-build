package com.ethk3.novaonepro;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.TrialPipeline35Test.*;

public final class PublicationClock35Test {
    static String prepare(Fixture f){
        first(f);
        String second=next(TARGET);
        draw(f,TARGET,1,true);f.run(60250);f.run(60251);
        draw(f,second,2,true);f.run(120250);f.run(120251);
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
}
