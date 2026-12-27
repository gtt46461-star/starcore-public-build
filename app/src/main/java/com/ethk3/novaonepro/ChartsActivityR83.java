package com.ethk3.novaonepro;

import android.app.Activity;
import com.ethk3.novaonepro.strategyv2.ObservationTrailR24;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.OperationCanceledException;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** 走势图表: K-line, trend, calibration, algorithm, iteration and learning charts on one page. */
// Native programmatic Chinese diagnostic UI: status lines join fixed labels with exact values.
@android.annotation.SuppressLint("SetTextI18n")
public final class ChartsActivityR83 extends Activity {
    private static final long READ_TIMEOUT_MS = 15000L;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService controls = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout charts;
    private TextView status;
    private ResearchProgressR24.Snapshot run;
    private boolean dataOnly;
    private InputReadinessR24 arrivals;
    private ObservationTrailR24 trail;
    private ObservationTrailR24 readTrail(SQLiteDatabase db,CancellationSignal request){
        try{
            return ChartPageReadR34.read(request,ui,1800,s->FormulaReadR24.snapshot(db,s,()->
                    ObservationTrailR24.read(db,s)));
        }catch(RuntimeException problem){
            request.throwIfCanceled();
            return ObservationTrailR24.unavailable(problem);
        }
    }
    private int oldGraphs;
    private final Map<String,Boolean> visibleGraphs=new LinkedHashMap<>();
    private void controls(LinearLayout card){
        if(run!=null){
            TextView heading=text("公式创造与训练",17,FormulaPlotR24.AQUA);
            heading.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(heading);
            TextView progress=text(run.top(),14,ink);
            progress.setTag("charts_progress_r24");card.addView(progress);
            if(arrivals!=null&&arrivals.size>0&&run.samples.isEmpty())
                ResearchRunCardR24.arrivals(card,arrivals);
            ObservationBandR24.add(card,trail);
            ResearchRunCardR24.preview(card,run,2);
        }
        LinearLayout controls=new LinearLayout(this);
        Button open=new Button(this);
        open.setText("查看训练明细");
        open.setOnClickListener(v->ResearchRunCardR24.open(this));
        ResearchRunCardR24.action(controls,open,true);
        Button filter=new Button(this);
        filter.setText(dataOnly?"显示全部图表":"只看有数据的图");
        filter.setOnClickListener(v->{
            dataOnly=!dataOnly;
            filter.setText(dataOnly?"显示全部图表":"只看有数据的图");
            ResearchRunCardR24.button(filter,dataOnly);
            for(int j=0;j<charts.getChildCount();j++)filter(charts.getChildAt(j));
        });
        ResearchRunCardR24.action(controls,filter,true);
        ResearchRunCardR24.button(filter,dataOnly);
        card.addView(controls);
    }
    private void filter(android.view.View card){
        String id=String.valueOf(card.getTag());
        boolean hide=dataOnly&&Boolean.FALSE.equals(visibleGraphs.get(id))&&!"status".equals(id);
        card.setVisibility(hide?android.view.View.GONE:android.view.View.VISIBLE);
    }
    private int drawablePanels;
    private TextView actionStatus;
    private Future<?> future;
    private final java.util.concurrent.atomic.AtomicBoolean historyImportBusyR31 = new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicBoolean historyImportCancelledR31 = new java.util.concurrent.atomic.AtomicBoolean();
    private volatile Thread historyImportThreadR31;
    private CancellationSignal pending;
    private GenerationDialogR24 history;
    private android.app.AlertDialog coverage,chartGuide;
    private long generation;
    private ChartVisitsR24.Page observations;
    private final int ink = Color.rgb(229, 239, 250), muted = Color.rgb(165, 184, 205);

    private static final String BROWSE_STATE="r24_charts_browse";
    private int browsePosition;
    private Button browseButton;
    private android.app.AlertDialog chooser;

    private String browseLabel(){
        return browsePosition==0?"位置 · 自动":"浏览 · 第"+browsePosition+"位";
    }
    private void choosePosition(){
        if(isFinishing()||isDestroyed()||chooser!=null)return;
        String[] names=new String[11];
        names[0]="自动 · 最近有效预测位置";
        for(int p=1;p<=10;p++)names[p]="浏览第 "+p+" 位";
        chooser=new android.app.AlertDialog.Builder(this)
                .setTitle("浏览位置 · 仅影响开奖走势")
                .setSingleChoiceItems(names,browsePosition,(dialog,which)->{
                    dialog.dismiss();
                    if(which==browsePosition||isFinishing()||isDestroyed())return;
                    browsePosition=which;
                    browseButton.setText(browseLabel());
                    // Remove the previous position before advertising the next
                    // one, even when the following source read fails.
                    charts.removeAllViews();
                    drawablePanels=0;
                    load();
                })
                .setNegativeButton("取消",null).create();
        chooser.setOnDismissListener(dialog->{if(dialog==chooser)chooser=null;});
        chooser.show();
    }

    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putInt(BROWSE_STATE,browsePosition);
    }

    private void openCoverageR24(){
        if(coverage!=null)coverage.dismiss();
        CancellationSignal signal=new CancellationSignal();
        TextView body=text("正在核对留存记录和子代采用回执…",14,ink);
        body.setTextIsSelectable(true);
        body.setLineSpacing(dp(4),1);
        body.setPadding(dp(16),dp(12),dp(16),dp(18));
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(19,34,53));
        scroll.addView(body);
        coverage=new android.app.AlertDialog.Builder(this).setTitle("运行记录 · 按需只读查询")
                .setView(scroll).setPositiveButton("关闭",null).create();
        coverage.setOnDismissListener(d->signal.cancel());coverage.show();
        java.io.File source=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
        worker.submit(()->{
            try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),source,signal);
                android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(
                    source.getAbsolutePath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
                String results=ChartPageReadR34.read(signal,ui,15000,
                        local->com.ethk3.novaonepro.strategyv2.CapabilityBookR24.read(db,local));
                ui.post(()->{if(!signal.isCanceled())body.setText(results);});
            }catch(Exception unavailable){
                String reason="本次记录无法完整读取，请重新打开。"+unavailable.getClass().getSimpleName();
                ui.post(()->{if(!signal.isCanceled())body.setText(reason);});
            }
        });
    }

    private int dp(float n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, int size, int color) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setPadding(dp(10), dp(6), dp(10), dp(6));
        return v;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(11, 23, 39));
        root.setPadding(dp(10), dp(8), dp(10), dp(4));
        ChartViewportR24 tools=new ChartViewportR24(this);
        LinearLayout top=tools.row();
        tools.title(top,"走势图表",
                "全部来自已提交的真实开奖、赛前冻结预测与结算记录；无数据的图显示原因，不补零。点图可看具体数值。"
                +"\n\n公式统计可分别查看历史筛选、逐期观察、模型观察和正式出手。各自的分母单独计算。",1.36f);
        tools.command(top,"刷新图表",1,v->load());
        tools.command(top,"R27 工具",1,v->toolsR27())
                .setContentDescription("R27 工具：导入历史CSV / 旧研究链开关 / 重试隔离任务");
        LinearLayout links=tools.row();
        if(state!=null){
            int saved=state.getInt(BROWSE_STATE,0);
            if(saved>0&&saved<=10)browsePosition=saved;
        }
        browseButton=tools.command(links,browseLabel(),.92f,v->choosePosition());
        browseButton.setTag("r24_browse_position");
        tools.command(links,"公式统计 · 胜率与盈亏",1.15f,
                v->startActivity(new android.content.Intent(this,FormulaStatisticsActivityR24.class)));
        tools.command(links,"研究工作台 · 18图",1,
                v->startActivity(new android.content.Intent(this,ResearchWorkbenchActivityR30R1.class)));
        actionStatus=text("",13,muted);
        actionStatus.setVisibility(android.view.View.GONE);
        tools.status(actionStatus);
        status=text("正在读取……",13,muted);
        tools.status(status);
        charts=new LinearLayout(this);
        charts.setOrientation(LinearLayout.VERTICAL);
        tools.attach(root,charts);
        setContentView(root);
    }

    @Override
    protected void onStart() {
        super.onStart();
        load();
    }

    @Override
    protected void onStop() {
        generation++;
        if(chooser!=null){chooser.dismiss();chooser=null;}
        if(chartGuide!=null){chartGuide.dismiss();chartGuide=null;}
        if(history!=null){history.close();history=null;}
        if(coverage!=null){coverage.dismiss();coverage=null;}
        if(observations!=null)observations.retire();
        if (pending != null) pending.cancel();
        if (future != null) future.cancel(true);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        historyImportCancelledR31.set(true);
        Thread importer = historyImportThreadR31;
        if (importer != null) importer.interrupt();
        controls.shutdownNow();
        worker.shutdownNow();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void load() {
        if (pending != null) pending.cancel();
        if (future != null) future.cancel(true);
        final CancellationSignal cancel = new CancellationSignal();
        pending = cancel;
        final long epoch = ++generation;
        final int browse=browsePosition;
        if(observations!=null)observations.retire();
        final ChartVisitsR24.Page session=observations=new ChartVisitsR24.Page(this,"statistics");
        status.setText("正在后台读取图表数据……");
        final File file = getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
        future = worker.submit(() -> {
            try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); }
            catch (SecurityException ignored) { }
            long started = android.os.SystemClock.elapsedRealtime();
            List<String> ids = ChartsRepositoryR27.panelIdsR31();
            try {
                if (!file.isFile()) throw new IllegalStateException("数据库尚未建立");
                try (SourceReadLeaseR82 lease = SourceReadLeaseR82.acquire(getApplicationContext(), file, cancel);
                     SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY)) {
                    ChartsRepositoryR27.Page page = new ChartsRepositoryR27.Page(db,browse);
                    ResearchProgressR24.Snapshot observed=ResearchRunCardR24.read(getApplicationContext(),db,cancel,ui);
                    ObservationTrailR24 localTrail=readTrail(db,cancel);
                    InputReadinessR24 localArrivals=observed.samples.isEmpty()&&observed.problem.isEmpty()?
                            InputReadinessR24.read(db,cancel):null;
                    int count = 0;
                    int timeouts = 0;
                    for (String id : ids) {
                        ChartRegistryR31.Entry source = ChartRegistryR31.find(id);
                        Panel timedOut = new Panel("charts", id, "STATUS", source.sourceOwner, "",
                                "本图读取超时，可点刷新重试。", "READ_TIMEOUT", null, null);
                        Panel panel = ChartPageReadR34.panel(cancel, ui, READ_TIMEOUT_MS,
                                item -> page.read(id, item), timedOut);
                        if ("READ_TIMEOUT".equals(panel.status)) timeouts++;
                        final int n = ++count, late = timeouts;
                        String signature=ChartVisitsR24.digest(panel);
                        Map<String,Object> pageInfo=new LinkedHashMap<>(page.observation);
                        ui.post(() -> {
                            if (epoch != generation || isFinishing()) return;
                            if (n == 1) {
                                charts.removeAllViews();
                                drawablePanels = 0;oldGraphs=0;arrivals=localArrivals;run=observed;trail=localTrail;visibleGraphs.clear();
                            }
                            try {
                                addPanel(id,panel,session,signature,pageInfo,-1);
                                if (panel.canDraw()) {
                                drawablePanels++;
                                if("HISTORICAL_FRAME".equals(panel.status))oldGraphs++;
                            }
                            }
                            catch (RuntimeException failure) {
                                charts.addView(text(panel.title + " 本图显示失败 " + failure.getClass().getSimpleName(), 13, muted));
                            }
                            status.setText("已读取 " + n + "/" + ids.size() + " 张图，可绘 " + drawablePanels + " 张"+(oldGraphs>0?"（历史缓存 "+oldGraphs+" 张）":"")+"，读取超时 " + late + " 张。");
                        });
                    }
                }
                recordLoadR27(android.os.SystemClock.elapsedRealtime() - started);
            } catch (OperationCanceledException stopped) {
                // The owner retired this request on refresh, backgrounding or source replacement.
                showLoadError(epoch, "本次读取已取消，可点刷新重试。");
            } catch (OutOfMemoryError pressure) {
                showLoadError(epoch, "可用运行内存不足，已完成的图表可继续查看。");
            } catch (RuntimeException | java.io.IOException failure) {
                showLoadError(epoch, "读取失败 " + DatabaseCoordinator.describeCauseChain(failure, 600));
            }
        });
    }

    private void showLoadError(long epoch, String reason) {
        ui.post(() -> {
            if (epoch == generation && !isFinishing()) status.setText(reason);
        });
    }

    private void addPanel(String id,Panel panel,ChartVisitsR24.Page session,String signature,
            Map<String,Object> pageInfo,int position) {
        {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setTag(id);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.rgb(19, 34, 53));
            bg.setCornerRadius(dp(12));
            card.setBackground(bg);
            if("status".equals(id))controls(card);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.bottomMargin = dp(10);
            TextView head = text(panel.title, 16, ink);
            head.setTypeface(null, Typeface.BOLD);
            ChartHeadingR17.attach(head, id, panel);
            card.addView(head);
            String scope=pageInfo.containsKey("browsePosition")?"手选浏览第"+pageInfo.get("browsePosition")+"位 · ":"";
            card.addView(text(scope + panel.window + (panel.reasonCode.isEmpty()?"":" · "+statusText(panel.status)), 13, muted));
            if (panel.canDraw()){
                String original=ChartVisitsR24.original(id,pageInfo);
                card.addView(ChartMountR24.create(this,panel,frame->session.observe(id,signature,original,frame)));
            }
            else if (!"status".equals(id)){
                String why=id.startsWith("p01_")?"等待训练、留出或逐期结算结果。":
                        id.startsWith("p02_")||id.startsWith("p03_")?"等待整代结果写入，可在顶部查看训练进度。":
                        "数据更新后可点刷新图表重读。";
                card.addView(text("暂无可绘数据 · "+why,13,muted));
            }
            if("status".equals(id))card.addView(text(panel.note,13,muted));
            else if("HISTORICAL_FRAME".equals(panel.status)&&panel.note!=null){
                int cut=panel.note.lastIndexOf("历史缓存截至 ");
                if(cut>=0)card.addView(text(panel.note.substring(cut),12,muted));
            }
            TextView info=text("图表说明与数据来源  ›",13,Color.rgb(108,226,211));
            info.setMinHeight(dp(48));info.setGravity(android.view.Gravity.CENTER_VERTICAL);
            info.setFocusable(true);
            info.setOnClickListener(v->{
                if(chartGuide!=null)chartGuide.dismiss();
                chartGuide=new android.app.AlertDialog.Builder(this)
                    .setTitle(panel.title)
                    .setMessage(panel.note+"\n\n"+panel.source+"\n"+panel.status+"  "+panel.reasonCode)
                    .setPositiveButton("关闭",null).show();
            });
            card.addView(info);
            if("r83_algorithm_all".equals(id)||"r83_best_curve".equals(id)){
                Button formal=new Button(this);
                formal.setText("单独核查正式出手与结算原件");
                formal.setOnClickListener(v->startActivity(new android.content.Intent(this,FormulaStatisticsActivityR24.class)
                        .putExtra("openFormalAccount",true)));
                ResearchRunCardR24.action(card,formal,false);
            }
            if("p16_capability_coverage_r30".equals(id)){
                Button records=new Button(this);records.setText("查看每个家族、专家、模型与矩阵的运行记录");
                records.setOnClickListener(v->openCoverageR24());
                ResearchRunCardR24.action(card,records,false);
            }
            for(GenerationDialogR24.Source source:GenerationDialogR24.Source.actions(id)){
                Button originals=new Button(this);originals.setText(source.button);
                originals.setOnClickListener(v->{
                    if(history!=null)history.close();
                    history=new GenerationDialogR24(this,ui,worker,source);
                });
                ResearchRunCardR24.action(card,originals,false);
            }
            int count=pageInfo.get("pageCount") instanceof Number?((Number)pageInfo.get("pageCount")).intValue():1;
            int index=pageInfo.get("pageIndex") instanceof Number?((Number)pageInfo.get("pageIndex")).intValue():0;
            boolean error=panel.status.startsWith("READ_")||panel.status.startsWith("WAITING_");
            if(count>1||error){
                LinearLayout actions=new LinearLayout(this);
                card.addView(actions);
                if(count>1&&!error){
                    String anchor=String.valueOf(pageInfo.get("payloadSha256"));
                    for(int step:new int[]{-1,1}){
                        Button arrow=new Button(this);
                        arrow.setText(step<0?"上一页":"下一页");
                        arrow.setEnabled(index+step>=0&&index+step<count);
                        arrow.setOnClickListener(v->turnPage(card,id,session,index+step,anchor,panel.canDraw()));
                        ResearchRunCardR24.action(actions,arrow,true);
                    }
                }
                Button refresh=new Button(this);
                refresh.setText(error?"重试本图":"重读首页");
                refresh.setOnClickListener(v->turnPage(card,id,session,0,null,panel.canDraw()));
                ResearchRunCardR24.action(actions,refresh,true);
            }
            visibleGraphs.put(id,panel.canDraw());filter(card);
            if(position<0)charts.addView(card,params);
            else{
                charts.removeViewAt(position);
                charts.addView(card,position,params);
            }
        }
    }

    private void turnPage(LinearLayout card,String id,ChartVisitsR24.Page session,
            int target,String anchor,boolean wasDrawable){
        if(session!=observations||pending==null||pending.isCanceled()||card.getParent()!=charts||!card.isEnabled())return;
        final long request=generation;
        final int browse=browsePosition;
        CancellationSignal cancel=pending;
        card.setEnabled(false);
        status.setText("正在单独重读 "+id+"，保留其余图表。");
        worker.submit(()->{
            Map<String,Object> info=new LinkedHashMap<>();
            File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
            try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,cancel);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                Panel p=ChartPageReadR34.read(cancel,ui,READ_TIMEOUT_MS,local->{
                    if(anchor!=null)return ChartsRepositoryR27.cached(db,local,id,info,target,anchor);
                    ChartsRepositoryR27.Page reload=new ChartsRepositoryR27.Page(db,browse);
                    Panel fresh=reload.read(id,local);
                    info.putAll(reload.observation);return fresh;
                });
                String signature=ChartVisitsR24.digest(p);
                ui.post(()->{
                    if(request!=generation||cancel.isCanceled()||session!=observations||isFinishing())return;
                    int position=charts.indexOfChild(card);
                    if(position<0)return;
                    card.setEnabled(true);
                    if(anchor!=null&&p.status.startsWith("READ_")){
                        status.setText("源清单已变化或页面不完整，保留上一页。可点重读首页。");return;
                    }
                    try{
                        addPanel(id,p,session,signature,info,position);
                        if(wasDrawable!=p.canDraw())drawablePanels+=p.canDraw()?1:-1;
                        status.setText(id+" · "+p.window+" · 本次可绘 "+drawablePanels+" 张");
                    }catch(RuntimeException failed){status.setText("显示失败，点重读首页。");}
                });
            }catch(RuntimeException|java.io.IOException unavailable){
                ui.post(()->{
                    if(request==generation&&!cancel.isCanceled()&&card.getParent()==charts){
                        card.setEnabled(true);status.setText("本图读取失败或超时，点重试。");
                    }
                });
            }
        });
    }

    private static final int IMPORT_CSV_R27 = 27018;
    private void showActionStatus(String message) {
        actionStatus.setVisibility(android.view.View.VISIBLE);
        actionStatus.setText(message);
        actionStatus.post(()->{
            if(actionStatus.isAttachedToWindow())actionStatus.requestRectangleOnScreen(
                    new android.graphics.Rect(0,0,actionStatus.getWidth(),dp(36)),true);
        });
    }

    private void toolsR27() {
        controls.submit(() -> {
            DbStore store = new DbStore(getApplicationContext());
            final String legacyToken;
            try{legacyToken=ResearchLearningContinuityR912.switchToken(store.readable());}
            catch(RuntimeException e){
                ui.post(()->{if(!isFinishing()&&!isDestroyed())showActionStatus("未能读取研究开关，请稍后重试。");});
                return;
            }
            String legacy=legacyToken.startsWith("0|")?"0":"1";
            // R27.2: the device crashed here (BadTokenException) when the page closed before the read returned.
            ui.post(() -> { if (isFinishing() || isDestroyed()) return; new android.app.AlertDialog.Builder(this).setTitle("R27 工具")
                    .setItems(new String[] {"导入历史CSV（与库内同期逐期比对，冲突不导入）", "旧R9xx研究链并行：" + ("0".equals(legacy) ? "已关闭（点此重新开启）" : "开启中（并行观察≥1440期后再关闭）"), "重试全部已隔离（QUARANTINED）的研究任务", "恢复未完成历史CSV（使用已保存的原始输入）"}, (d, which) -> {
                        if (which == 0) { android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT); i.addCategory(android.content.Intent.CATEGORY_OPENABLE); i.setType("*/*"); startActivityForResult(i, IMPORT_CSV_R27); }
                        else if (which == 1) controls.submit(() -> {
                            String result=LegacyHandoffR24.request(store,legacyToken);
                            ui.post(()->{if(!isFinishing()&&!isDestroyed())showActionStatus(result);});
                        });
                        else if (which == 2) controls.submit(() -> { int n = com.ethk3.novaonepro.strategyv2.HistoryImportR27.retryQuarantined(store); ui.post(() -> showActionStatus("已重置隔离任务：" + n + "个")); });
                        else startHistoryImportR31(null);
                    }).show(); });
        });
    }

    @Override
    protected void onActivityResult(int request, int result, android.content.Intent data) {
        super.onActivityResult(request, result, data);
        if (request != IMPORT_CSV_R27 || result != RESULT_OK || data == null || data.getData() == null) return;
        startHistoryImportR31(data.getData());
    }

    private void startHistoryImportR31(final android.net.Uri uri) {
        if (!historyImportBusyR31.compareAndSet(false, true)) {
            showActionStatus("已有历史CSV导入正在退出或推进，请等待实际任务结束。");
            return;
        }
        historyImportCancelledR31.set(false);
        showActionStatus("正在比对并导入历史CSV……");
        Thread importer = new Thread(() -> {
            String message;
            DbStore store = null;
            try {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                store = new DbStore(getApplicationContext());
                if (uri == null) {
                    String job = com.ethk3.novaonepro.strategyv2.HistoryImportR27.pendingJobIdR31(store);
                    message = job == null ? "没有未完成的历史CSV任务。" : com.ethk3.novaonepro.strategyv2.HistoryImportR27.resumeSavedR31(store, job, historyImportCancelledR31::get);
                } else try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    message = com.ethk3.novaonepro.strategyv2.HistoryImportR27.importCsv(store, in, historyImportCancelledR31::get);
                }
            } catch (Exception e) { message = "导入需核查或恢复：" + e.getClass().getSimpleName() + ":" + e.getMessage() + "；可恢复已保存CSV，或重新选择同一文件（已完成任务不会重复发布）。"; }
            finally {
                if (store != null) store.close();
                historyImportThreadR31 = null;
                historyImportBusyR31.set(false); // Real exit, never Future.cancel() as resource-release proof.
            }
            final String m = message; ui.post(() -> { if (!isFinishing() && !isDestroyed()) showActionStatus(m); });
        }, "r31-history-csv");
        historyImportThreadR31 = importer;
        importer.start();
    }

    // R27-053 UI chapter: chart first-screen load times (P95 target ≤ 300 ms when reading the R27 cache).
    private static final java.util.ArrayDeque<Long> LOAD_MS_R27 = new java.util.ArrayDeque<>();
    private void recordLoadR27(long cost) {
        String summary;
        synchronized (LOAD_MS_R27) {
            LOAD_MS_R27.addLast(cost); while (LOAD_MS_R27.size() > 50) LOAD_MS_R27.removeFirst();
            List<Long> sorted = new java.util.ArrayList<>(LOAD_MS_R27); java.util.Collections.sort(sorted);
            summary = "n=" + sorted.size() + ",p95Ms=" + sorted.get(Math.max(0, (int) Math.ceil(sorted.size() * 0.95) - 1)) + ",lastMs=" + cost + ",at=" + System.currentTimeMillis();
        }
        try { new DbStore(getApplicationContext()).setState("r27_ui_chart_load", summary); } catch (RuntimeException ignored) { /* telemetry only */ }
    }

    private static String statusText(String status) {
        if (status.startsWith("EMPTY_NEEDS_20")) return "需要至少20次已结算样本";
        if (status.startsWith("EMPTY_NEEDS_SETTLED_ACTIONS")) return "等待出手结算";
        if (status.startsWith("EMPTY_NEEDS_SETTLED_P")) return "等待带概率的已结算预测";
        if (status.equals("READ_TIMEOUT")) return "读取超时";
        if (status.equals("EMPTY_ALLOWED_ZERO")) return "已核对历史表为空，当前正式资格未知";
        if (status.startsWith("EMPTY")) return "暂无数据，随运行自动积累";
        if (status.equals("READ_ERROR")) return "读取失败";
        if (status.equals("INSUFFICIENT")) return "当前样本不足";
        if (status.equals("HISTORICAL_FRAME")) return "上次保存的历史数据";
        if (status.equals("WAITING_ANALYSIS")) return "等待分析结果";
        return status;
    }
}
