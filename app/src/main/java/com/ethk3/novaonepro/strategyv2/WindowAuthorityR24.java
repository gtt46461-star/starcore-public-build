package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import java.util.*;

/** Check the original SELECT measurement before a window may influence a proposal.
 * No chart payload, formatted interval, or row from an earlier revision is an input. */
final class WindowAuthorityR24 {
    private WindowAuthorityR24(){}
    private static void require(boolean ok,String code){
        if(!ok) throw new IllegalArgumentException("WINDOW_"+code);
    }
    private static long whole(Object value){
        if(!(value instanceof Number))return -1;
        Number n=(Number)value;
        if(n instanceof Long || n instanceof Integer)return n.longValue();
        double d=n.doubleValue();
        return Double.isFinite(d)&&d==Math.rint(d)&&Math.abs(d)<=9007199254740991L?(long)d:-1;
    }
    private static boolean equal(Object raw,double expected){
        return raw instanceof Number && Double.isFinite(expected)
                && Math.abs(((Number)raw).doubleValue()-expected)<=1e-12;
    }

    static void check(EvalContextR27 ctx,String view,String run,Map<String,Object> source,
                      Map<?,?> frame,String input,long revision,long recorded,long from,long through,
                      String policy,String kind,long preparedAt) {
        boolean state="R01".equals(view);
        require((state||"R02".equals(view))&&view.equals(frame.get("viewId"))&&view.equals(source.get("viewId"))
                && (state?"STRUCTURE_STATE":"STRUCTURE_FORECAST_ERROR").equals(kind),"VIEW");
        require(ctx.labels==ctx.data.draws && ctx.split.selectTo>ctx.split.selectFrom
                && from==ctx.data.ordinals[ctx.split.selectFrom] && through==ctx.data.ordinals[ctx.split.selectTo-1]
                && whole(frame.get("fromOrdinal"))==from && whole(frame.get("throughOrdinal"))==through
                && whole(frame.get("formalRowsUsed"))==0 && whole(frame.get("positionsPerCalendarIssue"))==10
                && StructureStudyR30R1.VERSION.equals(frame.get("schema")),"PREFIX");
        long target=Math.addExact(through,1);
        String next=WindowExposureR24.target(ctx.data,ctx.split.selectTo);
        require(Objects.equals(next,frame.get("hypothesisTargetIssue")) &&
                ctx.data.issues[ctx.split.selectTo-1].equals(frame.get("baseIssue"))&&
                Boolean.FALSE.equals(frame.get("actualPreDrawFreeze")),"TARGET_ISSUE");
        require(whole(frame.get("futureHypothesisTargetOrdinal"))==target && recorded>=0
                && recorded<=preparedAt && through<target,"VISIBILITY");
        require(StatsR27.sha256("RESEARCH_OBSERVATORY_SOURCE_ONLY").equals(policy)
                && ctx.data.datasetHash.equals(frame.get("datasetHash")) && "SELECT".equals(frame.get("role"))
                && input.equals(source.get("inputHash")) && input.equals(StatsR27.sha256(JsonR27.write(frame))),"INPUT");
        String commit=BuildConfig.SOURCE_COMMIT_R26;
        ResearchContractR30R1 contract=new ResearchContractR30R1(ctx.data.datasetHash,policy,
                FrozenConfirmationR30.currentSemantics(),commit,input,ResearchContractR30R1.Role.SELECT,
                from,through,recorded,revision);
        contract.requireAdvice(target,preparedAt);
        require(JsonR27.write(PairedReplayRunnerR30R1.contractJson(contract)).equals(JsonR27.write(source.get("sourceContract")))
                && StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|"+view+'|'+revision+'|'+input+'|'+commit).equals(run),
                "CONTRACT");
        Object raw=frame.get("cells");
        int expected=StructureStudyR30R1.WINDOWS.length*StructureStudyR30R1.TARGETS.length*(state?10:1);
        require(raw instanceof List && ((List<?>)raw).size()==expected && whole(frame.get("cellCount"))==expected,"CELLS");
        Set<String> unique=new HashSet<>();
        String hash=state?null:new ResearchGainR30R1(from,through,64,4,200,ResearchGainR30R1.Loss.BINARY_BRIER)
                .estimate().analysisContractHash;
        require(frame.get(WindowExposureR24.KEY) instanceof Map,"OPPORTUNITIES");
        Map<?,?> index=(Map<?,?>)frame.get(WindowExposureR24.KEY);
        Map<Integer,WindowExposureR24> exposures=new LinkedHashMap<>();
        Map<Integer,double[][]> forecast=new LinkedHashMap<>();
        for(int size:StructureStudyR30R1.WINDOWS){
            WindowExposureR24 item=new WindowExposureR24(ctx.data,ctx.split.selectFrom,ctx.split.selectTo,size);
            require(JsonR27.write(item.object).equals(JsonR27.write(index.get(Integer.toString(size)))),"CALENDAR");
            exposures.put(size,item);
            if(state)forecast.put(size,StructureStudyR30R1.next(ctx.data,ctx.split.selectTo,size));
        }
        for(Object item:(List<?>)raw){
            require(item instanceof Map,"CELL");
            Map<?,?> cell=(Map<?,?>)item;
            int w=ResearchContextR30R1.wholeR23(cell.get("window"));
            long p=state?whole(cell.get("position")):0;
            require(Arrays.binarySearch(StructureStudyR30R1.WINDOWS,w)>=0
                    && (state?p>=1&&p<=10:!cell.containsKey("position"))
                    && Arrays.asList(StructureStudyR30R1.TARGETS).contains(cell.get("target"))
                    && unique.add(p+"|"+w+"|"+cell.get("target")),"CELL_KEY");
            WindowExposureR24 exposure=exposures.get(w);
            require(exposure.digest.equals(cell.get("opportunitiesHash")),"OPPORTUNITY_HASH");
            if(!state){
                require(whole(cell.get("calendarIssues"))==exposure.count,"OBSERVATIONS");
                blockProof(cell,hash,from,through);
                int k=0;
                for(Object block:(List<?>)cell.get("blocks"))
                    require(whole(((Map<?,?>)block).get("presentIssues"))==exposure.support[k++],"BLOCK_KEYS");
            }else{
                int endpoint=Arrays.asList(StructureStudyR30R1.TARGETS).indexOf(cell.get("target"));
                require(whole(cell.get("eligibleSelectIssueCount"))==exposure.count&&
                        whole(cell.get("supportCalendarIssues"))==exposure.count&&whole(cell.get("lookbackRows"))==w&&
                        whole(cell.get("forecastBaseOrdinal"))==through&&whole(cell.get("forecastTargetOrdinal"))==target&&
                        WindowExposureR24.TEST.equals(cell.get("test"))&&equal(cell.get("baselineProbability"),
                            StructureStudyR30R1.baseline(endpoint)),"OPPORTUNITY_SUPPORT");
                double[][] nextValues=forecast.get(w);
                require(nextValues==null?cell.get("value")==null&&"BLOCKED_SOURCE".equals(cell.get("status")):
                       equal(cell.get("value"),nextValues[(int)p-1][endpoint])&&
                       "RESEARCH_HYPOTHESIS".equals(cell.get("status")),"FORECAST");
            }
        }
    }
    static void blockProof(Map<?,?> cell,String hash,long from,long through){
        require(hash.equals(cell.get("analysisContractHash")) && "BINARY_BRIER".equals(cell.get("lossTarget"))
                && cell.get("blocks") instanceof List,"BLOCK_CONTRACT");
        List<?> blocks=(List<?>)cell.get("blocks");
        long span=through-from+1;
        require(span>0 && blocks.size()==(span-1)/64+1,"BLOCK_COUNT");
        long observed=0;
        List<Double> means=new ArrayList<>();
        for(int i=0;i<blocks.size();i++){
            require(blocks.get(i) instanceof Map,"BLOCK");
            Map<?,?> block=(Map<?,?>)blocks.get(i);
            long start=from+64L*i, count=Math.min(64,through-start+1);
            long present=whole(block.get("presentIssues"));
            boolean included=count==64 && present==64;
            require(whole(block.get("fromOrdinal"))==start && whole(block.get("throughOrdinal"))==start+count-1
                    && whole(block.get("expectedIssues"))==count && present>=0 && present<=count
                    && Boolean.valueOf(included).equals(block.get("included")),"BLOCK_RANGE");
            observed+=present;
            Object gain=block.get("meanGain");
            require(present==0?gain==null:gain instanceof Number && Math.abs(((Number)gain).doubleValue())<=1,"BLOCK_GAIN");
            if(included)means.add(((Number)gain).doubleValue());
        }
        require(whole(cell.get("calendarIssues"))==observed && whole(cell.get("missingIssues"))==span-observed
                && whole(cell.get("positionSamples"))==observed*10 && whole(cell.get("completeBlocks"))==means.size()
                && whole(cell.get("excludedTailIssues"))==span%64,"SUPPORT");
        if(means.size()<4){
            require("INSUFFICIENT".equals(cell.get("status"))&&cell.get("lower95")==null&&cell.get("upper95")==null,"INSUFFICIENT");
            return;
        }
        double mean=0,sum=0;
        for(double v:means)mean+=v;
        mean/=means.size();
        for(double v:means)sum+=(v-mean)*(v-mean);
        double half=ResearchGainR30R1.critical95(means.size()-1)*Math.sqrt(sum/(means.size()-1)/means.size());
        require("DESCRIPTIVE_RESEARCH_ONLY".equals(cell.get("status"))
                && equal(cell.get("meanPairedGain"),mean) && equal(cell.get("lower95"),mean-half)
                && equal(cell.get("upper95"),mean+half),"INTERVAL");
    }
}
