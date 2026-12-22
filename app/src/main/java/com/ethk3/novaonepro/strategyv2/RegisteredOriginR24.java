package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.FrozenTradeR24;
import java.util.*;
import static com.ethk3.novaonepro.FrozenTradeR24.*;

/** Historic registered target. Only the archived gate inputs and original
 * probability bytes are evaluated. No current population scans or freeze calls. */
public final class RegisteredOriginR24 {
    private RegisteredOriginR24(){}
    static boolean sealed(Map<String,Object> row,String key){
        var input=new LinkedHashMap<>(row);
        Object expected=input.remove(key);
        return StatsR27.sha256(JsonR27.write(input)).equals(expected);
    }
    @SuppressWarnings("unchecked")
    public static void verify(FrozenTradeR24 t){
        Map<String,Object> g=(Map<String,Object>)JsonR27.parse(text(t.cert,"gates"));
        Map<String,Object> choice=child(t.facts,"choice"),original=child(t.facts,"forecast");
        String policy=t.structure;
        check(policy.equals(t.cert.get("policy"))&&CertificateGateR27.GATE_VERSION.equals(t.cert.get("gateVersion"))
                &&t.expires-t.issued==CertificateGateR27.VALID_MS,"R27_GATE_VERSION");
        long revision=integer(choice,"source_revision");
        var evidence=MainlineFreezeProofR31.originalGates(g,t.certificate,policy,revision,t.issued);
        check(evidence!=null,"R27_GATES");
        Map<String,Object> model=child(g,"modelStateBindingR31"),cal=child(g,"calibrationBindingR31"),
                q=child(g,"qualificationBindingR31");
        for(var binding:Arrays.asList(model,cal,q))
            check(policy.equals(binding.get("policyHash"))&&"BOUND".equals(binding.get("state")),"R27_BINDINGS");
        String modelKey=text(model,"bindingSha256");
        check(sealed(model,"bindingSha256")&&modelKey.equals(choice.get("model_state_hash"))
                &&t.model.equals(MainlineFreezeProofR31.originalModel(model,modelKey)),"R27_MODEL");
        PolicySpecR27 spec=PolicySpecR27.parse(text(model,"policyText"));
        check(spec.canonical().equals(model.get("policyText"))&&spec.policyHash().equals(model.get("executablePolicyHash"))
                &&BoardProgramR24.contract(spec),"R27_PROGRAM");
        check(sealed(cal,"calibrationSha256")&&t.calibration.equals(cal.get("calibrationSha256"))
                &&integer(cal,"updatedAt")<=t.issued&&Double.compare(evidence.ece,MainlineFreezeProofR31.decimal(cal,"ece"))==0,
                "R27_CALIBRATION");
        check(sealed(q,"qualificationSha256")&&DecisionClockR24.exact(g.get(DecisionClockR24.KEY),t.seq,q)
                &&integer(g,"throughOrdinal")==t.seq-1&&CertificateGateR27.futurePrefixProblem(q,evidence,t.seq-1,
                    integer(g,"qualificationPrefix"),child(g,"registeredFutureR34"))==null,"R27_PREFIX");
        Map<String,Object> quality=new LinkedHashMap<>(child(g,QualityDecisionR24.KEY));
        Object hash=quality.remove("decisionHash");
        check(FreezeReturnR24.hash(quality).equals(hash)&&QualityDecisionR24.VERSION.equals(quality.get("version"))
                &&policy.equals(quality.get("experiment"))&&Boolean.TRUE.equals(quality.get("passed"))
                &&Collections.emptyList().equals(quality.get("veto")),"R27_ORIGINAL_QUALITY");
        Map<String,Object> p=(Map<String,Object>)JsonR27.parse(t.recipe);
        long effective=integer(choice,"effective_from_ordinal"),fence=integer(choice,"selection_fence");
        String id=MainlineChoiceStoreR31.choiceId(policy,t.certificate,effective,fence);
        long created=integer(choice,"created_at"),frozen=integer(original,"frozen_at");
        check("ACTIVE".equals(choice.get("status"))&&id.equals(choice.get("choice_id"))&&policy.equals(choice.get("policy_hash"))
                &&t.certificate.equals(choice.get("certificate_digest"))&&MainlineFreezeProofR31.gateContract().equals(choice.get("gate_contract"))
                &&effective<=t.seq&&created<=frozen&&t.issued<=frozen&&frozen<=t.deadline-LiveShadowsR27.FREEZE_MARGIN_MS
                &&integer(original,"created_at")<=t.authorized&&frozen<=t.authorized,"R27_SELECTED_CHOICE");
        if(model.containsKey("publicationId"))check(integer(model,"publishedAt")<=frozen&&integer(model,"modelAvailableAt")<=frozen
                &&integer(model,"trainedThroughOrdinal")<t.seq,"R27_LEARNED_STATE");
        check(MainlineFreezeProofR31.FORMAT.equals(p.get("format"))&&sealed(p,"freezeHash")
                &&StatsR27.sha256(t.recipe).equals(t.evidence)&&id.equals(p.get("choiceId"))&&policy.equals(p.get("policyHash"))
                &&t.certificate.equals(p.get("certificateDigest"))&&integer(p,"certificateIssuedAt")==t.issued
                &&modelKey.equals(p.get("modelStateHash"))&&created==integer(p,"choiceCreatedAt")&&fence==integer(p,"selectionFence")
                &&revision==integer(p,"sourceRevision")&&Objects.equals(choice.get("gate_contract"),p.get("gateContract"))
                &&Objects.equals(g.get("semanticAbi"),p.get("semanticAbi"))&&t.selector.equals(p.get("selectorHash"))
                &&t.calibration.equals(p.get("calibrationHash"))&&t.seq==integer(p,"targetOrdinal")
                &&t.target.equals(p.get("targetIssue"))&&t.base.equals(p.get("baseIssue"))&&frozen==integer(p,"frozenAt")
                &&t.deadline==integer(p,"deadlineAt")&&t.deadline==integer(original,"deadline_at")
                &&t.target.equals(original.get("target_issue")),"R27_TYPED_FREEZE");
        for(var row:Arrays.asList(original,p))check(integer(row,"position")==t.position&&integer(row,"n1")==t.n1&&
                integer(row,"n2")==t.n2&&integer(row,"n3")==t.n3,"R27_FROZEN_K3");
        byte[] bytes=LeagueOriginR24.bytes(text(original,"original"),80);
        check(BoardOriginalR24.archived(p,spec,policy,t.seq,t.target,t.position,bytes,t.n1,t.n2,t.n3,
                t.deadline,revision,integer(p,"sourceSchema")),"R27_ORIGINAL_POSITION_SELECTION");
        double[] probabilities=ProbabilityOriginalR24.decode(bytes,text(p,"probabilityHash"),PitGuardR30.PROB_SUM_TOLERANCE);
        double raw=probabilities[t.n1-1]+probabilities[t.n2-1]+probabilities[t.n3-1];
        double selected=CalibrationRowsR27.sigmoid(MainlineFreezeProofR31.decimal(cal,"a")*raw+MainlineFreezeProofR31.decimal(cal,"b"));
        check(Double.compare(selected,t.probability)==0&&Double.compare(selected,MainlineFreezeProofR31.decimal(p,"selectedHitP"))==0,
                "R27_SELECTED_PROBABILITY");
    }
}
