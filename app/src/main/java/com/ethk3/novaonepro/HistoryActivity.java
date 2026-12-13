package com.ethk3.novaonepro;

import android.app.Activity;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.io.IOException;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;

/** R900 draw-first history: raw开奖 is always visible; prediction/settlement/OOS are joined when present. */
public final class HistoryActivity extends Activity {
    private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    private final java.util.concurrent.ExecutorService reads = java.util.concurrent.Executors.newSingleThreadExecutor();
    private volatile boolean destroyed;
    private long requestGeneration;

    private HistoryListAdapter adapter;
    private final ArrayList<String> anchors=new ArrayList<>();
    private String ceiling,stamp,nextAnchor="";
    private CancellationSignal active;
    private ListView history;
    private Button refresh;
    private int restorePosition,restoreTop;
    private static final long HEAD_CHECK_MS=30000L;
    private final Runnable checkLatest=this::checkLatest;
    private CancellationSignal checking;
    private TextView pageText;
    private Button previous, next;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_history);
        adapter = new HistoryListAdapter(this);
        ListView list = (ListView) findViewById(R.id.list_v49_history);
        list.setAdapter(adapter);
        history=list;
        if(state!=null){
            ceiling=state.getString("ceiling");
            stamp=state.getString("stamp");
            ArrayList<String> saved=state.getStringArrayList("anchors");
            if(saved!=null&&stamp!=null&&ceiling!=null)anchors.addAll(saved);
            restorePosition=state.getInt("position");
            restoreTop=state.getInt("listTop");
        }
        pageText = (TextView) findViewById(R.id.txt_history_page);
        previous = (Button) findViewById(R.id.btn_history_previous);
        next = (Button) findViewById(R.id.btn_history_next);
        refresh=findViewById(android.R.id.button1);
        refresh.setOnClickListener(v->{
            ceiling=stamp=null;
            anchors.clear();
            go();
        });
        previous.setOnClickListener(v->backPage());
        next.setOnClickListener(v->{
            if(active==null&&!nextAnchor.isEmpty()){
                anchors.add(nextAnchor);
                go();
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener(){
            public void onItemClick(AdapterView<?> p,View v,int position,long id){
                Object item=adapter.getItem(position);
                if(item instanceof HistoryListAdapter.Row){ HistoryListAdapter.Row r=(HistoryListAdapter.Row)item; DiagnosisActivity.openText(HistoryActivity.this,r.issue,r.body); }
            }});
    }

    @Override protected void onStart(){super.onStart();load();}
    @Override protected void onStop(){
        rememberPosition();
        invalidateRequest();
        super.onStop();
    }
    private void rememberPosition(){
        if(active==null&&history.getChildCount()>0){
            restorePosition=history.getFirstVisiblePosition();
            restoreTop=history.getChildAt(0).getTop()-history.getPaddingTop();
        }
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        rememberPosition();
        out.putString("ceiling",ceiling);out.putString("stamp",stamp);
        out.putStringArrayList("anchors",new ArrayList<>(anchors));
        out.putInt("position",restorePosition);out.putInt("listTop",restoreTop);
    }
    private void backPage(){
        if(active==null&&!anchors.isEmpty()){anchors.remove(anchors.size()-1);go();}
    }
    @Override public void onBackPressed(){
        if(previous.isEnabled())backPage();
        else super.onBackPressed();
    }
    private void go(){restorePosition=restoreTop=0;load();}
    private void invalidateRequest(){
        ++requestGeneration;
        timer.removeCallbacks(checkLatest);
        if(checking!=null)checking.cancel();
        checking=null;
        if(active!=null)active.cancel();
        active=null;
    }

    // While the page stays visible there may be no next button to trigger a fresh head read.
    // Only read the indexed head. Do not reload rows, move the cursor or change the ceiling.
    private void checkLatest(){
        if(destroyed||isFinishing()||ceiling==null||active!=null||checking!=null)return;
        final long generation=requestGeneration;
        final String upper=ceiling;
        final CancellationSignal probe=checking=new CancellationSignal();
        reads.execute(()->{
            boolean changed=false;
            try{
                File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
                if(file.isFile()&&!probe.isCanceled()){
                    try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,probe);
                        SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                        changed=ChartPageReadR34.read(probe,timer,3000,
                                item->HistoryWindowR24.head(db,item).compareTo(upper)>0);
                    }
                }
            }catch(IOException|RuntimeException unavailable){
                // The visible snapshot remains pinned. Retry only the advisory head query.
            }
            final boolean newer=changed;
            runOnUiThread(()->{
                if(generation!=requestGeneration||destroyed||isFinishing())return;
                checking=null;
                if(newer)pageText.append("\n有新开奖，刷新查看");
                else timer.postDelayed(checkLatest,HEAD_CHECK_MS);
            });
        });
    }

    private void load() {
        if(destroyed)return;
        invalidateRequest();
        final String upper=ceiling,version=stamp,before=anchors.isEmpty()?"":anchors.get(anchors.size()-1);
        final int page=anchors.size()+1;
        final long generation=requestGeneration;
        final CancellationSignal cancel=active=new CancellationSignal();
        nextAnchor="";
        previous.setEnabled(false);next.setEnabled(false);refresh.setEnabled(false);
        adapter.replace(null);
        pageText.setText("正在读取第 "+page+" 页…");
        reads.execute(()->{
            if(destroyed||cancel.isCanceled())return;
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try{
                File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
                final HistoryWindowR24.Result result;
                if(!file.isFile()){
                    result=new HistoryWindowR24.Result();
                    result.top="";result.version="absent";result.changed=version!=null&&!"absent".equals(version);
                }else try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,cancel);
                          SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    result=ChartPageReadR34.read(cancel,timer,15000,
                            item->HistoryWindowR24.read(db,upper,before,version,item));
                }
                runOnUiThread(()->{
                    if(destroyed||isFinishing()||generation!=requestGeneration)return;
                    active=null;refresh.setEnabled(true);
                    if(result.changed){pageText.setText("历史数据已变化，请刷新后重新浏览");return;}
                    stamp=result.version;ceiling=result.top;nextAnchor=result.next;
                    adapter.replace(result.rows);
                    history.setSelectionFromTop(restorePosition,restoreTop);
                    pageText.setText((result.rows.isEmpty()?"暂无开奖":"第 "+page+" 页 · "+result.rows.size()+" 期 · 截至 "+ceiling)
                            +(result.newer?"\n有新开奖，刷新查看":""));
                    previous.setEnabled(page>1);next.setEnabled(!nextAnchor.isEmpty());
                    if(!result.newer)timer.postDelayed(checkLatest,HEAD_CHECK_MS);
                });
            }catch(IOException|RuntimeException failure){
                if(failure instanceof OperationCanceledException&&cancel.isCanceled())return;
                runOnUiThread(()->{
                    if(destroyed||isFinishing()||generation!=requestGeneration)return;
                    active=null;refresh.setEnabled(true);previous.setEnabled(page>1);
                    pageText.setText(failure instanceof OperationCanceledException?"读取超时，请刷新重试":"读取失败，请刷新重试 · "+failure.getClass().getSimpleName());
                });
            }
        });
    }

    static HistoryListAdapter.Row toRow(Cursor c){
        String issue=safe(c.getString(0));
        String actual=ten(c,1);
        long openTime=c.getLong(11); String source=safe(c.getString(12));
        int pos=c.getInt(13), p1=c.getInt(14),p2=c.getInt(15),p3=c.getInt(16);
        double selectedP=c.getDouble(17); String lane=safe(c.getString(18)), action=safe(c.getString(19));
        boolean settled=c.getInt(20)==1; int hit=c.getInt(21); String reject=safe(c.getString(22)), contract=safe(c.getString(23));
        String taskClass=safe(c.getString(24)), taskStatus=safe(c.getString(25)), terminal=safe(c.getString(26)); int attempts=c.getInt(27); String taskError=safe(c.getString(28));
        int strict=c.getInt(29); String oosError=safe(c.getString(30));
        boolean hasPred=pos>=1 && pos<=10 && p1>0 && p2>0 && p3>0;
        String result=!hasPred?"开奖已入库｜本期无合法赛前预测":(!settled?"SHADOW待结算":(hit==1?"SHADOW命中":"SHADOW未中"));
        if(taskStatus.indexOf("FAILED")>=0||terminal.indexOf("FAIL")>=0) result="结算异常｜"+result;
        HistoryListAdapter.Row r=new HistoryListAdapter.Row(); r.id=stableId(issue); r.issue="期="+issue; r.result=result;
        r.action="开奖号码："+actual+(hasPred?"\n赛前冻结：P"+pos+" "+UiFormatter.numberGroup(p1,p2,p3):"\n赛前冻结：无");
        r.probability=hasPred?"SelectedHitP="+UiFormatter.formatOptionalProbability(selectedP>=0&&selectedP<=1,selectedP,"未证明/不可用"):"SelectedHitP=N/A";
        r.detail="结算="+fallback(taskClass,"NO_TASK")+'/'+fallback(taskStatus,"NO_TASK")+"｜attempts="+attempts+"｜strictOOS="+strict;
        r.reason="Reject="+fallback(reject,"--")+"｜"+fallback(first(taskError,oosError),"无错误");
        r.body="【R900开奖历史】\nissue="+issue+"\nactual="+actual+"\nopenTime="+openTime+"\nsource="+source
                +"\n\n【赛前冻结】\nprediction="+(hasPred?("P"+pos+' '+UiFormatter.numberGroup(p1,p2,p3)):"NONE")
                +"\nlane/action="+lane+'/'+action+"\nSelectedHitP="+selectedP+"\nsettled="+settled+"\nhit="+hit
                +"\n\n【Settlement/OOS】\ntask="+taskClass+'/'+taskStatus+"\nterminal="+terminal+"\nattempts="+attempts+"\nerror="+taskError
                +"\nstrictOos="+strict+"\noosError="+oosError+"\ncontract="+contract;
        return r;
    }

    private static String ten(Cursor c,int start){ StringBuilder b=new StringBuilder(); for(int i=0;i<10;i++){ if(i>0)b.append(' '); int n=c.getInt(start+i); if(n<10)b.append('0'); b.append(n);} return b.toString(); }
    @Override protected void onDestroy(){
        destroyed=true;invalidateRequest();reads.shutdownNow();super.onDestroy();
    }
    private static long stableId(String s){ try{return Long.parseLong(s);}catch(Throwable e){return s.hashCode();} }
    private static String first(String a,String b){ return safe(a).length()>0?a:safe(b); }
    private static String fallback(String v,String f){ return safe(v).length()==0?f:v; }
    private static String safe(String s){ return s==null?"":s; }
}
