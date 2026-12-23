package com.ethk3.novaonepro;

import android.app.Activity;
import com.ethk3.novaonepro.strategyv2.DiscoverySummaryR24;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.*;
import static com.ethk3.novaonepro.FormulaPlotR24.*;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain;

/** Separate display-only view. No registration, activation, export or trading APIs. */
public final class FormulaStatisticsActivityR24 extends Activity {
    private final ExecutorService reads=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private CancellationSignal cancel;
    private Future<?> work;
    private int epoch,selected=-1,listSelection;
    private boolean explicitSelection;
    private long ceiling=-1;
    private Domain domain=Domain.OBSERVE;
    private boolean money;
    private String after="",only="",earlier="";
    private ArrayList<String> pages=new ArrayList<>(),windows=new ArrayList<>();
    private LinearLayout body,domains,comparison;
    private ScrollView scroll;
    private FormulaAccountsR24.Page page;
    private TextView detail,headline,recipe,identifiers,learningSource;
    private Button sourceButton,entryDetail,positionsButton;
    private String focusPosition="";
    private ResearchProgressR24.Snapshot progress;
    private boolean showTasks,recent=true,boundRecent,fieldOnly;
    private TextView stale;
    private boolean viewingDetails(){
        for(String tag:new String[]{ObservationBandR24.OPEN,"formula_input_panel_r24"}){
            View panel=body.findViewWithTag(tag);
            if(panel!=null&&panel.getVisibility()==View.VISIBLE)return true;
        }
        View drafts=body.findViewWithTag(DraftPanelR24.OPEN);
        if(drafts!=null&&drafts.getVisibility()==View.VISIBLE)return true;
        if(showTasks||comparison!=null&&comparison.getVisibility()==View.VISIBLE||discoveryRead!=null||stabilityRead!=null||
                identifiers!=null&&identifiers.getVisibility()==View.VISIBLE)return true;
        View network=body.findViewWithTag("network_detail_r24");
        View recentNetwork=body.findViewWithTag("network_newer_r24");
        if(network!=null&&network.getVisibility()==View.VISIBLE||recentNetwork!=null&&recentNetwork.isEnabled())return true;
        View newer=body.findViewWithTag("training_newer_r24");
        if(newer!=null&&newer.isEnabled())return true;
        for(int i=0;i<4;i++){
            View sites=body.findViewWithTag("training_sites_panel_"+i);
            if(sites!=null&&sites.getVisibility()==View.VISIBLE)return true;
            View open=body.findViewWithTag("training_expression_"+i);
            if(open!=null&&open.getVisibility()==View.VISIBLE)return true;
        }
        return false;
    }
    private final Runnable refreshSummary=new Runnable(){
        @Override public void run(){
            if(isFinishing()||isDestroyed()||!only.isEmpty()||!after.isEmpty())return;
            if(page!=null&&viewingDetails()){
                ui.postDelayed(this,5000);
                return;
            }
            load(page!=null);
        }
    };
    private LinearLayout recipeRow;
    private Button recipeButton;
    private CancellationSignal recipeRead;
    private final List<TextView> choices=new ArrayList<>();
    private int dp(float d){return Math.round(d*getResources().getDisplayMetrics().density);}
    private LinearLayout stack(int orientation){
        LinearLayout view=new LinearLayout(this);view.setOrientation(orientation);return view;
    }
    private TextView line(LinearLayout container,String value,int size,int color){
        TextView v=new TextView(this);v.setText(value);v.setTextColor(color);v.setTextSize(size);
        v.setPadding(dp(5),dp(6),dp(5),dp(6));v.setLineSpacing(dp(2),1);
        container.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;
    }
    private GradientDrawable background(int color){
        GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(dp(9));return shape;
    }
    private Button button(LinearLayout container,String label,boolean active,Runnable listener){
        return button(container,label,active,v->listener.run());
    }
    private Button button(LinearLayout container,String label,boolean active,View.OnClickListener listener){
        Button b=new Button(this);b.setText(label);ResearchRunCardR24.button(b,active);
        b.setPadding(dp(3),dp(5),dp(3),dp(5));
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
        p.setMargins(dp(3),dp(3),dp(3),dp(3));container.addView(b,p);return b;
    }
    private LinearLayout row(LinearLayout in){
        LinearLayout view=stack(LinearLayout.HORIZONTAL);in.addView(view,new LinearLayout.LayoutParams(-1,-2));return view;
    }
    // Keep role names intact at the actual system font scale. A second row
    // preserves text size and touch targets in narrow or split-screen windows.
    private void domains(int width){
        int widest=0;
        Button measure=new Button(this);
        measure.setTextSize(14);measure.setAllCaps(false);
        for(Domain d:Domain.values())
            widest=Math.max(widest,(int)Math.ceil(measure.getPaint().measureText(d.label)));
        int columns=(widest+dp(16))*4<=width?4:2;
        if(domains.getChildCount()>0&&Integer.valueOf(columns).equals(domains.getTag()))return;
        domains.removeAllViews();domains.setTag(columns);
        LinearLayout bar=null;int index=0;
        for(Domain d:Domain.values()){
            if(index++%columns==0)bar=row(domains);
            button(bar,d.label,domain==d,()->reset(d)).setTag("formula_domain_"+d.name());
        }
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(state==null&&getIntent()!=null&&getIntent().getBooleanExtra("openFormalAccount",false))domain=Domain.REAL;
        if(state==null&&getIntent()!=null&&getIntent().getBooleanExtra("openTrainingR24",false))domain=Domain.SELECT;
        if(state!=null){
            domain=Domain.valueOf(state.getString("domain",domain.name()));money=state.getBoolean("money",false);
            recent=state.getBoolean("executionOrder",true);
            fieldOnly=state.getBoolean("fieldOnly",false)&&(domain==Domain.SELECT||domain==Domain.OBSERVE);
            boundRecent=state.getBoolean("executionBoundary",false);
            only=state.getString("only","");after=state.getString("after","");earlier=state.getString("earlier","");
            explicitSelection=state.getBoolean("explicitSelection",false);
            if(!only.isEmpty()&&state.getBoolean("positionFocus",false))focusPosition=only;
            listSelection=state.getInt("listSelection",0);selected=state.getInt("selected",-1);ceiling=state.getLong("ceiling",-1);
            pages=state.getStringArrayList("pages");windows=state.getStringArrayList("windows");
            if(pages==null)pages=new ArrayList<>();if(windows==null)windows=new ArrayList<>();
        }
        LinearLayout root=stack(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0b1727);
        root.setPadding(dp(10),dp(7),dp(10),dp(4));
        LinearLayout header=row(root);
        TextView heading=line(header,"公式统计",22,INK);
        heading.setTypeface(Typeface.DEFAULT_BOLD);heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setLayoutParams(new LinearLayout.LayoutParams(0,-1,2));
        button(header,"刷新",false,()->reset(domain));
        button(header,"返回",false,this::onBackPressed);
        domains=stack(LinearLayout.VERTICAL);
        domains.addOnLayoutChangeListener((v,l,t,r,b,oldL,oldT,oldR,oldB)->{
            int width=r-l;
            if(width>0&&width!=oldR-oldL)v.post(()->{
                if(!isDestroyed()&&v.getWidth()==width)domains(width);
            });
        });
        root.addView(domains,new LinearLayout.LayoutParams(-1,-2));
        stale=line(root,"",13,ROSE);
        stale.setBackground(background(CARD));stale.setTag("formula_stale_r24");
        stale.setVisibility(View.GONE);
        stale.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        scroll=new ScrollView(this);body=stack(LinearLayout.VERTICAL);scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        state.putString("domain",domain.name());state.putBoolean("money",money);
        state.putBoolean("executionOrder",recent);
        state.putBoolean("fieldOnly",fieldOnly);
        state.putBoolean("positionFocus",!only.isEmpty()&&only.equals(focusPosition));
        state.putBoolean("executionBoundary",boundRecent);
        state.putString("only",only);state.putString("after",after);state.putString("earlier",earlier);
        state.putBoolean("explicitSelection",explicitSelection);
        state.putInt("listSelection",listSelection);state.putLong("ceiling",ceiling);state.putInt("selected",selected);
        state.putStringArrayList("pages",new ArrayList<>(pages));state.putStringArrayList("windows",new ArrayList<>(windows));
    }
    @Override protected void onStart(){super.onStart();load();}
    @Override protected void onStop(){retire();super.onStop();}
    @Override protected void onDestroy(){retire();reads.shutdownNow();super.onDestroy();}
    @Override public void onBackPressed(){
        if(comparison!=null&&comparison.getVisibility()==View.VISIBLE){
            View toggle=body.findViewWithTag("formula_compare_r24");
            if(toggle!=null){toggle.performClick();return;}
        }
        if(!only.isEmpty()){only=earlier=focusPosition="";windows.clear();selected=listSelection;load();}
        else if(!pages.isEmpty())previous();
        else super.onBackPressed();
    }
    private void reset(Domain target){
        reset(target,fieldOnly);
    }
    private void reset(Domain target,boolean wantJoint){
        fieldOnly=wantJoint&&(target==Domain.SELECT||target==Domain.OBSERVE);
        domain=target;showTasks=false;explicitSelection=false;only=after=earlier=focusPosition="";pages.clear();windows.clear();
        ceiling=-1;selected=-1;load();
    }
    private void dismissRecipe(){
        if(recipeRead!=null){recipeRead.cancel();recipeRead=null;}
        if(recipe!=null){recipe.setText("");recipe.setVisibility(View.GONE);}
        if(recipeButton!=null)recipeButton.setText("查看冻结计算图");
    }
    private void showRecipe(FrozenFormulaR24.Origin origin){
        if(recipe.getVisibility()==View.VISIBLE){dismissRecipe();return;}
        recipeButton.setText("收起计算图");
        recipe.setText("正在核对该期原始输入…");recipe.setVisibility(View.VISIBLE);
        final CancellationSignal request=new CancellationSignal();
        recipeRead=request;
        final int ticket=epoch;
        final File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
        reads.submit(()->{
            if(request.isCanceled())return;
            String text;
            try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,request);
                SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                text=ChartPageReadR34.read(request,ui,10000,signal->FormulaReadR24.snapshot(db,signal,()->origin.read(db,signal)));
            }catch(OperationCanceledException stopped){
                text="计算图读取超时。可收起后重试。";
            }catch(java.io.IOException|RuntimeException unavailable){
                text="无法核对该期冻结计算图。请检查预测原件和调度快照。";
            }
            String result=text;
            ui.post(()->{
                if(ticket==epoch&&request==recipeRead&&!isFinishing())recipe.setText(result);
            });
        });
    }
    private CancellationSignal discoveryRead;
    private void cancelDiscovery(){
        if(discoveryRead!=null){discoveryRead.cancel();discoveryRead=null;}
    }
    private void discoverySection(){
        LinearLayout controls=row(body);
        TextView report=line(body,"",14,INK);
        report.setTag("formula_discovery_detail");
        report.setVisibility(View.GONE);
        report.setBackground(background(0xff14283e));
        button(controls,"查看最近三代的筛选记录",false,v->{
            Button toggle=(Button)v;
            cancelDiscovery();
            if(report.getVisibility()==View.VISIBLE){
                toggle.setText("查看最近三代的筛选记录");
                report.setText("");report.setVisibility(View.GONE);
                return;
            }
            report.setText("正在核对策略搜索记录…");report.setVisibility(View.VISIBLE);
            toggle.setText("收起筛选记录");
            final CancellationSignal request=new CancellationSignal();
            final int ticket=epoch;
            final File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
            discoveryRead=request;
            reads.submit(()->{
                if(request.isCanceled())return;
                String text;
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,request);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    text=ChartPageReadR34.read(request,ui,10000,signal->FormulaReadR24.snapshot(db,signal,()->DiscoverySummaryR24.recent(db,signal)));
                }catch(OperationCanceledException stopped){
                    text="读取超时，可收起后重试。";
                }catch(java.io.IOException|RuntimeException unavailable){
                    text="暂时无法读取筛选记录。";
                }
                String value="以下为最近三代历史研究，独立于本页盈亏和正式结算。\n\n"+text;
                ui.post(()->{
                    if(ticket==epoch&&request==discoveryRead&&!isFinishing()&&!isDestroyed())
                        report.setText(value);
                });
            });
        }).setTag("formula_discovery");
    }
    private CancellationSignal stabilityRead;
    private void cancelStability(){
        if(stabilityRead!=null)stabilityRead.cancel();
        stabilityRead=null;
    }
    private void stabilityPanel(FormulaAccountsR24.Item anchor){
        LinearLayout panel=stack(LinearLayout.VERTICAL);
        Button toggle=button(row(body),"跨页稳定性",false,()->{});
        toggle.setTag("formula_stability_toggle_r24");
        body.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        panel.setVisibility(View.GONE);
        panel.setBackground(background(CARD));
        panel.setPadding(dp(8),dp(4),dp(8),dp(8));
        toggle.setOnClickListener(v->{
            if(panel.getVisibility()==View.VISIBLE){
                cancelStability();panel.setVisibility(View.GONE);panel.removeAllViews();
                toggle.setText("跨页稳定性");return;
            }
            panel.setVisibility(View.VISIBLE);toggle.setText("收起稳定性");
            line(panel,"正在核对本页截止点及更早的记录…",14,MUTED);
            final int ticket=epoch;
            final var signal=new CancellationSignal();stabilityRead=signal;
            final File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
            final String cut=earlier;final long maximum=ceiling;
            reads.submit(()->{
                if(signal.isCanceled())return;
                FormulaStabilityR24 ready=null;
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,signal);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    ready=ChartPageReadR34.read(signal,ui,15000,request->
                            FormulaReadR24.snapshot(db,request,()->
                                    new FormulaAccountsR24(db,request).stability(anchor,maximum,cut)));
                }catch(java.io.IOException|RuntimeException changed){
                    // Never mix a stale prefix with a corrected or incomplete page.
                }
                final var verified=ready;
                ui.post(()->{
                    if(signal!=stabilityRead||ticket!=epoch||isFinishing()||isDestroyed())return;
                    panel.removeAllViews();
                    if(verified==null){
                        line(panel,"未能核对完整记录。请刷新后重试。",14,ROSE);return;
                    }
                    showStability(panel,verified);
                });
            });
        });
    }
    private void showStability(LinearLayout panel,FormulaStabilityR24 data){
        FormulaStabilityR24.Block total=data.all();
        line(panel,data.domain.label+"    截至 "+total.last,15,AQUA).setTypeface(Typeface.DEFAULT_BOLD);
        line(panel,"已核对 "+total.span+" 条，最多取本页末期及之前的 1,440 条。按同一标识的记录顺序分段，"
                +"待结、未出号和无有效预测的记录不计入命中率。",12,MUTED);
        line(panel,"范围内    "+total.ratio()+"    "+data.domain.unit+" "+
                FormulaStabilityR24.Block.amount(total.net),14,INK);
        line(panel,data.calendarProfile(),14,INK).setTag("formula_calendar_profile_r24");
        line(panel,"前后段按记录数平分。差值描述这段记录，不判定长期稳定或晋级。",12,MUTED);
        LinearLayout bar=row(panel);
        TextView info=line(panel,"",14,INK);
        info.setTextIsSelectable(true);info.setTag("formula_stability_detail_r24");
        int initial=data.preferred();
        for(int span:FormulaStabilityR24.options()){
            Button group=button(bar,Integer.toString(span),span==initial,v->{
                for(int i=0;i<bar.getChildCount();i++){
                    Button b=(Button)bar.getChildAt(i);boolean active=b==v;
                    b.setSelected(active);b.setTextColor(active?0xff052e39:INK);
                    b.setBackground(background(active?AQUA:0xff20374d));
                }
                info.setText(data.contrast(span));
            });
            group.setContentDescription("比较相邻两段各 "+span+" 条");
            group.setTag("formula_stability_"+span+"_r24");
        }
        info.setText(data.contrast(initial));
        line(panel,"按已核出号次数比较",15,AQUA).setTypeface(Typeface.DEFAULT_BOLD);
        line(panel,"以下比较使用本页核对范围内的全部已核出号，切换上方的记录条数不会改变此处的分段。",12,MUTED);
        line(panel,data.rateEnvelope(),14,INK).setTextIsSelectable(true);
        line(panel,"35%、40%、50% 是描述分档。历史、观察与正式账分开，分档不授予出手资格。",12,MUTED);
    }
    private void retire(){
        ui.removeCallbacks(refreshSummary);
        cancelStability();
        cancelDiscovery();
        dismissRecipe();
        epoch++;
        if(cancel!=null)cancel.cancel();
        if(work!=null)work.cancel(true);
    }
    private void previous(){
        after=pages.remove(pages.size()-1);explicitSelection=false;selected=-1;load();
    }
    private void load(){load(false);}
    private void load(boolean quiet){
        retire();
        final int ticket=epoch;
        final CancellationSignal request=new CancellationSignal();
        cancel=request;
        final File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
        final Domain scope=domain;
        final boolean joint=fieldOnly;
        final var previousDrafts=quiet&&progress!=null?progress.saved:null;
        final String position=after,chosen=only,cut=earlier;
        final long max=quiet?-1:ceiling;
        final boolean newest=scope==Domain.SELECT&&(max<0?recent:boundRecent);
        if(!quiet){
            identifiers=null;sourceButton=null;
            stale.setVisibility(View.GONE);page=null;progress=null;body.removeAllViews();choices.clear();domains.removeAllViews();
            domains(domains.getWidth()>0?domains.getWidth():dp(getResources().getConfiguration().screenWidthDp-20));
            line(body,"正在核对原始记录…",15,MUTED);
        }
        work=reads.submit(()->{
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                if(!file.isFile()){error(ticket,"数据库尚未建立");return;}
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,request);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    FormulaAccountsR24.Page result=ChartPageReadR34.read(request,ui,15000,item->
                            FormulaReadR24.snapshot(db,item,()->new FormulaAccountsR24(db,item)
                                    .load(scope,max,position,chosen,cut,newest,joint)));
                    final ResearchProgressR24.Snapshot update=chosen.isEmpty()?
                            ResearchRunCardR24.read(getApplicationContext(),db,request,ui,joint,previousDrafts):null;
                    ui.post(()->{if(ticket==epoch&&!isFinishing()){
                        if(quiet&&page!=null&&viewingDetails()){
                            ui.removeCallbacks(refreshSummary);ui.postDelayed(refreshSummary,5000);return;
                        }
                        stale.setVisibility(View.GONE);
                        int offset=scroll.getScrollY();
                        if(quiet&&!explicitSelection)selected=-1;
                        if(quiet&&page!=null&&selected>=0&&selected<page.items.size()){
                            String id=page.items.get(selected).id;
                            selected=-1;
                            for(int i=0;i<result.items.size();i++)if(result.items.get(i).id.equals(id)){selected=i;break;}
                        }
                        progress=update;page=result;ceiling=result.ceiling;boundRecent=result.recent;render();
                        if(quiet)scroll.post(()->{
                            if(ticket==epoch)scroll.scrollTo(0,offset);
                        });
                    }});
                }
            }catch(OperationCanceledException stop){error(ticket,"读取超时，请刷新");}
            catch(java.io.IOException|RuntimeException failed){
                error(ticket,"ACCOUNT_SOURCE_CHANGED".equals(failed.getMessage())?"读取时来源发生变化，请刷新":
                        "无法核实本页记录 · "+failed.getClass().getSimpleName());
            }
        });
    }
    private void error(int ticket,String why){
        ui.post(()->{
            if(ticket!=epoch||isFinishing()||isDestroyed())return;
            boolean automatic=only.isEmpty()&&after.isEmpty();
            if(page==null){
                body.removeAllViews();
                line(body,why,16,ROSE);
                button(row(body),"立即重试",false,()->load()).setTag("formula_retry_r24");
            }
            stale.setText((page==null?"暂未读到数据":"更新失败，保留上次核实内容")+
                    (automatic?" · 15 秒后重试":" · 可手动刷新"));
            stale.setVisibility(View.VISIBLE);
            ui.removeCallbacks(refreshSummary);
            if(automatic)ui.postDelayed(refreshSummary,15000);
        });
    }
    private void openRecent(com.ethk3.novaonepro.strategyv2.TrainingReadR24.Row trained){
        domain=Domain.SELECT;recent=true;boundRecent=true;showTasks=false;fieldOnly=false;
        pages.clear();windows.clear();after=earlier="";only=trained.policy;
        explicitSelection=false;listSelection=0;ceiling=-1;selected=-1;load();
    }
    private void training(boolean expanded){
        final ResearchProgressR24.Snapshot snap=progress;
        if(snap==null)return;
        LinearLayout card=stack(LinearLayout.VERTICAL);
        card.setBackground(background(CARD));
        card.setPadding(dp(6),dp(6),dp(6),dp(8));
        LinearLayout.LayoutParams space=new LinearLayout.LayoutParams(-1,-2);
        space.setMargins(0,dp(8),0,dp(6));body.addView(card,space);
        card.setTag("formula_training_card_r24");
        boolean step=snap.generation>=0&&snap.phase>=1&&snap.phase<ResearchProgressR24.STAGES.length;
        String cardTitle=snap.home||snap.evolutionPaused?"上次训练断点":"创造与训练进度";
        line(card,step?cardTitle+"  ·  步骤 "+snap.phase+"/9":"创造与训练进度",16,AQUA)
                .setTypeface(Typeface.DEFAULT_BOLD);
        if(step){
            LinearLayout steps=row(card);
            steps.setTag("formula_steps_r24");
            steps.setContentDescription("最近保存的训练步骤 "+snap.phase+"，共 9 步。"+snap.stage());
            boolean stopped=snap.home||snap.evolutionPaused||!snap.problem.isEmpty();
            for(int i=1;i<ResearchProgressR24.STAGES.length;i++){
                View bar=new View(this);
                bar.setBackground(background(i==snap.phase?(stopped?ROSE:AQUA):0xff324c62));
                LinearLayout.LayoutParams part=new LinearLayout.LayoutParams(0,dp(6),1);
                part.setMargins(dp(2),0,dp(2),dp(6));steps.addView(bar,part);
            }
        }
        line(card,snap.top(),14,INK).setTag("formula_progress_r24");
        if(snap.home)button(row(card),"回首页查看后台服务",false,()->{
            startActivity(new android.content.Intent(this,MainActivity.class).addFlags(
                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP|android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        });
        if(domain!=Domain.SELECT&&!fieldOnly)button(row(card),"查看历史训练与已生成公式",false,()->reset(Domain.SELECT));
        if(expanded||domain==Domain.SELECT)ResearchRunCardR24.preview(card,snap,expanded?2:3,this::openRecent);
        if(snap.saved!=null)DraftPanelR24.add(card,snap.saved,fieldOnly);
        TextView trace=line(card,snap.details(),13,MUTED);
        trace.setTextIsSelectable(true);trace.setTag("formula_tasks_r24");
        trace.setVisibility(showTasks?View.VISIBLE:View.GONE);
        Button toggle=button(row(card),showTasks?"收起任务明细":"查看任务明细与最近 12 代",false,()->{});
        toggle.setOnClickListener(v->{
            showTasks=!showTasks;
            trace.setVisibility(showTasks?View.VISIBLE:View.GONE);
            toggle.setText(showTasks?"收起任务明细":"查看任务明细与最近 12 代");
        });
        if(after.isEmpty())line(card,(expanded?"每 15 秒读取已保存进度。":"")+"展开详情时暂停自动刷新，收起后恢复。",12,MUTED);
    }
    // A stage score is already a measured training result, but it is
    // not the final score of the candidate roster. Keep the two owners
    // separate and avoid mounting an empty plot ahead of measured work.
    static boolean trainingFirst(Domain domain,boolean first,FormulaAccountsR24.Page page,
                                  ResearchProgressR24.Snapshot progress){
        return first&&domain==Domain.SELECT&&progress!=null&&!progress.samples.isEmpty()
                &&!page.items.isEmpty()&&page.items.stream().noneMatch(r->r.window.acts>0);
    }
    private void trainingJump(){
        if(progress==null||!only.isEmpty()||page==null||page.items.isEmpty())return;
        Button hint=button(row(body),progress.jump()+"  ›",false,v->{
            View target=body.findViewWithTag("formula_training_card_r24");
            if(target!=null)scroll.smoothScrollTo(0,target.getTop());
        });
        hint.setTag("formula_training_jump_r24");
        hint.setContentDescription(progress.jump()+"。跳转到创造与训练进度");
        hint.setTextColor(progress.impaired()||!progress.problem.isEmpty()?ROSE:AQUA);
        hint.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        hint.setPadding(dp(11),dp(4),dp(8),dp(4));hint.setMinHeight(dp(44));
        hint.setBackground(background(CARD));
    }
    static String statusLabel(String raw){
        if(raw==null)return "";
        int split=raw.lastIndexOf(" · ");
        int boundary=split>=0&&raw.startsWith("第 ")?split+3:0;
        String title;
        switch(raw.substring(boundary)){
            case "RETIRED":title="已淘汰";break;
            case "ACTIVE":title="保留研究";break;
            case "BORN":title="通过出生校验";break;
            case "OBSERVE":title="逐期观察";break;
            case "OBSERVE_REPAIR1":title="候补观察";break;
            case "ACTIVE_REPAIR1":title="保留研究";break;
            case "CONTROL_I00":title="随机基线对照";break;
            case "CONTROL_NULL":title="打乱标签对照";break;
            case "DEFERRED_CREATION_BUDGET":title="等待训练资源";break;
            case "REJECTED":title="未通过校验";break;
            case "DUPLICATE_BEHAVIOR":title="行为重复";break;
            default:return raw;
        }
        return raw.substring(0,boundary)+title;
    }
    private static String originLabel(String id){
        if(id==null)return "";
        switch(id){
            case "GENERATE":return "初始生成";
            case "R24_COUPLING_REBUILD":return "联立关系重建";
            case "R24_SUBSET_REWIRE":return "联合迁移重组";
            case "EXPERT_PROPOSAL":return "研究提案";
            case "X_INPUT":return "输入交叉";
            case "X_SUBTREE":return "子树交叉";
            case "F_STACK":return "模型融合";
            case "M_PRUNE":return "结构剪枝";
            default:return id;
        }
    }
    static String breakdown(FormulaAccountsR24.Page page){
        int structured=0,controls=0,basic=0;
        for(var item:page.items){
            if(item.control())controls++;
            else if(item.reference())basic++;
            else if(item.structured())structured++;
        }
        if(structured+controls+basic==0)return "";
        int unknown=page.items.size()-structured-controls-basic;
        return "结构公式 "+structured+" · 基础参考 "+basic+" · 对照 "+controls
                +(unknown>0?" · 未核实 "+unknown:"");
    }
    // Preserve explicit selection. Among settled records, show a
    // verified structural expression first, regardless of its return.
    static int initialSelection(FormulaAccountsR24.Page result,int prior){
        if(prior>=0&&prior<result.items.size())return prior;
        // Prefer a whole-board record with both a result and the original
        // decision. Do not search later pages or rank it by its outcome.
        for(int i=0;i<result.items.size();i++){
            var item=result.items.get(i);
            if(item.jointPlot()&&item.window.acts>0)return i;
        }
        for(int i=0;i<result.items.size();i++){
            var item=result.items.get(i);
            if(item.structured()&&item.window.acts>0)return i;
        }
        for(int i=0;i<result.items.size();i++){
            var item=result.items.get(i);
            if(!item.control()&&item.window.acts>0)return i;
        }
        for(int i=0;i<result.items.size();i++)if(result.items.get(i).window.acts>0)return i;
        for(int i=0;i<result.items.size();i++)if(result.items.get(i).jointPlot())return i;
        for(int i=0;i<result.items.size();i++)if(result.items.get(i).structured())return i;
        for(int i=0;i<result.items.size();i++)if(!result.items.get(i).control())return i;
        return result.items.isEmpty()?-1:0;
    }
    static int nextStructural(FormulaAccountsR24.Page page,int current){
        int n=page.items.size();
        for(int j=0;j<n;j++){
            int i=(Math.max(-1,current)+1+j)%n;
            if(i!=current&&page.items.get(i).structured())return i;
        }
        return -1;
    }
    static String comparisonLine(FormulaAccountsR24.Item item,int index){
        if(!item.structured())throw new IllegalArgumentException("STRUCTURE_REQUIRED");
        var w=item.window;
        String name=(index+1)+ "  ·  "+item.formula.site()+"  ·  "+item.formula.caption;
        String result=w.acts==0?"暂无已结样本":w.hits+"/"+w.acts+"  ·  "+rate(w)+"  ·  最长连挂 "+w.maxLosing;
        return name+"\n"+result+(w.pending>0?"  ·  待结 "+w.pending:"");
    }
    private void compare(FormulaPlotR24 plot){
        int count=0;
        for(var item:page.items)if(item.structured())count++;
        if(count<2)return;
        var controls=row(body);
        String closed="对比结构公式 · "+count;
        Button open=button(controls,closed,false,()->{});
        open.setTag("formula_compare_r24");
        var entries=stack(LinearLayout.VERTICAL);
        entries.setBackground(background(CARD));entries.setTag("formula_compared_r24");
        body.addView(entries,new LinearLayout.LayoutParams(-1,-2));
        entries.setVisibility(View.GONE);comparison=entries;
        Runnable close=()->{entries.setVisibility(View.GONE);open.setText(closed);};
        open.setOnClickListener(v->{
            if(entries.getVisibility()==View.VISIBLE){close.run();return;}
            if(entries.getChildCount()==0){
                line(entries,"仅列本页结构公式，按原顺序展示。命中数 / 出手数、胜率和最长连挂按各自区间计算。点选查看。",13,MUTED);
                for(int i=0;i<page.items.size();i++){
                    var item=page.items.get(i);
                    if(!item.structured())continue;
                    int index=i;
                    var option=line(entries,comparisonLine(item,index),14,INK);
                    option.setMinHeight(dp(56));option.setFocusable(true);
                    option.setTag("formula_compare_"+i);
                    option.setOnClickListener(view->{
                        close.run();plot.choose(index);
                        scroll.post(()->{if(headline!=null&&comparison==entries)
                            scroll.smoothScrollTo(0,Math.max(0,headline.getTop()-dp(6)));});
                    });
                }
            }
            for(int i=0;i<page.items.size();i++){
                View vRow=entries.findViewWithTag("formula_compare_"+i);
                if(vRow!=null)vRow.setBackgroundColor(i==selected?0xff26445b:0x00000000);
            }
            open.setText("收起对比");entries.setVisibility(View.VISIBLE);
        });
        button(controls,"下一条结构公式",false,()->{
            int i=nextStructural(page,selected);
            if(i<0)return;
            close.run();plot.choose(i);
        }).setTag("formula_next_structure_r24");
    }
    private void arrivalHistory(InputReadinessR24 input){
        if(input==null)return;
        if(input.size==0){
            line(body,input.title(),13,MUTED).setTag("formula_input_wait_r24");
            return;
        }
        if(input.totals[InputReadinessR24.OK]<input.size)
            line(body,ResearchRunCardR24.arrivalCounts(input),13,MUTED).setTag("arrival_summary_r24");
        var top=row(body);
        var panel=stack(LinearLayout.VERTICAL);
        panel.setBackground(background(CARD));
        panel.setPadding(dp(10),dp(6),dp(10),dp(7));
        panel.setTag("formula_input_panel_r24");panel.setVisibility(View.GONE);
        body.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        var more=button(top,input.title()+"    展开",false,v->{
            boolean show=panel.getVisibility()!=View.VISIBLE;
            panel.setVisibility(show?View.VISIBLE:View.GONE);
            ((Button)v).setText(input.title()+(show?"    收起":"    展开"));
        });
        more.setTag("formula_input_timing_r24");
        more.setContentDescription("查看逐期接收时间与输入连续性，"+input.title());
        line(panel,"连续可用期数    早期 → 最近    上限 32",14,INK);
        View bars=new View(this){
            final android.graphics.Paint paint=new android.graphics.Paint();
            @Override protected void onDraw(android.graphics.Canvas canvas){
                int h=getHeight();
                float dx=getWidth()/(float)input.size;
                for(int i=0;i<input.size;i++){
                    int k=input.size-1-i;
                    int n=input.length[k];
                    paint.setColor(n>0?AQUA:input.reason[k]==InputReadinessR24.LATE?0xffffbb63:ROSE);
                    float height=Math.max(dp(4),h*n/(float)InputReadinessR24.DEPTH);
                    canvas.drawRect(i*dx,h-height,(i+1)*dx-Math.min(dp(1),dx/4),h,paint);
                }
            }
        };
        bars.setTag("formula_input_bars_r24");
        bars.setContentDescription(input.title()+"    最近一期连续可用 "+input.length[0]+" 期");
        panel.addView(bars,new LinearLayout.LayoutParams(-1,dp(54)));
        line(panel,"青色  连续可用    橙色  迟到    红色  缺口或异常",12,MUTED);
        line(panel,input.detail(),14,INK);
    }
    // A network freezes ten original probability vectors. It is not
    // an R958 opportunity, and it never creates a formal-account item.
    static String threeNumbers(int mask){
        StringBuilder out=new StringBuilder();
        for(int n=1;n<=10;n++)if((mask&(1<<(n-1)))!=0){
            if(out.length()>0)out.append("  ");
            if(n<10)out.append('0');
            out.append(n);
        }
        return out.toString();
    }
    private final class NetworkPanel {
        final com.ethk3.novaonepro.strategyv2.NetworkBoardR24.Page data;
        final LinearLayout card;
        TextView chosen,values,origin;
        Button previous,newer,expand;
        BoardTrailR24 trail;
        int index;
        NetworkPanel(com.ethk3.novaonepro.strategyv2.NetworkBoardR24.Page source){
            data=source;
            card=stack(LinearLayout.VERTICAL);
            card.setTag("network_panel_r24");card.setBackground(background(CARD));
            card.setPadding(dp(10),dp(7),dp(10),dp(8));
            body.addView(card,new LinearLayout.LayoutParams(-1,-2));
            line(card,"十位神经网络",16,AQUA).setTypeface(Typeface.DEFAULT_BOLD);
            if(data.error){
                line(card,"网络原件读取中断，请刷新。已登记模型另列。",14,ROSE);return;
            }
            int n=data.draws.size();
            if(progress!=null&&!progress.modelSummary.isEmpty()){
                line(card,progress.modelSummary,14,AQUA).setTag("network_progress_r24");
                if(n==0&&!progress.modelDetail.isEmpty())line(card,progress.modelDetail,13,INK);
            }
            line(card,"本批核对 "+data.scans+" 条 · 开奖前锁定 "+n+" 期 · 训练补录 "+data.rebuilt,13,INK);
            if(data.invalid>0)line(card,"原件、登记窗口或反馈未通过核对 "+data.invalid+" 条，已排除。",13,ROSE);
            if(n==0){
                line(card,"本批尚无已核对的十位预测。开奖后补录的输入只用于训练。",13,MUTED);return;
            }
            line(card,"校准段 "+data.score("CALIBRATION")+"\n核对段 "+data.score("RESEARCH_CHECK"),14,INK)
                    .setTag("network_rates_r24");
            BoardTrailR24.Sample[] samples=new BoardTrailR24.Sample[n];
            for(int j=0;j<n;j++)samples[j]=new BoardTrailR24.Sample(data.draws.get(j));
            trail=new BoardTrailR24(FormulaStatisticsActivityR24.this,samples,this::show);
            trail.setTag("network_sites_r24");card.addView(trail,new LinearLayout.LayoutParams(-1,dp(154)));
            line(card,"点列查看原选位。青块命中，红块未中，灰线未计分。按期号读取本批最近 60 条输入，可能缺期。",12,MUTED);
            chosen=line(card,"",15,INK);chosen.setTag("network_chosen_r24");
            var actions=row(card);
            previous=button(actions,"较早",false,()->show(index+1));
            newer=button(actions,"较新",false,()->show(index-1));
            expand=button(actions,"十位明细",false,()->toggle());
            previous.setTag("network_older_r24");newer.setTag("network_newer_r24");expand.setTag("network_expand_r24");
            values=line(card,"",14,INK);values.setTag("network_detail_r24");
            origin=line(card,"",12,MUTED);origin.setTag("network_source_r24");
            values.setVisibility(View.GONE);origin.setVisibility(View.GONE);
            show(0);
        }
        void toggle(){
            boolean open=values.getVisibility()!=View.VISIBLE;
            values.setVisibility(open?View.VISIBLE:View.GONE);origin.setVisibility(open?View.VISIBLE:View.GONE);
            expand.setText(open?"收起明细":"十位明细");
        }
        void show(int i){
            if(i<0||i>=data.draws.size())return;
            var d=data.draws.get(i);index=i;
            previous.setEnabled(i+1<data.draws.size());newer.setEnabled(i>0);
            previous.setAlpha(previous.isEnabled()?1f:.5f);newer.setAlpha(newer.isEnabled()?1f:.5f);
            trail.track(i);
            String phase="CALIBRATION".equals(d.phase())?"校准 · ":"RESEARCH_CHECK".equals(d.phase())?"核对 · ":"";
            chosen.setText(d.issue+" 期 · "+phase+d.status()+"\n原选第 "+d.chosen+" 位    "+threeNumbers(d.mask(d.chosen-1)));
            StringBuilder rows=new StringBuilder("位置     候选号码      三码概率和");
            for(int j=0;j<10;j++)rows.append(String.format(Locale.ROOT,"\n%s%02d    %s    %.2f%%",
                    j+1==d.chosen?"● ":"   ",j+1,threeNumbers(d.mask(j)),100.*d.mass(j)));
            values.setTypeface(Typeface.MONOSPACE);values.setText(rows.toString());
            origin.setText("● 为原选位。概率和不是实测命中率。\n本期输入 "+d.depth+" 期 · 模型 "+d.model.substring(0,12)+
                    "\n冻结凭证 "+d.receipt.substring(0,12)+" · 反馈 "+d.feedback()+"/10 位\n网络研究不计入正式账和下方模型回算。");
        }
    }
    private void render(){
        ui.removeCallbacks(refreshSummary);
        cancelStability();
        cancelDiscovery();
        dismissRecipe();recipe=null;recipeRow=null;recipeButton=null;
        if(page==null)return;
        body.removeAllViews();choices.clear();scroll.scrollTo(0,0);identifiers=null;sourceButton=null;
        boolean curve=!only.isEmpty();
        comparison=null;entryDetail=null;positionsButton=null;observation=null;
        boolean stageFirst=trainingFirst(domain,!curve&&after.isEmpty(),page,progress);
        if(!stageFirst)trainingJump();
        if(!curve&&(domain==Domain.SELECT||domain==Domain.OBSERVE)){
            var sites=row(body);
            button(sites,"全部模式",!fieldOnly,()->{if(fieldOnly){fieldOnly=false;reset(domain);}})
                    .setTag("formula_every_site_r24");
            button(sites,"十位联选",fieldOnly,()->{if(!fieldOnly){fieldOnly=true;reset(domain);}})
                    .setTag("formula_field_only_r24");
            if(page.items.stream().anyMatch(FormulaAccountsR24.Item::jointPlot)){
                positionsButton=button(sites,"位置图",false,()->{
                    if(selected<0||selected>=page.items.size())return;
                    var current=page.items.get(selected);
                    if(!current.jointPlot())return;
                    listSelection=selected;explicitSelection=true;
                    focusPosition=only=current.id;earlier="";windows.clear();selected=-1;load();
                });
                positionsButton.setTag("formula_positions_jump_r24");
            }
            if(fieldOnly){
                int controls=0,other=0,models=0;
                for(var item:page.items){
                    if(item.control())controls++;
                    else if(item.reference())other++;
                    else if(item.structured())models++;
                }
                if(!page.items.isEmpty()){
                    int incomplete=page.items.size()-controls-other-models;
                    String summary="本页联选候选 "+models+" 条    对照 "+controls+" 条";
                    if(other>0)summary+="    参考 "+other+" 条";
                    if(incomplete>0)summary+="    未核实 "+incomplete+" 条";
                    line(body,summary,13,AQUA).setTag("formula_field_roles_r24");
                    if(models==0)line(body,"本页没有已核实的联选候选。对照与参考单列，不能代替候选成绩。",13,MUTED);
                }
                if(domain==Domain.OBSERVE){
                    button(row(body),"查看联选训练记录",false,()->{recent=true;reset(Domain.SELECT,true);})
                            .setTag("formula_joint_training_r24");
                }else{
                    button(row(body),"查看联选逐期记录",false,()->reset(Domain.OBSERVE,true))
                            .setTag("formula_joint_observe_r24");
                }
            }
        }
        if(domain==Domain.SELECT&&!curve&&page.hasExecutions){
            var filters=row(body);
            button(filters,"最近训练",page.recent,()->{recent=true;reset(Domain.SELECT);})
                    .setTag("formula_recent_r24");
            button(filters,fieldOnly?"联选目录":"全部公式",!page.recent,()->{recent=false;reset(Domain.SELECT);})
                    .setTag("formula_all_r24");
        }
        if(stageFirst){
            button(row(body),"查看候选列表  ↓",false,v->{
                View target=body.findViewWithTag("formula_roster_r24");
                if(target!=null)scroll.smoothScrollTo(0,target.getTop());
            }).setTag("formula_roster_jump_r24");
            training(true);
        }
        if(stageFirst){
            line(body,"候选列表 · 整批记录",16,AQUA).setTag("formula_roster_r24");
            trainingJump();
        }else{
            LinearLayout metric=row(body);
            button(metric,"命中率",!money,()->{money=false;render();});
            button(metric,domain.unit,money,()->{money=true;render();});
        }
        String basis=domain==Domain.REAL?"仅计已核实的正式结算。待结和缺证记录单列。":
                domain==Domain.FROZEN?"冻结模型逐期核对开奖。已结预测按单注回算，不计入正式收益。":
                domain==Domain.OBSERVE?"仅计算逐期冻结后按自身规则出手的影子记录，无正式收益。":
                page.recent&&!curve?"按执行记录从新到旧排列，含已淘汰公式。历史回算不计入未来成绩。":
                "按各自的历史筛选区间回算，含已淘汰公式。无未来成绩。";
        if(fieldOnly)line(body,"十位同时评分 · 每期最多选一位，未出手单列",13,AQUA);
        if(page.historicalOnly)basis="历史合同记录 · 缺少当时权限或证书原件，暂不计入本版正式账";
        line(body,basis,13,MUTED);
        if(domain==Domain.REAL&&!"release".equals(BuildConfig.BUILD_TYPE))
            line(body,"当前是验证构建，不能登记正式部署。保留原有已核实结算。",13,ROSE)
                    .setTag("formula_deployment_scope_r24");
        if(!curve&&progress!=null&&progress.impaired())
            line(body,progress.alert()+"。已保存的记录仍可查看。",14,ROSE)
                    .setTag("formula_quarantine_r24");
        if(!curve&&domain==Domain.OBSERVE){
            arrivalHistory(page.input);
            ObservationBandR24.add(body,page.trail);
        }
        if(!curve&&domain==Domain.FROZEN&&page.network!=null){
            new NetworkPanel(page.network);
            line(body,"登记模型 · 逐期回算",16,AQUA).setTag("network_other_r24");
        }
        if(page.exposure!=null)line(body,ExposureLedgerR24.summary(page.exposure),13,INK);
        if(page.items.isEmpty()){
            String why=domain.empty.equals(page.status)?"暂无样本 · "+domain.empty:
                    "来源不完整，无法核实统计结果\n"+page.status;
            if(domain.empty.equals(page.status)&&progress!=null&&!progress.samples.isEmpty()){
                if(domain==Domain.OBSERVE)why=progress.observers==0?
                        "逐期观察暂无样本 · 已有历史训练结果，观察名单尚为空":
                        "逐期观察暂无样本 · 等待已冻结的信号结算";
                if(domain==Domain.REAL)why="正式出手暂无样本 · 训练和观察记录单独显示";
            }
            if(fieldOnly&&domain.empty.equals(page.status))why=domain==Domain.OBSERVE?
                    "逐期名单中尚无十位联选公式。切换到历史训练可查看已生成的候选。":
                    page.recent?"暂无已执行的联选公式。可查看联选目录中的候选。":"当前批次尚无十位联选公式。";
            if(domain==Domain.FROZEN&&page.network!=null&&domain.empty.equals(page.status))
                why="登记模型暂无逐期记录，十位网络见上方。";
            if(domain.empty.equals(page.status)&&progress!=null&&progress.home&&domain!=Domain.REAL
                    &&progress.samples.isEmpty()&&progress.history.isEmpty()&&progress.problem.isEmpty())
                why=domain==Domain.OBSERVE?"暂无样本 · 研究进程就绪后才能登记新观察":
                        domain==Domain.SELECT?"暂无样本 · 尚无已保存的历史评分":"暂无样本 · 等待模型训练记录";
            line(body,why,16,INK).setTag("formula_empty_r24");
            boolean first=!curve&&after.isEmpty();
            if(first){training(true);ui.postDelayed(refreshSummary,15000);}
            navigation(curve);
            if(domain==Domain.SELECT&&!curve)discoverySection();
            return;
        }
        String title=curve?"页内累计 · "+page.items.get(0).label():
                "第 "+(pages.size()+1)+" 页 · "+page.items.size()+(page.recent?" 条训练记录":" 个候选");
        if(!curve){
            long measured=page.items.stream().filter(x->x.window.acts>0).count();
            if(stageFirst)title+=" · 本页暂无已核算的出手";
            else title+=" · "+measured+" 项有样本";
            String kinds=breakdown(page);
            if(!kinds.isEmpty()){
                if(domain==Domain.OBSERVE)title="第 "+(pages.size()+1)+" 页 · "+page.items.size()+" 项 · "+measured+" 项有样本";
                title+="\n"+kinds;
            }
        }
        line(body,title,16,INK).setTypeface(Typeface.DEFAULT_BOLD);
        String window=domain==Domain.SELECT?(curve?"历史逐期 · 每页最多 60 期 · 按出手顺序累计":"各自历史区间 · 不跨数据集汇总 · 点选公式查看明细"):
                domain==Domain.FROZEN?(curve?"按已结预测顺序累计 · 每页最多 60 次机会":"每个版本最多 60 次机会 · 点选看明细"):
                curve?"按出手顺序累计，点选看期号与结果":"每项最近 60 条以内 · 点选看范围和分母";

        if(!curve)selected=initialSelection(page,selected);
        int count=curve?page.items.get(0).window.series.size():page.items.size();
        if(curve&&(selected<0||selected>=count))selected=count-1;
        headline=null;learningSource=null;
        if(count>0&&!stageFirst){
            headline=line(body,"",15,INK);headline.setTag("formula_headline_r24");
            headline.setTypeface(Typeface.DEFAULT_BOLD);
            if(!curve&&page.items.stream().anyMatch(i->i.structured()&&i.formula.board)){
                learningSource=line(body,"",13,AQUA);
                learningSource.setTag("formula_learning_source_r24");
                learningSource.setVisibility(View.GONE);
            }
            FormulaPlotR24 plot=new FormulaPlotR24(this,page,money,curve,selected,i->{explicitSelection=true;highlight(i);});
            plot.setTag("formula_plot_r24");body.addView(plot,new LinearLayout.LayoutParams(-1,dp(206)));
            if(!curve){navigation(false);compare(plot);}
            if(!money)line(body,"青线为目标 "+FLOOR+"%，金色虚线为保本 "+format(false,AppConfig.BREAK_EVEN_PROBABILITY)+
                    (curve?"。":"。白线为单项 95% Wilson 区间。")+"单页不判定资格。",12,MUTED);
            else if(domain!=Domain.REAL)line(body,"固定口径为每次命中 +"+AppConfig.WIN_PNL_K3+
                    "，未中 "+AppConfig.MISS_PNL_K3+"。历史与观察均为回算。",12,MUTED);
        }
        line(body,window,12,MUTED);
        if(page.items.stream().anyMatch(FormulaAccountsR24.Item::control))
            line(body,"紫色「对」为单独核算的实验对照。",13,0xffcebafa);
        if(page.items.stream().anyMatch(FormulaAccountsR24.Item::reference))
            line(body,"灰蓝「基」为基础指标或旧模型，未识别到独立结构。",13,0xffadcae5);
        if(curve&&domain==Domain.OBSERVE&&page.items.size()==1&&!page.items.get(0).boards.isEmpty())
            observation=new ObservationPanel(page.items.get(0));
        if(curve&&page.items.size()==1&&page.items.get(0).window.scheduled>0)
            stabilityPanel(page.items.get(0));
        if(curve&&domain==Domain.SELECT&&page.items.size()==1)boardPanel(page.items.get(0));
        if(curve&&domain==Domain.FROZEN&&!page.items.get(0).origins.isEmpty()){
            recipeRow=row(body);
            recipeButton=button(recipeRow,"查看冻结计算图",false,()->{});
            recipeButton.setTag("formula_recipe_toggle_r24");
            recipe=line(body,"",14,INK);recipe.setTag("formula_recipe_r24");
            recipe.setTextIsSelectable(true);recipe.setBackground(background(CARD));
        }
        detail=line(body,"",14,INK);detail.setTag("formula_selected_r24");
        detail.setPadding(dp(12),dp(10),dp(12),dp(10));detail.setBackground(background(CARD));
        detail.setTextIsSelectable(true);
        sourceButton=button(row(body),"展开表达式与记录编号",false,()->{
            boolean expand=identifiers.getVisibility()!=View.VISIBLE;
            identifiers.setVisibility(expand?View.VISIBLE:View.GONE);
            sourceButton.setText(expand?"收起原始字段":"展开表达式与记录编号");
        });
        sourceButton.setTag("formula_source_toggle_r24");
        identifiers=line(body,"",13,MUTED);
        identifiers.setTag("formula_identifiers_r24");identifiers.setTextIsSelectable(true);
        identifiers.setBackground(background(CARD));identifiers.setVisibility(View.GONE);
        if(curve||stageFirst||count==0)navigation(curve);
        if(!curve){
            boolean waiting=page.items.stream().noneMatch(x->x.window.acts>0);
            if(domain==Domain.SELECT)discoverySection();
            if(!stageFirst)training(waiting);
            if(after.isEmpty()&&(waiting||domain==Domain.OBSERVE||domain==Domain.FROZEN||domain==Domain.REAL
                    ||progress!=null&&(progress.impaired()||progress.phase>=2&&progress.phase<=5)))
                ui.postDelayed(refreshSummary,waiting?15000:30000);
        }
        if(!curve)for(int i=0;i<page.items.size();i++){
            FormulaAccountsR24.Item item=page.items.get(i);
            FormulaWindowR24 w=item.window;
            final int pos=i;
            TextView option=line(body,(i+1)+"   "+item.label()+"     "+rate(w)+"     "+net(w)+"\n"+
                    w.hits+" / "+w.acts+(domain==Domain.REAL?" 已结出手":domain==Domain.SELECT?" 历史出手":domain==Domain.FROZEN?" 已结预测":" 影子出手")
                    +"  ·  "+statusLabel(item.status)+(item.hasCurve()?"  ›":""),14,INK);
            option.setTag("formula_row_"+i);
            option.setFocusable(true);option.setMinHeight(dp(52));choices.add(option);
            option.setOnClickListener(v->{
                explicitSelection=true;selected=pos;
                if(domain==Domain.SELECT&&!item.hasCurve()){
                    FormulaPlotR24 plot=body.findViewWithTag("formula_plot_r24");
                    if(plot!=null)plot.choose(pos);
                    else highlight(pos);
                    scroll.smoothScrollTo(0,stageFirst?detail.getTop():0);
                }else{
                    listSelection=pos;only=item.id;earlier="";windows.clear();selected=-1;load();
                }
            });
        }
        highlight(selected);
        line(body,(page.recent?"按执行记录分页。":"按候选标识分页。")+
                "不同页和不同来源的成绩不合计。只有新开奖能增加未来证据。",12,MUTED);
    }
    /** Only verified frames on this page can be displayed. Arrows do not
     * re-run the model and never select a different position for settlement. */
    private final class ObservationPanel {
        final List<com.ethk3.novaonepro.strategyv2.BoardReceiptR24> data;
        final BoardGridR24 grid;
        final BoardTrailR24 trail;
        final Button overlay;
        final TextView comparison,lead;
        final LinearLayout ranking;
        boolean opened;
        final TextView issue,result,scales;
        final TextView pairHeadline,pairDetail;
        final Button pairButton;
        final boolean choice,renewal;
        final Button prior,next;
        int index;
        ObservationPanel(FormulaAccountsR24.Item item){
            data=item.boards;
            choice=item.formula!=null&&item.formula.choice;
            renewal=item.formula!=null&&item.formula.renewal;
            var card=stack(LinearLayout.VERTICAL);
            card.setBackground(background(CARD));card.setPadding(dp(10),dp(10),dp(10),dp(10));
            card.setTag("formula_board_review_r24");
            body.addView(card,new LinearLayout.LayoutParams(-1,-2));
            line(card,"十位联选 · 开奖前原件",16,AQUA).setTypeface(Typeface.DEFAULT_BOLD);
            trail=new BoardTrailR24(FormulaStatisticsActivityR24.this,BoardTrailR24.copy(data),this::show);
            trail.setTag("formula_board_trail_r24");
            card.addView(trail,new LinearLayout.LayoutParams(-1,dp(240)));
            line(card,"每列一条开奖前原件，记录间可能缺期。上图为原选位置，青块为观察信号，短横为跳过。点列可核对十位矩阵。",12,MUTED);
            line(card,renewal?"下图为 10、100、1000、4096 期四种分段半衰期的权重。颜色越亮，该变化速度获得的支持越高。":
                    "下图依次为 10、100、1000、4096 期的权重，颜色越亮占比越高。",12,MUTED);
            var positions=com.ethk3.novaonepro.strategyv2.BoardReceiptR24.positions(data);
            line(card,positions.summary(),13,INK).setTag("formula_live_position_count_r24");
            var compare=row(card);
            var bySite=button(compare,"各位置命中率",false,()->{});
            bySite.setTag("formula_live_position_toggle_r24");
            Button change=button(compare,"前后段对照",false,()->{});
            change.setTag("formula_site_change_r24");
            var area=stack(LinearLayout.VERTICAL);
            card.addView(area,new LinearLayout.LayoutParams(-1,-2));
            line(area,"逐期观察 · 蓝条为已结信号，绿条为命中。右侧为命中 / 已结和命中率。仅原选位置计入。",12,MUTED);
            var outcomes=new BoardDistributionR24(FormulaStatisticsActivityR24.this,positions);
            outcomes.setTag("formula_live_position_plot_r24");
            area.addView(outcomes,new LinearLayout.LayoutParams(-1,dp(252)));
            line(area,com.ethk3.novaonepro.strategyv2.BoardReceiptR24.changes(data),14,INK)
                    .setTag("formula_position_changes_r24");
            line(area,"每期只按最终选择记一次。调整前的结果只用于对照，缺少原件的期次单列。",12,MUTED);
            area.setVisibility(View.GONE);
            var drift=line(card,com.ethk3.novaonepro.strategyv2.BoardReceiptR24.contrast(data)+
                    "\n\n本页已核实期次按时间分两段。每段只比较发出信号当期的原选位置和十位平均。未选位置不计盈亏。",14,INK);
            drift.setTag("formula_site_contrast_r24");
            drift.setVisibility(View.GONE);
            bySite.setOnClickListener(v->{
                boolean open=area.getVisibility()!=View.VISIBLE;
                area.setVisibility(open?View.VISIBLE:View.GONE);
                bySite.setText(open?"收起位置图":"各位置命中率");
                drift.setVisibility(View.GONE);
                change.setText("前后段对照");
            });
            change.setOnClickListener(v->{
                boolean open=drift.getVisibility()!=View.VISIBLE;
                drift.setVisibility(open?View.VISIBLE:View.GONE);
                change.setText(open?"收起对照":"前后段对照");
                area.setVisibility(View.GONE);
                bySite.setText("各位置命中率");
            });
            issue=line(card,"",15,INK);
            issue.setTag("formula_board_issue_r24");
            var bar=row(card);
            prior=button(bar,"较早一期",false,()->show(index+1));
            next=button(bar,"较新一期",false,()->show(index-1));
            prior.setTag("formula_board_earlier_r24");next.setTag("formula_board_newer_r24");
            result=line(card,"",14,INK);
            if(choice){
                pairHeadline=line(card,"",14,INK);
                pairHeadline.setTag("formula_k3_change_r24");
                pairButton=button(row(card),"查看十位改组",false,()->{});
                pairButton.setTag("formula_k3_show_r24");
                pairDetail=line(card,"",13,INK);
                pairDetail.setTag("formula_k3_detail_r24");
                pairDetail.setTextIsSelectable(true);
                pairDetail.setVisibility(View.GONE);
                pairButton.setOnClickListener(v->{
                    pairDetail.setVisibility(pairDetail.getVisibility()==View.GONE?View.VISIBLE:View.GONE);
                    refreshPair();
                });
            }else{pairHeadline=pairDetail=null;pairButton=null;}
            scales=line(card,"",13,AQUA);scales.setTag("formula_board_weights_r24");
            lead=line(card,"",13,INK);lead.setTag("formula_board_lead_r24");
            var tools=row(card);
            Button sort=button(tools,"十位排序",false,()->{});
            sort.setTag("formula_board_order_r24");
            overlay=button(tools,"核对十位开奖",false,()->{opened=!opened;review();});
            ranking=stack(LinearLayout.VERTICAL);
            ranking.setTag("formula_board_rankings_r24");
            card.addView(ranking,new LinearLayout.LayoutParams(-1,-2));
            ranking.setVisibility(View.GONE);
            sort.setOnClickListener(v->{
                boolean expand=ranking.getVisibility()!=View.VISIBLE;
                ranking.setVisibility(expand?View.VISIBLE:View.GONE);
                sort.setText(expand?"收起排序":"十位排序");
                if(expand)rank(card);
            });
            overlay.setTag("formula_board_reveal_r24");
            comparison=line(card,"",13,INK);comparison.setTag("formula_board_match_r24");
            line(card,"竖排为位置，横排为号码。青色为当期原选，蓝色为其他位置的三个候选。",12,MUTED);
            var details=new TextView(FormulaStatisticsActivityR24.this);
            grid=new BoardGridR24(FormulaStatisticsActivityR24.this,details::setText);
            grid.setTag("formula_board_grid_r24");card.addView(grid,new LinearLayout.LayoutParams(-1,dp(260)));
            details.setTextColor(INK);details.setTextSize(14);details.setTag("formula_board_cell_r24");
            details.setMinLines(3);card.addView(details,new LinearLayout.LayoutParams(-1,-2));
            line(card,"点选查看当期概率。金框表示正在查看的位置，圆圈表示已核实的开奖号。",12,MUTED);
            line(card,"本页选位与出手对照",15,AQUA).setTypeface(Typeface.DEFAULT_BOLD);
            line(card,com.ethk3.novaonepro.strategyv2.BoardReceiptR24.account(data),14,INK)
                    .setTag("formula_board_breakdown_r24");
            line(card,"点数为相邻两行的命中率差。十位均值和原选均含跳过期，仅用于研究，同一期最多结算一次。",12,MUTED);
            show(0);
            if(!only.isEmpty()&&only.equals(focusPosition)){
                bySite.performClick();
                focusPositions(card,compare);
            }
        }
        private void rank(LinearLayout card){
            if(ranking.getVisibility()!=View.VISIBLE)return;
            ranking.removeAllViews();
            var frame=data.get(index);
            line(ranking,"开奖前原件 · 评分从高到低，分数不代表胜率。点选一行查看对应矩阵。",12,MUTED);
            int slot=0;
            for(int row:frame.ranking()){
                var t=line(ranking,frame.rankingLine(row),14,row+1==frame.position?AQUA:INK);
                t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER_VERTICAL);
                t.setTag("formula_board_place_r24_"+(++slot));
                t.setOnClickListener(v->{
                    if(data.get(index)!=frame||card.getParent()!=body)return;
                    grid.locate(row);
                    scroll.smoothScrollTo(0,Math.max(0,card.getTop()+grid.getTop()-dp(8)));
                });
                t.setFocusable(true);
            }
        }
        void show(int i){
            if(i<0||i>=data.size())return;
            index=i;opened=false;trail.track(i);
            var frame=data.get(i);
            issue.setText(frame.issue+" 期  ·  本页 "+(data.size()-i)+" / "+data.size());
            scales.setText(frame.weights(renewal));
            prior.setEnabled(i+1<data.size());prior.setAlpha(prior.isEnabled()?1f:.45f);
            next.setEnabled(i>0);next.setAlpha(next.isEnabled()?1f:.45f);
            lead.setText(frame.margin());
            grid.show(frame);review();
            rank((LinearLayout)ranking.getParent());
        }
        void refreshPair(){
            if(!choice)return;
            var frame=data.get(index);
            boolean valid=frame.paired(),show=valid&&pairDetail.getVisibility()==View.VISIBLE;
            pairHeadline.setText(frame.pairedSets(opened));
            pairButton.setVisibility(valid?View.VISIBLE:View.GONE);
            pairButton.setText(show?"收起十位改组":"查看十位改组");
            pairDetail.setVisibility(show?View.VISIBLE:View.GONE);
            pairDetail.setText(show?frame.pairedDetail(opened):"");
        }
        void review(){
            var frame=data.get(index);
            refreshPair();
            String step=opened||!frame.settled?frame.state():(frame.acted?"当期发出信号":"原定跳过");
            result.setText("原选第 "+frame.position+" 位    "+frame.members(frame.position-1)+
                    "\n"+step+"    已用 "+frame.feedback+" 期反馈"+frame.prior());
            overlay.setEnabled(frame.settled);overlay.setAlpha(frame.settled?1f:.45f);
            overlay.setText(!frame.settled?"等待开奖":opened?"隐藏开奖标记":"核对十位开奖");
            grid.reveal(opened&&frame.settled);
            comparison.setVisibility(opened&&frame.settled?View.VISIBLE:View.GONE);
            comparison.setText(opened&&frame.settled?frame.comparison():"");
        }
        void select(String key){
            for(int i=0;i<data.size();i++)if(data.get(i).issue.equals(key)){show(i);return;}
        }
    }
    private ObservationPanel observation;
    private void focusPositions(LinearLayout card,View section){
        int ticket=epoch;String key=only;
        card.post(()->{
            if(ticket!=epoch||card.getParent()!=body||!key.equals(only)||!key.equals(focusPosition))return;
            scroll.scrollTo(0,Math.max(0,card.getTop()+(section==null?0:section.getTop())-dp(6)));
            focusPosition="";
        });
    }
    private void boardPanel(FormulaAccountsR24.Item item){
        var sites=item.sites;var tape=item.training;
        if(sites==null||tape==null||!tape.complete())return;
        var panel=stack(LinearLayout.VERTICAL);
        panel.setBackground(background(CARD));panel.setPadding(dp(10),dp(9),dp(10),dp(10));
        body.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        line(panel,"各位置表现 · 整段历史筛选",16,AQUA).setTypeface(Typeface.DEFAULT_BOLD);
        line(panel,sites.summary(),13,INK);
        line(panel,"蓝色总长为信号数，绿色为其中命中数。右侧显示命中 / 信号和命中率。",12,MUTED);
        var plot=new BoardDistributionR24(this,sites);
        plot.setTag("formula_position_plot_r24");
        panel.addView(plot,new LinearLayout.LayoutParams(-1,dp(242)));
        if(!only.isEmpty()&&only.equals(focusPosition))focusPositions(panel,null);
        final int end=tape.before(earlier),from=Math.max(0,end-FormulaWindowR24.LIMIT);
        StringBuilder detail=new StringBuilder();
        for(int i=end-1;i>=from;i--){
            if(detail.length()>0)detail.append('\n');
            detail.append(tape.issue(i)).append("   ").append(sites.detail(i));
        }
        Button open=button(row(panel),"展开本页逐期选位与号码",false,()->{});
        open.setTag("formula_position_toggle_r24");
        TextView log=line(panel,detail.toString(),13,INK);
        log.setTextIsSelectable(true);
        log.setTag("formula_position_log_r24");log.setVisibility(View.GONE);
        open.setOnClickListener(v->{
            boolean show=log.getVisibility()!=View.VISIBLE;
            log.setVisibility(show?View.VISIBLE:View.GONE);
            open.setText(show?"收起逐期选位":"展开本页逐期选位与号码");
        });
    }
    private void navigation(boolean curve){
        LinearLayout nav=row(body);
        if(curve){
            button(nav,"回列表",false,this::onBackPressed);
            if(!windows.isEmpty())button(nav,"较新记录",false,()->{
                earlier=windows.remove(windows.size()-1);selected=-1;load();
            });
            if(!page.items.isEmpty()&&!page.items.get(0).earlier.isEmpty())button(nav,"较早记录",false,()->{
                windows.add(earlier);earlier=page.items.get(0).earlier;selected=-1;load();
            });
        }else{
            if(!pages.isEmpty())button(nav,"上一页",false,this::previous);
            if(!page.items.isEmpty()&&(domain!=Domain.SELECT||page.items.stream().anyMatch(FormulaAccountsR24.Item::hasCurve)))
                entryDetail=button(nav,"逐笔明细",false,()->{
                if(selected<0||selected>=page.items.size()||domain==Domain.SELECT&&!page.items.get(selected).hasCurve())return;
                listSelection=selected;only=page.items.get(selected).id;earlier="";windows.clear();selected=-1;load();
            });
            if(!page.next.isEmpty())button(nav,"下一页",false,()->{
                pages.add(after);after=page.next;explicitSelection=false;selected=-1;load();
            });
        }
    }
    private static String rate(FormulaWindowR24 w){return w.acts==0?"暂无样本":format(false,w.rate());}
    private static String net(FormulaWindowR24 w){return w.acts==0?"未计净额":format(true,w.cents);}
    private static String cut(String key){return key.substring(0,Math.min(key.length(),12));}
    private void summary(FormulaAccountsR24.Item entry,FormulaWindowR24.Step point){
        FormulaWindowR24 w=entry.window;
        if(headline==null)return;
        long acts=point!=null?point.n:w.acts;
        String name=entry.structured()&&only.isEmpty()?(selected+1)+ "  ·  "+entry.formula.site()+"  ·  "+entry.formula.mechanismTitle()+"\n":"";
        if(learningSource!=null){
            String source=entry.learningLine();
            learningSource.setText(source);
            learningSource.setVisibility(source.isEmpty()?View.GONE:View.VISIBLE);
        }
        if(acts==0){
            headline.setText(name+"暂无样本 · "+domain.unit+"未计入");
            return;
        }
        long hits=point!=null?point.hits:w.hits;
        long value=point!=null?point.cents:w.cents;
        String label=domain==Domain.REAL?"正式净额":domain==Domain.OBSERVE?"影子净值":"单注回算";
        String prefix=(entry.control()?"对照 · ":entry.reference()?"基础参考 · ":"")+(point==null?"命中 ":"截至该笔 ");
        headline.setText(name+prefix+hits+"/"+acts+" · "+format(false,hits/(double)acts)+" · "+label+" "+format(true,value));
    }
    private void highlight(int index){
        selected=index;
        for(int i=0;i<choices.size();i++)choices.get(i).setBackgroundColor(index==i?0xff26445b:0x00000000);
        if(comparison!=null&&comparison.getVisibility()==View.VISIBLE){
            for(int i=0;i<page.items.size();i++){
                View row=comparison.findViewWithTag("formula_compare_"+i);
                if(row!=null)row.setBackgroundColor(i==index?0xff26445b:0x00000000);
            }
        }
        boolean curve=!only.isEmpty();
        FormulaAccountsR24.Item entry=page.items.get(curve?0:index);
        FormulaWindowR24 w=entry.window;
        StringBuilder b=new StringBuilder();
        if(positionsButton!=null){
            boolean ready=entry.jointPlot();
            positionsButton.setEnabled(ready);positionsButton.setAlpha(ready?1f:.5f);
            positionsButton.setContentDescription(ready?"位置图 · 查看所选公式的十位分布":"位置图 · 请先点选有原件的十位联选公式");
        }
        if(entryDetail!=null){
            boolean show=domain!=Domain.SELECT||entry.hasCurve();
            entryDetail.setEnabled(show);
            entryDetail.setAlpha(show?1f:.55f);
            entryDetail.setText(show?"逐笔明细":"无逐笔记录");
        }
        FormulaWindowR24.Step point=curve&&index>=0?w.series.get(index):null;
        summary(entry,point);
        if(observation!=null&&point!=null&&explicitSelection)observation.select(point.key);
        if(recipeRow!=null){
            dismissRecipe();
            FrozenFormulaR24.Origin origin=point==null?null:entry.origins.get(point.key);
            recipeRow.setVisibility(origin==null?View.GONE:View.VISIBLE);
            recipeButton.setOnClickListener(origin==null?null:v->showRecipe(origin));
        }
        if(point!=null){
            b.append("第 ").append(index+1).append(" 笔  ·  ").append(point.key).append("\n")
                    .append("截至该笔  ").append(point.hits).append("/").append(point.n)
                    .append("  ·  ").append(format(false,point.hits/(double)point.n))
                    .append("  ·  ").append(format(true,point.cents)).append("\n\n");
        }
        b.append(curve?"本页合计":entry.label()).append("  ·  ")
                .append(entry.reference()&&domain==Domain.OBSERVE?"基础参考 · 逐期记录":statusLabel(entry.status));
        if(!w.first.isEmpty())b.append("\n").append(w.first).append(" 至 ").append(w.last);
        if(!entry.note.isEmpty()&&(w.acts==0||domain!=Domain.FROZEN))b.append("\n").append(entry.note);
        if(w.acts==0)b.append("\n暂无样本 · ").append(domain.unit).append("未计入");
        if(w.scheduled==0&&entry.note.isEmpty())b.append("\n").append(domain.empty);
        if(w.scheduled>0){
            if(w.acts>0)b.append("\n命中 ").append(w.hits).append(" / ").append(w.acts).append("  ·  ").append(rate(w))
                    .append("  ·  ").append(domain.unit).append(" ").append(net(w));
            b.append("\n记录 ").append(w.scheduled).append(domain==Domain.FROZEN?"  ·  未冻结 ":"  ·  未出手 ").append(w.pass)
                    .append("  ·  待结 ").append(w.pending).append(domain==Domain.SELECT?"  ·  无有效预测 ":"  ·  未核实 ").append(w.invalid);
            if(domain==Domain.SELECT){
                b.append("\n出号覆盖    ").append(w.acts).append(" / ").append(w.scheduled)
                        .append("    ").append(format(false,w.acts/(double)w.scheduled));
                if(!curve&&100L*w.acts<15L*w.scheduled)b.append("    低于 15%");
            }
            if(domain==Domain.SELECT&&w.invalid>0)b.append("\n无有效预测的期数不计入出手或胜率。");
            if(w.acts>0){
                b.append("\n最长连续未中 ").append(w.maxLosing);
                if(domain!=Domain.SELECT||curve)b.append("  ·  页内最大回撤 ").append(String.format(Locale.ROOT,"%.2f",w.maxDrawdown/100d));
            }
        }
        if(entry.training!=null){
            var r=entry.training;
            if(!curve&&entry.sites!=null)b.append("\n").append(entry.sites.summary());
            if(!curve)b.append("\n历史分窗 · ").append(r.stability).append("\n仅作历史比较，不代表逐期资格。");
            b.append("\n训练区间 ").append(r.start).append(" 至 ").append(r.cut)
                    .append("\n训练记录 ").append(r.train).append("  ·  温度拟合样本 ").append(r.fit)
                    .append("  ·  更新步数 ").append(r.changed)
                    .append("\n完整筛选区间 ").append(r.first).append(" 至 ").append(r.last)
                    .append("\n有效预测 ").append(r.scored).append("  ·  历史出手 ").append(r.acts)
                    .append("  ·  命中 ").append(r.hits)
                    .append("\n执行回执 ").append(cut(r.execution));
        }
        if(domain==Domain.FROZEN&&w.scheduled>0){
            b.append("\n已结预测覆盖 ").append(w.acts).append("/").append(w.scheduled)
                    .append("  ·  ").append(format(false,w.acts/(double)w.scheduled));
        }
        if(entry.formula!=null){
            if(entry.control())b.append("\n实验对照 · 单独核算");
            else if(entry.formula.substantive)b.append("\n思路族 ").append(cut(entry.formula.idea))
                    .append("  ·  策略族 ").append(cut(entry.formula.strategy));
            else b.append("\n描述特征或对照 · 不新增家族");
            if(entry.formula.board)b.append("\n").append(entry.formula.caption).append("\n").append(entry.formula.timeBasis());
            String algorithm=entry.formula.learning.isEmpty()?entry.formula.recipe:entry.formula.learning;
            if(entry.formula.learning.isEmpty()&&algorithm.length()>112)algorithm=algorithm.substring(0,112)+"…";
            b.append("\n").append(entry.formula.site()).append("  ·  ").append(originLabel(entry.formula.operator))
                    .append("\n").append(algorithm);
        }
        if(point!=null&&point.detail!=null&&!point.detail.isEmpty())b.append("\n\n本笔记录\n").append(point.detail);
        if(w.acts>0&&domain==Domain.FROZEN&&!entry.note.isEmpty())b.append("\n\n").append(entry.note);
        detail.setText(b.toString());
        b.setLength(0);
        if(entry.formula!=null)b.append(entry.formula.recipe).append("\n计算表达式\n")
                .append(entry.formula.expression).append("\n\n");
        if(entry.formula!=null)b.append("生成方式 ").append(entry.formula.operator).append("\n");
        b.append("记录状态 ").append(entry.status).append("\n候选 ").append(entry.id);
        if(!entry.rawReason.isEmpty())b.append("\n原始原因 ").append(entry.rawReason);
        if(!entry.policy.equals(entry.id))b.append("\n公式 ").append(entry.policy);
        if(entry.dataset!=null&&!entry.dataset.isEmpty())b.append("\n数据集 ").append(entry.dataset);
        identifiers.setText(b.toString());
    }
}
