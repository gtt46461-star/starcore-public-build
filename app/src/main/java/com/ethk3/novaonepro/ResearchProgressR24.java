package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.strategyv2.RuntimeR27;
import java.util.*;
import com.ethk3.novaonepro.strategyv2.TrainingReadR24;

/** Read-only drilldown. A running process, a policy birth, an evaluated
 * policy and a posted forecast have distinct owners and denominators.
 * Nothing here is fed to a decision, a model, or a settlement. */
final class ResearchProgressR24 {
    static final String[] STAGES={"准备","准备数据","构造与变异","出生校验","训练与历史评分",
            "筛选与淘汰","负对照与留出检验","保存整代","资格审查","更新观察名单"};
    static final String[] TASKS={"r27-replay-dataset","r27-evolution","r27-live","r27-study-r1",
            "r27-matrices-r1","r27-chart-cache","r27-atoms","r27-atomnet","r27-calibration"};
    static final String[] NAMES={"历史数据","创造与进化","逐期预测及结算","研究分析","矩阵","趋势图","原子","网络训练","校准"};
    static final class Snapshot {
        String cursor="",issue="",through="",dataset="",service="",explanation="",problem="",owner="";
        int generation=-1,phase=-1,rows=-1,probes=-1,replays=-1,observers=-1;
        long updated,cursorAt;
        com.ethk3.novaonepro.strategyv2.CandidateBatchR24 batch;
        com.ethk3.novaonepro.strategyv2.DraftReadR24 saved;
        String savedProblem="";
        String modelSummary="",modelDetail="",creation="",startup="",drafts="";
        boolean home;
        final List<String> paused=new ArrayList<>();
        boolean evolutionPaused;
        String computationWait="";
        final List<String> stopped=new ArrayList<>();
        boolean impaired(){return !paused.isEmpty()||!stopped.isEmpty()||!computationWait.isEmpty();}
        String alert(){
            String wait=paused.isEmpty()?"":String.join("、",paused)+"已隔离，等待自动复核";
            String stop=stopped.isEmpty()?"":String.join("、",stopped)+"已停止，需要修复";
            String status=stop+(stop.isEmpty()||wait.isEmpty()?"":"。")+wait;
            return status+(status.isEmpty()||computationWait.isEmpty()?"":"。")+computationWait;
        }
        List<TrainingReadR24.Row> samples=Collections.emptyList();
        final List<String> tasks=new ArrayList<>();
        final List<int[]> history=new ArrayList<>();
        String stage(){
            if(generation<0)return "尚未读到训练进度";
            if(evolutionPaused)return "上次保存于第 "+generation+" 代 · 第 "+phase+" 步";
            return (home?"上次断点 · ":"")+"第 "+generation+" 代 · "+(phase>=0&&phase<STAGES.length?STAGES[phase]:"阶段 "+phase);
        }
        String jump(){
            if(!problem.isEmpty())return "进度读取不完整  ·  查看原因";
            if(!stopped.isEmpty())return "任务待修复  ·  查看原因";
            if(!paused.isEmpty())return "任务已隔离  ·  查看原因";
            if(!computationWait.isEmpty())return "演化等待恢复  ·  查看原因";
            if(home)return service+"  ·  查看进度";
            if(generation<0||phase<1||phase>=STAGES.length)return "查看创造与训练进度";
            return "第 "+generation+" 代  ·  "+STAGES[phase]+"  ·  步骤 "+phase+"/9";
        }
        String top(){
            StringBuilder s=new StringBuilder(service);
            if(!issue.isEmpty())s.append("  ·  最新 ").append(issue);
            if(home&&!startup.isEmpty())s.append("\n").append(startup);
            s.append("\n").append(stage());
            if(!computationWait.isEmpty())s.append("\n").append(computationWait);
            if(rows>=0)s.append("  ·  ").append(rows).append(" 期");
            if(!through.isEmpty())s.append("，截至 ").append(through);
            if(!issue.isEmpty()&&!through.isEmpty()){
                int distance=TargetIssueResolver.distance(through,issue);
                if(distance>=RuntimeR27.REFRESH_NEW_ROWS)
                    s.append("\n训练批次与最新开奖相隔 ").append(distance).append(" 个期号，未计作实时训练。");
            }
            if(!drafts.isEmpty()&&(!home||saved!=null)&&(phase==3||phase==4))s.append("\n").append(drafts);
            if(!savedProblem.isEmpty())s.append("\n").append(savedProblem);
            if(!creation.isEmpty()&&phase==2&&!home&&!evolutionPaused&&problem.isEmpty())
                s.append("\n").append(creation);
            if(probes>=0&&phase==3)s.append("\n本批已保存 ").append(probes).append(" 份出生校验");
            if(replays>=0&&phase==4)s.append("\n本批已保存 ").append(replays).append(" 份历史评分");
            if(!history.isEmpty()){
                var a=history.get(0);
                s.append("\n最近记录第 ").append(a[0]).append(" 代，生成 ").append(a[1])
                        .append("，保留 ").append(a[2]).append("，淘汰 ").append(a[3]);
            }
            if(!modelSummary.isEmpty())s.append("\n").append(modelSummary);
            if(!samples.isEmpty()){
                int joint=0;
                for(var row:samples)if(row.position==0)joint++;
                s.append("\n本次展示 ").append(samples.size()).append(" 条训练记录 · 十位联选 ").append(joint).append(" 条");
            }
            if(observers>=0)s.append("\n逐期观察名单 ").append(observers).append(" 个");
            if(!home&&!evolutionPaused&&phase==5&&observers==0)s.append("\n正在核对各公式的对照结果，完成后分配首批观察名额。");
            if(!home&&!evolutionPaused&&phase==6&&observers>0)s.append("\n观察需等待新开奖。对照检验与独立未来成绩分开记录。");
            if(!explanation.isEmpty())s.append("\n").append(explanation);
            if(!problem.isEmpty())s.append("\n").append(problem);
            return s.toString();
        }
        String details(){
            var b=new StringBuilder();
            if(!owner.isEmpty())b.append("启动记录  ").append(owner).append('\n');
            if(updated>0)b.append("训练游标保存于 ").append(time(updated)).append('\n');
            if(!dataset.isEmpty())b.append("数据批号 ").append(dataset,0,Math.min(12,dataset.length())).append('\n');
            if(batch!=null&&!batch.distribution.isEmpty())
                b.append("候选来源 · 按草稿计，未按行为去重\n").append(batch.distribution).append('\n');
            if(!modelDetail.isEmpty())b.append(modelDetail).append('\n');
            for(String line:tasks)b.append(line).append('\n');
            if(tasks.isEmpty())b.append("尚未读取到研究任务登记。\n");
            if(!history.isEmpty()){
                b.append("近 ").append(history.size()).append(" 代 · 生成 / 保留 / 淘汰 / 重复\n");
                for(var r:history)b.append("第 ").append(r[0]).append(" 代   ").append(r[1]).append(" / ")
                        .append(r[2]).append(" / ").append(r[3]).append(" / ").append(r[4]).append('\n');
            }
            return b.append("进度来自任务、训练和观察记录，包含升级前保留的数据。评分不计入正式胜率。").toString();
        }
    }
    static String time(long t){return String.format(Locale.ROOT,"%1$tm-%1$td %1$tT",new Date(t));}
    static String reason(String v){
        if(v==null||v.isEmpty())return "";
        if(v.contains("WAITING_NEW_RESEARCH_SOURCE_PAGE"))return "等待下一批研究数据";
        if(v.contains("WAITING_LEGAL_ADDITIVE_RESEARCH_PARENT"))return "等待可用于研究的父代或新数据";
        if(v.contains("NO_NEW_EVENT"))return "等待新事件";
        if(v.contains("WAITING_DRAWS"))return "还没有可用开奖";
        if(v.contains("SCHEMA"))return "等待数据库准备";
        if(v.contains("WAIT_FIRST_PUBLICATION"))return "等待首批数据发布";
        if(v.contains("CORRECTED_"))return "等待更正数据";
        if(v.contains("MEMORY")||v.contains("CAPACITY"))return "等待计算资源";
        if(v.contains("WRITER")||v.contains("BUSY"))return "等待写入";
        if(v.contains("DEADLINE")||v.contains("PREDRAW"))return "优先处理开奖";
        return "";
    }
    static String token(String raw){
        if(raw==null)return "";
        String s=raw.trim();
        int suffix=s.indexOf(";cursor=");
        if(suffix>0)s=s.substring(0,suffix);
        if(!s.matches("[A-Z0-9_:.()\\[\\] /,;|=+-]{1,160}"))return "";
        return s.substring(0,Math.min(s.startsWith("RESEARCH_OWNER_")?160:80,s.length()));
    }
    private final SQLiteDatabase db;
    private final CancellationSignal stop;
    private ResearchProgressR24(SQLiteDatabase db,CancellationSignal stop){this.db=db;this.stop=stop;}
    private Cursor read(String sql,String... args){
        if(stop!=null)stop.throwIfCanceled();
        return db.rawQuery(sql,args,stop);
    }
    private boolean table(String name){
        try(var c=read("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",name)){return c.moveToFirst();}
    }
    private void cursor(Snapshot v){
        if(!table("r27_evolution_cursor"))return;
        boolean compact;
        try(var c=read("SELECT generation,step,dataset_hash,updated_at,length(CAST(snapshot AS BLOB)) FROM r27_evolution_cursor WHERE loop=?",RuntimeR27.LOOP)){
            if(!c.moveToFirst())return;
            v.generation=c.getInt(0);v.phase=c.getInt(1);v.dataset=c.getString(2);
            v.cursorAt=v.updated=c.getLong(3);compact=c.getLong(4)<=4096;
        }
        if(table("r27_replay_dataset"))try(var c=read("SELECT rows,to_issue FROM r27_replay_dataset WHERE dataset_hash=?",v.dataset)){
            if(c.moveToFirst()){v.rows=c.getInt(0);v.through=c.getString(1);}
        }
        if(!compact||v.phase<3||v.phase>4)return;
        var owner=com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP);
        if(!owner.exists||owner.generation!=v.generation||owner.step!=v.phase||owner.updatedAt!=v.updated
                ||!owner.dataset.equals(v.dataset))return;
        v.cursor=owner.hash();
        if(!table("r24_evolution_calculation"))return;
        try(var c=read("SELECT count(DISTINCT program),max(completed) FROM r24_evolution_calculation "+
                "WHERE dataset=? AND phase=? AND owner_cursor=?",v.dataset,Integer.toString(v.phase),owner.hash())){
            if(c.moveToFirst()){
                if(v.phase==3)v.probes=c.getInt(0);else v.replays=c.getInt(0);
                v.updated=Math.max(v.updated,c.getLong(1));
            }
        }
    }
    private void samples(Snapshot v,boolean joint){
        if(!table("r27_policy"))return;
        if(v.phase==4&&v.replays>0&&table("r27_replay_dataset")){
            var owner=com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP);
            if(owner.exists&&owner.generation==v.generation&&owner.step==v.phase&&v.dataset.equals(owner.dataset)
                    &&v.cursor.equals(owner.hash()))
                v.samples=TrainingReadR24.read(db,stop,owner,joint);
        }
        if(v.samples.isEmpty()&&table("r24_formula_execution"))
            v.samples=TrainingReadR24.recent(db,stop,joint);
    }
    private void history(Snapshot v){
        if(!table("r27_generation"))return;
        try(var c=read("SELECT generation,births,survivors,retired,duplicates FROM r27_generation "+
                "WHERE loop=? ORDER BY generation DESC LIMIT 12",RuntimeR27.LOOP)){
            while(c.moveToNext()){
                var a=new int[5];
                for(int i=0;i<a.length;i++){
                    if(c.isNull(i)||c.getLong(i)<0||c.getLong(i)>Integer.MAX_VALUE)
                        throw new IllegalStateException("R24_BAD_GENERATION_COUNTS");
                    a[i]=c.getInt(i);
                }
                v.history.add(a);
            }
        }
    }
    // Same publication as the durable checkpoint, no model deserialization, no
    // optimizer scans. Missing legacy projections do not imply zero examples.
    private void model(Snapshot v){
        if(!table("r33_atomnet_progress_head"))return;
        if(!table("r29_model_checkpoint")||!table("r31_atomnet_publication")||
                !table("r24_atom_input_plan")||!table("r24_atom_input")){
            v.modelSummary="网络训练 · 等待可核对的输入计划";return;
        }
        String sql="SELECT h.effective_phase,h.materialized_samples,h.materialization_required_samples,"+
                "h.pretrain_samples,h.online_position_updates,h.epoch,h.phase_offset,h.next_position,h.published_at,"+
                "a.train_rows,a.select_rows,a.short_or_late,c.owner,p.publication_id,i.issue,i.depth,h.numerical_abi,h.dataset_hash "+
                "FROM r33_atomnet_progress_head h "+
                "LEFT JOIN r29_model_checkpoint c ON c.owner=h.owner AND c.dataset_hash=h.dataset_hash AND c.state_hash=h.state_hash "+
                "LEFT JOIN r31_atomnet_publication p ON p.publication_id=h.publication_id AND p.owner=h.owner "+
                "AND p.status='PUBLISHED' AND p.dataset_hash=h.dataset_hash AND p.state_hash=h.state_hash "+
                "AND p.materialized_samples=h.materialized_samples "+
                "LEFT JOIN r24_atom_input_plan a ON a.namespace=h.dataset_hash "+
                "LEFT JOIN r24_atom_input i ON i.namespace=a.namespace AND i.dense=h.materialized_samples/10-1 "+
                "WHERE h.owner=? LIMIT 1";
        try(var c=read(sql,com.ethk3.novaonepro.strategyv2.AtomNetSessionR30.OWNER)){
            if(!c.moveToFirst()){v.modelSummary="网络训练 · 等待首份已保存进度";return;}
            v.modelSummary="网络训练 · 进度与当前存档未能核对";
            for(int i=0;i<=13;i++)if(c.isNull(i))return;
            if(!ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256.equals(c.getString(16)))return;
            String phase=c.getString(0);
            long made=c.getLong(1),need=c.getLong(2),trained=c.getLong(3),online=c.getLong(4),
                    epoch=c.getLong(5),offset=c.getLong(6),next=c.getLong(7),at=c.getLong(8),
                    train=c.getLong(9),select=c.getLong(10),excluded=c.getLong(11);
            if(train<1||train>Integer.MAX_VALUE/10||select<1||select>Integer.MAX_VALUE/10||
                    excluded<0||need!=10*(train+select)||made<0||made>need||made%10!=0||
                    trained<0||online<0||online%10+1!=next||epoch<0||epoch>Integer.MAX_VALUE||
                    offset<0||at<=0||"MATERIALIZE".equals(phase)!=(made<need))return;
            String step;
            long target=0;
            switch(phase){
                case "MATERIALIZE":
                    if(trained!=0||online!=0||epoch!=0||offset!=0)return;
                    step="构建输入 "+made/10+" / "+need/10+" 期";break;
                case "TRAIN":step="第 "+(epoch+1)+" 轮训练";target=train*10;break;
                case "EVAL_TRAIN":step="第 "+(epoch+1)+" 轮训练集复核";target=train*10;break;
                case "EVAL_SELECT":step="第 "+(epoch+1)+" 轮筛选集复核";target=select*10;break;
                case "EVAL_DEVELOPMENT_VALIDATION":step="开发验证";target=select*10;break;
                case "EVAL_ONLINE_DEVELOPMENT_VALIDATION":step="在线更新后复核";target=select*10;break;
                case "FILL":step="准备在线训练样本";break;
                case "ONLINE":step="在线学习 · 已更新 "+online+" 个位置";break;
                default:return;
            }
            if(target>0){
                if(offset>=target)return;
                step+=" "+offset+" / "+target;
            }else if(offset!=0)return;
            long active="TRAIN".equals(phase)?offset:
                    ("EVAL_TRAIN".equals(phase)||"EVAL_SELECT".equals(phase))?train*10:0;
            if(trained!=epoch*train*10+active||online>0&&!"ONLINE".equals(phase)&&
                    !"EVAL_ONLINE_DEVELOPMENT_VALIDATION".equals(phase))return;
            String source="";
            if(made>0){
                String issue=c.getString(14);long depth=c.getLong(15);
                if(issue==null||!issue.matches("[0-9]{1,32}")||depth<AtomReplayR27.MIN_ROWS||depth>AtomReplayR27.HISTORY)return;
                source="\n最近输入 "+issue+" 期 · 使用此前 "+depth+" 期";
            }
            v.modelSummary="网络训练 · "+step;
            v.modelDetail="网络进度保存于 "+time(at)+"\n输入计划 · 训练 "+train+" 期，筛选 "+select+
                    " 期，历史不足或延迟 "+excluded+" 期"+source+
                    "\n已存 "+made+" 个位置样本 · 预训练累计 "+trained+" 样本次"+
                    "\n完成 "+epoch+" 轮筛选 · 在线更新 "+online+" 个位置。重复训练按次累计，均不计入正式结算。";
            if(table("r30_model_artifact"))NetworkProgressR24.describe(db,v,c.getString(17),phase,stop);
        }
    }
    // Recognise only scheduler-owned resource states. The diagnostic
    // suffix can contain arbitrary text and never reaches the display.
    private static String computeWait(String state,String reason){
        if(!"BLOCKED".equals(state)||reason==null)return "";
        String tag="DEPENDENCY:category=DEPENDENCY;cause=";
        if(reason.startsWith(tag+"IllegalStateException:R26_UNSLICED_COMPUTATION_CAPACITY;"))
            return "本轮计算超时，等待从已保存的步骤重试";
        if(reason.startsWith(tag+"CapacityUnavailable:R31_COMPUTE_CAPACITY_WAIT;"))
            return "计算资源暂被占用，等待调度";
        return "";
    }
    private void tasks(Snapshot v){
        if(!table("r26_task"))return;
        for(int i=0;i<TASKS.length;i++){
            try(var c=read("SELECT status,substr(blocked_reason,1,160),steps,last_progress FROM r26_task WHERE task_id=?",TASKS[i])){
                if(!c.moveToFirst())continue;
                String state=token(c.getString(0)),code=token(c.getString(1));
                if(i==1){
                    v.computationWait=computeWait(state,c.getString(1));
                    if(!v.computationWait.isEmpty()){
                        v.evolutionPaused=true;
                        v.tasks.add(NAMES[i]+"  "+v.computationWait+" · 已保存 "+c.getLong(2)+" 步"+
                                (c.getLong(3)>0?" · "+time(c.getLong(3)):""));
                        continue;
                    }
                }
                boolean stopped="NEEDS_FIX".equals(state);
                if(stopped||"QUARANTINED".equals(state)){
                    (stopped?v.stopped:v.paused).add(NAMES[i]);
                    if(i==1)v.evolutionPaused=true;
                    // A fingerprint can contain arbitrary lower-case text. Never show
                    // unparsed diagnostics, commands or the raw exception on this page.
                    String raw=c.getString(1);
                    String category=raw==null?"":raw.split(":",3).length==3?raw.split(":",3)[1]:"";
                    String cause="INTEGRITY".equals(category)?"数据完整性校验失败":
                            "DB_CORRUPT".equals(category)?"存储校验失败":
                            "DISK_FULL".equals(category)?"空间不足":"执行异常";
                    v.tasks.add(NAMES[i]+(stopped?"  已停止，待修复 · ":"  已隔离 · ")+cause+" · 已保存 "+c.getLong(2)+" 步"+
                            (c.getLong(3)>0?" · "+time(c.getLong(3)):""));
                    continue;
                }
                String why=i==2&&code.contains("NO_NEW_EVENT")?"等待新开奖":reason(code);
                long count=c.getLong(2),at=c.getLong(3);
                if(!code.isEmpty()&&!code.equals(state))state+=" · "+(why.isEmpty()?code:why+" ("+code+")");
                v.tasks.add(NAMES[i]+"  "+count+" 步"+(at>0?" · "+time(at):"")+"  "+state);
                if(v.explanation.isEmpty()&&(i==0&&v.generation<0||i==1||i==2&&v.observers>0)
                        &&!code.isEmpty()&&!code.contains("NO_NEW_EVENT")&&!"READY".equals(c.getString(0)))
                    v.explanation=NAMES[i]+" · "+(why.isEmpty()?code:why);
            }
        }
    }
    static Snapshot current(android.content.Context context,SQLiteDatabase db,CancellationSignal stop){
        return current(context,db,stop,false);
    }
    static Snapshot current(android.content.Context context,SQLiteDatabase db,CancellationSignal stop,boolean joint){
        ServiceHeartbeatStore heartbeat=new ServiceHeartbeatStore(context);
        RuntimeR27 owner=RuntimeR27.active();
        Snapshot v=load(db,stop,heartbeat.isUserEnabled(),owner!=null,heartbeat.getResearchStaleReason(),joint);
        if(v.home&&heartbeat.isUserEnabled()&&owner==null){
            v.startup=com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26.startupWorkR24();
            if(!v.startup.isEmpty()){
                v.service="研究进程正在启动";
                v.explanation="进程就绪后继续训练。下方任务明细保留上次记录。";
            }
        }
        if(owner!=null&&(v.phase==3||v.phase==4)&&!v.home&&v.problem.isEmpty()){
            v.batch=owner.savedCandidatesR24(v.dataset,v.generation,v.phase,v.cursorAt);
            if(v.batch!=null)v.drafts=v.batch.summary();
        }
        if(owner!=null&&v.phase==2&&!v.home&&!v.evolutionPaused&&v.problem.isEmpty())
            v.creation=owner.creationProgressR24(v.dataset,v.generation,v.updated);
        return v;
    }
    static Snapshot load(SQLiteDatabase db,CancellationSignal stop,boolean enabled,boolean started,String state){
        return load(db,stop,enabled,started,state,false);
    }
    static Snapshot load(SQLiteDatabase db,CancellationSignal stop,boolean enabled,boolean started,String state,boolean joint){
        var v=new Snapshot();
        var r=new ResearchProgressR24(db,stop);
        v.home=!enabled||!started;v.owner=token(state);
        v.service=!enabled?"后台开关已关闭":started?"研究进程已启动":"研究进程尚未就绪";
        if(!enabled)v.explanation="需要运行时，请在首页手动启动后台服务。";
        else if(!started){
            if(v.owner.startsWith("RESEARCH_OWNER_WAIT_RESOURCE:TEMP_TIMEOUT:ROLLED_BACK"))
                v.explanation="上次启动等待写入超时，未提交的变更已回滚。后台服务开启时会重试。";
            else if(v.owner.startsWith("RESEARCH_OWNER_WAIT_RESOURCE:"))
                v.explanation="研究进程在等待资源，后台服务开启时会重试。";
            else if(v.owner.startsWith("RESEARCH_OWNER_WAIT_DEPENDENCY:"))
                v.explanation="等待研究所需的数据或服务。可在任务明细中查看上次启动记录。";
            else v.explanation=v.owner.isEmpty()?"请检查首页的后台服务状态。":"启动状态 · "+v.owner;
        }
        String part="开奖";
        try{
            if(r.table("draws"))try(var c=r.read("SELECT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1")){
                if(c.moveToFirst())v.issue=c.getString(0);
            }
            part="训练";r.cursor(v);
            part="代际";r.history(v);
            part="逐期";
            if(r.table("r27_live_shadow"))try(var c=r.read("SELECT count(*) FROM r27_live_shadow WHERE status IN ('OBSERVE','OBSERVE_REPAIR1')")){
                if(c.moveToFirst())v.observers=c.getInt(0);
            }
            part="调度";r.tasks(v);
            part="公式训练";r.samples(v,joint);
            part="网络训练";r.model(v);
            if(v.explanation.isEmpty()&&v.observers==0&&!v.evolutionPaused){
                v.explanation=v.issue.isEmpty()?"需要先取得有效开奖。":v.generation<0?"等待首批历史数据准备和训练进度写入。":
                        v.phase==5?"":"还没有逐期观察公式，可展开下方任务查看各阶段。";
            }
        }catch(OperationCanceledException cancelled){throw cancelled;}
        catch(RuntimeException err){v.problem=part+"进度读取失败 · "+err.getClass().getSimpleName();}
        return v;
    }
}
