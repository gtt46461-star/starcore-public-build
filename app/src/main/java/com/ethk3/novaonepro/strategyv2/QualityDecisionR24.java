package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;
import static com.ethk3.novaonepro.strategyv2.CertificateGateR27.*;

/**
 * Additional per-experiment evidence for issuing and consuming a V1 verdict.
 * Deployment, portfolio counts and simulation power are separate outcomes.
 * They are never a reason to act more often or grant the first certificate.
 */
final class QualityDecisionR24 {
    static final String KEY="qualityDecision",VERSION="R24_VERIFIED_FUTURE_V2";
    static final String PASS="PASS",FAIL="FAIL",UNKNOWN="INSUFFICIENT";
    final List<String> veto=new ArrayList<>();
    final Map<String,Object> checks=new LinkedHashMap<>(),document=new LinkedHashMap<>();
    void put(String id,String source,String state,String reason,Map<String,Object> values){
        var m=new LinkedHashMap<String,Object>();
        m.put("source",source);m.put("state",state);m.put("reason",reason);m.put("values",values);
        checks.put(id,m);
        if(!PASS.equals(state))veto.add(id+"_"+reason);
    }
    static String point(long acts,long hits){
        if(acts<0||hits<0||hits>acts)return "INVALID";
        return acts<MIN_ACTS?UNKNOWN:hits/(double)acts<MIN_HR?FAIL:PASS;
    }
    static String stability(double worst,int losing,long longest){
        if(!Double.isFinite(worst)||worst<0||worst>1||losing<0||longest<losing)return UNKNOWN;
        return worst>=MIN_WORST_BLOCK&&longest<=MAX_LOSS_STREAK?PASS:FAIL;
    }
    static String sequential(QualityFoldR24 q,SequentialQualificationR27.State v){
        if(!q.exact(v)||!Double.isFinite(v.logUp)||!Double.isFinite(v.logDown))return "INVALID";
        if(q.firstCrossing<0)return UNKNOWN;
        return SequentialQualificationR27.QUALIFIED.equals(q.crossing)?PASS:FAIL;
    }
    static String calibration(Map<String,Object> cal,QualityFoldR24 q){
        String gap=QualificationCalibrationR24.validate(cal,q);
        if(gap!=null)return gap;
        // A calibrated constant does not establish discrimination. Preserve
        // its original ECE result separately even when improvement fails.
        if(q.max<=q.min)return "CONSTANT_FORECAST";
        if(!(q.forecast<q.reference))return "NO_BRIER_GAIN_VS_030";
        return null;
    }
    static Map<String,Object> pointEvidence(long acts,long hits){
        Map<String,Object> x=new LinkedHashMap<>();
        x.put("acts",acts);x.put("hits",hits);
        boolean defined=acts>0&&hits>=0&&hits<=acts;
        x.put("hitRate",defined?hits/(double)acts:null);
        x.put("wilson95Descriptive",defined?GateV2R29.wilson(hits,acts):null);
        x.put("minimum",MIN_ACTS);x.put("point",MIN_HR);x.put("preferred",.37);
        x.put("priority37",defined&&acts>=MIN_ACTS&&hits/(double)acts>=.37);
        return x;
    }
    void measure(PairedFoldR24 f,Map<String,Object> cal){
        var s=f.paid;var q=f.quality;
        String rate=point(s.acts,s.hits);
        put("Q01","PAID_FUTURE_ACT_ONLY",rate,rate.equals(PASS)?"POINT_MET":rate.equals(UNKNOWN)?"BELOW_250":"BELOW_034",
                pointEvidence(s.acts,s.hits));
        var seq=new LinkedHashMap<String,Object>();
        seq.put("permanentIndex",s.globalIndex);seq.put("alpha",s.alpha);
        seq.put("threshold",s.threshold());seq.put("upper",s.logUp);seq.put("lower",s.logDown);
        seq.put("firstCrossing",q.firstCrossing<0?null:q.firstCrossing);
        seq.put("crossingState",q.crossing);
        seq.put("upperAtCrossing",q.firstCrossing<0?null:q.crossUp);
        seq.put("lowerAtCrossing",q.firstCrossing<0?null:q.crossDown);
        seq.put("sameObservations",s.n);seq.put("root",f.root);
        seq.put("stoppingRule","FIRST_CROSSING_ORIGINAL_ANYTIME_E_PROCESS");
        String crossing=sequential(q,s);
        put("Q03","REPLAYED_PERMANENT_ALPHA",crossing,crossing.equals(PASS)?"FIRST_UP":"NO_VERIFIED_FIRST_UP",seq);
        int recent=f.longest();double worst=f.worstBlock();
        var risk=new LinkedHashMap<String,Object>();
        risk.put("v1Worst720",PairedFoldR24.finite(worst));risk.put("v1Longest",recent);
        risk.put("allActsLongest",q.longest);risk.put("utilityDrawdown",f.drawdown);
        risk.put("eligibleElapsed",f.eligible);risk.put("sparseElapsed",f.sparse);
        risk.put("currentPeriods",f.blockPeriods);risk.put("drift",q.drift());
        var bands=q.envelope.review(s.acts,s.hits);
        risk.put("winEnvelope",bands.facts);
        String stable=stability(worst,recent,q.longest);
        String why=stable.equals(PASS)?"STABLE":"BLOCK_OR_LOSS_STREAK";
        if(!bands.passed()){
            if(stable.equals(PASS))why=bands.reason;
            if(!stable.equals(FAIL))stable=s.acts<MIN_ACTS?UNKNOWN:FAIL;
        }
        String periods=f.audit==null?RegistrationAuditR35.GAP:f.audit.state();
        risk.put("fixedPeriodsR35",periods);
        if(!RegistrationAuditR35.STABLE.equals(periods)&&PASS.equals(stable)){
            why=periods;
            stable=RegistrationAuditR35.SHORT.equals(periods)||RegistrationAuditR35.GAP.equals(periods)?UNKNOWN:FAIL;
        }
        put("Q04","FIXED_720_CALENDAR_AND_ALL_ACTS",stable,why,risk);
        if(!RegistrationAuditR35.STABLE.equals(periods)&&!periods.equals(why))
            veto.add("Q04_"+periods); // preserve a simultaneous old risk failure first
        String problem=calibration(cal,q);
        var calibration=new LinkedHashMap<String,Object>();
        var frozen=q.calibration();
        calibration.put("frozenN",frozen.n);calibration.put("frozenSupport",PairedFoldR24.finite(frozen.supportedMass));
        calibration.put("frozenEce",PairedFoldR24.finite(frozen.ece));
        calibration.put("frozenBrier",q.acts>0?q.forecast/q.acts:null);
        calibration.put("baselineBrier",q.acts>0?q.reference/q.acts:null);
        calibration.put("bss",q.reference>0?1-q.forecast/q.reference:null);
        calibration.put("minimumMass",q.acts>0?q.min:null);calibration.put("maximumMass",q.acts>0?q.max:null);
        Object measured=cal.get(QualificationCalibrationR24.KEY);
        if(measured instanceof Map) {
            var verified=(Map<?,?>)measured;
            for(String key:new String[]{"eceEqualWidth","eceEqualMass","brier","baselineBrier","supportCoverage"})
                calibration.put(key,verified.get(key));
        }
        calibration.put("rolling",cal.get("outputSha256"));calibration.put("validationN",cal.get("validationRows"));
        boolean unproved="VERSION".equals(problem)||"ACT_COUNT".equals(problem)||"PROVENANCE".equals(problem);
        put("Q05","FROZEN_ACT_AND_CAUSAL_VALIDATION",problem==null?PASS:unproved?UNKNOWN:FAIL,
                problem==null?"SUPPORTED":problem,calibration);
    }
    static QualityDecisionR24 review(String id,PairedSupportR27.Review support,Map<String,Object> cal,
                                      LineageDecisionR24.Result lineage){
        var out=new QualityDecisionR24();
        var doc=out.document;
        doc.put("version",VERSION);doc.put("experiment",id);
        doc.put("policy",CertificateGateR27.GATE_VERSION);
        doc.put("scope","NECESSARY_PER_EXPERIMENT_CONDITIONS_ONLY");
        doc.put("Q02","SEPARATE_UNIQUE_FORMAL_CALENDAR");
        doc.put("Q07","SEPARATE_VERIFIED_PORTFOLIO");
        doc.put("Q08","SEPARATE_SYNTHETIC_TRIALS_WITHOUT_AUTHORITY");
        if(support.reason!=null||support.fold==null||!id.equals(support.scope.id)){
            for(String gate:new String[]{"Q01","Q03","Q04","Q05"})
                out.put(gate,"ORIGINAL_CALENDAR",UNKNOWN,"WAIT_ORIGINALS",null);
        }else{
            doc.put("pairedPrefix",support.record.get("tipProof"));
            doc.put("through",support.fold.through());
            out.measure(support.fold,cal);
        }
        out.put("Q06","ALL_REQUIRED_COMPARISONS",lineage.reason==null?PASS:
                "COMPARISONS_NO_UPGRADE".equals(lineage.reason)?FAIL:UNKNOWN,
                lineage.reason==null?"PAIRED_ADVANTAGE":lineage.reason,lineage.binding);
        if(support.reason==null&&support.fold!=null&&id.equals(support.scope.id)&&support.fold.audit!=null){
            var f=support.fold;
            boolean ready=out.veto.isEmpty()&&f.random.lcb(StatsR27.Z95_ONE_SIDED)>0
                    &&f.shuffled.lcb(StatsR27.Z95_ONE_SIDED)>0;
            doc.put(RegistrationAuditR35.KEY,f.audit.report(ready));
        }
        doc.put("checks",out.checks);doc.put("veto",out.veto);
        doc.put("passed",out.veto.isEmpty());
        doc.put("decisionHash",hash(doc));
        return out;
    }
    static boolean matches(Object supplied,QualityDecisionR24 actual){
        return supplied instanceof Map&&actual.veto.isEmpty()&&JsonR27.write(supplied).equals(JsonR27.write(actual.document));
    }
    static boolean current(SQLiteDatabase db,String id,Map<String,Object> gates,Map<String,Object> cal,long first,
                           long last,CertificateGateR27.Evidence evidence,long at){
        if(!gates.containsKey(KEY))return false;
        var support=PairedSupportR27.read(db,id,last);
        if(support.reason!=null||support.scope.first!=first||!support.agrees(evidence)||
                !JsonR27.write(support.record).equals(JsonR27.write(gates.get(PairedSupportR27.KEY))))return false;
        // The scope is re-read from the live shadow under the same
        // transaction as the original paired receipts. Apply the same
        // exclusion at issue and at consumption, including older grants.
        // Already frozen settlements do not call current().
        if(!FormulaMechanismR24.applicationInput(support.scope.spec))return false;
        var lineage=LineageDecisionR24.evaluate(db,support.scope,last,at);
        if(lineage.reason!=null||!lineage.binding.equals(gates.get(LineageReviewR24.KEY)))return false;
        return matches(gates.get(KEY),review(id,support,cal,lineage));
    }
    private QualityDecisionR24(){}
}
