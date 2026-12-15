package com.ethk3.novaonepro.strategyv2;

import android.app.Activity;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.*;
import com.ethk3.novaonepro.*;
import java.util.*;
import java.util.concurrent.*;

/** Read-only progress and evidence views; control changes are dispatched to the existing writer. */
public final class StrategyResearchActivitySU1 extends Activity {
    private final ExecutorService reader=Executors.newSingleThreadExecutor(r->new Thread(r,"su1-research-view"));
    private TextView text,authority;
    private android.app.AlertDialog activeReview;
    private int reviewRequest,stateRequest;
    private volatile boolean destroyed;
    private volatile String lastAction="";
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);setTitle(R.string.su1_research_title);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(24,24,24,24);
        add(root,R.string.su1_refresh,()->refresh(null));
        add(root,R.string.su1_schedule,()->{ReplayBurstSchedulerSU1.schedule(getApplicationContext());refresh(null);});
        add(root,R.string.su1_pause,()->refresh("DISABLED"));add(root,R.string.su1_resume,()->refresh("SHADOW"));
        add(root,R.string.su1_import,()->{android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);intent.setType("*/*");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(intent,5101);});
        add(root,R.string.su1_use_verified,()->refresh("MAINLINE_ADAPTER"));
        add(root,R.string.su1_rollback_model,()->refresh("ROLLBACK_MODEL"));
        add(root,R.string.su2_real_enable,this::chooseRoute);
        add(root,R.string.su2_real_disable,()->{
            reviewRequest++;
            RevocationR24.request(getApplicationContext());
            lastAction="";
            authority.setText("正在关闭全部来源，已拦截本进程的新动作");
            refreshConsent();
        });
        add(root,"资产全程核对",()->startActivity(new android.content.Intent(this,AssetDirectoryActivityR24.class)));
        authority=new TextView(this);authority.setTextSize(16);authority.setPadding(8,20,8,20);
        root.addView(authority);
        text=new TextView(this);text.setTextSize(15);text.setTextIsSelectable(true);root.addView(text);ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(root);setContentView(scroll);refresh(null);
    }
    private void add(LinearLayout parent,int label,Runnable action){
        add(parent,getText(label),action);
    }
    private void add(LinearLayout parent,CharSequence label,Runnable action){
        LinearLayout row=parent.getChildCount()==0?null:(LinearLayout)parent.getChildAt(parent.getChildCount()-1);
        if(row==null||row.getChildCount()==2){row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);parent.addView(row);}
        Button button=new Button(this);button.setText(label);button.setOnClickListener(v->action.run());row.addView(button,new LinearLayout.LayoutParams(0,-2,1));
    }
    // This view also works when one or more research schemas are absent.
    private void refreshConsent(){
        if(destroyed||authority==null)return;
        final int token=++stateRequest;
        reader.execute(()->{
            boolean closing=RevocationR24.pending();
            String label;
            try{
                var owner=DatabaseCoordinator.peek();
                label=owner==null||!owner.isCriticalSchemaReady()?"授权状态待读回":RealConsentR24.description(owner.readable());
            }catch(RuntimeException unavailable){label="授权记录不可读，禁止新动作";}
            String current=label;
            runOnUiThread(()->{
                if(destroyed||token!=stateRequest)return;
                if(RevocationR24.pending()){
                    authority.setText("等待主库确认关闭，已拦截本进程的新动作");
                    authority.postDelayed(()->{if(token==stateRequest)refreshConsent();},800);
                }else if(closing)refreshConsent();
                else authority.setText(current);
            });
        });
    }
    private void chooseRoute(){
        if(RevocationR24.pending()){refreshConsent();return;}
        RealConsentR24.Route[] routes=RealConsentR24.Route.values();
        String[] labels={"R958   精确冻结模型","SU1   持证在役版本","R31_R27   登记策略与配对对照","SU2   在役策略池"};
        activeReview=new android.app.AlertDialog.Builder(this).setTitle("检查来源与实盘授权")
                .setItems(labels,(dialog,index)->review(routes[index],new ArrayList<>(List.of(""))))
                .setNegativeButton("取消",null).show();
    }
    private void review(RealConsentR24.Route route,List<String> pages){
        long token=++reviewRequest;
        String cursor=pages.get(pages.size()-1);
        authority.setText("正在核验 "+route.name()+" 的原始证书…");
        reader.execute(()->{
            var page=ConsentDirectoryR24.page(getApplicationContext(),route,cursor);
            runOnUiThread(()->{
                if(destroyed||isFinishing()||token!=reviewRequest)return;
                refreshConsent();
                var builder=new android.app.AlertDialog.Builder(this)
                        .setTitle(route.name()+"  ·  第 "+pages.size()+" 页").setNegativeButton("返回",null);
                if(page.entries.isEmpty())builder.setMessage(page.reason);
                else builder.setAdapter(new BaseAdapter(){
                    public int getCount(){return page.entries.size();}
                    public Object getItem(int i){return page.entries.get(i);}
                    public long getItemId(int i){return i;}
                    public android.view.View getView(int i,android.view.View old,android.view.ViewGroup parent){
                        TextView row=old instanceof TextView?(TextView)old:new TextView(StrategyResearchActivitySU1.this);
                        int gap=(int)(14*getResources().getDisplayMetrics().density);
                        row.setPadding(gap,gap,gap,gap);
                        row.setTextSize(15);row.setText(page.entries.get(i).display());
                        return row;
                    }
                },(d,i)->confirmSource(page,page.entries.get(i)));
                if(!page.next.isEmpty())builder.setPositiveButton("下一页",(d,w)->{
                    pages.add(page.next);review(route,pages);
                });
                if(pages.size()>1)builder.setNeutralButton("上一页",(d,w)->{
                    pages.remove(pages.size()-1);review(route,pages);
                });
                activeReview=builder.show();
            });
        });
    }
    private void confirmSource(ConsentDirectoryR24.Page page,ConsentDirectoryR24.Entry selected){
        if(!selected.valid()||RevocationR24.pending()){
            Toast.makeText(this,selected.valid()?"正在关闭全部来源":selected.reason,Toast.LENGTH_LONG).show();return;
        }
        activeReview=new android.app.AlertDialog.Builder(this).setTitle("确认授权 "+selected.route.name()+" 来源")
                .setMessage(selected.display()+"\n\n同意此来源的当前及后续合格策略参加实盘选择。其他来源的授权保持原状。"+
                        "每期仍须验证证书、开奖前冻结、单位置三号码及风险限制。历史成绩无法保证后续结果，可随时关闭全部来源。")
                .setNegativeButton("取消",null)
                .setPositiveButton("确认授权",(dialog,which)->reader.execute(()->{
                    String outcome=ConsentDirectoryR24.confirm(getApplicationContext(),page,selected);
                    runOnUiThread(()->{
                        if(destroyed)return;
                        Toast.makeText(this,outcome,Toast.LENGTH_LONG).show();
                        refreshConsent();
                    });
                })).show();
    }
    private void refresh(String mode){
        refreshConsent();
        text.setText(R.string.su1_initializing);
        reader.execute(()->{
            String result;
            try{
                // Reading this screen must not start cold DDL, runtime epochs or recovery writes.
                // The service owns initialization; a missing owner is a real waiting state.
                DatabaseCoordinator owner=DatabaseCoordinator.peek();
                if(owner==null||!owner.isCriticalSchemaReady())result=waitingForDatabase(owner==null);
                else if(!StrategySchemaSU1.ready(owner.readable()))result=waitingForDatabase(false);
                else{
                    if(mode!=null)owner.runAtomicWriteOrThrowF01("SU1_USER_MODE",db->{
                        if(mode.equals("ROLLBACK_MODEL")){lastAction=MainlineHeadSU1.rollback(db,System.currentTimeMillis())?"已回退到仍持有效证书的父代；自动晋级已暂停。":"没有仍持有效证书的父代，已保留当前策略和原始证据。";return 0;}
                        if(mode.equals("MAINLINE_ADAPTER")){
                            lastAction=MainlineHeadSU1.selectForReview(db,System.currentTimeMillis())?
                                    "已选用在役持证策略，正式出手仍按来源授权执行。":
                                    "尚无可用的在役持证策略，已保留原状态。";
                            return 0;
                        }
                        if(!mode.equals("DISABLED")&&!mode.equals("SHADOW"))
                            throw new IllegalArgumentException("SU1_USER_MODE");
                        db.execSQL("UPDATE su1_runtime_control SET mode=?,contract_hash=?,updated_at=?,reason='USER_CONTROL' WHERE singleton=1",
                                new Object[]{mode,StrategyRepositorySU1.ACTION,System.currentTimeMillis()});
                        return 0;
                    });
                    result=(lastAction.isEmpty()?"":lastAction+"\n\n")+ResearchDashboardSU1.render(owner.readable());
                }
            }catch(RuntimeException failure){result=getString(R.string.su1_error,DiagnosticsSU1.cause(failure,1200));}
            String shown=result;if(!destroyed)runOnUiThread(()->{if(!destroyed)text.setText(shown);});
        });
    }
    private String waitingForDatabase(boolean notStarted){
        return ApiCredentialSettingsCP12.endpointStatus("")+"\n\n"+(notStarted
                ?"数据库尚未启动。请先在首页启动服务，再刷新研究状态。"
                :"数据库尚未准备就绪。请在首页查看启动状态；后台升级完成后刷新此页。");
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);if(request!=5101||result!=RESULT_OK||data==null||data.getData()==null)return;android.net.Uri uri=data.getData();
        reader.execute(()->{
            try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new java.io.IOException("无法读取所选文件");java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();byte[] block=new byte[4096];int n;while((n=in.read(block))!=-1){if(bytes.size()+n>262144)throw new java.io.IOException("工件超过256KB限制");bytes.write(block,0,n);}
                String wire=java.nio.charset.StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes.toByteArray())).toString();DbStore store=new DbStore(getApplicationContext());
                try{String id=ArtifactImportSU1.install(store,wire);lastAction="已导入研究策略 "+id.substring(0,8)+"，实时证据从零开始。";}finally{store.close();}
            }catch(Exception failure){lastAction="导入未完成："+DiagnosticsSU1.cause(failure,400);}
            if(!destroyed)runOnUiThread(()->refresh(null));
        });
    }
    @Override protected void onDestroy(){destroyed=true;
        if(activeReview!=null&&activeReview.isShowing())activeReview.dismiss();
        reader.shutdownNow();super.onDestroy();}
}
