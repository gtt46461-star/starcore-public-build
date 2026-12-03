package com.ethk3.novaonepro;

import android.app.Instrumentation;
import android.content.Intent;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import com.ethk3.novaonepro.strategyv2.ImprovementStoreR31;
import com.ethk3.novaonepro.strategyv2.ResearchContractR30R1;
import com.ethk3.novaonepro.strategyv2.ResearchWriteQueueR27;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class R344B08MatrixNativeTest {
    @Test public void tableNavigationFollowsActualBoundariesAndReopensFilter() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                String dataset = StatsR27.sha256("B08 signed pagination");
                SQLiteDatabase db = store.writable();
                db.beginTransaction();
                try {
                    for (int i = 0; i < 14; i++) {
                        int bytes = i < 7 ? 70000 : i < 12 ? 125000 : i == 12 ? 263000 : 100;
                        char[] summary = new char[bytes];
                        Arrays.fill(summary,'a');
                        String run = StatsR27.sha256(dataset + i);
                        db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                                new Object[]{run,dataset,run,"SYNTHETIC",BuildConfig.SOURCE_COMMIT_R26,1,0,1,
                                        StatsR27.sha256(new String(summary)),"COMMITTED",new String(summary),9000-i});
                    }
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
                Instrumentation ui = InstrumentationRegistry.getInstrumentation();
                ResearchTablesActivityR31 page = (ResearchTablesActivityR31) ui.startActivitySync(
                        new Intent(app, ResearchTablesActivityR31.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                List<Map<String,Object>> observations = new ArrayList<>();
                try {
                    View root=page.getWindow().getDecorView();
                    ui.runOnMainSync(() -> {
                        first(root,EditText.class,null).setText("SYNTHETIC");
                        first(root,Button.class,"读取").performClick();
                    });
                    for (int i=0;i<5;i++) {
                        int offset=new int[]{0,7,11,7,0}[i];
                        if (i>0) click(ui,root,i<3?"下一页":"上一页");
                        observations.add(observe(ui,page,"SYNTHETIC",offset,14L));
                    }
                    click(ui,root,"下一页");
                    observe(ui,page,"SYNTHETIC",7,14L);
                    click(ui,root,"下一页");
                    observe(ui,page,"SYNTHETIC",11,14L);
                    click(ui,root,"下一页");
                    Map<String,Object> blocked=observe(ui,page,"SYNTHETIC",12,14L);
                    checks.equal("READ_ERROR",blocked.get("status"),"oversized first row");
                    checks.equal(13L,blocked.get("nextOffset"),"only the blocked original skipped");
                    observations.add(blocked);
                    click(ui,root,"下一页");
                    observations.add(observe(ui,page,"SYNTHETIC",13,14L));
                    ui.runOnMainSync(() -> {
                        first(root,EditText.class,null).setText("FUTURE");
                        first(root,Button.class,"读取").performClick();
                    });
                    observations.add(observe(ui,page,"FUTURE",0,null));
                } finally {
                    ui.runOnMainSync(page::finish);
                    ui.waitForIdleSync();
                }
                long actual=DatabaseUtils.longForQuery(db,"SELECT count(*) FROM r30r1_analysis_run WHERE dataset_hash=?",new String[]{dataset});
                checks.equal(14L,actual,"table navigation preserved the rows");
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",dataset,"read-only paginated fixture");
                checks.record("pages",observations);
                checks.record("preserved",actual);
            } finally {
                store.close();
            }
        });
    }

    @Test public void objectCostsKeepWorkerAndAttemptIdentityAcrossRetry() throws Exception {
        Field173NativeEvidence.run((app,checks)-> {
            DbStore store=new DbStore(app);
            ExecutorService workers=Executors.newFixedThreadPool(2);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                // The lifecycle migration normally runs asynchronously. Use its original step in the isolated database.
                DatabaseCoordinator.WriteContext migration=DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"B08_OPERATOR_COST_SCHEMA");
                DatabaseCoordinator owner=store.coordinatorForResearchR952();
                owner.runAtomicWriteOrThrowF01(migration,db->{
                    com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.ensure(db);
                    com.ethk3.novaonepro.strategyv2.SchemaR27.ensure(db);
                    return 0;
                });
                for(int i=0;i<300;i++) {
                    if(owner.runAtomicWriteOrThrowF01(migration,db->LifecycleSchemaR31.advanceWithinMigration(db).ready))break;
                }
                assertTrue(LifecycleSchemaR31.ready(store.readable()));
                String parent=StatsR27.sha256("cost-parent"), dataset=StatsR27.sha256("isolated-dataset");
                String busyChild=StatsR27.sha256("busy"),sleepChild=StatsR27.sha256("sleep");
                ResearchContractR30R1 source=new ResearchContractR30R1(dataset,parent,"B08_TEST",
                        BuildConfig.SOURCE_COMMIT_R26,StatsR27.sha256("isolated-input"),
                        ResearchContractR30R1.Role.SELECT,1,500,1,1);
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                Future<?> busy=workers.submit(()->costAttempt(queue,source,busyChild,true,true));
                Future<?> sleep=workers.submit(()->costAttempt(queue,source,sleepChild,false,true));
                busy.get(60,TimeUnit.SECONDS);
                sleep.get(60,TimeUnit.SECONDS);
                costAttempt(queue,source,busyChild,true,true);
                costAttempt(queue,source,busyChild,false,false);
                Map<String,Object> costBusy=new LinkedHashMap<>(),costSleep=new LinkedHashMap<>(),wrong=new LinkedHashMap<>();
                SQLiteDatabase db=store.readable();
                ImprovementStoreR31.readOperatorCost(db,costBusy,parent,busyChild,dataset,1,source.inputHash);
                ImprovementStoreR31.readOperatorCost(db,costSleep,parent,sleepChild,dataset,1,source.inputHash);
                ImprovementStoreR31.readOperatorCost(db,wrong,parent,busyChild,dataset,1,StatsR27.sha256("other-input"));
                long measured=((Number)costBusy.get("perObjectCpuNs")).longValue();
                long idle=((Number)costSleep.get("perObjectCpuNs")).longValue();
                checks.require(measured>=50000000L && idle<measured/2,"busy and sleeping workers' own CPU");
                checks.require(((Number)costSleep.get("committedMeasuredWallNs")).longValue()>=180000000L,
                        "sleeping worker's monotonic wall interval");
                checks.equal(1L,costBusy.get("committedAttempts"),"duplicate slice has one committed cost");
                checks.equal(2L,costBusy.get("uncommittedAttempts"),"failed attempt and duplicate measured separately");
                checks.equal(null,wrong.get("perObjectCpuNs"),"wrong input stays unknown");
                checks.equal(1L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM r31_improvement_operator_attempt WHERE attempt_state='FAILED'",null),
                        "failed computation preserved");
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",dataset,"isolated worker timing");
                checks.record("busy",costBusy);checks.record("sleep",costSleep);checks.record("wrongInput",wrong);
            } finally {
                workers.shutdownNow();
                store.close();
            }
        });
    }

    private static void costAttempt(ResearchWriteQueueR27 queue,ResearchContractR30R1 contract,String child,
                                    boolean busy,boolean computed) {
        ImprovementStoreR31.OperatorAttempt attempt=new ImprovementStoreR31.OperatorAttempt(contract,child,
                "RETRAIN_REMOVED","native-paired-worker",0);
        ResearchWriteQueueR27.Batch open=new ResearchWriteQueueR27.Batch();
        attempt.open(open);
        assertTrue(queue.submit("RESEARCH_STUDY_COST_ATTEMPT",open,()->false));
        ResearchWriteQueueR27.Batch measured=new ResearchWriteQueueR27.Batch();
        attempt.startClock();
        if(busy) {
            long stop=SystemClock.currentThreadTimeMillis()+65;
            while(SystemClock.currentThreadTimeMillis()<stop) Math.hypot(stop,SystemClock.elapsedRealtime());
        } else {
            SystemClock.sleep(200);
        }
        attempt.finish(measured,computed);
        assertTrue(queue.submit("RESEARCH_STUDY_COST_MEASURED",measured,()->false));
        if(computed) {
            ResearchWriteQueueR27.Batch checkpoint=new ResearchWriteQueueR27.Batch();
            attempt.commitWithCheckpoint(checkpoint);
            assertTrue(queue.submit("RESEARCH_STUDY",checkpoint,()->false));
        }
    }

    private static void click(Instrumentation ui,View root,String title) {
        ui.runOnMainSync(() -> {
            Button button=first(root,Button.class,title);
            assertNotNull(button);
            assertTrue(button.isEnabled());
            assertTrue(button.performClick());
        });
    }

    private static <T extends TextView> T first(View view,Class<T> type,String text) {
        if(type.isInstance(view)) {
            T match=type.cast(view);
            if(text==null||text.contentEquals(match.getText())) return match;
        }
        if(view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++) {
                T match=first(group.getChildAt(i),type,text);
                if(match!=null) return match;
            }
        }
        return null;
    }

    private static Map<String,Object> observe(Instrumentation ui,ResearchTablesActivityR31 page,
                                               String role,long offset,Long total) throws Exception {
        TextView contents=(TextView)R30RepairChartsAndroidTest.field(page,"contents");
        long deadline=SystemClock.elapsedRealtime()+20000;
        while(SystemClock.elapsedRealtime()<deadline) {
            AtomicReference<CharSequence> value=new AtomicReference<>();
            ui.runOnMainSync(()->value.set(contents.getText()));
            String text=value.get().toString();
            if(text.startsWith("{")) {
                Map<?,?> actual=(Map<?,?>)JsonR27.parse(text);
                if(((Number)actual.get("offset")).longValue()==offset &&
                        role.equals(((Map<?,?>)actual.get("filters")).get("role"))) {
                    if(total!=null) assertEquals(total.longValue(),((Number)actual.get("totalMatchingRows")).longValue());
                    Map<String,Object> result=new LinkedHashMap<>();
                    for(String key:Arrays.asList("id","offset","nextOffset","shown","hasMore","status","reason",
                            "totalMatchingRows","paginationConsistency","filterHash","readSourceVersion"))
                        result.put(key,actual.get(key));
                    result.put("role",role);
                    return result;
                }
            }
            SystemClock.sleep(40);
        }
        throw new AssertionError("Missing actual page at "+offset+" for "+role);
    }
}
