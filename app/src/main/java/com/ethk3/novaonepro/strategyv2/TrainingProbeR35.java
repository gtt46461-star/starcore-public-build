package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Behavior is private to one immutable TRAIN probe and numerical program. */
final class TrainingProbeR35 {
    final String scope,program,policy,configuration,probabilities,actions,digest;
    final int position;
    private final int[] signature;
    TrainingProbeR35(BirthGateR27 gate,PolicySpecR27 spec,BirthGateR27.Verdict result){
        if(!result.ok||result.signature==null||result.behavior==null)
            throw new IllegalArgumentException("R35_UNVERIFIED_PROBE");
        scope=gate.evidenceScopeR31();configuration=gate.probeConfigurationR24();
        position=spec.position;program=FormulaIdentityR341.normalizedPolicy(spec);policy=spec.policyHash();
        probabilities=result.behavior.probabilitySha256;actions=result.behavior.decisionSha256;
        signature=result.signature.clone();
        digest=StatsR27.sha256("TRAIN_PROBE_35|"+configuration+'|'+position+'|'+program+'|'+policy+'|'
                +probabilities+'|'+actions+'|'+result.behavior.supported+'|'+Arrays.toString(signature));
    }
    int[] copy(){return signature.clone();}
    void register(BirthGateR27 gate,PolicySpecR27 spec){
        if(!configuration.equals(gate.probeConfigurationR24())||position!=spec.position||
            !program.equals(FormulaIdentityR341.normalizedPolicy(spec))||!policy.equals(spec.policyHash()))
            throw new IllegalArgumentException("R35_FOREIGN_TRAIN_PROBE");
        gate.register(spec,signature);
    }
    /** The original program and refusal survive restart and can be retried
     * at the next input change. No invalid member becomes an empty vote. */
    static final class Held {
        final PolicySpecR27 spec;
        final String island,reason,scope;
        final double tau;
        Held(PolicySpecR27 s,String i,double tau,String reason,String scope){
            this.spec=s;this.island=i;this.tau=tau;this.reason=reason;this.scope=scope;
            if(reason==null||reason.isEmpty()||scope==null||scope.isEmpty()||!Double.isFinite(tau))
                throw new IllegalArgumentException("R35_PROBE_HOLD");
        }
        Map<String,Object> wire(){
            Map<String,Object> out=new LinkedHashMap<>();
            out.put("spec",spec.fullJson());out.put("island",island);out.put("tau",tau);
            out.put("reason",reason);out.put("scope",scope);return out;
        }
        static Held read(Map<?,?> row){
            return new Held(PolicySpecR27.parse((String)row.get("spec")),(String)row.get("island"),
                JsonR27.num(row.get("tau")),(String)row.get("reason"),(String)row.get("scope"));
        }
        EvolutionLoopR27.Member resume(){
            var m=new EvolutionLoopR27.Member();m.spec=spec;m.island=island;m.tau=tau;return m;
        }
    }
}
