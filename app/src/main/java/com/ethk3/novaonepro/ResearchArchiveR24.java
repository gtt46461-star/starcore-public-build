package com.ethk3.novaonepro;

import android.app.Dialog;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.os.*;
import android.widget.*;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import com.ethk3.novaonepro.strategyv2.ResearchGraphSpecsR30R1;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.Panel;

/** User-directed browsing of retained records. Archives are independent of
 * the current slot. Reading a historical frame cannot produce a new head. */
@android.annotation.SuppressLint("SetTextI18n")
final class ResearchArchiveR24 {
    private static final String SOURCE=" FROM r30r1_chart_cache c JOIN r30r1_analysis_run r ON c.run_id=r.run_id "+
            "WHERE c.view_id=? AND r.status='COMMITTED' ";
    static final class Entry {
        final long row;
        final String frame;
        Entry(Cursor c){row=c.getLong(0);frame=c.getString(1);}
    }
    static final class Read {
        final long cap;
        final Entry selected,older,newer;
        final String description;
        final Panel panel;
        Read(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,long ceiling,Entry requested,CancellationSignal stop){
            if(stop!=null)stop.throwIfCanceled();
            String cols="SELECT c.rowid,c.frame_id,r.run_id,r.dataset_hash,r.role,r.source_commit,r.source_revision,"+
                    "r.from_ordinal,r.through_ordinal,r.recorded_at";
            try(Cursor c=db.rawQuery(cols+SOURCE+(requested==null?"ORDER BY c.rowid DESC LIMIT 1":
                    "AND c.rowid=? AND c.frame_id=? AND c.rowid<=? LIMIT 1"),requested==null?
                    new String[]{spec.id}:new String[]{spec.id,""+requested.row,requested.frame,""+ceiling},stop)){
                if(!c.moveToFirst()){
                    if(requested!=null)throw new IllegalStateException("ARCHIVE_SOURCE_CHANGED");
                    cap=0;selected=older=newer=null;panel=null;description="尚未保存此图的研究帧。";return;
                }
                selected=new Entry(c);
                cap=requested==null?selected.row:ceiling;
                description="保存的研究帧 · "+c.getString(4)+" · 修订 "+c.getLong(6)+"\n"+
                        c.getLong(7)+" 至 "+c.getLong(8)+" · 记录时间 "+new java.util.Date(c.getLong(9))+
                        "\n数据集 "+c.getString(3)+"\n构建 "+c.getString(5)+"\n原件 "+c.getString(2)+"\n展示帧 "+selected.frame;
            }
            older=adjacent(db,spec,false,stop);
            newer=adjacent(db,spec,true,stop);
            Panel item;
            try{
                item=ResearchWorkbenchRepositoryR30R1.readFrame(db,spec,selected.frame,stop,Collections.singletonMap("archive",true));
            }catch(OperationCanceledException canceled){throw canceled;}
            catch(RuntimeException invalid){
                item=ResearchWorkbenchRepositoryR30R1.missing(spec,"READ_ERROR","无法核实已保存的帧 · "+invalid.getMessage());
            }
            panel=item;
        }
        private Entry adjacent(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,boolean forward,CancellationSignal stop){
            String sql="SELECT c.rowid,c.frame_id"+SOURCE+"AND c.rowid<=? AND c.rowid"+
                    (forward?">? ORDER BY c.rowid ASC":"<? ORDER BY c.rowid DESC")+" LIMIT 1";
            try(Cursor c=db.rawQuery(sql,new String[]{spec.id,String.valueOf(cap),String.valueOf(selected.row)},stop)){
                return c.moveToFirst()?new Entry(c):null;
            }
        }
    }

    private final ResearchWorkbenchActivityR30R1 activity;
    private final ResearchGraphSpecsR30R1.Spec spec;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Dialog dialog;
    private final LinearLayout frame;
    private final ScrollView scroll;
    private final CancellationSignal signal=new CancellationSignal();
    private final Button older,newer,restart;
    private android.app.AlertDialog detail;
    private Read current;
    private boolean closed,busy;

    ResearchArchiveR24(ResearchWorkbenchActivityR30R1 a,ResearchGraphSpecsR30R1.Spec s){
        activity=a;spec=s;dialog=new Dialog(a);
        LinearLayout root=new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.rgb(11,23,39));
        root.addView(a.text(s.id+" · 已保存记录\n按入库顺序查阅，仅供回查。",15));
        LinearLayout nav=new LinearLayout(a);
        newer=new Button(a);older=new Button(a);restart=new Button(a);
        newer.setText("较新");older.setText("较早");restart.setText("最近");
        newer.setOnClickListener(v->load(current.newer));older.setOnClickListener(v->load(current.older));
        restart.setOnClickListener(v->load(null));
        for(Button b:new Button[]{newer,older,restart})nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(nav);
        scroll=new ScrollView(a);
        frame=new LinearLayout(a);
        frame.setOrientation(LinearLayout.VERTICAL);scroll.addView(frame);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button close=new Button(a);close.setText("返回当前研究");close.setOnClickListener(v->dismiss());
        root.addView(close);dialog.setContentView(root);
        dialog.setOnDismissListener(d->finish());
    }
    void show(){
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);
        load(null);
    }
    void dismiss(){finish();dialog.dismiss();}
    private void finish(){
        if(closed)return;
        closed=true;
        signal.cancel();worker.shutdownNow();ui.removeCallbacksAndMessages(null);
        if(detail!=null)detail.dismiss();
    }
    private void load(Entry entry){
        if(busy||closed)return;
        busy=true;
        newer.setEnabled(false);older.setEnabled(false);restart.setEnabled(false);
        frame.removeAllViews();frame.addView(activity.text("正在核对原件……",14));
        long cap=entry==null?Long.MAX_VALUE:current.cap;
        worker.submit(()->{
            try{
                File file=activity.getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
                if(!file.isFile())throw new java.io.IOException("NO_SOURCE");
                Read result;
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(activity.getApplicationContext(),file,signal);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    result=ChartPageReadR34.read(signal,ui,5000,item->new Read(db,spec,cap,entry,item));
                }
                ui.post(()->bind(result));
            }catch(RuntimeException|java.io.IOException failure){
                ui.post(()->{
                    if(closed)return;
                    busy=false;
                    restart.setEnabled(true);
                    frame.removeAllViews();
                    frame.addView(activity.text("本次读取未完成，请从最近记录重新核对。 "+failure.getMessage(),14));
                });
            }
        });
    }
    private void bind(Read result){
        if(closed||activity.isFinishing()||activity.isDestroyed())return;
        current=result;busy=false;
        frame.removeAllViews();
        TextView owner=activity.text(result.description,13);owner.setTextIsSelectable(true);
        frame.addView(owner);
        older.setEnabled(result.older!=null);newer.setEnabled(result.newer!=null);restart.setEnabled(true);
        Panel p=result.panel;
        if(p!=null){
            frame.addView(activity.text(p.title+" · "+p.window,14));
            if(p.lag!=null)frame.addView(new LagGraphR24(activity,p.lag));
            else if(p.canDraw())frame.addView(new ResearchChartViewR82(activity,p));
            if(p.intersection!=null){
                Button b=new Button(activity);b.setText("核对双路、交集及每期出手");
                b.setOnClickListener(v->detail=IntersectionDialogR24.show(activity,p.intersection));
                frame.addView(b);
            }
            TextView note=activity.text(p.status+"\n"+p.note,13);note.setTextIsSelectable(true);frame.addView(note);
        }
        scroll.scrollTo(0,0);
    }
}
