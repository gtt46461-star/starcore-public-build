package com.ethk3.novaonepro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.concurrent.*;
import static com.ethk3.novaonepro.AssetDirectoryR24.*;
import static com.ethk3.novaonepro.FormulaPlotR24.*;

/** No acquisition or qualification runs on this screen. The only permission
 * operation available here is the existing process-wide stop request. */
public final class AssetDirectoryActivityR24 extends Activity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService reads=Executors.newSingleThreadExecutor();
    private Future<?> work;
    private CancellationSignal cancel;
    private int page,ticket,position;
    private String target="";
    private AssetDirectoryR24 view;
    private TextView status;
    private ListView list;
    private LinearLayout navigator,tabs;
    private HorizontalScrollView scroller;
    private AlertDialog dialog;
    private int dp(int px){return Math.round(px*getResources().getDisplayMetrics().density);}
    private TextView label(int size,int color){
        TextView v=new TextView(this);
        v.setTextSize(size);v.setTextColor(color);v.setLineSpacing(dp(3),1);
        v.setPadding(dp(12),dp(9),dp(12),dp(9));return v;
    }
    private Button button(LinearLayout row,String value,boolean active,Runnable action){
        Button b=new Button(this);
        b.setText(value);b.setAllCaps(false);b.setTextSize(14);b.setSelected(active);
        b.setGravity(Gravity.CENTER);b.setMinimumWidth(0);b.setMinWidth(0);b.setMinimumHeight(dp(48));
        b.setPadding(dp(8),dp(5),dp(8),dp(5));b.setTextColor(active?0xff052e39:INK);
        GradientDrawable bg=new GradientDrawable();bg.setColor(active?AQUA:0xff20374d);bg.setCornerRadius(dp(10));b.setBackground(bg);
        b.setOnClickListener(v->action.run());
        boolean fit=row==tabs;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(fit?-2:0,-2,fit?0f:1f);
        p.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(b,p);return b;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        setTitle("资产全程核对");
        if(state!=null){
            page=Math.max(0,Math.min(FACTORS,state.getInt("page",0)));
            target=state.getString("issue","");position=state.getInt("position",0);
        }
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0b1727);
        root.setPadding(dp(6),dp(4),dp(6),dp(4));
        LinearLayout header=new LinearLayout(this);root.addView(header,-1,-2);
        button(header,"刷新核对",false,()->show(page,target,0));
        button(header,"公式盈亏",false,()->startActivity(new Intent(this,FormulaStatisticsActivityR24.class)
                .putExtra("openFormalAccount",true)));
        button(header,"全部关闭",false,()->{
            RevocationR24.request(getApplicationContext());
            Toast.makeText(this,"已拦截本进程新动作，正在关闭全部来源",Toast.LENGTH_LONG).show();
        }).setTextColor(ROSE);
        scroller=new HorizontalScrollView(this);tabs=new LinearLayout(this);scroller.addView(tabs);
        root.addView(scroller,-1,-2);
        navigator=new LinearLayout(this);root.addView(navigator,-1,-2);
        status=label(15,AQUA);status.setTag("asset_summary_r24");status.setTypeface(Typeface.DEFAULT_BOLD);root.addView(status,-1,-2);
        list=new ListView(this);list.setDividerHeight(dp(4));
        list.setOnItemClickListener((v,item,index,id)->{
            if(view!=null&&index<view.cards.size())detail(view.cards.get(index));
        });
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    @Override protected void onStart(){super.onStart();show(page,target,position);}
    @Override protected void onSaveInstanceState(Bundle state){
        state.putInt("page",page);state.putString("issue",target);
        state.putInt("position",position());super.onSaveInstanceState(state);
    }
    private int position(){return view==null?position:Math.max(0,list.getFirstVisiblePosition());}
    private void retire(){
        ticket++;
        if(cancel!=null)cancel.cancel();
        if(work!=null)work.cancel(true);
        if(dialog!=null){dialog.dismiss();dialog=null;}
    }
    @Override protected void onStop(){position=position();retire();super.onStop();}
    @Override protected void onDestroy(){retire();reads.shutdownNow();super.onDestroy();}
    private void detail(Card card){
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(CARD);
        TextView text=label(15,INK);text.setTextIsSelectable(true);text.setText(card.detail);scroll.addView(text);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(card.title).setView(scroll).setNegativeButton("返回",null);
        if(!card.target.isEmpty())b.setPositiveButton("查看本期仲裁",(d,i)->show(POOL,card.target,0));
        dialog=b.show();
    }
    private void jump(){
        EditText field=new EditText(this);field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setHint("输入完整期号");field.setText(target);field.selectAll();
        AlertDialog a=new AlertDialog.Builder(this).setTitle("查找仲裁原件").setView(field)
                .setNegativeButton("取消",null).setPositiveButton("核对",null).show();
        dialog=a;
        a.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String issue=field.getText().toString().trim();
            if(!TargetIssueResolver.isValid(issue)){field.setError("期号无效");return;}
            show(POOL,issue,0);
        });
    }
    private void links(){
        navigator.removeAllViews();
        navigator.setVisibility(page==POOL||page==FACTORS?View.VISIBLE:View.GONE);
        if(page==FACTORS){
            button(navigator,"上一组",false,()->show(FACTORS,view.earlier,0)).setEnabled(view!=null&&!view.earlier.isEmpty());
            button(navigator,"下一组",false,()->show(FACTORS,view.later,0)).setEnabled(view!=null&&!view.later.isEmpty());
            button(navigator,"最新一组",false,()->show(FACTORS,"",0));
            for(int i=0;i<2;i++)if(!navigator.getChildAt(i).isEnabled())navigator.getChildAt(i).setAlpha(.4f);
        }
        if(page!=POOL)return;
        button(navigator,"上期",false,()->show(POOL,view.earlier,0)).setEnabled(view!=null&&!view.earlier.isEmpty());
        button(navigator,"查期号",false,this::jump);
        button(navigator,"下期",false,()->show(POOL,view.later,0)).setEnabled(view!=null&&!view.later.isEmpty());
        button(navigator,"最新",false,()->show(POOL,"",0));
        for(int i=0;i<navigator.getChildCount();i++)if(!navigator.getChildAt(i).isEnabled())navigator.getChildAt(i).setAlpha(.4f);
    }
    private void show(int section,String issue,int index){
        retire();
        view=null;page=section;target=issue;position=index;list.setAdapter(null);
        tabs.removeAllViews();links();
        final int turn=ticket;
        for(int i=0;i<=FACTORS;i++){
            int key=i;
            Button b=button(tabs,name(i),page==key,()->show(key,"",0));
            if(i==page)scroller.post(()->{
                if(turn==ticket)scroller.scrollTo(Math.max(0,b.getLeft()-(scroller.getWidth()-b.getWidth())/2),0);
            });
        }
        status.setTextColor(MUTED);status.setText("正在核对 "+name(page)+"…");
        final File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
        CancellationSignal request=new CancellationSignal();cancel=request;
        work=reads.submit(()->{
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                if(!file.isFile()){error(turn,"数据库尚未建立");return;}
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,request);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    var result=ChartPageReadR34.read(request,ui,15000,item->{
                        try{return load(db,section,issue,item);}
                        catch(IllegalStateException drift){
                            if(!"ACCOUNT_SOURCE_CHANGED".equals(drift.getMessage()))throw drift;
                            item.throwIfCanceled();return load(db,section,issue,item);
                        }
                    });
                    ui.post(()->{
                        if(turn!=ticket||isFinishing())return;
                        view=result;target=result.issue;links();
                        status.setTextColor(AQUA);status.setText(result.summary);
                        list.setAdapter(new BaseAdapter(){
                            public int getCount(){return result.cards.size();}
                            public Card getItem(int i){return result.cards.get(i);}
                            public long getItemId(int i){return i;}
                            public int getViewTypeCount(){return 2;}
                            public int getItemViewType(int i){return i==result.chart?1:0;}
                            public View getView(int pos,View old,ViewGroup parent){
                                if(pos==result.chart)return old instanceof FactorChartR24?old:new FactorChartR24(
                                        AssetDirectoryActivityR24.this,result.study.control,result.study.variant);
                                TextView cell=old instanceof TextView?(TextView)old:label(15,INK);
                                var v=getItem(pos);
                                cell.setText(v.title);cell.setTextColor(v.warning?ROSE:INK);
                                cell.setBackgroundColor(CARD);cell.setMinHeight(dp(50));cell.setGravity(Gravity.CENTER_VERTICAL);
                                return cell;
                            }
                        });
                        if(index>0&&index<result.cards.size())list.setSelection(index);
                    });
                }
            }catch(OperationCanceledException e){error(turn,"读取超时，请刷新");}
            catch(java.io.IOException|RuntimeException problem){
                String msg=problem.getMessage();
                error(turn,"ACCOUNT_SOURCE_CHANGED".equals(msg)?"原件在读取期间发生变化，请刷新":
                        "R24_POOL_OPENING_UNAVAILABLE".equals(msg)?"无法核实 "+issue+" 的仲裁原件":
                        "R24_SHADOW_RETAINED_RANGE_TOO_WIDE".equals(msg)?"超过可核对的范围，未截断统计":
                        "无法核实本页记录 · "+problem.getClass().getSimpleName());
            }
        });
    }
    private void error(int turn,String why){
        ui.post(()->{if(turn==ticket&&!isFinishing()){status.setTextColor(ROSE);status.setText(why);}});
    }
}
