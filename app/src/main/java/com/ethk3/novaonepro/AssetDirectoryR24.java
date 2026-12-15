package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import com.ethk3.novaonepro.r952.FactorComparisonR24;
import static com.ethk3.novaonepro.AssetProgressR24.Stage;

/** Projections are computed on the read worker, never in a row binding or
 * on the main thread. The dialog retains the full identities and hashes. */
final class AssetDirectoryR24 {
    static final int STAGES=Stage.values().length,POOL=STAGES,SHADOW=STAGES+1,FACTORS=STAGES+2;
    static String name(int page){
        if(page==FACTORS)return "因子对照";
        if(page==POOL)return "逐期仲裁";
        if(page==SHADOW)return "影子排序";
        return Stage.values()[page].label;
    }
    static final class Card {
        final String title,detail,target;
        final boolean warning;
        Card(String title,String detail,boolean warning,String target){
            this.title=title;this.detail=detail;this.warning=warning;this.target=target;
        }
    }
    final List<Card> cards=new ArrayList<>();
    FactorComparisonR24 study;
    int chart=-1;
    final int page;
    String issue="",earlier="",later="",summary="";
    AssetDirectoryR24(int page){this.page=page;}
    void add(String title,String body){cards.add(new Card(title,body,false,""));}
    static String shortId(String s){
        return s==null||s.isEmpty()?"—":s.length()>41?s.substring(0,26)+"…"+s.substring(s.length()-10):s;
    }
    static String pct(Double v){return v==null?"—":String.format(Locale.ROOT,"%.2f%%",100*v);}
    static String amount(Double v){return v==null?"—":String.format(Locale.ROOT,"%+.4f",v);}
    static String present(String s){return s==null||s.isEmpty()?"—":s;}
    static String fact(String s){
        switch(s){
            case "NO_PAIR":return "尚未提出配对研究";
            case "WAIT_SCHEMA":return "等待研究表就绪";
            case "NO_PREDECLARATION":return "旧记录缺少预登记";
            case "OTHER_VERSION":return "其他版本的配对原件";
            case "WAIT_BOTH_ORIGINALS":return "等待两侧完成训练和五轮计时";
            case "UNIQUE_FRONTIER":return "实验组开发期领先";
            case "BASELINE_RETAINED":return "保留对照组";
            case "WORST_BLOCK_REGRESSION":return "最差段退化";
            case "IDENTICAL_ACTION_PATH":return "两侧动作完全相同";
            case "INCOMPARABLE_COST":return "评分成本超限";
            case "OVER_BUDGET":return "本侧超时";
            case "PEER_OVER_BUDGET":return "另一侧超时";
            case "DEVELOPMENT_LEAD":return "开发期领先";
            case "CONTROL_TRAILS":return "对照落后";
            case "RETAIN_CONTROL":return "保留对照";
            case "UPDATED_AND_USED":return "已核实更新和预测";
            case "UPDATED_NO_FORWARD_PASS":return "已更新，未核实后续预测";
            case "UPDATE_REJECTED":return "更新被拒绝";
            case "UNVERIFIED_TRANSFER_OR_INPUT":return "无法复核迁移学习或其输入";
            case "QUEUED":return "等待处理";
            case "PENDING_PAYMENT":return "等待结算";
            case "NO_VERIFIED_ACTION_FOR_ISSUED_VERSION":return "该证书没有核实的正式冻结，详见逐期仲裁";
            case "NO_POOL_ENTRY_PROOF":return "缺少该版本的入池凭据";
            case "ORIGINAL_PRIORITY":return "按既定优先级选中，须另核授权和交易";
            case ArbitrationR24.LATER:return "优先项已选中，未执行本项预检";
            case "NO_TYPED_R27_OFFER":return "当前没有可核实的 R27 提案";
            case "FIXED_ASSESSMENT_ONLY":return "固定比较项未训练";
            case "NOT_PUBLISHED":return "尚未发布";
            case "NO_FROZEN_USE":return "没有冻结预测记录";
            case "FROZEN_USE_CHANGED":return "无法核实原预测";
            case RealConsentR24.OFF:return "用户关闭";
            case RealConsentR24.NO_SCOPE:return "未获该来源授权";
            case RealConsentR24.CHANGED:return "授权代次已变更";
            case RealConsentR24.PENDING:return "正在关闭";
            case RealConsentR24.ALLOW:return "已获该来源授权";
            case "NO_SELECTION":return "无选中项";
            case "NO_FORMAL_ACTION":return "未正式出手";
            case "BET_AWAITING_SETTLEMENT":return "正式冻结待结算";
            case "SETTLED_EXACT":return "正式已结并核实";
            default:return present(s);
        }
    }
    void population(AssetAuditR24 audit,CancellationSignal stop){
        var all=audit.inventory;
        Stage stage=Stage.values()[page];
        var p=all.stage(stage);
        summary=stage.label+" "+p.count()+" · 程序 "+p.actors()+" · 凭据 "+p.records()+" · 阻断 "+p.blocked().size();
        String scope=page<2?"R27 公式":page<4?"R27 公式与 R958 模型":page==4?"R27 完整配对实验":
                page==5?"四条来源的历史签发记录，当前资格须重新核实":"全部正式授权范围";
        add("计数口径 · "+stage.unit+"\n"+scope,"原件读取时间 "+audit.asOf+"\n名单摘要\n"+p.digest()+
                "\n仅核对保留的原件。相邻阶段来源可以不同，差集按程序身份计算。");
        if(!all.outstanding.isEmpty())cards.add(new Card("有来源未核实 · 点开查看缺口",all.outstanding.toString(),true,""));
        if(page>=6){
            add("正式已结 "+audit.paid+" / "+audit.placed+" · 命中 "+audit.hits+"\n胜率 "+pct(audit.rate)+
                    " · 盈亏 "+amount(audit.net),"账本 "+audit.account+"\n"+audit.reason);
        }
        if(page>0){
            var previous=Stage.values()[page-1];
            var left=all.only(previous,stage);var right=all.only(stage,previous);
            add("与「"+previous.label+"」对比 · 只在前段 "+left.size()+" · 只在本段 "+right.size(),
                    "两个集合都按可执行身份去重。下方分列程序名单。");
            for(String id:left)add("仅在前段 · "+shortId(id),id);
            for(String id:right)add("仅在本段 · "+shortId(id),id);
        }
        for(var item:p.blocked().entrySet()){
            String id=item.getKey();
            cards.add(new Card("阻断 · "+shortId(id)+"\n"+fact(item.getValue()),id+"\n"+item.getValue(),true,
                    stage==Stage.settled&&TargetIssueResolver.isValid(id)?id:""));
        }
        for(var row:p.rows()){
            stop.throwIfCanceled();
            String info="记录\n"+row.id+"\n程序\n"+row.actor+"\n去重单位\n"+row.identity+
                    "\n角色与范围\n"+row.scope+"\n原件摘要\n"+row.evidence;
            cards.add(new Card(stage.label+" · "+shortId(row.id)+"\n"+shortId(row.actor),info,false,
                    page>=6?row.id:""));
        }
    }
    private static String adjacent(SQLiteDatabase db,String from,boolean newer,CancellationSignal stop){
        String sql="SELECT target_issue FROM "+UnifiedResearchChoiceR932.TABLE+
                (from.isEmpty()?"":" WHERE target_issue"+(newer?">?":"<?"))+
                " ORDER BY target_issue "+(newer?"ASC":"DESC")+" LIMIT 1";
        try(Cursor c=db.rawQuery(sql,from.isEmpty()?null:new String[]{from},stop)){
            return c.moveToFirst()?c.getString(0):"";
        }
    }
    static String event(String disposition){
        switch(disposition){
            case "SELECTED":return "入池 · 选中";
            case "REJECTED":return "入池 · 未通过";
            case "NOT_PREFLIGHTED":return "入池 · 未预检";
            case "ROUTE":return "来源未入选";
            case "EMPTY":return "没有候选";
            case "ISSUED_ONLY":return "签发记录 · 未确认入池";
            default:return "待核对";
        }
    }
    void arbitration(SQLiteDatabase db,String target,long at,CancellationSignal stop){
        issue=target.isEmpty()?adjacent(db,"",false,stop):target;
        if(issue.isEmpty()){summary="暂无原始仲裁记录";return;}
        earlier=adjacent(db,issue,false,stop);later=adjacent(db,issue,true,stop);
        var v=ArbitrationR24.read(db,issue,at,stop);
        summary=issue+" · "+(v.winner.isEmpty()?"无胜出项":"已选中")+" · "+fact(v.ledger);
        if(!"VERIFIED".equals(v.original))
            cards.add(new Card("早期记录 · 无完整拒因凭据",v.original,true,""));
        add("授权代次 "+(v.generation<0?"—":v.generation)+" · "+fact(v.consent)+"\n调度 "+present(v.dispatch)+" · "+present(v.gate),
                "授权 "+v.consent+"\n决策 "+v.bundle+"\n名单 "+v.roster+"\n仲裁原件 "+v.opening+
                "\n开始 "+v.captured+"\n冻结 "+v.at);
        if(v.trade>=0)add("交易 "+v.trade+" · "+(v.hit<0?"待结算":v.hit==1?"命中":"未中")+" · 盈亏 "+amount(v.net),
                "交易原件 "+v.proof+"\n签发版本 "+v.version+"\n结算 "+v.ledger+"\n旧反馈表 "+v.feedback);
        if(!v.learning.isEmpty()){
            var l=v.learning;
            add("迁移学习 · "+fact((String)l.get("state"))+"\n使用期号 "+present((String)l.get("usedFor")),
                    "学习凭据\n"+l+"\n旧反馈表\n"+v.feedback+"\n来源后续版本\n"+v.successor);
        }
        for(var e:v.events){
            stop.throwIfCanceled();
            cards.add(new Card(event(e.disposition)+" · "+shortId(e.candidate)+"\n"+fact(e.reason),
                    "候选或来源\n"+e.candidate+"\n证书\n"+present(e.certificate)+"\n"+e.disposition+"\n"+e.reason,
                    !"SELECTED".equals(e.disposition),""));
        }
    }
    static String tally(ShadowOrderingR24.Count v){return v.hits+"/"+v.paid+" · "+pct(v.rate());}
    static String threshold(Double v){return v==null?"—":Double.toString(v);}
    void ordering(ShadowEvidenceR24 r,CancellationSignal stop){
        summary="影子原件 "+r.accepted+" / "+r.attempted+" · 缺版本 "+r.unknown;
        add("逐日先锁定阈值，再核对当天结果\n仅比较排序，未提供校准概率",
                "范围 "+present(r.first)+" 至 "+present(r.last)+"\n命中 / 已结 · 命中率\n"+
                "未结不计入分母。阈值仅使用当日首笔冻结前已结的往日记录。缺少往日记录的日期只用于预热。"+
                "跨版本汇总仅供敏感性分析。全部属于开发观察。");
        if(!r.gaps.isEmpty())cards.add(new Card("原件缺口 · "+r.gaps.size()+" 类",r.gaps.toString(),true,""));
        for(var s:r.studies){
            String version=s.archive()?"跨版本敏感性":shortId(s.version);
            add(version+" · 全部 "+tally(s.all)+"\n前 15% "+tally(s.high)+" · 前 30% "+tally(s.broad),
                    s.version+"\n来源 "+r.sourceVersions.getOrDefault(s.version,Collections.emptyList())+
                    "\n预热 "+tally(s.warmup)+"\n完整性摘要\n"+s.digest);
            for(var d:s.days){
                stop.throwIfCanceled();
                boolean warm=d.priorPaid==0;
                add(d.day+" · "+(warm?"预热":"前 15% "+tally(d.high)+" · 前 30% "+tally(d.broad))+
                        "\n全部 "+tally(d.all)+" · 此前已结 "+d.priorPaid,s.version+
                        "\n当日冻结界限 "+d.before+"\n往日迟结或未结 "+d.priorLate+
                        "\n前 15% 阈值 "+threshold(d.top15)+"\n前 30% 阈值 "+threshold(d.top30)+
                        "\n当日待结 "+(d.all.n-d.all.paid)+"\n原件摘要\n"+d.evidence);
            }
        }
        for(var item:r.excluded.entrySet())
            cards.add(new Card("未计入 · "+item.getKey(),item.getValue(),true,""));
    }
    private static String arm(String value){
        switch(value){
            case "WITHOUT_INTERACTION":return "移除交互项";
            case "WITH_INTERACTION":return "加入交互项";
            case "OWN_LAG":return "本位置滞后";
            case "CROSS_LAG":return "跨位置滞后";
            default:return value;
        }
    }
    private void side(FactorComparisonR24.Side p){
        add(arm(p.arm)+" · "+fact(p.reason)+"\n"+p.hits+" / "+p.actions+" · "+pct((double)p.hits/p.actions)
                +String.format(Locale.ROOT,"\n交叉熵 %.4f · Brier %.4f · P95 %.3f ms",p.ce,p.brier,p.p95/1.e6),
                "程序 "+p.candidate+"\n模型制品 "+p.artifact+"\n未校准前三概率的 Brier 分数 "+p.rawTop3Brier+
                "\n对照凭据 "+p.seal+"\n"+p.receipt);
    }
    void comparison(FactorComparisonR24 group){
        issue=group.pair;earlier=group.before;later=group.after;study=group;
        summary=(issue.isEmpty()?"":"实验组 "+(1+Integer.parseInt(issue))+" · ")+
                (group.why.isEmpty()?fact(group.decision):fact(group.why));
        if(!group.why.isEmpty()){
            for(String state:group.states)cards.add(new Card(state,group.why,true,""));
            return;
        }
        add("开发验证 · 位置 "+group.position+"\n"+group.first+" 至 "+group.last+
                "\n每段 30 期，柱顶显示命中数",
                "同日历比较。开发样本不计入独立未来或正式盈亏。计时使用相同环境下各五轮评分。"+
                "\n分组原件 "+group.proof);
        chart=cards.size();
        var a=group.control;var b=group.variant;
        StringBuilder values=new StringBuilder();
        for(int i=0;i<4;i++)values.append("第 ").append(i+1).append(" 段 · 对照 ").append(a.hits(i))
                .append("/30 · 实验 ").append(b.hits(i)).append("/30\n");
        add("分段命中对比",values.toString());
        side(a);side(b);
        if(!group.hint.isEmpty())add("下一次研究优先方向 · "+group.hint+
                (group.application.isEmpty()?"\n尚无采用凭据":"\n已执行搜索，点击查看选择差异"),present(group.application));
        for(int i=0;i<a.rows.size();i++){
            String[] x=a.rows.get(i).split("\\|"),y=b.rows.get(i).split("\\|");
            add(x[0]+" · 开出 "+x[2]+"\n对照 "+digits(x)+" · 实验 "+digits(y),
                    "原始前三概率和（未校准）\n对照 "+pct(Double.valueOf(x[4]))+
                            "\n实验 "+pct(Double.valueOf(y[4]))+"\n"+a.rows.get(i)+"\n"+b.rows.get(i));
        }
    }
    private static String digits(String[] row){
        int mask=Integer.parseInt(row[1]);
        var b=new StringBuilder();for(int i=0;i<10;i++)if((mask&(1<<i))!=0)b.append(i+1).append(' ');
        return b+("1".equals(row[3])?"中":"未中");
    }
    static AssetDirectoryR24 load(SQLiteDatabase db,int page,String issue,CancellationSignal stop){
        var result=new AssetDirectoryR24(page);
        long revision=FormalCalendarR24.scalar(db,"PRAGMA data_version"),at=System.currentTimeMillis();
        if(page==POOL)result.arbitration(db,issue,at,stop);
        else if(page==FACTORS)result.comparison(FactorComparisonR24.read(db,issue,at,stop));
        else if(page==SHADOW)result.ordering(ShadowEvidenceR24.read(db,stop),stop);
        else result.population(AssetAuditR24.read(db,at,stop),stop);
        stop.throwIfCanceled();
        if(revision!=FormalCalendarR24.scalar(db,"PRAGMA data_version"))
            throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        return result;
    }
}
