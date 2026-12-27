package com.ethk3.novaonepro;

import android.app.Activity;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.os.*;
import android.widget.*;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import java.io.File;
import com.ethk3.novaonepro.strategyv2.OriginalResearchR24;
import com.ethk3.novaonepro.strategyv2.ResearchGraphSpecsR30R1;
import java.util.*;
import java.util.concurrent.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** Three groups of six research views. Opening a chart never starts training or grants a certificate. */
@android.annotation.SuppressLint("SetTextI18n")
public final class ResearchWorkbenchActivityR30R1 extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();private final Handler ui=new Handler(Looper.getMainLooper());
    private BoardTurnPanelR24 turns;
    private OriginalResearchDialogR24 originals;
    private ResearchArchiveR24 archive;
    private ResearchCardsR24 page;
    private String expert="";
    private ResearchProgressR24.Snapshot progress;
    private int loadedGroup=-1;
    private final Button[] sections=new Button[3];
    private void selectSection(){
        for(int i=0;i<sections.length;i++){
            ResearchRunCardR24.button(sections[i],group==i);
            int gap=ResearchRunCardR24.dp(sections[i],3);
            sections[i].setPadding(gap,gap,gap,gap);
        }
    }
    private long verifiedAt;
    private boolean active;
    private final Runnable refresh=()->{if(active)readPage(true);};
    private CancellationSignal cancellation;private Future<?> future;
    private LinearLayout content;private TextView status;private long epoch;private int group;private android.app.AlertDialog details;
    TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.rgb(225,237,246));t.setPadding(16,12,16,12);return t;}
    @Override protected void onCreate(Bundle state){super.onCreate(state);if(state!=null)group=state.getInt("group",0);group=Math.max(0,Math.min(2,group));
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.rgb(11,23,39));
        ChartViewportR24 tools=new ChartViewportR24(this);
        LinearLayout top=tools.row();
        tools.title(top,"研究工作台","18 个研究图分为结构与归因、创造与融合、质量与应用三组。"
                +"\n分析产物→算法动作→独立确认→主链证据。未产出、未消费和未证明有效分别显示。"
                +"\n\n点选当前分组可重读。打开图表不会产生训练样本或授予出手资格。",1);
        tools.command(top,"十位反馈图",1,v->{
            if(turns!=null)turns.close();
            turns=new BoardTurnPanelR24(this);
            turns.open(worker);
        });
        tools.command(top,"查看16张研究逻辑表",1.2f,
                v->startActivity(new android.content.Intent(this,ResearchTablesActivityR31.class)));
        LinearLayout tabs=tools.row();
        String[] names={"结构与归因","创造与融合","质量与应用"};
        for(int i=0;i<names.length;i++){
            final int id=i;
            sections[i]=tools.command(tabs,names[i],1,v->{
                if(group!=id)content.removeAllViews();
                group=id;selectSection();
                load();
            });
        }
        status=text("等待读取已提交分析……",13);
        selectSection();
        tools.status(status);
        status.setOnClickListener(v->ResearchRunCardR24.open(this));
        content=new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        tools.attach(root,content);
        setContentView(root);
    }
    private ChartVisitsR24.Page observations;
    @Override protected void onStart(){super.onStart();active=true;load();}
    @Override protected void onStop(){active=false;if(turns!=null){turns.close();turns=null;}if(observations!=null)observations.retire();cancel();if(archive!=null){archive.dismiss();archive=null;}if(originals!=null){originals.dismiss();originals=null;}if(details!=null){details.dismiss();details=null;}super.onStop();}
    @Override protected void onDestroy(){cancel();worker.shutdownNow();ui.removeCallbacksAndMessages(null);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle out){out.putInt("group",group);super.onSaveInstanceState(out);}
    static String stateText(String state){if("HISTORICAL_WINDOW".equals(state))return "当前等待，以下为同版本历史帧";if("HISTORICAL_ABI".equals(state))return "历史版本 · 已核对保留的展示字段";if(state==null)return "状态未取得";if("READ_TIMEOUT".equals(state))return "本图读取超时，可重新选择本组重试。";if(state.startsWith("READ_ERROR"))return "读取失败，原数据保留";if(state.startsWith("WAITING"))return "等待已提交的分析产物";if(state.startsWith("BLOCKED"))return "所需源数据或依赖尚未满足";if(state.startsWith("INSUFFICIENT"))return "样本或分析证据不足";if(state.startsWith("MEASURED")||state.equals("COMMITTED"))return "已有分析记录，效果仍需独立验证";return "分析状态："+state+"；有效性另行验证";}
    private void showDetails(Panel panel){if(details!=null)details.dismiss();ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Color.rgb(11,23,39));TextView note=text(panel.source+"\n"+panel.status+" · "+panel.reasonCode+"\n"+panel.note,13);note.setTextIsSelectable(true);scroll.addView(note);details=new android.app.AlertDialog.Builder(this).setTitle(panel.title).setView(scroll).setPositiveButton("关闭",null).create();details.show();}
    private void cancel(){
        epoch++;
        ui.removeCallbacks(refresh);
        if(cancellation!=null)cancellation.cancel();
        if(future!=null)future.cancel(true);
        cancellation=null;future=null;
    }
    private void load(){
        if(observations!=null)observations.retire();
        observations=new ChartVisitsR24.Page(this,"research-"+group);
        if(loadedGroup!=group){
            loadedGroup=group;
            page=null;
            content.removeAllViews();
        }
        readPage(false);
    }
    private boolean current(long request,int selectedGroup){
        return active&&request==epoch&&selectedGroup==group&&!isFinishing()&&!isDestroyed();
    }
    private void readPage(boolean passive){
        cancel();
        if(!active)return;
        final long request=epoch;
        final int selectedGroup=group;
        final ResearchCardsR24 previous=page;
        final boolean force=!passive||SystemClock.elapsedRealtime()-verifiedAt>=60_000;
        final CancellationSignal signal=new CancellationSignal();
        cancellation=signal;
        if(!passive)status.setText("读取已提交研究快照……");
        future=worker.submit(()->{
            try{
                File file=getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
                if(!file.isFile())throw new IllegalStateException("数据库尚未建立");
                ResearchCardsR24 next;
                ResearchProgressR24.Snapshot currentRun;
                String expertPage;
                try(SourceReadLeaseR82 lease=SourceReadLeaseR82.acquire(getApplicationContext(),file,signal);
                    SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    next=new ResearchCardsR24(db,selectedGroup,ui,signal,previous,force);
                    currentRun=ResearchRunCardR24.read(getApplicationContext(),db,signal,ui);
                    expertPage=selectedGroup==1?ExpertProgressR24.load(db,signal,ui):"";
                }
                signal.throwIfCanceled();
                ui.post(()->{
                    if(!current(request,selectedGroup))return;
                    if(previous!=null&&!Objects.equals(expert,expertPage))previous.displays.remove("R09");
                    expert=expertPage;progress=currentRun;
                    bind(previous,next);
                    if(force)verifiedAt=SystemClock.elapsedRealtime();
                    page=next;
                    String state=next.changed?"部分来源已更新，正在重新核对":
                            next.independent?"各图独立读取，整组时点暂未核实":
                                    "本组 6 图 · 数据标记 "+next.stamp.digest.substring(0,12);
                    status.setText(state+" · 点此看公式训练\n"+ResearchRunCardR24.summary(progress));
                    ui.postDelayed(refresh,next.changed&&(previous==null||!previous.changed)?1200:15_000);
                });
            }catch(RuntimeException|java.io.IOException failure){
                ui.post(()->{
                    if(!current(request,selectedGroup))return;
                    status.setText("本次未取得新快照，保留上次显示 · "+failure.getClass().getSimpleName());
                    page=null;
                    ui.postDelayed(refresh,15_000);
                });
            }
        });
    }
    private void bind(ResearchCardsR24 previous,ResearchCardsR24 next){
        if(previous==null)content.removeAllViews();
        int position=0;
        for(Map.Entry<String,Panel> entry:next.panels.entrySet()){
            String id=entry.getKey();
            if(previous!=null&&position<content.getChildCount()&&id.equals(content.getChildAt(position).getTag())
                    &&Objects.equals(next.displays.get(id),previous.displays.get(id))
                    &&Objects.equals(next.originals.get(id),previous.originals.get(id))){
                position++;
                continue;
            }
            if(position<content.getChildCount())content.removeViewAt(position);
            try{content.addView(makeCard(id,entry.getValue(),next.displays.get(id),next.originals.get(id)),position);}
            catch(RuntimeException failure){
                TextView failed=text(entry.getValue().title+" 本图显示失败 "+failure.getClass().getSimpleName(),13);
                failed.setTag(id);
                content.addView(failed,position);
                next.displays.remove(id);next.originals.remove(id);
            }
            position++;
        }
    }

    private LinearLayout makeCard(String id,Panel panel,String signature,String original) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setTag(id);
        ResearchRunCardR24.inset(card);
        TextView heading=text(panel.title,17);
        ChartHeadingR17.attach(heading,id,panel);
        card.addView(heading);
        if("R01".equals(id))card.addView(text("下图保留基础分类对照。查看选位和换号效果，请点上方「十位反馈图」。",13));
        String caption=stateText(panel.status);
        card.addView(text(caption+(panel.window==null||panel.window.isEmpty()?"":"\n"+panel.window),13));
        ResearchChartViewR82.Observer observer=frame->{
            if(active&&page!=null&&Objects.equals(signature,page.displays.get(id))
                    &&Objects.equals(original,page.originals.get(id))&&observations!=null)
                observations.observe(id,signature,original,frame);
        };
        if(panel.lag!=null)card.addView(new LagGraphR24(this,panel,observer));
        else if(panel.canDraw())card.addView(ChartMountR24.create(this,panel,observer));
        if(!panel.canDraw()){
            String tip=panel.status.startsWith("HISTORICAL")?"当前没有新图，旧记录保留在历史页。":
                    panel.status.startsWith("READ_")?"可点当前分组重试，详情见来源。":
                    "R13".equals(id)?"每个置信区间至少要有 20 条记录。有效校准样本合计达到 200 条后才可参与研究。":
                    "R12".equals(id)?"等待两个父公式在相同的历史期数中完成逐期预测和结算。":
                    "数据写入后将自动刷新。";
            card.addView(text(tip,13));
        }
        if("R09".equals(id)&&ExpertFlowR24.available(panel)){
            Button flow=new Button(this);flow.setText("查看十位首选对照");
            flow.setOnClickListener(v->{
                if(details!=null)details.dismiss();
                details=ExpertFlowR24.open(this,panel);
            });
            ResearchRunCardR24.action(card,flow,false);
        }
        if("R09".equals(id)&&!expert.isEmpty()){
            TextView extra=text(expert,13);extra.setTag("expert_ledger_r24");
            extra.setTextColor(FormulaPlotR24.AQUA);card.addView(extra);
        }
        if(!panel.canDraw()&&("R07".equals(id)||"R08".equals(id)||"R09".equals(id))){
            String waiting="R07".equals(id)?"需要分子与对照在同一批历史目标上的配对结果。":
                    "R08".equals(id)?"需要多个机制在同一批目标上的预测行为记录。":
                    "需要可执行子代与父代对同一目标的比较。";
            card.addView(text(waiting+" 可点顶部查看实际训练进度。",13));
        }
        Button source = new Button(this);
        source.setText("查看来源与分析口径");
        source.setOnClickListener(v -> showDetails(panel));
        ResearchRunCardR24.action(card,source,false);
        if(panel.intersection!=null){
            Button compare=new Button(this);compare.setText("核对双路、交集及每期出手");
            compare.setOnClickListener(v->{if(details!=null)details.dismiss();details=IntersectionDialogR24.show(this,panel.intersection);});
            ResearchRunCardR24.action(card,compare,false);
        }
        if(OriginalResearchR24.supports(id)||"R02".equals(id)){
            Button rows=new Button(this);rows.setText("R02".equals(id)?"查看在线冻结与实际误差":"逐页核对原始记录");
            rows.setOnClickListener(v->{
                for(ResearchGraphSpecsR30R1.Spec spec:ResearchGraphSpecsR30R1.ALL)if(id.equals(spec.id)){
                    if(originals!=null)originals.dismiss();
                    originals=new OriginalResearchDialogR24(this,spec);originals.show();break;
                }
            });
            ResearchRunCardR24.action(card,rows,false);
        }
        Button prior=new Button(this);
        prior.setText("浏览已保存的研究帧");
        prior.setOnClickListener(v->{
            for(ResearchGraphSpecsR30R1.Spec spec:ResearchGraphSpecsR30R1.ALL)if(id.equals(spec.id)){
                if(archive!=null)archive.dismiss();
                archive=new ResearchArchiveR24(this,spec);
                archive.show();
                break;
            }
        });
        ResearchRunCardR24.action(card,prior,false);
        return card;
    }
}
