package com.ethk3.novaonepro;

import android.app.AlertDialog;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.ethk3.novaonepro.strategyv2.BoardTurnR24;
import com.ethk3.novaonepro.strategyv2.BoardTransferR24;
import com.ethk3.novaonepro.strategyv2.BoardTurnStoreR24;
import java.io.File;
import java.util.Locale;
import java.util.concurrent.*;
import static com.ethk3.novaonepro.ResearchRunCardR24.*;

/** An isolated, cancellable view of the actual generation record. */
@android.annotation.SuppressLint("SetTextI18n")
final class BoardTurnPanelR24 {
    static final int INK=0xffebf3fa,SECONDARY=0xffb8cbdf,MINT=0xff65e1c6;
    final ResearchWorkbenchActivityR30R1 owner;
    final Handler main=new Handler(Looper.getMainLooper());
    final CancellationSignal signal=new CancellationSignal();
    final LinearLayout page;
    final AlertDialog dialog;
    private Future<?> pending;
    private BoardTurnR24.Report report;
    private BoardTurnR24.Half half;
    private final Button[] switches=new Button[3];
    private LinearLayout result;
    private MatrixView matrix;
    private LinearLayout feedback,spatial;
    private Button compareButton,relationButton;
    private BoardTransferR24.Scale scale;
    private TextView selection;
    private int current=-1;
    BoardTurnPanelR24(ResearchWorkbenchActivityR30R1 a){
        owner=a;
        ScrollView scroll=new ScrollView(a);
        scroll.setBackgroundColor(0xff0b1727);
        page=new LinearLayout(a);page.setOrientation(LinearLayout.VERTICAL);
        int pad=dp(scroll,12);page.setPadding(pad,pad,pad,pad);
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        dialog=new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert)
                .setView(scroll).setPositiveButton("关闭",null).create();
        dialog.setOnDismissListener(d->cancel());
    }
    void cancel(){
        signal.cancel();
        if(pending!=null)pending.cancel(true);
    }
    void close(){cancel();dialog.dismiss();}
    private TextView text(LinearLayout area,String value,int size,int color){
        var t=new TextView(owner);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        int gap=dp(t,4);t.setPadding(0,gap,0,gap);
        area.addView(t);return t;
    }
    private Button buttonAt(LinearLayout row,String title,Runnable f){
        Button b=new Button(owner);b.setText(title);b.setTextSize(14);b.setAllCaps(false);
        b.setOnClickListener(v->f.run());button(b,false);
        var p=new LinearLayout.LayoutParams(0,-2,1f);
        int gap=dp(b,2);p.setMargins(gap,gap,gap,gap);
        row.addView(b,p);return b;
    }
    private LinearLayout row(LinearLayout area){
        var bar=new LinearLayout(owner);area.addView(bar,new LinearLayout.LayoutParams(-1,-2));return bar;
    }
    void open(ExecutorService worker){
        text(page,"十位反馈图",20,MINT);
        var state=text(page,"读取已提交的训练代…",14,SECONDARY);
        dialog.show();
        Window w=dialog.getWindow();
        if(w!=null)w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.WRAP_CONTENT);
        var app=owner.getApplicationContext();
        pending=worker.submit(()->{
            try{
                File file=app.getDatabasePath(AppConfig.DB_NAME);
                if(!file.isFile()){post(()->empty("尚未建立数据记录。"));return;}
                signal.throwIfCanceled();
                BoardTurnStoreR24.Page loaded;
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(app,file,signal);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    loaded=ChartPageReadR34.read(signal,main,10000,request->FormulaReadR24.snapshot(db,request,
                            ()->BoardTurnStoreR24.latest(db,request)));
                }
                post(()->render(loaded));
            }catch(OperationCanceledException late){
                post(()->state.setText("读取超时，关闭后可重新打开。"));
            }catch(RuntimeException|java.io.IOException failure){
                post(()->state.setText("原件暂不可读或未通过核对，本次未绘图。"));
            }
        });
    }
    private void post(Runnable r){
        if(!signal.isCanceled())main.post(()->{
            if(!signal.isCanceled()&&dialog.isShowing()&&!owner.isFinishing()&&!owner.isDestroyed())r.run();
        });
    }
    private void empty(String why){
        page.removeAllViews();text(page,"十位反馈图",20,MINT);
        text(page,why,16,INK);
        text(page,"前往公式训练查看进度。新一代完成并保存两份开奖前选择后，才能比较逐期学习和停止更新的效果。旧代不会补造选择。",14,SECONDARY);
        buttonAt(row(page),"查看公式训练",()->{close();ResearchRunCardR24.open(owner);});
    }
    void render(BoardTurnStoreR24.Page data){
        report=data.report;
        if(report==null){
            empty(data.latest<0?"尚无已结束的训练代。":"截至第 "+data.latest+" 代，最近三代暂无可用的双路原件。");
            return;
        }
        page.removeAllViews();
        text(page,"十位反馈图  ·  第 "+report.generation+" 代",20,MINT);
        if(report.generation!=data.latest)text(page,"最新为第 "+data.latest+" 代，下图取最近有原件的训练代。",13,SECONDARY);
        feedback=new LinearLayout(owner);feedback.setOrientation(LinearLayout.VERTICAL);
        spatial=new LinearLayout(owner);spatial.setOrientation(LinearLayout.VERTICAL);
        compareButton=relationButton=null;
        if(report.transfer()!=null){
            var mode=row(page);
            compareButton=buttonAt(mode,"选位反馈",()->relation(-1));
            relationButton=buttonAt(mode,"跨位关联",()->relation(report.transfer().scales().size()-1));
        }
        page.addView(feedback);page.addView(spatial);spatial.setVisibility(View.GONE);
        text(feedback,"训练段内 "+report.paths()+" 条路径　·　按路径和期次计\n每期仅统计原选位置及三个号，不计入正式结算。",14,INK);
        var bar=row(feedback);
        String[] names={"全段","前段","后段"};
        for(int i=0;i<3;i++){int k=i;switches[i]=buttonAt(bar,names[k],()->choose(k));}
        result=new LinearLayout(owner);result.setOrientation(LinearLayout.VERTICAL);feedback.addView(result);
        relation(-1);
        text(feedback,"试验按完整日期分段。出号日期可以重叠。停更仍读取已知历史，逐期学习只使用已经收到的结果。",13,SECONDARY);
        text(feedback,"整代有 "+report.declined()+" 条挑战路径因前后段持续受损未获优先。后续公式可能另学选位规则。\n数据 "+report.dataset.substring(0,12),13,SECONDARY);
    }
    private void relation(int index){
        var p=report.transfer();
        boolean show=index>=0;
        if(compareButton!=null){
            button(compareButton,!show);button(relationButton,show);
            feedback.setVisibility(show?View.GONE:View.VISIBLE);
            spatial.setVisibility(show?View.VISIBLE:View.GONE);
        }
        if(!show){choose(0);return;}
        spatial.removeAllViews();
        current=-1;
        scale=p.scales().get(index);
        text(spatial,"位置关联　·　回溯 "+p.lag+" 期",16,MINT);
        text(spatial,"核对 "+p.tested()+" 个其他间隔，其中 "+p.eligible()+" 个在多个尺度重复。"
                +BoardTransferR24.status(p)+"。",14,INK);
        var bar=row(spatial);
        for(int i=0;i<p.scales().size();i++){
            int at=i;
            var b=buttonAt(bar,Integer.toString(p.scales().get(i).span),()->relation(at));
            button(b,at==index);
        }
        text(spatial,"以上为可分段的目标期数。前段可用 "+scale.first+" 期，后段 "+scale.last+" 期。两段之间留出 "+(p.lag+1)+" 期，未共用输入。",13,SECONDARY);
        if(!scale.supported()){
            text(spatial,"本窗口可比较的完整开奖不足，未计算。",15,INK);
            return;
        }
        text(spatial,"左侧为当前所在位置，上方为下一期研究的位置。格子显示跨段关联减去错期对照。",13,INK);
        matrix=new MatrixView();spatial.addView(matrix,new LinearLayout.LayoutParams(-1,-2));
        text(spatial,"青色为高于对照，橙色为低于对照，灰蓝色为持平。\n全图均值 "+score(scale.signal())+"　错期 "+score(scale.rotated()),13,SECONDARY);
        selection=text(spatial,"",14,INK);selection.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        var step=row(spatial);
        buttonAt(step,"上一格",()->step(-1));buttonAt(step,"下一格",()->step(1));step(1);
        text(spatial,"比较号码从之前位置到当期位置的移动，和下一期各位置承接的移动。扣除两端各自的频次，再计算前后段是否重复。对照保留每期十个号的完整排列，只将第二段结果错开半段。",13,SECONDARY);
        text(spatial,"图上数值为关联内积乘一百万取整，用于提名路径。它不表示命中概率、因果或正式资格。",13,SECONDARY);
    }
    private static String score(int x){return x>0?"+"+x:Integer.toString(x);}
    private static String shortScore(int x){
        return Math.abs(x)<1000?score(x):String.format(Locale.ROOT,"%+.1fk",x/1000.);
    }
    static String rate(int n,int h){
        return n==0?"无信号":h+"/"+n+String.format(Locale.ROOT,"  %.1f%%",100.*h/n);
    }
    private void choose(int option){
        for(int k=0;k<3;k++)button(switches[k],option==k);
        result.removeAllViews();current=-1;scale=null;
        var h=half=option==0?report.whole():report.half(option-1);
        text(result,"全部信号",16,MINT);
        text(result,"逐期学习　"+rate(h.times(true),h.hits(true))
                +"\n停止更新　"+rate(h.times(false),h.hits(false)),15,INK);
        if(h.common()>0){
            text(result,"共同出号  "+h.common()+" 次　·　挽回 "+h.recovered()+"　丢失 "+h.lost(),15,MINT);
            text(result,"换位置 "+h.crossed()+" 次　·　同位换号 "+h.newNumbers()+" 次"
                    +"\n左侧为停更位置，上方为学习后位置。点格查看。",13,SECONDARY);
            matrix=new MatrixView();
            result.addView(matrix,new LinearLayout.LayoutParams(-1,-2));
            text(result,"数字为共同出号次数　青色净增　橙色净减\n灰蓝色持平　深色无信号",12,SECONDARY);
            selection=text(result,"",14,INK);selection.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            var step=row(result);
            buttonAt(step,"上一格",()->step(-1));buttonAt(step,"下一格",()->step(1));
            step(1);
            text(result,"共同期逐期学习　"+rate(h.common(),h.learned())
                    +"\n共同期停止更新　"+rate(h.common(),h.stopped()),14,SECONDARY);
        }else text(result,"本段没有共同出号。无法计算选位变化。",14,SECONDARY);
        text(result,"仅一侧出号",16,MINT);
        String[] labels={"学习出号，停更放弃","停更出号，学习放弃","学习出号，停更缺票","停更出号，学习缺票"};
        for(int i=0;i<labels.length;i++)
            text(result,labels[i]+"　"+rate(h.single(i,false),h.single(i,true)),14,SECONDARY);
        text(result,"缺票表示另一侧没有可核对的选位，放弃表示有选位但没有发信号。",13,SECONDARY);
    }
    private void step(int direction){
        int k=current;
        for(int j=0;j<100;j++){
            k=(k+direction+100)%100;
            if(scale!=null||half.countAt(k)>0){select(k);return;}
        }
    }
    void select(int k){
        if(k<0||k>=100)return;
        current=k;
        int row=1+k/10,column=1+k%10;
        if(scale!=null){
            selection.setText("第 "+row+" 位 → 下一期第 "+column+" 位"
                    +"\n关联 "+score(scale.edge(k))+"　错期 "+score(scale.contrast(k))
                    +"　差 "+score(scale.edge(k)-scale.contrast(k)));
            matrix.invalidate();return;
        }
        var h=half;
        int n=h.countAt(k);
        String effect=row==column?"同位换号 "+h.changedAt(k)+" 次":"换位 "+n+" 次";
        selection.setText("停更第 "+row+" 位 → 学习后第 "+column+" 位"
                +(n==0?"\n这一格没有共同信号。":"\n"+effect+"　挽回 "+h.savedAt(k)+"　丢失 "+h.lostAt(k)
                +"\n学习后 "+rate(n,h.learnedAt(k))+"　停更 "+rate(n,h.fixedAt(k))));
        matrix.invalidate();
    }
    final class MatrixView extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final String[] labels=new String[100];
        int pressed=-1;
        final BoardTransferR24.Scale source=scale;
        final BoardTurnR24.Half flow=half;
        MatrixView(){
            super(owner);
            for(int k=0;k<100;k++)labels[k]=source==null?
                    flow.countAt(k)==0?"":Integer.toString(flow.countAt(k)):
                    shortScore(source.edge(k)-source.contrast(k));
            paint.setTextAlign(Paint.Align.CENTER);
            setContentDescription(source==null?"十位反馈矩阵。可用上一格、下一格依次查看所有非空格。":
                    "跨位关联矩阵。可用上一格、下一格查看原值及对照。");
            setClickable(true);
        }
        @Override protected void onMeasure(int w,int h){
            int width=MeasureSpec.getSize(w);
            setMeasuredDimension(width,Math.min(width,dp(this,450)));
        }
        private float unit(){return Math.min(getWidth(),getHeight())/11f;}
        private float left(){return (getWidth()-unit()*11)/2f;}
        @Override protected void onDraw(Canvas canvas){
            float u=unit(),x=left();
            if(u<=0)return;
            paint.setStyle(Paint.Style.FILL);paint.setTextSize(u*.43f);paint.setColor(SECONDARY);
            float adjust=-(paint.ascent()+paint.descent())*.5f;
            for(int j=0;j<10;j++){
                String label=Integer.toString(j+1);
                canvas.drawText(label,x+(1.5f+j)*u,u*.5f+adjust,paint);
                canvas.drawText(label,x+u*.5f,(1.5f+j)*u+adjust,paint);
            }
            for(int k=0;k<100;k++){
                float l=x+(1+k%10)*u,t=(1+k/10)*u;
                int n=source==null?flow.countAt(k):1;
                int diff=source==null?flow.savedAt(k)-flow.lostAt(k):source.edge(k)-source.contrast(k);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(n==0?0xff122237:diff>0?0xff11665e:diff<0?0xff894828:0xff39506a);
                canvas.drawRoundRect(l+1,t+1,l+u-1,t+u-1,u*.1f,u*.1f,paint);
                if(n>0){
                    paint.setColor(INK);paint.setTextSize(u*.48f);
                    float width=paint.measureText(labels[k]);
                    if(width>u*.83f)paint.setTextSize(paint.getTextSize()*u*.83f/width);
                    canvas.drawText(labels[k],l+u*.5f,t+u*.5f-(paint.ascent()+paint.descent())*.5f,paint);
                }
                if(k==current){
                    paint.setStyle(Paint.Style.STROKE);paint.setColor(INK);paint.setStrokeWidth(u*.065f);
                    canvas.drawRoundRect(l+1,t+1,l+u-1,t+u-1,u*.1f,u*.1f,paint);
                }
            }
        }
        int cell(float x,float y){
            float u=unit();
            if(u<=0||x<left()+u||x>=left()+11*u||y<u||y>=11*u)return -1;
            return 10*((int)(y/u)-1)+(int)((x-left())/u)-1;
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            int k=cell(e.getX(),e.getY());
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:pressed=k;return k>=0;
                case MotionEvent.ACTION_CANCEL:pressed=-1;break;
                case MotionEvent.ACTION_UP:if(k>=0&&pressed==k)performClick();pressed=-1;break;
            }
            return true;
        }
        @Override public boolean performClick(){
            super.performClick();
            if(pressed>=0)select(pressed);else step(1);
            return true;
        }
    }
}
