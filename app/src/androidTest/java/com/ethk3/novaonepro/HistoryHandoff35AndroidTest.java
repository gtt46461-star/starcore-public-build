package com.ethk3.novaonepro;

import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.FutureTask;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

/** Late analysis must not trade an HTTP proof for a raw count or spend a writer turn publishing that count. */
public final class HistoryHandoff35AndroidTest {
    @Test public void lateHistoryIsRejectedBeforePublishingOptionalTelemetry() throws Exception {
        FutureTask<Void> work=new FutureTask<>(()->{
            var app=InstrumentationRegistry.getInstrumentation().getTargetContext();
            DbStore store=new DbStore(app);
            String key="r364_history_bootstrap_target";
            long previous=TargetIssueResolver.firstUnseenOrdinalSU1(System.currentTimeMillis())-4;
            String base=TargetIssueResolver.fromSequenceOrdinalSU1(previous);
            String target=TargetIssueResolver.fromSequenceOrdinalSU1(previous+1);
            long open=com.ethk3.novaonepro.research.slowstage.StageClock.due(base);
            try {
                assertNull("requires an isolated store",store.getLatestDraw());
                assertEquals(24,store.saveDraws(rows(base,24)));
                assertEquals("absent",store.getState(key,"absent"));
                var service=new AutoFetchService();
                Field field=AutoFetchService.class.getDeclaredField("store");
                field.setAccessible(true);
                field.set(service,store);
                Map<String,String> deferred=new LinkedHashMap<>();
                Method prepare=AutoFetchService.class.getDeclaredMethod("prepareAnalysisHistoryR364",
                        AnalysisSingleFlightR36.Request.class,Map.class);
                prepare.setAccessible(true);
                try {
                    prepare.invoke(service,request(target,open+100,open+60000),deferred);
                    fail("No visible HTTP history and the cutoff has passed");
                } catch(InvocationTargetException rejected){
                    assertEquals("R35_HISTORY_READBACK_LATE",rejected.getCause().getMessage());
                }
                String actual=store.getState(key,"absent");
                System.out.println("SYNTHETIC R35_HISTORY_BEFORE_EXIT "+actual+" pending="+deferred.size());
                assertEquals("absent",actual);
                assertEquals(target,deferred.get(key));
                for(String k:Arrays.asList("r364_history_before","r364_history_after",
                        "r816_history_suffix_before","r816_history_suffix_after"))assertEquals(k,"24",deferred.get(k));
                assertTrue(deferred.get("r364_history_policy").startsWith("MIN=24|"));
                assertTrue(LiveTelemetryProjectionR81.tryWrite(store,deferred));
                assertEquals(target,store.getState(key,"absent"));
            } finally { store.close(); }
            DbStore reopened=new DbStore(app);
            try {
                assertEquals(target,reopened.getState(key,"absent"));
                assertEquals("24",reopened.getState("r816_history_suffix_after","absent"));
                assertEquals(24,reopened.getDrawsBeforeIssue(target,240).size());
            } finally { reopened.close(); }
            return null;
        });
        new Thread(work,"r35-history-late").start();
        work.get();
    }
}
