package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaAccountsR24AndroidTest.*;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.*;
import com.ethk3.novaonepro.strategyv2.CurveSourceR24;

@RunWith(AndroidJUnit4.class)
public final class FormulaReadR24AndroidTest {
    @Test public void expertChartKeepsTheCurrentReadAndNextRefreshSeesRemovedRows()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-expert-view-", ".db",app.getCacheDir());
        try(SQLiteDatabase writer=SQLiteDatabase.openOrCreateDatabase(file,null)){
            assertTrue(writer.enableWriteAheadLogging());
            com.ethk3.novaonepro.strategyv2.ExpertPageR24AndroidTest.displayFixture(writer);
            var stop=new CancellationSignal();
            try(var db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                String report=FormulaReadR24.snapshot(db,stop,()->{
                    String prior=ExpertProgressR24.original(db,stop);
                    assertTrue(prior,prior.contains("可核对配对 2"));
                    writer.execSQL("DELETE FROM r27_expert_proposal");
                    assertEquals(prior,ExpertProgressR24.original(db,stop));
                    return prior;
                });
                assertTrue(report.contains("原始处方共 2 份"));
                String next=FormulaReadR24.snapshot(db,stop,()->ExpertProgressR24.original(db,stop));
                assertTrue(next,next.contains("尚无提案"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void writerContinuesAndNextRefreshSeesOnlyCommittedExecution()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-formula-", ".db",app.getCacheDir());
        try(SQLiteDatabase writer=SQLiteDatabase.openOrCreateDatabase(file,null)){
            assertTrue(writer.enableWriteAheadLogging());
            replay(writer);
            var trained=new CurveSourceR24(writer,true);
            var stop=new CancellationSignal();
            assertThrows(IllegalStateException.class,()->FormulaReadR24.snapshot(writer,stop,()->0));
            try(var db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                var page=FormulaReadR24.snapshot(db,stop,()->{
                    var source=reader(db);
                    var before=source.load(SELECT,-1,"","","",true);
                    assertEquals(1,before.items.size());
                    assertTrue(before.items.get(0).hasCurve());
                    writer.execSQL("UPDATE r27_policy SET birth_generation=4");
                    var during=source.load(SELECT,-1,"",trained.policy.policyHash(),"",true);
                    assertEquals(1,during.items.size());
                    assertTrue(during.items.get(0).hasCurve());
                    assertEquals(trained.aggregate.nAct,source.stability(during.items.get(0),during.ceiling,"").all().acts);
                    return before;
                });
                assertEquals(1,page.items.size());
                assertTrue(FormulaReadR24.snapshot(db,stop,()->reader(db).load(SELECT,-1,"","","",true)).items.isEmpty());
                var cancelled=new CancellationSignal();
                assertThrows(OperationCanceledException.class,()->FormulaReadR24.snapshot(db,cancelled,()->{
                    reader(db).load(SELECT,-1,"","","",true);
                    cancelled.cancel();return 1;
                }));
                writer.execSQL("UPDATE r27_policy SET birth_generation=3");
                var restored=FormulaReadR24.snapshot(db,stop,()->reader(db).load(SELECT,-1,"","","",true));
                assertTrue(restored.items.get(0).hasCurve());
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
