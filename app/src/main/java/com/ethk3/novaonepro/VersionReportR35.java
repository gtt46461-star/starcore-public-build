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
}
