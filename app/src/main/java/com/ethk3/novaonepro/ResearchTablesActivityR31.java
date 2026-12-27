package com.ethk3.novaonepro;

import android.app.Activity;
import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;

/** Actual bounded, cancellable, read-only consumer of all sixteen logical views. */
@android.annotation.SuppressLint("SetTextI18n")
public final class ResearchTablesActivityR31 extends Activity {
    private String readTimingR24="";
    private boolean originalMode;
    private Button presentation;
    private TablePresentationR24 shown;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private CancellationSignal cancellation;private Future<?> pending;
    private Spinner view;private EditText role;private TextView contents;private Button next,previous;private long offset,epoch,nextOffset;private Runnable timeout;private boolean hasMore,started;private String filterIdentity="";
    private String appliedRole="",browseVersion;
    private String nextBrowseVersion;
    private final ArrayDeque<String> savedVersions=new ArrayDeque<>();
    private TextView applied;
    private ScrollView compactPage;
    private ListView longPage;
    private final ArrayDeque<Long> pageStarts = new ArrayDeque<>();
    private final List<String> ids=new ArrayList<>(ResearchTableAdaptersR30R1.ids());
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        worker.execute(TableWindowR24::prepareReader);
        if(state!=null){originalMode=state.getBoolean("originalMode",false);offset=state.getLong("offset",0);filterIdentity=state.getString("filterIdentity","");
            appliedRole=state.getString("appliedRole","");
            browseVersion=state.getString("browseVersion");
            long[] restored=state.getLongArray("pageStarts");
            ArrayList<String> previousVersions=state.getStringArrayList("versions");
            if(restored!=null&&previousVersions!=null&&previousVersions.size()==restored.length){
                for(long start:restored)pageStarts.addLast(start);
                savedVersions.addAll(previousVersions);
            }else{offset=0;browseVersion=null;}
        }LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        view=new Spinner(this);view.setTag("r24_view");view.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,ids));root.addView(view);if(state!=null)view.setSelection(Math.max(0,Math.min(ids.size()-1,state.getInt("view",0))));
        role=new EditText(this);role.setSingleLine();role.setHint("T01/T09 角色筛选，如 SELECT；留空读取全部角色");root.addView(role);if(state!=null)role.setText(state.getString("role",""));
        role.setTag("r24_role_edit");
        applied=new TextView(this);applied.setTag("r24_applied");
        applied.setPadding(16,4,16,4);root.addView(applied);
        LinearLayout controls=new LinearLayout(this);
        for(String title:new String[]{"读取","上一页","下一页"}) {
            Button button=new Button(this);
            button.setText(title);
            if(title.equals("下一页")) next=button;
            if(title.equals("上一页")) previous=button;
            button.setOnClickListener(v -> {
                if(title.equals("读取")) {
                    appliedRole=role.getText().toString().trim();
                    browseVersion=null;
                    offset=0;
                    pageStarts.clear();savedVersions.clear();
                } else if(title.equals("上一页")) {
                    if(pageStarts.isEmpty()) return;
                    offset=pageStarts.removeLast();
                    browseVersion=savedVersions.removeLast();
                } else {
                    if(!hasMore || nextOffset<=offset) return;
                    pageStarts.addLast(offset);
                    savedVersions.addLast(browseVersion);
                    browseVersion=nextBrowseVersion;
                    offset=nextOffset;
                }
                load();
            });
            controls.addView(button,new LinearLayout.LayoutParams(0,-2,1));
        }
        presentation=new Button(this);
        presentation.setTag("r24_table_mode");
        presentation.setText(originalMode?"分行查看":"校验原文");
        presentation.setOnClickListener(v->{
            originalMode=!originalMode;
            presentation.setText(originalMode?"分行查看":"校验原文");
            if(shown!=null)displayPage();
        });
        controls.addView(presentation,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(controls);
        compactPage = new ScrollView(this);
        contents = new TextView(this);contents.setTag("r24_table_rows");
        contents.setTextIsSelectable(true);
        contents.setPadding(16,16,16,16);
        compactPage.addView(contents);
        root.addView(compactPage, new LinearLayout.LayoutParams(-1,0,1));
        longPage = new ListView(this);longPage.setTag("r24_table_list");
        longPage.setDivider(null);
        longPage.setItemsCanFocus(true);
        longPage.setVisibility(View.GONE);
        root.addView(longPage, new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        view.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View item, int at, long id) {
                if(started&&at>=0&&at<ids.size()&&!filterIdentity.startsWith(ids.get(at)+"|"))load();
            }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void displayPage(){
        showSections(originalMode?shown.original:shown.detail);
    }

    private void showContents(String text) {
        shown=null;
        showSections(TablePresentationR24.sections(text));
    }

    private void showSections(List<String> chunks) {
        if (chunks.size()==1) {
            longPage.setAdapter(null);
            longPage.setVisibility(View.GONE);
            contents.setText(chunks.get(0));
            compactPage.setVisibility(View.VISIBLE);
            compactPage.scrollTo(0,0);
            return;
        }
        // Segmentation was completed off the UI thread. Render only visible sections.
        contents.setText("");
        compactPage.setVisibility(View.GONE);
        longPage.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, chunks) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                TextView section = (TextView) super.getView(position, recycled, parent);
                if (recycled == null) section.setTextIsSelectable(true);
                return section;
            }
        });
        longPage.setVisibility(View.VISIBLE);
        longPage.setSelection(0);
    }
    private void load() {
        cancel();
        long request=epoch;
        String id=ids.get(view.getSelectedItemPosition());
        Map<String,String> filters=new LinkedHashMap<>();
        boolean filterable=id.equals("T01")||id.equals("T09");
        role.setEnabled(filterable);
        if(filterable&&!appliedRole.isEmpty())filters.put("role",appliedRole);
        String identity=id+"|"+filters.getOrDefault("role","");
        if(!identity.equals(filterIdentity)) {
            offset=0;browseVersion=null;
            pageStarts.clear();savedVersions.clear();
            filterIdentity=identity;
        }
        String selected=id+" · "+(filterable?"已应用角色 "+(appliedRole.isEmpty()?"全部":appliedRole):"此表不筛选角色");
        applied.setText(selected+" · 读取中");
        previous.setEnabled(false);next.setEnabled(false);
        long pageOffset=offset;
        String expected=browseVersion;
        hasMore=false;
        showContents(id+" · 读取第 "+(pageOffset+1)+" 行起的20行…");
        CancellationSignal signal=new CancellationSignal();cancellation=signal;
        final Runnable deadline=signal::cancel;
        timeout=deadline;
        long start=android.os.SystemClock.elapsedRealtime();
        pending=worker.submit(()->{
            long acquiring=SystemClock.elapsedRealtime();
            if(!ui.postDelayed(deadline,5000))signal.cancel();
            String result;Map<String,Object> page=null;TablePresentationR24 sheet=null;
            StringBuilder timing=new StringBuilder(id);
            java.util.function.Consumer<String> clock=phase->timing.append(" ").append(phase)
                    .append("=").append(android.os.SystemClock.elapsedRealtime()-start);
            clock.accept("START");
            try{
                File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,signal);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)) {
                    clock.accept("OPEN");
                    ui.removeCallbacks(deadline);
                    if(SystemClock.elapsedRealtime()-acquiring>=5000)signal.cancel();
                    signal.throwIfCanceled();
                    page=ChartPageReadR34.read(signal,ui,5000,
                            part->TableWindowR24.read(db,id,filters,pageOffset,20,expected,part,clock));
                }
                // Release the file and schema lease before formatting a large page.
                signal.throwIfCanceled();
                clock.accept("FORMAT");
                sheet=new TablePresentationR24(page,describe(page));
                signal.throwIfCanceled();
                result=null;
            }catch(TableWindowR24.Changed changed){page=null;result="来源或顺序已变化。点“读取”从首行重新核对。";}
             catch(OperationCanceledException cancelled){page=null;result="读取已取消，或打开、查询任一步骤超过 5 秒。点“读取”重试。";}
             catch(Exception error){page=null;result="READ_ERROR · "+error.getClass().getSimpleName()+" · "+error.getMessage();}
            ui.removeCallbacks(deadline);
            clock.accept("END");
            final String rendered=result;final TablePresentationR24 current=sheet;final Map<String,Object> completed=page;
            ui.post(()->{
                if(request!=epoch||!started||isFinishing())return;
                readTimingR24=timing.toString();
                if(timeout!=null)ui.removeCallbacks(timeout);
                timeout=null;cancellation=null;pending=null;
                if(completed==null||signal.isCanceled()){
                    showContents(completed==null?rendered:"读取已取消，或打开、查询任一步骤超过 5 秒。点“读取”重试。");
                    applied.setText(selected+" · 未核实");
                    return;
                }
                browseVersion=(String)completed.get("browseVersion");
                nextBrowseVersion=(String)completed.get("nextBrowseVersion");
                applied.setText(selected+(browseVersion.startsWith("page-")?" · 实时页，已核对相邻页，不跨页汇总":" · 来源 "+browseVersion.substring(0,10)));
                shown=current;
                displayPage();
                hasMore=Boolean.TRUE.equals(completed.get("hasMore"));
                nextOffset=((Number)completed.get("nextOffset")).longValue();
                previous.setEnabled(!pageStarts.isEmpty());next.setEnabled(hasMore);
            });
        });
    }

    static String reasonR35(Object value){
        switch(String.valueOf(value)){
            case "SOURCE_EMPTY":return "这张表尚无保留记录";
            case "FILTER_NO_MATCH":return "表内有记录，当前筛选未匹配。可更改或清空筛选条件";
            case "PAGE_EXHAUSTED":return "已到匹配记录末尾。可返回上一页";
            default:return String.valueOf(value);
        }
    }
    private static Object countOrUnknown(Map<String,Object> page,String key){
        return page.get(key)==null?"未知":page.get(key);
    }
    static String describe(Map<String,Object> page){
        StringBuilder b=new StringBuilder();
        b.append("本页 ").append(page.get("shown")).append(" 行 · 匹配 ").append(countOrUnknown(page,"totalMatchingRows"))
                .append(" · 库中保留 ").append(countOrUnknown(page,"totalRetained")).append("\n");
        b.append("本版来源 ").append(page.get("currentSourceRows")==null?"未知":page.get("currentSourceRows"))
                .append(" · ").append(page.get("status")).append("\n");
        if(page.get("reason")!=null)b.append("原因 ").append(reasonR35(page.get("reason"))).append("\n");
        if(page.get("truncatedReason")!=null)b.append("当前页受限 ").append(page.get("truncatedReason")).append("\n");
        if("T09".equals(page.get("id"))){
            b.append("当前指标协议与本版来源分栏。CPU 按毫秒，积压按工作单位，权重不代表发放。\n");
            for(Object item:(List<?>)page.get("rows")){
                Map<?,?> row=(Map<?,?>)item;
                b.append(row.get("measure_key")).append(" · ").append(row.get("unit"))
                        .append(" · ").append(row.get("metricProtocolTier")).append(" · ").append(row.get("buildAttribution")).append("\n");
                if(row.get("objects") instanceof List)for(Object obj:(List<?>)row.get("objects")){
                    Map<?,?> point=(Map<?,?>)obj;
                    if("SESSION_TASK_CPU_MS".equals(point.get("unit"))){
                        b.append("  ").append(point.get("label")).append(" · CPU ")
                                .append(point.get("value")==null?"未知":point.get("value")+" ms")
                                .append(" · 积压 ").append(point.get("pendingWork")==null?"未知":point.get("pendingWork")).append("\n");
                    }
                }
            }
        }
        return b.toString();
    }

    private void cancel(){epoch++;if(timeout!=null)ui.removeCallbacks(timeout);timeout=null;if(cancellation!=null)cancellation.cancel();cancellation=null;if(pending!=null)pending.cancel(true);pending=null;}
    @Override protected void onStart(){super.onStart();started=true;load();}
    @Override protected void onSaveInstanceState(Bundle state){state.putInt("view",view.getSelectedItemPosition());state.putString("role",role.getText().toString());state.putLong("offset",offset);
        state.putStringArrayList("versions",new ArrayList<>(savedVersions));
        state.putBoolean("originalMode",originalMode);state.putString("appliedRole",appliedRole);state.putString("browseVersion",browseVersion);
        long[] starts=new long[pageStarts.size()];
        int i=0;
        for(long start:pageStarts) starts[i++]=start;
        state.putLongArray("pageStarts",starts);state.putString("filterIdentity",filterIdentity);super.onSaveInstanceState(state);}
    @Override protected void onStop(){started=false;cancel();super.onStop();}
    @Override protected void onDestroy(){cancel();worker.shutdownNow();ui.removeCallbacksAndMessages(null);super.onDestroy();}
}
