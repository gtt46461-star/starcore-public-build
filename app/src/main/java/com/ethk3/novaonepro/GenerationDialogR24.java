package com.ethk3.novaonepro;

import android.app.Activity;
import android.app.AlertDialog;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.Handler;
import android.widget.*;
import com.ethk3.novaonepro.strategyv2.GenerationWindowR24;
import java.io.File;
import java.util.concurrent.ExecutorService;

/** On-demand history, never on the UI thread or on the strategy writer. */
@android.annotation.SuppressLint("SetTextI18n")
final class GenerationDialogR24 {
    private final Activity activity;
    private final Handler ui;
    private final ExecutorService worker;
    private final EditText term;
    private final CheckBox legacy;
    private final TextView detail;
    private final ScrollView scroll;
    private final Button back,next;
    private final AlertDialog dialog;
    private CancellationSignal request;
    private GenerationWindowR24.Page page;
    private String lastFilter;
    private boolean oldLoop;
    enum Source {
        LEGACY("按版本查看冻结窗口和小样本","旧 R908 逐版本观察","输入版本、结构或窗口标识","单列不足 20 次的小样本"),
        CALIBRATION("核对各版本概率箱与逐期原件","影子模型的概率校准","输入版本、位置或原件标识","逐期核对冻结与结算"),
        GENERATION("查看全部代次与确认原件","历史留出与确认记录","输入代号、完整策略或数据集标识","查旧循环 MAIN"),
        COHORT("按出生代次查询家族、存活与回放成本","出生同期群与回放成本","输入 G 代次或出生原件关键词","查旧循环 MAIN"),
        TRAIN("查看训练运行、优化步与分轴损失","十分类与 K3 训练记录","输入运行标识或片段，留空查看全部","查训练分段与旧留出"),
        QUALIFICATION("查看逐期证据与阻断原因","逐期复算序贯证据","实验标识或 #全局序号",null),
        HEALTH("查看任务、等待与分项用量","运行健康与原始任务","输入任务标识或留空",null),
        ATOM("查看原子评分与实际抽样变化","原子对生成的影响","输入原件关键词或留空","查看历史评分及原子映射"),
        COMPONENT("查看 R06 组件、母策略与子代","R06 逐组件配对","输入组件路径、母策略或运行标识",null);
        final String button,title,hint,alternate;
        Source(String button,String title,String hint,String alternate){
            this.button=button;this.title=title;this.hint=hint;this.alternate=alternate;
        }
        static Source[] actions(String id){
            switch(id){
                case "r83_algorithm_rank":case "r83_best_curve":return new Source[]{LEGACY};
                case "r83_calibration":return new Source[]{CALIBRATION};
                case "p06_idea_survival":return new Source[]{COHORT};
                case "p10_train_holdout_loss":return new Source[]{TRAIN};
                case "p11_eprocess":return new Source[]{QUALIFICATION};
                case "p13_runtime_health":return new Source[]{HEALTH};
                case "p14_atom_scores":return new Source[]{ATOM,COMPONENT};
                case "p02_generation_holdout":case "p03_evolution_events":
                case "p15_paired_improvement_r30":case "p05_lineage":return new Source[]{GENERATION};
                default:return new Source[0];
            }
        }
    }
    private final Source source;
    private final LinearLayout axes;
    GenerationDialogR24(Activity a,Handler ui,ExecutorService worker,Source source){
        this.source=source;
        activity=a;this.ui=ui;this.worker=worker;
        LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);
        int padding=(int)(14*a.getResources().getDisplayMetrics().density);
        box.setPadding(padding,0,padding,0);
        term=new EditText(a);
        term.setHint(source.hint);
        term.setSingleLine();term.setTextSize(14);box.addView(term);
        legacy=new CheckBox(a);
        if(source.alternate!=null){legacy.setText(source.alternate);box.addView(legacy);}
        LinearLayout nav=new LinearLayout(a);box.addView(nav);
        back=add(nav,"上一页");Button search=add(nav,"查询");next=add(nav,"下一页");
        scroll=new ScrollView(a);detail=new TextView(a);detail.setTextSize(14);
        detail.setTextIsSelectable(true);detail.setPadding(0,padding,0,padding);
        axes=new LinearLayout(a);axes.setOrientation(LinearLayout.VERTICAL);
        LinearLayout content=new LinearLayout(a);content.setOrientation(LinearLayout.VERTICAL);
        content.addView(axes);content.addView(detail);scroll.addView(content);
        box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        dialog=new AlertDialog.Builder(a).setTitle(source.title).setView(box)
                .setPositiveButton("关闭",null).create();
        dialog.setOnDismissListener(window->{if(request!=null)request.cancel();});
        back.setOnClickListener(v->move(-1));next.setOnClickListener(v->move(1));search.setOnClickListener(v->read(0,null));
        term.setOnEditorActionListener((v,i,event)->{read(0,null);return true;});
        legacy.setOnCheckedChangeListener((v,enabled)->read(0,null));
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,(int)(.85*a.getResources().getDisplayMetrics().heightPixels));
        read(0,null);
    }
    private Button add(LinearLayout nav,String label){
        Button b=new Button(activity);b.setText(label);b.setTextSize(13);b.setPadding(0,0,0,0);
        nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    void close(){dialog.dismiss();}
    private void move(int delta){
        if(page==null||oldLoop!=legacy.isChecked()||!lastFilter.equals(term.getText().toString().trim()))read(0,null);
        else read(page.index+delta,page.anchor);
    }
    private void read(int pageIndex,String anchor){
        if(request!=null)request.cancel();
        CancellationSignal signal=new CancellationSignal();request=signal;
        final String key=lastFilter=term.getText().toString().trim();
        final boolean old=oldLoop=legacy.isChecked();
        page=null;axes.removeAllViews();back.setEnabled(false);next.setEnabled(false);detail.setText("正在核对这一页的原始任务…");
        File file=activity.getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
        worker.submit(()->{
            try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(activity.getApplicationContext(),file,signal);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                GenerationWindowR24.Page rows=ChartPageReadR34.read(signal,ui,15000,
                        local->{
                            switch(source){
                                case LEGACY:return LegacyGenomeWindowR24.page(db,old,key,pageIndex,anchor,local);
                                case CALIBRATION:return ShadowCalibrationR24.page(db,old,key,pageIndex,anchor,local);
                                case HEALTH:return com.ethk3.novaonepro.strategyv2.HealthWindowR24.read(db,key,local);
                                case QUALIFICATION:return com.ethk3.novaonepro.strategyv2.QualificationWindowR24.page(db,key,pageIndex,anchor,local);
                                case TRAIN:return com.ethk3.novaonepro.strategyv2.TrainingWindowR24.page(db,old,key,pageIndex,anchor,local);
                                case COHORT:return com.ethk3.novaonepro.strategyv2.CohortWindowR24.page(db,old,key,pageIndex,anchor,local);
                                case ATOM:case COMPONENT:return com.ethk3.novaonepro.strategyv2.AtomWindowR24.page(db,source==Source.COMPONENT,old,key,pageIndex,anchor,local);
                                default:return GenerationWindowR24.page(db,old,key,pageIndex,anchor,local);
                            }
                        });
                ui.post(()->{
                    if(!current(signal))return;
                    for(ResearchVisualDataR82.Panel p:rows.axes){
                        TextView title=new TextView(activity);title.setTextSize(16);
                        title.setText(p.title+(p.canDraw()?"":" · 暂无可绘原件"));
                        axes.addView(title);
                        if(p.canDraw())axes.addView(ChartMountR24.create(activity,p));
                    }
                    page=rows;detail.setText(rows.body);scroll.scrollTo(0,0);
                    back.setEnabled(rows.index>0);next.setEnabled(rows.index+1<rows.count);
                });
            }catch(Exception error){
                String reason="SOURCE_CHANGED".equals(error.getMessage())?"记录已变化，请重新查询首行。":
                        "无法读取本页，请重试。"+error.getClass().getSimpleName();
                ui.post(()->{if(current(signal))detail.setText(reason);});
            }
        });
    }
    private boolean current(CancellationSignal signal){
        return signal==request&&!signal.isCanceled()&&dialog.isShowing()&&!activity.isFinishing()&&!activity.isDestroyed();
    }
}
