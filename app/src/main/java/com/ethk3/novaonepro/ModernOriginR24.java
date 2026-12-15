package com.ethk3.novaonepro;

import com.ethk3.novaonepro.CertificateBundleServiceR929.*;
import com.ethk3.novaonepro.r952.CandidateAstR952;
import com.ethk3.novaonepro.r952.CandidateCompilerR952;
import java.util.*;
import org.json.JSONObject;
import static com.ethk3.novaonepro.FrozenTradeR24.*;

/** CP4 checks over the immutable issuer version and the recorded recipe only. */
final class ModernOriginR24 {
    private ModernOriginR24(){}
    private static Map<String,Object> single(Map<String,Object> m,String key){
        List<?> rows=(List<?>)m.get(key);
        check(rows!=null&&rows.size()==1,"R958_SINGLE_ORIGINAL");
        return OriginBodyR24.map(rows.get(0));
    }
    private static void gates(FrozenTradeR24 t,Map<String,Object> c,String study)throws Exception{
        List<GateObservation> gates=new ArrayList<>();
        boolean selection=false,calibration=false;
        String binding=CertifiedPredictionR974.calibrationScopeBinding(t.candidate,t.structure,t.bundle,t.selector,
                t.model,t.calibration,t.scope,study);
        for(Object row:(List<?>)t.cert.get("gates")){
            var g=OriginBodyR24.map(row);
            GateObservation gate=new GateObservation(text(g,"gate_id"),value(g,"observed"),value(g,"required"),
                    integer(g,"pass")==1,text(g,"source"),text(g,"source_hash"),text(g,"detail"));
            check(gate.pass&&gate.gateHash.equals(g.get("gate_hash"))&&t.certificate.equals(g.get("certificate_hash")),
                    "R958_GATE_HASH");
            gates.add(gate);
            if("EXACT_SELECTION_SCOPE".equals(gate.gateId))selection=gate.observed==1&&gate.required==1
                    &&"F05_EXACT_MODEL_SELECTION_POLICY".equals(gate.source)&&t.scope.equals(gate.sourceHash);
            if("EXACT_CALIBRATION_SCOPE".equals(gate.gateId)){
                String prefix=binding+"|OBS_HASH=";
                calibration=gate.observed==1&&gate.required==1&&"F05_CAL_OBSERVATION_SCOPE_241".equals(gate.source)
                        &&gate.detail.startsWith(prefix)&&gate.detail.substring(prefix.length()).matches("[0-9a-f]{64}")
                        &&V51ChecksumEngine.sha256(binding+'|'+gate.detail.substring(prefix.length())).equals(gate.sourceHash);
            }
        }
        check(selection&&calibration&&CertificateBundleServiceR929.validatedInfluenceCap(gates)>0,"R958_REQUIRED_GATES");
        var life=single(t.cert,"lifetime");
        check(CertificateDependenciesR932.markerCp4(gates,"CP4_LIFETIME").equals(life.get("lifetime_id"))
                &&CertificateDependenciesR932.markerCp4(gates,"CP4_IDENTITY").equals(life.get("identity_hash"))
                &&CertificateDependenciesR932.markerCp4(gates,"CP4_POLICY").equals(life.get("policy_hash"))
                &&t.scope.equals(new JSONObject(text(life,"identity_json")).getString("exact_scope_policy_hash")),"R958_DOMAIN");
        CandidateKey key=new CandidateKey(Consumer.INVENTED_ALGORITHM,text(c,"namespace"),text(c,"family_id"),t.candidate,t.structure);
        String canonical=text(c,"canonical");
        String[] columns=canonical.split("\\n",2)[0].split("\\|",18);
        check(columns.length==18&&key.keyHash.equals(c.get("candidate_key"))&&t.candidate.equals(c.get("candidate_id"))
                &&t.structure.equals(c.get("structural_hash"))&&"INVENTED_ALGORITHM".equals(c.get("consumer"))
                &&"ACTIVE".equals(c.get("state"))&&t.certificate.equals(c.get("certificate_hash"))
                &&t.bundle.equals(c.get("bundle_hash"))&&t.model.equals(c.get("model_hash"))
                &&t.evidence.equals(c.get("evidence_hash"))&&t.selector.equals(c.get("selection_hash"))
                &&t.calibration.equals(c.get("calibration_hash"))&&t.issued==integer(c,"issued_at")
                &&integer(c,"all_gates_pass")==1,"R958_ISSUER_FIELDS");
        Certificate cert=new Certificate(key,Level.valueOf(text(c,"level")),CertificateState.ACTIVE,t.bundle,
                text(c,"schema_hash"),text(c,"atom_graph_hash"),t.model,text(c,"policy_hash"),t.calibration,
                text(c,"domain_hash"),text(c,"trial_hash"),t.selector,text(c,"code_hash"),
                text(c,"valid_from_issue"),text(c,"valid_until_issue"),t.issued,Double.parseDouble(columns[16]),gates,text(c,"reason"));
        check(cert.canonicalWithoutHash().equals(canonical)&&cert.certificateHash.equals(t.certificate)
                &&cert.authorizedWeight(t.target)>0&&Double.compare(cert.authorizedWeight(t.target),value(c,"maximum_weight"))==0,
                "R958_CERTIFICATE");
    }
    static void verify(FrozenTradeR24 t){
        try{
            var c=child(t.cert,"record");
            var m=child(t.cert,"calibration");
            String study=text(m,"study_hash"),until=text(m,"validation_until"),json=text(m,"model_json");
            gates(t,c,study);
            var q=single(t.cert,"quality");
            JSONObject calibration=new JSONObject(json);
            CandidateCalibrationR932.Qualification original=CandidateCalibrationR932.evaluateQualityCP12(calibration,study);
            double raw=value(t.fields,"raw");
            check(("algorithm:"+t.candidate).equals(m.get("candidate_key"))&&t.calibration.equals(m.get("model_hash"))
                    &&t.calibration.equals(V51ChecksumEngine.sha256(json))&&TargetIssueResolver.isValid(until)
                    &&TargetIssueResolver.compare(until,t.target)<0&&integer(m,"frozen_at")>0&&integer(m,"frozen_at")<t.captured
                    &&until.equals(original.validationUntil)&&original.qualified()&&"CALIBRATION_QUALIFIED".equals(q.get("state"))
                    &&t.calibration.equals(q.get("model_hash"))&&study.equals(q.get("study_hash"))&&until.equals(q.get("validation_until"))
                    &&CandidateCalibrationR932.QUALITY_POLICY_HASH_CP12.equals(q.get("policy_hash"))
                    &&Double.compare(original.ece,value(q,"ece"))==0&&Double.compare(original.brier,value(q,"brier"))==0
                    &&Double.compare(original.baselineBrier,value(q,"baseline_brier"))==0
                    &&Double.compare(CandidateCalibrationR932.predict(calibration,raw),t.probability)==0,"R958_CALIBRATION");
            var f=child(t.cert,"frozen");
            JSONObject recipe=new JSONObject(t.recipe);
            CandidateAstR952 ast=CandidateAstR952.parse(recipe.getString("spec"));
            CandidateCompilerR952.Model model=CandidateCompilerR952.Model.parse(recipe.getString("state"));
            String rule=text(f,"rule_hash"),epoch=text(f,"integrity_epoch");
            boolean versioned=ResearchEvaluationRunR967.versioned(t.candidate);
            String structure=versioned?ResearchEvaluationRunR967.evaluationHash(ast,model,rule,epoch):FrozenCandidateAdapterR958.structure(ast,model);
            String prefix=versioned?ResearchEvaluationRunR967.frozenPrefix(t.candidate):FrozenCandidateAdapterR958.PREFIX;
            check(t.structure.equals(structure)&&t.candidate.equals(prefix+structure.substring(0,24))&&t.model.equals(model.hash())
                    &&t.model.equals(f.get("model_hash"))&&t.candidate.equals(f.get("candidate_id"))&&t.structure.equals(f.get("structural_hash"))
                    &&ast.canonical.equals(f.get("ast"))&&model.payload().equals(f.get("model_payload"))
                    &&TargetIssueResolver.compare(text(f,"trained_until_issue"),t.target)<0
                    &&TargetIssueResolver.compare(text(f,"created_issue"),t.target)<=0,"R958_FROZEN_MODEL");
            check(CertifiedPredictionR974.LANE.equals(recipe.getString("lane"))&&t.candidate.equals(recipe.getString("id"))
                    &&t.evidence.equals(recipe.getString("evidence"))&&t.structure.equals(recipe.getString("structure"))
                    &&t.certificate.equals(recipe.getString("certificate"))&&recipe.getDouble("weight")==1
                    &&t.target.equals(recipe.getString("target"))&&t.base.equals(recipe.getString("base"))
                    &&rule.equals(recipe.getString("evaluation_rule"))&&epoch.equals(recipe.getString("evaluation_epoch"))
                    &&text(t.facts,"sourceTree").equals(recipe.getString("source_sha256"))
                    &&recipe.getString("history_wire").length()>0&&recipe.getInt("history_rows")>=20,"R958_RECIPE");
        }catch(ResearchWorkBudgetR927.Yield pause){throw pause;}
        catch(RuntimeException invalid){throw invalid;}
        catch(Exception malformed){throw new IllegalArgumentException("R958_ORIGINAL_FORMAT",malformed);}
    }
    static void fullRank(FrozenTradeR24 t){
        try{FrozenConsumerRecipeR932.verifyOriginalRankR24(t,value(t.fields,"raw"));}
        catch(ResearchWorkBudgetR927.Yield pause){throw pause;}
        catch(RuntimeException invalid){throw invalid;}
        catch(Exception malformed){throw new IllegalArgumentException("R958_RANK_REPLAY",malformed);}
    }
}
