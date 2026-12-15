package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.HashingSU1;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.*;
import static com.ethk3.novaonepro.DeploymentR24.require;

/** Descriptive ledger. This type neither authorizes an action nor contributes
 * evidence to an admission test. Pending is never scored as a miss. */
final class ExposureTotalsR24 {
    long raw,recorded,unverified,quarantined,excluded,duplicates,submitted,settled,hits,frozen,shadows,shadowDone,shadowHits;
    long choices,selected,qualified,opened,consumed,updated,validated,missingFeedback;
    long recentDraws,recentReal,outside,natural;
    double pnl,maxDrawdown,peak;long streak;
    String digest=HashingSU1.text("R24_EXPOSURE_ROWS_1");
    final TreeMap<String,Long> reasons=new TreeMap<>(),followUp=new TreeMap<>(),conflicts=new TreeMap<>();
    final TreeMap<String,Long> nominations=new TreeMap<>(),actions=new TreeMap<>();
    static final int DETAILS=64;
    final ArrayDeque<Map<String,Object>> trail=new ArrayDeque<>();
    private static void inc(Map<String,Long> to,String key){
        to.put(key,to.getOrDefault(key,0L)+1);
    }
    static Double rate(long a,long n){return n>0?a/(double)n:null;}
    static boolean verified(ExposureRowsR24.Period r){
        return r.submitted&&!r.isolated()&&r.exposed()&&r.qualified&&r.frozen==1&&!r.shadow;
    }
    void add(ExposureRowsR24.Period r,boolean inScope,boolean recent){
        require(!r.submitted||verified(r),"UNVERIFIED_SUBMISSION");
        boolean counted=verified(r)&&inScope;
        if(recent&&r.draw){recentDraws++;if(counted)recentReal++;}
        if(!inScope&&!r.exposed()&&!r.isolated()){excluded+=r.foreign;return;}
        digest=HashingSU1.fields(digest,JsonR27.write(Arrays.asList(r.issue,r.trades,r.rawTickets,r.foreign,r.choices,
                r.frozen,r.observedBet,r.ownerBet,r.authorized,r.exact,r.f05,r.original,r.seal,r.shadow,r.shadowHit,
                r.draw,r.candidate,r.scope,r.reason,r.rejection,r.problem,r.ref,r.proof,r.feedback,r.next,r.natural,r.hit,
                Double.toHexString(r.pnl))));
        excluded+=r.foreign;
        raw+=r.rawTickets;
        if(r.trades>1||r.observedBet>1||r.ownerBet>1||r.authorized>1)duplicates++;
        if(r.exposed()){recorded++;if(!counted)unverified++;}
        if(r.isolated()||!inScope){
            quarantined++;inc(conflicts,r.isolated()?r.problem:"OUTSIDE_DEPLOYMENT");
        }
        if(!inScope){outside++;return;}
        if(r.draw)opened++;
        if(r.draw&&ExposureFeedbackR24.hash(r.natural))natural++;
        if(r.choices>0)choices++;
        if(r.chosen){selected++;inc(nominations,r.candidate);}
        if(r.qualified)qualified++;
        if(r.frozen>0)frozen++;
        if(r.shadow&&r.frozen==1&&!r.isolated()&&!r.exposed()){
            shadows++;
            if(r.shadowHit>=0){shadowDone++;shadowHits+=r.shadowHit;}
        }
        if(!counted){
            String why=r.problem;
            if(why.isEmpty())why=!r.rejection.isEmpty()&&!"NONE".equals(r.rejection)?r.rejection:
                    !r.reason.isEmpty()&&!RealConsentR24.ALLOW.equals(r.reason)?r.reason:
                    r.choices==0?"MISSING_SELECTION":r.frozen==0?"MISSING_FREEZE":r.shadow?"PURE_SHADOW":"NO_FORMAL_ACTION";
            inc(reasons,why);
            if(!r.exposed()&&!r.isolated())return;
        }else{
            submitted++;inc(actions,r.candidate);
            if(r.hit>=0){
                require(r.hit<=1&&Double.compare(r.pnl,r.hit==1?AppConfig.WIN_PNL_K3:AppConfig.MISS_PNL_K3)==0,
                        "PNL_DISAGREEMENT");
                settled++;hits+=r.hit;pnl+=r.pnl;
                peak=Math.max(peak,pnl);maxDrawdown=Math.max(maxDrawdown,peak-pnl);
                streak=r.hit==1?0:streak+1;
                if(ExposureFeedbackR24.hash(r.feedback))consumed++;
                else {missingFeedback++;inc(followUp,r.feedback.isEmpty()?"FEEDBACK_UNREAD":r.feedback);}
                if(ExposureFeedbackR24.hash(r.next))updated++;
                else if(r.next.startsWith("VALIDATION_VERSION:"))validated++;
                else inc(followUp,r.next.isEmpty()?"SUCCESSOR_NOT_PROVEN":r.next);
            }
        }
        Map<String,Object> detail=new LinkedHashMap<>();
        detail.put("target",r.issue);detail.put("candidate",r.candidate);detail.put("generation",r.generation);
        detail.put("proof",r.proof);detail.put("result",r.result);detail.put("feedback",r.feedback);detail.put("successor",r.next);
        detail.put("outcome",counted?r.hit<0?"PENDING":r.hit==1?"WIN":"MISS":r.problem);
        detail.put("net",counted&&r.hit>=0?r.pnl:null);
        if(trail.size()==DETAILS)trail.removeFirst();
        trail.addLast(detail);
    }

    void check(){
        require(recorded==submitted+unverified&&unverified<=quarantined&&submitted>=settled&&settled>=hits&&
                shadowDone<=shadows&&shadowHits<=shadowDone&&shadows+submitted<=frozen&&submitted<=qualified&&
                qualified<=selected&&selected<=choices&&recentReal<=recentDraws&&consumed+missingFeedback==settled&&
                updated+validated<=settled&&Double.isFinite(pnl),"EXPOSURE_ACCOUNT_CONFLICT");
    }
    Map<String,Object> account(){
        check();
        Map<String,Object> x=new LinkedHashMap<>();
        x.put("tradeRows",raw);x.put("recordedExposurePeriods",recorded);x.put("unverified",unverified);
        x.put("quarantined",quarantined);x.put("excluded",excluded);x.put("duplicates",duplicates);
        x.put("outOfScopeConflicts",outside);x.put("submitted",submitted);x.put("pending",submitted-settled);
        x.put("settled",settled);x.put("hits",hits);x.put("misses",settled-hits);
        x.put("settledHitRate",rate(hits,settled));x.put("netPnl",settled==0?null:pnl);
        x.put("maxDrawdown",maxDrawdown);x.put("loseStreak",streak);
        x.put("frozenAll",frozen);x.put("pureShadow",shadows);x.put("shadowSettled",shadowDone);
        x.put("shadowHits",shadowHits);x.put("openedPeriods",opened);x.put("originalProviderPeriods",natural);
        x.put("choicePeriods",choices);x.put("selected",selected);x.put("qualifiedNominations",qualified);
        x.put("qualifiedDenominator","R932_SELECTED_WITH_EXPLICIT_PRE_DRAW_SCOPE");
        x.put("coverageOnNominations",quarantined>0?null:rate(submitted,qualified));
        x.put("recentDraws",recentDraws);x.put("recentReal",recentReal);
        x.put("recentFrequency",quarantined>0?null:rate(recentReal,recentDraws));
        x.put("residualConsumption",consumed);x.put("modelUpdates",updated);x.put("validationVersions",validated);
        x.put("missingFeedback",missingFeedback);x.put("feedbackBlockers",new TreeMap<>(followUp));
        x.put("conflicts",new TreeMap<>(conflicts));x.put("reasons",new TreeMap<>(reasons));
        x.put("recentDetails",new ArrayList<>(trail));x.put("originalsSha256",digest);
        return x;
    }
}
