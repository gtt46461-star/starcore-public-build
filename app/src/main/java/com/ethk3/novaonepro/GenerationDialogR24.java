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
    private final boolean cohorts;
    GenerationDialogR24(Activity a,Handler ui,ExecutorService worker,boolean cohorts){
        this.cohorts=cohorts;
        activity=a;this.ui=ui;this.worker=worker;
        LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);
        int padding=(int)(14*a.getResources().getDisplayMetrics().density);
        box.setPadding(padding,0,padding,0);
        term=new EditText(a);
        term.setHint(cohorts?"输入 G 代次或出生原件关键词":"输入代号、完整策略或数据集标识");
        term.setSingleLine();term.setTextSize(14);box.addView(term);
        legacy=new CheckBox(a);legacy.setText("查旧循环 MAIN");box.addView(legacy);
        LinearLayout nav=new LinearLayout(a);box.addView(nav);
        back=add(nav,"上一页");Button search=add(nav,"查询");next=add(nav,"下一页");
        scroll=new ScrollView(a);detail=new TextView(a);detail.setTextSize(14);
        detail.setTextIsSelectable(true);detail.setPadding(0,padding,0,padding);
        scroll.addView(detail);
        box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        dialog=new AlertDialog.Builder(a).setTitle(cohorts?"出生同期群与回放成本":"历史留出与确认记录").setView(box)
                .setPositiveButton("关闭",null).create();
        dialog.setOnDismissListener(window->{if(request!=null)request.cancel();});
        back.setOnClickListener(v->move(-1));next.setOnClickListener(v->move(1));search.setOnClickListener(v->read(0,null));
        term.setOnEditorActionListener((v,i,event)->{read(0,null);return true;});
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
        page=null;back.setEnabled(false);next.setEnabled(false);detail.setText("正在核对这一页的原始任务…");
        File file=activity.getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
        worker.submit(()->{
            try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(activity.getApplicationContext(),file,signal);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                GenerationWindowR24.Page rows=ChartPageReadR34.read(signal,ui,15000,
                        local->cohorts?com.ethk3.novaonepro.strategyv2.CohortWindowR24.page(db,old,key,pageIndex,anchor,local)
                                :GenerationWindowR24.page(db,old,key,pageIndex,anchor,local));
                ui.post(()->{
                    if(!current(signal))return;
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
