package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** Read-only development receipts. This view never creates an exposure, policy or P/L entry. */
public final class DiscoverySummaryR24 {
    private DiscoverySummaryR24(){}
    static final String NONE="暂无已结束的策略搜索记录。";
    static final int BYTE_CAP=393216;
    static final String QUERY="SELECT generation,dataset_hash,CASE WHEN length(CAST(detail_json AS BLOB)) "
            +"BETWEEN 1 AND "+BYTE_CAP+" THEN detail_json END,length(CAST(detail_json AS BLOB)) FROM r27_generation WHERE loop=? "
            +"ORDER BY generation DESC LIMIT 3";

    public static String recent(SQLiteDatabase db,CancellationSignal stop){
        stop.throwIfCanceled();
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r27_generation'",null,stop)){
            if(!c.moveToFirst())return NONE;
        }
        StringBuilder b=new StringBuilder();
        try(Cursor c=db.rawQuery(QUERY,new String[]{RuntimeR27.LOOP},stop)){
            while(c.moveToNext()){
                stop.throwIfCanceled();
                long generation=c.getLong(0);
                String text;
                try{
                    int id=Math.toIntExact(generation);String source=c.getString(1);
                    text=c.isNull(2)?DiscoveryPagesR24.describe(db,stop,id,source,c.getLong(3)):
                            describe(id,source,c.getString(2));
                }catch(RuntimeException bad){
                    stop.throwIfCanceled();
                    text="本代记录不完整、过大或未通过核对。";
                }
                if(b.length()>0)b.append("\n\n");
                b.append("第 ").append(generation).append(" 代\n").append(text);
            }
        }
        stop.throwIfCanceled();
        return b.length()==0?NONE:b.toString();
    }
    static String describe(int generation,String source,String json){
        check(source!=null&&source.matches("[0-9a-f]{64}")&&json.length()<=BYTE_CAP);
        Map<String,Object> record=row(JsonR27.parse(json));
        check(generation==count(record,"generation",Integer.MAX_VALUE)&&source.equals(record.get("datasetHash")));
        String extraText=ResearchSheetR24.read(record,generation,source);
        StringBuilder b=introduction(record,generation,source);
        if(b.length()==0)return extraText.isEmpty()?"本代未记录公式搜索。":extraText;
        if(!extraText.isEmpty())b.append("\n").append(extraText);
        return b.toString();
    }
    static StringBuilder introduction(Map<String,Object> record,int generation,String source){
        Object primary=record.get(InductionLedgerR24.KEY),other=record.get(DiscoveryCohortR24.KEY);
        if(primary==null){
            check(other==null);
            return new StringBuilder();
        }
        StringBuilder b=new StringBuilder();
        Set<Integer> positions=new HashSet<>();
        append(b,row(primary),generation,source,0,positions);
        if(other!=null){
            check(other instanceof List);
            List<?> extra=(List<?>)other;
            check(extra.size()>=1&&extra.size()<=2);
            int prior=0;
            for(Object raw:extra){
                var channel=row(raw);
                // Offsets are independent rotating cursors. A position
                // collision can skip the middle lane for one generation.
                int offset=count(channel,"axisOffset",7);
                check((offset==3||offset==7)&&offset>prior);
                b.append('\n');
                append(b,channel,generation,source,offset,positions);
                prior=offset;
            }
        }
        return b;
    }
    private static void append(StringBuilder b,Map<String,Object> original,int generation,
                               String source,int offset,Set<Integer> positions){
        var t=new LinkedHashMap<>(original);
        var fit=row(t.get("fit"));
        check(generation==count(t,"generation",Integer.MAX_VALUE)&&source.equals(t.get("source"))
                &&"EXPOSED_DEVELOPMENT".equals(t.get("role"))&&Boolean.FALSE.equals(fit.get("formal")));
        if(!SymbolicInductionR24.hasDescriptor(fit.get("version"))){
            check(SymbolicInductionR24.hasOriginalReplay(fit.get("version"))&&!fit.containsKey(DescriptorChallengeR24.KEY));
            b.append("旧版记录，未单独比较描述特征。");return;
        }
        Object link=t.remove("feedback");
        check(StatsR27.sha256(JsonR27.write(t)).equals(link));
        check(t.get("cursor") instanceof Long);
        long cursor=(long)t.get("cursor");
        int axis=count(t,"axis",10),excluded=count(t,"previousLag",3);
        check(cursor>=0&&axis==(cursor%10+offset)%10+1&&positions.add(axis));
        String prev=(String)t.get("previous");
        check(prev==null?excluded==0:prev.matches("[0-9a-f]{64}"));
        Object retained=t.remove("retained"),decision=t.remove("result"),next=t.remove("excludeNext");
        check(retained instanceof Boolean&&decision instanceof String&&t.remove("nextPrior") instanceof List);
        boolean alive=(boolean)retained;
        boolean candidate=t.containsKey("candidate");
        check(candidate==t.containsKey("gateOrRetirement")&&candidate==t.containsKey("paired"));
        t.remove("gateOrRetirement");
        InductionLedgerR24.verifyTrial(t,offset,cursor,axis-1,excluded,prev);
        String why=(String)decision;
        if(candidate)checkResult(row(t.get("paired")),why,alive);
        else check(!alive&&why.equals(fit.get("result")));
        int lag=fit.containsKey("primaryLag")?count(fit,"primaryLag",3):0;
        check(next instanceof Long&&(long)next==(lag==0?excluded:alive?0:lag));
        b.append("第 ").append(axis).append(" 位 · ").append(explain(why));
        if(lag==0)return;
        check(lag!=excluded&&count(fit,"generation",Integer.MAX_VALUE)==generation
                &&(long)fit.get("cursor")==cursor);
        b.append("\n").append(count(fit,"trainRows",SymbolicInductionR24.MAX_ROWS)).append(" 期训练样本");
        if(fit.containsKey(DescriptorChallengeR24.KEY)){
            Map<String,Object> comparison=row(fit.get(DescriptorChallengeR24.KEY));
            b.append(" · ").append(((List<?>)comparison.get("compared")).size()).append(" 项描述对照");
            if(comparison.containsKey("arm"))
                b.append(Boolean.TRUE.equals(comparison.get("bothImproved"))?" · 两段均胜对照":" · 未连续两段胜对照");
        }
        RegimeReadbackR24.append(b,fit);
        if(fit.containsKey(DescriptorChallengeR24.KEY)){
            var match=row(fit.get(DescriptorChallengeR24.KEY));
            if(!"".equals(match.get("candidate"))){
                var node=PolicyAstR27.parse((String)match.get("candidate"));
                b.append("\n本轮关系式 · ").append(PolicyAstR27.describe(node));
                var pool=(List<?>)match.get("compared");
                if(!pool.isEmpty()){
                    int best=count(match,"winner",pool.size()-1);
                    String baseline=(String)list(pool.get(best),3).get(0);
                    b.append("\n拟合期最佳描述对照 · ").append(PolicyAstR27.describe(PolicyAstR27.parse(baseline)));
                }
                if(candidate&&row(t.get("paired")).containsKey("ablation")){
                    var spec=SymbolicInductionR24.calibrated(
                            SymbolicInductionR24.executable(node,axis,generation,cursor,"历史只读"),fit);
                    String hash=control(spec,row(match.get("arm"))).policyHash();
                    boolean found=false;
                    for(Object raw:(List<?>)row(t.get("paired")).get("ablation")){
                        var arm=row(raw);
                        if(!hash.equals(arm.get("control")))continue;
                        var pair=row(arm.get("paired"));
                        int n=count(pair,"commonActions",Integer.MAX_VALUE);
                        b.append("\n历史共同出手 · ");
                        if(n==0)b.append("暂无样本");
                        else b.append(n).append(" 次，命中次数差（关系式减对照）")
                                .append(String.format(Locale.ROOT,"%+d",Math.round(n*finite(pair.get("hitDifference")))))
                                .append(" 次");
                        found=true;break;
                    }
                    check(found);
                }
            }
        }
        if(candidate){
            b.append("\n思路 ").append(shortId(t.get("ideaFamily"))).append(" · 策略 ").append(shortId(t.get("strategyFamily")));
        }
        if(excluded>0)b.append("\n已排除上轮滞后 ").append(excluded).append(" 期");
        b.append(excluded>0?"，本轮用 ":"\n本轮用 ").append(lag).append(" 期滞后");
        if(!alive)b.append("，下轮排除该滞后");
    }

    private static String shortId(Object x){
        check(x instanceof String&&((String)x).matches("[0-9a-f]{64}"));
        return ((String)x).substring(0,8);
    }
    private static void checkResult(Map<String,Object> o,String why,boolean alive){
        Object state=o.get("state"),reference=o.get(DescriptorChallengeR24.POPULATION);
        if(!"BORN".equals(state))check(!alive&&why.equals(state));
        else if(!Boolean.TRUE.equals(o.get("retained")))check(!alive&&why.equals(o.get("decision")));
        else if(!"CLEARED".equals(reference))check(!alive&&reference!=null&&why.equals("R24_INDUCED:"+reference));
        else check(why.equals(alive?"RESEARCH_SURVIVOR":"NOT_RETAINED_IN_POPULATION"));
    }
    private static String explain(String reason){
        switch(reason){
            case "RESEARCH_SURVIVOR":return "保留研究，仍需未来验证";
            case "NO_COMPRESSION_GAIN":return "训练增益不足以抵消复杂度";
            case "CHRONOLOGICAL_REVERSAL":return "未在两个留出时段都超过均匀基准";
            case "WEAK_INTERNAL_GAIN":return "留出增益未抵消搜索次数";
            case "REDUNDANT_TERM":return "去掉部分条件后效果不降";
            case "INSUFFICIENT_CAUSAL_HISTORY":return "开奖前可用历史不足";
            case "INSUFFICIENT_BUDGET":return "本代计算预算不足";
            case "EMPTY_BEAM":case "NO_CONTRAST":return "未找到可比较的关系式";
            case "R24_INDUCED:FIT_DESCRIPTOR_VETO":return "留出时段未持续胜过描述对照";
            case "R24_INDUCED:SELECT_DESCRIPTOR_VETO":return "筛选区间配对比较未胜描述对照";
            case "NOT_BETTER_THAN_EVERY_ABLATION":return "未胜过全部去支对照";
            case "CONTROL_NOT_CLEARED":return "未胜过强对照";
            case "DEFERRED_ABLATIONS":return "预算不足，未完成去支比较";
            case "DUPLICATE":return "与已有策略重复";
            case "NOT_RETAINED_IN_POPULATION":return "未通过本代竞争";
            default:return "未进入下一轮研究";
        }
    }
}
