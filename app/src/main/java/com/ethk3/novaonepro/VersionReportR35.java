package com.ethk3.novaonepro;

import java.io.*;
import org.json.*;

/** Delivery projection of the re-counted immutable calendar. No DbStore, service
 * start, report regeneration, grant, or current-process counters on the UI path. */
final class VersionReportR35 {
    private VersionReportR35(){}
    static final String KEY="versionReportR35";
    private static void require(boolean ok)throws IOException{
        if(!ok)throw new IOException("REPORT_R35_VERSION_CONFLICT");
    }
    static void publish(JSONObject index,JSONObject semantics,String job,ReportNativeCP4.Control control)throws Exception{
        ReportPublicationCP12.checkR30(control);
        JSONObject coverage=semantics.getJSONObject("coverageR24");
        JSONObject versions=semantics.getJSONObject(VersionWindowR35.KEY);
        JSONObject summary=versions.getJSONObject("summary");
        JSONObject assessment=semantics.getJSONObject("checkAssessmentR342");
        JSONObject executed=assessment.getJSONObject("execution");
        int n=coverage.getInt("registered"),done=coverage.getInt("executed");
        int errors=coverage.getInt("readErrors"),cancelled=coverage.getInt("cancelled");
        String commit=semantics.getString("sourceCommit"),snapshot=semantics.getString("snapshotSha256");
        require(job.matches("[a-f0-9]{64}")&&job.equals(index.getString("jobId"))
                &&job.equals(semantics.getString("jobId"))&&job.equals(coverage.getString("jobId"))
                &&snapshot.matches("[a-f0-9]{64}")&&snapshot.equals(coverage.getString("snapshotSha256"))
                &&snapshot.equals(summary.getString("snapshot"))&&commit.matches("[a-f0-9]{40}")
                &&commit.equals(summary.getJSONObject("rev35").getString("commit"))
                &&VersionWindowR35.ORIGINAL.equals(summary.getJSONObject("original").getString("commit"))
                &&n==96&&done>=0&&errors>=0&&cancelled>=0&&done+errors+cancelled==n
                &&assessment.getInt("registeredCheckDenominator")==n&&executed.optInt("EXECUTED",0)==done
                &&executed.optInt("READ_ERROR",0)==errors&&executed.optInt("CANCELLED",0)==cancelled);
        JSONObject exporter=index.getJSONObject("exportR24");
        require(snapshot.equals(exporter.getString("snapshotSha256"))
                &&commit.equals(exporter.getString("sourceCommit"))
                &&summary.getJSONObject("rev35").getString("release").equals(exporter.getString("release"))
                &&semantics.getString("reportSha256").matches("[a-f0-9]{64}"));
        JSONObject health=semantics.optJSONObject("sourceHealthR341");
        JSONObject view=new JSONObject().put("format","R35_REPORT_FILTER_1")
                .put("coverage",coverage).put("calendar",versions).put("report",semantics.getString("reportSha256"))
                .put("omitted",semantics.optString("omittedPayloads",""))
                .put("unavailable",health==null?JSONObject.NULL:health.opt("unavailable"))
                .put("empty",health==null?JSONObject.NULL:health.opt("empty"));
        if(semantics.has(ObjectReadbackR35.KEY)){
            JSONObject objects=semantics.getJSONObject(ObjectReadbackR35.KEY);
            ObjectReadbackR35.render(objects,commit,snapshot,view.getString("report"));
            view.put(ObjectReadbackR35.KEY,objects);
        }
        if(semantics.has(ShadowReportR35.KEY)){
            var shadow=semantics.getJSONObject(ShadowReportR35.KEY);
            require(snapshot.equals(shadow.getString("snapshot"))&&summary.getString("database").equals(shadow.getString("database"))
                    &&ShadowReportR35.MEMBER.equals(shadow.getString("member"))&&shadow.getString("sha256").matches("[0-9a-f]{64}"));
            view.put(ShadowReportR35.KEY,shadow);
        }
        require(view.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=12288);
        index.put(KEY,view);
    }
    private static String val(JSONObject m,String key)throws JSONException{
        return m.isNull(key)?"未观测":m.getString(key);
    }
    private static String proof(JSONObject m,String key)throws JSONException{
        if(!m.has(key))return "未观测";
        switch(m.getString(key)){
            case "NOT_INSTRUMENTED":return "原版本未记录";
            case "READ_ERROR":return "读取失败";
            case "AMBIGUOUS_ROWS":return "回执不唯一";
            case "READ":return "已读回";
            default:return "未观测";
        }
    }
    private static String reason(String state){
        switch(state){
            case "NO_SCOPED_EVENTS":return "该版本在水位内无可归属的阶段事件";
            case "READ_ERROR":return "事件表或版本来源读取失败";
            case "NO_DISTINCT_REV35_BUILD":return "此快照属于原版本";
            case "ANCHOR_NOT_OBSERVABLE":return "最近 8,192 条来源记录无法确定期号边界";
            case "EVENT_LIMIT_EXCEEDED":return "窗口事件超过 16,384 条，未使用部分统计";
            case "INVALID_CALENDAR":return "来源中的期号无效";
            default:return "无法确认版本范围";
        }
    }
    static String render(JSONObject index,boolean live)throws Exception{
        if(!index.has(KEY))return "这份报告没有经过核验的版本明细。原报告仍可从导出菜单取回。";
        JSONObject view=index.getJSONObject(KEY);
        JSONObject coverage=view.getJSONObject("coverage");
        JSONObject both=view.getJSONObject("calendar").getJSONObject("summary");
        JSONObject m=both.getJSONObject(live?"rev35":"original");
        String hash=coverage.getString("snapshotSha256");
        require(index.getString("jobId").equals(coverage.getString("jobId"))
                &&hash.equals(both.getString("snapshot"))&&hash.matches("[0-9a-f]{64}")
                &&"R35_REPORT_FILTER_1".equals(view.getString("format")));
        JSONObject exporter=index.getJSONObject("exportR24"),current=both.getJSONObject("rev35");
        require(hash.equals(exporter.getString("snapshotSha256"))
                &&current.getString("commit").equals(exporter.getString("sourceCommit"))
                &&current.getString("release").equals(exporter.getString("release")));
        StringBuilder b=new StringBuilder(live?"Rev35 当前受测提交":"原版 414");
        b.append("  ").append(m.getString("commit"),0,12).append("\n快照  ").append(hash,0,16)
            .append("\n整份报告已执行 ").append(coverage.getInt("executed")).append(" / ").append(coverage.getInt("registered"))
            .append(" 项，读取失败 ").append(coverage.getInt("readErrors")).append("，取消 ").append(coverage.getInt("cancelled"))
            .append("\n报告来源不可用 ").append(val(view,"unavailable")).append("，确认空来源 ").append(val(view,"empty"))
            .append("\n交付分卷 ").append(val(index,"exportedVolumes")).append(" / ").append(val(index,"expectedVolumes"))
            .append("，缺卷 ").append(val(index,"omittedVolumes"));
        if(view.has(ObjectReadbackR35.KEY)){
            b.append(ObjectReadbackR35.render(view.getJSONObject(ObjectReadbackR35.KEY),
                    current.getString("commit"),hash,view.getString("report")));
        }else b.append("\n此版本未附图表和逻辑表逐项读取回执。");
        if(!view.optString("omitted").isEmpty())b.append("\n省略范围  ").append(view.getString("omitted"));
        b.append("\n\n");
        if(!"OBSERVED".equals(m.getString("state")))return b.append(reason(m.getString("state"))).toString();
        int n=m.getInt("calendar");
        require(n>0&&n<=120);
        b.append(m.getString("first")).append(" 至 ").append(m.getString("last"))
            .append("\n最近 8,192 条版本来源内的连续日历，共 ").append(n).append(" 期，缺口 ").append(m.getInt("gaps"))
            .append("\n各阶段独立按期计数，缺口保留在分母中");
        String[][] stages={{"requested","已请求"},{"started","开始推理"},{"bound","冻结历史"},{"engines","五组计算已核对"},
                {"canonical","唯一提交事件"},{"durable","5 秒内持久确认"},{"settled","结算事件"},
                {"settlementReturn","结算返回已读回"},{"learned","学习事件"},{"historyWait","等待历史"},
                {"rejected","拒绝"},{"expired","过期"}};
        for(String[] s:stages){
            b.append('\n').append(s[1]).append("  ").append(val(m,s[0]));
            if(m.has(s[0]))b.append(" / ").append(n);
        }
        b.append("\n提交证据  ").append(proof(m,"commitProof")).append("，结算证据  ").append(proof(m,"settlementProof"))
            .append("\n首拒  ").append(val(m,"firstRejectedTarget")).append(' ').append(val(m,"firstReject"))
            .append("\n最近触发  ").append(val(m,"triggerIssue")).append(' ').append(val(m,"lastTrigger"))
            .append("\n最近冻结  ").append(val(m,"lastInput")).append("，连续深度 ").append(val(m,"depth"))
            .append("\n最长耗时（毫秒）  冻结 ").append(val(m,"maxFrozenMs")).append("，确认 ").append(val(m,"maxDurableMs"))
            .append("，首见至结算 ").append(val(m,"maxSettlementMs"))
            .append("\n\n已核实正式交易 ").append(m.getInt("submitted")).append("，已结 ").append(m.getInt("paid"))
            .append("，未确认结果 ").append(m.getInt("pending")).append("，交易证据不足 ").append(m.getInt("ticketUnknown"));
        if(m.getInt("submitted")>0)b.append("\n已核实交易的最终命中数范围 ").append(m.getInt("hitLower"))
                .append(" 至 ").append(m.getInt("hitUpper")).append(" / ").append(m.getInt("submitted"));
        b.append("\n冲突期 ").append(m.getInt("conflicts")).append("，异常事件 ").append(m.getInt("invalid"))
            .append("，范围外或无归属事件 ").append(m.getInt("otherOrUnscoped"))
            .append("\n仅供工程核对。自然未来表现须按完整预登记时段另验。");
        return b.toString();
    }
    static String research(JSONObject index)throws Exception{
        JSONObject view=index.optJSONObject(KEY);
        if(view==null||!view.has(ShadowReportR35.KEY))return "此报告未附可核对的影子研究账本。";
        render(index,true);
        JSONObject ref=view.getJSONObject(ShadowReportR35.KEY);
        JSONObject calendar=view.getJSONObject("calendar").getJSONObject("summary");
        require(calendar.getString("snapshot").equals(ref.getString("snapshot"))
                &&calendar.getString("database").equals(ref.getString("database")));
        JSONObject s=ref.getJSONObject("summary");
        StringBuilder b=new StringBuilder("影子研究独立取样，按原始结算逐期与主快照匹配。\n不授予出手资格，不计入正式胜率。\n");
        switch(s.getString("state")){
            case "OBSERVED":break;
            case "NO_LEDGER":return b.append("尚未找到对应的研究账本。").toString();
            case "EMPTY_LEDGER":return b.append("已读取账本，尚无该协议的计划期或缺口。").toString();
            case "CHANGED_DURING_READ":return b.append("取样时账本有新提交，已舍弃本次不一致的读数。").toString();
            case "CLOCK_CHANGED":return b.append("采样期间时钟回拨，无法确定水位。").toString();
            default:return b.append("账本或来源核对失败  ").append(s.getString("state")).toString();
        }
        if(s.getBoolean("quarantined"))b.append("存在来源冲突，协议已隔离。\n");
        b.append(s.getString("first")).append(" 至 ").append(s.getString("last")).append("，共 ").append(s.getInt("calendar")).append(" 期")
            .append("\n计划 ").append(s.getInt("planned")).append("，缺口 ").append(s.getInt("gaps"))
            .append("，其中无记录 ").append(s.getInt("unrecorded")).append("，读取异常 ").append(s.getInt("rowErrors"))
            .append("\n首次提示 ").append(val(s,"noticeIssue")).append(' ').append(val(s,"firstNotice"))
            .append("\n已确认 ").append(s.getInt("confirmed")).append("，早线满 24 期 ").append(s.getInt("early"))
            .append("，背景 ").append(s.getInt("background")).append("，其中不足 24 期 ").append(s.getInt("shortHistory"))
            .append("\n最近输入 ").append(val(s,"lastInput")).append("，深度 ").append(val(s,"lastDepth"))
            .append("\n可见时间上界（毫秒） ").append(val(s,"inputWatermark"))
            .append("\n反馈时间上界（毫秒） ").append(val(s,"feedbackWatermark"))
            .append("\n窗口内待回执 ").append(s.getInt("pendingReceipts")).append("，待学习 ").append(s.getInt("learnOutstanding"))
            .append("，研究队列未完成 ").append(s.getInt("trialOutstanding")).append("，其中待返回 ").append(s.getInt("writtenNotReturned"))
            .append("\n回执 ").append(s.getInt("receipts")).append("，匹配主库 ").append(s.getInt("matched"))
            .append("，未核实 ").append(s.getInt("unknownLabels")).append("，已学习 ").append(s.getInt("learned"))
            .append("\n后续输入采用窗口内模型 ").append(s.getInt("modelUsed")).append(" 期");
        if(s.has("usedIn"))b.append("，最近一次从 ").append(s.getString("usedFrom")).append(" 用到 ").append(s.getString("usedIn"));
        b.append("\n耗时上界（毫秒） 从计划到确认 ").append(val(s,"maxElapsedMs")).append("，从首见到学习 ").append(val(s,"maxLearnMs"))
            .append("\n具备预警输入 ").append(s.getInt("riskObserved")).append("，预警 ").append(s.getInt("alarms"))
            .append("，分歧触发 ").append(s.getInt("pulses"))
            .append("\n最近风险分数 ").append(val(s,"risk")).append("，期号 ").append(val(s,"riskIssue"))
            .append("\n临时投影符合条件 ").append(s.getInt("eligibleInline")).append("，已核实 ").append(s.getInt("appliedInline"))
            .append("\n影子票 ").append(s.getInt("tickets")).append("，已结 ").append(s.getInt("settled"))
            .append("，最终命中数范围 ").append(s.getInt("hitLower")).append(" 至 ").append(s.getInt("hitUpper"))
            .append("\n八路复核 ").append(s.getInt("paired")).append(" 期，共 ").append(s.getInt("verifiedArms")).append(" 条")
            .append("\n\n同一早线的后续比较 ").append(s.getInt("comparedEarly")).append(" 期。每期净增按命中差扣除 0.3 倍出手数差计算，分母含双方均未出手的比较期。");
        JSONArray groups=s.getJSONArray("generations");
        for(int i=0;i<groups.length();i++){
            var g=groups.getJSONObject(i);
            b.append("\n\n第 ").append(g.getInt("generation")).append(" 代，谱系深度 ").append(g.getInt("lineageDepth"))
                    .append("，选择样本 ").append(g.getInt("support")).append("，评估 ").append(g.getInt("calendar")).append(" 期");
            switch(g.getString("selection")){
                case "INITIAL":b.append("，初始结构");break;
                case "UNDERPOWERED":b.append("，样本不足");break;
                case "RETAINED":b.append("，沿用原结构");break;
                case "ALTERNATE":b.append("，替代结构试验");break;
            }
            for(String[] item:new String[][]{{"parent","前代公式"},{"original","原选择器"},{"naive","朴素对照"},{"frozen","固定模型"}}){
                var pair=g.optJSONObject(item[0]);
                if(pair==null)continue;
                b.append("\n与").append(item[1]).append("比较，共同出手 ").append(pair.getInt("common"))
                    .append("，救回 ").append(pair.getInt("rescued")).append("，损失 ").append(pair.getInt("lost"))
                    .append("，单方出手 ").append(pair.getInt("childOnly")).append(" / ").append(pair.getInt("controlOnly"))
                    .append("，每期净增 ").append(String.format(java.util.Locale.ROOT,"%+.5f",pair.getDouble("netExcessPerPeriod")));
            }
        }
        return b.toString();
    }
}
