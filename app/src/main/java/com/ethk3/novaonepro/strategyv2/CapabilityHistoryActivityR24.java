package com.ethk3.novaonepro.strategyv2;

import android.app.Activity;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import com.ethk3.novaonepro.AppConfig;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/** The evidence page never opens a writer, starts training or grants trading authority. */
public final class CapabilityHistoryActivityR24 extends Activity {
    private static final int DARK=0xff122d39, INK=0xff183543, MUTED=0xff435d67,
            TEAL=0xff00675d, WARN=0xff874223, PAPER=0xfff1f6f7;
    private final ExecutorService reader=Executors.newSingleThreadExecutor();
    private final List<Item> inventory=new ArrayList<>(),visible=new ArrayList<>();
    private final Adapter adapter=new Adapter();
    private final Set<String> expanded=new HashSet<>();
    private TextView status;
    private EditText search;
    private Spinner filter;
    private Button refresh;
    private CancellationSignal current;
    private String observation="";
    private boolean ready;

    static final class Item {
        final String id,kind,title,badge,detail;
        final boolean fresh,consumed;
        final int ink;
        Item(CapabilityRegistryR30.Definition d,CapabilityHistoryR24 snapshot) {
            id=d.id;kind=d.kind;
            title=id.equals(d.label)||d.label==null||d.label.isEmpty()||"MATRIX".equals(kind)
                    ?id:id+"   "+d.label;
            StringBuilder body=new StringBuilder();
            boolean measured=false,used=false;
            if (!d.executable) body.append("入口受阻  ").append(d.blockedReason).append('\n');
            if (snapshot.error!=null) body.append("账本不可用  ").append(snapshot.error).append("\n请检查迁移记录或导出完整报告。\n");
            List<CapabilityHistoryR24.Record> records=snapshot.forId(id);
            if (snapshot.error==null && records.isEmpty())
                body.append("尚无可归属的业务写入。请核对输入、调度回执和依赖。\n");
            for (CapabilityHistoryR24.Record record:records) {
                measured|=record.current!=null;
                used|=record.current!=null&&record.current.used>0;
                if (body.length()!=0) body.append('\n');
                body.append(record.lane.ratio).append('\n');
                body.append("本版  ").append(totals(record.current)).append('\n');
                body.append("累计  ").append(totals(record.all)).append('\n');
                body.append("消费口径  ").append(record.lane.consumer).append('\n');
                body.append("来源  ").append(record.lane.owner).append('\n');
            }
            fresh=measured;consumed=used;
            badge=snapshot.error!=null?"账本不可用":!d.executable?"入口受阻":used?"本版有消费":
                    fresh?"本版有执行记录":records.isEmpty()?"无样本":"仅有历史记录";
            ink=snapshot.error!=null||!d.executable?WARN:used?TEAL:MUTED;
            detail=body.append("\n入口  ").append(d.entryClass.substring(d.entryClass.lastIndexOf('.')+1))
                    .append('.').append(d.entryMethod).toString();
        }
    }

    private static String time(long at) {
        if (at<=0) return "未记录";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.CHINA).format(new Date(at));
    }
    static String totals(CapabilityHistoryR24.Totals t) {
        if (t==null) return "无样本";
        return (t.den>0?t.num+" / "+t.den:"无样本")+"    消费 "+t.used
                +"\n首次执行  "+time(t.first)+"\n最近消费  "+time(t.last);
    }

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private TextView text(String s,int sp,int color) {
        TextView v=new TextView(this);
        v.setText(s);v.setTextSize(TypedValue.COMPLEX_UNIT_SP,sp);v.setTextColor(color);
        v.setLineSpacing(dp(2),1);
        return v;
    }
    private LinearLayout box(int direction) {
        LinearLayout b=new LinearLayout(this);b.setOrientation(direction);return b;
    }
    private LinearLayout.LayoutParams fit() {
        return new LinearLayout.LayoutParams(-1,-2);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("能力执行与消费");
        LinearLayout root=box(LinearLayout.VERTICAL);
        root.setBackgroundColor(PAPER);
        root.setFitsSystemWindows(true);
        LinearLayout top=box(LinearLayout.VERTICAL);
        top.setPadding(dp(16),dp(10),dp(16),dp(12));top.setBackgroundColor(DARK);
        LinearLayout titleBar=box(LinearLayout.HORIZONTAL);titleBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text("能力执行与消费",20,0xffffffff);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleBar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        refresh=new Button(this);refresh.setText("刷新");refresh.setOnClickListener(v->load());
        titleBar.addView(refresh);
        top.addView(titleBar,fit());
        top.addView(text("按已提交业务记录统计。累计从启用采集时开始，历史缺口保留。执行和消费均不证明盈利或获准出手。",13,0xffcee2e6),fit());
        root.addView(top,fit());
        LinearLayout controls=box(LinearLayout.HORIZONTAL);
        controls.setPadding(dp(12),dp(6),dp(12),0);controls.setGravity(Gravity.CENTER_VERTICAL);
        filter=new Spinner(this);
        ArrayAdapter<String> groups=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,
                new String[]{"全部能力","策略族","专家","思路族","原子网络","矩阵","本版有执行","本版有消费","本版无样本"});
        groups.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        filter.setAdapter(groups);
        controls.addView(filter);
        search=new EditText(this);search.setSingleLine(true);search.setHint("查编号或名称");
        search.setTextSize(15);search.setTextColor(INK);search.setHintTextColor(MUTED);
        controls.addView(search,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(controls,fit());
        status=text("正在读取本机账本…",13,MUTED);status.setPadding(dp(16),dp(4),dp(12),dp(8));
        root.addView(status,fit());
        ListView list=new ListView(this);list.setDividerHeight(dp(2));list.setAdapter(adapter);
        list.setOnItemClickListener((parent,v,pos,id)->{
            String key=visible.get(pos).id;
            if(!expanded.add(key))expanded.remove(key);
            adapter.notifyDataSetChanged();
        });
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int i,long key){ render(); }
            public void onNothingSelected(AdapterView<?> p){ render(); }
        });
        search.addTextChangedListener(new TextWatcher(){
            public void onTextChanged(CharSequence s,int from,int before,int count){ render(); }
            public void beforeTextChanged(CharSequence s,int i,int n,int a){}
            public void afterTextChanged(Editable s){}
        });
        load();
    }

    private void load() {
        if(current!=null)current.cancel();
        final CancellationSignal ticket=current=new CancellationSignal();
        ready=false;refresh.setEnabled(false);inventory.clear();visible.clear();adapter.notifyDataSetChanged();
        status.setText("正在读取本机账本…");
        final android.content.Context app=getApplicationContext();
        reader.execute(()->{
            List<Item> items=new ArrayList<>();
            try {
                final File path=app.getDatabasePath(AppConfig.DB_NAME);
                CapabilityHistoryR24 snap;
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.getPath(),null,
                        SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
                    snap=CapabilityHistoryR24.load(db,ticket);
                }
                final String at=time(System.currentTimeMillis());
                for(CapabilityRegistryR30.Definition d:CapabilityRegistryR30.all()) {
                    ticket.throwIfCanceled();items.add(new Item(d,snap));
                }
                runOnUiThread(()->{
                    if(ticket!=current||ticket.isCanceled()||isFinishing()||isDestroyed())return;
                    refresh.setEnabled(true);
                    inventory.addAll(items);observation=at;ready=true;render();
                });
            } catch(OperationCanceledException cancelled) {
                // The owner has been destroyed or replaced.
            } catch(RuntimeException failure) {
                String reason=failure.getClass().getSimpleName();
                runOnUiThread(()->{
                    if(ticket!=current||ticket.isCanceled()||isFinishing()||isDestroyed())return;
                    refresh.setEnabled(true);status.setText("读取失败  "+reason+"。请核对数据库迁移后刷新。");
                });
            }
        });
    }

    private void render() {
        if(!ready)return;
        int choice=filter.getSelectedItemPosition();
        String[] kinds={"","FAMILY","EXPERT","IDEA","MODEL","MATRIX"};
        String wanted=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for(Item item:inventory) {
            if(choice>0 && choice<kinds.length && !kinds[choice].equals(item.kind)) continue;
            if((choice==6&&!item.fresh)||(choice==7&&!item.consumed)||(choice==8&&item.fresh)) continue;
            if(item.title.toLowerCase(Locale.ROOT).contains(wanted)) visible.add(item);
        }
        status.setText(visible.size()+" / "+inventory.size()+" 项    "+observation+"    点按查看明细");
        adapter.notifyDataSetChanged();
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount(){return visible.size();}
        @Override public Item getItem(int pos){return visible.get(pos);}
        @Override public long getItemId(int pos){return pos;}
        @Override public View getView(int pos,View recycled,ViewGroup parent) {
            LinearLayout card=(LinearLayout)recycled;
            if(card==null) {
                card=box(LinearLayout.VERTICAL);card.setBackgroundColor(0xffffffff);
                card.setPadding(dp(16),dp(12),dp(16),dp(12));
                TextView title=text("",16,INK);title.setTypeface(Typeface.DEFAULT_BOLD);card.addView(title,fit());
                card.addView(text("",14,MUTED),fit());
                TextView detail=text("",14,INK);detail.setPadding(0,dp(8),0,dp(4));card.addView(detail,fit());
            }
            Item row=getItem(pos);boolean open=expanded.contains(row.id);
            ((TextView)card.getChildAt(0)).setText(row.title);
            TextView label=(TextView)card.getChildAt(1);label.setTextColor(row.ink);
            label.setText(row.badge+(open?"    收起":"    展开"));
            TextView detail=(TextView)card.getChildAt(2);detail.setText(open?row.detail:"");
            detail.setVisibility(open?View.VISIBLE:View.GONE);
            return card;
        }
    }
    @Override protected void onDestroy() {
        if(current!=null)current.cancel();
        reader.shutdownNow();super.onDestroy();
    }
}
