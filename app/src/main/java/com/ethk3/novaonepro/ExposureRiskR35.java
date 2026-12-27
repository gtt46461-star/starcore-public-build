package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import static com.ethk3.novaonepro.DeploymentR24.require;

/**
 * Consume only exact, authorized tickets, in order, including the cold segments.
 * Each symbol records one source, one of {pending, miss, hit}, and the verified
 * feedback and next-use bits. HOLD, outages and shadow wins never break a run.
 * Evidence is descriptive. No result here can confer authority.
 */
final class ExposureRiskR35 {
    static final String KEY="formalRiskR35";
    private static final String TOKENS="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuv";
    private static final String[] SOURCES={"R958","SU1","R31_R27","SU2"};
    private final StringBuilder order=new StringBuilder();
    private long previous;
    void accept(ExposureRowsR24.Period row){
        var route=RealConsentR24.route(row.candidate);
        require(route!=null&&row.ordinal>previous&&row.hit>=-1&&row.hit<=1,"R35_FORMAL_ORDER_OR_RESULT");
        int lane=Arrays.asList(SOURCES).indexOf(route.name());
        require(lane>=0,"R35_FORMAL_SOURCE");
        int bits=row.hit<0?0:(ExposureFeedbackR24.hash(row.feedback)?1:0)|(ExposureFeedbackR24.hash(row.next)?2:0);
        order.append(TOKENS.charAt(12*lane+4*(row.hit+1)+bits));
        previous=row.ordinal;
    }
    private static final class Risk {
        long actions,hits,pending,current,longest,bestRun,worstRun,best,worst,feedback,updates;
        void add(int y,int bits){
            actions++;
            bestRun=y==0?bestRun+1:0;
            worstRun=y==1?0:worstRun+1;
            best=Math.max(best,bestRun);
            worst=Math.max(worst,worstRun);
            if(y<0){require(bits==0,"R35_PENDING_CANNOT_TRAIN");pending++;return;}
            hits+=y;
            current=y==1?0:current+1;
            longest=Math.max(longest,current);
            feedback+=bits&1;
            updates+=(bits>>1)&1;
        }
        Map<String,Object> report(){
            var out=new LinkedHashMap<String,Object>();
            long settled=actions-pending;
            out.put("submitted",actions);out.put("settled",settled);out.put("pending",pending);
            out.put("hits",hits);out.put("misses",settled-hits);
            out.put("residualConsumption",feedback);out.put("modelUpdates",updates);
            out.put("settledHitRate",ExposureTotalsR24.rate(hits,settled));
            out.put("hitRateWorst",ExposureTotalsR24.rate(hits,actions));
            out.put("hitRateBest",ExposureTotalsR24.rate(hits+pending,actions));
            out.put("settledWilson95",settled==0?null:interval(hits,settled));
            out.put("currentSettledMisses",settled==0?null:current);
            out.put("longestSettledMisses",settled==0?null:longest);
            out.put("longestIfPendingMiss",actions==0?null:worst);
            out.put("longestIfPendingHit",actions==0?null:best);
            double known=hits*AppConfig.WIN_PNL_K3+(settled-hits)*AppConfig.MISS_PNL_K3;
            out.put("netPnlWorst",actions==0?null:known+pending*AppConfig.MISS_PNL_K3);
            out.put("netPnlBest",actions==0?null:known+pending*AppConfig.WIN_PNL_K3);
            var tiers=new LinkedHashMap<String,Object>();
            for(long pct:new long[]{34,35,37,40}){
                String result=actions==0?"NO_TICKETS":100*hits>=actions*pct?"AT_OR_ABOVE_EVEN_IF_ALL_MISS":
                        100*(hits+pending)<actions*pct?"BELOW_EVEN_IF_ALL_HIT":"PENDING_DEPENDENT";
                tiers.put(Long.toString(pct),result);
            }
            out.put("descriptiveTiersPercent",tiers);
            return out;
        }
    }
    private static List<Double> interval(long hits,long n){
        double[] w=StatsR27.wilson(hits,n,StatsR27.Z95);
        return Arrays.asList(w[0],w[1]);
    }
    private static Map<String,Object> replay(String symbols,String originals,long allDue,long active){
        require(active>=symbols.length()&&allDue>=active,"R35_FORMAL_DENOMINATOR");
        Risk total=new Risk();
        var lanes=new Risk[]{new Risk(),new Risk(),new Risk(),new Risk()};
        for(int i=0;i<symbols.length();i++){
            int code=TOKENS.indexOf(symbols.charAt(i));
            require(code>=0,"R35_FORMAL_SYMBOL");
            int y=code%12/4-1;
            total.add(y,code&3);lanes[code/12].add(y,code&3);
        }
        var out=total.report();
        out.put("format","R35_EXPOSURE_1");out.put("canGrant",false);
        out.put("originalsSha256",originals);out.put("orderedOutcomes",symbols);
        var detail=new LinkedHashMap<String,Object>();
        for(int i=0;i<lanes.length;i++)detail.put(SOURCES[i],lanes[i].report());
        out.put("byRoute",detail);
        out.put("allDue",allDue);out.put("activeDue",active);out.put("paused",allDue-active);
        out.put("calendarCoverage",ExposureTotalsR24.rate(total.actions,allDue));
        out.put("activeCoverage",ExposureTotalsR24.rate(total.actions,active));
        out.put("calendarFloorMet",allDue==0?null:total.actions*20>=allDue*3);
        out.put("calendarTargetMet",allDue==0?null:total.actions*10>=allDue*3);
        return out;
    }
    Map<String,Object> report(String digest,long allDue,long active){
        return replay(order.toString(),digest,allDue,active);
    }
    static boolean consistent(Map<String,Object> formal,long allDue,long active){
        if(!formal.containsKey(KEY))return true; // Preserve the original R24 reader on older files.
        var stored=(Map<?,?>)formal.get(KEY);
        String order=(String)stored.get("orderedOutcomes");
        if(order.length()!=((Number)formal.get("submitted")).longValue())return false;
        var calculated=replay(order,(String)formal.get("originalsSha256"),allDue,active);
        for(String k:new String[]{"submitted","settled","pending","hits","misses","residualConsumption","modelUpdates"})
            if(!Objects.equals(calculated.get(k),((Number)formal.get(k)).longValue()))return false;
        return Objects.equals(calculated.get("currentSettledMisses"),
                ((Number)formal.get("settled")).longValue()==0?null:((Number)formal.get("loseStreak")).longValue())
                &&JsonR27.write(calculated).equals(JsonR27.write(stored));
    }
}
