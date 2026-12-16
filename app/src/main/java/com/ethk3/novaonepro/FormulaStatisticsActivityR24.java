package com.ethk3.novaonepro;

import android.app.Activity;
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
    private int epoch,selected,listSelection;
    private long ceiling=-1;
    private Domain domain=Domain.OBSERVE;
    private boolean money=true;
    private String after="",only="",earlier="";
    private ArrayList<String> pages=new ArrayList<>(),windows=new ArrayList<>();
    private LinearLayout body,domains;
    private ScrollView scroll;
    private FormulaAccountsR24.Page page;
    private TextView detail;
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
        Button b=new Button(this);b.setText(label);b.setTextColor(active?0xff052e39:INK);
        b.setTextSize(14);b.setAllCaps(false);b.setPadding(dp(3),dp(4),dp(3),dp(4));b.setMinWidth(0);
        b.setMinimumWidth(0);b.setMinimumHeight(dp(46));b.setGravity(Gravity.CENTER);
        b.setBackground(background(active?AQUA:0xff20374d));b.setSelected(active);
        b.setOnClickListener(v->listener.run());
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
        p.setMargins(dp(3),dp(3),dp(3),dp(3));container.addView(b,p);return b;
    }
    private LinearLayout row(LinearLayout in){
        LinearLayout view=stack(LinearLayout.HORIZONTAL);in.addView(view,new LinearLayout.LayoutParams(-1,-2));return view;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(state==null&&getIntent()!=null&&getIntent().getBooleanExtra("openFormalAccount",false))domain=Domain.REAL;
        if(state!=null){
            domain=Domain.valueOf(state.getString("domain",domain.name()));money=state.getBoolean("money",true);
            only=state.getString("only","");after=state.getString("after","");earlier=state.getString("earlier","");
            listSelection=state.getInt("listSelection",0);selected=state.getInt("selected",0);ceiling=state.getLong("ceiling",-1);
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
        domains=row(root);
        scroll=new ScrollView(this);body=stack(LinearLayout.VERTICAL);scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        state.putString("domain",domain.name());state.putBoolean("money",money);
        state.putString("only",only);state.putString("after",after);state.putString("earlier",earlier);
        state.putInt("listSelection",listSelection);state.putLong("ceiling",ceiling);state.putInt("selected",selected);
        state.putStringArrayList("pages",new ArrayList<>(pages));state.putStringArrayList("windows",new ArrayList<>(windows));
    }
    @Override protected void onStart(){super.onStart();load();}
    @Override protected void onStop(){retire();super.onStop();}
    @Override protected void onDestroy(){retire();reads.shutdownNow();super.onDestroy();}
    @Override public void onBackPressed(){
        if(!only.isEmpty()){only=earlier="";windows.clear();selected=listSelection;load();}
        else if(!pages.isEmpty())previous();
        else super.onBackPressed();
    }
    private void reset(Domain target){
        domain=target;only=after=earlier="";pages.clear();windows.clear();
        ceiling=-1;selected=0;load();
    }
    private void retire(){
        epoch++;
        if(cancel!=null)cancel.cancel();
        if(work!=null)work.cancel(true);
    }
    private void previous(){
        after=pages.remove(pages.size()-1);selected=0;load();
    }
    private void load(){
        retire();
        final int ticket=epoch;
        final CancellationSignal request=new CancellationSignal();
        cancel=request;
        final File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
        final Domain scope=domain;
        final String position=after,chosen=only,cut=earlier;
        final long max=ceiling;
        page=null;body.removeAllViews();choices.clear();domains.removeAllViews();
        for(Domain d:Domain.values())button(domains,d.label,scope==d,()->reset(d));
        line(body,"正在核对原始记录…",15,MUTED);
        work=reads.submit(()->{
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                if(!file.isFile()){error(ticket,"数据库尚未建立");return;}
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,request);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    FormulaAccountsR24.Page result=ChartPageReadR34.read(request,ui,15000,item->{
                        FormulaAccountsR24 reader=new FormulaAccountsR24(db,item);
                        try{return reader.load(scope,max,position,chosen,cut);}
                        catch(IllegalStateException drift){
                            if(!"ACCOUNT_SOURCE_CHANGED".equals(drift.getMessage()))throw drift;
                            item.throwIfCanceled();return reader.load(scope,max,position,chosen,cut);
                        }
                    });
                    ui.post(()->{if(ticket==epoch&&!isFinishing()){
                        page=result;ceiling=result.ceiling;render();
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
        ui.post(()->{if(ticket==epoch&&!isFinishing()){body.removeAllViews();line(body,why,16,ROSE);}});
    }
    private void render(){
        if(page==null)return;
        body.removeAllViews();choices.clear();scroll.scrollTo(0,0);
        boolean curve=!only.isEmpty();
        LinearLayout metric=row(body);
        button(metric,"命中率",!money,()->{money=false;render();});
        button(metric,domain.unit,money,()->{money=true;render();});
        String basis=domain==Domain.REAL?"按正式出手逐笔核实，待结、异常和缺证记录不计入已结。":
                domain==Domain.FROZEN?"R958 冻结模型 · 逐期核对预测与开奖，按固定单注回算。只统计有凭证的已结预测，不计入正式收益。":
                domain==Domain.OBSERVE?"仅计算逐期冻结后按自身规则出手的影子记录，无正式收益。":
                "按公式各自的历史筛选区间回算，含提前淘汰的公式。未使用确认集或未来成绩。";
        if(page.historicalOnly)basis="历史合同记录 · 缺少当时权限或证书原件，暂不计入本版正式账";
        line(body,basis,13,MUTED);
        if(page.exposure!=null)line(body,ExposureLedgerR24.summary(page.exposure),13,INK);
        if(page.items.isEmpty()){
            String why=domain.empty.equals(page.status)?"暂无样本 · "+domain.empty:
                    "来源不完整，无法核实统计结果\n"+page.status;
            line(body,why,16,INK).setTag("formula_empty_r24");navigation(curve);return;
        }
        String title=curve?"页内累计 · "+page.items.get(0).label():
                "第 "+(pages.size()+1)+" 页 · "+page.items.size()+" 个候选";
        line(body,title,17,INK).setTypeface(Typeface.DEFAULT_BOLD);
        String window=domain==Domain.SELECT?(curve?"历史逐期 · 每页最多 60 期 · 按出手顺序累计":"各自历史区间 · 不跨数据集汇总 · 点选公式查看明细"):
                domain==Domain.FROZEN?(curve?"按已结预测顺序累计 · 每页最多 60 次机会":"每个版本最近 60 次登记机会 · 点选看预测与结算"):
                curve?"按出手顺序累计，点选看期号与结果":"每项最近 60 条以内 · 点选看范围和分母";
        line(body,window,12,MUTED);
        if(!curve)selected=Math.max(0,Math.min(selected,page.items.size()-1));
        int count=curve?page.items.get(0).window.series.size():page.items.size();
        if(curve&&(selected<0||selected>=count))selected=count-1;
        if(count>0){
            FormulaPlotR24 plot=new FormulaPlotR24(this,page,money,curve,selected,this::highlight);
            plot.setTag("formula_plot_r24");body.addView(plot,new LinearLayout.LayoutParams(-1,dp(206)));
            if(!money)line(body,(curve?"":"白线为单项 95% Wilson 区间。")+"金色虚线为单注保本命中率 "+
                    format(false,AppConfig.BREAK_EVEN_PROBABILITY)+"。仅作描述，不决定资格。",12,MUTED);
            else if(domain!=Domain.REAL)line(body,"固定口径为每次命中 +"+AppConfig.WIN_PNL_K3+
                    "，未中 "+AppConfig.MISS_PNL_K3+"。历史与观察均为回算。",12,MUTED);
        }
        detail=line(body,"",14,INK);detail.setTag("formula_selected_r24");
        detail.setPadding(dp(12),dp(10),dp(12),dp(10));detail.setBackground(background(CARD));
        detail.setTextIsSelectable(true);
        navigation(curve);
        if(!curve)for(int i=0;i<page.items.size();i++){
            FormulaAccountsR24.Item item=page.items.get(i);
            FormulaWindowR24 w=item.window;
            final int pos=i;
            TextView option=line(body,(i+1)+"   "+item.label()+"     "+rate(w)+"     "+net(w)+"\n"+
                    w.hits+" / "+w.acts+(domain==Domain.REAL?" 已结出手":domain==Domain.SELECT?" 历史出手":domain==Domain.FROZEN?" 已结预测":" 影子出手")
                    +"  ·  "+item.status+(item.hasCurve()?"  ›":""),14,INK);
            option.setTag("formula_row_"+i);
            option.setFocusable(true);option.setMinHeight(dp(52));choices.add(option);
            option.setOnClickListener(v->{
                selected=pos;
                if(domain==Domain.SELECT&&!item.hasCurve()){
                    FormulaPlotR24 plot=body.findViewWithTag("formula_plot_r24");
                    if(plot!=null)plot.choose(pos);
                    scroll.smoothScrollTo(0,0);
                }else{
                    listSelection=pos;only=item.id;earlier="";windows.clear();selected=-1;load();
                }
            });
        }
        highlight(selected);
        line(body,"按候选标识分页。不同页和不同角色的成绩不合计。只有新开奖能增加未来证据，历史高分不能保证后续表现。",12,MUTED);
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
                button(nav,"逐笔明细",false,()->{
                listSelection=selected;only=page.items.get(selected).id;earlier="";windows.clear();selected=-1;load();
            });
            if(!page.next.isEmpty())button(nav,"下一页",false,()->{
                pages.add(after);after=page.next;selected=0;load();
            });
        }
    }
    private static String rate(FormulaWindowR24 w){return w.acts==0?"暂无样本":format(false,w.rate());}
    private static String net(FormulaWindowR24 w){return w.acts==0?"未计净额":format(true,w.cents);}
    private static String cut(String key){return key.substring(0,Math.min(key.length(),12));}
    private void highlight(int index){
        selected=index;
        for(int i=0;i<choices.size();i++)choices.get(i).setBackgroundColor(index==i?0xff26445b:0x00000000);
        boolean curve=!only.isEmpty();
        FormulaAccountsR24.Item entry=page.items.get(curve?0:index);
        FormulaWindowR24 w=entry.window;
        StringBuilder b=new StringBuilder();
        if(curve&&index>=0){
            FormulaWindowR24.Step point=w.series.get(index);
            b.append("第 ").append(index+1).append(" 笔  ·  ").append(point.key).append("\n")
                    .append(point.detail).append("\n截至该笔  ").append(point.hits).append("/").append(point.n)
                    .append("  ·  ").append(format(false,point.hits/(double)point.n))
                    .append("  ·  ").append(format(true,point.cents)).append("\n\n");
        }
        b.append(curve?"本页合计":entry.label()).append("  ·  ").append(entry.status);
        if(!w.first.isEmpty())b.append("\n").append(w.first).append(" 至 ").append(w.last);
        if(!entry.note.isEmpty())b.append("\n").append(entry.note);
        if(w.acts==0)b.append("\n暂无样本 · ").append(domain.unit).append("未计入");
        if(w.scheduled==0&&entry.note.isEmpty())b.append("\n").append(domain.empty);
        if(w.scheduled>0){
            if(w.acts>0)b.append("\n命中 ").append(w.hits).append(" / ").append(w.acts).append("  ·  ").append(rate(w))
                    .append("  ·  ").append(domain.unit).append(" ").append(net(w));
            b.append("\n记录 ").append(w.scheduled).append(domain==Domain.FROZEN?"  ·  未冻结 ":"  ·  未出手 ").append(w.pass)
                    .append("  ·  待结 ").append(w.pending).append(domain==Domain.SELECT?"  ·  缺期 ":"  ·  未核实 ").append(w.invalid);
            if(w.acts>0){
                b.append("\n最长连续未中 ").append(w.maxLosing);
                if(domain!=Domain.SELECT||curve)b.append("  ·  页内最大回撤 ").append(String.format(Locale.ROOT,"%.2f",w.maxDrawdown/100d));
            }
        }
        if(entry.training!=null){
            var r=entry.training;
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
            if(entry.formula.substantive)b.append("\n思路族 ").append(cut(entry.formula.idea))
                    .append("  ·  策略族 ").append(cut(entry.formula.strategy));
            else b.append("\n描述特征或对照 · 不新增家族");
            b.append("\n位置 ").append(entry.formula.position).append("  ·  ").append(entry.formula.operator)
                    .append("\n").append(entry.formula.recipe).append("\n").append(entry.formula.expression);
        }
        b.append("\n候选 ").append(entry.id);
        if(!entry.policy.equals(entry.id))b.append("\n公式 ").append(entry.policy);
        if(entry.dataset!=null&&!entry.dataset.isEmpty())b.append("\n数据集 ").append(entry.dataset);
        detail.setText(b.toString());
    }
}
