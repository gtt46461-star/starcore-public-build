package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;

/** One read, two views. Text and the exact receipt always come from the same
 * completed page. No second SQL query or changes to pagination on a toggle. */
final class TablePresentationR24 {
    private static final int SECTION=2048;
    final List<String> detail,original;
    final String receipt;

    TablePresentationR24(Map<String,Object> page,String header){
        Map<String,Object> copy=new TreeMap<>(page);
        copy.remove("receiptSha256");
        String digest=StatsR27.sha256(JsonR27.write(copy));
        if(!digest.equals(page.get("receiptSha256")))throw new IllegalArgumentException("PAGE_RECEIPT_CHANGED");
        List<?> rows=(List<?>)copy.get("rows");
        if(rows==null||!(copy.get("shown") instanceof Number)
                ||rows.size()!=((Number)copy.get("shown")).intValue()||rows.size()>20)
            throw new IllegalArgumentException("PAGE_ROW_COUNT");
        receipt=digest;
        copy.put("receiptSha256",digest);
        original=sections(JsonR27.write(copy));
        StringBuilder text=new StringBuilder(header);
        text.append("\n核对码 ").append(digest,0,12).append(" · 完整记录见校验原文\n");
        long index=((Number)copy.get("offset")).longValue();
        for(Object row:rows){
            text.append("\n第 ").append(++index).append(" 行\n");
            Map<?,?> values=(Map<?,?>)row;
            for(Map.Entry<?,?> entry:values.entrySet()){
                String key=String.valueOf(entry.getKey());
                Object value=entry.getValue();
                text.append(title(key)).append("  ");
                if("probabilityVectorR35".equals(key)&&value instanceof List){
                    List<?> vector=(List<?>)value;
                    for(int i=0;i<vector.size();i++){
                        if(i%5==0)text.append('\n');
                        text.append(i+1).append("号 ").append(String.format(java.util.Locale.ROOT,"%.2f%%",
                                ((Number)vector.get(i)).doubleValue()*100.)).append("  ");
                    }
                }else if("probabilityStateR35".equals(key)){
                    switch(String.valueOf(value)){
                        case "READ_ORIGINAL":text.append("已从原始概率读回");break;
                        case "SKIPPED_GAP":text.append("数据有缺口，本期无预测");break;
                        case "DEADLINE_MISSED":text.append("已过截止时间，本期无预测");break;
                        case "ABSTAIN_SET_SUPPORT":text.append("候选集合不足，本期未出手");break;
                        default:text.append("概率原件未通过校验");break;
                    }
                }else if("probabilities".equals(key)&&"BINARY_ORIGINAL_IN_SOURCE".equals(value)){
                    text.append("原始字节保留在数据库");
                }else if(value==null)text.append("未记录");
                else if(value instanceof List<?>)text.append(((List<?>)value).size()).append(" 项，详见原文");
                else if(value instanceof Map<?,?>)text.append("结构化记录，详见原文");
                else{
                    String v=String.valueOf(value);
                    if(v.isEmpty())text.append("空字符串");
                    else{
                        int end=Math.min(120,v.length());
                        if(end<v.length()&&Character.isSurrogatePair(v.charAt(end-1),v.charAt(end)))--end;
                        for(int i=0;i<end;i++){
                            char ch=v.charAt(i);
                            text.append(Character.isISOControl(ch)?' ':ch);
                        }
                        if(end<v.length())text.append("…（节选）");
                    }
                }
                text.append('\n');
            }
        }
        detail=sections(text.toString());
    }
    static List<String> sections(String text){
        if(text.length()<=SECTION)return Collections.singletonList(text);
        ArrayList<String> list=new ArrayList<>();
        for(int start=0;start<text.length();){
            int end=Math.min(text.length(),start+SECTION);
            if(end<text.length()&&Character.isSurrogatePair(text.charAt(end-1),text.charAt(end)))--end;
            list.add(text.substring(start,end));
            start=end;
        }
        return Collections.unmodifiableList(list);
    }
    private static String title(String key){
        switch(key){
            case "run_id":return "研究记录";
            case "task_id":case "task_key":return "任务";
            case "dataset_hash":return "数据集指纹";
            case "source_commit":return "来源提交";
            case "source_revision":return "来源修订";
            case "contract_hash":return "合同摘要";
            case "summary_json":return "研究摘要";
            case "payload_json":return "明细";
            case "measure_key":return "测量项";
            case "kind":return "类型";
            case "role":return "数据角色";
            case "from_ordinal":return "起始序号";
            case "to_ordinal":return "结束边界序号";
            case "through_ordinal":return "截至序号";
            case "policy_hash":return "策略指纹";
            case "parent_hash":return "亲本指纹";
            case "child_policy_hash":return "子代指纹";
            case "generation":return "代次";
            case "atom_id":return "原子标识";
            case "n_select":return "选择段样本数";
            case "missing_rate":return "缺失比例";
            case "state":case "status":return "状态（"+key+"）";
            case "target_ordinal":return "目标序号";
            case "target_issue":case "issue":return "期号";
            case "position":return "位置";
            case "reason":return "原因";
            case "stage":return "阶段";
            case "frozen_at":return "冻结时间（毫秒）";
            case "settled_at":return "结算时间（毫秒）";
            case "deadline_at":return "截止时间（毫秒）";
            case "recorded_at":return "记录时间（毫秒）";
            case "probabilities":return "概率原始值";
            case "probabilityVectorR35":return "本位置各号码概率";
            case "probabilityDigestR35":return "概率原件摘要";
            case "probabilityStateR35":return "概率读取状态";
            case "projectionError":return "原件校验错误";
            case "unit":return "单位";
            default:return key;
        }
    }
}
