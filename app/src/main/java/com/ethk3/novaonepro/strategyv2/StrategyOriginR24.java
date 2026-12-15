package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.FrozenTradeR24;
import com.ethk3.novaonepro.r952.StrictCanonicalJson;
import java.util.*;
import static com.ethk3.novaonepro.FrozenTradeR24.*;

/** Verify the exact SU1 preflight without executing a program on today's history. */
public final class StrategyOriginR24 {
    private StrategyOriginR24(){}
    public static void freeze(SQLiteDatabase db,Map<String,Object> facts){
        var row=child(facts,"prediction");
        facts.put("originalRow",Su1OriginalR24.atIssue(db,text(row,"prediction_id")));
        facts.put("modeAt",Su1PreflightR24.mode(db));
        facts.put("probabilities",CampaignStateSU1.localBlob(db,text(row,"probability_hash")));
    }
    private static void evidence(Map<String,Object> row,String id){
        double i=integer(row,"claim_index"),j=integer(row,"look_ordinal");
        double alpha=value(row,"family_alpha")/(i*(i+1)*j*(j+1));
        double radius=Math.sqrt(2*Math.log(1/alpha)/integer(row,"planned_opportunities"));
        double bound=value(row,"lower_bound");
        check(id.equals(row.get("evidence_hash"))&&"PASS".equals(row.get("result_state"))&&i>=1&&j>=1&&alpha>0
                &&Math.abs(alpha-value(row,"allocated_alpha"))<=1e-12&&Math.abs(radius-value(row,"bound_radius"))<=1e-12
                &&Math.abs(Math.max(-1,value(row,"conservative_mean")-radius)-bound)<=1e-12
                &&bound>0&&value(row,"coverage")>=.95,"SU1_PAIRED_EVIDENCE");
    }
    private static String hash(String...fields){return HashingSU1.fields(fields);}
    public static void verify(FrozenTradeR24 t){
        Map<String,Object> c=child(t.cert,"record"),a=child(t.cert,"artifact"),r=StrictCanonicalJson.readObject(t.recipe);
        String id=text(c,"strategy_id"),family=text(c,"family_root_hash"),quality=text(c,"quality_hash"),
                baseline=text(c,"baseline_evidence_hash"),kernel=text(c,"kernel_hash"),policy=text(c,"policy_hash");
        String descriptor=hash(policy,id,t.evidence,baseline,quality,family,kernel,""+t.issued,""+t.expires);
        check(CertificateSU1.POLICY.equals(policy)&&t.certificate.equals(hash("SU1_CERTIFICATE_V1",descriptor))
                &&t.certificate.equals(c.get("certificate_id"))&&descriptor.equals(c.get("descriptor_hash"))
                &&t.candidate.equals(CertificateSU1.PREFIX+id)&&t.issued==integer(c,"issued_at")&&t.expires==integer(c,"expires_at")
                &&t.expires-t.issued==86400000L&&t.issued<t.captured&&t.evidence.equals(c.get("evidence_hash"))
                &&value(c,"coverage")>=.999&&t.selector.equals(c.get("selector_hash"))&&t.calibration.equals(c.get("calibration_hash"))
                &&t.structure.equals(c.get("program_hash"))&&t.model.equals(c.get("artifact_hash")),"SU1_CERTIFICATE");
        evidence(child(t.cert,"evidence_hash"),t.evidence);
        evidence(child(t.cert,"baseline_evidence_hash"),baseline);
        check(CertificateSU1.metrics(text(child(t.cert,"evidence_hash"),"metrics_json")),"SU1_GATE_METRICS");
        List<?> controls=(List<?>)t.cert.get("controls");
        check(controls.size()==2&&"NULL_BASELINE".equals(((Map<?,?>)controls.get(0)).get("model_kind"))
                &&"SU1_SHUFFLED_LABEL_CONTROL".equals(((Map<?,?>)controls.get(1)).get("model_kind")),"SU1_NULLS");
        String probe=text(t.cert,"quality");
        var report=StrictCanonicalJson.readObject(probe);
        double latency=Double.valueOf(text(report,"latencyP95Ms"));
        check(quality.equals(HashingSU1.text(probe))&&kernel.equals(report.get("kernel"))&&id.equals(report.get("strategy"))
                &&integer(report,"runs")==7&&latency>=0&&latency<=100,"SU1_RESOURCE");
        String weights=HashingSU1.text(text(t.cert,"weights"));
        check(weights.equals(a.get("weights_hash"))&&t.structure.equals(a.get("program_hash"))&&t.model.equals(a.get("artifact_hash"))
                &&t.structure.equals(HashingSU1.text(ProgramTreeSU1.PROTOCOL+"|"+text(c,"canonical_text")))
                &&t.model.equals(hash("SU1_INTERPRETED_ARTIFACT_V1",text(a,"protocol_hash"),t.structure,weights,text(a,"training_report_hash"))),
                "SU1_PROGRAM");
        Map<String,Object> head=child(t.facts,"head"),pre=child(t.facts,"preflight"),p=child(t.facts,"prediction");
        long generation=integer(head,"generation"),eventAt=integer(head,"recorded_at"),enabled=integer(t.facts,"modeAt");
        String headHash=hash(MainlineHeadSU1.POLICY,""+generation,text(head,"previous_hash"),id,t.certificate,
                text(head,"operation"),""+eventAt);
        check(headHash.equals(head.get("event_hash"))&&MainlineHeadSU1.POLICY.equals(head.get("policy_hash"))
                &&t.certificate.equals(head.get("certificate_id"))&&id.equals(head.get("strategy_id"))
                &&eventAt<=t.authorized&&enabled>=0&&enabled<=t.authorized&&generation>0,"SU1_HEAD");
        String cohort=text(r,"cohort"),opportunity=hash("SU1_OPPORTUNITY_V1",cohort,t.target),
                prediction=hash("SU1_PREDICTION_V1",opportunity,id);
        String scope=hash("SU1_PREFLIGHT_SCOPE_R24",MainlineAdapterSU1.CONTRACT,id,t.certificate,t.structure,t.model,
                t.selector,t.calibration,family,t.evidence,text(c,"source_chain_hash"),quality,""+t.issued,""+t.expires,
                ""+enabled,""+generation,headHash,t.target,""+t.deadline,""+integer(r,"generation"));
        var values=(List<?>)t.facts.get("originalRow");
        String[] row=values.toArray(new String[0]);
        check(row.length==60&&"SU1_PREDICTION_FULL_R24".equals(row[0])&&prediction.equals(row[1])
                &&row[2].equals("V"+opportunity)&&row[3].equals("V"+id)&&row[5].equals("V"+t.target)
                &&row[19].equals("V"+p.get("record_hash"))&&row[22].equals("V"+t.deadline)&&row[29].equals("V"+cohort)
                &&row[38].equals("V"+t.structure)&&row[39].equals("V"+t.model)&&row[40].equals("V"+t.selector)
                &&row[41].equals("V"+t.calibration),"SU1_ORIGINAL_ROW");
        String preflight=hash("SU1_PREFLIGHT_R24",scope,cohort,prediction,hash(row));
        check(preflight.equals(pre.get("seal"))&&prediction.equals(pre.get("prediction_id"))
                &&t.certificate.equals(pre.get("certificate_id"))&&t.bundle.equals(pre.get("bundle_hash"))
                &&text(t.consent,"roster_hash").equals(pre.get("roster_hash"))&&integer(pre,"frozen_at")==integer(t.consent,"frozen_at")
                &&integer(pre,"target_issue")==Long.parseLong(t.target),"SU1_PREFLIGHT");
        String probs=text(t.facts,"probabilities");
        MainlineAdapterSU1.probabilities(probs);
        var cal=CalibrationSU1.decode(text(t.cert,"calibration"));
        check(cal.valid()&&t.calibration.equals(cal.hash)&&Double.compare(cal.predict(value(p,"raw_k3_score")),t.probability)==0
                &&Double.compare(t.probability,value(p,"selected_hit_p"))==0&&t.calibration.equals(p.get("calibration_hash"))
                &&HashingSU1.text(probs).equals(p.get("probability_hash")),"SU1_PROBABILITY");
        String source=text(p,"source_version_hash");
        String record=hash(prediction,source,t.model,text(p,"probability_hash"),text(p,"period_state_hash"),
                ""+t.position,""+t.mask,t.calibration,Double.toString(t.probability));
        check(prediction.equals(p.get("prediction_id"))&&opportunity.equals(p.get("opportunity_id"))
                &&id.equals(p.get("strategy_id"))&&integer(p,"target_issue")==Long.parseLong(t.target)
                &&integer(p,"position")==t.position&&integer(p,"n1")==t.n1&&integer(p,"n2")==t.n2&&integer(p,"n3")==t.n3
                &&integer(p,"prediction_mask")==t.mask&&integer(p,"captured_at")<t.deadline
                &&record.equals(p.get("record_hash")),"SU1_PREDICTION");
        check(MainlineAdapterSU1.CONTRACT.equals(r.get("contract"))&&t.certificate.equals(r.get("certificate"))
                &&t.target.equals(r.get("target"))&&t.deadline==integer(r,"deadline")&&t.structure.equals(r.get("program"))
                &&t.model.equals(r.get("artifact"))&&t.selector.equals(r.get("selector"))&&t.calibration.equals(r.get("calibration"))
                &&source.equals(r.get("source"))&&record.equals(r.get("record"))&&preflight.equals(r.get("preflight"))
                &&prediction.equals(r.get("prediction"))&&id.equals(r.get("strategy")),"SU1_RECIPE");
    }
}
