package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DatabaseCoordinator.WriteCallable;
import com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31;
import com.ethk3.novaonepro.StartupStageJournalR341.Stage;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.LongConsumer;

/**
 * One research owner and its existing startup schema turn. A missed SQLite
 * admission near the end of initialization must not routinely discard the
 * whole protected prefix. Each attempt still enters the original coordinator,
 * with a fresh ordinary admission and the original outer deadline if any.
 * No body may be replayed by this helper. No transaction or writer lock spans
 * a wait. Repeated pressure returns control to the outer journal and frees
 * the DDL turn for competing schema owners.
 */
final class StartupAdmissionR24 {
    private final BooleanSupplier stopped;
    private final LongConsumer pause;
    private Stage stage=Stage.OWNER_BEGIN;
    private int attempts,local,remaining;
    private volatile String reading="";
    private String last="";

    StartupAdmissionR24(BooleanSupplier stopped,LongConsumer pause){
        this.stopped=stopped;
        this.pause=pause;
    }
    void begin(){
        attempts++;
        remaining=6;
        enter(Stage.OWNER_BEGIN);
    }
    void enter(Stage step){
        stage=step;
        update(label(step));
    }
    void priority(){
        String text="等待当前开奖分析或结算结束";
        if(!reading.startsWith(text))update(text);
    }
    void rejected(String detail){
        last=detail;
        update(label(stage)+" · 等待重新启动");
    }
    void audit(String phase,int index,int size,boolean waiting){
        if(index<0||size<=0||index>size)return;
        String title="VERIFY".equals(phase)?"校验数据保护":"准备数据保护";
        update(title+" "+index+" / "+size+(waiting?" · 等待资源":""));
    }
    private void update(String title){
        reading=title+" · 启动尝试 "+attempts+" 次"+(local>0?" · 步内重试 "+local+" 次":"")
                +(last.isEmpty()?"":"\n最近一次等待 "+last);
    }
    String current(){return reading;}
    private static String label(Stage stage){
        switch(stage){
            case CHECKPOINT_PREPARE:return "检查旧训练断点";
            case CHECKPOINT_PRESERVE:return "保存旧训练断点";
            case RUNTIME_BASE:return "准备研究数据库";
            case RETENTION_PLAN:case RETENTION_UNIT:return "核验数据保护";
            case CHECKPOINT_POST_MIGRATION:return "核对迁移后的断点";
            case UPGRADE_TRANSFORM:return "升级并登记研究任务";
            case SESSION_REGISTER:return "核验研究任务";
            case OWNER_READY:return "启动训练线程";
            default:return "准备研究进程";
        }
    }
    // Only structured status codes. Never move arbitrary exception messages,
    // SQL, paths or saved training data into the heartbeat / UI.
    static String detail(Throwable cause,String category,String outcome){
        String base=code(category)+":"+code(outcome);
        for(int i=0;i<10&&cause!=null;i++,cause=cause.getCause()){
            if(cause instanceof WriteRejectedR31){
                WriteRejectedR31 r=(WriteRejectedR31)cause;
                return base+":"+code(r.operation)+":"+code(r.phase);
            }
        }
        return base;
    }
    private static String code(String s){
        return s!=null&&s.matches("[A-Z][A-Z0-9_]{0,42}")?s:"UNKNOWN";
    }
    static boolean startupOnly(String op){
        if(op==null)return false;
        switch(op){
            case "R342_STARTUP_BOOT_MARKER":
            case "R341_STARTUP_CHECKPOINT_GUARD":
            case "R34_STARTUP_CHECKPOINT":
            case "R34_RUNTIME_BASE":
            case "R34_STARTUP_CHECKPOINT_READY":
            case "R26_RUNTIME_SCHEMA":
            case "R31_UPGRADE_INFRA":
            case "R31_UPGRADE_READ_CURSOR":
            case "R31_UPGRADE_READ_ATTEMPTS":return true;
            default:return op.matches("R31_UPGRADE_(PREPARE|VERIFY_SOURCE|TRANSFORM|VERIFY_TARGET|PUBLISH|CLEANUP)(_START|_FAILED)?");
        }
    }
    static boolean retry(String op,WriteRejectedR31 failure){
        return startupOnly(op)&&op.equals(failure.operation)
                &&failure.commitOutcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                &&("TEMP_TIMEOUT".equals(failure.category)||"LOCK_BUSY".equals(failure.category))
                &&("WAIT".equals(failure.phase)||"BEFORE_SQL".equals(failure.phase)
                ||"BEGIN".equals(failure.phase)||"ADMISSION".equals(failure.phase));
    }
    private boolean stopped(){return Thread.currentThread().isInterrupted()||stopped.getAsBoolean();}
    <T> T run(String op, Function<WriteCallable<T>,T> coordinator,WriteCallable<T> body){
        if(!startupOnly(op))throw new IllegalArgumentException("R24_STARTUP_OPERATION");
        final boolean[] entered={false};
        WriteCallable<T> guarded=db->{
            entered[0]=true;
            return body.call(db);
        };
        for(int turn=0;;turn++){
            if(stopped())throw new IllegalStateException("R34_STARTUP_CANCELLED");
            try{
                T result=coordinator.apply(guarded);
                if(turn>0)update(label(stage));
                return result;
            }catch(WriteRejectedR31 failure){
                if(entered[0]||turn>=3||remaining<=0||!retry(op,failure)||stopped())throw failure;
                remaining--;
                local++;
                last=code(failure.operation)+" · "+code(failure.phase);
                update(label(stage)+" · 等待数据库写入");
                pause.accept(35L<<turn);
            }
        }
    }
}
