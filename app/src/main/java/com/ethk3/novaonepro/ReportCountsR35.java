package com.ethk3.novaonepro;

import java.io.IOException;
import org.json.JSONArray;
import org.json.JSONObject;

/** Validate the small display copy without reopening a live database. Android's
 * getInt truncates reals and 64-bit values and coerces numeric strings. */
final class ReportCountsR35 {
    private ReportCountsR35() {}

    private static void need(boolean ok,String field)throws IOException {
        if(!ok)throw new IOException("REPORT_R35_COUNTER_"+field);
    }

    private static int integer(JSONObject object,String field,int min,int max)throws IOException {
        Object v=object.opt(field);
        need(v instanceof Integer||v instanceof Long,field);
        long value=((Number)v).longValue();
        need(value>=min&&value<=max,field);
        return (int)value;
    }

    private static int n(JSONObject o,String k)throws IOException {
        return integer(o,k,0,Integer.MAX_VALUE);
    }

    private static int periods(JSONObject m)throws Exception {
        int size=integer(m,"calendar",1,120);
        String start=m.getString("first"),end=m.getString("last");
        need(TargetIssueResolver.isValid(start)&&TargetIssueResolver.isValid(end)
                &&TargetIssueResolver.sequenceOrdinalSU1(end)-TargetIssueResolver.sequenceOrdinalSU1(start)==size-1,
                "CALENDAR_RANGE");
        return size;
    }

    private static int category(JSONObject o,String k)throws IOException {
        return o.has(k)?integer(o,k,0,96):0;
    }

    static void coverage(JSONObject o,JSONObject assessment)throws Exception {
        int registered=integer(o,"registered",96,96);
        int done=integer(o,"executed",0,96),errors=integer(o,"readErrors",0,96);
        int cancelled=integer(o,"cancelled",0,96);
        need(done+errors+cancelled==registered,"COVERAGE");
        if(assessment!=null){
            JSONObject e=assessment.getJSONObject("execution");
            need(n(assessment,"registeredCheckDenominator")==registered&&category(e,"EXECUTED")==done
                    &&category(e,"READ_ERROR")==errors&&category(e,"CANCELLED")==cancelled,"EXECUTION");
        }
    }

    private static void hits(JSONObject m,int submitted,int paid)throws IOException {
        int hit=integer(m,"hit",0,paid);
        need(paid<=submitted&&n(m,"hitLower")==hit&&n(m,"hitUpper")==hit+submitted-paid,"HIT_BOUNDS");
    }

    static void primary(JSONObject m)throws Exception {
        if(!"OBSERVED".equals(m.getString("state")))return;
        int size=periods(m);
        for(String key:new String[]{"gaps","conflicts","ticketUnknown","requested","started","bound","canonical",
                "rejected","expired","settled","learned","submitted","paid"})integer(m,key,0,size);
        for(String key:new String[]{"engines","durable","settlementReturn","historyWait"})
            if(m.has(key))integer(m,key,0,size);
        for(String key:new String[]{"requests","otherOrUnscoped","invalid"})n(m,key);
        int submitted=n(m,"submitted"),paid=n(m,"paid");
        hits(m,submitted,paid);
        need(n(m,"pending")==submitted-paid,"PENDING");
        if(m.has("durable")&&n(m,"durable")>0){
            for(String key:new String[]{"engines","canonical","bound","requested"})
                need(n(m,"durable")<=n(m,key),"DURABLE_"+key);
            integer(m,"maxDurableMs",0,5000);
        }
    }

    static void research(JSONObject s)throws Exception {
        if(!"OBSERVED".equals(s.getString("state")))return;
        int size=periods(s);
        for(String k:ShadowTotalsR35.countFields())integer(s,k,0,"verifiedArms".equals(k)?8*size:size);
        int confirmed=n(s,"confirmed"),matched=n(s,"matched"),paired=n(s,"paired");
        need(n(s,"planned")+n(s,"gaps")==size&&n(s,"unrecorded")<=n(s,"gaps")
                &&confirmed<=n(s,"planned")&&n(s,"early")+n(s,"background")==confirmed
                &&n(s,"shortHistory")<=n(s,"background"),"SHADOW_PERIODS");
        need(n(s,"receipts")+n(s,"pendingReceipts")==confirmed&&matched+n(s,"unknownLabels")==n(s,"receipts")
                &&n(s,"learned")+n(s,"learnOutstanding")==matched&&n(s,"writtenNotReturned")<=n(s,"trialOutstanding")
                &&n(s,"tickets")<=confirmed&&n(s,"settled")<=matched,"SHADOW_RECEIPTS");
        hits(s,n(s,"tickets"),n(s,"settled"));
        need(n(s,"verifiedArms")==8*paired&&paired<=n(s,"learned")
                &&n(s,"comparedEarly")<=Math.min(paired,n(s,"early")),"ARMS");
        JSONArray groups=s.getJSONArray("generations");
        need(groups.length()<=size,"GENERATIONS");
        int compared=0;
        for(int i=0;i<groups.length();i++){
            JSONObject g=groups.getJSONObject(i);
            int generation=n(g,"generation"),length=integer(g,"calendar",1,size);
            n(g,"support");
            need(n(g,"lineageDepth")==1L+generation&&g.has("parent")==(generation>0),"PARENT");
            compared+=length;
            for(String key:new String[]{"parent","original","naive","frozen"})
                if(g.has(key))pair(g.getJSONObject(key),length);
        }
        need(compared==n(s,"comparedEarly"),"GENERATION_SUPPORT");
    }

    private static void pair(JSONObject p,int periods)throws IOException {
        int common=integer(p,"common",0,periods),neither=integer(p,"neither",0,periods);
        int child=integer(p,"childOnly",0,periods),control=integer(p,"controlOnly",0,periods);
        int rescued=integer(p,"rescued",0,common),lost=integer(p,"lost",0,common);
        need(common+neither+child+control==periods&&rescued+lost<=common
                &&n(p,"childActions")==common+child&&n(p,"controlActions")==common+control,"PAIR_PERIODS");
        int a=integer(p,"childHits",0,common+child)-integer(p,"childOnlyHits",0,child);
        int b=integer(p,"controlHits",0,common+control)-integer(p,"controlOnlyHits",0,control);
        need(a>=rescued&&b>=lost&&a<=common-lost&&b<=common-rescued&&a-rescued==b-lost,"PAIR_HITS");
        int net=n(p,"childHits")-n(p,"controlHits");
        need(integer(p,"netCommon",-common,common)==rescued-lost&&integer(p,"netHits",-periods,periods)==net,
                "PAIR_GAIN");
        Object value=p.opt("netExcessPerPeriod");
        need(value instanceof Number&&((Number)value).doubleValue()==(10*net-3*(child-control))/(10d*periods),
                "PAIR_RATE");
    }
}
