package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Formatting never re-queries a ledger. All display variants consume this one
 * immutable invocation result, including the denominator and the read state. */
final class ExposureLedgerR24 {
    private static final Map<SQLiteDatabase,Long> last=new WeakHashMap<>();
    static void current(SQLiteDatabase db,Models.RuntimeStats stats,long at){
        ExposureReportR24 report=ExposureReportR24.view(db,at,null);
        synchronized(last){
            if(readable(report))last.put(db,at);
            apply(stats,report,last.getOrDefault(db,0L));
        }
    }
    static boolean readable(ExposureReportR24 view){
        return !ExposureReportR24.FAILURE.equals(view.state)&&!DeploymentR24.UNKNOWN.equals(view.state);
    }
    static void apply(Models.RuntimeStats stats,ExposureReportR24 report,long previous){
        stats.exposureR24=report;
        stats.ledgerLastValidAt=previous;
        if(DeploymentR24.NONE.equals(report.state)){
            // Keep historical non-deployment observations visible, without
            // treating historical actions as new qualified exposures.
            stats.ledgerRead=true;
            stats.unclassifiedTrades+=stats.committedTrades();
            stats.betCount=stats.openTrades=stats.hitCount=stats.recentReal=0;
            stats.pnl=0;stats.recalc();return;
        }
        stats.ledgerRead=readable(report);
        var a=report.account;
        stats.betCount=Math.toIntExact(a.settled);stats.hitCount=Math.toIntExact(a.hits);
        stats.openTrades=Math.toIntExact(a.submitted-a.settled);
        stats.pnl=a.pnl;stats.unclassifiedTrades=Math.toIntExact(a.quarantined);
        stats.frozenAll=Math.toIntExact(a.frozen);stats.shadowObservationCount=Math.toIntExact(a.shadows);
        stats.shadowSettledCount=Math.toIntExact(a.shadowDone);stats.shadowHitCount=Math.toIntExact(a.shadowHits);
        stats.recentDraws=Math.toIntExact(a.recentDraws);stats.recentReal=Math.toIntExact(a.recentReal);
        stats.maxDrawdown=a.maxDrawdown;stats.loseStreak=Math.toIntExact(a.streak);stats.recalc();
    }
    static String key(Models.RuntimeStats stats){
        if(stats.exposureR24==null)return "";
        return ExposureReportR24.VERSION+"|"+stats.exposureR24.readerDigest+"|"+
                (stats.ledgerRead?0:stats.ledgerLastValidAt);
    }
    static String unavailable(Models.RuntimeStats stats){
        var view=stats.exposureR24;
        return (DeploymentR24.UNKNOWN.equals(view.state)?"部署或原账待核":"正式账读取失败")+
                " · "+view.reason+" · 上次有效读取 "+
                (stats.ledgerLastValidAt==0?"暂无":new java.text.SimpleDateFormat(
                        "MM-dd HH:mm:ss",Locale.ROOT).format(new java.util.Date(stats.ledgerLastValidAt)));
    }
    static String ratio(long a,long n){
        return n<=0?"暂无样本":String.format(Locale.ROOT,"%.1f%% (%d/%d)",100d*a/n,a,n);
    }
    static String window(ExposureReportR24 view){
        if(DeploymentR24.NONE.equals(view.state))return "尚未部署 · 正式频率暂无样本";
        if(!readable(view))return "正式频率待核 · "+view.reason;
        var d=view.due;
        String scheduled=view.periods==0?"暂无到期目标":ratio(d.submitted,view.periods);
        boolean conflict=view.account.quarantined!=0;
        return "部署出手率 "+(conflict?"待核":scheduled)+" · 合格提名出手率 "+
                (conflict?"待核":ratio(d.submitted,d.qualified))+
                "\n"+view.from+" 至 "+view.to+" · 停用 "+view.paused+" · 漏采 "+(view.periods-d.opened)+
                " · 漏冻 "+(view.periods-d.frozen)+" · 隔离 "+view.account.quarantined+" · 不计入 "+view.account.excluded+
                (conflict?" · 已记录 "+view.account.recorded+" · 未核实 "+view.account.unverified:"")+
                (d.reasons.isEmpty()?"":"\n未出手 "+top(d.reasons))+
                (d.conflicts.isEmpty()?"":" · 待核 "+top(d.conflicts));
    }
    private static String top(Map<String,Long> reasons){
        String key="";long count=0;
        for(var e:reasons.entrySet())if(e.getValue()>count){key=e.getKey();count=e.getValue();}
        String name;
        switch(key){
            case "MISSING_SELECTION":name="未完成选择";break;
            case "NO_SELECTION":name="无候选";break;
            case "MISSING_FREEZE":name="未冻结";break;
            case "PURE_SHADOW":name="仅影子";break;
            case "MODEL_NOT_PROVEN":name="模型证据不足";break;
            case "MISSING_ORIGINAL":name="原件不足";break;
            case "USER_DISABLED":name="用户停用";break;
            case "USER_SCOPE_MISSING":name="超出授权范围";break;
            default:name=key;
        }
        return name+" "+count+" 期"+(reasons.size()>1?" 等 "+reasons.size()+" 类":"");
    }
    static String summary(ExposureReportR24 view){
        Models.RuntimeStats stats=new Models.RuntimeStats();apply(stats,view,0);
        if(!stats.ledgerRead)return unavailable(stats);
        return UiFormatter.statsLine1(stats)+"\n"+UiFormatter.statsLine2(stats)+"\n"+window(view)+
                "\n冻结 "+stats.frozenAll+" · 纯影子 "+stats.shadowObservationCount;
    }
    private ExposureLedgerR24(){}
}
