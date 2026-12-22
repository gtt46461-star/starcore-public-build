package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** The interval containing an observation is not its sample size. The
 * measure column counts distinct matched calendar issues only. A budget,
 * event collection or read-only original has its own clock and units. */
public final class ResearchDenominatorR24 {
    static final String COUNT="evaluatedTargetsR24",UNIT="observedUnitR24",MATCHED="matchedTargetsR24";
    private static final String UNION="pairedOrdinalsR24";
    private ResearchDenominatorR24(){}
    private static int count(Object n){return n instanceof Number?((Number)n).intValue():0;}
    private static Map<?,?> map(Object o){return o instanceof Map?(Map<?,?>)o:Collections.emptyMap();}
    private static Object field(Map<?,?> f,String k,String field){return map(f.get(k)).get(field);}
    static void paired(Map<String,Object> f,SortedSet<Long> keys){
        f.put(UNION,StatsR27.sha256(JsonR27.write(new ArrayList<>(keys))));
        f.put("completePairUnionR24",keys.size());
    }
    static int bind(Map<String,Object> f,EvalContextR27 c){
        String id=String.valueOf(f.get("viewId"));boolean select="SELECT".equals(f.get("role"));
        List<?> points=f.get("points") instanceof List?(List<?>)f.get("points"):Collections.emptyList();
        int total=select?c.split.selectSize():0;
        Integer observed=null,eligible=null,matched=null;
        String unit="原始事件，分项计数";
        Object ownStart=null,ownEnd=null;
        if(select){
            observed=total;
            switch(id){
                case "R01":case "R02":
                    // Every longer window is a subset of the shortest
                    // uninterrupted causal lookback on the same target.
                    unit="任一合格窗口的不同目标期，各窗单列";
                    eligible=matched=count(map(field(f,WindowExposureR24.KEY,"8")).get("eligibleSelectIssueCount"));
                    break;
                case "R03":
                    unit="近期各滞后边的不同目标期，各边单列";
                    ownStart=f.get("lagWindowFromR24");ownEnd=f.get("lagWindowToR24");
                    observed=Math.min(256,total);eligible=matched=count(field(f,"supportByLagR24","1"));break;
                case "R04":
                    unit="同位选择器具备完整来源的不同目标期";
                    eligible=matched=points.isEmpty()?0:count(map(points.get(0)).get("n"));break;
                case "R05":
                    unit="原父代本位出手机会，结构比较另列完整块";
                    eligible=matched=count(f.get("originalActsR24"));break;
                case "R07":case "R12":
                    unit="R07".equals(id)?"四臂配对完整块期数":"双亲均有预测的配对期数";
                    eligible=matched=points.isEmpty()?0:count(map(points.get(0)).get("n"));break;
                case "R09":case "R10":case "R17":
                    unit="同目标完整配对块的去重期数";
                    eligible=matched=count(f.get("completePairUnionR24"));break;
                case "R13":
                    unit="校准实出手期，缺失及弃权不入箱";
                    observed=count(f.get("calendarRows"));eligible=matched=count(f.get("eligiblePredeclaredActs"));break;
                case "R15":
                    unit="两个连续256期窗口";observed=Math.min(512,total);
                    matched=eligible=Boolean.TRUE.equals(field(f,DriftWindowR24.KEY,"eligible"))?512:0;
                    ownStart=c.data.ordinals[c.split.selectTo-observed];ownEnd=c.data.ordinals[c.split.selectTo-1];break;
                case "R16":observed=null;unit="任务执行与实测CPU纳秒";break;
                default:observed=null;
            }
            if(observed!=null&&ownStart==null){ownStart=f.get("fromOrdinal");ownEnd=f.get("throughOrdinal");}
        }else if("R08".equals(id)){
            unit="TRAIN 固定探针，未读选择标签";
            ownStart=f.get("fromOrdinal");ownEnd=f.get("throughOrdinal");
            observed=Math.min(c.split.trainTo,BirthGateR27.PROBE);
            eligible=matched=points.isEmpty()?0:observed;
        }
        int actual=matched==null?0:matched;
        if(observed!=null&&(actual<0||actual>observed||observed>(select?total:c.split.trainTo)))
            throw new IllegalArgumentException("R24_MEASURE_SCOPE");
        f.put("contextFromR24",f.get("fromOrdinal"));f.put("contextThroughR24",f.get("throughOrdinal"));
        f.put("observationFromR24",ownStart);f.put("observationThroughR24",ownEnd);
        f.put(UNIT,unit);f.put("observedDistinctTargetsR24",observed);
        f.put("eligibleTargetsR24",eligible);f.put(MATCHED,matched);f.put(COUNT,actual);return actual;
    }
    static long required(Map<?,?> frame) {
        Object n=frame.get(COUNT),m=frame.get(MATCHED);
        if(!(n instanceof Number)||((Number)n).longValue()<0||
                !(frame.get(UNIT) instanceof String)||((Number)n).longValue()!=(m==null?0:count(m)))
            throw new IllegalArgumentException("RESEARCH_MEASUREMENT_OWNER");
        return ((Number)n).longValue();
    }
    public static String display(Map<String,Object> f,long fallback){
        if(!f.containsKey(UNIT))return Boolean.TRUE.equals(f.get("formalReadOnly"))?"按原件目标及时间核对":"上下文截至 "+fallback;
        String result=String.valueOf(f.get(UNIT));
        if(f.get(MATCHED)!=null)result+=" · 匹配 "+f.get(MATCHED)+" / 观察 "+f.get("observedDistinctTargetsR24");
        if(f.get("observationFromR24")!=null)result+=" · "+f.get("observationFromR24")+"–"+f.get("observationThroughR24");
        String view=String.valueOf(f.get("viewId"));
        Object scope=f.get(ActionScopeR24.KEY);
        boolean adaptive=scope instanceof List && ((List<?>)scope).size()==3&&((List<?>)scope).get(2) instanceof Number
                && ((Number)((List<?>)scope).get(2)).doubleValue()==0.;
        if("R13".equals(view)){
            if("CALIBRATION_SUPPORT_CONFLICT".equals(f.get("reason")))return result+"\n校准记录不一致，暂不采用";
            Object n=f.get("supportedActCount");
            if(n instanceof Number&&((Number)n).longValue()>=0){
                long known=((Number)n).longValue();
                result+="\n有效校准样本 "+known+(known<200?" / 200 · 尚缺 "+(200-known)+" 条":" · 已满足样本量");
            }
            if(adaptive||BoardMatrixR24.ABI.equals(map(f.get(ActLedgerR24.KEY)).get("version"))){
                Map<?,?> ledger=map(f.get(ActLedgerR24.KEY));
                Object tape=ledger.get(BoardMatrixR24.TAPE);
                if(tape instanceof String&&((String)tape).length()<=ActLedgerR24.MAX){
                    int sites=0,changes=0,last=0;
                    for(int i=0;i<((String)tape).length();i++){
                        int k=Character.digit(((String)tape).charAt(i),16);
                        if(k<0||k>10)return result+"\n选位记录异常";
                        if(k==0){last=0;continue;}
                        sites|=1<<(k-1);
                        if(last!=0&&k!=last)changes++;
                        last=k;
                    }
                    result+="\n十位联选 · 含弃权期共选过 "+Integer.bitCount(sites)+" 个位置 · 相邻换位 "+changes+" 次";
                }
            }
        }else if(adaptive&&"R12".equals(view))result+="\n十位联选 · 逐期比较两个父公式各自预选的位置";
        else if(adaptive&&"R08".equals(view))result+="\n十位联选 · 同时核对目标期、位置和三个号码";
        return result;
    }
}
