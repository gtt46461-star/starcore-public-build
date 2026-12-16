package com.ethk3.novaonepro;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import android.app.Application;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import android.content.Intent;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.LinearLayout;
import com.ethk3.novaonepro.ResearchVisualDataR82.Panel;
import com.ethk3.novaonepro.ResearchVisualDataR82.Point;
import com.ethk3.novaonepro.ResearchVisualDataR82.Edge;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import com.ethk3.novaonepro.strategyv2.AtomNetRuntimeR30;
import com.ethk3.novaonepro.strategyv2.AtomNetSessionR30;
import com.ethk3.novaonepro.strategyv2.AtomNetStoreR30;
import com.ethk3.novaonepro.strategyv2.AtomNetPublicationR31;
import com.ethk3.novaonepro.strategyv2.AtomNetR27;
import com.ethk3.novaonepro.strategyv2.ReplayDatasetR27;
import com.ethk3.novaonepro.strategyv2.ModelSurfaceProviderR30;
import com.ethk3.novaonepro.strategyv2.ModelSurfaceStoreR30;
import com.ethk3.novaonepro.strategyv2.MatrixResearchR30R1;
import com.ethk3.novaonepro.strategyv2.MatrixTensorR30R1;
import com.ethk3.novaonepro.strategyv2.MatrixRegistryR30;
import com.ethk3.novaonepro.strategyv2.ResearchInputPinR30R1;
import com.ethk3.novaonepro.strategyv2.EvolutionLoopR27;
import com.ethk3.novaonepro.strategyv2.StoreR27;
import com.ethk3.novaonepro.strategyv2.RuntimeR27;
import com.ethk3.novaonepro.strategyv2.ResearchContextR30R1;
import com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1;
import com.ethk3.novaonepro.strategyv2.EvalContextR27;
import com.ethk3.novaonepro.strategyv2.FeatureCacheR27;
import com.ethk3.novaonepro.strategyv2.SplitR27;
import com.ethk3.novaonepro.strategyv2.PolicySpecR27;
import com.ethk3.novaonepro.strategyv2.PolicyAstR27;
import com.ethk3.novaonepro.strategyv2.IdeaFamilyR27;
import com.ethk3.novaonepro.strategyv2.RepairAnalysisAndroidFixture;
import com.ethk3.novaonepro.strategyv2.ImprovementStoreR31;
import com.ethk3.novaonepro.strategyv2.ResearchContractR30R1;
import com.ethk3.novaonepro.strategyv2.ResearchWriteQueueR27;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class R344B08MatrixNativeTest {
    @Test public void currentGalleryRetainsDrawnGeometry() throws Exception {
        captureGalleryGeometry(false);
    }
    @Test public void historicalGalleryRetainsDrawnGeometry() throws Exception {
        captureGalleryGeometry(true);
    }

    private static void captureGalleryGeometry(boolean historical) throws Exception {
        Instrumentation ui=InstrumentationRegistry.getInstrumentation();
        Handler main=new Handler(Looper.getMainLooper());
        Map<String,Map<String,Object>> samples=new LinkedHashMap<>();
        Application app=(Application)ui.getTargetContext().getApplicationContext();
        AtomicReference<Activity> visible=new AtomicReference<>();
        Application.ActivityLifecycleCallbacks listener=new Application.ActivityLifecycleCallbacks(){
            public void onActivityResumed(Activity activity){visible.set(activity);}
            public void onActivityPaused(Activity activity){visible.compareAndSet(activity,null);}
            public void onActivityCreated(Activity activity,Bundle state){}
            public void onActivityStarted(Activity activity){}
            public void onActivityStopped(Activity activity){}
            public void onActivityDestroyed(Activity activity){}
            public void onActivitySaveInstanceState(Activity activity,Bundle state){}
        };
        app.registerActivityLifecycleCallbacks(listener);
        Runnable observe=new Runnable(){
            @Override public void run(){
                Activity activity=visible.get();
                if(activity instanceof ChartsActivityR83 || activity instanceof ResearchWorkbenchActivityR30R1)
                    observeVisible(activity.getWindow().getDecorView(),samples);
                main.postDelayed(this,80);
            }
        };
        main.post(observe);
        try {
            Field173ChartGalleryCapture gallery=new Field173ChartGalleryCapture();
            if(historical)gallery.staleFrameAndMissingTableRemainExplicitInNativeGallery();
            else gallery.collectGalleryAndPagedSqlFromActualAndroidOwners();
        } finally {
            ui.runOnMainSync(()->main.removeCallbacks(observe));
            app.unregisterActivityLifecycleCallbacks(listener);
        }
        String scope=InstrumentationRegistry.getArguments().getString("r30Sandbox");
        File dir=new File(ui.getTargetContext().getApplicationContext().getExternalFilesDir("field173-galleries"),scope);
        Map<?,?> manifest=(Map<?,?>)JsonR27.parse(new String(Files.readAllBytes(new File(dir,"gallery.json").toPath()),StandardCharsets.UTF_8));
        List<Map<String,Object>> observed=new ArrayList<>();
        for(Object item:(List<?>)manifest.get("charts")){
            Map<?,?> chart=(Map<?,?>)item;
            String id=(String)chart.get("id");
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("id",id);row.put("screenshotSha256",chart.get("screenshotSha256"));
            row.put("originalFrameHash",((Map<?,?>)chart.get("sourceTrace")).get("frameHash"));
            if(((Map<?,?>)chart.get("capture")).get("nativeDrawing")!=null) {
                Map<String,Object> sample=samples.get(id);
                assertNotNull("visible drawn owner "+id,sample);
                assertEquals(chart.get("source"),sample.get("source"));
                assertTrue("onDraw produced a data mark "+id,((Number)sample.get("drawnDataElements")).intValue()>0);
                row.putAll(sample);
            } else {
                row.put("drawnDataElements",null);
            }
            observed.add(row);
        }
        byte[] data=JsonR27.write(observed).getBytes(StandardCharsets.UTF_8);
        Files.write(new File(dir,"b08-geometry.json").toPath(),data,java.nio.file.StandardOpenOption.CREATE_NEW);
        Bundle status=new Bundle();
        status.putString("b08GeometrySha256",StatsR27.sha256(data));
        ui.sendStatus(2,status);
    }

    /** Resolve the real tagged card, including the optional paging wrapper.
     * Reject detached or ambiguous renderers instead of matching by position. */
    private static void observeVisible(View view,Map<String,Map<String,Object>> observed) {
        ResearchVisualDataR82.Panel panel=null;
        View visible=view;
        int marks=0;
        if(view instanceof ResearchChartViewR82) {
            ResearchChartViewR82 chart=(ResearchChartViewR82)view;
            marks=chart.drawnDataElements();
            panel=(ResearchVisualDataR82.Panel)R30RepairChartsAndroidTest.field(chart,"panel");
        } else if(view instanceof LagGraphR24) {
            LagGraphR24 graph=(LagGraphR24)view;
            visible=graph.plot;marks=graph.plot.currentEdges();panel=graph.original;
        } else if(view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)observeVisible(group.getChildAt(i),observed);
        }
        if(panel==null||marks<=0||!visible.getGlobalVisibleRect(new Rect()))return;
        for(android.view.ViewParent p=view.getParent();p instanceof View;p=p.getParent()){
            View owner=(View)p;
            if(!(owner.getTag() instanceof String))continue;
            String id=(String)owner.getTag();
            if(view instanceof ResearchChartViewR82&&R30GalleryCaptureR30.findChart(owner)!=view)return;
            if(view instanceof LagGraphR24&&(!"R03".equals(id)||R30GalleryCaptureR30.lag(owner)!=view))return;
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("source",panel.source);row.put("kind",panel.kind);row.put("window",panel.window);
            row.put("finitePointCount",panel.finitePointCount);row.put("drawableNodes",panel.drawableNodes);
            row.put("drawableEdges",panel.drawableEdges);row.put("drawnDataElements",marks);
            observed.put(id,row);return;
        }
    }

    @Test public void rendererDeclinesIncompletePrimitivesAndDrawsSupportedValues() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            Instrumentation ui=InstrumentationRegistry.getInstrumentation();
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                ResearchWorkbenchActivityR30R1 page=(ResearchWorkbenchActivityR30R1)ui.startActivitySync(
                        new Intent(app,ResearchWorkbenchActivityR30R1.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                try {
                    R30RepairChartsAndroidTest.ready(ui,page,0);
                    double nan=Double.NaN;
                    Point bounds=new Point("bounds",nan,-1,1,6,"interval only");
                    Point zero=new Point("zero",0,nan,nan,3,"measured zero");
                    Point negative=new Point("negative",-.5,nan,nan,5,"measured negative");
                    Point expected=new Point("expected",nan,nan,nan,3,"expected only",nan,0);
                    Map<String,Panel> panels=new LinkedHashMap<>();
                    panels.put("interval",example("interval","LINE","READY",List.of(bounds),List.of()));
                    panels.put("edges",example("edges","GRAPH","READY",List.of(),List.of(new Edge("a","b","pair"))));
                    panels.put("candle",example("candle","CANDLE","READY",List.of(new Point("missing high",-1,-2,nan,3,"",-1)),List.of()));
                    panels.put("timeout",example("timeout","LINE","READ_TIMEOUT",List.of(zero),List.of()));
                    panels.put("triple",example("triple","TRIPLE","READY",List.of(expected),List.of()));
                    panels.put("zero",example("zero","LINE","READY",List.of(zero),List.of()));
                    panels.put("negative",example("negative","LINE","READY",List.of(negative),List.of()));
                    panels.put("graph",example("graph","GRAPH","READY",List.of(zero,negative),
                            List.of(new Edge("zero","negative","visible"),new Edge("zero","absent","missing endpoint"))));
                    java.lang.reflect.Method add=page.getClass().getDeclaredMethod("makeCard",String.class,Panel.class,String.class);
                    add.setAccessible(true);
                    LinearLayout cards=R30RepairChartsAndroidTest.cards(page);
                    List<Map<String,Object>> facts=new ArrayList<>();
                    for(Map.Entry<String,Panel> entry:panels.entrySet()){
                        String id=entry.getKey();Panel panel=entry.getValue();
                        R30GalleryCaptureR30.onMain(ui,()->{
                            cards.removeAllViews();
                            try{cards.addView((android.view.View)add.invoke(page,id,panel,null));}catch(ReflectiveOperationException e){throw new AssertionError(e);}
                        });
                        R30GalleryCaptureR30.Frame frame=R30GalleryCaptureR30.capture(ui,cards,0,id,panel.title);
                        try {
                            Map<String,Object> row=new LinkedHashMap<>();
                            row.put("id",id);row.put("kind",panel.kind);row.put("status",panel.displayState);
                            row.put("reason",panel.reasonCode);row.put("pixelSha256",frame.pixelSha256);
                            row.put("finitePointCount",panel.finitePointCount);row.put("nodes",panel.drawableNodes);
                            row.put("edges",panel.drawableEdges);row.put("inputPointCount",panel.points.size());
                            row.put("inputEdgeCount",panel.edges.size());row.put("inputStatus",panel.status);
                            AtomicReference<Integer> marks=new AtomicReference<>();
                            R30GalleryCaptureR30.onMain(ui,()->{
                                ResearchChartViewR82 chart=R30GalleryCaptureR30.findChart(cards.getChildAt(0));
                                if(chart!=null)marks.set(chart.drawnDataElements());
                            });
                            boolean supported=List.of("triple","zero","negative","graph").contains(id);
                            checks.equal(supported,marks.get()!=null,"owner mounts expected view for "+id);
                            if(supported)checks.require(marks.get()>0,"actual data geometry for "+id);
                            row.put("drawnDataElements",marks.get());
                            facts.add(row);
                        }finally{frame.bitmap.recycle();}
                    }
                    R30GalleryCaptureR30.onMain(ui,()->{
                        first(cards,Button.class,"查看来源与分析口径").performClick();
                        android.app.AlertDialog dialog=(android.app.AlertDialog)R30RepairChartsAndroidTest.field(page,"details");
                        assertTrue("source details displayed",dialog.isShowing());dialog.dismiss();
                        R30RepairChartsAndroidTest.group(page,1);R30RepairChartsAndroidTest.group(page,2);
                    });
                    R30RepairChartsAndroidTest.ready(ui,page,2);
                    AtomicReference<Object> accepted=new AtomicReference<>();
                    ui.runOnMainSync(()->accepted.set(cards.getChildAt(0).getTag()));
                    checks.equal("R13",accepted.get(),"late callback cannot replace last selected group");
                    checks.record("frames",facts);checks.record("lastGroupFirstId",accepted.get());
                    checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                            "owner UI and captured graphics on isolated examples");
                }finally {R30RepairChartsAndroidTest.finishAndAwait(ui,page);}
            }finally {store.close();}
        });
    }

    private static Panel example(String id,String kind,String status,List<Point> points,List<Edge> edges){
        return new Panel("research",id,kind,"b08-engineering","fixed synthetic window",id,status,points,edges);
    }

    @Test public void tableNavigationFollowsActualBoundariesAndReopensFilter() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                ensureLifecycle(store);
                String dataset = StatsR27.sha256("B08 signed pagination");
                SQLiteDatabase db = store.writable();
                db.beginTransaction();
                try {
                    for (int i = 0; i < 14; i++) {
                        int bytes = i < 7 ? 70000 : i < 12 ? 125000 : i == 12 ? 263000 : 100;
                        char[] summary = new char[bytes];
                        Arrays.fill(summary,'a');
                        if (i == 0) {
                            summary[4095] = '\uD83D';
                            summary[4096] = '\uDE80';
                        }
                        String run = StatsR27.sha256(dataset + i);
                        db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                                new Object[]{run,dataset,run,"SYNTHETIC",i==13?StatsR27.sha256("B08 prior source"):BuildConfig.SOURCE_COMMIT_R26,1,0,1,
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
                        // Inspect the full canonical JSON. Do not parse a shortened summary.
                        assertTrue(first(root,Button.class,"校验原文").performClick());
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

    private static void ensureLifecycle(DbStore store) {
                DatabaseCoordinator.WriteContext migration=DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"B08_RESEARCH_SCHEMA");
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
    }

    @Test public void appliedFamilyGuidanceIsUsedByTheNextOriginalBirthStep() throws Exception {
        Field173NativeEvidence.run(R344B08MatrixNativeTest::verifyFamilyUsageR24);
    }

    public static void verifyFamilyUsageR24(android.content.Context app,Field173NativeEvidence.Checks checks)throws Exception {
            DbStore store=new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                ensureLifecycle(store);
                // On a slow CPU the migration itself can fill the Health spool.
                // Service it before admitting the first research write.
                com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31.drainControlSliceR32(store);
                com.ethk3.novaonepro.strategyv2.RepairAnalysisAndroidFixture.serviceBetweenR24(store);
                ReplayDatasetR27 random=ReplayDatasetR27.synthetic(1600,344037,new int[0]);
                long first=TargetIssueResolver.sequenceOrdinalSU1("202610240001");
                List<ReplayDatasetR27.Row> rows=new ArrayList<>();
                for(int t=0;t<random.size();t++) {
                    int[] draw=random.draws[t].clone();
                    // A known frequency signal on position 1 gives two testable directions on held-out SELECT rows.
                    if(t%5!=0)for(int j=0;j<10;j++)if(draw[j]==1){draw[j]=draw[0];draw[0]=1;break;}
                    rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(first+t),first+t,draw));
                }
                ReplayDatasetR27 data=ReplayDatasetR27.of(rows);
                SQLiteDatabase db=store.readable();
                long revision=ResearchInputPinR30R1.revision(db,data.datasetHash);
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                ResearchWriteQueueR27.Batch pin=new ResearchWriteQueueR27.Batch();
                ResearchInputPinR30R1.append(pin,data,revision,System.currentTimeMillis());
                assertTrue(com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.writeR24(store,queue,"RESEARCH_INPUT_PIN",pin));
                EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
                cfg.births=48;cfg.minPerFamily=1;cfg.i00PerGeneration=1;cfg.populationCap=8;
                try(FeatureCacheR27 cache=new FeatureCacheR27(data);
                    EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
                    List<PolicySpecR27> parents=new ArrayList<>();
                    for(int window:new int[]{32,64,128})parents.add(new PolicySpecR27(
                            PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",1,window)),1,PolicySpecR27.Rule.QUANTILE,
                            0,.15,1,false,.01,0,IdeaFamilyR27.meta("I09","B08_TRAIN_PROBE",0,window,"fixed TRAIN probe")));
                    Map<String,Object> windowsOnly=ResearchObservatoryR30R1.compute("R08",loop.context(),parents,revision);
                    checks.equal(0,windowsOnly.get("distinctSupportedMechanisms"),"window changes on descriptors cannot buy a mechanism");
                    parents.clear();
                    StoreR27.EvolutionSink original=new StoreR27.EvolutionSink(RuntimeR27.LOOP,data.issues[0]);
                    for(PolicyAstR27.Node program:new PolicyAstR27.Node[]{PolicyAstR27.leaf("trans1"),PolicyAstR27.leaf("knn",3,20)}){
                        PolicySpecR27 p=new PolicySpecR27(program,8,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                                IdeaFamilyR27.meta("I09","B08_TRAIN_PROBE",0,19,"fixed TRAIN probe"));
                        parents.add(p);
                        original.policy(p,"ENGINEERING_REPLAY_INPUT","paired behavioral opportunity",0,data.datasetHash);
                    }
                    assertTrue(com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.writeR24(store,queue,"EVOLUTION_STEP",original.batch));
                    Map<String,Object> development=ResearchObservatoryR30R1.compute("R12",loop.context(),parents,revision);
                    assertTrue(com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.writeR24(store,queue,"RESEARCH_OBSERVATORY",ResearchObservatoryR30R1.product("R12","FUSION_COMPLEMENTARITY",
                            loop.context(),revision,development,0,System.currentTimeMillis())));
                    Map<String,Object> frame=ResearchObservatoryR30R1.compute("R08",loop.context(),parents,revision);
                    assertTrue(com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.writeR24(store,queue,"RESEARCH_OBSERVATORY",ResearchObservatoryR30R1.product("R08","BEHAVIOR_DIVERSITY",
                            loop.context(),revision,frame,0,System.currentTimeMillis())));
                    com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.seedExpertComparisons(
                            store,db,loop.context(),revision,queue,checks);
                    ResearchContextR30R1 source=ResearchContextR30R1.read(db,loop.context());
                    checks.require(source.mechanismCreditR335("I09")==2,"distinct R08 signatures and independent SELECT rescue pairs");
                    java.lang.reflect.Field context=EvolutionLoopR27.class.getDeclaredField("researchContext");
                    context.setAccessible(true);
                    java.lang.reflect.Method stage=EvolutionLoopR27.class.getDeclaredMethod("stageResearchHypotheses",ResearchWriteQueueR27.Batch.class,long.class);
                    java.lang.reflect.Method admit=EvolutionLoopR27.class.getDeclaredMethod("commitResearchAdmissions",ResearchWriteQueueR27.Batch.class,long.class);
                    java.lang.reflect.Method validate=EvolutionLoopR27.class.getDeclaredMethod("revalidateResearchAdmissions",SQLiteDatabase.class);
                    stage.setAccessible(true);admit.setAccessible(true);validate.setAccessible(true);
                    for(int n=0;n<11;n++) {
                        int current=loop.step;
                        StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,data.issues[data.size()-1]);
                        loop.setSink(sink);
                        if(current==2)context.set(loop,ResearchContextR30R1.read(db,loop.context()));
                        if(current==3)validate.invoke(loop,db);
                        loop.step();
                        long now=System.currentTimeMillis();
                        if(current==2)stage.invoke(loop,sink.batch,now);
                        if(current==3)admit.invoke(loop,sink.batch,now);
                        if(current==4)com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.completedR24(loop,sink,db);
                        sink.batch.add("INSERT OR REPLACE INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",RuntimeR27.LOOP,
                                loop.generation,loop.step,data.datasetHash,loop.rng.state,loop.snapshot(),now);
                        assertTrue(com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.writeR24(store,queue,"EVOLUTION_STEP",
                                com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.preparedR24(sink,db)));
                    }
                    String sql="SELECT m.payload_json,a.applied_json,a.before_hash,a.after_hash,a.source_run,a.role "
                            +"FROM r30r1_research_measure m JOIN r33_research_applied a ON a.source_run=m.run_id "
                            +"AND a.consume_key=m.parent_hash WHERE m.kind='NEXT_GENERATION_ALLOCATION' AND a.view_id='R08'";
                    try(Cursor q=db.rawQuery(sql,null)) {
                        checks.require(q.moveToFirst(),"original next-generation allocation receipt");
                        Map<?,?> next=(Map<?,?>)JsonR27.parse(q.getString(0));
                        checks.equal(JsonR27.parse(q.getString(1)),next.get("actualInvocations"),"actual family invocation vector");
                        checks.equal(StatsR27.sha256(q.getString(1)),q.getString(3),"allocation SHA");
                        checks.require(!q.getString(2).equals(q.getString(3)),"action changed the canonical allocation");
                        checks.equal(q.getString(4),next.get("sourceRun"),"same source run");
                        checks.equal("TRAIN",q.getString(5),"development role");
                        checks.record("nextUse",next);
                        checks.require(!q.moveToNext(),"one changed action consumed in its next generation");
                    }
                    try(Cursor q=db.rawQuery(sql.replace("a.view_id='R08'","a.view_id='R09'"),null)){
                        checks.require(q.moveToFirst(),"next generation used original R09 expert weights");
                        Map<?,?> next=(Map<?,?>)JsonR27.parse(q.getString(0));
                        Map<?,?> weights=(Map<?,?>)next.get("actualAllocation");
                        double improved=((Number)weights.get("E03")).doubleValue();
                        double control=((Number)weights.get("E01")).doubleValue();
                        double harmed=((Number)weights.get("E04")).doubleValue();
                        checks.require(improved>control && control>harmed && harmed>0,"positive and negative expert effects with exploration");
                        Map<?,?> invoked=(Map<?,?>)next.get("actualInvocations");
                        checks.require(!invoked.isEmpty()&&weights.keySet().containsAll(invoked.keySet()),"next original expert draws");
                        checks.equal(weights,JsonR27.parse(q.getString(1)),"expert weights persisted");
                        checks.equal(q.getString(4),next.get("sourceRun"),"expert run matched");
                        checks.record("expertNextUse",next);
                        checks.require(!q.moveToNext(),"same original expert run and generation credited once");
                    }
                    for(String mutation:new String[]{"UPDATE r30r1_analysis_run SET role='CONFIRM' WHERE role='TRAIN'",
                            "UPDATE r30r1_research_measure SET payload_json='{}' WHERE measure_key='R08'"}) {
                        SQLiteDatabase write=store.writable();
                        write.beginTransaction();
                        try {
                            write.execSQL(mutation);
                            checks.equal(0,ResearchContextR30R1.read(write,loop.context()).mechanismCreditR335("I09"),
                                    "forbidden or substituted original refused");
                            checks.record(mutation.contains("CONFIRM")?"confirmCredit":"substitutedCredit",0);
                        } finally {write.endTransaction();}
                    }
                }
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",data.datasetHash,"original bounded family allocation and invocation");
            } finally {store.close();}
    }

    @Test public void trainedTenPositionSessionReopensItsOwnModelAndSurfaces() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"B08_ATOMNET_FIXTURE_SCHEMA"), db->{
                            com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.ensure(db);
                            com.ethk3.novaonepro.strategyv2.SchemaR27.ensure(db);
                            AtomNetPublicationR31.ensureSchemaR31(db);
                            return 0;
                        });
                ensureLifecycle(store);
                int first=AtomReplayR27.MIN_ROWS,end=first+10;
                ReplayDatasetR27 sample=ReplayDatasetR27.synthetic(300,344036,new int[0]);
                long ordinal=TargetIssueResolver.sequenceOrdinalSU1("202610240001");
                long clock=System.currentTimeMillis()-600000;
                List<ReplayDatasetR27.Row> rows=new ArrayList<>();
                for(int i=0;i<sample.size();i++) {
                    rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal+i),
                            ordinal+i,sample.draws[i],clock+i*1000,clock+i*1000+100,
                            ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
                }
                ReplayDatasetR27 training=ReplayDatasetR27.of(rows.subList(0,end));
                AtomNetSessionR30 state=new AtomNetSessionR30(training.datasetHash,training.issues[end-1],
                        training.ordinals[end-1],7+AtomReplayR27.eligible().length+10,80,20,0);
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                ResearchWriteQueueR27.Batch material=new ResearchWriteQueueR27.Batch();
                AtomNetStoreR30.dataset(material,training,System.currentTimeMillis());
                while(state.cachePeriod<end){
                    state.materializedSamples+=AtomNetRuntimeR30.appendPositionInputs(material,training,state);
                    state.cachePeriod++;
                }
                String checkpoint=publishAtom(store,queue,state,material,"",null);
                state=AtomNetStoreR30.restore(store.readable());
                checks.equal(100L,state.materializedSamples,"100 published original position inputs");
                checks.equal(null,AtomNetStoreR30.publicationModelR31(store.readable(),state),"materials alone have no model");
                String before=StatsR27.sha256(state.trainer.net.encode());
                state.work(AtomNetStoreR30.samples(store.readable(),state));
                checks.require(!before.equals(StatsR27.sha256(state.trainer.net.encode())),"original optimizer changed weights");
                checkpoint=publishAtom(store,queue,state,new ResearchWriteQueueR27.Batch(),checkpoint,"H_TRAIN|0|0");
                state=AtomNetStoreR30.restore(store.readable());
                for(int step=0;step<320&&!state.consumableR31();step++)state.work(AtomNetStoreR30.samples(store.readable(),state));
                checks.require(state.consumableR31(),"completed own epochs and selected a model");
                String finalState=publishAtom(store,queue,state,new ResearchWriteQueueR27.Batch(),checkpoint,null);
                state=AtomNetStoreR30.restore(store.readable());
                ModelSurfaceProviderR30.FrozenModelRef ref=AtomNetStoreR30.publicationModelR31(store.readable(),state);
                assertNotNull(ref);
                checks.equal(StatsR27.sha256(state.trainer.net.encode()),ref.weightsHash,"restored model weight bytes");
                checks.equal(training.ordinals[end-1],ref.trainedThroughOrdinal,"complete training input watermark");
                checks.equal(1L,DatabaseUtils.longForQuery(store.readable(),"SELECT count(*) FROM r34_atomnet_optimizer_step WHERE dataset_hash=? AND state_hash=? AND parameter_change>0",
                        new String[]{training.datasetHash,checkpoint}),"committed optimizer step joins to checkpoint");
                ReplayDatasetR27 replay=ReplayDatasetR27.of(rows);
                int target=SplitR27.of(replay,null).selectTo-1;
                long frozen=System.currentTimeMillis(),deadline=frozen+60000;
                AtomReplayR27.VisibleFrame visible=AtomReplayR27.buildAsOf(replay,target,frozen);
                assertNotNull(visible);
                ResearchWriteQueueR27.Batch surfaces=new ResearchWriteQueueR27.Batch();
                Map<String,Object> positionResults=new LinkedHashMap<>();
                for(int pos=1;pos<=10;pos++){
                    double[] x=AtomNetR27.positionedInput(AtomReplayR27.features(visible.frame.values[pos-1],
                            visible.frame.present[pos-1],true),pos);
                    ModelSurfaceProviderR30.Pit pit=new ModelSurfaceProviderR30.Pit(replay.ordinals[target],
                            replay.ordinals[target-1],pos,visible.historyHash,x,visible.lastKnownAt,frozen,frozen,deadline);
                    ModelSurfaceProviderR30.Surface surface=ModelSurfaceProviderR30.predict(pit,ref);
                    ModelSurfaceStoreR30.surface(surfaces,surface,pos==1?ref:null);
                    positionResults.put(Integer.toString(pos),surface.probabilityHash);
                    if(pos==1){
                        try{
                            ModelSurfaceProviderR30.predict(new ModelSurfaceProviderR30.Pit(replay.ordinals[target],
                                    replay.ordinals[target-1],2,visible.historyHash,x,visible.lastKnownAt,frozen,frozen,deadline),ref);
                            throw new AssertionError("Swapped position accepted");
                        }catch(ModelSurfaceProviderR30.Blocked denied){
                            checks.require(denied.getMessage().contains("FEATURE_POSITION_MISMATCH"),"wrong model position");
                            checks.record("wrongPosition",denied.getMessage());
                        }
                    }
                }
                assertTrue(queue.submit("B08_ENGINEERING_PREDRAW_SURFACES",surfaces,()->false));
                Map<String,String> rejected=new LinkedHashMap<>();
                SQLiteDatabase writer=store.writable();
                String[] corruptions={
                    "UPDATE r30_model_artifact SET feature_abi='INCOMPATIBLE_ENGINEERING_ABI' WHERE model_hash=?",
                    "UPDATE r30_model_surface SET trained_through_ordinal=trained_through_ordinal+1 WHERE model_hash=?"};
                String[] reasons={"ARCHIVED_FEATURE_ABI","ARCHIVED_ARTIFACT_BOUNDARY_MISMATCH"};
                for(int i=0;i<corruptions.length;i++){
                    writer.beginTransaction();
                    try(FeatureCacheR27 damaged=new FeatureCacheR27(replay)){
                        writer.execSQL(corruptions[i],new Object[]{ref.modelHash});
                        ModelSurfaceStoreR30.bindHistorical(writer,damaged);
                        checks.equal(null,damaged.modelSurface(target,1),"damaged archived model declined");
                        String reason=damaged.modelBlockReason(target,1);
                        checks.require(reason!=null && reason.contains(reasons[i]),"reader identifies "+reasons[i]);
                        rejected.put(reasons[i],reason);
                    } finally {writer.endTransaction();}
                }
                checks.record("rejectedArchivedModels",rejected);
                try(FeatureCacheR27 cache=new FeatureCacheR27(replay)){
                    ModelSurfaceStoreR30.bindHistorical(store.readable(),cache);
                    for(int pos=1;pos<=10;pos++){
                        ModelSurfaceProviderR30.Surface actual=cache.modelSurface(target,pos);
                        assertNotNull("archived position "+pos,actual);
                        checks.equal(ref.modelHash,actual.modelHash,"position model hash "+pos);
                        checks.equal(positionResults.get(Integer.toString(pos)),actual.probabilityHash,"reopened probabilities "+pos);
                    }
                    com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.verifyModelFreezes(store,cache,ref,checks);
                }
                checks.record("positions",positionResults);checks.record("weightsHash",ref.weightsHash);
                checks.record("modelHash",ref.modelHash);checks.record("trainedThrough",ref.trainedThroughOrdinal);
                checks.record("optimizerCheckpoint",checkpoint);checks.record("finalStateHash",finalState);
                checks.record("pretrainSamples",state.pretrainSamples);checks.record("epoch",state.epoch);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",training.datasetHash,"isolated ten-position engineering replay");
            } finally {store.close();}
        });
    }

    private static String publishAtom(DbStore store,ResearchWriteQueueR27 queue,AtomNetSessionR30 state,
                                      ResearchWriteQueueR27.Batch batch,String expected,String trainingSource)throws Exception{
        long now=System.currentTimeMillis();
        try(AtomNetPublicationR31.Prepared publication=AtomNetPublicationR31.prepare(store,store.readable(),batch,state,now,expected)){
            for(ResearchWriteQueueR27.Batch stage:publication.stagingBatches())assertTrue(queue.submit("ATOMNET_R31_STAGE",stage,()->false));
            publication.verifyPrepared(store.readable());
            if(trainingSource!=null)AtomNetRuntimeR30.appendOptimizer(batch,state,publication,expected,trainingSource,null,now);
            assertTrue(queue.submit("ATOMNET_R30_SLICE",publication.publicationBatch(batch,state),()->false));
            return publication.stateHash;
        }
    }

    @Test public void electedF15ConsumesOnlyItsOwnSettledCheckpoint() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                ensureLifecycle(store);
                com.ethk3.novaonepro.strategyv2.R344ConfirmationProjectionTest.verifyElectedMatrix(store,checks);
            } finally {store.close();}
        });
    }

    @Test public void exactResearchRunsAndRegisteredMatrixProducersReopenInSQLite() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                Map<String,String> produced=RepairAnalysisAndroidFixture.create(store);
                SQLiteDatabase read=store.readable();
                Map<String,Object> views=new LinkedHashMap<>();
                String dataset=null;
                String frames="SELECT f.view_id,f.run_id,f.payload_json,f.payload_hash,r.dataset_hash,r.source_commit,r.role,"
                        +"r.source_revision,r.summary_json FROM r30r1_chart_cache f JOIN r30r1_analysis_run r ON f.run_id=r.run_id "
                        +"WHERE r.status='COMMITTED' ORDER BY f.view_id";
                try(Cursor q=read.rawQuery(frames,null)) {
                    while(q.moveToNext()) {
                        String view=q.getString(0),run=q.getString(1),body=q.getString(2);
                        dataset=q.getString(4);
                        checks.equal(BuildConfig.SOURCE_COMMIT_R26,q.getString(5),"current producer "+view);
                        checks.equal(StatsR27.sha256(body),q.getString(3),"original frame "+view);
                        checks.require(DatabaseUtils.longForQuery(read,"SELECT count(*) FROM r30r1_research_measure WHERE run_id=?",
                                new String[]{run})>0,"same run has original measures "+view);
                        Map<?,?> original=(Map<?,?>)JsonR27.parse(body);
                        Map<String,Object> entry=new LinkedHashMap<>();
                        entry.put("run",run);entry.put("frameHash",q.getString(3));
                        entry.put("originalHash",StatsR27.sha256(q.getString(8)));
                        entry.put("dataset",dataset);entry.put("revision",q.getLong(7));entry.put("role",q.getString(6));
                        entry.put("status",original.get("status"));entry.put("reason",original.get("reason"));
                        views.put(view,entry);
                    }
                }
                checks.equal(18,views.size(),"registered views with original runs");
                checks.equal(produced.keySet(),views.keySet(),"frame IDs from original producers");
                ResearchInputPinR30R1.Pin pin=ResearchInputPinR30R1.loadCurrent(read,dataset);
                assertNotNull(pin);
                List<PolicySpecR27> candidates=new ArrayList<>();
                for(int window:new int[]{32,128}) {
                    candidates.add(new PolicySpecR27(PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",1,window)),
                            1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,.01,0,
                            IdeaFamilyR27.meta("I09","B08_REPLAY",0,1,"isolated original matrix observations")));
                }
                Map<String,Object> ordinary=new LinkedHashMap<>();
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                try(EvalContextR27 eval=new EvalContextR27(new FeatureCacheR27(pin.data),SplitR27.of(pin.data,null),null)) {
                    for(MatrixRegistryR30.Definition def:MatrixRegistryR30.all()) {
                        if(!def.namespace.equals("R930")||def.kind.equals("COUNTERFACTUAL"))continue;
                        MatrixResearchR30R1.OutcomeR31 outcome=MatrixResearchR30R1.produceOrdinary(def.kind,eval,candidates,pin.revision,read,null);
                        Map<String,Object> row=new LinkedHashMap<>();
                        row.put("id",def.id);row.put("status",outcome.status.name());row.put("reason",outcome.reason);
                        if(outcome.tensor!=null) {
                            MatrixTensorR30R1.Tensor t=outcome.tensor;
                            ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                            MatrixTensorR30R1.append(batch,t,1);
                            RepairAnalysisAndroidFixture.serviceBetweenR24(store);
                            assertTrue(queue.submit("MATRIX_TYPED",batch,()->false));
                            RepairAnalysisAndroidFixture.serviceBetweenR24(store);
                            assertTrue(queue.submit("MATRIX_TYPED",batch,()->false));
                            try(Cursor q=read.rawQuery("SELECT a.payload_json,a.matrix_hash,a.bundle_hash,r.summary_json,m.payload_json,"
                                    +"r.source_commit,r.role,r.source_revision FROM research_matrix_snapshot_r930 a "
                                    +"JOIN r30r1_analysis_run r ON r.run_id=? JOIN r30r1_research_measure m ON m.run_id=r.run_id "
                                    +"WHERE a.matrix_hash=? AND m.measure_key=?",new String[]{MatrixTensorR30R1.researchRun(t),t.hash,"MATRIX:"+def.kind})) {
                                checks.require(q.moveToFirst(),"durable native tensor "+def.id);
                                checks.equal(t.hash,StatsR27.sha256(q.getString(0)),"tensor hash "+def.id);
                                checks.equal(q.getString(3),q.getString(4),"run/measure original "+def.id);
                                checks.equal(t.hash,((Map<?,?>)JsonR27.parse(q.getString(3))).get("matrixHash"),"run binds native hash");
                                checks.equal(dataset,q.getString(2),"matrix dataset");
                                checks.equal(BuildConfig.SOURCE_COMMIT_R26,q.getString(5),"matrix source");
                                checks.equal(pin.revision,q.getLong(7),"pinned matrix revision");
                                Map<?,?> payload=(Map<?,?>)JsonR27.parse(q.getString(0));
                                row.put("rows",((List<?>)payload.get("rows")).size());
                                row.put("columns",((List<?>)payload.get("columns")).size());
                                row.put("hash",t.hash);row.put("role",q.getString(6));row.put("inputHash",t.inputHash);
                                checks.require(!q.moveToNext(),"idempotent original "+def.id);
                            }
                        } else checks.require(!outcome.reason.isEmpty(),"missing input has local reason "+def.id);
                        ordinary.put(def.id,row);
                    }
                    MatrixResearchR30R1.OutcomeR31 absent=MatrixResearchR30R1.produceOrdinary("STUDENT_ERROR",eval,
                            java.util.Collections.emptyList(),pin.revision,read,null);
                    checks.equal(MatrixResearchR30R1.StatusR31.WAITING_STUDENT,absent.status,"missing student isolated");
                    checks.record("missingStudent",absent.reason);
                }
                checks.equal(18,ordinary.size(),"ordinary matrix ID count");
                try(Cursor q=read.rawQuery("SELECT a.matrix_hash,a.payload_json,a.analysis_run_id,r.summary_json FROM research_matrix_snapshot_r930 a "
                        +"JOIN r30r1_analysis_run r ON a.analysis_run_id=r.run_id WHERE a.kind='COUNTERFACTUAL' AND a.bundle_hash=? AND r.role='SELECT'",
                        new String[]{dataset})){
                    checks.require(q.moveToFirst(),"completed component-removal replay committed its original matrix");
                    String hash=q.getString(0),payload=q.getString(1);
                    checks.equal(hash,StatsR27.sha256(payload),"counterfactual payload SHA");
                    Map<?,?> original=(Map<?,?>)JsonR27.parse(q.getString(3));
                    checks.require(original.get("counterfactualHash") instanceof String,"parent run names its counterfactual");
                    checks.record("counterfactual",Map.of("matrixHash",hash,"analysisRun",q.getString(2),
                            "childHash",original.get("counterfactualHash")));
                }
                checks.record("ordinary",ordinary);checks.record("views",views);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",dataset,"original chronological synthetic replay");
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
                ensureLifecycle(store);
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
        submitCostRecord(queue,"RESEARCH_STUDY_COST_ATTEMPT",open);
        ResearchWriteQueueR27.Batch measured=new ResearchWriteQueueR27.Batch();
        attempt.startClock();
        boolean finished=false;
        try {
            if(!computed) throw new IllegalArgumentException("B08_REJECTED_OPERATOR_INPUT");
            if(busy) {
                long stop=SystemClock.currentThreadTimeMillis()+65;
                while(SystemClock.currentThreadTimeMillis()<stop) Math.hypot(stop,SystemClock.elapsedRealtime());
            } else SystemClock.sleep(200);
            finished=true;
        } catch(IllegalArgumentException failure) {
            if(computed || !"B08_REJECTED_OPERATOR_INPUT".equals(failure.getMessage()))throw failure;
        } finally {attempt.finish(measured,finished);}
        submitCostRecord(queue,"RESEARCH_STUDY_COST_MEASURED",measured);
        if(computed) {
            ResearchWriteQueueR27.Batch checkpoint=new ResearchWriteQueueR27.Batch();
            attempt.commitWithCheckpoint(checkpoint);
            submitCostRecord(queue,"RESEARCH_STUDY",checkpoint);
        }
    }

    private static void submitCostRecord(ResearchWriteQueueR27 queue,String operation,ResearchWriteQueueR27.Batch batch) {
        // A concurrent writer can decline admission before COMMIT. Retry that same
        // attempt/checkpoint without opening a new measurement or resampling its clock.
        long deadline=SystemClock.elapsedRealtime()+20000;
        do {
            if(queue.submit(operation,batch,()->false))return;
            SystemClock.sleep(25);
        } while(SystemClock.elapsedRealtime()<deadline);
        throw new AssertionError("Timed out waiting for original writer admission: "+operation);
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
        ListView longPage=(ListView)R30RepairChartsAndroidTest.field(page,"longPage");
        long deadline=SystemClock.elapsedRealtime()+20000;
        while(SystemClock.elapsedRealtime()<deadline) {
            AtomicReference<List<String>> value=new AtomicReference<>();
            ui.runOnMainSync(() -> {
                ListAdapter adapter = longPage.getVisibility() == View.VISIBLE ? longPage.getAdapter() : null;
                if (adapter == null) {
                    value.set(Collections.singletonList(contents.getText().toString()));
                    return;
                }
                List<String> sections = new ArrayList<>();
                for (int i = 0; i < adapter.getCount(); i++) sections.add((String) adapter.getItem(i));
                value.set(sections);
            });
            List<String> sections=value.get();
            String text=String.join("",sections);
            if(text.startsWith("{")) {
                Map<?,?> actual=(Map<?,?>)JsonR27.parse(text);
                if(((Number)actual.get("offset")).longValue()==offset &&
                        role.equals(((Map<?,?>)actual.get("filters")).get("role"))) {
                    if(total!=null) assertEquals(total.longValue(),((Number)actual.get("totalMatchingRows")).longValue());
                    for (Object row : (List<?>)actual.get("rows")) {
                        Map<?,?> fields = (Map<?,?>) row;
                        assertEquals(fields.get("contract_hash"), StatsR27.sha256((String)fields.get("summary_json")));
                    }
                    Map<Object,Object> envelope=new LinkedHashMap<>(actual);
                    Object digest=envelope.remove("receiptSha256");
                    assertEquals(digest,StatsR27.sha256(JsonR27.write(envelope)));
                    assertEquals(text,JsonR27.write(actual));
                    int maximumSection=0;
                    for (String section : sections) {
                        maximumSection=Math.max(maximumSection,section.length());
                        assertFalse(Character.isLowSurrogate(section.charAt(0)));
                        assertFalse(Character.isHighSurrogate(section.charAt(section.length()-1)));
                    }
                    assertTrue("bounded input to each selectable TextView", maximumSection<=2048);
                    if (sections.size()>1) {
                        verifyDisplayedSection(ui,longPage,0,sections.get(0));
                        int last=sections.size()-1;
                        verifyDisplayedSection(ui,longPage,last,sections.get(last));
                    }
                    Map<String,Object> result=new LinkedHashMap<>();
                    for(String key:Arrays.asList("id","offset","nextOffset","shown","hasMore","status","reason",
                            "totalMatchingRows","totalRetained","currentSourceRows","returnedRows","pageScope","paginationConsistency","filterHash","readSourceVersion"))
                        result.put(key,actual.get(key));
                    result.put("role",role);
                    result.put("textSections",sections.size());
                    result.put("maxSectionChars",maximumSection);
                    result.put("pageTextSha256",StatsR27.sha256(text));
                    return result;
                }
            }
            SystemClock.sleep(40);
        }
        throw new AssertionError("Missing actual page at "+offset+" for "+role);
    }

    private static void verifyDisplayedSection(Instrumentation ui,ListView page,int position,String expected) {
        ui.runOnMainSync(() -> page.setSelection(position));
        long deadline = SystemClock.elapsedRealtime() + 5000;
        while (SystemClock.elapsedRealtime() < deadline) {
            AtomicBoolean displayed = new AtomicBoolean();
            ui.waitForIdleSync();
            ui.runOnMainSync(() -> {
                if (page.isLayoutRequested()) return;
                int childIndex = position - page.getFirstVisiblePosition();
                if (childIndex < 0 || childIndex >= page.getChildCount()) return;
                TextView section = (TextView) page.getChildAt(childIndex);
                assertEquals(expected, section.getText().toString());
                assertTrue("each section still supports text selection", section.isTextSelectable());
                displayed.set(true);
            });
            if (displayed.get()) return;
            SystemClock.sleep(40);
        }
        throw new AssertionError("Section did not scroll into view: " + position);
    }
}
