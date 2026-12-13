package com.ethk3.novaonepro;

import android.app.Dialog;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.Panel;

/** One short-lived, read-only connection and source lease. No upgrade helper,
 * no fetch service and no authorization command can be entered from this dialog. */
@android.annotation.SuppressLint("SetTextI18n")
final class OriginalResearchDialogR24 {
    private final ResearchWorkbenchActivityR30R1 activity;
    private final ResearchGraphSpecsR30R1.Spec spec;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Dialog dialog;
    private final LinearLayout body;
    private final ScrollView scroll;
    private final EditText filter;
    private final TextView scope;
    private final Button prev,next,search;
    private final CancellationSignal cancel=new CancellationSignal();
    private boolean closed,busy;
    private long page;
    // Only accessed on worker.
    private SourceReadLeaseR82 lease;
    private SQLiteDatabase db;
    private OriginalResearchR24.Reader reader;
    private OnlineStructureReadR24 online;

    private Button button(String name){
        Button b=new Button(activity);b.setText(name);b.setAllCaps(false);b.setMinWidth(0);b.setTextSize(13);
        b.setPadding(12,6,12,6);return b;
    }
    private LinearLayout row(){LinearLayout line=new LinearLayout(activity);line.setOrientation(LinearLayout.HORIZONTAL);return line;}
    private static LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,-2,1);}

    OriginalResearchDialogR24(ResearchWorkbenchActivityR30R1 activity,ResearchGraphSpecsR30R1.Spec spec){
        this.activity=activity;this.spec=spec;
        dialog=new Dialog(activity);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout frame=row();frame.setOrientation(LinearLayout.VERTICAL);
        frame.setBackgroundColor(Color.rgb(13,23,36));frame.setPadding(16,16,16,12);
        LinearLayout header=row();
        header.addView(activity.text(spec.id+" · "+spec.title,16),flex());
        Button close=button("关闭");header.addView(close);frame.addView(header);
        close.setOnClickListener(v->dismiss());
        LinearLayout query=row();
        filter=new EditText(activity);filter.setSingleLine(true);filter.setTextSize(13);
        filter.setHintTextColor(Color.rgb(145,171,186));filter.setTextColor(Color.WHITE);
        filter.setHint(is("R16")?"任务、会话、分配版本、来源、动作或子代哈希":is("R09")?"专家编号、子策略哈希或处方行号":is("R02")?"窗口/终点，如 32/3":is("R11")?"任务、策略、实验或数据集":is("R14")?"策略、模型、调用或目标序号":"策略、证书、授权、期号或交易号");
        if(is("R02"))frame.addView(activity.text("窗口 8、32、128、512 · 终点 1 奇数  2 大号  3 原位重复。默认 32/3。仅作误差对照。",12));
        query.addView(filter,flex());search=button("查原件");query.addView(search);frame.addView(query);
        LinearLayout nav=row();prev=button("上一页");next=button("下一页");Button all=button("全部");
        nav.addView(prev,flex());nav.addView(all,flex());
        if(is("R14")){Button steps=button("训练步");steps.setOnClickListener(v->request("step/"));nav.addView(steps,flex());}
        nav.addView(next,flex());frame.addView(nav);
        scope=activity.text("准备读取…",13);frame.addView(scope);
        body=row();body.setOrientation(LinearLayout.VERTICAL);
        scroll=new ScrollView(activity);scroll.addView(body);frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        search.setOnClickListener(v->request(filter.getText().toString().trim()));
        prev.setOnClickListener(v->load(page-1,null));next.setOnClickListener(v->load(page+1,null));
        all.setOnClickListener(v->request(""));
        dialog.setContentView(frame);dialog.setOnDismissListener(d->close());
        cancel.setOnCancelListener(()->ui.post(this::dismiss));
    }
    boolean is(String id){return spec.id.equals(id);}
    void show(){
        dialog.show();
        Window w=dialog.getWindow();
        if(w!=null)w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT);
        request("");
    }
    void dismiss(){if(dialog.isShowing())dialog.dismiss();close();}
    private void close(){
        if(closed)return;closed=true;
        ui.removeCallbacksAndMessages(null);
        cancel.cancel();worker.execute(this::release);worker.shutdown();
    }
    private void release(){
        reader=null;
        try{if(db!=null)db.close();}finally{
            db=null;online=null;
            if(lease!=null){
                try{lease.close();}catch(java.io.IOException failed){android.util.Log.w("R24Original","SOURCE_LEASE_CLOSE");}
                finally{lease=null;}
            }
        }
    }
    private void request(String key){
        if(busy||closed)return;
        filter.setText(key);load(0,key);
    }
    private void load(long index,String query){
        if(closed||busy||index<0)return;
        busy=true;search.setEnabled(false);prev.setEnabled(false);next.setEnabled(false);filter.setEnabled(false);
        scope.setText("读取并核对原始记录…");body.removeAllViews();scroll.scrollTo(0,0);
        worker.execute(()->{
            try{
                cancel.throwIfCanceled();
                if(query!=null){
                    release();
                    File file=activity.getApplicationContext().getDatabasePath(AppConfig.DB_NAME);
                    if(!file.isFile())throw new java.io.IOException("NO_SOURCE");
                    lease=SourceReadLeaseR82.acquire(activity.getApplicationContext(),file,cancel);
                    db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY);
                    if(is("R02"))online=new OnlineStructureReadR24(db,query);
                    else reader=new OriginalResearchR24.Reader(db,spec.id,query,is("R11")?10:3);
                }
                if((reader==null&&online==null)||lease==null||!lease.shouldContinue())throw new OperationCanceledException();
                Map<String,Object> result=online==null?reader.read(index):
                    online.read(index,()->!cancel.isCanceled()&&lease.shouldContinue());
                cancel.throwIfCanceled();
                Panel panel=online==null?ResearchWorkbenchRepositoryR30R1.originalPanel(spec,result):
                    ResearchWorkbenchRepositoryR30R1.onlinePanel(spec,result);
                ui.post(()->display(index,result,panel));
            }catch(OriginalResearchR24.Changed changed){
                release();failed("分页期间原件已更新，请点查原件重新读取。");
            }catch(OperationCanceledException stop){release();failed("读取已取消。");}
            catch(RuntimeException|java.io.IOException fault){
                release();
                String reason=String.valueOf(fault.getMessage());
                if("R02_WINDOW_ENDPOINT".equals(reason)){failed("请按窗口/终点输入，如 128/3。");return;}
                failed("原件未能核对。"+(reason.matches("R(11|14|18|24)_[A-Z0-9_]+")?reason:fault.getClass().getSimpleName()));
            }
        });
    }
    private void failed(String message){
        ui.post(()->{if(closed)return;busy=false;search.setEnabled(true);filter.setEnabled(true);scope.setText(message);});
    }
    private void display(long index,Map<String,Object> frame,Panel panel){
        if(closed||activity.isFinishing())return;
        busy=false;page=index;search.setEnabled(true);filter.setEnabled(true);
        prev.setEnabled(index>0);next.setEnabled(Boolean.TRUE.equals(frame.get("moreOriginals")));
        String state="EMPTY".equals(frame.get("status"))?"完整查询没有匹配记录。":
                "SOURCE_UNAVAILABLE".equals(frame.get("status"))?"缺少原始凭据表，结算情况未知。":"";
        scope.setText(panel.window+"\n"+state);
        if(panel.canDraw())body.addView(new ResearchChartViewR82(activity,panel));
        if(frame.get("recomputed") instanceof Map){
            Map<?,?> m=(Map<?,?>)frame.get("recomputed");
            body.addView(activity.text("历史确认 · 平均效用差 "+val(m,"meanDifference")+"  下界 "+val(m,"lowerBound")
                    +"\n正差 "+frame.get("positive")+"  负差 "+frame.get("negative")+"  持平 "+frame.get("ties")
                    +"\n双方弃权 "+frame.get("bothAbstained")+"  至少一方跳过 "+frame.get("skippedEither")
                    +"  缺期 "+frame.get("calendarGaps"),14));
        }
        if(frame.get("pageReadBack")!=null)body.addView(activity.text("原始调用尝试 "+frame.get("callAttempts")
                +"  本页证据齐全 "+frame.get("completeChainsOnPage")+"  观察结果不计入正式盈亏。",13));
        if(frame.get("pageReadBack")!=null&&(Long)frame.get("totalRows")>0){
            Button check=button("核对当前筛选下的全部调用");body.addView(check);
            check.setOnClickListener(v->checkAll(check));
        }
        Object items=frame.get("sourceRecords");
        if(!(items instanceof List))items=frame.get("points");
        if(is("R02")&&items instanceof List){
            body.addView(activity.text("完整块 "+val(frame,"completeBlocks")+"  配对差 "+val(frame,"meanPairedGain")
                +"  95% 区间 ["+val(frame,"lower95")+", "+val(frame,"upper95")+"]\n"
                +"基准损失减去结构损失。每个目标期只计一次，缺项不计成零。",13));
            detailPage((List<?>)items,0);
        }else if(items instanceof List)for(Object raw:(List<?>)items)if(raw instanceof Map)card((Map<?,?>)raw);
        body.addView(activity.text("同一读取快照 · "+frame.get("snapshot"),11));
    }
    private void detailPage(List<?> items,int from){
        int stop=Math.min(items.size(),from+8);
        for(int i=from;i<stop;i++)card((Map<?,?>)items.get(i));
        if(stop<items.size()){
            Button more=button("继续核对 · "+stop+" / "+items.size());body.addView(more);
            more.setOnClickListener(v->{body.removeView(more);detailPage(items,stop);});
        }
    }
    private void checkAll(Button button){
        if(closed||busy)return;
        busy=true;button.setEnabled(false);filter.setEnabled(false);
        prev.setEnabled(false);next.setEnabled(false);search.setEnabled(false);
        scope.setText("逐条核对当前筛选下的模型调用…");
        worker.execute(()->{
            try{
                Map<String,Object> all=reader.checkCalls(()->!cancel.isCanceled()&&lease.shouldContinue());
                ui.post(()->{
                    if(closed)return;
                    busy=false;filter.setEnabled(true);search.setEnabled(true);prev.setEnabled(page>0);
                    next.setEnabled((page+1)*3<(Long)all.get("totalRows"));
                    scope.setText("调用机会 "+all.get("totalRows")+"  尝试 "+all.get("attempts")+"  已回读 "+all.get("reopened")
                            +"\n十位齐全 "+all.get("completePositions")+"  全链已核 "+all.get("fullChain")
                            +"  待观察结算 "+all.get("awaitingShadow")
                            +(all.get("firstMissing")==null?"":"\n首个缺环 "+all.get("firstMissing")+" · "+all.get("firstCallKey")));
                });
            }catch(OriginalResearchR24.Changed changed){release();failed("核对期间原件已更新，未合并计数。请重新查询。");}
            catch(RuntimeException failure){release();failed("全量核对未完成，结果未知。");}
        });
    }
    private void card(Map<?,?> r){
        TextView info=activity.text(describe(r),14);info.setTextIsSelectable(true);
        info.setBackgroundColor(Color.rgb(25,43,61));body.addView(info);
        LinearLayout line=row();Button original=button("展开原始字段");line.addView(original,flex());
        if(r.get("detailKey") instanceof String){
            Button detail=button("逐期复算");line.addView(detail,flex());
            detail.setOnClickListener(v->request((String)r.get("detailKey")));
        }
        body.addView(line);
        TextView fields=activity.text("",12);fields.setTextIsSelectable(true);fields.setVisibility(View.GONE);body.addView(fields);
        original.setOnClickListener(v->{
            boolean show=fields.getVisibility()!=View.VISIBLE;
            if(show&&fields.length()==0)fields.setText(JsonR27.write(r));
            fields.setVisibility(show?View.VISIBLE:View.GONE);original.setText(show?"收起":"展开原始字段");
        });
    }
    private static String val(Map<?,?> map,String k){
        Object v=map.get(k);
        if(v==null||"".equals(v))return "待核";
        if(v instanceof Float||v instanceof Double)return String.format(Locale.ROOT,"%.6f",((Number)v).doubleValue());
        return String.valueOf(v);
    }
    private static String action(Map<?,?> p){
        if(Boolean.TRUE.equals(p.get("skipped")))return "跳过";
        if(!Boolean.TRUE.equals(p.get("act")))return "弃权";
        return "第 "+val(p,"position")+" 位 "+val(p,"numbers")+" · "+("1".equals(val(p,"hit"))?"命中":"未中");
    }
    static String describe(Map<?,?> r){
        if(r.containsKey("budgetVersion")){
            String title=val(r,"task")+" · "+val(r,"sourceView")+" · "+val(r,"status");
            if(r.get("reason")!=null)return title+"\n原件无法通过复核 · "+val(r,"reason");
            return title+"\n申请 "+val(r,"requestedMs")+" ms · 变更 "+val(r,"changed")+
                    " 次 · 保护限流 "+val(r,"protection")+" 次"+
                    "\n核对 "+val(r,"read")+" / "+val(r,"stored")+" 片 · 发放累计 "+val(r,"grantedMs")+
                    " ms · CPU "+val(r,"observedCpuNs")+" ns · 未测 "+val(r,"unknownCpu")+
                    "\n有进展 "+val(r,"progress")+" · 暂停 "+val(r,"parked")+" · 等待 "+val(r,"wait")+" · 失败 "+val(r,"failed")+
                    "\n出生 "+val(r,"born")+" · 实训 "+val(r,"trained")+" · 开发入选 "+val(r,"accepted")+
                    " · 已到截止 "+val(r,"mature")+" · 待评 "+val(r,"pending")+
                    "\n同龄入选数 / CPU 秒 "+val(r,"acceptedPerCpuSecond")+" · 混合归因 "+val(r,"mixed")+
                    " · 独立确认 "+val(r,"independentConfirmation")+"\n分配版本 "+val(r,"budgetVersion");
        }
        if(r.containsKey("prescriptionRow")){
            String outcome;
            switch(val(r,"audit")){
                case "NO_PROGRAM":outcome="仅提出假设，无执行程序";break;
                case "NOT_BORN":case "REJECTED":outcome="未通过出生门 · "+val(r,"gateReason");break;
                case "WAITING_LINEAGE":outcome="缺少同代谱系";break;
                case "PENDING_OR_MISSING_GATE":outcome="尚未找到出生门记录";break;
                case "ORIGINAL_PAIR":outcome="已核对父子程序与出生凭据";break;
                case "HISTORICAL_PAIR_WITHOUT_GATE_PROOF":outcome="旧配对，缺原出生凭据";break;
                default:outcome="暂不可归因 · "+val(r,"audit");
            }
            return "第 "+val(r,"generation")+" 代 · "+val(r,"expert")+" · 处方 "+val(r,"prescriptionRow")+
                    "\n"+outcome+"\n失败簇 "+val(r,"failureCluster")+"\n假设 "+val(r,"hypothesis")+"\n改动 "+
                    val(r,"structuralChange")+"\n反证 "+val(r,"refutation")+
                    (r.get("scores")==null?"":"\n开发记录 "+val(r,"training"))+
                    (r.get("parentHash")==null?"":"\n父 "+val(r,"parentHash"))+
                    (r.get("childHash")==null?"":"\n子 "+val(r,"childHash"));
        }
        if(r.containsKey("structureTarget")){
            String title=r.get("issue")==null?"序号 "+val(r,"structureTarget"):val(r,"issue")+" 期";
            switch(val(r,"status")){
                case "VERIFIED_LIVE_STRUCTURE":return title+" · 已核对\n结构损失 "+val(r,"model")+
                    "  基准 "+val(r,"baseline")+"  差 "+val(r,"value");
                case "NO_RECORDED_OPPORTUNITY":return title+" · 期间无观测记录";
                case "FROZEN":return title+" · 等待提交后复读";
                case "SEALED":return title+" · 等待揭晓核对";
                case "MISSING_FREEZE":return title+" · 缺少开奖前冻结";
                case "WINDOW_UNAVAILABLE":return title+" · 该窗口缺连续可见数据";
                case "LABEL_OR_SCORE_CHANGED":return title+" · 结果或分数变动，已从统计排除";
                default:return title+" · 原始凭据不完整，已排除  "+val(r,"status");
            }
        }
        if(r.get("parent") instanceof Map&&r.get("child") instanceof Map){
            return val(r,"label")+"  效用差 "+val(r,"value")+"\n亲本 "+action((Map<?,?>)r.get("parent"))
                    +"\n子代 "+action((Map<?,?>)r.get("child"));
        }
        if(r.containsKey("childHash")&&r.containsKey("pairStatus"))
            return "历史确认 · "+val(r,"label")+"\n样本 "+(r.get("value")==null?"待核":val(r,"n"))
                    +"  效用差 "+val(r,"value")+"  下界 "+val(r,"lower")+"  上界 "+val(r,"upper")
                    +"\n"+val(r,"pairStatus")+(r.get("detailKey")==null?" · 缺少可复算的配对原件":"");
        if("OPTIMIZER_STEP".equals(r.get("recordType")))
            return "Adam 步 "+val(r,"adamStep")+"  样本 "+val(r,"n")+"  损失 "+val(r,"loss")
                    +"\n梯度范数 "+val(r,"gradientNorm")+"  参数变化 "+val(r,"value")+"\n发布 "+val(r,"publication");
        if(r.containsKey("callKey"))
            return "目标 "+val(r,"targetOrdinal")+"  调用第 "+val(r,"position")+" 位  已核位置 "+val(r,"positionCount")+" / 10"
                    +"\n策略 "+val(r,"policy")+"\n"+(Boolean.TRUE.equals(r.get("fullChain"))?"训练到观察结算已核对"
                    :"首个缺环 "+val(r,"firstMissing"))+"\n参数变化 "+val(r,"parameterChange");
        String head="提案 "+val(r,"proposal")+"\n目标 "+val(r,"targetIssue")+"  交易 "+val(r,"tradeId")+"\n";
        Object receipt=r.get("attributedRealSettlement");
        switch(String.valueOf(r.get("lastStage"))){
            case "SETTLED_EXACT":
                if(receipt instanceof Map){
                    Map<?,?> original=(Map<?,?>)receipt;
                    return head+"正式结算 · "+("1".equals(val(original,"hit"))?"命中":"未中")+"  盈亏 "+val(original,"pnl");
                }
                break;
            case "BET_AWAITING_SETTLEMENT":return head+"已授权，等待结算";
            case "SETTLEMENT_IDENTITY_UNKNOWN":return head+"结算原件未核实";
            case "NO_CHILD_AT_SNAPSHOT":return head+"提案尚未产出子代";
            case "CHILD_WITHOUT_FROZEN_CONFIRMATION":return head+"子代尚未冻结确认";
            case "CONFIRMATION_NOT_VERIFIED":return head+"确认未通过或尚未完成";
            case "NO_REGISTERED_EXPERIMENT":return head+"尚未登记独立实验";
            case "NO_CURRENT_ACTIVE_CERTIFICATE":return head+"暂无有效资格凭据";
            case "NO_EXACT_REAL_RECEIPT":return head+"未查到对应授权交易";
            case "ORIGINAL_AUTHORIZATION_TRADE_OR_RANK_MISMATCH":return head+"授权、交易或排序原件不匹配";
            default:break;
        }
        return head+"待核对 · "+val(r,"lastStage");
    }
}
