package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
import org.json.*;
import static com.ethk3.novaonepro.ShadowReportR35.need;

/** Count every opportunity, including skipped and incomplete periods. A
 * generation comparison uses equal calendar support. Descendant drift and
 * missing follow-up remain visible separately. This has no promotion path. */
final class ShadowTotalsR35 {
    private ShadowTotalsR35(){}
    private static final String[] COUNTS={"planned","gaps","unrecorded","rowErrors","confirmed","early","background",
            "shortHistory","pendingReceipts","receipts","matched","learned","learnOutstanding","trialOutstanding",
            "writtenNotReturned","paired","verifiedArms","unknownLabels","riskObserved","alarms","pulses",
            "eligibleInline","appliedInline","tickets","settled","hit","comparedEarly","modelUsed"};
    static String[] countFields(){return COUNTS.clone();}
    private static void inc(JSONObject o,String k)throws JSONException{o.put(k,o.optInt(k)+1);}
    private static void max(JSONObject o,String k,long n)throws JSONException{o.put(k,Math.max(n,o.optLong(k)));}
    static JSONObject recount(JSONObject body)throws Exception{
        String state=body.getString("state");
        JSONObject out=new JSONObject().put("state",state);
        if(!"OBSERVED".equals(state)){
            if("EMPTY_LEDGER".equals(state))out.put("calendar",0);
            return out;
        }
        JSONArray rows=body.getJSONArray("rows");
        need(rows.length()>=1&&rows.length()<=120,"LENGTH");
        out.put("calendar",rows.length()).put("quarantined",body.getBoolean("quarantined"));
        for(String k:COUNTS)out.put(k,0);
        String previous="";
        var generation=new LinkedHashMap<String,JSONObject>();
        var published=new HashMap<String,String>();
        for(int i=0;i<rows.length();i++){
            var r=rows.getJSONObject(i);
            String id=r.getString("issue");
            need(StageClock.due(id)==r.getLong("due")&&(i==0||TargetIssueResolver.exact(previous,id).valid),"ORDER");
            if(i==0)out.put("first",id);
            previous=id;
            if(!out.has("firstNotice")&&r.has("firstNotice"))
                out.put("firstNotice",r.getString("firstNotice")).put("noticeIssue",id);
            String kind=r.getString("state");
            if(!"PLANNED".equals(kind)){
                need("GAP".equals(kind)||"UNRECORDED".equals(kind),"CALENDAR_TYPE");
                inc(out,"gaps");
                if("UNRECORDED".equals(kind))inc(out,"unrecorded");
                continue;
            }
            inc(out,"planned");
            if(r.has("queue")&&r.getInt("queue")!=2){
                inc(out,"trialOutstanding");
                if(r.getInt("queue")==1)inc(out,"writtenNotReturned");
            }
            if(r.has("error")){
                inc(out,"rowErrors");
                if(!out.has("firstError"))out.put("firstError",id).put("errorType",r.getString("error"));
            }
            if(!r.optBoolean("confirmed"))continue;
            inc(out,"confirmed");
            int depth=r.getInt("depth");
            boolean early=r.getBoolean("early");
            need(early==(depth>=24&&"EARLY".equals(r.getString("lane"))),"EARLY");
            inc(out,early?"early":"background");
            if(depth<24)inc(out,"shortHistory");
            max(out,"maxElapsedMs",r.getLong("elapsedMs"));
            out.put("lastInput",id).put("inputWatermark",r.getLong("inputWatermark"))
                    .put("feedbackWatermark",r.getLong("feedbackWatermark")).put("lastDepth",depth);
            if(published.containsKey(r.getString("model"))){
                inc(out,"modelUsed");
                out.put("usedFrom",published.get(r.getString("model"))).put("usedIn",id);
            }
            if(r.has("risk")){
                inc(out,"riskObserved");
                out.put("risk",r.getDouble("risk")).put("riskIssue",id);
                if(r.getBoolean("alarm"))inc(out,"alarms");
                if(r.getBoolean("pulse"))inc(out,"pulses");
            }
            if("ELIGIBLE".equals(r.optString("projectionEligibility")))inc(out,"eligibleInline");
            if("TEMPORARY_ONLY".equals(r.optString("inlineState")))inc(out,"appliedInline");
            boolean ticket=!"PASS".equals(r.getString("ticket"));
            if(ticket)inc(out,"tickets");
            if(!r.optBoolean("receipt")){inc(out,"pendingReceipts");continue;}
            inc(out,"receipts");
            if(!r.optBoolean("linked")){inc(out,"unknownLabels");continue;}
            inc(out,"matched");
            if(ticket){
                need(r.getInt("hit")==0||r.getInt("hit")==1,"HIT");
                inc(out,"settled");if(r.getInt("hit")==1)inc(out,"hit");
            }
            if(!r.optBoolean("learned")){inc(out,"learnOutstanding");continue;}
            inc(out,"learned");
            max(out,"maxLearnMs",r.getLong("learnMs"));
            need(published.put(r.getString("publishedModel"),id)==null,"DUPLICATE_MODEL");
            if(r.has("error")||!"RECHECKED".equals(r.optString("study")))continue;
            verifiedArms(r);
            inc(out,"paired");out.put("verifiedArms",out.getInt("verifiedArms")+8);
            if(early){
                inc(out,"comparedEarly");
                compare(generation,r);
            }
        }
        out.put("last",previous).put("hitLower",out.getInt("hit"))
                .put("hitUpper",out.getInt("hit")+out.getInt("tickets")-out.getInt("settled"));
        out.put("generations",new JSONArray(generation.values()));
        return out;
    }
    private static void verifiedArms(JSONObject r)throws Exception{
        var arms=r.getJSONArray("arms");
        var names=EnumSet.noneOf(FrozenRouteLedger.Arm.class);
        need(arms.length()==8&&r.getInt("queue")==2,"ARM_SUPPORT");
        for(int i=0;i<8;i++){
            var p=arms.getJSONObject(i);
            var arm=FrozenRouteLedger.Arm.valueOf(p.getString("arm"));
            int pick=p.getInt("selected"),hit=p.getInt("hit");
            need(names.add(arm)&&!p.getString("prior").equals(p.getString("version"))
                    &&((pick==-1&&hit==-1)||(pick>=0&&pick<1200&&(hit==0||hit==1))),"ARM_SET");
            if(arm==FrozenRouteLedger.Arm.evolve)
                need(hit==r.getInt("childHit")&&p.getString("decision").equals(r.getString("evolveDecision")),"CHILD");
            if(arm==FrozenRouteLedger.Arm.frozen)need(hit==r.getInt("frozenHit"),"FROZEN");
        }
    }
    private static void compare(Map<String,JSONObject> groups,JSONObject r)throws Exception{
        String tree=r.getString("tree");
        int generation=r.getInt("generation");
        JSONObject g=groups.get(tree);
        if(g==null){
            g=new JSONObject().put("generation",generation).put("tree",tree).put("first",r.getString("issue"))
                    .put("lineageDepth",r.getInt("lineageDepth")).put("support",r.getInt("support"))
                    .put("selection",r.getString("selection")).put("sealedAt",r.getLong("sealedAt"));
            groups.put(tree,g);
        }
        need(g.getInt("generation")==generation&&r.has("parentHit")==(generation>0)
                &&g.getInt("lineageDepth")==generation+1&&r.getInt("support")==g.getInt("support")
                &&g.getString("selection").equals(r.getString("selection"))
                &&g.getLong("sealedAt")==r.getLong("sealedAt")&&r.getLong("sealedAt")<r.getLong("firstVisible"),"GENERATION");
        g.put("last",r.getString("issue"));inc(g,"calendar");
        int a=r.getInt("childHit");
        for(String name:new String[]{"parent","original","naive","frozen"}){
            if(!r.has(name+"Hit"))continue;
            var pair=g.optJSONObject(name);
            if(pair==null){
                pair=new JSONObject();
                for(String k:new String[]{"common","rescued","lost","childOnly","childOnlyHits","controlOnly",
                        "controlOnlyHits","neither","childActions","childHits","controlActions","controlHits"})pair.put(k,0);
                g.put(name,pair);
            }
            int b=r.getInt(name+"Hit");
            need(b>=-1&&b<=1,"CONTROL");
            if(a>=0){inc(pair,"childActions");if(a==1)inc(pair,"childHits");}
            if(b>=0){inc(pair,"controlActions");if(b==1)inc(pair,"controlHits");}
            if(a>=0&&b>=0){
                inc(pair,"common");
                if(a>b)inc(pair,"rescued");
                if(b>a)inc(pair,"lost");
            }else if(a>=0){
                inc(pair,"childOnly");if(a==1)inc(pair,"childOnlyHits");
            }else if(b>=0){
                inc(pair,"controlOnly");if(b==1)inc(pair,"controlOnlyHits");
            }else inc(pair,"neither");
            int h=pair.getInt("childHits")-pair.getInt("controlHits");
            int actions=pair.getInt("childActions")-pair.getInt("controlActions");
            pair.put("netCommon",pair.getInt("rescued")-pair.getInt("lost")).put("netHits",h)
                    .put("netExcessPerPeriod",(10*h-3*actions)/(10d*g.getInt("calendar")));
        }
    }
}
