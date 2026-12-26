package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.Calendar35Test;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import static com.ethk3.novaonepro.TrialPipeline35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static org.junit.Assert.*;
import org.junit.Test;
import java.nio.file.*;
import java.util.*;
import java.io.File;

/** Run once against the compiled V5 owner and then against the upgrading
 * build in an independent JVM. Only newly created synthetic files accepted. */
public final class TrialUpgrade35 {
    private static String read(SQLiteDatabase db,String query){
        try(var c=db.rawQuery(query,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    @Test public void crossBinaryNonemptyTrial()throws Exception{
        Path path=Path.of(Objects.requireNonNull(System.getenv("R35_TRIAL_UPGRADE")));
        Path backup=path.resolve("owner-v5.db"),meta=path.resolve("source.txt");
        if("write".equals(System.getenv("R35_TRIAL_MODE"))){
            try(var f=new Fixture(48)){
                first(f);String issue=TARGET;
                for(int n=1;n<=3;n++){
                    long t=n*60000L;draw(f,issue,n,true);
                    f.run(t+250);f.run(t+251);f.run(t+4000);f.run(t+6000);f.run(t+7000);issue=next(issue);
                }
                var m=f.connection.trials().model(f.connection.trials().head());
                String sha=TrialStateR35.Models.from(m).digest();
                f.stop();assertEquals("5",f.sql("PRAGMA user_version"));
                assertEquals("3",f.sql("SELECT count(*) FROM s35_trial_learn"));
                assertEquals("4",f.sql("SELECT count(*) FROM s35_trial_selected"));
                Files.copy(f.f.toPath(),backup);
                Files.write(meta,Arrays.asList(f.owner,m.version,m.digest,sha),StandardOpenOption.CREATE_NEW);
                System.out.println("SYNTHETIC_UPGRADE written=5 rows=3 actions=4 model="+sha);
            }
            return;
        }
        Path dst=Files.createTempDirectory(path,"v6-").resolve("upgraded.db");
        List<String> expected=Files.readAllLines(meta);
        Files.copy(backup,dst);
        for(int attempt=1;attempt<=2;attempt++){
            try(StageClock c=Calendar35Test.fixture(dst.toFile(),expected.get(0),()->P+600000L);
                var db=SQLiteDatabase.openDatabase(dst.toString(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals(6,db.getVersion());
                var store=c.trials();assertEquals(expected.get(1),store.head());
                var m=store.model(store.head());assertEquals(expected.get(2),m.digest);
                assertEquals(expected.get(3),TrialStateR35.Models.from(m).digest());
                assertEquals("ok",read(db,"PRAGMA quick_check"));
                assertEquals("3",read(db,"SELECT count(*) FROM s35_trial_wait WHERE legacy=1 AND state=2"));
                assertEquals("1",read(db,"SELECT count(*) FROM s35_trial_wait WHERE legacy=0 AND state=0"));
                assertEquals("0",read(db,"SELECT count(*) FROM s35_trial_arm"));
                assertNull(store.next(P+600000L));
                assertEquals(3,store.learnedThrough(m.issue).size());
                String i=TARGET;
                for(int j=0;j<3;j++){
                    assertEquals(StageClock.due(i),TrialPipelineR35.replay(c,c.recorded(GAME,i)).input.due);
                    i=next(i);
                }
                System.out.println("SYNTHETIC_UPGRADE reopened=6 attempt="+attempt+" rows=3 actions=4 armBackfills=0 model="+expected.get(3));
            }
        }
    }
}
